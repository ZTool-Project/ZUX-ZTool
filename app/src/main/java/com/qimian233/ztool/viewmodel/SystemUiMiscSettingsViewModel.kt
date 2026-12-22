package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsRepository
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsUiState
import com.qimian233.ztool.hook.modules.systemui.misc.AutoBrightnessOffsetPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SystemUiMiscSettingsViewModel(
    private val repository: SystemUiMiscSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<SystemUiMiscSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        _uiState.value = loadInitialState()
    }

    private fun loadInitialState(): SystemUiMiscSettingsUiState {
        try {
            return repository.loadState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load misc settings", e)
        }
        return SystemUiMiscSettingsUiState()
    }

    fun setGuestModeController(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(guestModeController = enabled)
        repository.saveGuestModeController(enabled)
    }

    fun setBypassFaceAuthTimeout(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bypassFaceAuthTimeout = enabled)
        repository.saveBypassFaceAuthTimeout(enabled)
    }

    fun setAospScrollCapture(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(aospScrollCapture = enabled)
        repository.saveAospScrollCapture(enabled)
    }

    fun setShadeReboundFix(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(shadeReboundFix = enabled)
        repository.saveShadeReboundFix(enabled)
    }

    fun setScreenshotRemoveMinCropSize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(screenshotRemoveMinCropSize = enabled)
        repository.saveScreenshotRemoveMinCropSize(enabled)
    }

    fun setAospScreenRecord(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(aospScreenRecord = enabled)
        repository.saveAospScreenRecord(enabled)
    }

    fun setAospPowerMenu(enabled: Boolean) {
        val disablingZui = enabled && _uiState.value.zuiPhonePowerMenu
        _uiState.value = _uiState.value.copy(
            aospPowerMenu = enabled,
            zuiPhonePowerMenu = if (enabled) false else _uiState.value.zuiPhonePowerMenu
        )
        repository.saveAospPowerMenu(enabled)
        if (disablingZui) {
            repository.saveZuiPhonePowerMenu(false)
        }
    }

    fun setAospPowerMenuCompleteActions(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(aospPowerMenuCompleteActions = enabled)
        repository.saveAospPowerMenuCompleteActions(enabled)
    }

    fun setZuiPhonePowerMenu(enabled: Boolean) {
        val disablingAosp = enabled && _uiState.value.aospPowerMenu
        _uiState.value = _uiState.value.copy(
            zuiPhonePowerMenu = enabled,
            aospPowerMenu = if (enabled) false else _uiState.value.aospPowerMenu
        )
        repository.saveZuiPhonePowerMenu(enabled)
        if (disablingAosp) {
            repository.saveAospPowerMenu(false)
        }
    }

    fun setZuiScreenRecordLiveChip(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(zuiScreenRecordLiveChip = enabled)
        repository.saveZuiScreenRecordLiveChip(enabled)
    }

    fun setZuiScreenRecordEnhance(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(zuiScreenRecordEnhance = enabled)
        repository.saveZuiScreenRecordEnhance(enabled)
    }

    fun setAutoBrightnessOffset(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoBrightnessOffset = enabled)
        repository.saveAutoBrightnessOffset(enabled)
    }

    fun setAutoBrightnessOffsetValue(percent: Int) {
        val normalized = AutoBrightnessOffsetPolicy.normalizePercent(percent)
        _uiState.value = _uiState.value.copy(autoBrightnessOffsetValue = normalized)
        repository.saveAutoBrightnessOffsetValue(normalized)
    }

    fun setFreeformFullscreenThreshold(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformFullscreenThreshold = enabled)
        repository.saveFreeformFullscreenThreshold(enabled)
    }

    fun setFreeformFullscreenWidthPercent(percent: Int) {
        val value = SystemUiMiscSettingsRepository.normalizeFreeformFullscreenPercent(percent)
        _uiState.value = _uiState.value.copy(freeformFullscreenWidthPercent = value)
        repository.saveFreeformFullscreenWidthPercent(value)
    }

    fun setFreeformFullscreenHeightPercent(percent: Int) {
        val value = SystemUiMiscSettingsRepository.normalizeFreeformFullscreenPercent(percent)
        _uiState.value = _uiState.value.copy(freeformFullscreenHeightPercent = value)
        repository.saveFreeformFullscreenHeightPercent(value)
    }

    fun setFreeformBottomEdgeResize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformBottomEdgeResize = enabled)
        repository.saveFreeformBottomEdgeResize(enabled)
    }

    fun setCornerHandleAutoHide(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(cornerHandleAutoHide = enabled)
        repository.saveCornerHandleAutoHide(enabled)
    }

    fun setFreeformNoForehead(enabled: Boolean) {
        val disablingSample = enabled && _uiState.value.freeformForeheadColorSample
        _uiState.value = _uiState.value.copy(
            freeformNoForehead = enabled,
            freeformForeheadColorSample = if (enabled) false else _uiState.value.freeformForeheadColorSample
        )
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
        repository.saveFreeformForeheadColorSample(enabled)
        if (disablingNoForehead) {
            repository.saveFreeformNoForehead(false)
        }
    }

    fun setFreeformNonlinearAnim(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnim = enabled)
        repository.saveFreeformNonlinearAnim(enabled)
    }

    fun setFreeformNonlinearAnimOpen(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimOpen = enabled)
        repository.saveFreeformNonlinearAnimOpen(enabled)
    }

    fun setFreeformNonlinearAnimClose(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimClose = enabled)
        repository.saveFreeformNonlinearAnimClose(enabled)
    }

    fun setFreeformNonlinearAnimBoundsChange(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimBoundsChange = enabled)
        repository.saveFreeformNonlinearAnimBoundsChange(enabled)
    }

    fun setFreeformNonlinearAnimEdgeSnapBack(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimEdgeSnapBack = enabled)
        repository.saveFreeformNonlinearAnimEdgeSnapBack(enabled)
    }

    fun setFreeformNonlinearAnimEdgeDock(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimEdgeDock = enabled)
        repository.saveFreeformNonlinearAnimEdgeDock(enabled)
    }

    fun setFreeformNonlinearAnimBubbleRestore(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformNonlinearAnimBubbleRestore = enabled)
        repository.saveFreeformNonlinearAnimBubbleRestore(enabled)
    }

    fun setFreeformHandleMenuAnim(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(freeformHandleMenuAnim = enabled)
        repository.saveFreeformHandleMenuAnim(enabled)
    }

    fun showRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = true)
    }

    fun dismissRestartDialog() {
        _uiState.value = _uiState.value.copy(showRestartDialog = false)
    }

    fun forceStopScope(onResult: (Boolean, String) -> Unit) {
        if (_uiState.value.isRestartProcessing) return
        _uiState.value = _uiState.value.copy(showRestartDialog = false, isRestartProcessing = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = repository.forceStopScope()
                withContext(Dispatchers.Main) { onResult(result.success, result.error) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onResult(false, e.message ?: "") }
            } finally {
                _uiState.value = _uiState.value.copy(isRestartProcessing = false)
            }
        }
    }

    companion object {
        private const val TAG = "SystemUiMiscSettingsViewModel"
    }
}
