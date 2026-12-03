package com.qimian233.ztool.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.lsfdevice.DeviceServiceSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DeviceServiceSettingsViewModel(
    private val repository: DeviceServiceSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeviceServiceSettingsUiState())
    val uiState: StateFlow<DeviceServiceSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        val current = _uiState.value
        _uiState.value = repository.loadState().copy(restartState = current.restartState)
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.restartState.markDirty(*scopes)
        if (updated != current.restartState) {
            _uiState.value = current.copy(restartState = updated)
        }
    }

    fun setDisablePush(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disablePush = enabled)
        markDirty(ScopeKeys.LENOVO_DEVICE_SERVICE)
        repository.saveDisablePush(enabled)
    }

    fun setDisableAutoInstall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAutoInstall = enabled)
        markDirty(ScopeKeys.LENOVO_DEVICE_SERVICE)
        repository.saveDisableAutoInstall(enabled)
    }

    fun setDisableAppListReporting(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAppListReporting = enabled)
        markDirty(ScopeKeys.LENOVO_DEVICE_SERVICE)
        repository.saveDisableAppListReporting(enabled)
    }

    fun setDisableTabPushoutSdac(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableTabPushoutSdac = enabled)
        markDirty(ScopeKeys.TAB_PUSHOUT)
        repository.saveDisableTabPushoutSdac(enabled)
    }

    fun showRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.openScopeDialog())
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
                            restartState = latest.restartState.finishAppRestart(plan.scopes, result)
                        )
                        onResult(result)
                    }
                }
            }
        }
    }
}

data class DeviceServiceSettingsUiState(
    val disablePush: Boolean = false,
    val disableAutoInstall: Boolean = false,
    val disableAppListReporting: Boolean = false,
    val disableTabPushoutSdac: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
