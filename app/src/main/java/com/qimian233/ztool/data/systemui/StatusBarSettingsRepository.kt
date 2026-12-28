package com.qimian233.ztool.data.systemui

import android.content.Context
import android.util.Log
import com.qimian233.ztool.R
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.modules.systemui.misc.CustomDateFormatter
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorPolicy
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorStyle
import com.qimian233.ztool.hook.modules.systemui.statusbar.SegmentedChargingStyle
import com.qimian233.ztool.viewmodel.StatusBarSettingsUiState
import java.util.Date

class StatusBarSettingsRepository(
    private val context: Context
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): StatusBarSettingsUiState {
        val loadedClockFormat = prefsUtils.loadStringSetting(KEY_CUSTOM_CLOCK_FORMAT, "")
        val batteryExternal = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_EXTERNAL,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE.default
        )
        val batteryChargingColor = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_CHARGING_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR.default
        )
        val batteryPerformanceColor = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_PERFORMANCE_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR.default
        )
        val batteryPercentBold = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_PERCENT_BOLD,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD.default
        )
        val batteryStyle = BatteryIndicatorStyle.fromPref(
            prefsUtils.loadStringSetting(
                KEY_BATTERY_STYLE,
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE.default
            )
        )
        val batterySegmentedClassicColor = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_SEGMENTED_CLASSIC_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR.default
        )
        val batterySegmentedChargingStyle = SegmentedChargingStyle.fromPref(
            prefsUtils.loadStringSetting(
                KEY_BATTERY_SEGMENTED_CHARGING_STYLE,
                PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE.default
            )
        )
        val batteryLowBlinkEnabled = prefsUtils.loadBooleanSetting(
            KEY_BATTERY_LOW_BLINK,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK.default
        )
        val batteryLowBlinkThreshold = prefsUtils.loadIntegerSetting(
            KEY_BATTERY_LOW_BLINK_THRESHOLD,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD.default
        ).coerceIn(
            BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MIN_THRESHOLD,
            BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MAX_THRESHOLD
        )
        val batteryIndicatorEnabled = loadBatteryIndicatorEnabled(
            batteryExternal = batteryExternal,
            batteryChargingColor = batteryChargingColor,
            batteryPercentBold = batteryPercentBold,
            batteryStyle = batteryStyle
        )
        return StatusBarSettingsUiState(
            displaySeconds = prefsUtils.loadBooleanSetting(KEY_DISPLAY_SECONDS, false),
            displaySecondsLongPressToggle = prefsUtils.loadBooleanSetting(
                KEY_DISPLAY_SECONDS_LONG_PRESS_TOGGLE,
                PreferenceKeys.STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE.default
            ),
            clockRedOneHour = prefsUtils.loadBooleanSetting(
                KEY_CLOCK_RED_ONE,
                PreferenceKeys.STATUSBAR_CLOCK_RED_ONE.default
            ),
            customClock = prefsUtils.loadBooleanSetting(KEY_CUSTOM_CLOCK, false),
            nativeNotificationIcon = prefsUtils.loadBooleanSetting(KEY_NATIVE_NOTIFICATION_ICON, false),
            networkSpeedSize = prefsUtils.loadBooleanSetting(KEY_NETWORK_SPEED_SIZE, false),
            networkSpeedDoubleLayer = prefsUtils.loadBooleanSetting(KEY_NETWORK_SPEED_DOUBLE_LAYER, false),
            networkSpeedRefreshEnabled = prefsUtils.loadBooleanSetting(KEY_NETWORK_SPEED_REFRESH_ENABLED, false),
            networkSpeedRefreshInterval = prefsUtils.loadFloatSetting(KEY_NETWORK_SPEED_REFRESH_INTERVAL, DEFAULT_REFRESH_INTERVAL)
                .coerceIn(MIN_REFRESH_INTERVAL, MAX_REFRESH_INTERVAL),
            networkSpeedHideSlow = prefsUtils.loadBooleanSetting(KEY_NETWORK_SPEED_HIDE_SLOW, false),
            networkSpeedHideThreshold = prefsUtils.loadFloatSetting(KEY_NETWORK_SPEED_HIDE_THRESHOLD, DEFAULT_HIDE_THRESHOLD),
            networkSpeedHideBoth = prefsUtils.loadBooleanSetting(KEY_NETWORK_SPEED_HIDE_BOTH, false),
            batteryIndicatorEnabled = batteryIndicatorEnabled,
            batteryExternal = batteryExternal,
            batteryChargingColor = batteryChargingColor,
            batteryPerformanceColor = batteryPerformanceColor,
            batteryPercentBold = batteryPercentBold,
            batteryStyle = batteryStyle,
            batterySegmentedClassicColor = batterySegmentedClassicColor,
            batterySegmentedChargingStyle = batterySegmentedChargingStyle,
            batteryLowBlinkEnabled = batteryLowBlinkEnabled,
            batteryLowBlinkThreshold = batteryLowBlinkThreshold,
            batteryLowColorEnabled = prefsUtils.loadBooleanSetting(
                KEY_BATTERY_LOW_COLOR,
                PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR.default
            ),
            batteryPowerSaveColorEnabled = prefsUtils.loadBooleanSetting(
                KEY_BATTERY_POWER_SAVE_COLOR,
                PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR.default
            ),
            batteryHealthFrameColorEnabled = prefsUtils.loadBooleanSetting(
                KEY_BATTERY_HEALTH_FRAME_COLOR,
                PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR.default
            ),
            batteryNormalChargingColor = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_NORMAL_CHARGING_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE.default
            ),
            batteryFastChargingColor = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_FAST_CHARGING_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE.default
            ),
            batteryPerformanceColorValue = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_PERFORMANCE_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE.default
            ),
            batteryLowColorValue = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_LOW_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE.default
            ),
            batteryPowerSaveColorValue = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_POWER_SAVE_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE.default
            ),
            batteryHealthFrameColorValue = prefsUtils.loadIntegerSetting(
                KEY_BATTERY_HEALTH_FRAME_COLOR_VALUE,
                PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE.default
            ),
            clockFormat = loadedClockFormat,
            clockPreview = buildClockPreview(loadedClockFormat),
            clockPreviewFormatted = buildFormattedClockPreview(loadedClockFormat),
            textSize = prefsUtils.loadFloatSetting(KEY_CLOCK_TEXT_SIZE, 16.0f),
            textSizeEnabled = prefsUtils.loadBooleanSetting(KEY_CLOCK_TEXT_SIZE_ENABLED, false),
            letterSpacing = prefsUtils.loadFloatSetting(KEY_CLOCK_LETTER_SPACING, 0.1f),
            letterSpacingEnabled = prefsUtils.loadBooleanSetting(KEY_CLOCK_LETTER_SPACING_ENABLED, false),
            textColor = prefsUtils.loadIntegerSetting(KEY_CLOCK_TEXT_COLOR, 0xFFFFFFFF.toInt()),
            textColorEnabled = prefsUtils.loadBooleanSetting(KEY_CLOCK_TEXT_COLOR_ENABLED, false),
            textBold = prefsUtils.loadBooleanSetting(KEY_CLOCK_TEXT_BOLD, false),
            textItalic = prefsUtils.loadBooleanSetting(KEY_CLOCK_TEXT_ITALIC, false),
            notificationIconLimitEnabled = prefsUtils.loadBooleanSetting(
                KEY_NOTIFICATION_ICON_LIMIT,
                PreferenceKeys.NOTIFICATION_ICON_LIMIT.default
            ),
            notificationIconLimitOption = notifyNumSizeToOption(
                prefsUtils.loadIntegerSetting(KEY_NOTIFY_NUM_SIZE, PreferenceKeys.NOTIFY_NUM_SIZE.default)
            ),
            hideNotificationOverflowDot = prefsUtils.loadBooleanSetting(KEY_HIDE_NOTIFICATION_OVERFLOW_DOT, false),
            chipsFilterEnabled = loadBool(PreferenceKeys.STATUSBAR_CHIPS_FILTER),
            chipsHideNotification = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_NOTIFICATION),
            chipsHideMedia = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_MEDIA),
            chipsHideCharging = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CHARGING),
            chipsHideFlashlight = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_FLASHLIGHT),
            chipsHideBluetoothHeadset = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET),
            chipsHideWelcomeBack = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_WELCOME_BACK),
            chipsHideCall = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CALL),
            chipsHideScreenRecord = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_SCREEN_RECORD),
            chipsHideShareToApp = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_SHARE_TO_APP),
            chipsHideCastToOtherDevice = loadBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE)
        )
    }

    fun buildFormattedClockPreview(format: String): String? {
        if (format.isEmpty()) return null
        return try {
            CustomDateFormatter.format(format, Date(), context.resources)
        } catch (e: Exception) {
            Log.e(TAG, "Error formatting date: $format", e)
            null
        }
    }

    fun buildClockPreview(format: String): String {
        return if (format.isEmpty()) {
            context.getString(R.string.system_ui_preview_default)
        } else {
            try {
                context.getString(
                    R.string.system_ui_preview_display,
                    CustomDateFormatter.format(format, Date(), context.resources)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error formatting date: $format", e)
                context.getString(R.string.system_ui_preview_invalid) +
                    "\n" +
                    context.getString(R.string.common_error_prefix) +
                    e.message
            }
        }
    }

    fun saveDisplaySeconds(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISPLAY_SECONDS, enabled)
    }

    fun saveDisplaySecondsLongPressToggle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISPLAY_SECONDS_LONG_PRESS_TOGGLE, enabled)
    }

    fun saveClockRedOneHour(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_RED_ONE, enabled)
    }

    fun saveCustomClock(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_CLOCK, enabled)
    }

    fun saveClockFormat(format: String) {
        prefsUtils.saveStringSetting(KEY_CUSTOM_CLOCK_FORMAT, format)
    }

    fun saveTextSizeEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_TEXT_SIZE_ENABLED, enabled)
    }

    fun saveTextSize(value: Float) {
        prefsUtils.saveFloatSetting(KEY_CLOCK_TEXT_SIZE, value)
    }

    fun saveLetterSpacingEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_LETTER_SPACING_ENABLED, enabled)
    }

    fun saveLetterSpacing(value: Float) {
        prefsUtils.saveFloatSetting(KEY_CLOCK_LETTER_SPACING, value)
    }

    fun saveTextColorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_TEXT_COLOR_ENABLED, enabled)
    }

    fun saveTextColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_CLOCK_TEXT_COLOR, color)
    }

    fun saveTextBold(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_TEXT_BOLD, enabled)
    }

    fun saveTextItalic(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_TEXT_ITALIC, enabled)
    }

    fun saveNativeNotificationIcon(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NATIVE_NOTIFICATION_ICON, enabled)
    }

    fun saveHideNotificationOverflowDot(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_HIDE_NOTIFICATION_OVERFLOW_DOT, enabled)
    }

    fun saveChipsFilterEnabled(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_FILTER, enabled)

    fun saveChipsHideNotification(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_NOTIFICATION, enabled)

    fun saveChipsHideMedia(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_MEDIA, enabled)

    fun saveChipsHideCharging(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CHARGING, enabled)

    fun saveChipsHideFlashlight(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_FLASHLIGHT, enabled)

    fun saveChipsHideBluetoothHeadset(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET, enabled)

    fun saveChipsHideWelcomeBack(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_WELCOME_BACK, enabled)

    fun saveChipsHideCall(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CALL, enabled)

    fun saveChipsHideScreenRecord(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_SCREEN_RECORD, enabled)

    fun saveChipsHideShareToApp(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_SHARE_TO_APP, enabled)

    fun saveChipsHideCastToOtherDevice(enabled: Boolean) =
        saveBool(PreferenceKeys.STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE, enabled)

    private fun loadBool(key: BoolKey): Boolean =
        prefsUtils.loadBooleanSetting(key.name, key.default)

    private fun saveBool(key: BoolKey, enabled: Boolean) {
        prefsUtils.saveBooleanSetting(key.name, enabled)
    }

    fun saveNetworkSpeedSize(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NETWORK_SPEED_SIZE, enabled)
    }

    fun saveNetworkSpeedDoubleLayer(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NETWORK_SPEED_DOUBLE_LAYER, enabled)
    }

    fun saveNetworkSpeedRefreshEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NETWORK_SPEED_REFRESH_ENABLED, enabled)
    }

    fun saveNetworkSpeedRefreshInterval(value: Float) {
        prefsUtils.saveFloatSetting(
            KEY_NETWORK_SPEED_REFRESH_INTERVAL,
            value.coerceIn(MIN_REFRESH_INTERVAL, MAX_REFRESH_INTERVAL)
        )
    }

    fun saveNetworkSpeedHideSlow(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NETWORK_SPEED_HIDE_SLOW, enabled)
    }

    fun saveNetworkSpeedHideThreshold(value: Float) {
        prefsUtils.saveFloatSetting(KEY_NETWORK_SPEED_HIDE_THRESHOLD, value)
    }

    fun saveNetworkSpeedHideBoth(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NETWORK_SPEED_HIDE_BOTH, enabled)
    }

    private fun loadBatteryIndicatorEnabled(
        batteryExternal: Boolean,
        batteryChargingColor: Boolean,
        batteryPercentBold: Boolean,
        batteryStyle: BatteryIndicatorStyle
    ): Boolean {
        if (prefsUtils.containsSetting(KEY_BATTERY_INDICATOR)) {
            return prefsUtils.loadBooleanSetting(
                KEY_BATTERY_INDICATOR,
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.default
            )
        }
        val migrated = BatteryIndicatorPolicy.resolveMasterEnabled(
            explicitEnabled = null,
            externalPercent = batteryExternal,
            chargingColor = batteryChargingColor,
            percentBold = batteryPercentBold,
            style = batteryStyle
        )
        if (migrated) {
            saveBatteryIndicatorEnabled(true)
        }
        return migrated
    }

    fun saveBatteryIndicatorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_INDICATOR, enabled)
    }

    fun saveBatteryExternal(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_EXTERNAL, enabled)
    }

    fun saveBatteryChargingColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_CHARGING_COLOR, enabled)
    }

    fun saveBatteryPerformanceColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_PERFORMANCE_COLOR, enabled)
    }

    fun saveBatteryPercentBold(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_PERCENT_BOLD, enabled)
    }

    fun saveBatteryStyle(style: BatteryIndicatorStyle) {
        prefsUtils.saveStringSetting(KEY_BATTERY_STYLE, style.prefValue)
    }

    fun saveBatterySegmentedClassicColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_SEGMENTED_CLASSIC_COLOR, enabled)
    }

    fun saveBatterySegmentedChargingStyle(style: SegmentedChargingStyle) {
        prefsUtils.saveStringSetting(KEY_BATTERY_SEGMENTED_CHARGING_STYLE, style.prefValue)
    }

    fun saveBatteryLowBlinkEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_LOW_BLINK, enabled)
    }

    fun saveBatteryLowBlinkThreshold(threshold: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_LOW_BLINK_THRESHOLD, threshold)
    }

    fun saveBatteryLowColorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_LOW_COLOR, enabled)
    }

    fun saveBatteryPowerSaveColorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_POWER_SAVE_COLOR, enabled)
    }

    fun saveBatteryHealthFrameColorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BATTERY_HEALTH_FRAME_COLOR, enabled)
    }

    fun saveBatteryNormalChargingColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_NORMAL_CHARGING_COLOR_VALUE, color)
    }

    fun saveBatteryFastChargingColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_FAST_CHARGING_COLOR_VALUE, color)
    }

    fun saveBatteryPerformanceColorValue(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_PERFORMANCE_COLOR_VALUE, color)
    }

    fun saveBatteryLowColorValue(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_LOW_COLOR_VALUE, color)
    }

    fun saveBatteryPowerSaveColorValue(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_POWER_SAVE_COLOR_VALUE, color)
    }

    fun saveBatteryHealthFrameColorValue(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_BATTERY_HEALTH_FRAME_COLOR_VALUE, color)
    }

    fun forceStopScope(): ShellActionResult {
        val scopes = listOf(ScopeKeys.SYSTEM_UI)
        return when (val result = ScopeUtils.restartScope(scopes)) {
            is ScopeUtils.RestartResult.Success -> ShellActionResult(success = true, error = "", exitCode = 0)
            is ScopeUtils.RestartResult.PartialSuccess -> ShellActionResult(
                success = false,
                error = "Partial failure: ${result.failed.joinToString()}",
                exitCode = -1
            )
            is ScopeUtils.RestartResult.Failure -> ShellActionResult(
                success = false,
                error = result.message,
                exitCode = -1
            )
        }
    }

    fun saveNotificationIconLimitEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NOTIFICATION_ICON_LIMIT, enabled)
    }

    fun saveNotificationIconLimit(option: String): Boolean {
        if (option == context.getString(R.string.system_ui_notify_num_unlimited)) {
            prefsUtils.saveIntegerSetting(KEY_NOTIFY_NUM_SIZE, 100)
            return true
        }

        val optionValue = option.toIntOrNull()
        return if (optionValue != null) {
            prefsUtils.saveIntegerSetting(KEY_NOTIFY_NUM_SIZE, optionValue)
            true
        } else {
            Log.e(TAG, "Invalid notification number option: $option")
            false
        }
    }

    private fun notifyNumSizeToOption(value: Int): String {
        return when (value) {
            100 -> context.getString(R.string.system_ui_notify_num_unlimited)
            else -> value.coerceIn(0, 14).toString()
        }
    }

    companion object {
        private const val TAG = "StatusBarSettingsRepository"
        private val KEY_NOTIFY_NUM_SIZE = PreferenceKeys.NOTIFY_NUM_SIZE.name
        private val KEY_DISPLAY_SECONDS = PreferenceKeys.STATUSBAR_DISPLAY_SECONDS.name
        private val KEY_DISPLAY_SECONDS_LONG_PRESS_TOGGLE =
            PreferenceKeys.STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE.name
        private val KEY_CLOCK_RED_ONE = PreferenceKeys.STATUSBAR_CLOCK_RED_ONE.name
        private val KEY_CUSTOM_CLOCK = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK.name
        private val KEY_CUSTOM_CLOCK_FORMAT = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_FORMAT.name
        private val KEY_CLOCK_TEXT_SIZE = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE.name
        private val KEY_CLOCK_TEXT_SIZE_ENABLED = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED.name
        private val KEY_CLOCK_LETTER_SPACING = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING.name
        private val KEY_CLOCK_LETTER_SPACING_ENABLED = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED.name
        private val KEY_CLOCK_TEXT_COLOR = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR.name
        private val KEY_CLOCK_TEXT_COLOR_ENABLED = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED.name
        private val KEY_CLOCK_TEXT_BOLD = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD.name
        private val KEY_CLOCK_TEXT_ITALIC = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC.name
        private val KEY_NOTIFICATION_ICON_LIMIT = PreferenceKeys.NOTIFICATION_ICON_LIMIT.name
        private val KEY_HIDE_NOTIFICATION_OVERFLOW_DOT = PreferenceKeys.HIDE_NOTIFICATION_OVERFLOW_DOT.name
        private val KEY_NATIVE_NOTIFICATION_ICON = PreferenceKeys.NATIVE_NOTIFICATION_ICON.name
        private val KEY_NETWORK_SPEED_SIZE = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_SIZE.name
        private val KEY_NETWORK_SPEED_DOUBLE_LAYER = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_DOUBLELAYER.name
        private val KEY_NETWORK_SPEED_REFRESH_ENABLED = PreferenceKeys.CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL.name
        private val KEY_NETWORK_SPEED_REFRESH_INTERVAL = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_REFRESH_INTERVAL.name
        private val KEY_NETWORK_SPEED_HIDE_SLOW = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_SLOW.name
        private val KEY_NETWORK_SPEED_HIDE_THRESHOLD = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD.name
        private val KEY_NETWORK_SPEED_HIDE_BOTH = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_BOTH.name
        private val KEY_BATTERY_INDICATOR = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name
        private val KEY_BATTERY_EXTERNAL = PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE.name
        private val KEY_BATTERY_CHARGING_COLOR = PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR.name
        private val KEY_BATTERY_PERFORMANCE_COLOR = PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR.name
        private val KEY_BATTERY_PERCENT_BOLD = PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD.name
        private val KEY_BATTERY_STYLE = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE.name
        private val KEY_BATTERY_SEGMENTED_CLASSIC_COLOR =
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR.name
        private val KEY_BATTERY_SEGMENTED_CHARGING_STYLE =
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE.name
        private val KEY_BATTERY_LOW_BLINK = PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK.name
        private val KEY_BATTERY_LOW_BLINK_THRESHOLD =
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD.name
        private val KEY_BATTERY_LOW_COLOR = PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR.name
        private val KEY_BATTERY_POWER_SAVE_COLOR = PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR.name
        private val KEY_BATTERY_HEALTH_FRAME_COLOR =
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR.name
        private val KEY_BATTERY_NORMAL_CHARGING_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE.name
        private val KEY_BATTERY_FAST_CHARGING_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE.name
        private val KEY_BATTERY_PERFORMANCE_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE.name
        private val KEY_BATTERY_LOW_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE.name
        private val KEY_BATTERY_POWER_SAVE_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE.name
        private val KEY_BATTERY_HEALTH_FRAME_COLOR_VALUE =
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE.name
        private const val DEFAULT_REFRESH_INTERVAL = 3.0f

        /** Matches NetworkSpeedPolicy's clamp (500 ms .. 60 s). */
        const val MIN_REFRESH_INTERVAL = 0.5f
        const val MAX_REFRESH_INTERVAL = 60.0f
        val REFRESH_INTERVAL_OPTIONS = listOf(
            0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f, 4.5f, 5.0f,
            6.0f, 7.0f, 8.0f, 9.0f, 10.0f, 15.0f, 20.0f, 30.0f, 45.0f, 60.0f
        )
        private const val DEFAULT_HIDE_THRESHOLD = 10f
    }
}
