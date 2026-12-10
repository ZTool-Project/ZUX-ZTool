package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.systemui.ControlCenterPortraitSettingsRepository
import com.qimian233.ztool.data.systemui.ControlCenterSettingsRepository
import com.qimian233.ztool.ui.components.normalizeArgbColorTextOrNull
import com.qimian233.ztool.ui.components.sanitizeArgbColorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ControlCenterSettingsViewModel(
    private val repository: ControlCenterSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ControlCenterSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        _uiState.value = loadInitialState()
    }

    private fun loadInitialState(): ControlCenterSettingsUiState {
        return try {
            repository.loadState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load control center settings", e)
            ControlCenterSettingsUiState()
        }
    }

    fun setCustomDate(enabled: Boolean) {
        val current = _uiState.value
        val nextDateFormat = if (enabled && current.dateFormat.isEmpty()) {
            repository.getDefaultDateFormat()
        } else {
            current.dateFormat
        }

        repository.saveCustomDate(enabled)
        _uiState.value = current.copy(
            customDate = enabled,
            dateFormat = nextDateFormat,
            datePreview = repository.buildDatePreview(nextDateFormat),
            dateSample = repository.formatDateSample(nextDateFormat)
        )
    }

    fun setDateFormat(format: String) {
        _uiState.value = _uiState.value.copy(
            dateFormat = format,
            datePreview = repository.buildDatePreview(format),
            dateSample = repository.formatDateSample(format)
        )
    }

    fun saveDateFormat() {
        repository.saveDateFormat(_uiState.value.dateFormat)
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
        _uiState.value = _uiState.value.copy(controlCenterTextColorEnabled = enabled)
        repository.saveTextColorEnabled(enabled)
    }

    fun finishControlCenterClockColorEditing() {
        val fallback = ControlCenterSettingsRepository.DEFAULT_CONTROL_CENTER_DATE_COLOR
        val normalized = _uiState.value.controlCenterTextColorText.normalizeArgbColorTextOrNull()
            ?: "%08X".format(fallback)
        val color = normalized.toLongOrNull(16)?.toInt() ?: fallback
        _uiState.value = _uiState.value.copy(
            controlCenterTextColor = color,
            controlCenterTextColorText = normalized
        )
        repository.saveTextColor(color)
    }

    fun setControlCenterClockColorText(value: String) {
        _uiState.value = _uiState.value.copy(controlCenterTextColorText = value.sanitizeArgbColorText())
    }

    fun setTextBold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textBold = enabled)
        repository.saveTextBold(enabled)
    }

    fun setNotificationCenterBlurEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(notificationCenterBlurEnabled = enabled)
        repository.saveNotificationCenterBlurEnabled(enabled)
    }

    fun setNotificationCenterBlurPercent(value: Int) {
        val coercedValue = value.coerceIn(
            ControlCenterSettingsRepository.NOTIFICATION_CENTER_BLUR_MIN_PERCENT,
            ControlCenterSettingsRepository.NOTIFICATION_CENTER_BLUR_MAX_PERCENT
        )
        _uiState.value = _uiState.value.copy(notificationCenterBlurPercent = coercedValue)
        repository.saveNotificationCenterBlurPercent(coercedValue)
    }

    fun setBrightnessSliderPercentageEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(brightnessSliderPercentageEnabled = enabled)
        repository.saveBrightnessSliderPercentageEnabled(enabled)
    }

    fun setVolumeSliderPercentageEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeSliderPercentageEnabled = enabled)
        repository.saveVolumeSliderPercentageEnabled(enabled)
    }

    fun setVolumeSliderFidelityEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeSliderFidelityEnabled = enabled)
        repository.saveVolumeSliderFidelityEnabled(enabled)
    }

    fun setVolumeDetailPanelEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeDetailPanelEnabled = enabled)
        repository.saveVolumeDetailPanelEnabled(enabled)
    }

    fun setCustomizeSliderStyle(enabled: Boolean) {
        val current = _uiState.value
        if (current.sliderStyleForcedByQsPanel) return
        _uiState.value = current.copy(customizeSliderStyle = enabled)
        repository.saveCustomizeSliderStyle(enabled)
    }

    fun setSliderStyleValue(isVertical: Boolean) {
        val current = _uiState.value
        if (current.sliderStyleForcedByQsPanel) return
        _uiState.value = current.copy(sliderStyleIsVertical = isVertical)
        repository.saveSliderStyleValue(isVertical)
    }

    fun setSwapSlidersPosition(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(swapSlidersPosition = enabled)
        repository.saveSwapSlidersPosition(enabled)
    }

    fun setSliderRoundCorner(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(sliderRoundCorner = enabled)
        repository.saveSliderRoundCorner(enabled)
    }

    fun setSliderRoundCornerRadius(value: Int) {
        val coercedValue = value.coerceIn(
            ControlCenterSettingsRepository.SLIDER_ROUND_CORNER_MIN_RADIUS,
            ControlCenterSettingsRepository.SLIDER_ROUND_CORNER_MAX_RADIUS
        )
        _uiState.value = _uiState.value.copy(sliderRoundCornerRadius = coercedValue)
        repository.saveSliderRoundCornerRadius(coercedValue)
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
        private const val TAG = "ControlCenterSettingsViewModel"
    }
}

