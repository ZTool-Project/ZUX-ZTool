package com.qimian233.ztool.hook.modules.penservice

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Binder
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import android.provider.Settings
import android.view.Choreographer
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.HandwritingGesture
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.view.inputmethod.PreviewableHandwritingGesture
import android.view.inputmethod.SurroundingText
import android.view.inputmethod.TextAttribute
import android.view.inputmethod.TextBoundsInfoResult
import android.widget.FrameLayout
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.systemframework.input.FreewriteBridgeProtocol
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.function.Consumer
import java.util.function.IntConsumer
import kotlin.math.roundToInt

// See docs/research/lenovo_keyboard_input_pipeline_audit.md.

/**
 * Runs Lenovo Freewrite ink, recognition, gestures, and toolbar directly over trusted overlays
 * and `IRemoteInputConnectionInvoker`, without registering `HandwritingIme` as a system IME.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
class PenServiceDirectFreewriteHook :
    AppHookModule(PreferenceKeys.PREVENT_FREEWRITE_IME_HIJACK, ScopeKeys.PEN_SERVICE) {

    @Volatile
    private var controller: DirectFreewriteController? = null

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        installPenHandwritingHooks(classLoader)
        installHostFacadeHooks(classLoader)
    }

    private fun installPenHandwritingHooks(classLoader: ClassLoader) {
        val penHwClass = try {
            classLoader.loadClass("com.lenovo.pen.handwriting.PenHandwriting")
        } catch (t: Throwable) {
            logger.error("Failed to load PenHandwriting", t)
            return
        }

        try {
            val initImeMethod = findMethod(penHwClass, "initLenovoIME", Context::class.java)
            hookWithId(initImeMethod, "pen_direct_skip_ime_register") { chain ->
                if (isEnabled()) null else chain.proceed()
            }

            val initCoreMethod = findMethod(penHwClass, "initCore", Application::class.java)
            hookWithId(initCoreMethod, "pen_direct_init_core") { chain ->
                val result = chain.proceed()
                if (isEnabled()) {
                    val app = chain.args[0] as? Application
                    if (app != null) {
                        ensureController(app, classLoader)
                    }
                }
                result
            }

            try {
                val configChangedMethod = findMethod(
                    penHwClass,
                    "onConfigurationChanged",
                    Configuration::class.java
                )
                hookWithId(configChangedMethod, "pen_direct_config_changed") { chain ->
                    val result = chain.proceed()
                    if (isEnabled()) {
                        (chain.args[0] as? Configuration)?.let {
                            controller?.onConfigurationChanged(it)
                        }
                    }
                    result
                }
            } catch (_: Throwable) {}
        } catch (t: Throwable) {
            logger.error("Failed to install PenHandwriting hooks", t)
        }
    }

    private fun installHostFacadeHooks(classLoader: ClassLoader) {
        val hwImeClass = try {
            classLoader.loadClass("com.lenovo.pen.handwriting.service.HandwritingIme")
        } catch (t: Throwable) {
            logger.error("Failed to load HandwritingIme", t)
            return
        }

        try {
            hookWithId(findMethod(hwImeClass, "getCurrentInputConnection"), "pen_direct_get_ic") { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                ctrl.currentInputConnection
            }

            hookWithId(
                findMethod(hwImeClass, "getCurrentInputEditorInfo"),
                "pen_direct_get_editor_info"
            ) { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                ctrl.currentEditorInfo
            }

            hookWithId(findMethod(hwImeClass, "getLayoutInflater"), "pen_direct_get_inflater") { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                LayoutInflater.from(ctrl.windowContext)
            }

            hookWithId(
                findMethod(hwImeClass, "finishStylusHandwriting"),
                "pen_direct_finish_hw"
            ) { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                ctrl.finishActiveSession(dismissToolbar = false)
                null
            }

            hookWithId(
                findMethod(hwImeClass, "timeoutFinishStylusHandwriting"),
                "pen_direct_timeout_finish_hw"
            ) { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                ctrl.onRecognitionTimeoutFinish()
                null
            }

            hookWithId(findMethod(hwImeClass, "hideWindow"), "pen_direct_hide_window") { chain ->
                val ctrl = controller
                if (ctrl == null || chain.thisObject !== ctrl.hostFacade) {
                    return@hookWithId chain.proceed()
                }
                ctrl.dismissToolbarAndFinishSession()
                null
            }

            logger.info("Installed PenService direct Freewrite hooks")
        } catch (t: Throwable) {
            logger.error("Failed to install HandwritingIme facade hooks", t)
        }
    }

    private fun ensureController(app: Application, classLoader: ClassLoader) {
        if (controller != null) return
        val initAction = Runnable {
            if (controller != null) return@Runnable
            runCatching {
                controller = DirectFreewriteController(
                    app = app,
                    hostClassLoader = classLoader,
                    logInfo = { msg -> logger.info(msg) },
                    logError = { msg, err -> logger.error(msg, err) }
                ).also {
                    it.initialize()
                }
            }.onFailure {
                logger.error("Failed to initialize DirectFreewriteController", it)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initAction.run()
        } else {
            Handler(Looper.getMainLooper()).post(initAction)
        }
    }
}

@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
private class DirectFreewriteController(
    private val app: Application,
    private val hostClassLoader: ClassLoader,
    private val logInfo: (String) -> Unit,
    private val logError: (String, Throwable) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val invokerFactory = RemoteIcInvokerFactory()

    var currentDisplayId: Int = Display.DEFAULT_DISPLAY
        private set
    lateinit var windowContext: Context
        private set
    private lateinit var windowManager: WindowManager

    lateinit var hostFacade: Any
        private set

    @Volatile
    var currentInputConnection: InputConnection? = null
        private set

    @Volatile
    var currentEditorInfo: EditorInfo? = null
        private set

    // Host reflection handles
    private lateinit var hwImeClass: Class<*>
    private lateinit var recognizeAnimationEndMethod: Method
    private var isFirstUseFreeWriteMethod: Method? = null
    private var isInEasyJotModeMethod: Method? = null
    private lateinit var facadeInkViewField: Field
    private lateinit var facadeCursorPointField: Field

    private lateinit var engineInstance: Any
    private lateinit var getRecognizeDispatcherMethod: Method
    private lateinit var dispatcherHandleTouchMethod: Method
    private lateinit var dispatcherChangePartTypeMethod: Method
    private lateinit var dispatcherSetVisibleBoundsMethod: Method
    private lateinit var dispatcherClearEditorMethod: Method
    private lateinit var dispatcherAddListenerMethod: Method

    private lateinit var inkViewCtor: Constructor<*>
    private lateinit var inkSetPaintColorMethod: Method
    private lateinit var inkSetInterceptMethod: Method
    private lateinit var inkDispatchEventMethod: Method
    private lateinit var inkHasInkMethod: Method
    private lateinit var inkResetCanvasMethod: Method

    private lateinit var toolViewCtor: Constructor<*>
    private lateinit var toolGetWidthDpMethod: Method
    private lateinit var toolSetSearchDrawableMethod: Method
    private lateinit var toolUpdateUiMethod: Method

    private lateinit var uiStateInstance: Any
    private lateinit var uiStateGetPackageMethod: Method
    private lateinit var uiStateSetPackageMethod: Method
    private lateinit var uiStateIsMovedMethod: Method
    private lateinit var uiStateSetMovedMethod: Method
    private lateinit var uiStateGetToolXMethod: Method
    private lateinit var uiStateGetToolYMethod: Method
    private lateinit var uiStateSetToolPointMethod: Method

    private lateinit var receiverCtor: Constructor<*>
    private lateinit var receiverListenerInterface: Class<*>
    private lateinit var receiverSetBatchingMethod: Method
    private lateinit var receiverDisposeMethod: Method

    private var lpPrivateFlagsField: Field? = null

    // Overlay views & active session state
    private var inkContainer: FrameLayout? = null
    private var inkView: View? = null
    private var inkOverlayAdded: Boolean = false

    private var toolContainer: FrameLayout? = null
    private var toolView: View? = null
    private var toolLayoutParams: WindowManager.LayoutParams? = null
    private var toolOverlayAdded: Boolean = false

    private val currentInputViewRect = RectF()
    private val cursorPoint = Point(0, 0)
    private val toolScreenLoc = IntArray(2)
    private val toolBoundsRect = RectF()
    private val matrixValues = FloatArray(9)
    private var lastStrokePoint = Point(0, 0)
    private var lastUiMode: Int = 0

    private var activeRequestId: Int = -1
    private var activeInputChannel: Any? = null
    private var activeEventReceiver: Any? = null
    private var taskCounting: Int = 0
    private var isStartDrawing: Boolean = false
    private var isStylusDown: Boolean = false
    private var isClickToolWindow: Boolean = false
    private var registerRetryCount: Int = 0

    private val idleTimeoutRunnable = Runnable {
        if (activeRequestId >= 0 && !isStylusDown && taskCounting <= 0) {
            finishActiveSession(dismissToolbar = false)
        }
    }

    private val clientBinder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            return when (code) {
                FreewriteBridgeProtocol.CB_START_SESSION -> {
                    data.enforceInterface(FreewriteBridgeProtocol.DESCRIPTOR)
                    val requestId = data.readInt()
                    val displayId = data.readInt()
                    val channel = FreewriteBridgeProtocol.readNullableInputChannel(data)
                    val recordedEvents = FreewriteBridgeProtocol.readMotionEvents(data)
                    val remoteIcBinder = data.readStrongBinder()
                    val editorInfo = FreewriteBridgeProtocol.readNullableParcelable(
                        data,
                        EditorInfo.CREATOR
                    )
                    val cursorAnchor = FreewriteBridgeProtocol.readNullableParcelable(
                        data,
                        CursorAnchorInfo.CREATOR
                    )
                    mainHandler.post {
                        onStartSession(
                            requestId = requestId,
                            displayId = displayId,
                            channel = channel,
                            recordedEvents = recordedEvents,
                            remoteIcBinder = remoteIcBinder,
                            editorInfo = editorInfo,
                            initialCursorAnchor = cursorAnchor
                        )
                    }
                    true
                }
                FreewriteBridgeProtocol.CB_UPDATE_CURSOR_ANCHOR -> {
                    data.enforceInterface(FreewriteBridgeProtocol.DESCRIPTOR)
                    val info = FreewriteBridgeProtocol.readNullableParcelable(
                        data,
                        CursorAnchorInfo.CREATOR
                    )
                    if (info != null) {
                        mainHandler.post { onUpdateCursorAnchorInfo(info) }
                    }
                    true
                }
                FreewriteBridgeProtocol.CB_INPUT_CLOSED -> {
                    data.enforceInterface(FreewriteBridgeProtocol.DESCRIPTOR)
                    mainHandler.post { dismissToolbarAndFinishSession() }
                    true
                }
                else -> super.onTransact(code, data, reply, flags)
            }
        }
    }

    fun initialize() {
        resolveHostReflection()
        rebuildWindowContext(Display.DEFAULT_DISPLAY)
        createHostFacade()
        bindRecognitionListener()
        registerSystemObservers()
        registerWithSystemServer()
    }

    private fun resolveHostReflection() {
        hwImeClass = hostClassLoader.loadClass("com.lenovo.pen.handwriting.service.HandwritingIme")
        recognizeAnimationEndMethod = hwImeClass.getDeclaredMethod(
            "recognizeAnimationEnd",
            Boolean::class.javaPrimitiveType,
            String::class.java
        ).apply { isAccessible = true }
        isFirstUseFreeWriteMethod = runCatching {
            hwImeClass.getDeclaredMethod("isFirstUseFreeWrite").apply { isAccessible = true }
        }.getOrNull()
        isInEasyJotModeMethod = runCatching {
            hwImeClass.getDeclaredMethod("isInEasyJotMode").apply { isAccessible = true }
        }.getOrNull()
        facadeInkViewField = hwImeClass.getDeclaredField("mInkView").apply { isAccessible = true }
        facadeCursorPointField = hwImeClass.getDeclaredField("mCurrentInputViewCursorPoint").apply {
            isAccessible = true
        }

        val engineHelperClass = hostClassLoader.loadClass("com.lenovo.pen.handwriting.EngineHelper")
        engineInstance = engineHelperClass.getField("INSTANCE").get(null)!!
        getRecognizeDispatcherMethod = engineHelperClass.getMethod("getRecognizeDispatcher")

        val dispatcherClass = hostClassLoader.loadClass(
            "com.lenovo.pen.handwriting.dispatcher.RecognizeDispatcher"
        )
        val listenerClass = hostClassLoader.loadClass(
            "com.lenovo.pen.handwriting.interfance.RecognitionListener"
        )
        dispatcherAddListenerMethod = dispatcherClass.getMethod(
            "addListener",
            listenerClass,
            hwImeClass
        )
        dispatcherHandleTouchMethod = dispatcherClass.getMethod(
            "handleTouchEvent",
            MotionEvent::class.java
        )
        dispatcherChangePartTypeMethod = dispatcherClass.getMethod(
            "changePartType",
            Int::class.javaPrimitiveType
        )
        dispatcherSetVisibleBoundsMethod = dispatcherClass.getMethod(
            "setVisibleLineBounds",
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            List::class.java,
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType
        )
        dispatcherClearEditorMethod = dispatcherClass.getMethod("clearEditor")

        val inkViewClass = hostClassLoader.loadClass(
            "com.lenovo.pen.handwriting.ui.HandwritingInkView"
        )
        inkViewCtor = inkViewClass.getConstructor(Context::class.java)
        inkSetPaintColorMethod = inkViewClass.getMethod("setPaintColor")
        inkSetInterceptMethod = inkViewClass.getMethod(
            "setInterceptEvent",
            Boolean::class.javaPrimitiveType
        )
        inkDispatchEventMethod = inkViewClass.getMethod("dispatchEvent", MotionEvent::class.java)
        inkHasInkMethod = runCatching { inkViewClass.getMethod("hasInk") }
            .getOrElse { inkViewClass.getMethod("getHasInkContent") }
        inkResetCanvasMethod = inkViewClass.getMethod("resetCanvas")

        val toolViewClass = hostClassLoader.loadClass(
            "com.lenovo.pen.handwriting.ui.toolbar.HandwritingToolView"
        )
        val fn4Class = hostClassLoader.loadClass("kotlin.jvm.functions.Function4")
        val fn0Class = hostClassLoader.loadClass("kotlin.jvm.functions.Function0")
        toolViewCtor = toolViewClass.getConstructor(
            Context::class.java,
            hwImeClass,
            fn4Class,
            fn0Class
        )
        toolGetWidthDpMethod = toolViewClass.getMethod("getToolWidth")
        toolSetSearchDrawableMethod = toolViewClass.getMethod(
            "setSearchImageDrawable",
            Boolean::class.javaPrimitiveType
        )
        toolUpdateUiMethod = toolViewClass.getMethod("updateUI")

        val uiStateClass = hostClassLoader.loadClass("com.lenovo.pen.handwriting.HandwritingUiState")
        uiStateInstance = uiStateClass.getField("INSTANCE").get(null)!!
        uiStateGetPackageMethod = uiStateClass.getMethod("getPackage")
        uiStateSetPackageMethod = uiStateClass.getMethod("setPackage", String::class.java)
        uiStateIsMovedMethod = uiStateClass.getMethod("isMoveToolView")
        uiStateSetMovedMethod = uiStateClass.getMethod(
            "setMoveToolView",
            Boolean::class.javaPrimitiveType
        )
        uiStateGetToolXMethod = uiStateClass.getMethod("getToolViewX")
        uiStateGetToolYMethod = uiStateClass.getMethod("getToolViewY")
        uiStateSetToolPointMethod = uiStateClass.getMethod(
            "setToolViewPoint",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )

        val inputChannelClass = Class.forName("android.view.InputChannel")
        val sbierClass = Class.forName(
            "android.view.BatchedInputEventReceiver\$SimpleBatchedInputEventReceiver"
        )
        receiverListenerInterface = Class.forName(
            "android.view.BatchedInputEventReceiver\$SimpleBatchedInputEventReceiver\$InputEventListener"
        )
        receiverCtor = sbierClass.getConstructor(
            inputChannelClass,
            Looper::class.java,
            Choreographer::class.java,
            receiverListenerInterface
        )
        receiverSetBatchingMethod = sbierClass.getMethod(
            "setBatchingEnabled",
            Boolean::class.javaPrimitiveType
        )
        receiverDisposeMethod = sbierClass.getMethod("dispose")

        lpPrivateFlagsField = runCatching {
            WindowManager.LayoutParams::class.java.getDeclaredField("privateFlags").apply {
                isAccessible = true
            }
        }.getOrNull()
    }

    private fun rebuildWindowContext(displayId: Int) {
        val dm = app.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(displayId) ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val baseWinCtx = if (display != null) {
            app.createWindowContext(
                display,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null
            )
        } else {
            app
        }
        val themed = ContextThemeWrapper(baseWinCtx, app.applicationInfo.theme)
        currentDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        windowContext = themed
        windowManager = themed.getSystemService(WindowManager::class.java)
        lastUiMode = themed.resources.configuration.uiMode
    }

    private fun createHostFacade() {
        val facade = hwImeClass.getDeclaredConstructor().newInstance()
        val attachMethod = ContextWrapper::class.java.getDeclaredMethod(
            "attachBaseContext",
            Context::class.java
        ).apply { isAccessible = true }
        attachMethod.invoke(facade, windowContext)
        hostFacade = facade
        ensureInkViews()
    }

    private fun ensureInkViews() {
        if (inkView != null && inkContainer != null) return
        val createdInk = inkViewCtor.newInstance(windowContext) as View
        val container = FrameLayout(windowContext).apply {
            clipChildren = false
            clipToPadding = false
            addView(
                createdInk,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        inkView = createdInk
        inkContainer = container
        facadeInkViewField.set(hostFacade, createdInk)
    }

    private fun ensureToolViews() {
        if (toolView != null && toolContainer != null) return
        val hostUnit = hostClassLoader.loadClass("kotlin.Unit").getField("INSTANCE").get(null)
        val fn4Class = hostClassLoader.loadClass("kotlin.jvm.functions.Function4")
        val fn0Class = hostClassLoader.loadClass("kotlin.jvm.functions.Function0")

        val touchMoveProxy = Proxy.newProxyInstance(
            hostClassLoader,
            arrayOf(fn4Class)
        ) { _, method, args ->
            if (method.name == "invoke" && args != null && args.size == 4) {
                val x = (args[0] as? Number)?.toInt() ?: 0
                val y = (args[1] as? Number)?.toInt() ?: 0
                onToolbarDragged(x, y)
                hostUnit
            } else {
                handleObjectMethod(this, method, args)
            }
        }

        val onDismissProxy = Proxy.newProxyInstance(
            hostClassLoader,
            arrayOf(fn0Class)
        ) { _, method, args ->
            if (method.name == "invoke") {
                dismissToolbarAndFinishSession()
                hostUnit
            } else {
                handleObjectMethod(this, method, args)
            }
        }

        val createdTool = toolViewCtor.newInstance(
            windowContext,
            hostFacade,
            touchMoveProxy,
            onDismissProxy
        ) as View

        val container = object : FrameLayout(windowContext) {
            override fun onTouchEvent(event: MotionEvent?): Boolean {
                if (event != null && event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    val rx = event.rawX
                    val ry = event.rawY
                    val insideEditor = (rx != 0f || ry != 0f) && currentInputViewRect.contains(rx, ry)
                    if (!insideEditor && activeRequestId < 0) {
                        dismissToolbar()
                    }
                    return false
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            clipChildren = false
            clipToPadding = false
            addView(
                createdTool,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        toolView = createdTool
        toolContainer = container
    }

    private fun bindRecognitionListener() {
        val dispatcher = getRecognizeDispatcherMethod.invoke(engineInstance) ?: return
        val listenerClass = hostClassLoader.loadClass(
            "com.lenovo.pen.handwriting.interfance.RecognitionListener"
        )
        val proxy = Proxy.newProxyInstance(
            hostClassLoader,
            arrayOf(listenerClass)
        ) { _, method, args ->
            when (method.name) {
                "onRecognizeStart" -> {
                    taskCounting++
                    null
                }
                "onRecognizeEnd" -> {
                    val isText = (args?.getOrNull(0) as? Boolean) ?: false
                    val text = (args?.getOrNull(1) as? String) ?: ""
                    recognizeAnimationEndMethod.invoke(hostFacade, isText, text)
                    null
                }
                else -> handleObjectMethod(this, method, args)
            }
        }
        dispatcherAddListenerMethod.invoke(dispatcher, proxy, hostFacade)
    }

    private fun registerSystemObservers() {
        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == "com.lenovo.pen.intent.action.DISMISS_PEN_TOOL_VIEW") {
                        dismissToolbarAndFinishSession()
                    }
                }
            }
            app.registerReceiver(
                receiver,
                IntentFilter("com.lenovo.pen.intent.action.DISMISS_PEN_TOOL_VIEW"),
                Context.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Throwable) {}
        try {
            val cr = app.contentResolver
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    inkView?.let { try { inkSetPaintColorMethod.invoke(it) } catch (_: Throwable) {} }
                }
            }
            cr.registerContentObserver(
                Settings.Secure.getUriFor("pen_color"),
                false,
                observer
            )
        } catch (_: Throwable) {}
    }

    private fun registerWithSystemServer() {
        val serviceBinder = runCatching {
            val smClass = Class.forName("android.os.ServiceManager")
            smClass.getMethod("getService", String::class.java)
                .invoke(null, FreewriteBridgeProtocol.ZUI_HANDWRITING_SERVICE_NAME) as? IBinder
        }.getOrNull()

        if (serviceBinder == null) {
            scheduleRegisterRetry()
            return
        }

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        val ok = try {
            data.writeInterfaceToken(FreewriteBridgeProtocol.DESCRIPTOR)
            data.writeStrongBinder(clientBinder)
            data.writeInt(Process.myPid())
            val transacted = serviceBinder.transact(
                FreewriteBridgeProtocol.TX_REGISTER_CLIENT,
                data,
                reply,
                0
            )
            if (transacted) {
                reply.readException()
                reply.readInt() == 1
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        } finally {
            reply.recycle()
            data.recycle()
        }

        if (ok) {
            registerRetryCount = 0
            try {
                serviceBinder.linkToDeath({
                    mainHandler.postDelayed({ registerWithSystemServer() }, 1000L)
                }, 0)
            } catch (_: Throwable) {}
            logInfo("PenService direct Freewrite bridge connected to system_server")
        } else {
            scheduleRegisterRetry()
        }
    }

    private fun scheduleRegisterRetry() {
        if (registerRetryCount >= 8) return
        registerRetryCount++
        mainHandler.postDelayed({ registerWithSystemServer() }, 2000L)
    }

    fun onConfigurationChanged(newConfig: Configuration) {
        mainHandler.post {
            if (newConfig.uiMode != lastUiMode) {
                lastUiMode = newConfig.uiMode
                toolView?.let { try { toolUpdateUiMethod.invoke(it) } catch (_: Throwable) {} }
                inkView?.let { try { inkSetPaintColorMethod.invoke(it) } catch (_: Throwable) {} }
            }
            if (toolOverlayAdded && !currentInputViewRect.isEmpty) {
                showOrUpdateToolbar()
            }
        }
    }

    private fun onStartSession(
        requestId: Int,
        displayId: Int,
        channel: Any?,
        recordedEvents: List<MotionEvent>,
        remoteIcBinder: IBinder?,
        editorInfo: EditorInfo?,
        initialCursorAnchor: CursorAnchorInfo?
    ) {
        if (channel == null || remoteIcBinder == null) {
            recordedEvents.forEach { it.recycle() }
            FreewriteBridgeProtocol.disposeInputChannel(channel)
            notifySystemSessionFinished(requestId, toolbarDismissed = true)
            return
        }

        if (activeRequestId >= 0 && activeRequestId != requestId) {
            releaseLocalSessionResources()
        }

        if (displayId != currentDisplayId) {
            removeAllOverlays()
            rebuildWindowContext(displayId)
            val attachMethod = ContextWrapper::class.java.getDeclaredMethod(
                "attachBaseContext",
                Context::class.java
            ).apply { isAccessible = true }
            try {
                val baseField = ContextWrapper::class.java.getDeclaredField("mBase").apply {
                    isAccessible = true
                }
                baseField.set(hostFacade, null)
                attachMethod.invoke(hostFacade, windowContext)
            } catch (_: Throwable) {}
            inkView = null
            inkContainer = null
            toolView = null
            toolContainer = null
            ensureInkViews()
        } else {
            ensureInkViews()
        }

        val directIc = invokerFactory.wrap(remoteIcBinder, currentDisplayId)
        if (directIc == null) {
            recordedEvents.forEach { it.recycle() }
            FreewriteBridgeProtocol.disposeInputChannel(channel)
            notifySystemSessionFinished(requestId, toolbarDismissed = true)
            return
        }

        currentInputConnection = directIc
        currentEditorInfo = editorInfo
        activeRequestId = requestId
        activeInputChannel = channel
        isClickToolWindow = false

        val firstUseReady = runCatching {
            isFirstUseFreeWriteMethod?.invoke(hostFacade) as? Boolean ?: true
        }.getOrDefault(true)
        if (!firstUseReady) {
            recordedEvents.forEach { it.recycle() }
            finishActiveSession(dismissToolbar = true)
            return
        }

        val pkgName = editorInfo?.packageName
        syncPackageToUiState(pkgName)

        try {
            val dispatcher = getRecognizeDispatcherMethod.invoke(engineInstance)
            if (dispatcher != null) {
                dispatcherChangePartTypeMethod.invoke(dispatcher, editorInfo?.inputType ?: 0)
            }
        } catch (_: Throwable) {}
        directIc.requestCursorUpdates(CURSOR_UPDATE_MODE_FREEWRITE)

        recordedEvents.firstOrNull()?.let { first ->
            lastStrokePoint.set(first.rawX.roundToInt(), first.rawY.roundToInt())
            if (cursorPoint.x == 0 && cursorPoint.y == 0) {
                updateFacadeCursorPoint(lastStrokePoint.x, lastStrokePoint.y)
            }
        }

        showInkOverlay()

        if (initialCursorAnchor != null) {
            onUpdateCursorAnchorInfo(initialCursorAnchor)
        } else if (!isEasyJotActive()) {
            showOrUpdateToolbar()
        }

        for (event in recordedEvents) {
            handleStylusMotionEvent(event)
            event.recycle()
        }

        attachInputEventReceiver(channel)
        scheduleIdleSessionTimeout()
    }

    private fun attachInputEventReceiver(channel: Any) {
        disposeActiveReceiverOnly()
        val listenerProxy = Proxy.newProxyInstance(
            hostClassLoader,
            arrayOf(receiverListenerInterface)
        ) { _, method, args ->
            if (method.name == "onInputEvent") {
                val motionEvent = args?.getOrNull(0) as? MotionEvent
                if (motionEvent != null && isStylusMotionEvent(motionEvent)) {
                    handleStylusMotionEvent(motionEvent)
                    scheduleIdleSessionTimeout()
                    true
                } else {
                    false
                }
            } else {
                handleObjectMethod(this, method, args)
            }
        }
        val receiver = receiverCtor.newInstance(
            channel,
            Looper.getMainLooper(),
            Choreographer.getInstance(),
            listenerProxy
        )
        try { receiverSetBatchingMethod.invoke(receiver, false) } catch (_: Throwable) {}
        activeEventReceiver = receiver
    }

    private fun handleStylusMotionEvent(event: MotionEvent) {
        if (event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER) {
            return
        }
        val action = event.actionMasked
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                isStylusDown = true
                lastStrokePoint.set(event.rawX.roundToInt(), event.rawY.roundToInt())
                if (action == MotionEvent.ACTION_DOWN) {
                    isClickToolWindow = shouldRouteToToolbar(event)
                    isStartDrawing = !isClickToolWindow && taskCounting > 0
                }
                dispatchToInkOrToolbar(event)
            }
            MotionEvent.ACTION_MOVE -> {
                dispatchToInkOrToolbar(event)
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            MotionEvent.ACTION_POINTER_UP -> {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    isStylusDown = false
                }
                dispatchToInkOrToolbar(event)
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    val routedToToolbar = isClickToolWindow
                    isClickToolWindow = false
                    val hasInk = inkView?.let {
                        runCatching { inkHasInkMethod.invoke(it) as? Boolean }.getOrNull()
                    } ?: false
                    if (routedToToolbar || (!hasInk && taskCounting <= 0)) {
                        mainHandler.postDelayed({
                            if (!isStylusDown && taskCounting <= 0) {
                                val stillHasInk = inkView?.let {
                                    runCatching { inkHasInkMethod.invoke(it) as? Boolean }.getOrNull()
                                } ?: false
                                if (!stillHasInk) {
                                    finishActiveSession(dismissToolbar = false)
                                }
                            }
                        }, 80L)
                    }
                }
            }
        }
    }

    private fun shouldRouteToToolbar(event: MotionEvent): Boolean {
        if (!toolOverlayAdded) return false
        val tv = toolView ?: return false
        val hasInk = inkView?.let {
            runCatching { inkHasInkMethod.invoke(it) as? Boolean }.getOrNull()
        } ?: false
        if (hasInk) return false
        tv.getLocationOnScreen(toolScreenLoc)
        toolBoundsRect.set(
            toolScreenLoc[0].toFloat(),
            toolScreenLoc[1].toFloat(),
            (toolScreenLoc[0] + tv.width).toFloat(),
            (toolScreenLoc[1] + tv.height).toFloat()
        )
        return toolBoundsRect.contains(event.rawX, event.rawY)
    }

    private fun dispatchToInkOrToolbar(event: MotionEvent) {
        if (isClickToolWindow) {
            val tv = toolView ?: return
            tv.getLocationOnScreen(toolScreenLoc)
            val localEvent = MotionEvent.obtain(event)
            try {
                localEvent.offsetLocation(
                    -toolScreenLoc[0].toFloat(),
                    -toolScreenLoc[1].toFloat()
                )
                tv.dispatchTouchEvent(localEvent)
            } finally {
                localEvent.recycle()
            }
            return
        }

        try {
            val dispatcher = getRecognizeDispatcherMethod.invoke(engineInstance)
            dispatcher?.let { dispatcherHandleTouchMethod.invoke(it, event) }
        } catch (_: Throwable) {}
        inkView?.let { ink ->
            try {
                inkSetInterceptMethod.invoke(ink, false)
                inkDispatchEventMethod.invoke(ink, event)
            } catch (_: Throwable) {}
        }
    }

    fun onRecognitionTimeoutFinish() {
        taskCounting = (taskCounting - 1).coerceAtLeast(0)
        if (isStartDrawing || isStylusDown || taskCounting > 0) {
            return
        }
        finishActiveSession(dismissToolbar = false)
    }

    private fun onUpdateCursorAnchorInfo(info: CursorAnchorInfo) {
        syncPackageToUiState(currentEditorInfo?.packageName)
        matrixValues.fill(0f)
        info.matrix.getValues(matrixValues)
        val transX = matrixValues[Matrix.MTRANS_X]
        val transY = matrixValues[Matrix.MTRANS_Y]
        val scaleX = if (matrixValues[Matrix.MSCALE_X] == 0f) 1f else matrixValues[Matrix.MSCALE_X]
        val scaleY = if (matrixValues[Matrix.MSCALE_Y] == 0f) 1f else matrixValues[Matrix.MSCALE_Y]

        val rawBounds = info.editorBoundsInfo?.editorBounds
        if (rawBounds != null && !rawBounds.isEmpty) {
            currentInputViewRect.set(
                rawBounds.left * scaleX + transX,
                rawBounds.top * scaleY + transY,
                rawBounds.right * scaleX + transX,
                rawBounds.bottom * scaleY + transY
            )
        }

        val markerH = info.insertionMarkerHorizontal
        val markerTop = info.insertionMarkerTop
        val markerBottom = info.insertionMarkerBottom
        val cx: Int
        val cy: Int
        if (!markerH.isNaN() && !markerTop.isNaN() && !markerBottom.isNaN()) {
            cx = (transX + markerH * scaleX).roundToInt()
            cy = (transY + markerTop * scaleY + (markerBottom - markerTop) * 0.5f).roundToInt()
        } else if (!currentInputViewRect.isEmpty) {
            cx = currentInputViewRect.centerX().roundToInt()
            cy = currentInputViewRect.centerY().roundToInt()
        } else {
            cx = lastStrokePoint.x
            cy = lastStrokePoint.y
        }
        if (cx > 0 || cy > 0) {
            updateFacadeCursorPoint(cx, cy)
        }

        try {
            val dispatcher = getRecognizeDispatcherMethod.invoke(engineInstance)
            if (dispatcher != null) {
                dispatcherSetVisibleBoundsMethod.invoke(
                    dispatcher,
                    transX,
                    transY,
                    info.visibleLineBounds,
                    scaleX,
                    scaleY
                )
            }
        } catch (_: Throwable) {}

        if (!isEasyJotActive() && (activeRequestId >= 0 || toolOverlayAdded)) {
            showOrUpdateToolbar()
        }
    }

    private fun updateFacadeCursorPoint(x: Int, y: Int) {
        cursorPoint.set(x, y)
        try {
            (facadeCursorPointField.get(hostFacade) as? Point)?.set(x, y)
        } catch (_: Throwable) {}
    }

    private fun syncPackageToUiState(pkgName: String?) {
        try {
            val oldPkg = uiStateGetPackageMethod.invoke(uiStateInstance) as? String
            if (oldPkg != pkgName) {
                uiStateSetMovedMethod.invoke(uiStateInstance, false)
                currentInputViewRect.setEmpty()
            }
            uiStateSetPackageMethod.invoke(uiStateInstance, pkgName)
        } catch (_: Throwable) {}
    }

    private fun showInkOverlay() {
        ensureInkViews()
        val ink = inkView ?: return
        val container = inkContainer ?: return
        try { inkSetPaintColorMethod.invoke(ink) } catch (_: Throwable) {}
        if (inkOverlayAdded) return

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "ZToolFreewriteInk"
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            applyTrustedOverlayFlags(this, noMoveAnim = false)
        }
        runCatching {
            windowManager.addView(container, lp)
            inkOverlayAdded = true
        }.onFailure {
            logError("Failed to add Freewrite ink overlay", it)
        }
    }

    private fun hideInkOverlay() {
        val ink = inkView
        if (ink != null) {
            try {
                inkResetCanvasMethod.invoke(ink)
                ink.invalidate()
            } catch (_: Throwable) {}
        }
        if (!inkOverlayAdded) return
        val container = inkContainer ?: return
        try { windowManager.removeViewImmediate(container) } catch (_: Throwable) {}
        inkOverlayAdded = false
    }

    private fun showOrUpdateToolbar() {
        ensureToolViews()
        val tv = toolView ?: return
        val container = toolContainer ?: return

        val metrics = windowManager.currentWindowMetrics
        val bounds = metrics.bounds
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars()
        )
        val density = windowContext.resources.displayMetrics.density
        val marginPx = (44f * density).roundToInt()
        val widthDp = runCatching { toolGetWidthDpMethod.invoke(tv) as? Int }.getOrNull() ?: 243
        val toolW = (widthDp * density).roundToInt()
        val toolH = (56f * density).roundToInt()

        val screenW = bounds.width()
        val usableBottom = bounds.height() - insets.bottom
        val minY = insets.top + (8f * density).roundToInt()
        val maxY = (usableBottom - toolH - marginPx / 2).coerceAtLeast(minY)
        val maxX = (screenW - toolW - marginPx).coerceAtLeast(marginPx)

        val userMoved = runCatching {
            uiStateIsMovedMethod.invoke(uiStateInstance) as? Boolean ?: false
        }.getOrDefault(false)

        val targetX: Int
        val targetY: Int
        if (userMoved) {
            val savedX = runCatching { uiStateGetToolXMethod.invoke(uiStateInstance) as? Int }
                .getOrNull() ?: marginPx
            val savedY = runCatching { uiStateGetToolYMethod.invoke(uiStateInstance) as? Int }
                .getOrNull() ?: minY
            targetX = savedX.coerceIn(marginPx, maxX)
            targetY = savedY.coerceIn(minY, maxY)
        } else if (!currentInputViewRect.isEmpty) {
            targetX = currentInputViewRect.left.roundToInt().coerceIn(marginPx, maxX)
            val belowY = currentInputViewRect.bottom.roundToInt() + marginPx / 4
            targetY = if (belowY <= maxY) {
                belowY.coerceIn(minY, maxY)
            } else {
                (currentInputViewRect.top.roundToInt() - toolH - marginPx / 4).coerceIn(minY, maxY)
            }
        } else if (lastStrokePoint.x > 0 || lastStrokePoint.y > 0) {
            targetX = (lastStrokePoint.x - toolW / 3).coerceIn(marginPx, maxX)
            targetY = (lastStrokePoint.y + (48f * density).roundToInt()).coerceIn(minY, maxY)
        } else {
            return
        }

        val imeAction = (currentEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val isSearch = imeAction == EditorInfo.IME_ACTION_GO ||
            imeAction == EditorInfo.IME_ACTION_SEARCH
        try { toolSetSearchDrawableMethod.invoke(tv, isSearch) } catch (_: Throwable) {}

        val existingLp = toolLayoutParams
        if (toolOverlayAdded && existingLp != null) {
            if (existingLp.x != targetX || existingLp.y != targetY ||
                existingLp.width != toolW || existingLp.height != toolH
            ) {
                existingLp.x = targetX
                existingLp.y = targetY
                existingLp.width = toolW
                existingLp.height = toolH
                try { windowManager.updateViewLayout(container, existingLp) } catch (_: Throwable) {}
            }
        } else {
            val lp = WindowManager.LayoutParams(
                toolW,
                toolH,
                targetX,
                targetY,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                title = "ZToolFreewriteToolbar"
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
                applyTrustedOverlayFlags(this, noMoveAnim = true)
            }
            toolLayoutParams = lp
            runCatching {
                windowManager.addView(container, lp)
                toolOverlayAdded = true
            }.onFailure {
                logError("Failed to add Freewrite toolbar overlay", it)
            }
        }

        try { uiStateSetToolPointMethod.invoke(uiStateInstance, targetX, targetY) } catch (_: Throwable) {}
    }

    private fun onToolbarDragged(x: Int, y: Int) {
        val container = toolContainer ?: return
        val lp = toolLayoutParams ?: return
        if (!toolOverlayAdded) return
        lp.x = x
        lp.y = y
        try {
            uiStateSetMovedMethod.invoke(uiStateInstance, true)
            uiStateSetToolPointMethod.invoke(uiStateInstance, x, y)
            windowManager.updateViewLayout(container, lp)
        } catch (_: Throwable) {}
    }

    private fun dismissToolbar() {
        if (!toolOverlayAdded) return
        val container = toolContainer ?: return
        try { windowManager.removeViewImmediate(container) } catch (_: Throwable) {}
        toolOverlayAdded = false
    }

    fun finishActiveSession(dismissToolbar: Boolean) {
        val finishedReqId = activeRequestId
        releaseLocalSessionResources()
        if (dismissToolbar) {
            dismissToolbar()
            stopCursorMonitoringAndReleaseConnection()
        }
        if (finishedReqId >= 0 || dismissToolbar) {
            notifySystemSessionFinished(finishedReqId, toolbarDismissed = dismissToolbar)
        }
    }

    fun dismissToolbarAndFinishSession() {
        finishActiveSession(dismissToolbar = true)
    }

    private fun releaseLocalSessionResources() {
        mainHandler.removeCallbacks(idleTimeoutRunnable)
        disposeActiveReceiverOnly()
        val channel = activeInputChannel
        activeInputChannel = null
        FreewriteBridgeProtocol.disposeInputChannel(channel)
        activeRequestId = -1
        taskCounting = 0
        isStartDrawing = false
        isStylusDown = false
        isClickToolWindow = false
        hideInkOverlay()
    }

    private fun stopCursorMonitoringAndReleaseConnection() {
        val ic = currentInputConnection
        currentInputConnection = null
        currentEditorInfo = null
        try { ic?.requestCursorUpdates(0) } catch (_: Throwable) {}
        try {
            val dispatcher = getRecognizeDispatcherMethod.invoke(engineInstance)
            dispatcher?.let { dispatcherClearEditorMethod.invoke(it) }
        } catch (_: Throwable) {}
    }

    private fun disposeActiveReceiverOnly() {
        val receiver = activeEventReceiver ?: return
        activeEventReceiver = null
        try { receiverDisposeMethod.invoke(receiver) } catch (_: Throwable) {}
    }

    private fun removeAllOverlays() {
        hideInkOverlay()
        dismissToolbar()
    }

    private fun scheduleIdleSessionTimeout() {
        mainHandler.removeCallbacks(idleTimeoutRunnable)
        mainHandler.postDelayed(idleTimeoutRunnable, SESSION_IDLE_TIMEOUT_MS)
    }

    private fun notifySystemSessionFinished(requestId: Int, toolbarDismissed: Boolean) {
        val serviceBinder = runCatching {
            val smClass = Class.forName("android.os.ServiceManager")
            smClass.getMethod("getService", String::class.java)
                .invoke(null, FreewriteBridgeProtocol.ZUI_HANDWRITING_SERVICE_NAME) as? IBinder
        }.getOrNull() ?: return

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreewriteBridgeProtocol.DESCRIPTOR)
            data.writeInt(requestId)
            data.writeInt(if (toolbarDismissed) 1 else 0)
            serviceBinder.transact(FreewriteBridgeProtocol.TX_FINISH_SESSION, data, reply, 0)
        } catch (_: Throwable) {
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun isStylusMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_STYLUS)) return true
        for (i in 0 until event.pointerCount) {
            val toolType = event.getToolType(i)
            if (toolType == MotionEvent.TOOL_TYPE_STYLUS ||
                toolType == MotionEvent.TOOL_TYPE_ERASER
            ) {
                return true
            }
        }
        return false
    }

    private fun isEasyJotActive(): Boolean {
        return runCatching {
            isInEasyJotModeMethod?.invoke(hostFacade) as? Boolean ?: false
        }.getOrDefault(false)
    }

    private fun applyTrustedOverlayFlags(lp: WindowManager.LayoutParams, noMoveAnim: Boolean) {
        val field = lpPrivateFlagsField ?: return
        try {
            var flags = field.getInt(lp) or PRIVATE_FLAG_TRUSTED_OVERLAY
            if (noMoveAnim) {
                flags = flags or PRIVATE_FLAG_NO_MOVE_ANIMATION
            }
            field.setInt(lp, flags)
        } catch (_: Throwable) {}
    }

    private fun handleObjectMethod(owner: Any, method: Method, args: Array<out Any?>?): Any? {
        return when (method.name) {
            "equals" -> owner === args?.getOrNull(0)
            "hashCode" -> System.identityHashCode(owner)
            "toString" -> "DirectFreewriteProxy@${Integer.toHexString(System.identityHashCode(owner))}"
            else -> null
        }
    }

    private companion object {
        const val CURSOR_UPDATE_MODE_FREEWRITE = 55
        const val SESSION_IDLE_TIMEOUT_MS = 5000L
        const val PRIVATE_FLAG_NO_MOVE_ANIMATION = 0x00000040
        const val PRIVATE_FLAG_TRUSTED_OVERLAY = 0x20000000
    }
}

@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
private class RemoteIcInvokerFactory {

    private var initialized = false
    private var asInterfaceMethod: Method? = null
    private var createInvokerMethod: Method? = null
    private var cloneWithSessionIdMethod: Method? = null

    lateinit var getTextBeforeCursor: Method
    lateinit var getTextAfterCursor: Method
    lateinit var getSelectedText: Method
    lateinit var getSurroundingText: Method
    lateinit var getCursorCapsMode: Method
    lateinit var getExtractedText: Method
    lateinit var commitText: Method
    lateinit var commitTextAttr: Method
    lateinit var commitCompletion: Method
    lateinit var commitCorrection: Method
    lateinit var setSelection: Method
    lateinit var performEditorAction: Method
    lateinit var performContextMenuAction: Method
    lateinit var setComposingRegion: Method
    lateinit var setComposingRegionAttr: Method
    lateinit var setComposingText: Method
    lateinit var setComposingTextAttr: Method
    lateinit var finishComposingText: Method
    lateinit var beginBatchEdit: Method
    lateinit var endBatchEdit: Method
    lateinit var sendKeyEvent: Method
    lateinit var clearMetaKeyStates: Method
    lateinit var deleteSurroundingText: Method
    lateinit var deleteSurroundingTextCodePoints: Method
    lateinit var performSpellCheck: Method
    lateinit var performPrivateCommand: Method
    lateinit var performHandwritingGesture: Method
    lateinit var previewHandwritingGesture: Method
    lateinit var requestCursorUpdates: Method
    lateinit var requestCursorUpdatesFilter: Method
    lateinit var requestTextBoundsInfo: Method
    lateinit var commitContent: Method
    lateinit var replaceText: Method

    private fun ensureResolved(): Boolean {
        if (initialized) return createInvokerMethod != null
        initialized = true
        return runCatching {
            val stubClass = Class.forName(
                "com.android.internal.inputmethod.IRemoteInputConnection\$Stub"
            )
            val remoteIcClass = Class.forName(
                "com.android.internal.inputmethod.IRemoteInputConnection"
            )
            val invokerClass = Class.forName(
                "android.inputmethodservice.IRemoteInputConnectionInvoker"
            ).also { cls ->
                for (m in cls.declaredMethods) {
                    m.isAccessible = true
                }
            }
            asInterfaceMethod = stubClass.getMethod("asInterface", IBinder::class.java)
            createInvokerMethod = invokerClass.getDeclaredMethod("create", remoteIcClass).apply {
                isAccessible = true
            }
            cloneWithSessionIdMethod = invokerClass.getDeclaredMethod(
                "cloneWithSessionId",
                Int::class.javaPrimitiveType
            ).apply { isAccessible = true }

            getTextBeforeCursor = invokerClass.getDeclaredMethod(
                "getTextBeforeCursor",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            getTextAfterCursor = invokerClass.getDeclaredMethod(
                "getTextAfterCursor",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            getSelectedText = invokerClass.getDeclaredMethod(
                "getSelectedText",
                Int::class.javaPrimitiveType
            )
            getSurroundingText = invokerClass.getDeclaredMethod(
                "getSurroundingText",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            getCursorCapsMode = invokerClass.getDeclaredMethod(
                "getCursorCapsMode",
                Int::class.javaPrimitiveType
            )
            getExtractedText = invokerClass.getDeclaredMethod(
                "getExtractedText",
                ExtractedTextRequest::class.java,
                Int::class.javaPrimitiveType
            )
            commitText = invokerClass.getDeclaredMethod(
                "commitText",
                CharSequence::class.java,
                Int::class.javaPrimitiveType
            )
            commitTextAttr = invokerClass.getDeclaredMethod(
                "commitText",
                CharSequence::class.java,
                Int::class.javaPrimitiveType,
                TextAttribute::class.java
            )
            commitCompletion = invokerClass.getDeclaredMethod(
                "commitCompletion",
                CompletionInfo::class.java
            )
            commitCorrection = invokerClass.getDeclaredMethod(
                "commitCorrection",
                CorrectionInfo::class.java
            )
            setSelection = invokerClass.getDeclaredMethod(
                "setSelection",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            performEditorAction = invokerClass.getDeclaredMethod(
                "performEditorAction",
                Int::class.javaPrimitiveType
            )
            performContextMenuAction = invokerClass.getDeclaredMethod(
                "performContextMenuAction",
                Int::class.javaPrimitiveType
            )
            setComposingRegion = invokerClass.getDeclaredMethod(
                "setComposingRegion",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            setComposingRegionAttr = invokerClass.getDeclaredMethod(
                "setComposingRegion",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                TextAttribute::class.java
            )
            setComposingText = invokerClass.getDeclaredMethod(
                "setComposingText",
                CharSequence::class.java,
                Int::class.javaPrimitiveType
            )
            setComposingTextAttr = invokerClass.getDeclaredMethod(
                "setComposingText",
                CharSequence::class.java,
                Int::class.javaPrimitiveType,
                TextAttribute::class.java
            )
            finishComposingText = invokerClass.getDeclaredMethod("finishComposingText")
            beginBatchEdit = invokerClass.getDeclaredMethod("beginBatchEdit")
            endBatchEdit = invokerClass.getDeclaredMethod("endBatchEdit")
            sendKeyEvent = invokerClass.getDeclaredMethod("sendKeyEvent", KeyEvent::class.java)
            clearMetaKeyStates = invokerClass.getDeclaredMethod(
                "clearMetaKeyStates",
                Int::class.javaPrimitiveType
            )
            deleteSurroundingText = invokerClass.getDeclaredMethod(
                "deleteSurroundingText",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            deleteSurroundingTextCodePoints = invokerClass.getDeclaredMethod(
                "deleteSurroundingTextInCodePoints",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            performSpellCheck = invokerClass.getDeclaredMethod("performSpellCheck")
            performPrivateCommand = invokerClass.getDeclaredMethod(
                "performPrivateCommand",
                String::class.java,
                Bundle::class.java
            )
            performHandwritingGesture = invokerClass.getDeclaredMethod(
                "performHandwritingGesture",
                HandwritingGesture::class.java,
                Executor::class.java,
                IntConsumer::class.java
            )
            previewHandwritingGesture = invokerClass.getDeclaredMethod(
                "previewHandwritingGesture",
                HandwritingGesture::class.java,
                CancellationSignal::class.java
            )
            requestCursorUpdates = invokerClass.getDeclaredMethod(
                "requestCursorUpdates",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            requestCursorUpdatesFilter = invokerClass.getDeclaredMethod(
                "requestCursorUpdates",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            requestTextBoundsInfo = invokerClass.getDeclaredMethod(
                "requestTextBoundsInfo",
                RectF::class.java,
                Executor::class.java,
                Consumer::class.java
            )
            commitContent = invokerClass.getDeclaredMethod(
                "commitContent",
                InputContentInfo::class.java,
                Int::class.javaPrimitiveType,
                Bundle::class.java
            )
            replaceText = invokerClass.getDeclaredMethod(
                "replaceText",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                CharSequence::class.java,
                Int::class.javaPrimitiveType,
                TextAttribute::class.java
            )
            true
        }.getOrElse {
            createInvokerMethod = null
            false
        }
    }

    fun wrap(remoteIcBinder: IBinder, displayId: Int): InputConnection? {
        if (!ensureResolved()) return null
        return runCatching {
            val remoteIc = asInterfaceMethod?.invoke(null, remoteIcBinder) ?: return null
            val rawInvoker = createInvokerMethod?.invoke(null, remoteIc) ?: return null
            val wildcardInvoker = cloneWithSessionIdMethod?.invoke(rawInvoker, Int.MIN_VALUE)
                ?: return null
            DirectRemoteInputConnection(this, wildcardInvoker, displayId)
        }.getOrNull()
    }
}

private class DirectRemoteInputConnection(
    private val f: RemoteIcInvokerFactory,
    private val invoker: Any,
    private val displayId: Int
) : InputConnection {

    private fun <T> awaitFuture(raw: Any?, timeoutMs: Long = 350L): T? {
        @Suppress("UNCHECKED_CAST")
        return runCatching {
            (raw as? CompletableFuture<T>)?.get(timeoutMs, TimeUnit.MILLISECONDS)
        }.getOrNull()
    }

    private fun callBool(method: Method, vararg args: Any?): Boolean =
        runCatching { method.invoke(invoker, *args) as? Boolean ?: false }.getOrDefault(false)

    // Caps `Integer.MAX_VALUE` lookups from `HandwritingIme.recognizeAnimationEnd` to 64 chars.
    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? =
        awaitFuture(runCatching { f.getTextBeforeCursor.invoke(invoker, n.coerceIn(0, 64), flags) }.getOrNull())

    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? =
        awaitFuture(runCatching { f.getTextAfterCursor.invoke(invoker, n.coerceIn(0, 256), flags) }.getOrNull())

    override fun getSelectedText(flags: Int): CharSequence? =
        awaitFuture(runCatching { f.getSelectedText.invoke(invoker, flags) }.getOrNull())

    override fun getSurroundingText(beforeLength: Int, afterLength: Int, flags: Int): SurroundingText? =
        awaitFuture(
            runCatching {
                f.getSurroundingText.invoke(
                    invoker,
                    beforeLength.coerceIn(0, 256),
                    afterLength.coerceIn(0, 256),
                    flags
                )
            }.getOrNull()
        )

    override fun getCursorCapsMode(reqModes: Int): Int =
        awaitFuture<Int>(runCatching { f.getCursorCapsMode.invoke(invoker, reqModes) }.getOrNull(), 200L) ?: 0

    override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? =
        awaitFuture(runCatching { f.getExtractedText.invoke(invoker, request, flags) }.getOrNull())

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
        callBool(f.deleteSurroundingText, beforeLength, afterLength)

    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
        callBool(f.deleteSurroundingTextCodePoints, beforeLength, afterLength)

    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean =
        callBool(f.setComposingText, text ?: "", newCursorPosition)

    override fun setComposingText(
        text: CharSequence,
        newCursorPosition: Int,
        textAttribute: TextAttribute?
    ): Boolean = callBool(f.setComposingTextAttr, text, newCursorPosition, textAttribute)

    override fun setComposingRegion(start: Int, end: Int): Boolean =
        callBool(f.setComposingRegion, start, end)

    override fun setComposingRegion(start: Int, end: Int, textAttribute: TextAttribute?): Boolean =
        callBool(f.setComposingRegionAttr, start, end, textAttribute)

    override fun finishComposingText(): Boolean = callBool(f.finishComposingText)

    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
        callBool(f.commitText, text ?: "", newCursorPosition)

    override fun commitText(
        text: CharSequence,
        newCursorPosition: Int,
        textAttribute: TextAttribute?
    ): Boolean = callBool(f.commitTextAttr, text, newCursorPosition, textAttribute)

    override fun commitCompletion(text: CompletionInfo?): Boolean =
        callBool(f.commitCompletion, text)

    override fun commitCorrection(correctionInfo: CorrectionInfo?): Boolean =
        callBool(f.commitCorrection, correctionInfo)

    override fun setSelection(start: Int, end: Int): Boolean =
        callBool(f.setSelection, start, end)

    override fun performEditorAction(editorAction: Int): Boolean =
        callBool(f.performEditorAction, editorAction)

    override fun performContextMenuAction(id: Int): Boolean =
        callBool(f.performContextMenuAction, id)

    override fun beginBatchEdit(): Boolean = callBool(f.beginBatchEdit)

    override fun endBatchEdit(): Boolean = callBool(f.endBatchEdit)

    override fun sendKeyEvent(event: KeyEvent?): Boolean =
        if (event != null) callBool(f.sendKeyEvent, event) else false

    override fun clearMetaKeyStates(states: Int): Boolean =
        callBool(f.clearMetaKeyStates, states)

    override fun reportFullscreenMode(enabled: Boolean): Boolean = false

    override fun performSpellCheck(): Boolean = callBool(f.performSpellCheck)

    override fun performPrivateCommand(action: String?, data: Bundle?): Boolean =
        callBool(f.performPrivateCommand, action, data)

    override fun performHandwritingGesture(
        gesture: HandwritingGesture,
        executor: Executor?,
        consumer: IntConsumer?
    ) {
        try { f.performHandwritingGesture.invoke(invoker, gesture, executor, consumer) } catch (_: Throwable) {}
    }

    override fun previewHandwritingGesture(
        gesture: PreviewableHandwritingGesture,
        cancellationSignal: CancellationSignal?
    ): Boolean = callBool(f.previewHandwritingGesture, gesture, cancellationSignal)

    override fun requestCursorUpdates(cursorUpdateMode: Int): Boolean =
        runCatching {
            f.requestCursorUpdates.invoke(invoker, cursorUpdateMode, displayId)
            true
        }.getOrDefault(false)

    override fun requestCursorUpdates(cursorUpdateMode: Int, cursorUpdateFilter: Int): Boolean =
        runCatching {
            f.requestCursorUpdatesFilter.invoke(
                invoker,
                cursorUpdateMode,
                cursorUpdateFilter,
                displayId
            )
            true
        }.getOrDefault(false)

    override fun requestTextBoundsInfo(
        bounds: RectF,
        executor: Executor,
        consumer: Consumer<TextBoundsInfoResult>
    ) {
        try { f.requestTextBoundsInfo.invoke(invoker, bounds, executor, consumer) } catch (_: Throwable) {}
    }

    override fun replaceText(
        start: Int,
        end: Int,
        text: CharSequence,
        newCursorPosition: Int,
        textAttribute: TextAttribute?
    ): Boolean = callBool(f.replaceText, start, end, text, newCursorPosition, textAttribute)

    override fun getHandler(): Handler? = null

    override fun closeConnection() = Unit

    override fun commitContent(
        inputContentInfo: InputContentInfo,
        flags: Int,
        opts: Bundle?
    ): Boolean = awaitFuture<Boolean>(
        runCatching { f.commitContent.invoke(invoker, inputContentInfo, flags, opts) }.getOrNull()
    ) ?: false
}
