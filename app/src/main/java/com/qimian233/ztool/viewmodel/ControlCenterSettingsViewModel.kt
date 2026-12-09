package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.systemui.ControlCenterSettingsRepository
import com.qimian233.ztool.data.systemui.HeadUpTileOption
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
        val loaded = loadInitialState()
        _uiState.value = loaded
        if (loaded.customHeadUpTiles && loaded.availableHeadUpTiles.isEmpty()) {
            loadAvailableHeadUpTiles()
        }
    }

    private fun loadInitialState(): ControlCenterSettingsUiState {
        try {
            val loaded = repository.loadState().withColorText()
            return loaded.copy(
                headUpTileSlot1Label = repository.resolveHeadUpTileLabel(
                    loaded.headUpTileSlot1,
                    loaded.availableHeadUpTiles
                ),
                headUpTileSlot2Label = repository.resolveHeadUpTileLabel(
                    loaded.headUpTileSlot2,
                    loaded.availableHeadUpTiles
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load control center settings", e)
        }
        return ControlCenterSettingsUiState()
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
        saveColorText(
            text = _uiState.value.controlCenterTextColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_CONTROL_CENTER_DATE_COLOR
        ) { color, text ->
            _uiState.value = _uiState.value.copy(
                controlCenterTextColor = color,
                controlCenterTextColorText = text
            )
            repository.saveTextColor(color)
        }
    }

    fun setControlCenterClockColorText(value: String) {
        _uiState.value = _uiState.value.copy(controlCenterTextColorText = value.sanitizeArgbColorText())
    }

    fun setTextBold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(textBold = enabled)
        repository.saveTextBold(enabled)
    }

    fun setQsRoundCorner(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(qsRoundCorner = enabled)
        repository.saveQsRoundCorner(enabled)
    }

    fun setQsHeadUpRoundCornerRadius(value: Int) {
        _uiState.value = _uiState.value.copy(qsHeadUpRoundCornerRadius = value)
        repository.saveQsHeadUpRoundCornerRadius(value)
    }

    fun setQsTileRoundCornerRadius(value: Int) {
        _uiState.value = _uiState.value.copy(qsTileRoundCornerRadius = value)
        repository.saveQsTileRoundCornerRadius(value)
    }

    fun setCustomQsColor(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(customQsColor = enabled)
        repository.saveCustomQsColor(enabled)
        if (enabled) {
            repository.saveCustomQsActiveColor(current.customQsActiveColor)
        }
    }

    fun setCustomLabelColor(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(customLabelColor = enabled)
        repository.saveCustomLabelColor(enabled)
        if (enabled) {
            repository.saveCustomLabelActiveColor(current.customLabelActiveColor)
        }
    }

    fun setCustomSecondLabelColor(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(customSecondLabelColor = enabled)
        repository.saveCustomSecondLabelColor(enabled)
        if (enabled) {
            repository.saveCustomSecondLabelActiveColor(current.customSecondLabelActiveColor)
        }
    }

    fun setNoTileLabels(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(noTileLabels = enabled)
        repository.saveNoTileLabels(enabled)
    }

    fun setMediaOutputDialogCenter(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(mediaOutputDialogCenter = enabled)
        repository.saveMediaOutputDialogCenter(enabled)
    }

    fun setMediaOutputDialogColor(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(mediaOutputDialogColor = enabled)
        repository.saveMediaOutputDialogColor(enabled)
    }

    fun setCustomQsActiveColorText(value: String) {
        _uiState.value = _uiState.value.copy(customQsActiveColorText = value.sanitizeArgbColorText())
    }

    fun setCustomLabelActiveColorText(value: String) {
        _uiState.value = _uiState.value.copy(customLabelActiveColorText = value.sanitizeArgbColorText())
    }

    fun setCustomSecondLabelActiveColorText(value: String) {
        _uiState.value = _uiState.value.copy(customSecondLabelActiveColorText = value.sanitizeArgbColorText())
    }

    fun setHeadUpTileColorEnabled(slot: Int, enabled: Boolean) {
        updateHeadUpTileColor(slot) { it.copy(enabled = enabled) }
        repository.saveHeadUpTileColorEnabled(slot, enabled)
    }

    fun setHeadUpTileBgColorEnabled(slot: Int, enabled: Boolean) {
        val currentColor = slotState(slot).bgColor
        updateHeadUpTileColor(slot) { it.copy(bgEnabled = enabled) }
        repository.saveHeadUpTileBgColorEnabled(slot, enabled)
        if (enabled) {
            repository.saveHeadUpTileBgColor(slot, currentColor)
        }
    }

    fun setHeadUpTileBgColorText(slot: Int, value: String) {
        val sanitized = value.sanitizeArgbColorText()
        updateHeadUpTileColor(slot) { it.copy(bgColorText = sanitized) }
    }

    fun finishHeadUpTileBgColorEditing(slot: Int) {
        saveColorText(
            text = slotState(slot).bgColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_QS_ACTIVE_COLOR
        ) { color, text ->
            updateHeadUpTileColor(slot) { it.copy(bgColor = color, bgColorText = text) }
            repository.saveHeadUpTileBgColor(slot, color)
        }
    }

    fun setHeadUpTileLabelColorEnabled(slot: Int, enabled: Boolean) {
        val currentColor = slotState(slot).labelColor
        updateHeadUpTileColor(slot) { it.copy(labelEnabled = enabled) }
        repository.saveHeadUpTileLabelColorEnabled(slot, enabled)
        if (enabled) {
            repository.saveHeadUpTileLabelColor(slot, currentColor)
        }
    }

    fun setHeadUpTileLabelColorText(slot: Int, value: String) {
        val sanitized = value.sanitizeArgbColorText()
        updateHeadUpTileColor(slot) { it.copy(labelColorText = sanitized) }
    }

    fun finishHeadUpTileLabelColorEditing(slot: Int) {
        saveColorText(
            text = slotState(slot).labelColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR
        ) { color, text ->
            updateHeadUpTileColor(slot) { it.copy(labelColor = color, labelColorText = text) }
            repository.saveHeadUpTileLabelColor(slot, color)
        }
    }

    fun setHeadUpTileSecondLabelColorEnabled(slot: Int, enabled: Boolean) {
        val currentColor = slotState(slot).secondLabelColor
        updateHeadUpTileColor(slot) { it.copy(secondLabelEnabled = enabled) }
        repository.saveHeadUpTileSecondLabelColorEnabled(slot, enabled)
        if (enabled) {
            repository.saveHeadUpTileSecondLabelColor(slot, currentColor)
        }
    }

    fun setHeadUpTileSecondLabelColorText(slot: Int, value: String) {
        val sanitized = value.sanitizeArgbColorText()
        updateHeadUpTileColor(slot) { it.copy(secondLabelColorText = sanitized) }
    }

    fun finishHeadUpTileSecondLabelColorEditing(slot: Int) {
        saveColorText(
            text = slotState(slot).secondLabelColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR
        ) { color, text ->
            updateHeadUpTileColor(slot) {
                it.copy(secondLabelColor = color, secondLabelColorText = text)
            }
            repository.saveHeadUpTileSecondLabelColor(slot, color)
        }
    }

    private fun slotState(slot: Int): HeadUpTileColorUiState =
        if (slot == 1) _uiState.value.headUpTile1Color else _uiState.value.headUpTile2Color

    private fun updateHeadUpTileColor(
        slot: Int,
        transform: (HeadUpTileColorUiState) -> HeadUpTileColorUiState
    ) {
        val current = _uiState.value
        _uiState.value = if (slot == 1) {
            current.copy(headUpTile1Color = transform(current.headUpTile1Color))
        } else {
            current.copy(headUpTile2Color = transform(current.headUpTile2Color))
        }
    }

    fun setCustomQsColorSwitch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(customQsColorGeneralSwitch = enabled)
        repository.saveCustomQsColorSwitch(enabled)
    }

    fun setNotificationCenterBlurEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(notificationCenterBlurEnabled = enabled)
        repository.saveNotificationCenterBlurEnabled(enabled)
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

    fun setControlCenterLongPressEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(controlCenterLongPressEnabled = enabled)
        repository.saveControlCenterLongPressEnabled(enabled)
    }

    fun setVolumeDetailPanelEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeDetailPanelEnabled = enabled)
        repository.saveVolumeDetailPanelEnabled(enabled)
    }

    fun setHideDetailIndicatorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideDetailIndicatorEnabled = enabled)
        repository.saveHideDetailIndicatorEnabled(enabled)
    }

    fun setCustomHeadUpTiles(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(customHeadUpTiles = enabled)
        repository.saveCustomHeadUpTiles(enabled)
        if (enabled && _uiState.value.availableHeadUpTiles.isEmpty()) {
            loadAvailableHeadUpTiles()
        }
    }

    fun loadAvailableHeadUpTiles() {
        if (_uiState.value.isLoadingHeadUpTiles) return
        _uiState.value = _uiState.value.copy(isLoadingHeadUpTiles = true)
        viewModelScope.launch(Dispatchers.IO) {
            val options = runCatching { repository.loadAvailableHeadUpTiles() }
                .getOrDefault(emptyList())
            withContext(Dispatchers.Main) {
                val current = _uiState.value
                _uiState.value = current.copy(
                    availableHeadUpTiles = options,
                    headUpTileSlot1Label = repository.resolveHeadUpTileLabel(
                        current.headUpTileSlot1,
                        options
                    ),
                    headUpTileSlot2Label = repository.resolveHeadUpTileLabel(
                        current.headUpTileSlot2,
                        options
                    ),
                    isLoadingHeadUpTiles = false
                )
            }
        }
    }

    fun openHeadUpSlotPicker(slot: Int) {
        _uiState.value = _uiState.value.copy(activeHeadUpSlotPicker = slot)
        loadAvailableHeadUpTiles()
    }

    fun dismissHeadUpSlotPicker() {
        _uiState.value = _uiState.value.copy(activeHeadUpSlotPicker = null)
    }

    fun selectHeadUpTile(slot: Int, spec: String) {
        val current = _uiState.value
        val otherSpec = if (slot == 1) current.headUpTileSlot2 else current.headUpTileSlot1
        if (spec.isNotBlank() && spec == otherSpec) {
            return
        }
        repository.saveHeadUpTileSlot(slot, spec)
        val label = repository.resolveHeadUpTileLabel(spec, current.availableHeadUpTiles)
        _uiState.value = if (slot == 1) {
            current.copy(
                headUpTileSlot1 = spec,
                headUpTileSlot1Label = label,
                activeHeadUpSlotPicker = null
            )
        } else {
            current.copy(
                headUpTileSlot2 = spec,
                headUpTileSlot2Label = label,
                activeHeadUpSlotPicker = null
            )
        }
    }

    fun setExpandQsPanelPortrait(enabled: Boolean) {
        repository.saveExpandQsPanelPortrait(enabled)
        // Reload the state to reflect coupled fields such as sliderStyleForcedByQsPanel
        _uiState.value = loadInitialState()
    }

    fun setPortraitSplitShade(enabled: Boolean) {
        repository.savePortraitSplitShade(enabled)
        // Reload the state to reflect coupled fields such as expandQsPanelPortrait and sliderStyleForcedByQsPanel
        _uiState.value = loadInitialState()
    }

    fun setPortraitSplitShadeCustomColumns(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(portraitSplitShadeCustomColumns = enabled)
        repository.savePortraitSplitShadeCustomColumns(enabled)
    }

    fun setPortraitSplitShadeTileColumns(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN,
            ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX
        )
        _uiState.value = _uiState.value.copy(portraitSplitShadeTileColumns = coerced)
        repository.savePortraitSplitShadeTileColumns(coerced)
    }

    fun setSplitShadeAlignNotifications(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(splitShadeAlignNotifications = enabled)
        repository.saveSplitShadeAlignNotifications(enabled)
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

    fun setQsPanelWidthPercent(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterSettingsRepository.QS_PANEL_WIDTH_MIN,
            ControlCenterSettingsRepository.QS_PANEL_WIDTH_MAX
        )
        _uiState.value = _uiState.value.copy(qsPanelWidthPercent = coerced)
        repository.saveQsPanelWidthPercent(coerced)
    }

    fun setQsTileColumns(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterSettingsRepository.QS_TILE_COLUMNS_MIN,
            ControlCenterSettingsRepository.QS_TILE_COLUMNS_MAX
        )
        _uiState.value = _uiState.value.copy(qsTileColumns = coerced)
        repository.saveQsTileColumns(coerced)
    }

    fun setNotificationCenterBlurPercent(value: Int) {
        val coercedValue = value.coerceIn(
            ControlCenterSettingsRepository.NOTIFICATION_CENTER_BLUR_MIN_PERCENT,
            ControlCenterSettingsRepository.NOTIFICATION_CENTER_BLUR_MAX_PERCENT
        )
        _uiState.value = _uiState.value.copy(notificationCenterBlurPercent = coercedValue)
        repository.saveNotificationCenterBlurPercent(coercedValue)
    }

    fun finishCustomQsActiveColorEditing() {
        saveColorText(
            text = _uiState.value.customQsActiveColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_QS_ACTIVE_COLOR
        ) { color, text ->
            _uiState.value =
                _uiState.value.copy(customQsActiveColor = color, customQsActiveColorText = text)
            repository.saveCustomQsActiveColor(color)
        }
    }

    fun finishCustomLabelActiveColorEditing() {
        saveColorText(
            text = _uiState.value.customLabelActiveColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR
        ) { color, text ->
            _uiState.value = _uiState.value.copy(
                customLabelActiveColor = color,
                customLabelActiveColorText = text
            )
            repository.saveCustomLabelActiveColor(color)
        }
    }

    fun finishCustomSecondLabelActiveColorEditing() {
        saveColorText(
            text = _uiState.value.customSecondLabelActiveColorText,
            fallback = ControlCenterSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR
        ) { color, text ->
            _uiState.value = _uiState.value.copy(
                customSecondLabelActiveColor = color,
                customSecondLabelActiveColorText = text
            )
            repository.saveCustomSecondLabelActiveColor(color)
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
        private const val TAG = "ControlCenterSettingsViewModel"
    }
}

