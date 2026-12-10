package com.qimian233.ztool.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.freeform.FreeformEdgeBubbleConfig
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.settings.AboutDeviceRealInfo
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoRepository
import com.qimian233.ztool.data.settings.HeaderFrameFitMode
import com.qimian233.ztool.data.settings.OvConfigSelection
import com.qimian233.ztool.data.settings.SettingsDetailRepository
import com.qimian233.ztool.utils.EmbeddingConfigManager
import com.qimian233.ztool.utils.OvCommonConfigManager
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsDetailViewModel(
    private val repository: SettingsDetailRepository,
    private val aboutDeviceInfoRepository: CustomizeAboutDeviceInfoRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsDetailUiState())
    val uiState: StateFlow<SettingsDetailUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = repository.loadState()
            val aboutState = aboutDeviceInfoRepository.loadState()
            val realDeviceInfo = aboutDeviceInfoRepository.loadRealDeviceInfo(repository.context)
            val headerPreview = aboutDeviceInfoRepository.loadHeaderPreviewBitmap(
                repository.context,
                aboutState.headerEnabled
            )
            withContext(Dispatchers.Main) {
                _uiState.value = state.copy(
                    aboutDeviceInfoState = aboutState,
                    aboutDeviceRealInfo = realDeviceInfo,
                    aboutDeviceInfoHeaderPreview = headerPreview,
                    restartState = _uiState.value.restartState
                )
            }
        }
    }

    fun setRemoveBlacklist(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(removeBlacklist = enabled)
        repository.saveRemoveBlacklist(enabled)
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
        repository.saveEdgeBubbleEnabled(enabled)
    }

    fun setFloatMandatory(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(floatMandatory = enabled)
        repository.saveForceResizableActivities(enabled)
    }

    fun setSplitScreenMandatory(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(splitScreenMandatory = enabled)
        repository.saveSplitScreenMandatory(enabled)
    }

    fun setAllowNativePermissionController(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowNativePermissionController = enabled)
        repository.saveAllowNativePermissionController(enabled)
    }

    fun setAllowDisableDolby(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowDisableDolby = enabled)
        repository.saveAllowDisableDolby(enabled)
    }

    fun setAppDetails(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appDetail = enabled)
        repository.saveAppDetails(enabled)
    }

    fun setAppIconUnmask(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appIconUnmask = enabled)
        repository.saveAppIconUnmask(enabled)
    }

    fun setAboutDeviceInfoEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(enabled = enabled)
        )
        if (enabled && _uiState.value.aboutDeviceInfoHeaderPreview == null) {
            val headerEnabled = _uiState.value.aboutDeviceInfoState.headerEnabled
            viewModelScope.launch(Dispatchers.IO) {
                val preview = aboutDeviceInfoRepository.loadHeaderPreviewBitmap(
                    repository.context,
                    headerEnabled
                )
                if (preview != null) {
                    withContext(Dispatchers.Main) {
                        _uiState.value = _uiState.value.copy(aboutDeviceInfoHeaderPreview = preview)
                    }
                }
            }
        }
    }

    fun setAboutDeviceInfoModelEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setModelEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(modelEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoCpuEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setCpuEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(cpuEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoRamEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setRamEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(ramEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoRomEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setRomEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(romEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoSoftwareEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setSoftwareEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(softwareEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoHeaderEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setHeaderEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(headerEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoHeaderAutoFrameEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setHeaderAutoFrameEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(headerAutoFrameEnabled = enabled)
        )
    }

    fun setAboutDeviceInfoHeaderExtractDeviceFrameEnabled(enabled: Boolean) {
        aboutDeviceInfoRepository.setHeaderExtractDeviceFrameEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(
                headerExtractDeviceFrameEnabled = enabled
            )
        )
    }

    fun setAboutDeviceInfoHeaderFrameFitMode(mode: HeaderFrameFitMode) {
        aboutDeviceInfoRepository.setHeaderFrameFitMode(mode)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(headerFrameFitMode = mode)
        )
    }

    fun setAboutDeviceInfoModel(value: String) {
        aboutDeviceInfoRepository.setModel(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(model = value)
        )
    }

    fun setAboutDeviceInfoCpu(value: String) {
        aboutDeviceInfoRepository.setCpu(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(cpu = value)
        )
    }

    fun setAboutDeviceInfoRam(value: String) {
        aboutDeviceInfoRepository.setRam(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(ram = value)
        )
    }

    fun setAboutDeviceInfoRom(value: String) {
        aboutDeviceInfoRepository.setRom(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(rom = value)
        )
    }

    fun setAboutDeviceInfoSoftware(value: String) {
        aboutDeviceInfoRepository.setSoftware(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(software = value)
        )
    }

    fun setAllowAddingLanguage(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowAddingLanguages = enabled)
        repository.saveAllowAddingLanguages(enabled)
    }

    fun saveAboutDeviceInfoHeaderImage(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = aboutDeviceInfoRepository.saveDeviceHeaderImage(repository.context, uri)
            withContext(Dispatchers.Main) {
                onResult(saved)
            }
        }
    }

    fun commitAboutDeviceInfoHeaderSettings(
        enabled: Boolean,
        autoFrameEnabled: Boolean,
        extractDeviceFrameEnabled: Boolean,
        frameFitMode: HeaderFrameFitMode,
        pendingImageUri: Uri?,
        onImageSaveResult: ((Boolean) -> Unit)? = null
    ) {
        val current = _uiState.value.aboutDeviceInfoState
        if (enabled != current.headerEnabled) {
            aboutDeviceInfoRepository.setHeaderEnabled(enabled)
        }
        if (autoFrameEnabled != current.headerAutoFrameEnabled) {
            aboutDeviceInfoRepository.setHeaderAutoFrameEnabled(autoFrameEnabled)
        }
        if (extractDeviceFrameEnabled != current.headerExtractDeviceFrameEnabled) {
            aboutDeviceInfoRepository.setHeaderExtractDeviceFrameEnabled(extractDeviceFrameEnabled)
        }
        if (frameFitMode != current.headerFrameFitMode) {
            aboutDeviceInfoRepository.setHeaderFrameFitMode(frameFitMode)
        }
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = current.copy(
                headerEnabled = enabled,
                headerAutoFrameEnabled = autoFrameEnabled,
                headerExtractDeviceFrameEnabled = extractDeviceFrameEnabled,
                headerFrameFitMode = frameFitMode
            )
        )
        viewModelScope.launch(Dispatchers.IO) {
            val saveResult = if (enabled && pendingImageUri != null) {
                aboutDeviceInfoRepository.saveDeviceHeaderImage(repository.context, pendingImageUri)
            } else {
                null
            }
            val preview = aboutDeviceInfoRepository.loadHeaderPreviewBitmap(
                repository.context,
                enabled
            )
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(aboutDeviceInfoHeaderPreview = preview)
                if (saveResult != null) {
                    onImageSaveResult?.invoke(saveResult)
                }
            }
        }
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

    fun loadFlashedConfigs(): HashSet<String> = repository.loadFlashedConfigs()

    fun loadEmbeddingConfigFiles(): List<EmbeddingConfigManager.ConfigFileInfo> {
        return repository.loadEmbeddingConfigFiles()
    }

    fun deleteEmbeddingConfigs(
        configs: List<EmbeddingConfigManager.ConfigFileInfo>,
        flashed: Set<String>
    ): Int {
        return repository.deleteEmbeddingConfigs(configs, flashed)
    }

    fun flashEmbeddingConfigs(
        configs: List<EmbeddingConfigManager.ConfigFileInfo>,
        onResult: (SettingsDetailConfigFlashResult) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.flashEmbeddingConfigs(configs)
                withContext(Dispatchers.Main) {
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
                onResult(result)
            }
        }
    }
}

