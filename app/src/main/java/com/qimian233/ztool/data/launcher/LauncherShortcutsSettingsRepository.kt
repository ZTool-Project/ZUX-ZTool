package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherShortcutsSettingsUiState

class LauncherShortcutsSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherShortcutsSettingsUiState {
        return LauncherShortcutsSettingsUiState(
            shareAppShortcut = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_SHARE_APP_SHORTCUT,
                PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.default
            ),
            shareAppRename = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_SHARE_APP_RENAME,
                PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.default
            ),
            shareAppApks = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_SHARE_APP_APKS,
                PreferenceKeys.LAUNCHER_SHARE_APP_APKS.default
            ),
            popupShortcutColumns = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS,
                PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS.default
            ),
            popupShortcutColumnsCount = prefsUtils.loadIntegerSetting(
                KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT,
                PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT.default
            ).coerceIn(POPUP_SHORTCUT_COLUMNS_MIN, POPUP_SHORTCUT_COLUMNS_MAX),
        )
    }

    fun saveShareAppShortcut(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_SHARE_APP_SHORTCUT, enabled)
    }

    fun saveShareAppRename(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_SHARE_APP_RENAME, enabled)
    }

    fun saveShareAppApks(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_SHARE_APP_APKS, enabled)
    }

    fun savePopupShortcutColumns(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS, enabled)
    }

    fun savePopupShortcutColumnsCount(columns: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT,
            columns.coerceIn(POPUP_SHORTCUT_COLUMNS_MIN, POPUP_SHORTCUT_COLUMNS_MAX)
        )
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    companion object {
        const val POPUP_SHORTCUT_COLUMNS_MIN = 3
        const val POPUP_SHORTCUT_COLUMNS_MAX = 10

        private val KEY_LAUNCHER_SHARE_APP_SHORTCUT = PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.name
        private val KEY_LAUNCHER_SHARE_APP_RENAME = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.name
        private val KEY_LAUNCHER_SHARE_APP_APKS = PreferenceKeys.LAUNCHER_SHARE_APP_APKS.name
        private val KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS =
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS.name
        private val KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT =
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT.name
    }
}
