package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.systemui.ControlCenterTilesSettingsRepository
import com.qimian233.ztool.data.systemui.HeadUpTileOption
import com.qimian233.ztool.ui.components.normalizeArgbColorTextOrNull
import com.qimian233.ztool.ui.components.sanitizeArgbColorText
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ControlCenterTilesSettingsViewModel(
    private val repository: ControlCenterTilesSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ControlCenterTilesSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        val current = _uiState.value
        val loaded = loadInitialState(current.availableHeadUpTiles).copy(
            availableHeadUpTiles = current.availableHeadUpTiles,
            isLoadingHeadUpTiles = current.isLoadingHeadUpTiles,
            activeHeadUpSlotPicker = current.activeHeadUpSlotPicker,
            restartState = current.restartState
        )
        _uiState.value = loaded
        if (loaded.customHeadUpTiles && loaded.availableHeadUpTiles.isEmpty()) {
            loadAvailableHeadUpTiles()
        }
    }

    private fun loadInitialState(
        availableOptions: List<HeadUpTileOption> = emptyList()
    ): ControlCenterTilesSettingsUiState {
        try {
            val loaded = repository.loadState().withColorText()
            return loaded.copy(
                headUpTileSlot1Label = repository.resolveHeadUpTileLabel(
                    loaded.headUpTileSlot1,
                    availableOptions
                ),
                headUpTileSlot2Label = repository.resolveHeadUpTileLabel(
                    loaded.headUpTileSlot2,
                    availableOptions
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load control center tiles settings", e)
        }
        return ControlCenterTilesSettingsUiState()
    }

    fun setQsHeadUpRoundCorner(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(qsHeadUpRoundCorner = enabled)
        repository.saveQsHeadUpRoundCorner(enabled)
    }

    fun setQsTileRoundCorner(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(qsTileRoundCorner = enabled)
        repository.saveQsTileRoundCorner(enabled)
    }

    fun setQsHeadUpRoundCornerRadius(value: Int) {
        val coercedValue = value.coerceIn(
            ControlCenterTilesSettingsRepository.ROUND_CORNER_MIN_RADIUS,
            ControlCenterTilesSettingsRepository.ROUND_CORNER_MAX_RADIUS
        )
        _uiState.value = _uiState.value.copy(qsHeadUpRoundCornerRadius = coercedValue)
        repository.saveQsHeadUpRoundCornerRadius(coercedValue)
    }

    fun setQsTileRoundCornerRadius(value: Int) {
        val coercedValue = value.coerceIn(
            ControlCenterTilesSettingsRepository.ROUND_CORNER_MIN_RADIUS,
            ControlCenterTilesSettingsRepository.ROUND_CORNER_MAX_RADIUS
        )
        _uiState.value = _uiState.value.copy(qsTileRoundCornerRadius = coercedValue)
        repository.saveQsTileRoundCornerRadius(coercedValue)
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
        _uiState.value =
            _uiState.value.copy(customSecondLabelActiveColorText = value.sanitizeArgbColorText())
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
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_QS_ACTIVE_COLOR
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
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR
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
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR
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

    fun setControlCenterLongPressEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(controlCenterLongPressEnabled = enabled)
        repository.saveControlCenterLongPressEnabled(enabled)
    }

    fun setHideDetailIndicatorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideDetailIndicatorEnabled = enabled)
        repository.saveHideDetailIndicatorEnabled(enabled)
    }

    fun setHideSmallTileDetailIndicatorEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideSmallTileDetailIndicatorEnabled = enabled)
        repository.saveHideSmallTileDetailIndicatorEnabled(enabled)
    }

    fun setSmallTileLongPressDetailEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(smallTileLongPressDetailEnabled = enabled)
        repository.saveSmallTileLongPressDetailEnabled(enabled)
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

    fun finishCustomQsActiveColorEditing() {
        saveColorText(
            text = _uiState.value.customQsActiveColorText,
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_QS_ACTIVE_COLOR
        ) { color, text ->
            _uiState.value =
                _uiState.value.copy(customQsActiveColor = color, customQsActiveColorText = text)
            repository.saveCustomQsActiveColor(color)
        }
    }

    fun finishCustomLabelActiveColorEditing() {
        saveColorText(
            text = _uiState.value.customLabelActiveColorText,
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR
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
            fallback = ControlCenterTilesSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR
        ) { color, text ->
            _uiState.value = _uiState.value.copy(
                customSecondLabelActiveColor = color,
                customSecondLabelActiveColorText = text
            )
            repository.saveCustomSecondLabelActiveColor(color)
        }
    }

    fun showRestartScopeDialog(availableScopes: List<Scope>) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.openScopeDialog(availableScopes))
    }

    fun dismissRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissScopeDialog())
    }

    fun toggleRestartScope(scope: Scope) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.toggleScope(scope))
    }

    fun confirmRestartSelection(onResult: (ScopeUtils.RestartResult) -> Unit) {
        val current = _uiState.value.restartState
        if (current.isRestarting || current.selectedRestartScopes.isEmpty()) return

        when (val plan = ScopeUtils.planRestart(current.selectedRestartScopes)) {
            ScopeUtils.RestartPlan.RebootSystem -> {
                _uiState.value = _uiState.value.copy(restartState = current.openSystemDialog())
            }
            is ScopeUtils.RestartPlan.RestartApps -> {
                _uiState.value = _uiState.value.copy(restartState = current.beginAppRestart())
                viewModelScope.launch(Dispatchers.IO) {
                    val result = repository.restartScopes(plan.scopes)
                    withContext(Dispatchers.Main) {
                        val latest = _uiState.value
                        _uiState.value = latest.copy(
                            restartState = latest.restartState.finishAppRestart()
                        )
                        onResult(result)
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "ControlCenterTilesSettingsViewModel"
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

private fun ControlCenterTilesSettingsUiState.withColorText(): ControlCenterTilesSettingsUiState {
    return copy(
        customQsActiveColorText = customQsActiveColor.toArgbText(),
        customLabelActiveColorText = customLabelActiveColor.toArgbText(),
        customSecondLabelActiveColorText = customSecondLabelActiveColor.toArgbText(),
        headUpTile1Color = headUpTile1Color.withColorText(),
        headUpTile2Color = headUpTile2Color.withColorText()
    )
}

private fun HeadUpTileColorUiState.withColorText(): HeadUpTileColorUiState {
    return copy(
        bgColorText = bgColor.toArgbText(),
        labelColorText = labelColor.toArgbText(),
        secondLabelColorText = secondLabelColor.toArgbText()
    )
}

private fun Int.toArgbText(): String = "%08X".format(this)

data class HeadUpTileColorUiState(
    val enabled: Boolean = false,
    val bgEnabled: Boolean = false,
    val bgColor: Int = ControlCenterTilesSettingsRepository.DEFAULT_QS_ACTIVE_COLOR,
    val bgColorText: String = "",
    val labelEnabled: Boolean = false,
    val labelColor: Int = ControlCenterTilesSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR,
    val labelColorText: String = "",
    val secondLabelEnabled: Boolean = false,
    val secondLabelColor: Int = ControlCenterTilesSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR,
    val secondLabelColorText: String = ""
)

data class ControlCenterTilesSettingsUiState(
    val qsHeadUpRoundCorner: Boolean = false,
    val qsTileRoundCorner: Boolean = false,
    val qsHeadUpRoundCornerRadius: Int = 32,
    val qsTileRoundCornerRadius: Int = 96,
    val customQsColor: Boolean = false,
    val customLabelColor: Boolean = false,
    val customSecondLabelColor: Boolean = false,
    val noTileLabels: Boolean = false,
    val mediaOutputDialogCenter: Boolean = false,
    val mediaOutputDialogColor: Boolean = true,
    val customQsActiveColor: Int = ControlCenterTilesSettingsRepository.DEFAULT_QS_ACTIVE_COLOR,
    val customLabelActiveColor: Int = ControlCenterTilesSettingsRepository.DEFAULT_LABEL_ACTIVE_COLOR,
    val customSecondLabelActiveColor: Int =
        ControlCenterTilesSettingsRepository.DEFAULT_SECOND_LABEL_ACTIVE_COLOR,
    val customQsActiveColorText: String = "",
    val customLabelActiveColorText: String = "",
    val customSecondLabelActiveColorText: String = "",
    val headUpTile1Color: HeadUpTileColorUiState = HeadUpTileColorUiState(),
    val headUpTile2Color: HeadUpTileColorUiState = HeadUpTileColorUiState(),
    val customQsColorGeneralSwitch: Boolean = false,
    val controlCenterLongPressEnabled: Boolean = false,
    val hideDetailIndicatorEnabled: Boolean = false,
    val hideSmallTileDetailIndicatorEnabled: Boolean = false,
    val smallTileLongPressDetailEnabled: Boolean = false,
    val customHeadUpTiles: Boolean = false,
    val headUpTileSlot1: String = "",
    val headUpTileSlot2: String = "",
    val headUpTileSlot1Label: String = "",
    val headUpTileSlot2Label: String = "",
    val availableHeadUpTiles: List<HeadUpTileOption> = emptyList(),
    val isLoadingHeadUpTiles: Boolean = false,
    val activeHeadUpSlotPicker: Int? = null,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
