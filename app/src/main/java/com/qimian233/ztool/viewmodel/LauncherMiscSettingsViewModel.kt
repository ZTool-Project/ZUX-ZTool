package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherMiscSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherMiscSettingsViewModel(
    private val repository: LauncherMiscSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherMiscSettingsUiState())
    val uiState: StateFlow<LauncherMiscSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher misc settings", e)
        }
    }

    fun setForceStopMode(mode: ForceStopMode) {
        _uiState.value = _uiState.value.copy(forceStopMode = mode)
        repository.saveForceStopMode(mode)
    }

    fun setForceStopWhitelist(packageNames: List<String>) {
        packageNames.forEach {
            Log.d(TAG, "Selected protected app package: $it")
        }
        _uiState.value = _uiState.value.copy(forceStopWhitelist = packageNames)
        repository.saveForceStopWhitelist(packageNames)
    }

    fun loadUserInstalledPackageNames(): List<String> {
        return repository.loadUserInstalledPackageNames()
    }

    fun setCleanSearch(value: Boolean) {
        _uiState.value = _uiState.value.copy(cleanGlobalSearch = false)
        repository.saveCleanSearch(value)
    }

    fun setRemoveSearchRecommend(value: Boolean) {
        _uiState.value = _uiState.value.copy(removeSearchRecommend = false)
        repository.saveRemoveSearchRecommend(value)
    }

    fun setRemoveHotWordView(value: Boolean) {
        _uiState.value = _uiState.value.copy(removeHotWordView = false)
        repository.saveRemoveHotWordView(value)
    }

    fun setCloudFolderAutoDismiss(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(cloudFolderDismiss = enabled)
        repository.saveCloudFolderAutoDismiss(enabled)
    }

    fun setLauncherBatchUninstall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(launcherBatchUninstall = enabled)
        repository.saveLauncherBatchUninstall(enabled)
    }

    fun setLauncherLiquidGlass(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(launcherLiquidGlass = enabled)
        repository.saveLauncherLiquidGlass(enabled)
    }

    fun setLauncherInterruptSensitivity(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(launcherInterruptSensitivity = enabled)
        repository.saveLauncherInterruptSensitivity(enabled)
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
        const val TAG = "LauncherMiscSettings"
    }
}

enum class ForceStopMode {
    Default,
    AllApps,
    Whitelist
}

data class LauncherMiscSettingsUiState(
    val forceStopMode: ForceStopMode = ForceStopMode.Default,
    val forceStopWhitelist: List<String> = emptyList(),
    val cleanGlobalSearch: Boolean = false,
    val removeHotWordView: Boolean = false,
    val removeSearchRecommend: Boolean = false,
    val cloudFolderDismiss: Boolean = false,
    val launcherBatchUninstall: Boolean = false,
    val launcherLiquidGlass: Boolean = false,
    val launcherInterruptSensitivity: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
) {
    val forceStopWhitelistCount: Int
        get() = forceStopWhitelist.size
}
