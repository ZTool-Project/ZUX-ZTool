package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.PointF
import android.os.Handler
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field

/**
 * Improves ZUX Launcher app-launch animation interruption sensitivity by lowering QuickStep
 * fling/slop thresholds, routing opening-animation swipes through non-transient Home interrupts,
 * bypassing transient nav-bar-hidden blocking, and removing the 30 ms mergeAnimation delay.
 */
@SuppressLint("PrivateApi")
class LauncherInterruptSensitivityHook : AppHookModule(
    PreferenceKeys.LAUNCHER_INTERRUPT_SENSITIVITY,
    ScopeKeys.LAUNCHER
) {

    private val flingScopeDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    private val otherActivityCtorDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    private val earlySwipeCtorDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    private val newBaseConsumerDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    private val zuxMergeDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    @Volatile
    private var cachedFlingSpeedResId: Int = 0

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        val transitionManagerClass = classLoader.loadClass(QUICKSTEP_TRANSITION_MANAGER_CLASS)
        val openAppInterruptEnabledField =
            findField(transitionManagerClass, "isOpenAppInterruptEnabled")
        val openingAnimationStartField =
            findField(transitionManagerClass, "isOpeningAnimationStart")

        hookFlingSpeedThreshold(classLoader)
        hookOtherActivityTouchSlop(classLoader)
        hookEarlySwipeTouchSlop(classLoader)
        hookOpeningInterruptRouting(
            classLoader,
            openAppInterruptEnabledField,
            openingAnimationStartField
        )
        hookImmersiveOpeningBypass(
            classLoader,
            openAppInterruptEnabledField,
            openingAnimationStartField
        )
        hookMergeAnimationDelay(classLoader)

        logger.info(
            "LauncherInterruptSensitivity installed: flingScale=$FLING_SPEED_SCALE, " +
                "otherActivitySlopScale=$OTHER_ACTIVITY_SLOP_SCALE, " +
                "earlySwipeSlopScale=$EARLY_SWIPE_SLOP_SCALE, " +
                "mergeDelayMs=$MERGE_ANIMATION_DELAY_MS"
        )
    }

    private fun hookFlingSpeedThreshold(classLoader: ClassLoader) {
        val getDimensionMethod = findMethod(
            Resources::class.java,
            "getDimension",
            Int::class.javaPrimitiveType
        )
        hookWithId(getDimensionMethod, "launcher_interrupt_sensitivity_res_get_dimension") { chain ->
            val result = chain.proceed()
            if ((flingScopeDepth.get() ?: 0) <= 0) return@hookWithId result
            val resId = chain.args.getOrNull(0) as? Int ?: return@hookWithId result
            val resources = chain.thisObject as? Resources ?: return@hookWithId result
            if (!matchesFlingSpeedResId(resources, resId)) return@hookWithId result
            val original = result as? Float ?: return@hookWithId result
            val scaled = original * FLING_SPEED_SCALE
            logger.debug("LauncherInterruptSensitivity flingThreshold: $original -> $scaled")
            scaled
        }

        val absSwipeUpHandlerClass = classLoader.loadClass(ABS_SWIPE_UP_HANDLER_CLASS)
        val onGestureEndedMethod = findMethod(
            absSwipeUpHandlerClass,
            "onGestureEnded",
            Float::class.javaPrimitiveType,
            PointF::class.java,
            Boolean::class.javaPrimitiveType
        )
        hookWithId(onGestureEndedMethod, "launcher_interrupt_sensitivity_on_gesture_ended") { chain ->
            if (!isEnabled()) return@hookWithId chain.proceed()
            withDepth(flingScopeDepth) { chain.proceed() }
        }
    }

    private fun hookOtherActivityTouchSlop(classLoader: ClassLoader) {
        val deviceStateClass = classLoader.loadClass(RECENTS_DEVICE_STATE_CLASS)
        val getTouchSlopMethod = findMethod(deviceStateClass, "getTouchSlop")
        val isFullyGesturalMethod = findMethod(deviceStateClass, "isFullyGesturalNavMode")

        hookWithId(
            getTouchSlopMethod,
            "launcher_interrupt_sensitivity_device_state_touch_slop"
        ) { chain ->
            val result = chain.proceed()
            if ((otherActivityCtorDepth.get() ?: 0) <= 0) return@hookWithId result
            val deviceState = chain.thisObject ?: return@hookWithId result
            val isFullGesture = isFullyGesturalMethod.invoke(deviceState) as? Boolean ?: false
            if (!isFullGesture) return@hookWithId result
            val original = result as? Float ?: return@hookWithId result
            val scaled = original * OTHER_ACTIVITY_SLOP_SCALE
            logger.debug("LauncherInterruptSensitivity otherActivityTouchSlop: $original -> $scaled")
            scaled
        }

        val otherActivityConsumerClass = classLoader.loadClass(OTHER_ACTIVITY_CONSUMER_CLASS)
        otherActivityConsumerClass.declaredConstructors.forEachIndexed { index, ctor ->
            hookWithId(ctor, "launcher_interrupt_sensitivity_other_activity_ctor_$index") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                withDepth(otherActivityCtorDepth) { chain.proceed() }
            }
        }
    }

    private fun hookEarlySwipeTouchSlop(classLoader: ClassLoader) {
        val utilitiesClass = classLoader.loadClass(UTILITIES_CLASS)
        val squaredTouchSlopMethod = findMethod(
            utilitiesClass,
            "squaredTouchSlop",
            Context::class.java
        )
        hookWithId(squaredTouchSlopMethod, "launcher_interrupt_sensitivity_utilities_sq_slop") { chain ->
            val result = chain.proceed()
            if ((earlySwipeCtorDepth.get() ?: 0) <= 0) return@hookWithId result
            val original = result as? Float ?: return@hookWithId result
            val scaled = original * EARLY_SWIPE_SLOP_SCALE * EARLY_SWIPE_SLOP_SCALE
            logger.debug("LauncherInterruptSensitivity earlySquaredTouchSlop: $original -> $scaled")
            scaled
        }

        // TriggerSwipeUpTouchTracker.<init> reads both squaredTouchSlop and quickstep_fling_threshold_speed.
        val triggerTrackerClass = classLoader.loadClass(TRIGGER_SWIPE_UP_TRACKER_CLASS)
        triggerTrackerClass.declaredConstructors.forEachIndexed { index, ctor ->
            hookWithId(ctor, "launcher_interrupt_sensitivity_trigger_tracker_ctor_$index") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                withDepth(flingScopeDepth) {
                    withDepth(earlySwipeCtorDepth) { chain.proceed() }
                }
            }
        }

        val withoutFocusConsumerClass = classLoader.loadClass(LAUNCHER_WITHOUT_FOCUS_CONSUMER_CLASS)
        withoutFocusConsumerClass.declaredConstructors.forEachIndexed { index, ctor ->
            hookWithId(ctor, "launcher_interrupt_sensitivity_without_focus_ctor_$index") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                withDepth(earlySwipeCtorDepth) { chain.proceed() }
            }
        }
    }

    private fun hookOpeningInterruptRouting(
        classLoader: ClassLoader,
        openAppInterruptEnabledField: Field,
        openingAnimationStartField: Field
    ) {
        val inputConsumerUtilsClass = classLoader.loadClass(INPUT_CONSUMER_UTILS_CLASS)
        val newBaseConsumerMethods = inputConsumerUtilsClass.declaredMethods
            .filter { it.name == "newBaseConsumer" }
        newBaseConsumerMethods.forEachIndexed { index, method ->
            hookWithId(method, "launcher_interrupt_sensitivity_new_base_consumer_$index") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                withDepth(newBaseConsumerDepth) { chain.proceed() }
            }
        }

        // Keep newBaseConsumer on LauncherWithoutFocusInputConsumer (non-transient Home intent)
        // for the full opening animation so OtherActivityInputConsumer's transient recents
        // transition does not merge into AppLaunchAnimationRunner and revert back to the app.
        val homeVisibilityStateClass = classLoader.loadClass(HOME_VISIBILITY_STATE_CLASS)
        val getIsHomeVisibleMethod = findMethod(homeVisibilityStateClass, "getIsHomeVisible")
        hookWithId(getIsHomeVisibleMethod, "launcher_interrupt_sensitivity_home_visible") { chain ->
            val result = chain.proceed()
            if (result == true || (newBaseConsumerDepth.get() ?: 0) <= 0) {
                return@hookWithId result
            }
            if (isOpeningInterruptActive(openAppInterruptEnabledField, openingAnimationStartField)) {
                logger.debug("LauncherInterruptSensitivity forced isHomeVisible=true during opening animation")
                return@hookWithId true
            }
            result
        }
    }

    private fun hookImmersiveOpeningBypass(
        classLoader: ClassLoader,
        openAppInterruptEnabledField: Field,
        openingAnimationStartField: Field
    ) {
        val deviceStateClass = classLoader.loadClass(RECENTS_DEVICE_STATE_CLASS)
        val canStartSystemGestureMethod = findMethod(deviceStateClass, "canStartSystemGesture")
        val getSysuiStateFlagsMethod = findMethod(deviceStateClass, "getSysuiStateFlags")

        // Allow a single swipe-up to interrupt when a launching app temporarily hides the nav pill
        // (SYSUI_STATE_NAV_BAR_HIDDEN) without bypassing keyguard, shade, or home-disabled guards.
        hookWithId(
            canStartSystemGestureMethod,
            "launcher_interrupt_sensitivity_can_start_gesture"
        ) { chain ->
            val result = chain.proceed()
            if (result == true) return@hookWithId result
            if (!isOpeningInterruptActive(openAppInterruptEnabledField, openingAnimationStartField) ||
                !isEnabled()
            ) {
                return@hookWithId result
            }
            val deviceState = chain.thisObject ?: return@hookWithId result
            val flags = getSysuiStateFlagsMethod.invoke(deviceState) as? Long
                ?: return@hookWithId result
            val navBarHidden = (flags and SYSUI_STATE_NAV_BAR_HIDDEN) != 0L
            val nonNavBarAllowed = (flags and GESTURE_BLOCK_MASK) == 0L &&
                ((flags and SYSUI_STATE_HOME_DISABLED) == 0L ||
                    (flags and SYSUI_STATE_OVERVIEW_DISABLED) == 0L)
            if (navBarHidden && nonNavBarAllowed) {
                logger.debug(
                    "LauncherInterruptSensitivity bypassed SYSUI_STATE_NAV_BAR_HIDDEN during opening animation " +
                        "(flags=0x${flags.toString(16)})"
                )
                return@hookWithId true
            }
            result
        }
    }

    private fun hookMergeAnimationDelay(classLoader: ClassLoader) {
        val runnerClass = classLoader.loadClass(LAUNCHER_ANIMATION_RUNNER_CLASS)
        val mergeMethods = runnerClass.declaredMethods
            .filter { it.name == "onZuxMergeAnimation" }
        mergeMethods.forEachIndexed { index, method ->
            hookWithId(method, "launcher_interrupt_sensitivity_zux_merge_$index") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                withDepth(zuxMergeDepth) { chain.proceed() }
            }
        }

        val utilitiesClass = classLoader.loadClass(UTILITIES_CLASS)
        val postAsyncDelayMethod = findMethod(
            utilitiesClass,
            "postAsyncCallbackDelay",
            Handler::class.java,
            Runnable::class.java,
            Long::class.javaPrimitiveType
        )
        hookWithId(postAsyncDelayMethod, "launcher_interrupt_sensitivity_merge_delay") { chain ->
            if ((zuxMergeDepth.get() ?: 0) <= 0) return@hookWithId chain.proceed()
            val argList = chain.args.toMutableList()
            val originalDelay = argList.getOrNull(2) as? Long ?: return@hookWithId chain.proceed()
            if (originalDelay != MERGE_ANIMATION_DELAY_MS) {
                argList[2] = MERGE_ANIMATION_DELAY_MS
                logger.debug(
                    "LauncherInterruptSensitivity mergeAnimation delay: $originalDelay -> $MERGE_ANIMATION_DELAY_MS"
                )
                return@hookWithId chain.proceed(argList.toTypedArray())
            }
            chain.proceed()
        }
    }

    private fun isOpeningInterruptActive(
        openAppInterruptEnabledField: Field,
        openingAnimationStartField: Field
    ): Boolean = runCatching {
        openAppInterruptEnabledField.getBoolean(null) &&
            openingAnimationStartField.getBoolean(null)
    }.getOrDefault(false)

    private fun matchesFlingSpeedResId(resources: Resources, resId: Int): Boolean {
        val cached = cachedFlingSpeedResId
        if (cached != 0) return resId == cached
        val resolved = resources.getIdentifier(
            FLING_SPEED_DIMEN_NAME,
            "dimen",
            ScopeKeys.LAUNCHER.packageName
        ).takeIf { it != 0 }
            ?: resources.getIdentifier(
                FLING_SPEED_DIMEN_NAME,
                "dimen",
                LAUNCHER3_PACKAGE
            )
        if (resolved != 0) {
            cachedFlingSpeedResId = resolved
            return resId == resolved
        }
        return runCatching {
            resources.getResourceEntryName(resId) == FLING_SPEED_DIMEN_NAME
        }.getOrDefault(false)
    }

    private inline fun <T> withDepth(counter: ThreadLocal<Int>, block: () -> T): T {
        val prev = counter.get() ?: 0
        counter.set(prev + 1)
        return try {
            block()
        } finally {
            counter.set(prev)
        }
    }

    private companion object {
        // Scales applied to quickstep_fling_threshold_speed and swipe-up touch slop.
        const val FLING_SPEED_SCALE = 0.6f
        // Fullscreen gesture nav multiplies scaledTouchSlop by 1.414f; 0.65f brings it to ~0.92x.
        const val OTHER_ACTIVITY_SLOP_SCALE = 0.65f
        // Linear scale applied to Utilities.squaredTouchSlop (effective squared factor = 0.75^2).
        const val EARLY_SWIPE_SLOP_SCALE = 0.75f
        // Replaces LauncherAnimationRunner.onZuxMergeAnimation's hardcoded 30ms handler delay.
        const val MERGE_ANIMATION_DELAY_MS = 0L

        // Mirror of RecentsAnimationDeviceState.canStartSystemGesture() / i() bitmasks.
        const val SYSUI_STATE_NAV_BAR_HIDDEN = 2L
        const val SYSUI_STATE_OVERVIEW_DISABLED = 128L
        const val SYSUI_STATE_HOME_DISABLED = 256L
        const val GESTURE_BLOCK_MASK = 17314617412L

        const val FLING_SPEED_DIMEN_NAME = "quickstep_fling_threshold_speed"
        const val LAUNCHER3_PACKAGE = "com.android.launcher3"
        const val QUICKSTEP_TRANSITION_MANAGER_CLASS =
            "com.android.launcher3.QuickstepTransitionManager"
        const val LAUNCHER_ANIMATION_RUNNER_CLASS =
            "com.android.launcher3.LauncherAnimationRunner"
        const val UTILITIES_CLASS = "com.android.launcher3.Utilities"
        const val ABS_SWIPE_UP_HANDLER_CLASS = "com.android.quickstep.AbsSwipeUpHandler"
        const val HOME_VISIBILITY_STATE_CLASS = "com.android.quickstep.HomeVisibilityState"
        const val INPUT_CONSUMER_UTILS_CLASS = "com.android.quickstep.InputConsumerUtils"
        const val RECENTS_DEVICE_STATE_CLASS =
            "com.android.quickstep.RecentsAnimationDeviceState"
        const val OTHER_ACTIVITY_CONSUMER_CLASS =
            "com.android.quickstep.inputconsumers.OtherActivityInputConsumer"
        const val LAUNCHER_WITHOUT_FOCUS_CONSUMER_CLASS =
            "com.android.quickstep.inputconsumers.LauncherWithoutFocusInputConsumer"
        const val TRIGGER_SWIPE_UP_TRACKER_CLASS =
            "com.android.quickstep.util.TriggerSwipeUpTouchTracker"
    }
}
