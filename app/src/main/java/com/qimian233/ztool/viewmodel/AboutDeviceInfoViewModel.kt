package com.qimian233.ztool.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.settings.AboutDeviceRealInfo
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoRepository
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState
import com.qimian233.ztool.data.settings.HeaderFrameFitMode
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** UI state for the dedicated About Device Info customization page. */
data class AboutDeviceInfoUiState(
    val aboutDeviceInfoState: CustomizeAboutDeviceInfoState = CustomizeAboutDeviceInfoState(),
    val aboutDeviceRealInfo: AboutDeviceRealInfo = AboutDeviceRealInfo(),
    val headerPreview: Bitmap? = null,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)

/** ViewModel managing About Device Info preferences, header image updates, and scope restarts. */
class AboutDeviceInfoViewModel(
    private val repository: CustomizeAboutDeviceInfoRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AboutDeviceInfoUiState())
    val uiState: StateFlow<AboutDeviceInfoUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val aboutState = repository.loadState()
            val realDeviceInfo = repository.loadRealDeviceInfo()
            val headerPreview = repository.loadHeaderPreviewBitmap(aboutState.headerEnabled)
            withContext(Dispatchers.Main) {
                _uiState.value = AboutDeviceInfoUiState(
                    aboutDeviceInfoState = aboutState,
                    aboutDeviceRealInfo = realDeviceInfo,
                    headerPreview = headerPreview,
                    restartState = _uiState.value.restartState
                )
            }
        }
    }

    fun setModelEnabled(enabled: Boolean) {
        repository.setModelEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(modelEnabled = enabled)
        )
    }

    fun setCpuEnabled(enabled: Boolean) {
        repository.setCpuEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(cpuEnabled = enabled)
        )
    }

    fun setRamEnabled(enabled: Boolean) {
        repository.setRamEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(ramEnabled = enabled)
        )
    }

    fun setRamExpansionI18nEnabled(enabled: Boolean) {
        repository.setRamExpansionI18nEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(
                ramExpansionI18nEnabled = enabled
            )
        )
    }

    fun setRamExpansionAutoEnabled(enabled: Boolean) {
        repository.setRamExpansionAutoEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(
                ramExpansionAutoEnabled = enabled
            )
        )
    }

    fun setRomEnabled(enabled: Boolean) {
        repository.setRomEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(romEnabled = enabled)
        )
    }

    fun setSoftwareEnabled(enabled: Boolean) {
        repository.setSoftwareEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(softwareEnabled = enabled)
        )
    }

    fun setAndroidVersionEnabled(enabled: Boolean) {
        repository.setAndroidVersionEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(androidVersionEnabled = enabled)
        )
    }

    fun setModel(value: String) {
        repository.setModel(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(model = value)
        )
    }

    fun setCpu(value: String) {
        repository.setCpu(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(cpu = value)
        )
    }

    fun setRam(value: String) {
        repository.setRam(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(ram = value)
        )
    }

    fun setRamExpansion(value: String) {
        repository.setRamExpansion(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(ramExpansion = value)
        )
    }

    fun setRom(value: String) {
        repository.setRom(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(rom = value)
        )
    }

    fun setSoftware(value: String) {
        repository.setSoftware(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(software = value)
        )
    }

    fun setAndroidVersion(value: String) {
        repository.setAndroidVersion(value)
        _uiState.value = _uiState.value.copy(
            aboutDeviceInfoState = _uiState.value.aboutDeviceInfoState.copy(androidVersion = value)
        )
    }

    fun commitHeaderSettings(
        enabled: Boolean,
        autoFrameEnabled: Boolean,
        extractDeviceFrameEnabled: Boolean,
        frameFitMode: HeaderFrameFitMode,
        pendingImageUri: Uri?,
        onImageSaveResult: ((Boolean) -> Unit)? = null
    ) {
        val current = _uiState.value.aboutDeviceInfoState
        if (enabled != current.headerEnabled) {
            repository.setHeaderEnabled(enabled)
        }
        if (autoFrameEnabled != current.headerAutoFrameEnabled) {
            repository.setHeaderAutoFrameEnabled(autoFrameEnabled)
        }
        if (extractDeviceFrameEnabled != current.headerExtractDeviceFrameEnabled) {
            repository.setHeaderExtractDeviceFrameEnabled(extractDeviceFrameEnabled)
        }
        if (frameFitMode != current.headerFrameFitMode) {
            repository.setHeaderFrameFitMode(frameFitMode)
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
                repository.saveDeviceHeaderImage(pendingImageUri)
            } else {
                null
            }
            val preview = repository.loadHeaderPreviewBitmap(enabled)
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(headerPreview = preview)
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
}
