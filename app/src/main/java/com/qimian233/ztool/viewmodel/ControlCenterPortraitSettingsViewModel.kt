package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.systemui.ControlCenterPortraitSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ControlCenterPortraitSettingsViewModel(
    private val repository: ControlCenterPortraitSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ControlCenterPortraitSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        val current = _uiState.value
        _uiState.value = loadInitialState().copy(restartState = current.restartState)
    }

    private fun loadInitialState(): ControlCenterPortraitSettingsUiState {
        return try {
            repository.loadState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load control center portrait settings", e)
            ControlCenterPortraitSettingsUiState()
        }
    }

    fun setExpandQsPanelPortrait(enabled: Boolean) {
        repository.saveExpandQsPanelPortrait(enabled)
        loadSettings()
    }

    fun setQsPanelWidthPercent(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterPortraitSettingsRepository.QS_PANEL_WIDTH_MIN,
            ControlCenterPortraitSettingsRepository.QS_PANEL_WIDTH_MAX
        )
        _uiState.value = _uiState.value.copy(qsPanelWidthPercent = coerced)
        repository.saveQsPanelWidthPercent(coerced)
    }

    fun setQsTileColumns(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterPortraitSettingsRepository.QS_TILE_COLUMNS_MIN,
            ControlCenterPortraitSettingsRepository.QS_TILE_COLUMNS_MAX
        )
        _uiState.value = _uiState.value.copy(qsTileColumns = coerced)
        repository.saveQsTileColumns(coerced)
    }

    fun setPortraitSplitShade(enabled: Boolean) {
        repository.savePortraitSplitShade(enabled)
        loadSettings()
    }

    fun setPortraitSplitShadeCustomColumns(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(portraitSplitShadeCustomColumns = enabled)
        repository.savePortraitSplitShadeCustomColumns(enabled)
    }

    fun setPortraitSplitShadeTileColumns(value: Int) {
        val coerced = value.coerceIn(
            ControlCenterPortraitSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN,
            ControlCenterPortraitSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX
        )
        _uiState.value = _uiState.value.copy(portraitSplitShadeTileColumns = coerced)
        repository.savePortraitSplitShadeTileColumns(coerced)
    }

    fun setSplitShadeAlignNotifications(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(splitShadeAlignNotifications = enabled)
        repository.saveSplitShadeAlignNotifications(enabled)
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
        const val TAG = "ControlCenterPortraitSettingsViewModel"
    }
}

data class ControlCenterPortraitSettingsUiState(
    val expandQsPanelPortrait: Boolean = false,
    val qsPanelWidthPercent: Int = ControlCenterPortraitSettingsRepository.DEFAULT_QS_PANEL_WIDTH_PERCENT,
    val qsTileColumns: Int = ControlCenterPortraitSettingsRepository.DEFAULT_QS_TILE_COLUMNS,
    val portraitSplitShade: Boolean = false,
    val portraitSplitShadeCustomColumns: Boolean = false,
    val portraitSplitShadeTileColumns: Int =
        ControlCenterPortraitSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
    val splitShadeAlignNotifications: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