data class ControlCenterSettingsUiState(
    val customDate: Boolean = false,
    val dateFormat: String = "",
    val datePreview: String = "",
    val dateSample: String = "",
    val textSizeEnabled: Boolean = false,
    val textSize: Float = 16.0f,
    val letterSpacingEnabled: Boolean = false,
    val letterSpacing: Float = 0.1f,
    val controlCenterTextColorEnabled: Boolean = false,
    val controlCenterTextColor: Int = 0xFFFFFFFF.toInt(),
    val controlCenterTextColorText: String = "",
    val textBold: Boolean = false,
    val showFormatHelpDialog: Boolean = false,
    val showSaveSuccessDialog: Boolean = false,
    val qsHeadUpRoundCorner: Boolean = false,
    val qsTileRoundCorner: Boolean = false,
    val qsHeadUpRoundCornerRadius: Int = 32,
    val qsTileRoundCornerRadius: Int = 96,
    val sliderRoundCorner: Boolean = false,
    val sliderRoundCornerRadius: Int = ControlCenterSettingsRepository.DEFAULT_SLIDER_ROUND_CORNER_RADIUS,
    val notificationCenterBlurEnabled: Boolean = false,
    val notificationCenterBlurPercent: Int = ControlCenterSettingsRepository.DEFAULT_NOTIFICATION_CENTER_BLUR_PERCENT,
    val volumeSliderPercentageEnabled: Boolean = false,
    val volumeSliderFidelityEnabled: Boolean = false,
    val volumeDetailPanelEnabled: Boolean = false,
    val hideDetailIndicatorEnabled: Boolean = false,
    val brightnessSliderPercentageEnabled: Boolean = false,
    val expandQsPanelPortrait: Boolean = false,
    val qsPanelWidthPercent: Int = ControlCenterPortraitSettingsRepository.DEFAULT_QS_PANEL_WIDTH_PERCENT,
    val qsTileColumns: Int = ControlCenterPortraitSettingsRepository.DEFAULT_QS_TILE_COLUMNS,
    val portraitSplitShade: Boolean = false,
    val portraitSplitShadeCustomColumns: Boolean = false,
    val portraitSplitShadeTileColumns: Int =
        ControlCenterPortraitSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
    val customizeSliderStyle: Boolean = false,
    val sliderStyleIsVertical: Boolean = false,
    val swapSlidersPosition: Boolean = false,
    val sliderStyleForcedByQsPanel: Boolean = false,
    val isRestartProcessing: Boolean = false,
    val showRestartDialog: Boolean = false
) {
    /** Rendering model of the control-center preview, derived from the fields above. */
    val previewConfig: ControlCenterPreviewConfig
        get() = ControlCenterPreviewConfig(
            tileCornerRadiusPx = qsTileRoundCornerRadius,
            headUpCornerRadiusPx = qsHeadUpRoundCornerRadius,
            tileCornerRadiusEnabled = qsTileRoundCorner,
            headUpCornerRadiusEnabled = qsHeadUpRoundCorner,
            sliderCornerRadiusPx = sliderRoundCornerRadius,
            sliderCornerRadiusEnabled = sliderRoundCorner,
            dateSample = dateSample,
            customDate = customDate,
            brightnessPercentVisible = brightnessSliderPercentageEnabled,
            volumePercentVisible = volumeSliderPercentageEnabled,
            portraitWidthPercent = qsPanelWidthPercent,
            portraitTileColumns = qsTileColumns,
            portraitLayoutEnabled = expandQsPanelPortrait,
            portraitSplitShade = portraitSplitShade,
            portraitSplitShadeCustomColumns = portraitSplitShadeCustomColumns,
            portraitSplitShadeTileColumns = portraitSplitShadeTileColumns,
            sliderStyleEnabled = customizeSliderStyle,
            sliderStyleVertical = sliderStyleIsVertical,
            swapSlidersPosition = swapSlidersPosition,
            detailIndicatorHidden = hideDetailIndicatorEnabled
        )
}

/**
 * Everything the control-center preview draws. Radii stay in device px because the hook writes
 * them straight into the tile background drawables.
 */
data class ControlCenterPreviewConfig(
    val tileCornerRadiusPx: Int,
    val headUpCornerRadiusPx: Int,
    val tileCornerRadiusEnabled: Boolean,
    val headUpCornerRadiusEnabled: Boolean,
    val sliderCornerRadiusPx: Int,
    val sliderCornerRadiusEnabled: Boolean,
    val dateSample: String,
    val customDate: Boolean,
    val brightnessPercentVisible: Boolean,
    val volumePercentVisible: Boolean,
    val portraitWidthPercent: Int,
    val portraitTileColumns: Int,
    val portraitLayoutEnabled: Boolean,
    val portraitSplitShade: Boolean = false,
    val portraitSplitShadeCustomColumns: Boolean = false,
    val portraitSplitShadeTileColumns: Int =
        ControlCenterPortraitSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
    val sliderStyleEnabled: Boolean,
    val sliderStyleVertical: Boolean,
    val swapSlidersPosition: Boolean,
    val detailIndicatorHidden: Boolean
)
