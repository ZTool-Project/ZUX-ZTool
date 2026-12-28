package com.qimian233.ztool.hook.modules.systemframework.input

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ResolveInfo
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Message
import android.os.Parcel
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.OptionalInt
import java.util.function.Consumer

// See docs/research/lenovo_keyboard_input_pipeline_audit.md.

/**
 * Unregisters Freewrite's hidden `HandwritingIme` from `InputMethodManagerService` and routes
 * stylus handwriting sessions directly to `com.lenovo.penservice` without switching IMEs.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
class PreventFreewriteImeHijackHook : SystemHookModule(PreferenceKeys.PREVENT_FREEWRITE_IME_HIJACK) {

    @Volatile
    private var active: Boolean = true

    @Volatile
    private var healedInitialState: Boolean = false

    @Volatile
    private var hwServiceInstance: Any? = null

    @Volatile
    private var immsInstance: Any? = null

    @Volatile
    private var bridgeClient: IBinder? = null

    @Volatile
    private var bridgeClientPid: Int = -1

    @Volatile
    private var bridgeDeathRecipient: IBinder.DeathRecipient? = null

    @Volatile
    private var activeSessionRequestId: Int = -1

    @Volatile
    private var sessionOrToolbarActive: Boolean = false

    @Volatile
    private var latestCursorAnchorInfo: CursorAnchorInfo? = null

    private val clientLock = Any()

    // ZuiHandWritingService reflection handles
    private var hwContextField: Field? = null
    private var hwSwitchField: Field? = null
    private var hwInterceptFingerField: Field? = null
    private var hwReadTestModeMethod: Method? = null
    private var hwGetBackupImeMethod: Method? = null

    // InputMethodManagerService & HandwritingModeController reflection handles
    private var imfLockClass: Class<*>? = null
    private var userHandleGetUserIdMethod: Method? = null
    private var immsHandlerField: Field? = null
    private var immsCurrentUserIdField: Field? = null
    private var immsHwControllerField: Field? = null
    private var immsResolveUserIdMethod: Method? = null
    private var immsCanInteractMethod: Method? = null
    private var immsHasStylusMethod: Method? = null
    private var immsGetUserDataMethod: Method? = null
    private var immsGetBindingControllerMethod: Method? = null
    private var immsScheduleResetHwMethod: Method? = null
    private var immsResetHwLockedMethod: Method? = null
    private var immsCreateStatsTokenMethod: Method? = null
    private var immsShowCurrentInputMethod: Method? = null
    private var immsPostSettingUpdatedMethod: Method? = null

    private var hwCtrlGetRequestIdMethod: Method? = null
    private var hwCtrlIsGestureOngoingMethod: Method? = null
    private var hwCtrlHasOngoingSessionMethod: Method? = null
    private var hwCtrlClearDelegationMethod: Method? = null
    private var hwCtrlSetInkInitMethod: Method? = null
    private var hwCtrlInitSpyMethod: Method? = null
    private var hwCtrlStartSessionMethod: Method? = null

    private var sessionGetRequestIdMethod: Method? = null
    private var sessionGetChannelMethod: Method? = null
    private var sessionGetEventsMethod: Method? = null

    private var userDataBindingControllerField: Field? = null
    private var userDataBindingStateField: Field? = null
    private var userDataCurIcField: Field? = null
    private var userDataCurEditorInfoField: Field? = null
    private var bindingStateFocusedWindowField: Field? = null
    private var bcGetCurImeMethod: Method? = null
    private var bcGetCurDisplayIdMethod: Method? = null

    private var icHeaderCtor: Constructor<*>? = null
    private var androidFutureCtor: Constructor<*>? = null
    private var remoteIcRequestCursorUpdatesMethod: Method? = null

    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun handleSystemServerStarting(param: SystemServerStartingParam) {
        active = isEnabled()
        registerPreferenceObserver()

        val classLoader = param.classLoader
        installHandwritingServiceHooks(classLoader)
        installImmsHooks(classLoader)
    }

    private fun registerPreferenceObserver() {
        try {
            val prefs = remotePreferences
            val keyName = PreferenceKeys.PREVENT_FREEWRITE_IME_HIJACK.name
            val defaultVal = PreferenceKeys.PREVENT_FREEWRITE_IME_HIJACK.default
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                if (key == null || key == keyName) {
                    val nowActive = runCatching {
                        sharedPrefs.getBoolean(keyName, defaultVal)
                    }.getOrDefault(active)
                    if (nowActive != active) {
                        active = nowActive
                        onActiveChanged(nowActive)
                    }
                }
            }
            prefListener = listener
            prefs.registerOnSharedPreferenceChangeListener(listener)
        } catch (_: Throwable) {}
    }

    private fun onActiveChanged(nowActive: Boolean) {
        if (nowActive) {
            healedInitialState = false
            healAndScrubImeOnce(hwServiceInstance)
        } else {
            notifyClientInputClosed()
        }
        refreshImmsMethodListAndSpy()
    }

    private fun installHandwritingServiceHooks(classLoader: ClassLoader) {
        val hwClass = try {
            classLoader.loadClass("com.zui.server.input.handwriting.ZuiHandWritingService")
        } catch (_: ClassNotFoundException) {
            logger.warn("ZuiHandWritingService absent on this firmware; skipping Freewrite hooks")
            return
        }

        hwContextField = runCatching { findField(hwClass, "mContext") }.getOrNull()
        hwSwitchField = runCatching { findField(hwClass, "mHandwritingSwitch") }.getOrNull()
        hwInterceptFingerField = runCatching { findField(hwClass, "mInterceptFinger") }.getOrNull()
        hwReadTestModeMethod = runCatching { findMethod(hwClass, "readTestModeEnabledSysProp") }.getOrNull()
        hwGetBackupImeMethod = runCatching { findMethod(hwClass, "getBackupDefaultIme") }.getOrNull()

        runCatching {
            val ctor = hwClass.getDeclaredConstructor(Context::class.java)
            hookWithId(ctor, "prevent_freewrite_hw_ctor") { chain ->
                val result = chain.proceed()
                val instance = chain.thisObject
                hwServiceInstance = instance
                if (active) {
                    healAndScrubImeOnce(instance)
                }
                result
            }
        }.onFailure {
            logger.warn("ZuiHandWritingService(Context) constructor hook skipped: ${it.message}")
        }

        try {
            val onTransactMethod = findMethod(
                hwClass,
                "onTransact",
                Int::class.javaPrimitiveType,
                Parcel::class.java,
                Parcel::class.java,
                Int::class.javaPrimitiveType
            )
            hookWithId(onTransactMethod, "prevent_freewrite_hw_transact") { chain ->
                val code = chain.args[0] as Int
                if (code != FreewriteBridgeProtocol.TX_REGISTER_CLIENT &&
                    code != FreewriteBridgeProtocol.TX_FINISH_SESSION
                ) {
                    return@hookWithId chain.proceed()
                }
                if (Binder.getCallingUid() != Process.SYSTEM_UID) {
                    return@hookWithId chain.proceed()
                }
                hwServiceInstance = chain.thisObject
                val data = chain.args[1] as Parcel
                val reply = chain.args[2] as? Parcel
                handleBridgeTransaction(code, data, reply)
            }

            val isLenovoEnableMethod = findMethod(hwClass, "isLenovoHandwritingEnable")
            hookWithId(isLenovoEnableMethod, "prevent_freewrite_hw_lenovo_enable") { chain ->
                if (!active) return@hookWithId chain.proceed()
                val service = chain.thisObject
                hwServiceInstance = service
                if (!healedInitialState) healAndScrubImeOnce(service)
                isDirectFreewriteReady(service)
            }

            val switchMethod = findMethod(hwClass, "switchToLenovoIme")
            hookWithId(switchMethod, "prevent_freewrite_hw_switch") { chain ->
                if (!active) return@hookWithId chain.proceed()
                if (!healedInitialState) healAndScrubImeOnce(chain.thisObject)
                null
            }

            val prepareMethod = findMethod(hwClass, "prepareLenovoHandwriting")
            hookWithId(prepareMethod, "prevent_freewrite_hw_prepare") { chain ->
                if (!active) return@hookWithId chain.proceed()
                if (!healedInitialState) healAndScrubImeOnce(chain.thisObject)
                null
            }

            val selectImeMethod = findMethod(
                hwClass,
                "selectIme",
                String::class.java,
                Consumer::class.java,
                Consumer::class.java,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(selectImeMethod, "prevent_freewrite_hw_select_ime") { chain ->
                if (!active) return@hookWithId chain.proceed()
                null
            }

            try {
                val tryResetMethod = findMethod(hwClass, "tryToResetIme")
                hookWithId(tryResetMethod, "prevent_freewrite_hw_try_reset") { chain ->
                    if (!active) return@hookWithId chain.proceed()
                    null
                }
            } catch (_: Throwable) {}

            try {
                val isBlockQwerMethod = findMethod(hwClass, "isBlockQWER", String::class.java)
                hookWithId(isBlockQwerMethod, "prevent_freewrite_hw_block_qwer") { chain ->
                    if (active) false else chain.proceed()
                }
            } catch (_: Throwable) {}

            try {
                val useNewInkWinMethod = findMethod(hwClass, "useNewInkWin")
                hookWithId(useNewInkWinMethod, "prevent_freewrite_hw_use_new_ink") { chain ->
                    if (active) false else chain.proceed()
                }
            } catch (_: Throwable) {}

            val setInterceptFingerMethod = findMethod(
                hwClass,
                "setInterceptFinger",
                Boolean::class.javaPrimitiveType
            )
            hookWithId(setInterceptFingerMethod, "prevent_freewrite_hw_intercept_finger") { chain ->
                if (!active) return@hookWithId chain.proceed()
                chain.proceed(arrayOf<Any?>(false))
            }

            val setHwEnabledMethod = findMethod(
                hwClass,
                "setHwEnabled",
                Int::class.javaPrimitiveType
            )
            hookWithId(setHwEnabledMethod, "prevent_freewrite_hw_set_enabled") { chain ->
                if (!active) return@hookWithId chain.proceed()
                val mode = chain.args[0] as Int
                if (mode == CALL_SOFT_KBD_BY_PENSERVICE_ICON) {
                    sessionOrToolbarActive = false
                    showActiveSoftKeyboardOnImms()
                }
                null
            }

            try {
                val statusChangedMethod = findMethod(hwClass, "onHandwritingStatusChanged")
                hookWithId(statusChangedMethod, "prevent_freewrite_hw_status_changed") { chain ->
                    val result = chain.proceed()
                    if (active) {
                        val service = chain.thisObject
                        hwServiceInstance = service
                        if (!isFreewriteSwitchOn(service)) {
                            notifyClientInputClosed()
                        }
                        scheduleResetStylusHandwritingOnImms()
                    }
                    result
                }
            } catch (_: Throwable) {}

            try {
                val icClosedMethod = findMethod(hwClass, "onInputConnectionClosed")
                hookWithId(icClosedMethod, "prevent_freewrite_hw_ic_closed") { chain ->
                    val result = chain.proceed()
                    if (active && sessionOrToolbarActive) {
                        notifyClientInputClosed()
                    }
                    result
                }
            } catch (_: Throwable) {}

            logger.info("Installed ZuiHandWritingService direct Freewrite bridge hooks")
        } catch (t: Throwable) {
            logger.error("Failed to install ZuiHandWritingService bridge hooks", t)
        }
    }

    private fun installImmsHooks(classLoader: ClassLoader) {
        val immsClass = try {
            classLoader.loadClass("com.android.server.inputmethod.InputMethodManagerService")
        } catch (t: Throwable) {
            logger.error("Failed to load InputMethodManagerService", t)
            return
        }

        resolveImmsReflection(classLoader, immsClass)

        runCatching {
            val filterMethod = findMethod(
                immsClass,
                "filterInputMethodServices",
                List::class.java,
                Context::class.java,
                List::class.java
            )
            hookWithId(filterMethod, "prevent_freewrite_filter_imes") { chain ->
                if (!active) return@hookWithId chain.proceed()
                val rawServices = chain.args[2] as? List<*> ?: return@hookWithId chain.proceed()
                val hasPenIme = rawServices.any {
                    (it as? ResolveInfo)?.serviceInfo?.packageName == FreewriteBridgeProtocol.LENOVO_PEN_PACKAGE
                }
                if (!hasPenIme) return@hookWithId chain.proceed()
                val filtered = rawServices.filterNot {
                    (it as? ResolveInfo)?.serviceInfo?.packageName == FreewriteBridgeProtocol.LENOVO_PEN_PACKAGE
                }
                chain.proceed(arrayOf(chain.args[0], chain.args[1], filtered))
            }
        }.onFailure {
            logger.error("Failed to hook IMMS.filterInputMethodServices", it)
        }

        try {
            val systemRunningMethod = immsClass.declaredMethods.firstOrNull {
                it.name == "systemRunning"
            }
            if (systemRunningMethod != null) {
                systemRunningMethod.isAccessible = true
                hookWithId(systemRunningMethod, "prevent_freewrite_imms_system_running") { chain ->
                    immsInstance = chain.thisObject
                    val result = chain.proceed()
                    if (active) {
                        healAndScrubImeOnce(hwServiceInstance)
                        scheduleResetStylusHandwritingOnImms()
                    }
                    result
                }
            }
        } catch (_: Throwable) {}

        try {
            val isEnableMethod = findMethod(immsClass, "isLenovoHandwritingEnable")
            hookWithId(isEnableMethod, "prevent_freewrite_imms_enable") { chain ->
                immsInstance = chain.thisObject
                if (active) false else chain.proceed()
            }
        } catch (_: Throwable) {}

        runCatching {
            val attachMethod = findMethod(
                immsClass,
                "attachNewInputLocked",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            hookWithId(attachMethod, "prevent_freewrite_imms_attach_input") { chain ->
                val imms = chain.thisObject
                immsInstance = imms
                val result = chain.proceed()
                if (isDirectFreewriteReady(hwServiceInstance)) {
                    try {
                        val hwCtrl = immsHwControllerField?.get(imms)
                        if (hwCtrl != null) {
                            hwCtrlSetInkInitMethod?.invoke(hwCtrl, null)
                            val reqId = hwCtrlGetRequestIdMethod?.invoke(hwCtrl) as? OptionalInt
                            if (reqId == null || !reqId.isPresent) {
                                immsScheduleResetHwMethod?.invoke(imms)
                            }
                        }
                    } catch (_: Throwable) {}
                }
                result
            }
        }.onFailure {
            logger.warn("IMMS.attachNewInputLocked hook skipped: ${it.message}")
        }

        runCatching {
            val handleMsgMethod = findMethod(immsClass, "handleMessage", Message::class.java)
            hookWithId(handleMsgMethod, "prevent_freewrite_imms_handle_msg") { chain ->
                val msg = chain.args[0] as? Message ?: return@hookWithId chain.proceed()
                if (msg.what != MSG_RESET_STYLUS_HANDWRITING || !isDirectFreewriteReady(hwServiceInstance)) {
                    return@hookWithId chain.proceed()
                }
                val imms = chain.thisObject
                immsInstance = imms
                val lock = imfLockClass ?: return@hookWithId chain.proceed()
                val armed = runCatching {
                    synchronized(lock) {
                        val userId = immsCurrentUserIdField?.getInt(imms) ?: return@synchronized false
                        val bc = immsGetBindingControllerMethod?.invoke(imms, userId)
                            ?: return@synchronized false
                        val curIme = bcGetCurImeMethod?.invoke(bc)
                        val hasStylus = immsHasStylusMethod?.invoke(imms) as? Boolean ?: false
                        val hwCtrl = immsHwControllerField?.get(imms) ?: return@synchronized false
                        if (curIme != null && hasStylus) {
                            hwCtrlSetInkInitMethod?.invoke(hwCtrl, null)
                            val displayId = bcGetCurDisplayIdMethod?.invoke(bc) as? Int ?: 0
                            hwCtrlInitSpyMethod?.invoke(hwCtrl, displayId)
                            true
                        } else {
                            false
                        }
                    }
                }.getOrDefault(false)
                if (armed) true else chain.proceed()
            }
        }.onFailure {
            logger.error("Failed to hook IMMS.handleMessage", it)
        }

        runCatching {
            val clientClass = classLoader.loadClass("com.android.internal.inputmethod.IInputMethodClient")
            val cbClass = classLoader.loadClass(
                "com.android.internal.inputmethod.IConnectionlessHandwritingCallback"
            )
            val startHwMethod = findMethod(
                immsClass,
                "startStylusHandwriting",
                clientClass,
                Boolean::class.javaPrimitiveType,
                cbClass,
                CursorAnchorInfo::class.java,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(startHwMethod, "prevent_freewrite_imms_start_hw") { chain ->
                val imms = chain.thisObject
                immsInstance = imms
                if (!isDirectFreewriteReady(hwServiceInstance) || chain.args[2] != null) {
                    return@hookWithId chain.proceed()
                }
                startDirectFreewriteSession(
                    imms = imms,
                    client = chain.args[0],
                    delegated = chain.args[1] as Boolean,
                    anchorFromCall = chain.args[3] as? CursorAnchorInfo
                )
            }
        }.onFailure {
            logger.error("Failed to hook IMMS.startStylusHandwriting", it)
        }

        runCatching {
            val updateAnchorMethod = findMethod(
                immsClass,
                "updateCursorAnchorInfo",
                CursorAnchorInfo::class.java
            )
            hookWithId(updateAnchorMethod, "prevent_freewrite_imms_cursor_anchor") { chain ->
                val result = chain.proceed()
                val info = chain.args[0] as? CursorAnchorInfo
                if (info != null) {
                    latestCursorAnchorInfo = info
                    if (active && sessionOrToolbarActive) {
                        sendCursorAnchorToClient(info)
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("IMMS.updateCursorAnchorInfo hook skipped: ${it.message}")
        }

        logger.info("Installed IMMS direct Freewrite hooks")
    }

    private fun resolveImmsReflection(classLoader: ClassLoader, immsClass: Class<*>) {
        runCatching {
            userHandleGetUserIdMethod = runCatching {
                UserHandle::class.java.getMethod("getUserId", Int::class.javaPrimitiveType)
            }.getOrNull()
            imfLockClass = classLoader.loadClass("com.android.server.inputmethod.ImfLock")
            immsHandlerField = findField(immsClass, "mHandler")
            immsCurrentUserIdField = findField(immsClass, "mCurrentImeUserId")
            immsHwControllerField = findField(immsClass, "mHwController")
            immsResolveUserIdMethod = findMethod(
                immsClass,
                "resolveImeUserIdLocked",
                Int::class.javaPrimitiveType
            )
            val clientClass = classLoader.loadClass("com.android.internal.inputmethod.IInputMethodClient")
            val tokenClass = classLoader.loadClass("android.view.inputmethod.ImeTracker\$Token")
            immsCanInteractMethod = findMethod(
                immsClass,
                "canInteractWithImeLocked",
                Int::class.javaPrimitiveType,
                clientClass,
                String::class.java,
                tokenClass,
                Int::class.javaPrimitiveType
            )
            immsHasStylusMethod = findMethod(immsClass, "hasSupportedStylusLocked")
            immsGetUserDataMethod = findMethod(immsClass, "getUserData", Int::class.javaPrimitiveType)
            immsGetBindingControllerMethod = findMethod(
                immsClass,
                "getInputMethodBindingController",
                Int::class.javaPrimitiveType
            )
            immsScheduleResetHwMethod = findMethod(immsClass, "scheduleResetStylusHandwriting")
            immsResetHwLockedMethod = findMethod(
                immsClass,
                "resetStylusHandwritingLocked",
                Int::class.javaPrimitiveType
            )
            immsCreateStatsTokenMethod = findMethod(
                immsClass,
                "createStatsTokenForFocusedClient",
                Boolean::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            immsShowCurrentInputMethod = findMethod(
                immsClass,
                "showCurrentInputInternal",
                IBinder::class.java,
                tokenClass,
                Boolean::class.javaPrimitiveType
            )
            immsPostSettingUpdatedMethod = runCatching {
                findMethod(
                    immsClass,
                    "postInputMethodSettingUpdatedLocked",
                    Boolean::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                )
            }.getOrNull()

            val hwCtrlClass = classLoader.loadClass(
                "com.android.server.inputmethod.HandwritingModeController"
            )
            hwCtrlGetRequestIdMethod = findMethod(hwCtrlClass, "getCurrentRequestId")
            hwCtrlIsGestureOngoingMethod = findMethod(hwCtrlClass, "isStylusGestureOngoing")
            hwCtrlHasOngoingSessionMethod = findMethod(hwCtrlClass, "hasOngoingStylusHandwritingSession")
            hwCtrlClearDelegationMethod = findMethod(hwCtrlClass, "clearPendingHandwritingDelegation")
            hwCtrlSetInkInitMethod = findMethod(hwCtrlClass, "setInkWindowInitializer", Runnable::class.java)
            hwCtrlInitSpyMethod = findMethod(
                hwCtrlClass,
                "initializeHandwritingSpy",
                Int::class.javaPrimitiveType
            )
            hwCtrlStartSessionMethod = findMethod(
                hwCtrlClass,
                "startHandwritingSession",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                IBinder::class.java
            )

            val sessionClass = classLoader.loadClass(
                "com.android.server.inputmethod.HandwritingModeController\$HandwritingSession"
            )
            sessionGetRequestIdMethod = findMethod(sessionClass, "getRequestId")
            sessionGetChannelMethod = findMethod(sessionClass, "getHandwritingChannel")
            sessionGetEventsMethod = findMethod(sessionClass, "getRecordedEvents")

            val userDataClass = classLoader.loadClass("com.android.server.inputmethod.UserData")
            userDataBindingControllerField = findField(userDataClass, "mBindingController")
            userDataBindingStateField = findField(userDataClass, "mImeBindingState")
            userDataCurIcField = findField(userDataClass, "mCurInputConnection")
            userDataCurEditorInfoField = findField(userDataClass, "mCurEditorInfo")

            val bindingStateClass = classLoader.loadClass("com.android.server.inputmethod.ImeBindingState")
            bindingStateFocusedWindowField = findField(bindingStateClass, "mFocusedWindow")

            val bcClass = classLoader.loadClass(
                "com.android.server.inputmethod.InputMethodBindingController"
            )
            bcGetCurImeMethod = findMethod(bcClass, "getCurIme")
            bcGetCurDisplayIdMethod = findMethod(bcClass, "getCurDisplayId")

            val headerClass = classLoader.loadClass(
                "com.android.internal.inputmethod.InputConnectionCommandHeader"
            )
            icHeaderCtor = headerClass.getDeclaredConstructor(Int::class.javaPrimitiveType).apply {
                isAccessible = true
            }
            val futureClass = classLoader.loadClass("com.android.internal.infra.AndroidFuture")
            androidFutureCtor = futureClass.getDeclaredConstructor().apply {
                isAccessible = true
            }
            val remoteIcClass = classLoader.loadClass(
                "com.android.internal.inputmethod.IRemoteInputConnection"
            )
            remoteIcRequestCursorUpdatesMethod = findMethod(
                remoteIcClass,
                "requestCursorUpdates",
                headerClass,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                futureClass
            )
        }.onFailure {
            logger.error("Failed to resolve IMMS reflection handles", it)
        }
    }

    private fun handleBridgeTransaction(code: Int, data: Parcel, reply: Parcel?): Boolean {
        return when (code) {
            FreewriteBridgeProtocol.TX_REGISTER_CLIENT -> {
                data.enforceInterface(FreewriteBridgeProtocol.DESCRIPTOR)
                val client = data.readStrongBinder()
                val pid = data.readInt()
                registerBridgeClient(client, pid)
                reply?.writeNoException()
                reply?.writeInt(1)
                true
            }
            FreewriteBridgeProtocol.TX_FINISH_SESSION -> {
                data.enforceInterface(FreewriteBridgeProtocol.DESCRIPTOR)
                val requestId = data.readInt()
                val toolbarDismissed = data.readInt() != 0
                if (activeSessionRequestId == requestId || requestId < 0) {
                    activeSessionRequestId = -1
                }
                if (toolbarDismissed) {
                    sessionOrToolbarActive = false
                }
                finishSessionOnImms(requestId)
                reply?.writeNoException()
                true
            }
            else -> false
        }
    }

    private fun registerBridgeClient(client: IBinder?, pid: Int) {
        synchronized(clientLock) {
            val oldClient = bridgeClient
            val oldRecipient = bridgeDeathRecipient
            if (oldClient != null && oldRecipient != null) {
                try { oldClient.unlinkToDeath(oldRecipient, 0) } catch (_: Throwable) {}
            }
            bridgeClient = client
            bridgeClientPid = if (client != null) pid else -1
            bridgeDeathRecipient = null
            if (client != null) {
                val recipient = IBinder.DeathRecipient {
                    synchronized(clientLock) {
                        if (bridgeClient === client) {
                            bridgeClient = null
                            bridgeClientPid = -1
                            bridgeDeathRecipient = null
                            activeSessionRequestId = -1
                            sessionOrToolbarActive = false
                        }
                    }
                    scheduleResetStylusHandwritingOnImms()
                }
                if (runCatching { client.linkToDeath(recipient, 0) }.isSuccess) {
                    bridgeDeathRecipient = recipient
                } else {
                    bridgeClient = null
                    bridgeClientPid = -1
                }
            }
        }
        logger.info("Registered PenService direct Freewrite client (pid=$pid)")
        scheduleResetStylusHandwritingOnImms()
    }

    private fun startDirectFreewriteSession(
        imms: Any,
        client: Any?,
        delegated: Boolean,
        anchorFromCall: CursorAnchorInfo?
    ): Boolean {
        val lock = imfLockClass ?: return false
        val targetClient = bridgeClient ?: return false
        val targetPid = bridgeClientPid
        if (targetPid <= 0 || !targetClient.isBinderAlive) return false

        val callingUid = Binder.getCallingUid()
        val callingUserId = runCatching {
            userHandleGetUserIdMethod?.invoke(null, callingUid) as? Int
        }.getOrNull() ?: (callingUid / PER_USER_UID_RANGE)

        var sessionRequestId = -1
        var sessionDisplayId = 0
        var handwritingChannel: Any? = null
        var recordedEvents: List<*>? = null
        var remoteIcBinder: IBinder? = null
        var editorInfo: EditorInfo? = null
        var cursorAnchor: CursorAnchorInfo? = null

        val started = runCatching {
            synchronized(lock) {
                val imeUserId = immsResolveUserIdMethod?.invoke(imms, callingUserId) as? Int
                    ?: return@synchronized false
                val hwCtrl = immsHwControllerField?.get(imms) ?: return@synchronized false
                if (!delegated) {
                    hwCtrlClearDelegationMethod?.invoke(hwCtrl)
                }
                val canInteract = immsCanInteractMethod?.invoke(
                    imms,
                    callingUid,
                    client,
                    "startStylusHandwriting",
                    null,
                    imeUserId
                ) as? Boolean ?: false
                if (!canInteract) return@synchronized false

                val hasStylus = immsHasStylusMethod?.invoke(imms) as? Boolean ?: false
                if (!hasStylus) return@synchronized false

                val token = Binder.clearCallingIdentity()
                try {
                    val optReqId = hwCtrlGetRequestIdMethod?.invoke(hwCtrl) as? OptionalInt
                    if (optReqId == null || !optReqId.isPresent) return@synchronized false
                    if (hwCtrlIsGestureOngoingMethod?.invoke(hwCtrl) as? Boolean != true) {
                        return@synchronized false
                    }
                    if (hwCtrlHasOngoingSessionMethod?.invoke(hwCtrl) as? Boolean == true) {
                        return@synchronized false
                    }

                    val userData = immsGetUserDataMethod?.invoke(imms, imeUserId)
                        ?: return@synchronized false
                    val bindingState = userDataBindingStateField?.get(userData)
                        ?: return@synchronized false
                    val focusedWindow = bindingStateFocusedWindowField?.get(bindingState) as? IBinder
                        ?: return@synchronized false
                    val remoteIc = userDataCurIcField?.get(userData) as? IInterface
                        ?: return@synchronized false
                    val icBinder = remoteIc.asBinder() ?: return@synchronized false
                    val curEditorInfo = userDataCurEditorInfoField?.get(userData) as? EditorInfo
                    val bc = userDataBindingControllerField?.get(userData)
                    val curDisplayId = (bc?.let { bcGetCurDisplayIdMethod?.invoke(it) } as? Int) ?: 0

                    val reqId = optReqId.asInt
                    val hwSession = hwCtrlStartSessionMethod?.invoke(
                        hwCtrl,
                        reqId,
                        targetPid,
                        Process.SYSTEM_UID,
                        focusedWindow
                    ) ?: return@synchronized false

                    sessionRequestId = sessionGetRequestIdMethod?.invoke(hwSession) as? Int ?: reqId
                    sessionDisplayId = curDisplayId
                    handwritingChannel = sessionGetChannelMethod?.invoke(hwSession)
                    recordedEvents = sessionGetEventsMethod?.invoke(hwSession) as? List<*>
                    remoteIcBinder = icBinder
                    editorInfo = curEditorInfo
                    cursorAnchor = anchorFromCall ?: latestCursorAnchorInfo

                    requestCursorUpdatesDirect(remoteIc, curDisplayId)
                    activeSessionRequestId = sessionRequestId
                    sessionOrToolbarActive = true
                    true
                } finally {
                    Binder.restoreCallingIdentity(token)
                }
            }
        }.onFailure {
            logger.error("Failed to start direct Freewrite session in IMMS", it)
        }.getOrDefault(false)

        if (!started || remoteIcBinder == null || handwritingChannel == null) {
            return false
        }

        val delivered = sendStartSessionToClient(
            targetClient = targetClient,
            requestId = sessionRequestId,
            displayId = sessionDisplayId,
            channel = handwritingChannel,
            events = recordedEvents,
            remoteIcBinder = remoteIcBinder,
            editorInfo = editorInfo,
            cursorAnchor = cursorAnchor
        )
        if (!delivered) {
            activeSessionRequestId = -1
            sessionOrToolbarActive = false
            finishSessionOnImms(sessionRequestId)
            return false
        }
        return true
    }

    private fun requestCursorUpdatesDirect(remoteIc: Any, displayId: Int) {
        try {
            val header = icHeaderCtor?.newInstance(WILDCARD_SESSION_ID) ?: return
            val future = androidFutureCtor?.newInstance() ?: return
            remoteIcRequestCursorUpdatesMethod?.invoke(
                remoteIc,
                header,
                CURSOR_UPDATE_MODE_FREEWRITE,
                displayId,
                future
            )
        } catch (_: Throwable) {}
    }

    private fun sendStartSessionToClient(
        targetClient: IBinder,
        requestId: Int,
        displayId: Int,
        channel: Any?,
        events: List<*>?,
        remoteIcBinder: IBinder,
        editorInfo: EditorInfo?,
        cursorAnchor: CursorAnchorInfo?
    ): Boolean {
        val data = Parcel.obtain()
        return try {
            data.writeInterfaceToken(FreewriteBridgeProtocol.DESCRIPTOR)
            data.writeInt(requestId)
            data.writeInt(displayId)
            FreewriteBridgeProtocol.writeNullableParcelable(data, channel)
            FreewriteBridgeProtocol.writeMotionEvents(data, events)
            data.writeStrongBinder(remoteIcBinder)
            FreewriteBridgeProtocol.writeNullableParcelable(data, editorInfo)
            FreewriteBridgeProtocol.writeNullableParcelable(data, cursorAnchor)
            targetClient.transact(FreewriteBridgeProtocol.CB_START_SESSION, data, null, IBinder.FLAG_ONEWAY)
        } catch (t: Throwable) {
            logger.error("Failed to dispatch CB_START_SESSION to PenService", t)
            false
        } finally {
            data.recycle()
        }
    }

    private fun sendCursorAnchorToClient(info: CursorAnchorInfo) {
        val targetClient = bridgeClient ?: return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreewriteBridgeProtocol.DESCRIPTOR)
            FreewriteBridgeProtocol.writeNullableParcelable(data, info)
            targetClient.transact(
                FreewriteBridgeProtocol.CB_UPDATE_CURSOR_ANCHOR,
                data,
                null,
                IBinder.FLAG_ONEWAY
            )
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    private fun notifyClientInputClosed() {
        activeSessionRequestId = -1
        sessionOrToolbarActive = false
        val targetClient = bridgeClient ?: return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(FreewriteBridgeProtocol.DESCRIPTOR)
            targetClient.transact(
                FreewriteBridgeProtocol.CB_INPUT_CLOSED,
                data,
                null,
                IBinder.FLAG_ONEWAY
            )
        } catch (_: Throwable) {
        } finally {
            data.recycle()
        }
    }

    private fun finishSessionOnImms(requestId: Int) {
        val imms = immsInstance ?: return
        val lock = imfLockClass ?: return
        val handler = runCatching { immsHandlerField?.get(imms) as? Handler }.getOrNull()
        val action = Runnable {
            try {
                synchronized(lock) {
                    if (requestId >= 0 && immsResetHwLockedMethod != null) {
                        immsResetHwLockedMethod?.invoke(imms, requestId)
                    } else {
                        immsScheduleResetHwMethod?.invoke(imms)
                    }
                }
            } catch (_: Throwable) {}
        }
        if (handler != null) {
            handler.post(action)
        } else {
            action.run()
        }
    }

    private fun scheduleResetStylusHandwritingOnImms() {
        val imms = immsInstance ?: return
        try {
            immsScheduleResetHwMethod?.invoke(imms)
        } catch (_: Throwable) {}
    }

    private fun refreshImmsMethodListAndSpy() {
        val imms = immsInstance ?: return
        val lock = imfLockClass ?: return
        val handler = runCatching { immsHandlerField?.get(imms) as? Handler }.getOrNull()
        val action = Runnable {
            try {
                synchronized(lock) {
                    val userId = immsCurrentUserIdField?.getInt(imms) ?: 0
                    immsPostSettingUpdatedMethod?.invoke(imms, true, userId)
                }
                immsScheduleResetHwMethod?.invoke(imms)
            } catch (_: Throwable) {}
        }
        if (handler != null) {
            handler.post(action)
        } else {
            action.run()
        }
    }

    private fun showActiveSoftKeyboardOnImms() {
        val imms = immsInstance ?: return
        val lock = imfLockClass ?: return
        val handler = runCatching { immsHandlerField?.get(imms) as? Handler }.getOrNull() ?: return
        handler.post {
            runCatching {
                val reqToReset = activeSessionRequestId
                activeSessionRequestId = -1
                synchronized(lock) {
                    if (reqToReset >= 0) {
                        immsResetHwLockedMethod?.invoke(imms, reqToReset)
                    } else {
                        immsScheduleResetHwMethod?.invoke(imms)
                    }
                    val userId = immsCurrentUserIdField?.getInt(imms) ?: return@synchronized
                    val userData = immsGetUserDataMethod?.invoke(imms, userId) ?: return@synchronized
                    val bindingState = userDataBindingStateField?.get(userData) ?: return@synchronized
                    val focusedWindow = bindingStateFocusedWindowField?.get(bindingState) as? IBinder
                        ?: return@synchronized
                    val statsToken = immsCreateStatsTokenMethod?.invoke(
                        imms,
                        true,
                        SOFT_INPUT_SHOW_REASON_IMPLICIT,
                        userId
                    )
                    immsShowCurrentInputMethod?.invoke(imms, focusedWindow, statsToken, false)
                }
            }.onFailure {
                logger.warn("Failed to show active soft keyboard from Freewrite toolbar: ${it.message}")
            }
        }
    }

    private fun isDirectFreewriteReady(service: Any?): Boolean {
        if (!active) return false
        val client = bridgeClient ?: return false
        if (!client.isBinderAlive) return false
        return isFreewriteSwitchOn(service)
    }

    private fun isFreewriteSwitchOn(service: Any?): Boolean {
        val target = service ?: hwServiceInstance ?: return false
        val inTestMode = runCatching {
            hwReadTestModeMethod?.invoke(target) as? Boolean ?: false
        }.getOrDefault(false)
        if (inTestMode) return false
        return runCatching {
            hwSwitchField?.getBoolean(target) ?: false
        }.getOrDefault(false)
    }

    private fun healAndScrubImeOnce(service: Any?) {
        if (healedInitialState) return
        val target = service ?: hwServiceInstance ?: return
        hwServiceInstance = target
        try { hwInterceptFingerField?.setBoolean(target, false) } catch (_: Throwable) {}

        val context = runCatching { hwContextField?.get(target) as? Context }.getOrNull()
        if (context == null) {
            healedInitialState = true
            return
        }

        val token = Binder.clearCallingIdentity()
        try {
            val cr = context.contentResolver
            val curDefault = Settings.Secure.getString(cr, Settings.Secure.DEFAULT_INPUT_METHOD)
            if (curDefault == FreewriteBridgeProtocol.LENOVO_HANDWRITING_IME_ID) {
                val fallbackIme = runCatching {
                    hwGetBackupImeMethod?.invoke(target) as? String
                }.getOrNull()?.takeIf {
                    it.isNotBlank() && it != FreewriteBridgeProtocol.LENOVO_HANDWRITING_IME_ID
                } ?: Settings.Global.getString(cr, "bk_ime")?.takeIf {
                    it.isNotBlank() && it != FreewriteBridgeProtocol.LENOVO_HANDWRITING_IME_ID
                }
                if (!fallbackIme.isNullOrBlank()) {
                    Settings.Secure.putString(cr, Settings.Secure.DEFAULT_INPUT_METHOD, fallbackIme)
                }
            }

            try {
                if (Settings.System.getInt(cr, "handwriting_running", 0) != 0) {
                    Settings.System.putInt(cr, "handwriting_running", 0)
                }
            } catch (_: Throwable) {}

            val enabledImes = Settings.Secure.getString(cr, Settings.Secure.ENABLED_INPUT_METHODS)
            if (!enabledImes.isNullOrEmpty() &&
                enabledImes.contains(FreewriteBridgeProtocol.LENOVO_HANDWRITING_IME_ID)
            ) {
                val scrubbed = enabledImes
                    .split(':')
                    .filter { entry ->
                        entry.isNotBlank() &&
                            entry.substringBefore(';') != FreewriteBridgeProtocol.LENOVO_HANDWRITING_IME_ID
                    }
                    .joinToString(":")
                if (scrubbed != enabledImes) {
                    Settings.Secure.putString(cr, Settings.Secure.ENABLED_INPUT_METHODS, scrubbed)
                }
            }
            healedInitialState = true
        } catch (t: Throwable) {
            logger.warn("Failed to scrub Freewrite hidden IME settings: ${t.message}")
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private companion object {
        const val MSG_RESET_STYLUS_HANDWRITING = 1090
        const val CALL_SOFT_KBD_BY_PENSERVICE_ICON = 3
        const val SOFT_INPUT_SHOW_REASON_IMPLICIT = 1
        const val PER_USER_UID_RANGE = 100_000
        const val WILDCARD_SESSION_ID = Int.MIN_VALUE
        // IMMEDIATE (1) | MONITOR (2) | EDITOR_BOUNDS (4) | TEXT_APPEARANCE (16) | VISIBLE_LINE_BOUNDS (32)
        const val CURSOR_UPDATE_MODE_FREEWRITE = 55
    }
}
