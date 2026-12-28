package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.data.freeform.LauncherFreeformTriggerConfig
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.utils.ModulePreferencesUtils

data class LauncherFreeformState(
    val forceFreeformEntry: Boolean = false,
    val freeformSwipeTrigger: Boolean = false,
    val freeformSwipeTopPercent: Int = LauncherFreeformTriggerConfig.TOP_PERCENT_DEFAULT,
    val freeformSwipeLeftPercent: Int = LauncherFreeformTriggerConfig.LEFT_PERCENT_DEFAULT,
    val freeformSwipeRightPercent: Int = LauncherFreeformTriggerConfig.RIGHT_PERCENT_DEFAULT,
    val freeformSwipeRounded: Boolean = false,
    val freeformSwipeCornerRadiusDp: Int = LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_DEFAULT,
)

/** Manages launcher-scoped freeform entry and swipe trigger preferences. */
class LauncherFreeformRepository(context: Context) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherFreeformState {
        val (swipeLeftPercent, swipeRightPercent) = LauncherFreeformTriggerConfig.normalizeMargins(
            prefsUtils.loadIntegerSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT,
                LauncherFreeformTriggerConfig.LEFT_PERCENT_DEFAULT
            ),
            prefsUtils.loadIntegerSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT,
                LauncherFreeformTriggerConfig.RIGHT_PERCENT_DEFAULT
            )
        )

        return LauncherFreeformState(
            forceFreeformEntry = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_FORCE_FREEFORM_ENTRY, false),
            freeformSwipeTrigger = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER, false),
            freeformSwipeTopPercent = LauncherFreeformTriggerConfig.normalizeTopPercent(
                prefsUtils.loadIntegerSetting(
                    KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
                    LauncherFreeformTriggerConfig.TOP_PERCENT_DEFAULT
                )
            ),
            freeformSwipeLeftPercent = swipeLeftPercent,
            freeformSwipeRightPercent = swipeRightPercent,
            freeformSwipeRounded = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED,
                false
            ),
            freeformSwipeCornerRadiusDp = LauncherFreeformTriggerConfig.normalizeCornerRadiusDp(
                prefsUtils.loadIntegerSetting(
                    KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
                    LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_DEFAULT
                )
            ),
        )
    }

    fun saveForceFreeformEntry(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FORCE_FREEFORM_ENTRY, enabled)
    }

    fun saveFreeformSwipeTrigger(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER, enabled)
    }

    fun saveFreeformSwipeTopPercent(percent: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
            LauncherFreeformTriggerConfig.normalizeTopPercent(percent)
        )
    }

    fun saveFreeformSwipeMargins(left: Int, right: Int) {
        val (normLeft, normRight) = LauncherFreeformTriggerConfig.normalizeMargins(left, right)
        prefsUtils.saveIntegerSetting(KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT, normLeft)
        prefsUtils.saveIntegerSetting(KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT, normRight)
    }

    fun saveFreeformSwipeRounded(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED, enabled)
    }

    fun saveFreeformSwipeCornerRadiusDp(dp: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
            LauncherFreeformTriggerConfig.normalizeCornerRadiusDp(dp)
        )
    }

    private companion object {
        val KEY_LAUNCHER_FORCE_FREEFORM_ENTRY = PreferenceKeys.LAUNCHER_FORCE_FREEFORM_ENTRY.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TRIGGER.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_ROUNDED.name
        val KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP.name
    }
}
