package com.qimian233.ztool.viewmodel

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.freeform.FreeformEdgeBubbleConfig
import com.qimian233.ztool.data.freeform.FreeformHubRepository
import com.qimian233.ztool.data.freeform.FreeformHubRestartResult
import com.qimian233.ztool.data.freeform.LauncherFreeformTriggerConfig
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.settings.SettingsDetailRepository
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsRepository
import com.qimian233.ztool.utils.EmbeddingConfigManager
import com.qimian233.ztool.utils.OvCommonConfigManager
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State and actions behind the consolidated freeform hub screen. */
class FreeformHubViewModel(
    private val repository: FreeformHubRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(FreeformHubUiState())
    val uiState: StateFlow<FreeformHubUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = repository.loadState()
            withContext(Dispatchers.Main) {
                val current = _uiState.value
                _uiState.value = loaded.copy(
                    dirtyScopes = current.dirtyScopes,
                    selectedRestartScopes = current.selectedRestartScopes,
                    showRestartScopeDialog = current.showRestartScopeDialog,
                    showRestartSystemDialog = current.showRestartSystemDialog,
                    isRestarting = current.isRestarting
                )
            }
        }
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.dirtyScopes + scopes
        if (updated != current.dirtyScopes) {
            _uiState.value = current.copy(dirtyScopes = updated)
        }
    }

    fun setRemoveBlacklist(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(removeBlacklist = enabled)
        markDirty(ScopeKeys.SETTINGS)
        repository.saveRemoveBlacklist(enabled)
    }

    fun setUnlockOvCommonAppList(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(unlockOvCommonAppList = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveUnlockOvCommonAppList(enabled)
    }

    fun setModuleEnabled(
        enabled: Boolean,
        onResult: (SettingsDetailModuleResult) -> Unit
    ) {
        if (enabled && repository.isModuleEnabled()) {
            _uiState.value = _uiState.value.copy(moduleEnabled = true)
            onResult(SettingsDetailModuleResult.AlreadyEnabled)
            return
        }

        _uiState.value = _uiState.value.copy(moduleEnabled = enabled)
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setModuleEnabled(enabled)
            withContext(Dispatchers.Main) {
                if (result == SettingsDetailRepository.RESULT_SUCCESS) {
                    _uiState.value = _uiState.value.copy(moduleEnabled = enabled)
                    markDirty(ScopeKeys.SYSTEM_SERVER)
                    onResult(SettingsDetailModuleResult.Success(enabled))
                } else {
                    _uiState.value = _uiState.value.copy(moduleEnabled = !enabled)
                    onResult(SettingsDetailModuleResult.Failure(enabled, result))
                }
            }
        }
    }

    fun setEdgeBubbleEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(edgeBubbleEnabled = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        repository.saveEdgeBubbleEnabled(enabled)
    }

    fun setEdgeBubbleTriggerPercent(percent: Int) {
        val value = FreeformEdgeBubbleConfig.normalizeTriggerPercent(percent)
        _uiState.value = _uiState.value.copy(edgeBubbleTriggerPercent = value)
        markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        repository.saveEdgeBubbleTriggerPercent(value)
    }

    fun setFloatMandatory(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(floatMandatory = enabled)
        repository.saveFloatMandatory(enabled)
    }

    fun setSplitScreenMandatory(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(splitScreenMandatory = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveSplitScreenMandatory(enabled)
    }

    fun setFreeformFullscreenThreshold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformFullscreenThreshold = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformFullscreenThreshold(enabled)
    }

    fun setFreeformFullscreenWidthPercent(percent: Int) {
        val value = SystemUiMiscSettingsRepository.normalizeFreeformFullscreenPercent(percent)
        _uiState.value = _uiState.value.copy(freeformFullscreenWidthPercent = value)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformFullscreenWidthPercent(value)
    }

    fun setFreeformFullscreenHeightPercent(percent: Int) {
        val value = SystemUiMiscSettingsRepository.normalizeFreeformFullscreenPercent(percent)
        _uiState.value = _uiState.value.copy(freeformFullscreenHeightPercent = value)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformFullscreenHeightPercent(value)
    }

    fun setFreeformBottomEdgeResize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformBottomEdgeResize = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformBottomEdgeResize(enabled)
    }

    fun setCornerHandleAutoHide(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(cornerHandleAutoHide = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveCornerHandleAutoHide(enabled)
    }

    fun setFreeformNoForehead(enabled: Boolean) {
        val disablingSample = enabled && _uiState.value.freeformForeheadColorSample
        _uiState.value = _uiState.value.copy(
            freeformNoForehead = enabled,
            freeformForeheadColorSample = if (enabled) false else _uiState.value.freeformForeheadColorSample
        )
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNoForehead(enabled)
        if (disablingSample) {
            repository.saveFreeformForeheadColorSample(false)
        }
    }

    fun setFreeformForeheadColorSample(enabled: Boolean) {
        val disablingNoForehead = enabled && _uiState.value.freeformNoForehead
        _uiState.value = _uiState.value.copy(
            freeformForeheadColorSample = enabled,
            freeformNoForehead = if (enabled) false else _uiState.value.freeformNoForehead
        )
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformForeheadColorSample(enabled)
        if (disablingNoForehead) {
            repository.saveFreeformNoForehead(false)
        }
    }

    fun setFreeformNonlinearAnim(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnim = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnim(enabled)
    }

    fun setFreeformNonlinearAnimOpen(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimOpen = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimOpen(enabled)
    }

    fun setFreeformNonlinearAnimClose(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimClose = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimClose(enabled)
    }

    fun setFreeformNonlinearAnimBoundsChange(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimBoundsChange = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimBoundsChange(enabled)
    }

    fun setFreeformNonlinearAnimEdgeSnapBack(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimEdgeSnapBack = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimEdgeSnapBack(enabled)
    }

    fun setFreeformNonlinearAnimEdgeDock(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimEdgeDock = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimEdgeDock(enabled)
    }

    fun setFreeformNonlinearAnimBubbleRestore(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimBubbleRestore = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformNonlinearAnimBubbleRestore(enabled)
    }

    fun setFreeformHandleMenuAnim(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformHandleMenuAnim = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveFreeformHandleMenuAnim(enabled)
    }

    fun setForceFreeformEntry(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceFreeformEntry = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveForceFreeformEntry(enabled)
    }

    fun setFreeformSwipeTrigger(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformSwipeTrigger = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeTrigger(enabled)
    }

    fun setFreeformSwipeTopPercent(percent: Int) {
        val value = LauncherFreeformTriggerConfig.normalizeTopPercent(percent)
        _uiState.value = _uiState.value.copy(freeformSwipeTopPercent = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeTopPercent(value)
    }

    fun setFreeformSwipeLeftPercent(percent: Int) {
        val current = _uiState.value
        val (left, right) = LauncherFreeformTriggerConfig.normalizeLeftPercent(
            percent,
            current.freeformSwipeRightPercent
        )
        _uiState.value = current.copy(
            freeformSwipeLeftPercent = left,
            freeformSwipeRightPercent = right
        )
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeMargins(left, right)
    }

    fun setFreeformSwipeRightPercent(percent: Int) {
        val current = _uiState.value
        val (left, right) = LauncherFreeformTriggerConfig.normalizeRightPercent(
            current.freeformSwipeLeftPercent,
            percent
        )
        _uiState.value = current.copy(
            freeformSwipeLeftPercent = left,
            freeformSwipeRightPercent = right
        )
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeMargins(left, right)
    }

    fun setFreeformSwipeRounded(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformSwipeRounded = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeRounded(enabled)
    }

    fun setFreeformSwipeCornerRadiusDp(dp: Int) {
        val value = LauncherFreeformTriggerConfig.normalizeCornerRadiusDp(dp)
        _uiState.value = _uiState.value.copy(freeformSwipeCornerRadiusDp = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveFreeformSwipeCornerRadiusDp(value)
    }

    fun setForceRelativeAppFreeform(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceRelativeAppFreeform = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveForceRelativeAppFreeform(enabled)
    }

    fun loadFlashedConfigs(): HashSet<String> = repository.loadFlashedConfigs()

    fun loadEmbeddingConfigFiles(): List<EmbeddingConfigManager.ConfigFileInfo> =
        repository.loadEmbeddingConfigFiles()

    fun deleteEmbeddingConfigs(
        configs: List<EmbeddingConfigManager.ConfigFileInfo>,
        flashed: Set<String>
    ): Int = repository.deleteEmbeddingConfigs(configs, flashed)

    fun flashEmbeddingConfigs(
        configs: List<EmbeddingConfigManager.ConfigFileInfo>,
        onResult: (SettingsDetailConfigFlashResult) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.flashEmbeddingConfigs(configs)
                withContext(Dispatchers.Main) {
                    markDirty(ScopeKeys.SYSTEM_SERVER)
                    onResult(SettingsDetailConfigFlashResult.Success)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(SettingsDetailConfigFlashResult.Failure(e.message.orEmpty()))
                }
            }
        }
    }

    fun restoreOriginalModule(onResult: (SettingsDetailRestoreResult) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restoreOriginalModule()
            withContext(Dispatchers.Main) {
                if (result == SettingsDetailRepository.RESULT_SUCCESS) {
                    _uiState.value = _uiState.value.copy(moduleEnabled = true)
                    markDirty(ScopeKeys.SYSTEM_SERVER)
                    onResult(SettingsDetailRestoreResult.Success)
                } else {
                    _uiState.value = _uiState.value.copy(moduleEnabled = repository.isModuleEnabled())
                    onResult(SettingsDetailRestoreResult.Failure(result))
                }
            }
        }
    }

    fun loadOvConfigSelection(
        mode: Int,
        onResult: (SettingsDetailOvConfigSelectionResult) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = repository.loadOvConfigSelection(mode)
                withContext(Dispatchers.Main) {
                    onResult(SettingsDetailOvConfigSelectionResult.Success(result))
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(SettingsDetailOvConfigSelectionResult.Failure(e.message.orEmpty()))
                }
            }
        }
    }

    fun saveOvConfig(
        configMap: MutableMap<String, OvCommonConfigManager.AppConfig>,
        selectedPackages: List<String>,
        mode: Int,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.saveOvConfig(configMap, selectedPackages, mode)
            withContext(Dispatchers.Main) {
                if (result == SettingsDetailRepository.RESULT_SUCCESS) {
                    markDirty(ScopeKeys.SYSTEM_SERVER)
                }
                onResult(result)
            }
        }
    }

    fun showRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(
            selectedRestartScopes = current.dirtyScopes,
            showRestartScopeDialog = true
        )
    }

    fun dismissRestartScopeDialog() {
        _uiState.value = _uiState.value.copy(showRestartScopeDialog = false)
    }

    fun toggleRestartScope(scope: Scope) {
        val current = _uiState.value
        val updated = if (scope in current.selectedRestartScopes) {
            current.selectedRestartScopes - scope
        } else {
            current.selectedRestartScopes + scope
        }
        _uiState.value = current.copy(selectedRestartScopes = updated)
    }

    fun confirmRestartSelection(onResult: (FreeformHubRestartResult) -> Unit) {
        val selected = _uiState.value.selectedRestartScopes
        if (selected.isEmpty()) return

        when (val plan = ScopeUtils.planRestart(selected)) {
            ScopeUtils.RestartPlan.RebootSystem -> {
                _uiState.value = _uiState.value.copy(
                    showRestartScopeDialog = false,
                    showRestartSystemDialog = true
                )
            }
            is ScopeUtils.RestartPlan.RestartApps -> {
                _uiState.value = _uiState.value.copy(
                    showRestartScopeDialog = false,
                    isRestarting = true
                )
                viewModelScope.launch(Dispatchers.IO) {
                    val result = repository.restartScopes(plan.scopes)
                    withContext(Dispatchers.Main) {
                        val succeededScopes = when (result) {
                            FreeformHubRestartResult.Success -> plan.scopes.toSet()
                            is FreeformHubRestartResult.PartialSuccess ->
                                plan.scopes.filterNot { it.packageName in result.failed }.toSet()
                            is FreeformHubRestartResult.Failure -> emptySet()
                        }
                        val current = _uiState.value
                        _uiState.value = current.copy(
                            isRestarting = false,
                            dirtyScopes = current.dirtyScopes - succeededScopes
                        )
                        onResult(result)
                    }
                }
            }
        }
    }

    fun dismissRestartSystemDialog() {
        _uiState.value = _uiState.value.copy(showRestartSystemDialog = false)
    }

    fun restartSystem(onFailure: (String) -> Unit) {
        _uiState.value = _uiState.value.copy(showRestartSystemDialog = false)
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

data class FreeformHubUiState(
    val removeBlacklist: Boolean = false,
    val moduleEnabled: Boolean = false,
    val showZuiForceConfig: Boolean = Build.VERSION.SDK_INT >= 36,
    val forceFreeformEntryHookEnabled: Boolean = false,
    val unlockOvCommonAppList: Boolean = false,
    val edgeBubbleEnabled: Boolean = false,
    val edgeBubbleTriggerPercent: Int = FreeformEdgeBubbleConfig.TRIGGER_PERCENT_DEFAULT,
    val floatMandatory: Boolean = false,
    val splitScreenMandatory: Boolean = false,
    val freeformFullscreenThreshold: Boolean = false,
    val freeformFullscreenWidthPercent: Int = 85,
    val freeformFullscreenHeightPercent: Int = 85,
    val freeformBottomEdgeResize: Boolean = false,
    val cornerHandleAutoHide: Boolean = true,
    val freeformNoForehead: Boolean = false,
    val freeformForeheadColorSample: Boolean = false,
    val freeformNonlinearAnim: Boolean = false,
    val freeformNonlinearAnimOpen: Boolean = true,
    val freeformNonlinearAnimClose: Boolean = true,
    val freeformNonlinearAnimBoundsChange: Boolean = true,
    val freeformNonlinearAnimEdgeSnapBack: Boolean = true,
    val freeformNonlinearAnimEdgeDock: Boolean = true,
    val freeformNonlinearAnimBubbleRestore: Boolean = true,
    val freeformHandleMenuAnim: Boolean = false,
    val forceFreeformEntry: Boolean = false,
    val freeformSwipeTrigger: Boolean = false,
    val freeformSwipeTopPercent: Int = LauncherFreeformTriggerConfig.TOP_PERCENT_DEFAULT,
    val freeformSwipeLeftPercent: Int = LauncherFreeformTriggerConfig.LEFT_PERCENT_DEFAULT,
    val freeformSwipeRightPercent: Int = LauncherFreeformTriggerConfig.RIGHT_PERCENT_DEFAULT,
    val freeformSwipeRounded: Boolean = false,
    val freeformSwipeCornerRadiusDp: Int = LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_DEFAULT,
    val forceRelativeAppFreeform: Boolean = false,
    val dirtyScopes: Set<Scope> = emptySet(),
    val selectedRestartScopes: Set<Scope> = emptySet(),
    val showRestartScopeDialog: Boolean = false,
    val showRestartSystemDialog: Boolean = false,
    val isRestarting: Boolean = false
)