private fun saveColorText(
    text: String,
    fallback: Int,
    update: (color: Int, text: String) -> Unit
) {
    val normalized = text.normalizeArgbColorTextOrNull() ?: fallback.toArgbText()
    val color = normalized.toLongOrNull(16)?.toInt() ?: fallback
    update(color, normalized)
}

private fun ControlCenterSettingsUiState.withColorText(): ControlCenterSettingsUiState {
    return copy(
        customQsActiveColorText = customQsActiveColor.toArgbText(),
        customLabelActiveColorText = customLabelActiveColor.toArgbText(),
        customSecondLabelActiveColorText = customSecondLabelActiveColor.toArgbText(),
        headUpTile1Color = headUpTile1Color.withColorText(),
        headUpTile2Color = headUpTile2Color.withColorText(),
        noTileLabels = noTileLabels
    )
}

private fun HeadUpTileColorUiState.withColorText(): HeadUpTileColorUiState {
    return copy(
        bgColorText = bgColor.toArgbText(),
        labelColorText = labelColor.toArgbText(),
        secondLabelColorText = secondLabelColor.toArgbText()
    )
}

private fun Int.toArgbText(): String {
    return "%08X".format(this)
}

data class HeadUpTileColorUiState(
    val enabled: Boolean = false,
    val bgEnabled: Boolean = false,
    val bgColor: Int = ControlCenterSettingsRepository.DEFAULT_QS_ACTIVE_COLOR,
    val bgColorText: String = "",
    val labelEnabled: Boolean = false,
    val labelColor: Int = ControlCenterSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR,
    val labelColorText: String = "",
    val secondLabelEnabled: Boolean = false,
    val secondLabelColor: Int = ControlCenterSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR,
    val secondLabelColorText: String = ""
)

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
    val showColorPickerDialog: Boolean = false,
    val showSaveSuccessDialog: Boolean = false,
    val qsRoundCorner: Boolean = false,
    val qsHeadUpRoundCornerRadius: Int = 32,
    val qsTileRoundCornerRadius: Int = 96,
    val customQsColor: Boolean = false,
    val customLabelColor: Boolean = false,
    val customSecondLabelColor: Boolean = false,
    val noTileLabels: Boolean = false,
    val mediaOutputDialogCenter: Boolean = false,
    val mediaOutputDialogColor: Boolean = true,
    val customQsActiveColor: Int = ControlCenterSettingsRepository.DEFAULT_QS_ACTIVE_COLOR,
    val customLabelActiveColor: Int = ControlCenterSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR,
    val customSecondLabelActiveColor: Int = ControlCenterSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR,
    val customQsActiveColorText: String = "",
    val customLabelActiveColorText: String = "",
    val customSecondLabelActiveColorText: String = "",
    val headUpTile1Color: HeadUpTileColorUiState = HeadUpTileColorUiState(),
    val headUpTile2Color: HeadUpTileColorUiState = HeadUpTileColorUiState(),
    val customQsColorGeneralSwitch: Boolean = false,
    val notificationCenterBlurEnabled: Boolean = false,
    val notificationCenterBlurPercent: Int = ControlCenterSettingsRepository.DEFAULT_NOTIFICATION_CENTER_BLUR_PERCENT,
    val volumeSliderPercentageEnabled: Boolean = false,
    val volumeSliderFidelityEnabled: Boolean = false,
    val controlCenterLongPressEnabled: Boolean = false,
    val volumeDetailPanelEnabled: Boolean = false,
    val hideDetailIndicatorEnabled: Boolean = false,
    val customHeadUpTiles: Boolean = false,
    val headUpTileSlot1: String = "",
    val headUpTileSlot2: String = "",
    val headUpTileSlot1Label: String = "",
    val headUpTileSlot2Label: String = "",
    val availableHeadUpTiles: List<HeadUpTileOption> = emptyList(),
    val isLoadingHeadUpTiles: Boolean = false,
    val activeHeadUpSlotPicker: Int? = null,
    val brightnessSliderPercentageEnabled: Boolean = false,
    val expandQsPanelPortrait: Boolean = false,
    val qsPanelWidthPercent: Int = ControlCenterSettingsRepository.DEFAULT_QS_PANEL_WIDTH_PERCENT,
    val qsTileColumns: Int = ControlCenterSettingsRepository.DEFAULT_QS_TILE_COLUMNS,
    val portraitSplitShade: Boolean = false,
    val portraitSplitShadeCustomColumns: Boolean = false,
    val portraitSplitShadeTileColumns: Int = ControlCenterSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
    val splitShadeAlignNotifications: Boolean = false,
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
            cornerRadiusEnabled = qsRoundCorner,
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
    val cornerRadiusEnabled: Boolean,
    val dateSample: String,
    val customDate: Boolean,
    val brightnessPercentVisible: Boolean,
    val volumePercentVisible: Boolean,
    val portraitWidthPercent: Int,
    val portraitTileColumns: Int,
    val portraitLayoutEnabled: Boolean,
    val portraitSplitShade: Boolean = false,
    val portraitSplitShadeCustomColumns: Boolean = false,
    val portraitSplitShadeTileColumns: Int = ControlCenterSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
    val splitShadeAlignNotifications: Boolean = false,
    val sliderStyleEnabled: Boolean,
    val sliderStyleVertical: Boolean,
    val swapSlidersPosition: Boolean,
    val detailIndicatorHidden: Boolean
)
