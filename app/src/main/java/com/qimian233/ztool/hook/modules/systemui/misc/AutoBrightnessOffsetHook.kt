package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.app.Application
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure decision logic for [AutoBrightnessOffsetHook].
 */
internal object AutoBrightnessOffsetPolicy {
    const val OFFSET_MIN_PERCENT = -100
    const val OFFSET_MAX_PERCENT = 100
    const val OFFSET_STEP_PERCENT = 5
    const val SELF_WRITE_ECHO_WINDOW_MS = 350L
    const val USER_SLIDER_GRACE_MS = 1500L
    const val FLOAT_EPSILON = 1e-3f
    const val ZERO_EPSILON = 1e-4f
    // Small delta that forces AutomaticBrightnessStrategy.processPendingAutoBrightnessAdjustments
    // to treat a persisted boot value as changed when PhysicalMappingStrategy still holds 0.0.
    const val DISTINCT_NUDGE_DELTA = 1e-4f

    sealed interface Action {
        data object Ignore : Action
        data class Apply(val adjustment: Float, val managed: Boolean) : Action
    }

    /** Snaps [percent] to [OFFSET_STEP_PERCENT] and clamps it to [-100, 100]. */
    fun normalizePercent(percent: Int): Int {
        val snapped = (percent.toFloat() / OFFSET_STEP_PERCENT).roundToInt() * OFFSET_STEP_PERCENT
        return snapped.coerceIn(OFFSET_MIN_PERCENT, OFFSET_MAX_PERCENT)
    }

    /** Maps a signed percent in [-100, 100] linearly to `screen_auto_brightness_adj` [-1, 1]. */
    fun percentToAdjustment(percent: Int): Float =
        (normalizePercent(percent) / 100f).coerceIn(-1f, 1f)

    /**
     * Returns the float to write for [targetAdj]. When [forceDistinct] is true and [currentAdj]
     * already equals [targetAdj], nudges by [DISTINCT_NUDGE_DELTA] inside [-1, 1].
     */
    fun computeWriteValue(targetAdj: Float, currentAdj: Float, forceDistinct: Boolean): Float {
        val clamped = targetAdj.coerceIn(-1f, 1f)
        if (!forceDistinct || currentAdj.isNaN() || abs(currentAdj - clamped) >= DISTINCT_NUDGE_DELTA) {
            return clamped
        }
        val nudged = if (clamped >= 1f - DISTINCT_NUDGE_DELTA) {
            clamped - DISTINCT_NUDGE_DELTA
        } else {
            clamped + DISTINCT_NUDGE_DELTA
        }
        return nudged.coerceIn(-1f, 1f)
    }

    /** Decides what to do on startup, user switch, or when auto-brightness turns on. */
    fun decideOnActivation(
        enabled: Boolean,
        targetAdj: Float,
        autoBrightnessOn: Boolean,
        currentAdj: Float,
        forceDistinct: Boolean
    ): Action {
        if (!enabled || !autoBrightnessOn || abs(targetAdj) < ZERO_EPSILON) {
            return Action.Ignore
        }
        if (!forceDistinct && !currentAdj.isNaN() && abs(currentAdj - targetAdj) < FLOAT_EPSILON) {
            return Action.Ignore
        }
        // Preserve an active non-zero manual short-term override on startup unless it matches zero.
        if (!forceDistinct && !currentAdj.isNaN() && abs(currentAdj) >= ZERO_EPSILON) {
            return Action.Ignore
        }
        val writeVal = computeWriteValue(targetAdj, currentAdj, forceDistinct)
        return Action.Apply(adjustment = writeVal, managed = true)
    }

