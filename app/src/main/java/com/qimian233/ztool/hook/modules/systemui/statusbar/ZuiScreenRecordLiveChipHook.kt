package com.qimian233.ztool.hook.modules.systemui.statusbar

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Projects ZUI screen recording state into the AOSP ScreenRecord DynamicBar L2 chip.
 */
// See docs/research/systemui_screenrecord_and_screenshot_android17.md
@SuppressLint("PrivateApi")
class ZuiScreenRecordLiveChipHook : AppHookModule() {

    private val inChipsViewModelInit = ThreadLocal<Int>()
    private val isZuiRecording = AtomicBoolean(false)
    private val observerRegistered = AtomicBoolean(false)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var zuiStateFlow: Any? = null

    @Volatile
    private var stateFlowSetValue: Method? = null

    @Volatile
    private var doingNothingModel: Any? = null

    @Volatile
    private var recordingModel: Any? = null

    override fun getModuleName(): String = PreferenceKeys.ZUI_SCREEN_RECORD_LIVE_CHIP.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return
        val cl = param.defaultClassLoader

        hookOngoingChipsViewModelInit(cl)
        hookFeaturesInteractor(cl)
        hookScreenRecordChipInteractorInit(cl)
    }

    private fun hookOngoingChipsViewModelInit(cl: ClassLoader) {
        try {
            val ctor = cl.loadClass("com.android.systemui.statusbar.chips.ui.viewmodel.OngoingActivityChipsViewModel").declaredConstructors.firstOrNull()
            if (ctor == null) {
                logger.error("OngoingActivityChipsViewModel constructor not found")
                return
            }
            hookWithId(ctor, "zui_sr_chip_vm_ctor") { chain ->
                val prev = inChipsViewModelInit.get() ?: 0
                inChipsViewModelInit.set(prev + 1)
                try {
                    chain.proceed()
                } finally {
                    if (prev == 0) {
                        inChipsViewModelInit.remove()
                    } else {
                        inChipsViewModelInit.set(prev)
                    }
                }
            }
            logger.info("Hooked OngoingActivityChipsViewModel constructor")
        } catch (t: Throwable) {
            logger.error("Failed to hook OngoingActivityChipsViewModel constructor", t)
        }
    }

    private fun hookFeaturesInteractor(cl: ClassLoader) {
        val featuresClass = try {
            cl.loadClass("com.android.systemui.screencapture.record.domain.interactor.ScreenCaptureRecordFeaturesInteractor")
        } catch (t: Throwable) {
            logger.error("Failed to load ScreenCaptureRecordFeaturesInteractor", t)
            return
        }

        try {
            val isLargeScreenMethod = findMethod(featuresClass, "isLargeScreenScreencaptureEnabled")
            hookWithId(isLargeScreenMethod, "zui_sr_chip_large_screen_bypass") { chain ->
                if (isEnabled() && (inChipsViewModelInit.get() ?: 0) > 0) {
                    logger.debug("Bypassing isLargeScreenScreencaptureEnabled during OngoingActivityChipsViewModel init")
                    false
                } else {
                    chain.proceed()
                }
            }
            logger.info("Hooked ScreenCaptureRecordFeaturesInteractor.isLargeScreenScreencaptureEnabled")
        } catch (t: Throwable) {
            logger.error("Failed to hook isLargeScreenScreencaptureEnabled", t)
        }

        try {
            val showToolbarMethod = findMethod(featuresClass, "getShouldShowNewRecordingToolbar")
            hookWithId(showToolbarMethod, "zui_sr_chip_toolbar_bypass") { chain ->
                if (isEnabled() && isZuiRecording.get() && isCalledFromScreenRecordChipViewModel()) {
                    logger.debug("Routing ScreenRecordChipViewModel click to EndScreenRecordingDialogDelegate")
                    false
                } else {
                    chain.proceed()
                }
            }
            logger.info("Hooked ScreenCaptureRecordFeaturesInteractor.getShouldShowNewRecordingToolbar")
        } catch (t: Throwable) {
            logger.error("Failed to hook getShouldShowNewRecordingToolbar", t)
        }
    }

    private fun hookScreenRecordChipInteractorInit(cl: ClassLoader) {
        try {
            val interactorClass = cl.loadClass("com.android.systemui.statusbar.chips.screenrecord.domain.interactor.ScreenRecordChipInteractor")
            val repoInterface = cl.loadClass("com.android.systemui.screenrecord.data.repository.ScreenRecordRepository")
            val ctor = interactorClass.declaredConstructors.firstOrNull { c ->
                c.parameterTypes.any { it == repoInterface }
            }
            if (ctor == null) {
                logger.error("ScreenRecordChipInteractor constructor with ScreenRecordRepository not found")
                return
            }
            val repoArgIndex = ctor.parameterTypes.indexOfFirst { it == repoInterface }

            val getScreenRecordStateMethod = repoInterface.getMethod("getScreenRecordState")
            val doingNothing = cl.loadClass(MODEL_DOING_NOTHING_CLASS).getField("INSTANCE").get(null)
            val recording = cl.loadClass(MODEL_RECORDING_CLASS).getField("INSTANCE").get(null)
            val mutableStateFlowMethod = cl.loadClass("kotlinx.coroutines.flow.StateFlowKt")
                .getDeclaredMethod("MutableStateFlow", Any::class.java)
                .apply { isAccessible = true }
            val setValueMethod = cl.loadClass("kotlinx.coroutines.flow.StateFlowImpl")
                .getMethod("setValue", Any::class.java)
            val flowClass = cl.loadClass("kotlinx.coroutines.flow.Flow")
            val function3Class = cl.loadClass("kotlin.jvm.functions.Function3")
            val flowKtClass = cl.loadClass("kotlinx.coroutines.flow.FlowKt")
            val flowCombineMethod = resolveFlowCombineMethod(flowKtClass, flowClass, function3Class)
            if (flowCombineMethod == null) {
                logger.error("FlowKt.flowCombine(Flow, Flow, Function3) not found")
                return
            }

            hookWithId(ctor, "zui_sr_chip_interactor_ctor") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val args = chain.args.toMutableList()
                val origRepo = args.getOrNull(repoArgIndex) ?: return@hookWithId chain.proceed()

                val stateFlow = mutableStateFlowMethod.invoke(null, doingNothing)
                zuiStateFlow = stateFlow
                stateFlowSetValue = setValueMethod
                doingNothingModel = doingNothing
                recordingModel = recording

                val combineTransform = Proxy.newProxyInstance(cl, arrayOf(function3Class)) { proxy, method, mArgs ->
                    handleObjectMethod(proxy, method, mArgs, "ZuiScreenRecordCombineTransform")?.let {
                        return@newProxyInstance it
                    }
                    if (method.name == "invoke" && mArgs != null && mArgs.size >= 2) {
                        val origModel = mArgs[0]
                        val zuiModel = mArgs[1]
                        if (zuiModel === recording) recording else origModel
                    } else {
                        null
                    }
                }

                val origFlow = getScreenRecordStateMethod.invoke(origRepo)
                val combinedFlow = flowCombineMethod.invoke(null, origFlow, stateFlow, combineTransform)

                val repoProxy = Proxy.newProxyInstance(cl, arrayOf(repoInterface)) { proxy, method, mArgs ->
                    handleObjectMethod(proxy, method, mArgs, "ZuiScreenRecordRepositoryProxy")?.let {
                        return@newProxyInstance it
                    }
                    when (method.name) {
                        "getScreenRecordState" -> combinedFlow
                        "stopRecording" -> {
                            val activeZui = isZuiRecording.get() ||
                                readCurrentScreenRecordState(resolveApplicationContext()) == STATE_RECORDING
                            if (activeZui) {
                                sendStopZuiRecordingBroadcast()
                                null
                            } else {
                                method.invoke(origRepo, *(mArgs ?: emptyArray()))
                            }
                        }
                        else -> method.invoke(origRepo, *(mArgs ?: emptyArray()))
                    }
                }

                ensureObserverRegistered(0)
                args[repoArgIndex] = repoProxy
                chain.proceed(args.toTypedArray())
            }
            logger.info("Hooked ScreenRecordChipInteractor constructor")
        } catch (t: Throwable) {
            logger.error("Failed to hook ScreenRecordChipInteractor constructor", t)
        }
    }

    private fun resolveFlowCombineMethod(
        flowKtClass: Class<*>,
        flowClass: Class<*>,
        function3Class: Class<*>
    ): Method? {
        try {
            return flowKtClass.getDeclaredMethod("flowCombine", flowClass, flowClass, function3Class)
                .apply { isAccessible = true }
        } catch (_: Throwable) {}
        return flowKtClass.declaredMethods.firstOrNull { m ->
            Modifier.isStatic(m.modifiers) &&
                m.parameterTypes.size == 3 &&
                m.parameterTypes[0] == flowClass &&
                m.parameterTypes[1] == flowClass &&
                m.parameterTypes[2] == function3Class &&
                flowClass.isAssignableFrom(m.returnType)
        }?.apply { isAccessible = true }
    }

    private fun handleObjectMethod(
        proxy: Any,
        method: Method,
        args: Array<Any?>?,
        label: String
    ): Any? {
        if (method.declaringClass != Any::class.java) return null
        return when (method.name) {
            "equals" -> proxy === args?.getOrNull(0)
            "hashCode" -> System.identityHashCode(proxy)
            "toString" -> label
            else -> null
        }
    }

    private fun isCalledFromScreenRecordChipViewModel(): Boolean {
        return try {
            val stack = Throwable().stackTrace
            val limit = minOf(stack.size, MAX_CALLER_SCAN_DEPTH)
            for (i in 0 until limit) {
                val className = stack[i].className
                if (className == "com.android.systemui.statusbar.chips.screenrecord.ui.viewmodel.ScreenRecordChipViewModel" || className.startsWith(CHIP_VM_INNER_PREFIX)) {
                    return true
                }
            }
            false
        } catch (t: Throwable) {
            logger.error("Stack inspection failed in getShouldShowNewRecordingToolbar", t)
            false
        }
    }

    private fun ensureObserverRegistered(attempt: Int) {
        if (!observerRegistered.compareAndSet(false, true)) return
        val ctx = resolveApplicationContext()
        if (ctx == null) {
            observerRegistered.set(false)
            if (attempt < MAX_OBSERVER_RETRY) {
                Handler(Looper.getMainLooper()).postDelayed(
                    { ensureObserverRegistered(attempt + 1) },
                    OBSERVER_RETRY_DELAY_MS
                )
            } else {
                logger.warn("Application context unavailable; screenrecordstate observer not registered")
            }
            return
        }

        try {
            val uri = Settings.System.getUriFor(SETTINGS_KEY_SCREENRECORD_STATE)
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    syncZuiRecordingState(ctx)
                }
            }
            registerObserverForAllUsers(ctx.contentResolver, uri, observer)
            syncZuiRecordingState(ctx)
            logger.info("Registered screenrecordstate observer")
        } catch (t: Throwable) {
            observerRegistered.set(false)
            logger.error("Failed to register screenrecordstate observer", t)
        }
    }

    private fun registerObserverForAllUsers(
        resolver: ContentResolver,
        uri: Uri,
        observer: ContentObserver
    ) {
        val registered = runCatching {
            val method = ContentResolver::class.java.getMethod(
                "registerContentObserver",
                Uri::class.java,
                Boolean::class.javaPrimitiveType,
                ContentObserver::class.java,
                Int::class.javaPrimitiveType
            )
            method.invoke(resolver, uri, false, observer, USER_ALL)
        }.isSuccess
        if (!registered) {
            resolver.registerContentObserver(uri, false, observer)
        }
    }

    private fun syncZuiRecordingState(context: Context) {
        val state = readCurrentScreenRecordState(context)
        val recordingNow = state == STATE_RECORDING
        // Update flag strictly before emitting Recording so ViewModel sees it on getShouldShowNewRecordingToolbar().
        val prev = isZuiRecording.getAndSet(recordingNow)
        val targetModel = if (recordingNow) recordingModel else doingNothingModel
        val flow = zuiStateFlow
        val setter = stateFlowSetValue
        if (flow != null && setter != null && targetModel != null) {
            try {
                setter.invoke(flow, targetModel)
            } catch (t: Throwable) {
                logger.error("Failed to update zuiStateFlow", t)
            }
        }
        if (prev != recordingNow) {
            logger.debug("ZUI screenrecordstate=$state -> recording=$recordingNow")
        }
    }

    private fun resolveApplicationContext(): Context? {
        appContext?.let { return it }
        val resolved = runCatching {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            activityThreadClass.getMethod("currentApplication").invoke(null) as? Context
        }.getOrNull()?.applicationContext
        if (resolved != null) {
            appContext = resolved
        }
        return resolved
    }

    private fun getCurrentUserId(): Int = runCatching {
        ActivityManager::class.java.getMethod("getCurrentUser").invoke(null) as? Int
    }.getOrNull() ?: 0

    private fun readCurrentScreenRecordState(context: Context?): Int {
        if (context == null) return -1
        val resolver = context.contentResolver
        return runCatching {
            val method = Settings.System::class.java.getMethod(
                "getIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(null, resolver, SETTINGS_KEY_SCREENRECORD_STATE, -1, getCurrentUserId()) as Int
        }.getOrElse {
            runCatching {
                Settings.System.getInt(resolver, SETTINGS_KEY_SCREENRECORD_STATE, -1)
            }.getOrDefault(-1)
        }
    }

    private fun sendStopZuiRecordingBroadcast() {
        val ctx = resolveApplicationContext()
        if (ctx == null) {
            logger.error("Cannot send stopVideoCapture broadcast: context is null")
            return
        }
        val intent = Intent("control_center_stopVideoCapture")
            .setPackage(ScopeKeys.SYSTEM_UI.packageName)
            .putExtra("toastMessage", "")
        val sentAsUser = runCatching {
            val userHandle = UserHandle::class.java
                .getMethod("of", Int::class.javaPrimitiveType)
                .invoke(null, getCurrentUserId()) as UserHandle
            val sendMethod = Context::class.java.getMethod(
                "sendBroadcastAsUser",
                Intent::class.java,
                UserHandle::class.java
            )
            sendMethod.invoke(ctx, intent, userHandle)
        }.isSuccess
        if (!sentAsUser) {
            ctx.sendBroadcast(intent)
        }
        logger.debug("Sent control_center_stopVideoCapture broadcast")
    }

    companion object {
        private const val CHIP_VM_INNER_PREFIX =
            $$"com.android.systemui.statusbar.chips.screenrecord.ui.viewmodel.ScreenRecordChipViewModel$"
        private const val MODEL_DOING_NOTHING_CLASS =
            $$"com.android.systemui.screenrecord.data.model.ScreenRecordModel$DoingNothing"
        private const val MODEL_RECORDING_CLASS =
            $$"com.android.systemui.screenrecord.data.model.ScreenRecordModel$Recording"

        private const val SETTINGS_KEY_SCREENRECORD_STATE = "screenrecordstate"
        private const val STATE_RECORDING = 1
        private const val USER_ALL = -1
        private const val MAX_CALLER_SCAN_DEPTH = 16
        private const val MAX_OBSERVER_RETRY = 10
        private const val OBSERVER_RETRY_DELAY_MS = 500L

    }
}
