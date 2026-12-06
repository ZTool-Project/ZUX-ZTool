package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherDockSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherDockSettingsViewModel(
    private val repository: LauncherDockSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherDockSettingsUiState())
    val uiState: StateFlow<LauncherDockSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(
                showDisableDockWarningDialog = current.showDisableDockWarningDialog,
                restartState = current.restartState
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher dock settings", e)
        }
    }

    fun setDisableRecentAppDisplay(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableRecentAppDisplay = enabled)
        repository.saveDisableRecentAppDisplay(enabled)
    }

    fun setMoreBigDock(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(moreBigDock = enabled)
        repository.saveMoreBigDock(enabled)
    }

    fun setDisableDockBar(enabled: Boolean) {
        val showWarning = repository.saveDisableDockBar(enabled)
        val current = _uiState.value
        _uiState.value = if (enabled) {
            current.copy(
                disableDockBar = true,
                moreBigDock = false,
                showDisableDockWarningDialog = showWarning
            )
        } else {
            current.copy(
                disableDockBar = false,
                moreBigDock = repository.loadMoreBigDock(),
                showDisableDockWarningDialog = false
            )
        }
    }

    fun setDisableDockBackground(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableDockBackground = enabled)
        repository.saveDisableDockBackground(enabled)
    }

    fun dismissDisableDockWarningDialog() {
        _uiState.value = _uiState.value.copy(showDisableDockWarningDialog = false)
    }

    fun confirmDisableDockWarning() {
        repository.saveDisableDockWarningConfirmed()
        _uiState.value = _uiState.value.copy(showDisableDockWarningDialog = false)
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
        const val TAG = "LauncherDockSettings"
    }
}

data class LauncherDockSettingsUiState(
    val disableRecentAppDisplay: Boolean = false,
    val moreBigDock: Boolean = false,
    val disableDockBar: Boolean = false,
    val disableDockBackground: Boolean = false,
    val showDisableDockWarningDialog: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
