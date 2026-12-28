package com.qimian233.ztool.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.tbengine.TbEngineSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TbEngineSettingsViewModel(
    private val repository: TbEngineSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(TbEngineSettingsUiState())
    val uiState: StateFlow<TbEngineSettingsUiState> = _uiState.asStateFlow()

    fun initialize(unknownText: String) {
        repository.ensureCustomOtaParametersEnabled()
        repository.ensureOtaSigningKeys()
        loadSettings()
        loadCurrentDeviceInfo(unknownText)
        refreshLocalOtaSignState()
    }

    fun loadSettings() {
        _uiState.value = repository.loadState()
    }

    fun refreshLocalOtaSignState() {
        viewModelScope.launch(Dispatchers.IO) {
            val armed = repository.isLocalOtaSignArmed()
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(signLocalOta = armed)
            }
        }
    }

    fun loadCurrentDeviceInfo(unknownText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val info = repository.loadCurrentDeviceInfo()
            withContext(Dispatchers.Main) {
                val current = _uiState.value
                _uiState.value = current.copy(
                    currentVersion = info.version,
                    currentSn = info.sn,
                    customDeviceId = if (current.customDeviceId.isEmpty() && info.sn != unknownText) {
                        info.sn
                    } else {
                        current.customDeviceId
                    }
                )
            }
        }
    }

    fun setDisableAutoDownload(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAutoDownload = enabled)
        repository.saveDisableAutoDownload(enabled)
    }

    fun setDisableAutoInstall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAutoInstall = enabled)
        repository.saveDisableAutoInstall(enabled)
    }

    fun setDisableAppUpdate(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAppUpdate = enabled)
        repository.saveDisableAppUpdate(enabled)
    }

    fun setDisablePush(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disablePush = enabled)
        repository.saveDisablePush(enabled)
    }

    fun setDisableReporting(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableReporting = enabled)
        repository.saveDisableReporting(enabled)
    }

    fun requestEnableSignLocalOta() {
        _uiState.value = _uiState.value.copy(showCertMountDialog = true)
    }

    fun dismissCertMountDialog() {
        _uiState.value = _uiState.value.copy(showCertMountDialog = false)
    }

    /** Mounts the OTA certificate ephemerally in `update_engine` and arms a oneshot signing token. */
    fun confirmArmLocalOtaSign(onResult: (String?) -> Unit) {
        _uiState.value = _uiState.value.copy(
            showCertMountDialog = false,
            isBusyWithOtaCert = true
        )
        viewModelScope.launch(Dispatchers.IO) {
            val error = repository.armLocalOtaSigning()
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    isBusyWithOtaCert = false,
                    signLocalOta = error == null
                )
                onResult(error)
            }
        }
    }

    /** Clears the oneshot token and unmounts the ephemeral OTA certificate if present. */
    fun disarmLocalOtaSign(onResult: (String?) -> Unit) {
        _uiState.value = _uiState.value.copy(isBusyWithOtaCert = true)
        viewModelScope.launch(Dispatchers.IO) {
            val error = repository.disarmLocalOtaSigning()
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    isBusyWithOtaCert = false,
                    signLocalOta = false
                )
                onResult(error)
            }
        }
    }

    fun setCustomVersion(value: String) {
        _uiState.value = _uiState.value.copy(customVersion = value)
        repository.saveCustomVersion(value)
    }

    fun setCustomDeviceId(value: String) {
        _uiState.value = _uiState.value.copy(customDeviceId = value)
        repository.saveCustomDeviceId(value)
    }

    fun dismissErrorDialog() {
        _uiState.value = _uiState.value.copy(errorDialogMessage = null)
    }

    fun showRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = true)
    }

    fun dismissRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = false)
    }

    fun restartScope(onFailure: () -> Unit) {
        _uiState.value = _uiState.value.copy(showRestartDialog = false)
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restartScope()
            if (result is TbEngineRestartResult.Failure) {
                withContext(Dispatchers.Main) {
                    onFailure()
                }
            }
        }
    }
}

data class TbEngineSettingsUiState(
    val disableAutoDownload: Boolean = false,
    val disableAutoInstall: Boolean = false,
    val disableAppUpdate: Boolean = false,
    val disablePush: Boolean = false,
    val disableReporting: Boolean = false,
    val signLocalOta: Boolean = false,
    val customVersion: String = "",
    val customDeviceId: String = "",
    val currentVersion: String = "",
    val currentSn: String = "",
    val errorDialogMessage: String? = null,
    val showRestartDialog: Boolean = false,
    val isBusyWithOtaCert: Boolean = false,
    val showCertMountDialog: Boolean = false
)

sealed interface TbEngineRestartResult {
    data object Success : TbEngineRestartResult
    data class Failure(val error: String) : TbEngineRestartResult
}
