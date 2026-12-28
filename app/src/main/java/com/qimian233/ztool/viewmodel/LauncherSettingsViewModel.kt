package com.qimian233.ztool.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherSettingsViewModel(
    private val repository: LauncherSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherSettingsUiState())
    val uiState: StateFlow<LauncherSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        // UiState has no persisted fields; kept for consistency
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
}

data class LauncherSettingsUiState(
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
