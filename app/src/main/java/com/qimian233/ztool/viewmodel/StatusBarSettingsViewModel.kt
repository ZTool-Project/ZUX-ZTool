package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.systemui.StatusBarSettingsRepository
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryBlinkSpec
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorPolicy
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorStyle
import com.qimian233.ztool.hook.modules.systemui.statusbar.SegmentedChargingStyle
import com.qimian233.ztool.ui.components.normalizeArgbColorTextOrNull
import com.qimian233.ztool.ui.components.sanitizeArgbColorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BatteryColorSlot {
    NORMAL_CHARGING,
    FAST_CHARGING,
    PERFORMANCE,
    LOW_BATTERY,
    POWER_SAVE,
    HEALTH_FRAME
}

class StatusBarSettingsViewModel(
    private val repository: StatusBarSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<StatusBarSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        _uiState.value = loadInitialState()
    }

    private fun loadInitialState(): StatusBarSettingsUiState {
        try {
            return repository.loadState().withColorTexts()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load status bar settings", e)
        }
        return StatusBarSettingsUiState()
    }

    fun setDisplaySeconds(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(displaySeconds = enabled)
        repository.saveDisplaySeconds(enabled)
    }

    fun setDisplaySecondsLongPressToggle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(displaySecondsLongPressToggle = enabled)
        repository.saveDisplaySecondsLongPressToggle(enabled)
    }

    fun setClockRedOneHour(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(clockRedOneHour = enabled)
        repository.saveClockRedOneHour(enabled)
    }

    fun setCustomClock(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(
            customClock = enabled,
            clockPreview = if (enabled) repository.buildClockPreview(current.clockFormat) else current.clockPreview,
            clockPreviewFormatted = if (enabled) repository.buildFormattedClockPreview(current.clockFormat) else current.clockPreviewFormatted
        )
        repository.saveCustomClock(enabled)
    }

    fun setClockFormat(format: String) {
        _uiState.value = _uiState.value.copy(
            clockFormat = format,
            clockPreview = repository.buildClockPreview(format),
            clockPreviewFormatted = repository.buildFormattedClockPreview(format)
        )
    }

    fun saveClockFormat() {
        repository.saveClockFormat(_uiState.value.clockFormat)
        _uiState.value = _uiState.value.copy(showSaveSuccessDialog = true)
    }

    fun setTextSizeEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textSizeEnabled = enabled)
        repository.saveTextSizeEnabled(enabled)
    }

    fun setTextSize(value: Float) {
        _uiState.value = _uiState.value.copy(textSize = value)
        repository.saveTextSize(value)
    }

    fun setLetterSpacingEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(letterSpacingEnabled = enabled)
        repository.saveLetterSpacingEnabled(enabled)
    }

    fun setLetterSpacing(value: Float) {
        _uiState.value = _uiState.value.copy(letterSpacing = value)
        repository.saveLetterSpacing(value)
    }

    fun setTextColorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textColorEnabled = enabled)
        repository.saveTextColorEnabled(enabled)
    }

    fun setTextColorText(value: String) {
        _uiState.value = _uiState.value.copy(textColorText = value.sanitizeArgbColorText())
    }

    fun finishTextColorEditing() {
        val current = _uiState.value
        val normalized = current.textColorText.normalizeArgbColorTextOrNull()
            ?: current.textColor.toArgbText()
        val color = normalized.toLongOrNull(16)?.toInt() ?: current.textColor
        _uiState.value = current.copy(
            textColor = color,
            textColorText = normalized
        )
        repository.saveTextColor(color)
    }

    fun setTextBold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textBold = enabled)
        repository.saveTextBold(enabled)
    }

    fun setTextItalic(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textItalic = enabled)
        repository.saveTextItalic(enabled)
    }

    fun setNotificationIconLimitEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(notificationIconLimitEnabled = enabled)
        repository.saveNotificationIconLimitEnabled(enabled)
    }

    fun setNotificationIconLimit(option: String): Boolean {
        _uiState.value = _uiState.value.copy(notificationIconLimitOption = option)
        return repository.saveNotificationIconLimit(option)
    }

    fun setNativeNotificationIcon(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(nativeNotificationIcon = enabled)
        repository.saveNativeNotificationIcon(enabled)
    }

    fun setHideNotificationOverflowDot(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideNotificationOverflowDot = enabled)
        repository.saveHideNotificationOverflowDot(enabled)
    }

    fun setChipsFilterEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsFilterEnabled = enabled)
        repository.saveChipsFilterEnabled(enabled)
    }

    fun setChipsHideNotification(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideNotification = enabled)
        repository.saveChipsHideNotification(enabled)
    }

    fun setChipsHideMedia(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideMedia = enabled)
        repository.saveChipsHideMedia(enabled)
    }

    fun setChipsHideCharging(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideCharging = enabled)
        repository.saveChipsHideCharging(enabled)
    }

    fun setChipsHideFlashlight(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideFlashlight = enabled)
        repository.saveChipsHideFlashlight(enabled)
    }

    fun setChipsHideBluetoothHeadset(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideBluetoothHeadset = enabled)
        repository.saveChipsHideBluetoothHeadset(enabled)
    }

    fun setChipsHideWelcomeBack(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideWelcomeBack = enabled)
        repository.saveChipsHideWelcomeBack(enabled)
    }

    fun setChipsHideCall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideCall = enabled)
        repository.saveChipsHideCall(enabled)
    }

    fun setChipsHideScreenRecord(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideScreenRecord = enabled)
        repository.saveChipsHideScreenRecord(enabled)
    }

    fun setChipsHideShareToApp(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideShareToApp = enabled)
        repository.saveChipsHideShareToApp(enabled)
    }

    fun setChipsHideCastToOtherDevice(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chipsHideCastToOtherDevice = enabled)
        repository.saveChipsHideCastToOtherDevice(enabled)
    }

    fun setNetworkSpeedSize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(networkSpeedSize = enabled)
        repository.saveNetworkSpeedSize(enabled)
    }

    fun setNetworkSpeedDoubleLayer(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(networkSpeedDoubleLayer = enabled)
        repository.saveNetworkSpeedDoubleLayer(enabled)
    }

    fun setNetworkSpeedRefreshEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(networkSpeedRefreshEnabled = enabled)
        repository.saveNetworkSpeedRefreshEnabled(enabled)
    }

    fun setNetworkSpeedRefreshInterval(value: Float, enableIfDisabled: Boolean = true) {
        val clamped = value.coerceIn(
            StatusBarSettingsRepository.MIN_REFRESH_INTERVAL,
            StatusBarSettingsRepository.MAX_REFRESH_INTERVAL
        )
        val shouldEnable = enableIfDisabled && !_uiState.value.networkSpeedRefreshEnabled
        _uiState.value = _uiState.value.copy(
            networkSpeedRefreshEnabled = _uiState.value.networkSpeedRefreshEnabled || shouldEnable,
            networkSpeedRefreshInterval = clamped
        )
        if (shouldEnable) {
            repository.saveNetworkSpeedRefreshEnabled(true)
        }
        repository.saveNetworkSpeedRefreshInterval(clamped)
    }

    fun setNetworkSpeedHideSlow(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(networkSpeedHideSlow = enabled)
        repository.saveNetworkSpeedHideSlow(enabled)
    }

    fun setNetworkSpeedHideThreshold(value: Float) {
        _uiState.value = _uiState.value.copy(networkSpeedHideThreshold = value)
        repository.saveNetworkSpeedHideThreshold(value)
    }

    fun setNetworkSpeedHideBoth(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(networkSpeedHideBoth = enabled)
        repository.saveNetworkSpeedHideBoth(enabled)
    }

    fun setBatteryIndicatorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryIndicatorEnabled = enabled)
        repository.saveBatteryIndicatorEnabled(enabled)
    }

    fun setBatteryExternal(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryExternal = enabled)
        repository.saveBatteryExternal(enabled)
    }

    fun setBatteryChargingColor(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryChargingColor = enabled)
        repository.saveBatteryChargingColor(enabled)
    }

    fun setBatteryPerformanceColor(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryPerformanceColor = enabled)
        repository.saveBatteryPerformanceColor(enabled)
    }

    fun setBatteryPercentBold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryPercentBold = enabled)
        repository.saveBatteryPercentBold(enabled)
    }

    fun setBatteryStyle(style: BatteryIndicatorStyle) {
        _uiState.value = _uiState.value.copy(batteryStyle = style)
        repository.saveBatteryStyle(style)
    }

    fun setBatterySegmentedClassicColor(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batterySegmentedClassicColor = enabled)
        repository.saveBatterySegmentedClassicColor(enabled)
    }

    fun setBatterySegmentedChargingStyle(style: SegmentedChargingStyle) {
        _uiState.value = _uiState.value.copy(batterySegmentedChargingStyle = style)
        repository.saveBatterySegmentedChargingStyle(style)
    }

    fun setBatteryLowBlinkEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryLowBlinkEnabled = enabled)
        repository.saveBatteryLowBlinkEnabled(enabled)
    }

    fun setBatteryLowBlinkThreshold(threshold: Int) {
        val clamped = threshold.coerceIn(
            BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MIN_THRESHOLD,
            BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MAX_THRESHOLD
        )
        if (_uiState.value.batteryLowBlinkThreshold == clamped) return
        _uiState.value = _uiState.value.copy(batteryLowBlinkThreshold = clamped)
        repository.saveBatteryLowBlinkThreshold(clamped)
    }

    fun setBatteryLowColorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryLowColorEnabled = enabled)
        repository.saveBatteryLowColorEnabled(enabled)
    }

    fun setBatteryPowerSaveColorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryPowerSaveColorEnabled = enabled)
        repository.saveBatteryPowerSaveColorEnabled(enabled)
    }

    fun setBatteryHealthFrameColorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(batteryHealthFrameColorEnabled = enabled)
        repository.saveBatteryHealthFrameColorEnabled(enabled)
    }

    fun setBatteryColorText(slot: BatteryColorSlot, value: String) {
        val sanitized = value.sanitizeArgbColorText()
        val current = _uiState.value
        _uiState.value = when (slot) {
            BatteryColorSlot.NORMAL_CHARGING -> current.copy(batteryNormalChargingColorText = sanitized)
            BatteryColorSlot.FAST_CHARGING -> current.copy(batteryFastChargingColorText = sanitized)
            BatteryColorSlot.PERFORMANCE -> current.copy(batteryPerformanceColorText = sanitized)
            BatteryColorSlot.LOW_BATTERY -> current.copy(batteryLowColorText = sanitized)
            BatteryColorSlot.POWER_SAVE -> current.copy(batteryPowerSaveColorText = sanitized)
            BatteryColorSlot.HEALTH_FRAME -> current.copy(batteryHealthFrameColorText = sanitized)
        }
    }

    fun finishBatteryColorEditing(slot: BatteryColorSlot) {
        val current = _uiState.value
        val rawText: String
        val fallbackColor: Int
        when (slot) {
            BatteryColorSlot.NORMAL_CHARGING -> {
                rawText = current.batteryNormalChargingColorText
                fallbackColor = current.batteryNormalChargingColor
            }
            BatteryColorSlot.FAST_CHARGING -> {
                rawText = current.batteryFastChargingColorText
                fallbackColor = current.batteryFastChargingColor
            }
            BatteryColorSlot.PERFORMANCE -> {
                rawText = current.batteryPerformanceColorText
                fallbackColor = current.batteryPerformanceColorValue
            }
            BatteryColorSlot.LOW_BATTERY -> {
                rawText = current.batteryLowColorText
                fallbackColor = current.batteryLowColorValue
            }
            BatteryColorSlot.POWER_SAVE -> {
                rawText = current.batteryPowerSaveColorText
                fallbackColor = current.batteryPowerSaveColorValue
            }
            BatteryColorSlot.HEALTH_FRAME -> {
                rawText = current.batteryHealthFrameColorText
                fallbackColor = current.batteryHealthFrameColorValue
            }
        }
        val normalized = rawText.normalizeArgbColorTextOrNull() ?: fallbackColor.toArgbText()
        val color = normalized.toLongOrNull(16)?.toInt() ?: fallbackColor
        when (slot) {
            BatteryColorSlot.NORMAL_CHARGING -> {
                _uiState.value = current.copy(
                    batteryNormalChargingColor = color,
                    batteryNormalChargingColorText = normalized
                )
                repository.saveBatteryNormalChargingColor(color)
            }
            BatteryColorSlot.FAST_CHARGING -> {
                _uiState.value = current.copy(
                    batteryFastChargingColor = color,
                    batteryFastChargingColorText = normalized
                )
                repository.saveBatteryFastChargingColor(color)
            }
            BatteryColorSlot.PERFORMANCE -> {
                _uiState.value = current.copy(
                    batteryPerformanceColorValue = color,
                    batteryPerformanceColorText = normalized
                )
                repository.saveBatteryPerformanceColorValue(color)
            }
            BatteryColorSlot.LOW_BATTERY -> {
                _uiState.value = current.copy(
                    batteryLowColorValue = color,
                    batteryLowColorText = normalized
                )
                repository.saveBatteryLowColorValue(color)
            }
            BatteryColorSlot.POWER_SAVE -> {
                _uiState.value = current.copy(
                    batteryPowerSaveColorValue = color,
                    batteryPowerSaveColorText = normalized
                )
                repository.saveBatteryPowerSaveColorValue(color)
            }
            BatteryColorSlot.HEALTH_FRAME -> {
                _uiState.value = current.copy(
                    batteryHealthFrameColorValue = color,
                    batteryHealthFrameColorText = normalized
                )
                repository.saveBatteryHealthFrameColorValue(color)
            }
        }
    }

    fun showFormatHelpDialog() {
        _uiState.value = _uiState.value.copy(showFormatHelpDialog = true)
    }

    fun dismissFormatHelpDialog() {
        _uiState.value = _uiState.value.copy(showFormatHelpDialog = false)
    }

    fun dismissSaveSuccessDialog() {
        _uiState.value = _uiState.value.copy(showSaveSuccessDialog = false)
    }

    fun showRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = true)
    }

    fun dismissRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = false)
    }

    fun forceStopScope(onResult: (Boolean, String) -> Unit) {
        if (_uiState.value.isRestartProcessing) return
        _uiState.value = _uiState.value.copy(showRestartDialog = false, isRestartProcessing = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = repository.forceStopScope()
                withContext(Dispatchers.Main) { onResult(result.success, result.error) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onResult(false, e.message ?: "") }
            } finally {
                _uiState.value = _uiState.value.copy(isRestartProcessing = false)
            }
        }
    }

    companion object {
        private const val TAG = "StatusBarSettingsViewModel"
    }
}