sealed interface SettingsDetailModuleResult {
    data object AlreadyEnabled : SettingsDetailModuleResult
    data class Success(val enabled: Boolean) : SettingsDetailModuleResult
    data class Failure(val requestedEnabled: Boolean, val message: String) : SettingsDetailModuleResult
}

sealed interface SettingsDetailRestoreResult {
    data object Success : SettingsDetailRestoreResult
    data class Failure(val message: String) : SettingsDetailRestoreResult
}

sealed interface SettingsDetailConfigFlashResult {
    data object Success : SettingsDetailConfigFlashResult
    data class Failure(val message: String) : SettingsDetailConfigFlashResult
}

sealed interface SettingsDetailOvConfigSelectionResult {
    data class Success(val selection: OvConfigSelection) : SettingsDetailOvConfigSelectionResult
    data class Failure(val message: String) : SettingsDetailOvConfigSelectionResult
}

data class SettingsDetailUiState(
    val removeBlacklist: Boolean = false,
    val moduleEnabled: Boolean = false,
    val floatMandatory: Boolean = false,
    val splitScreenMandatory: Boolean = false,
    val allowDisableDolby: Boolean = false,
    val allowNativePermissionController: Boolean = false,
    val showZuiForceConfig: Boolean = Build.VERSION.SDK_INT >= 36,
    val forceFreeformEntryHookEnabled: Boolean = false,
    val unlockOvCommonAppList: Boolean = false,
    val edgeBubbleEnabled: Boolean = false,
    val edgeBubbleTriggerPercent: Int = FreeformEdgeBubbleConfig.TRIGGER_PERCENT_DEFAULT,
    val appDetail: Boolean = false,
    val appIconUnmask: Boolean = false,
    val allowAddingLanguages: Boolean = false,
    val aboutDeviceInfoState: com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState = com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState(),
    val aboutDeviceRealInfo: AboutDeviceRealInfo = AboutDeviceRealInfo(),
    val aboutDeviceInfoHeaderPreview: Bitmap? = null,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
