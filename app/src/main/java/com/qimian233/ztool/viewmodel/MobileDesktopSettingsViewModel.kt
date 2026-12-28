package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.mobiledesktop.MobileDesktopRestartResult
import com.qimian233.ztool.data.mobiledesktop.MobileDesktopSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MobileDesktopSettingsViewModel(
    private val repository: MobileDesktopSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(MobileDesktopSettingsUiState())
    val uiState: StateFlow<MobileDesktopSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            _uiState.value = repository.loadState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load mobile desktop settings", e)
        }
    }

    fun setSkipExposeWarn(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(skipExposeWarn = enabled)
        repository.saveSkipExposeWarn(enabled)
    }

    fun setAutoAcceptFileTransfer(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoAcceptFileTransfer = enabled)
        repository.saveAutoAcceptFileTransfer(enabled)
    }

    fun setDisableNearbyShareAutoShutdown(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableNearbyShareAutoShutdown = enabled)
        repository.saveDisableNearbyShareAutoShutdown(enabled)
    }

    fun saveNearbyShareAutoOffMinutes(minutes: Int, enableIfDisabled: Boolean = true) {
        val clamped = minutes.coerceIn(
            MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MIN,
            MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MAX
        )
        val shouldEnable = enableIfDisabled && !_uiState.value.disableNearbyShareAutoShutdown
        _uiState.value = _uiState.value.copy(
            disableNearbyShareAutoShutdown = _uiState.value.disableNearbyShareAutoShutdown || shouldEnable,
            nearbyShareAutoOffMinutes = clamped
        )
        if (shouldEnable) {
            repository.saveDisableNearbyShareAutoShutdown(true)
        }
        repository.saveNearbyShareAutoOffMinutes(clamped)
    }

    fun showRestartConfirmDialog() {
        _uiState.value = _uiState.value.copy(showRestartConfirmDialog = true)
    }

    fun dismissRestartConfirmDialog() {
        _uiState.value = _uiState.value.copy(showRestartConfirmDialog = false)
    }

    fun restartScope(onResult: (MobileDesktopRestartResult) -> Unit) {
        _uiState.value = _uiState.value.copy(showRestartConfirmDialog = false)
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restartScope()
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    companion object {
        private const val TAG = "MobileDesktopSettings"
    }
}

data class MobileDesktopSettingsUiState(
    val showRestartConfirmDialog: Boolean = false,
    val skipExposeWarn: Boolean = false,
    val autoAcceptFileTransfer: Boolean = false,
    val disableNearbyShareAutoShutdown: Boolean = false,
    val nearbyShareAutoOffMinutes: Int = PreferenceKeys.NEARBY_SHARE_AUTO_OFF_MINUTES.default,
)