private fun StatusBarSettingsUiState.withColorTexts(): StatusBarSettingsUiState {
    return copy(
        textColorText = textColor.toArgbText(),
        batteryNormalChargingColorText = batteryNormalChargingColor.toArgbText(),
        batteryFastChargingColorText = batteryFastChargingColor.toArgbText(),
        batteryPerformanceColorText = batteryPerformanceColorValue.toArgbText(),
        batteryLowColorText = batteryLowColorValue.toArgbText(),
        batteryPowerSaveColorText = batteryPowerSaveColorValue.toArgbText(),
        batteryHealthFrameColorText = batteryHealthFrameColorValue.toArgbText()
    )
}

private fun Int.toArgbText(): String {
    return "%08X".format(this)
}

data class StatusBarSettingsUiState(
    val displaySeconds: Boolean = false,
    val displaySecondsLongPressToggle: Boolean = false,
    val clockRedOneHour: Boolean = false,
    val customClock: Boolean = false,
    val clockFormat: String = "",
    val clockPreview: String = "",
    val clockPreviewFormatted: String? = null,
    val textSizeEnabled: Boolean = false,
    val textSize: Float = 16.0f,
    val letterSpacingEnabled: Boolean = false,
    val letterSpacing: Float = 0.1f,
    val textColorEnabled: Boolean = false,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val textColorText: String = "",
    val textBold: Boolean = false,
    val textItalic: Boolean = false,
    val notificationIconLimitEnabled: Boolean = false,
    val notificationIconLimitOption: String = "",
    val hideNotificationOverflowDot: Boolean = false,
    val chipsFilterEnabled: Boolean = false,
    val chipsHideNotification: Boolean = false,
    val chipsHideMedia: Boolean = false,
    val chipsHideCharging: Boolean = false,
    val chipsHideFlashlight: Boolean = false,
    val chipsHideBluetoothHeadset: Boolean = false,
    val chipsHideWelcomeBack: Boolean = false,
    val chipsHideCall: Boolean = false,
    val chipsHideScreenRecord: Boolean = false,
    val chipsHideShareToApp: Boolean = false,
    val chipsHideCastToOtherDevice: Boolean = false,
    val nativeNotificationIcon: Boolean = false,
    val networkSpeedSize: Boolean = false,
    val networkSpeedDoubleLayer: Boolean = false,
    val networkSpeedRefreshEnabled: Boolean = false,
    val networkSpeedRefreshInterval: Float = 3.0f,
    val networkSpeedHideSlow: Boolean = false,
    val networkSpeedHideThreshold: Float = 10f,
    val networkSpeedHideBoth: Boolean = false,
    val batteryIndicatorEnabled: Boolean = false,
    val batteryExternal: Boolean = false,
    val batteryChargingColor: Boolean = false,
    val batteryPerformanceColor: Boolean = false,
    val batteryPercentBold: Boolean = false,
    val batteryStyle: BatteryIndicatorStyle = BatteryIndicatorStyle.DEFAULT_FRAMED,
    val batterySegmentedClassicColor: Boolean = true,
    val batterySegmentedChargingStyle: SegmentedChargingStyle = SegmentedChargingStyle.FILL_FROM_EMPTY,
    val batteryLowBlinkEnabled: Boolean = true,
    val batteryLowBlinkThreshold: Int = BatteryBlinkSpec.DEFAULT_THRESHOLD_PERCENT,
    val batteryLowColorEnabled: Boolean = false,
    val batteryPowerSaveColorEnabled: Boolean = false,
    val batteryHealthFrameColorEnabled: Boolean = false,
    val batteryNormalChargingColor: Int = BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL,
    val batteryNormalChargingColorText: String = "",
    val batteryFastChargingColor: Int = BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL,
    val batteryFastChargingColorText: String = "",
    val batteryPerformanceColorValue: Int = BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL,
    val batteryPerformanceColorText: String = "",
    val batteryLowColorValue: Int = BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL,
    val batteryLowColorText: String = "",
    val batteryPowerSaveColorValue: Int = BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL,
    val batteryPowerSaveColorText: String = "",
    val batteryHealthFrameColorValue: Int = BatteryIndicatorPolicy.COLOR_HEALTH_FRAME,
    val batteryHealthFrameColorText: String = "",
    val showFormatHelpDialog: Boolean = false,
    val showSaveSuccessDialog: Boolean = false,
    val isRestartProcessing: Boolean = false,
    val showRestartDialog: Boolean = false
)