    /** Decides how to react when `Settings.System.screen_auto_brightness_adj` changes. */
    fun decideOnAdjSettingChanged(
        enabled: Boolean,
        targetAdj: Float,
        autoBrightnessOn: Boolean,
        currentAdj: Float,
        lastAppliedAdj: Float,
        nowUptimeMs: Long,
        lastSelfWriteUptimeMs: Long,
        lastUserSliderTouchUptimeMs: Long
    ): Action {
        if (!enabled || !autoBrightnessOn || abs(targetAdj) < ZERO_EPSILON) {
            return Action.Ignore
        }
        if (!lastAppliedAdj.isNaN() &&
            nowUptimeMs - lastSelfWriteUptimeMs <= SELF_WRITE_ECHO_WINDOW_MS &&
            abs(currentAdj - lastAppliedAdj) < FLOAT_EPSILON
        ) {
            return Action.Ignore
        }
        if (abs(currentAdj - targetAdj) < FLOAT_EPSILON) {
            return Action.Ignore
        }
        // Non-zero values differing from targetAdj come from manual slider overrides; leave intact.
        if (abs(currentAdj) >= ZERO_EPSILON) {
            return Action.Ignore
        }
        if (lastUserSliderTouchUptimeMs > 0L &&
            nowUptimeMs - lastUserSliderTouchUptimeMs <= USER_SLIDER_GRACE_MS
        ) {
            return Action.Ignore
        }
        return Action.Apply(adjustment = targetAdj.coerceIn(-1f, 1f), managed = true)
    }

    /** Decides how to react when the user changes the ZTool toggle or offset slider live. */
    fun decideOnPreferenceChanged(
        enabled: Boolean,
        targetAdj: Float,
        autoBrightnessOn: Boolean,
        currentAdj: Float,
        wasManaged: Boolean,
        lastAppliedAdj: Float
    ): Action {
        if (!enabled || abs(targetAdj) < ZERO_EPSILON) {
            if (!wasManaged) return Action.Ignore
            val stillHoldingOurValue = !lastAppliedAdj.isNaN() &&
                !currentAdj.isNaN() &&
                abs(currentAdj - lastAppliedAdj) < 0.02f
            return if (stillHoldingOurValue && abs(currentAdj) >= ZERO_EPSILON) {
                Action.Apply(adjustment = 0f, managed = false)
            } else {
                Action.Ignore
            }
        }
        if (!autoBrightnessOn) {
            return Action.Ignore
        }
        val writeVal = computeWriteValue(targetAdj, currentAdj, forceDistinct = true)
        return Action.Apply(adjustment = writeVal, managed = true)
    }
}

/**
 * Applies a persistent auto-brightness curve bias from SystemUI via
 * `Settings.System.screen_auto_brightness_adj`.
 */
