package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherGridSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherGridSettingsViewModel(
    private val repository: LauncherGridSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherGridSettingsUiState())
    val uiState: StateFlow<LauncherGridSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher grid settings", e)
        }
    }

    fun setLauncherNoLabelMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(noLabelMode = enabled)
        repository.saveLauncherNoLabelMode(enabled)
    }

    fun setLauncherDrawerNoLabelMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(drawerNoLabelMode = enabled)
        repository.saveLauncherDrawerNoLabelMode(enabled)
    }

    fun setLauncherHideBluePoint(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideBluePoint = enabled)
        repository.saveLauncherHideBluePoint(enabled)
    }

    fun setCustomGridSize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(customGridSize = enabled)
        repository.saveCustomGridSize(enabled)
    }

    fun setCustomGridRow(value: Int) {
        val current = _uiState.value
        val row = value.coerceIn(
            LauncherGridSettingsRepository.GRID_MIN,
            LauncherGridSettingsRepository.GRID_MAX
        )
        _uiState.value = current.copy(customGridRow = row)
        repository.saveGridValues(row, current.customGridColumn)
    }

    fun setCustomGridColumn(value: Int) {
        val current = _uiState.value
        val column = value.coerceIn(
            LauncherGridSettingsRepository.GRID_MIN,
            LauncherGridSettingsRepository.GRID_MAX
        )
        _uiState.value = current.copy(customGridColumn = column)
        repository.saveGridValues(current.customGridRow, column)
    }

    fun setWideGrid(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(wideGrid = enabled)
        repository.saveWideGrid(enabled)
    }

    fun setWideGridSquare(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(wideGridSquare = enabled)
        repository.saveWideGridSquare(enabled)
    }

    fun setWideGridSideInset(inset: Int) {
        val clamped = inset.coerceIn(
            LauncherGridSettingsRepository.WIDE_GRID_INSET_MIN,
            LauncherGridSettingsRepository.WIDE_GRID_INSET_MAX
        )
        _uiState.value = _uiState.value.copy(wideGridSideInset = clamped)
        repository.saveWideGridSideInset(clamped)
    }

    /** Writes the ColorOS-like side inset for this screen; takes effect after a restart. */
    fun applyColorOsSideInsetPreset() {
        setWideGridSideInset(repository.paritySideInsetDp())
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

    fun dismissRestartSystemDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissSystemDialog())
    }

    fun restartSystem(onFailure: (String) -> Unit) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissSystemDialog())
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restartSystem()
            if (!result.isSuccess) {
                withContext(Dispatchers.Main) {
                    onFailure(result.error.ifBlank { result.output })
                }
            }
        }
    }

    private companion object {
        const val TAG = "LauncherGridSettings"
    }
}

data class LauncherGridSettingsUiState(
    val noLabelMode: Boolean = false,
    val drawerNoLabelMode: Boolean = false,
    val hideBluePoint: Boolean = false,
    val customGridSize: Boolean = false,
    val customGridRow: Int = 4,
    val customGridColumn: Int = 6,
    val wideGrid: Boolean = false,
    val wideGridSquare: Boolean = false,
    val wideGridSideInset: Int = 0,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
