package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherRecentsSettingsUiState

class LauncherRecentsSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherRecentsSettingsUiState {
        return LauncherRecentsSettingsUiState(
            showRamInfo = prefsUtils.loadBooleanSetting(KEY_SHOW_RAM_INFO, false),
            beautifyRamInfo = prefsUtils.loadBooleanSetting(KEY_BEAUTIFY_RAM_INFO, false),
            quickstepWallpaperZoom = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM,
                false
            ),
            quickstepWallpaperZoomMode = WallpaperZoomModes.normalizeQuickstep(
                prefsUtils.loadStringSetting(
                    KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE,
                    PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.default
                )
            ),
        )
    }

    fun saveShowRamInfo(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SHOW_RAM_INFO, enabled)
    }

    fun saveBeautifyRamInfo(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BEAUTIFY_RAM_INFO, enabled)
    }

    fun saveQuickstepWallpaperZoom(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM, enabled)
    }

    fun saveQuickstepWallpaperZoomMode(mode: String) {
        prefsUtils.saveStringSetting(
            KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE,
            WallpaperZoomModes.normalizeQuickstep(mode)
        )
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    private companion object {
        val KEY_SHOW_RAM_INFO = PreferenceKeys.LAUNCHER_RECENT_TASK_MEMORY_VIEW.name
        val KEY_BEAUTIFY_RAM_INFO = PreferenceKeys.BEAUTIFY_RAM_INFO.name
        val KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM =
            PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name
        val KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE =
            PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.name
    }
}
