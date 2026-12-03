package com.qimian233.ztool.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.data.systemui.AnimationWallpaperSettingsRepository
import com.qimian233.ztool.data.systemui.AnimationWallpaperSettingsUiState
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AnimationWallpaperSettingsViewModel(
    private val repository: AnimationWallpaperSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<AnimationWallpaperSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        val current = _uiState.value
        _uiState.value = loadInitialState().copy(restartState = current.restartState)
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.restartState.markDirty(*scopes)
        if (updated != current.restartState) {
            _uiState.value = current.copy(restartState = updated)
        }
    }

    private fun loadInitialState(): AnimationWallpaperSettingsUiState {
        try {
            return repository.loadState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load animation wallpaper settings", e)
        }
        return AnimationWallpaperSettingsUiState()
    }

    fun setNoChargeAnimation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(noChargeAnimation = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveNoChargeAnimation(enabled)
    }

    fun setChargeAnimationFix(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chargeAnimationFix = enabled)
        markDirty(ScopeKeys.WALLPAPER_SETTINGS)
        repository.saveChargeAnimationFix(enabled)
    }

    fun setCustomChargeAnimation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(customChargeAnimation = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveCustomChargeAnimation(enabled)
    }

    fun setChargeAnimDurationEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(chargeAnimDurationEnabled = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveChargeAnimDurationEnabled(enabled)
    }

    fun setChargeAnimDurationMs(durationMs: Int) {
        _uiState.value = _uiState.value.copy(chargeAnimDurationMs = durationMs)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveChargeAnimDurationMs(durationMs)
    }

    fun setDesktopLiveWallpaper(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(desktopLiveWallpaper = enabled)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveDesktopLiveWallpaper(enabled)
    }

    fun setWallpaperScaleMode(mode: String) {
        _uiState.value = _uiState.value.copy(wallpaperScaleMode = mode)
        markDirty(ScopeKeys.SYSTEM_UI)
        repository.saveWallpaperScaleMode(mode)
    }

    fun setShadeWallpaperZoomFollow(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(shadeWallpaperZoomFollow = enabled)
        if (WallpaperZoomModes.isContinuous(current.shadeWallpaperZoomMode)) {
            markDirty(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER)
        } else {
            markDirty(ScopeKeys.SYSTEM_UI)
        }
        repository.saveShadeWallpaperZoomFollow(enabled)
    }

    fun setShadeWallpaperZoomMode(mode: String) {
        val current = _uiState.value
        val previousMode = current.shadeWallpaperZoomMode
        val normalized = WallpaperZoomModes.normalize(mode)
        _uiState.value = current.copy(shadeWallpaperZoomMode = normalized)
        if (WallpaperZoomModes.isContinuous(previousMode) || WallpaperZoomModes.isContinuous(normalized)) {
            markDirty(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER)
        } else {
            markDirty(ScopeKeys.SYSTEM_UI)
        }
        repository.saveShadeWallpaperZoomMode(normalized)
    }

    fun saveCustomChargeVideo(uri: Uri, fileName: String): Boolean {
        val saved = repository.saveVideo(uri, fileName)
        if (saved) markDirty(ScopeKeys.SYSTEM_UI)
        return saved
    }

    fun saveWallpaperVideo(uri: Uri, fileName: String): Boolean {
        val saved = repository.saveVideo(uri, fileName)
        if (saved) markDirty(ScopeKeys.SYSTEM_UI)
        return saved
    }

    fun showRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.openScopeDialog())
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
                            restartState = latest.restartState.finishAppRestart(plan.scopes, result)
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

    companion object {
        private const val TAG = "AnimationWallpaperSettingsViewModel"
    }
}
