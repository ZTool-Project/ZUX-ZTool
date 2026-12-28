package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.ota.OtaSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OtaSettingsViewModel(
    private val repository: OtaSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(OtaSettingsUiState())
    val uiState: StateFlow<OtaSettingsUiState> = _uiState.asStateFlow()

    fun initialize(unknownText: String) {
        loadSettings()
        loadCurrentDeviceInfo(unknownText)
    }

    fun loadSettings() {
        val current = _uiState.value
        _uiState.value = repository.loadState().copy(
            currentVersion = current.currentVersion,
            isFetchingOtaInfo = current.isFetchingOtaInfo,
            otaInfoResult = current.otaInfoResult,
            errorDialogMessage = current.errorDialogMessage,
            restartState = current.restartState
        )
    }

    fun loadCurrentDeviceInfo(unknownText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val info = repository.loadCurrentDeviceInfo()
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    currentVersion = info.version
                )
            }
        }
    }

    fun setDisableOtaCheck(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableOtaCheck = enabled)
        repository.saveDisableOtaCheck(enabled)
    }

    fun setLocalInstallSaf(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(localInstallSaf = enabled)
        repository.saveLocalInstallSaf(enabled)
    }

    fun setDisableAutoOtaInstall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(noAutoOtaInstall = enabled)
        repository.saveNoAutoNightInstall(enabled)
    }

    fun setBlockOtaInstallDialog(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(blockOtaInstallDialog = enabled)
        repository.saveBlockOtaInstallDialog(enabled)
    }

    fun setHideOtaUpdate(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideOtaUpdateHint = enabled)
        repository.saveHideOtaUpdateHint(enabled)
    }

    fun setDisableOtaNotificationAndRedDot(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableOtaNotificationAndRedDot = enabled)
        repository.saveBlockOtaNotificationAndRedDot(enabled)
    }

    fun setChangelogLineSpacingEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(changelogLineSpacingEnabled = enabled)
        repository.saveChangelogLineSpacingEnabled(enabled)
    }

    fun setChangelogLineSpacingDp(dp: Int) {
        val clamped = dp.coerceIn(
            OtaSettingsRepository.CHANGELOG_LINE_SPACING_MIN_DP,
            OtaSettingsRepository.CHANGELOG_LINE_SPACING_MAX_DP
        )
        _uiState.value = _uiState.value.copy(changelogLineSpacingDp = clamped)
        repository.saveChangelogLineSpacingDp(clamped)
    }

    fun fetchOtaInfo(errorPrefix: String) {
        _uiState.value = _uiState.value.copy(isFetchingOtaInfo = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = repository.fetchOtaInfo()
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        otaInfoResult = result,
                        isFetchingOtaInfo = false
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read OTA info", e)
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        isFetchingOtaInfo = false,
                        errorDialogMessage = errorPrefix + e.message
                    )
                }
            }
        }
    }

    fun dismissErrorDialog() {
        _uiState.value = _uiState.value.copy(errorDialogMessage = null)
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

    companion object {
        private const val TAG = "OtaSettings"
    }
}

data class OtaInfoResult(
    val fromVersion: String,
    val toVersion: String,
    val downloadUrl: String,
    val formattedSize: String,
    val md5: String,
    val changelog: String,
    val changelogCopyText: String,
    val isNewVersionAvailable: Boolean,
)

data class OtaSettingsUiState(
    val disableOtaCheck: Boolean = false,
    val localInstallSaf: Boolean = false,
    val currentVersion: String = "",
    val isFetchingOtaInfo: Boolean = false,
    val otaInfoResult: OtaInfoResult? = null,
    val errorDialogMessage: String? = null,
    val hideOtaUpdateHint: Boolean = false,
    val noAutoOtaInstall: Boolean = false,
    val disableOtaNotificationAndRedDot: Boolean = false,
    val blockOtaInstallDialog: Boolean = false,
    val changelogLineSpacingEnabled: Boolean = false,
    val changelogLineSpacingDp: Int = PreferenceKeys.OTA_CHANGELOG_LINE_SPACING_DP.default,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
