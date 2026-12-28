package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.safecenter.SafeCenterSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SafeCenterSettingsViewModel(
    private val repository: SafeCenterSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(SafeCenterSettingsUiState())
    val uiState: StateFlow<SafeCenterSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load safe center settings", e)
        }
    }

    fun setDefaultEnableAutorun(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(defaultEnableAutorun = enabled)
        repository.saveDefaultEnableAutorun(enabled)
    }

    fun setDisableAllVirusScan(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAllVirusScan = enabled)
        repository.saveDisableAllVirusScan(enabled)
    }

    fun setDocumentsUiBypass(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(documentsUiBypass = enabled)
        repository.saveDocumentsUiBypass(enabled)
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
            ScopeUtils.RestartPlan.RebootSystem -> Unit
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

    companion object {
        private const val TAG = "SafeCenterSettings"
    }
}

data class SafeCenterSettingsUiState(
    val defaultEnableAutorun: Boolean = false,
    val disableAllVirusScan: Boolean = false,
    val documentsUiBypass: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
