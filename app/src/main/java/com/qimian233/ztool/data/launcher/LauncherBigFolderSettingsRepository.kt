package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherBigFolderSettingsUiState

class LauncherBigFolderSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherBigFolderSettingsUiState {
        return LauncherBigFolderSettingsUiState(
            bigFolderAlign = prefsUtils.loadBooleanSetting(KEY_BIG_FOLDER_ALIGN, false),
            bigFolderSquareStyle = prefsUtils.loadBooleanSetting(
                KEY_BIG_FOLDER_SQUARE_STYLE,
                PreferenceKeys.LAUNCHER_BIG_FOLDER_SQUARE_STYLE.default
            ),
            bigFolderStripStyle = prefsUtils.loadBooleanSetting(
                KEY_BIG_FOLDER_STRIP_STYLE,
                PreferenceKeys.LAUNCHER_BIG_FOLDER_STRIP_STYLE.default
            ),
            bigFolderWideStyle = prefsUtils.loadBooleanSetting(
                KEY_BIG_FOLDER_WIDE_STYLE,
                PreferenceKeys.LAUNCHER_BIG_FOLDER_WIDE_STYLE.default
            ),
            bigFolderExternalTitle = prefsUtils.loadBooleanSetting(
                KEY_BIG_FOLDER_EXTERNAL_TITLE,
                PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE.default
            ),
            bigFolderDisableBackground = prefsUtils.loadBooleanSetting(
                KEY_BIG_FOLDER_DISABLE_BACKGROUND,
                PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND.default
            ),
            bigFolderBlurGuard = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD, true),
        )
    }

    fun saveBigFolderAlign(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_ALIGN, enabled)
    }

    fun saveBigFolderSquareStyle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_SQUARE_STYLE, enabled)
    }

    fun saveBigFolderStripStyle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_STRIP_STYLE, enabled)
    }

    fun saveBigFolderWideStyle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_WIDE_STYLE, enabled)
    }

    fun saveBigFolderExternalTitle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_EXTERNAL_TITLE, enabled)
    }

    fun saveBigFolderDisableBackground(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BIG_FOLDER_DISABLE_BACKGROUND, enabled)
    }

    fun saveBigFolderBlurGuard(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD, enabled)
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    private companion object {
        val KEY_BIG_FOLDER_ALIGN = PreferenceKeys.LAUNCHER_BIG_FOLDER_ALIGN.name
        val KEY_BIG_FOLDER_SQUARE_STYLE = PreferenceKeys.LAUNCHER_BIG_FOLDER_SQUARE_STYLE.name
        val KEY_BIG_FOLDER_STRIP_STYLE = PreferenceKeys.LAUNCHER_BIG_FOLDER_STRIP_STYLE.name
        val KEY_BIG_FOLDER_WIDE_STYLE = PreferenceKeys.LAUNCHER_BIG_FOLDER_WIDE_STYLE.name
        val KEY_BIG_FOLDER_EXTERNAL_TITLE = PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE.name
        val KEY_BIG_FOLDER_DISABLE_BACKGROUND =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND.name
        val KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD = PreferenceKeys.LAUNCHER_BIG_FOLDER_BLUR_GUARD.name
    }
}