// See docs/research/systemui_auto_brightness_offset.md
@SuppressLint("PrivateApi")
class AutoBrightnessOffsetHook : AppHookModule(
    PreferenceKeys.AUTO_BRIGHTNESS_OFFSET,
    ScopeKeys.SYSTEM_UI
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val attachLock = Any()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var lastUserSliderTouchUptimeMs: Long = 0L

    private var lastAppliedAdj: Float = Float.NaN
    private var lastSelfWriteUptimeMs: Long = 0L
    private var managedByHook: Boolean = false

    private var adjObserver: ContentObserver? = null
    private var modeObserver: ContentObserver? = null
    private var userSwitchReceiver: BroadcastReceiver? = null
    private var remotePrefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var pendingNudgeRunnable: Runnable? = null

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (!isMainSystemUiProcess()) {
            return
        }
        val classLoader = param.defaultClassLoader
        hookSystemUiServiceOnCreate(classLoader)
        hookUserSliderTrackers(classLoader)
        resolveRunningApplication()?.let { app ->
            mainHandler.post { attachIfNeeded(app.applicationContext ?: app) }
        }
        logger.info("Auto-brightness offset hooks installed")
    }

    private fun isMainSystemUiProcess(): Boolean {
        val processName = runCatching { Application.getProcessName() }.getOrNull()
        return processName == null || processName == ScopeKeys.SYSTEM_UI.packageName
    }

    private fun hookSystemUiServiceOnCreate(classLoader: ClassLoader) {
        val serviceClass = classLoader.loadClass(SYSTEM_UI_SERVICE_CLASS)
        val onCreateMethod = findMethod(serviceClass, "onCreate")
        hookWithId(onCreateMethod, HOOK_ID_SYSUI_ON_CREATE) { chain ->
            val result = chain.proceed()
            val service = chain.thisObject as? Service
            val ctx = service?.applicationContext ?: service
            if (ctx != null) {
                mainHandler.post { attachIfNeeded(ctx) }
            }
            result
        }
    }

    private fun hookUserSliderTrackers(classLoader: ClassLoader) {
        runCatching {
            val controllerClass = classLoader.loadClass(BRIGHTNESS_CONTROLLER_CLASS)
            val onChangedMethod = findMethod(
                controllerClass,
                "onChanged",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            val externalChangeField = runCatching {
                findField(controllerClass, "mExternalChange")
            }.getOrNull()
            hookWithId(onChangedMethod, HOOK_ID_BRIGHTNESS_CONTROLLER_ON_CHANGED) { chain ->
                val isExternal = runCatching {
                    externalChangeField?.getBoolean(chain.thisObject) == true
                }.getOrDefault(false)
                if (!isExternal) {
                    lastUserSliderTouchUptimeMs = SystemClock.uptimeMillis()
                }
                chain.proceed()
            }
        }.onFailure {
            logger.warn("BrightnessController.onChanged tracker unavailable: ${it.message}")
        }

        runCatching {
            val zuiSliderClass = classLoader.loadClass(ZUI_BRIGHTNESS_SLIDER_CONTROLLER_CLASS)
            val noListenerMethod = findMethod(
                zuiSliderClass,
                "onSeekBarProgressChangedWhenNoListener",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(noListenerMethod, HOOK_ID_ZUI_SLIDER_ON_CHANGED) { chain ->
                lastUserSliderTouchUptimeMs = SystemClock.uptimeMillis()
                chain.proceed()
            }
        }.onFailure {
            logger.debug("ZuiBrightnessSliderController tracker unavailable: ${it.message}")
        }
    }

    private fun resolveRunningApplication(): Application? {
        return runCatching {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val currentAppMethod = activityThreadClass.getDeclaredMethod("currentApplication")
            currentAppMethod.invoke(null) as? Application
        }.getOrNull()
    }

    private fun attachIfNeeded(context: Context) {
        synchronized(attachLock) {
            if (appContext === context) {
                return
            }
            detachLocked()
            appContext = context
            registerSettingsObserversLocked(context)
            registerUserSwitchReceiverLocked(context)
            registerRemotePrefsListenerLocked()
        }
        applyOnActivation(context, forceDistinct = true, reason = "startup")
    }

    private fun detachLocked() {
        val oldContext = appContext
        pendingNudgeRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingNudgeRunnable = null
        if (oldContext != null) {
            adjObserver?.let { observer ->
                runCatching { oldContext.contentResolver.unregisterContentObserver(observer) }
            }
            modeObserver?.let { observer ->
                runCatching { oldContext.contentResolver.unregisterContentObserver(observer) }
            }
            userSwitchReceiver?.let { receiver ->
                runCatching { oldContext.unregisterReceiver(receiver) }
            }
        }
        adjObserver = null
        modeObserver = null
        userSwitchReceiver = null
        remotePrefsListener?.let { listener ->
            runCatching { remotePreferences.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        remotePrefsListener = null
        appContext = null
    }

    private fun registerSettingsObserversLocked(context: Context) {
        val resolver = context.contentResolver
        val adjUri = Settings.System.getUriFor(SETTING_AUTO_BRIGHTNESS_ADJ)
        if (adjUri != null) {
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    onAdjSettingChanged(context)
                }
            }
            if (registerObserverForAllUsers(resolver, adjUri, observer)) {
                adjObserver = observer
            }
        }

        val modeUri = Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE)
        if (modeUri != null) {
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    onBrightnessModeChanged(context)
                }
            }
            if (registerObserverForAllUsers(resolver, modeUri, observer)) {
                modeObserver = observer
            }
        }
    }

    private fun registerObserverForAllUsers(
        resolver: ContentResolver,
        uri: Uri,
        observer: ContentObserver
    ): Boolean {
        return runCatching {
            val method = ContentResolver::class.java.getDeclaredMethod(
                "registerContentObserver",
                Uri::class.java,
                Boolean::class.javaPrimitiveType,
                ContentObserver::class.java,
                Int::class.javaPrimitiveType
            )
            method.invoke(resolver, uri, false, observer, USER_ALL)
            true
        }.recoverCatching {
            resolver.registerContentObserver(uri, false, observer)
            true
        }.onFailure {
            logger.error("Failed to register ContentObserver for $uri", it)
        }.getOrDefault(false)
    }

    private fun registerUserSwitchReceiverLocked(context: Context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == ACTION_USER_SWITCHED) {
                    mainHandler.post {
                        applyOnActivation(context, forceDistinct = true, reason = "user_switched")
                    }
                }
            }
        }
        val filter = IntentFilter(ACTION_USER_SWITCHED)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(receiver, filter)
            }
            userSwitchReceiver = receiver
        }.onFailure {
            logger.warn("Failed to register user switch receiver: ${it.message}")
        }
    }

    private fun registerRemotePrefsListenerLocked() {
        runCatching {
            val prefs = remotePreferences
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == null ||
                    key == PreferenceKeys.AUTO_BRIGHTNESS_OFFSET.name ||
                    key == PreferenceKeys.AUTO_BRIGHTNESS_OFFSET_VALUE.name
                ) {
                    mainHandler.post {
                        val ctx = appContext ?: return@post
                        onPreferenceChanged(ctx)
                    }
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            remotePrefsListener = listener
        }.onFailure {
            logger.warn("Failed to register remote preference listener: ${it.message}")
        }
    }

    private fun applyOnActivation(context: Context, forceDistinct: Boolean, reason: String) {
        val enabled = isEnabled()
        val targetAdj = readTargetAdjustment()
        val autoOn = isAutoBrightnessEnabled(context)
        val currentAdj = readAutoBrightnessAdjustment(context)
        val action = AutoBrightnessOffsetPolicy.decideOnActivation(
            enabled = enabled,
            targetAdj = targetAdj,
            autoBrightnessOn = autoOn,
            currentAdj = currentAdj,
            forceDistinct = forceDistinct
        )
        executeAction(context, action, reason)
    }

    private fun onBrightnessModeChanged(context: Context) {
        if (!isAutoBrightnessEnabled(context)) {
            return
        }
        applyOnActivation(context, forceDistinct = true, reason = "mode_enabled")
    }

    private fun onAdjSettingChanged(context: Context) {
        val enabled = isEnabled()
        val targetAdj = readTargetAdjustment()
        val autoOn = isAutoBrightnessEnabled(context)
        val currentAdj = readAutoBrightnessAdjustment(context)
        val action = AutoBrightnessOffsetPolicy.decideOnAdjSettingChanged(
            enabled = enabled,
            targetAdj = targetAdj,
            autoBrightnessOn = autoOn,
            currentAdj = currentAdj,
            lastAppliedAdj = lastAppliedAdj,
            nowUptimeMs = SystemClock.uptimeMillis(),
            lastSelfWriteUptimeMs = lastSelfWriteUptimeMs,
            lastUserSliderTouchUptimeMs = lastUserSliderTouchUptimeMs
        )
        executeAction(context, action, "adj_reset")
    }

    private fun onPreferenceChanged(context: Context) {
        val enabled = isEnabled()
        val targetAdj = readTargetAdjustment()
        val autoOn = isAutoBrightnessEnabled(context)
        val currentAdj = readAutoBrightnessAdjustment(context)
        val action = AutoBrightnessOffsetPolicy.decideOnPreferenceChanged(
            enabled = enabled,
            targetAdj = targetAdj,
            autoBrightnessOn = autoOn,
            currentAdj = currentAdj,
            wasManaged = managedByHook,
            lastAppliedAdj = lastAppliedAdj
        )
        if (!enabled || abs(targetAdj) < AutoBrightnessOffsetPolicy.ZERO_EPSILON) {
            managedByHook = false
        }
        executeAction(context, action, "pref_changed")
    }

    private fun executeAction(context: Context, action: AutoBrightnessOffsetPolicy.Action, reason: String) {
        when (action) {
            AutoBrightnessOffsetPolicy.Action.Ignore -> return
            is AutoBrightnessOffsetPolicy.Action.Apply -> {
                if (writeAutoBrightnessAdjustment(context, action.adjustment)) {
                    lastAppliedAdj = action.adjustment
                    lastSelfWriteUptimeMs = SystemClock.uptimeMillis()
                    managedByHook = action.managed
                    scheduleAutoBrightnessNudge(context)
                    logger.debug("Applied auto-brightness adj=${action.adjustment} (reason=$reason)")
                }
            }
        }
    }

    // ZUI's AutomaticBrightnessController.configure assigns mScreenAutoBrightness = lastUserSet
    // (which is NaN before any slider drag) and gates updateAutoBrightness(false, true) on
    // |cur - new| >= 0.05, stalling updates until updateAutoBrightness(true, false) runs.
    // Notifying the ZUI screen-enhance observer triggers AutomaticBrightnessController.update()
    // without modifying any setting value.
    private fun scheduleAutoBrightnessNudge(context: Context) {
        pendingNudgeRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            pendingNudgeRunnable = null
            runCatching {
                val uri = Settings.System.getUriFor(SETTING_ZUI_SCREEN_ENHANCE_ENABLED)
                if (uri != null) {
                    context.contentResolver.notifyChange(uri, null)
                }
            }.onFailure {
                logger.debug("Auto-brightness update nudge skipped: ${it.message}")
            }
        }
        pendingNudgeRunnable = runnable
        mainHandler.postDelayed(runnable, NUDGE_DELAY_MS)
    }

    private fun readTargetAdjustment(): Float {
        val percent = runCatching {
            readPref(PreferenceKeys.AUTO_BRIGHTNESS_OFFSET_VALUE)
        }.getOrDefault(PreferenceKeys.AUTO_BRIGHTNESS_OFFSET_VALUE.default)
        return AutoBrightnessOffsetPolicy.percentToAdjustment(percent)
    }

    private fun isAutoBrightnessEnabled(context: Context): Boolean {
        val resolver = context.contentResolver
        val mode = runCatching {
            val method = Settings.System::class.java.getDeclaredMethod(
                "getIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(
                null,
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                USER_CURRENT
            ) as Int
        }.recoverCatching {
            Settings.System.getInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        return mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }

    private fun readAutoBrightnessAdjustment(context: Context): Float {
        val resolver = context.contentResolver
        return runCatching {
            val method = Settings.System::class.java.getDeclaredMethod(
                "getFloatForUser",
                ContentResolver::class.java,
                String::class.java,
                Float::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(null, resolver, SETTING_AUTO_BRIGHTNESS_ADJ, 0f, USER_CURRENT) as Float
        }.recoverCatching {
            Settings.System.getFloat(resolver, SETTING_AUTO_BRIGHTNESS_ADJ, 0f)
        }.getOrDefault(0f)
    }

    private fun writeAutoBrightnessAdjustment(context: Context, value: Float): Boolean {
        val resolver = context.contentResolver
        val clamped = value.coerceIn(-1f, 1f)
        return runCatching {
            val method = Settings.System::class.java.getDeclaredMethod(
                "putFloatForUser",
                ContentResolver::class.java,
                String::class.java,
                Float::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(null, resolver, SETTING_AUTO_BRIGHTNESS_ADJ, clamped, USER_CURRENT) as Boolean
        }.recoverCatching {
            Settings.System.putFloat(resolver, SETTING_AUTO_BRIGHTNESS_ADJ, clamped)
        }.onFailure {
            logger.error("Failed to write screen_auto_brightness_adj=$clamped", it)
        }.getOrDefault(false)
    }

    companion object {
        private const val SYSTEM_UI_SERVICE_CLASS = "com.android.systemui.SystemUIService"
        private const val BRIGHTNESS_CONTROLLER_CLASS =
            "com.android.systemui.settings.brightness.BrightnessController"
        private const val ZUI_BRIGHTNESS_SLIDER_CONTROLLER_CLASS =
            "com.android.systemui.settings.brightness.ZuiBrightnessSliderController"

        private const val HOOK_ID_SYSUI_ON_CREATE = "auto_brightness_offset_sysui_service_on_create"
        private const val HOOK_ID_BRIGHTNESS_CONTROLLER_ON_CHANGED =
            "auto_brightness_offset_brightness_controller_on_changed"
        private const val HOOK_ID_ZUI_SLIDER_ON_CHANGED = "auto_brightness_offset_zui_slider_on_changed"

        private const val SETTING_AUTO_BRIGHTNESS_ADJ = "screen_auto_brightness_adj"
        private const val SETTING_ZUI_SCREEN_ENHANCE_ENABLED = "zui_screen_enhance_enabled"
        private const val ACTION_USER_SWITCHED = "android.intent.action.USER_SWITCHED"

        private const val USER_ALL = -1
        private const val USER_CURRENT = -2
        private const val NUDGE_DELAY_MS = 60L
    }
}
