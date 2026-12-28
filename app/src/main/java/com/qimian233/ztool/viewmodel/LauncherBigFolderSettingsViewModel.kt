package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherBigFolderSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherBigFolderSettingsViewModel(
    private val repository: LauncherBigFolderSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherBigFolderSettingsUiState())
    val uiState: StateFlow<LauncherBigFolderSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher big folder settings", e)
        }
    }

    fun setBigFolderAlign(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderAlign = enabled)
        repository.saveBigFolderAlign(enabled)
    }

    fun setBigFolderSquareStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderSquareStyle = enabled)
        repository.saveBigFolderSquareStyle(enabled)
    }

    fun setBigFolderStripStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderStripStyle = enabled)
        repository.saveBigFolderStripStyle(enabled)
    }

    fun setBigFolderWideStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderWideStyle = enabled)
        repository.saveBigFolderWideStyle(enabled)
    }

    fun setBigFolderExternalTitle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderExternalTitle = enabled)
        repository.saveBigFolderExternalTitle(enabled)
    }

    fun setBigFolderDisableBackground(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderDisableBackground = enabled)
        repository.saveBigFolderDisableBackground(enabled)
    }

    fun setBigFolderBlurGuard(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderBlurGuard = enabled)
        repository.saveBigFolderBlurGuard(enabled)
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
        const val TAG = "LauncherBigFolder"
    }
}

data class LauncherBigFolderSettingsUiState(
    val bigFolderAlign: Boolean = false,
    val bigFolderSquareStyle: Boolean = false,
    val bigFolderStripStyle: Boolean = false,
    val bigFolderWideStyle: Boolean = false,
    val bigFolderExternalTitle: Boolean = false,
    val bigFolderDisableBackground: Boolean = false,
    /** Host big-folder blur crash guard; on by default (key launcher_big_folder_blur_guard). */
    val bigFolderBlurGuard: Boolean = true,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
