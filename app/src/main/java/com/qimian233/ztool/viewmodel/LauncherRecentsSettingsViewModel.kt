package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.data.launcher.LauncherRecentsSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherRecentsSettingsViewModel(
    private val repository: LauncherRecentsSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherRecentsSettingsUiState())
    val uiState: StateFlow<LauncherRecentsSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher recents settings", e)
        }
    }

    fun setShowRamInfo(value: Boolean) {
        _uiState.value = _uiState.value.copy(showRamInfo = value)
        repository.saveShowRamInfo(value)
    }

    fun setBeautifyRamInfo(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(beautifyRamInfo = enabled)
        repository.saveBeautifyRamInfo(enabled)
    }

    fun setQuickstepWallpaperZoom(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(quickstepWallpaperZoom = enabled)
        repository.saveQuickstepWallpaperZoom(enabled)
    }

    fun setQuickstepWallpaperZoomMode(mode: String) {
        val normalized = WallpaperZoomModes.normalizeQuickstep(mode)
        _uiState.value = _uiState.value.copy(quickstepWallpaperZoomMode = normalized)
        repository.saveQuickstepWallpaperZoomMode(normalized)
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
        const val TAG = "LauncherRecents"
    }
}

data class LauncherRecentsSettingsUiState(
    val showRamInfo: Boolean = false,
    val beautifyRamInfo: Boolean = false,
    val quickstepWallpaperZoom: Boolean = false,
    val quickstepWallpaperZoomMode: String = WallpaperZoomModes.CONTINUOUS,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
