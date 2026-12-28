package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.launcher.IconPackInfo
import com.qimian233.ztool.data.launcher.LauncherIconSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherIconSettingsViewModel(
    private val repository: LauncherIconSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherIconSettingsUiState())
    val uiState: StateFlow<LauncherIconSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(
                iconPacks = current.iconPacks,
                restartState = current.restartState
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher icon settings", e)
        }
        loadInstalledIconPacks()
    }

    /** PackageManager queries are off-main; the picker simply appears when done. */
    private fun loadInstalledIconPacks() {
        viewModelScope.launch(Dispatchers.IO) {
            val packs = try {
                repository.loadInstalledIconPacks()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load icon packs", e)
                emptyList()
            }
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(iconPacks = packs)
            }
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

    fun setLabelTextScaleEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(labelTextScaleEnabled = enabled)
        repository.saveLabelTextScaleEnabled(enabled)
    }

    fun setLabelTextScaleValue(scale: Float) {
        _uiState.value = _uiState.value.copy(labelTextScaleValue = scale)
        repository.saveLabelTextScaleValue(scale)
    }

    fun setDrawerLabelTextScaleEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(drawerLabelTextScaleEnabled = enabled)
        repository.saveDrawerLabelTextScaleEnabled(enabled)
    }

    fun setDrawerLabelTextScaleValue(scale: Float) {
        _uiState.value = _uiState.value.copy(drawerLabelTextScaleValue = scale)
        repository.saveDrawerLabelTextScaleValue(scale)
    }

    fun setLauncherHideBluePoint(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideBluePoint = enabled)
        repository.saveLauncherHideBluePoint(enabled)
    }

    fun setIconScaleOverride(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(iconScaleOverride = enabled)
        repository.saveIconScaleOverride(enabled)
    }

    fun setIconScaleValue(scale: Float) {
        _uiState.value = _uiState.value.copy(iconScaleValue = scale)
        repository.saveIconScaleValue(scale)
    }

    fun setAppIconUnmask(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appIconUnmask = enabled)
        repository.saveAppIconUnmask(enabled)
    }

    fun setAppIconUnmaskDynamic(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appIconUnmaskDynamic = enabled)
        repository.saveAppIconUnmaskDynamic(enabled)
    }

    fun setIconPackEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(iconPackEnabled = enabled)
        repository.saveIconPackEnabled(enabled)
    }

    fun setIconPackPackage(packageName: String) {
        _uiState.value = _uiState.value.copy(iconPackPackage = packageName)
        repository.saveIconPackPackage(packageName)
    }

    fun setSmallFolderDisableBackground(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(smallFolderDisableBackground = enabled)
        repository.saveSmallFolderDisableBackground(enabled)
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
        const val TAG = "LauncherIconSettings"
    }
}

data class LauncherIconSettingsUiState(
    val noLabelMode: Boolean = false,
    val labelTextScaleEnabled: Boolean = false,
    val labelTextScaleValue: Float = 1.0f,
    val drawerNoLabelMode: Boolean = false,
    val drawerLabelTextScaleEnabled: Boolean = false,
    val drawerLabelTextScaleValue: Float = 1.0f,
    val hideBluePoint: Boolean = false,
    val iconScaleOverride: Boolean = false,
    val iconScaleValue: Float = 1.0f,
    val appIconUnmask: Boolean = false,
    val appIconUnmaskDynamic: Boolean = false,
    val iconPackEnabled: Boolean = false,
    /** Selected icon pack package name; empty means "no icon pack". */
    val iconPackPackage: String = "",
    val smallFolderDisableBackground: Boolean = false,
    val iconPacks: List<IconPackInfo> = emptyList(),
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
