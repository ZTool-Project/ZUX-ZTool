package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherDockSettingsUiState

class LauncherDockSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherDockSettingsUiState {
        return LauncherDockSettingsUiState(
            disableRecentAppDisplay = prefsUtils.loadBooleanSetting(KEY_DISABLE_RECENT_APP_DISPLAY, false),
            moreBigDock = loadMoreBigDock(),
            disableDockBar = prefsUtils.loadBooleanSetting(KEY_DISABLE_DOCK_BAR, false),
            disableDockBackground = prefsUtils.loadBooleanSetting(KEY_DISABLE_DOCK_BACKGROUND, false),
        )
    }

    fun loadMoreBigDock(): Boolean =
        prefsUtils.loadBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, false)

    fun saveDisableRecentAppDisplay(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_RECENT_APP_DISPLAY, enabled)
    }

    fun saveMoreBigDock(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, enabled)
    }

    fun saveDisableDockBar(enabled: Boolean): Boolean {
        val previousMoreBigDock = prefsUtils.loadBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, false)
        prefsUtils.saveBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT_BACKUP, previousMoreBigDock)
        if (enabled) {
            prefsUtils.saveBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, false)
        } else {
            prefsUtils.saveBooleanSetting(
                KEY_ZUI_LAUNCHER_HOTSEAT,
                prefsUtils.loadBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT_BACKUP, false)
            )
            prefsUtils.removeSetting(KEY_ZUI_LAUNCHER_HOTSEAT_BACKUP)
        }
        prefsUtils.saveBooleanSetting(KEY_DISABLE_DOCK_BAR, enabled)
        return enabled && !prefsUtils.loadBooleanSetting(KEY_DISABLE_DOCK_WARNING_CONFIRMED, false)
    }

    fun saveDisableDockWarningConfirmed() {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_DOCK_WARNING_CONFIRMED, true)
    }

    fun saveDisableDockBackground(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_DOCK_BACKGROUND, enabled)
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    private companion object {
        val KEY_DISABLE_RECENT_APP_DISPLAY = PreferenceKeys.DISABLE_RECENT_APPS_DISPLAY.name
        val KEY_ZUI_LAUNCHER_HOTSEAT = PreferenceKeys.ZUI_LAUNCHER_HOTSEAT.name
        val KEY_ZUI_LAUNCHER_HOTSEAT_BACKUP = PreferenceKeys.ZUI_LAUNCHER_HOTSEAT_BACKUP.name
        val KEY_DISABLE_DOCK_BAR = PreferenceKeys.DISABLE_DOCK_BAR.name
        val KEY_DISABLE_DOCK_WARNING_CONFIRMED = PreferenceKeys.DISABLE_DOCK_WARNING_CONFIRMED.name
        val KEY_DISABLE_DOCK_BACKGROUND = PreferenceKeys.DISABLE_DOCK_BACKGROUND.name
    }
}
