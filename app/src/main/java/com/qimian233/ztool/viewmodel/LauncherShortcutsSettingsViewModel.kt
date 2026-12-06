package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.LauncherShortcutsSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherShortcutsSettingsViewModel(
    private val repository: LauncherShortcutsSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherShortcutsSettingsUiState())
    val uiState: StateFlow<LauncherShortcutsSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher shortcuts settings", e)
        }
    }

    fun setShareAppShortcut(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(shareAppShortcut = enabled)
        repository.saveShareAppShortcut(enabled)
    }

    fun setShareAppRename(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(shareAppRename = enabled)
        repository.saveShareAppRename(enabled)
    }

    fun setShareAppApks(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(shareAppApks = enabled)
        repository.saveShareAppApks(enabled)
    }

    fun setPopupShortcutColumns(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(popupShortcutColumns = enabled)
        repository.savePopupShortcutColumns(enabled)
    }

    fun setPopupShortcutColumnsCount(columns: Int) {
        val clamped = columns.coerceIn(
            LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MIN,
            LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MAX
        )
        _uiState.value = _uiState.value.copy(popupShortcutColumnsCount = clamped)
        repository.savePopupShortcutColumnsCount(clamped)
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
        const val TAG = "LauncherShortcuts"
    }
}

data class LauncherShortcutsSettingsUiState(
    val shareAppShortcut: Boolean = false,
    val shareAppRename: Boolean = false,
    val shareAppApks: Boolean = false,
    val popupShortcutColumns: Boolean = false,
    val popupShortcutColumnsCount: Int = 7,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
