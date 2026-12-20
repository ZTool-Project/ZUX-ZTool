package com.qimian233.ztool.data.launcher

import android.content.Context
import android.content.pm.ApplicationInfo
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ForceStopMode
import com.qimian233.ztool.viewmodel.LauncherMiscSettingsUiState

class LauncherMiscSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherMiscSettingsUiState {
        val disableForceStop = prefsUtils.loadBooleanSetting(KEY_DISABLE_FORCE_STOP, false)
        val whitelistEnabled = prefsUtils.loadBooleanSetting(KEY_FORCE_STOP_WHITE_LIST_ENABLE, false)
        val forceStopMode = when {
            disableForceStop && whitelistEnabled -> ForceStopMode.Whitelist
            disableForceStop -> ForceStopMode.AllApps
            else -> ForceStopMode.Default
        }
        return LauncherMiscSettingsUiState(
            forceStopMode = forceStopMode,
            forceStopWhitelist = loadForceStopWhitelist(),
            cleanGlobalSearch = prefsUtils.loadBooleanSetting(KEY_CLEAN_GLOBAL_SEARCH, false),
            removeSearchRecommend = prefsUtils.loadBooleanSetting(KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX, false),
            removeHotWordView = prefsUtils.loadBooleanSetting(KEY_REMOVE_HOT_WORD_VIEW, false),
            cloudFolderDismiss = prefsUtils.loadBooleanSetting(KEY_CLOUD_FOLDER_DISMISS, false),
            launcherBatchUninstall = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_BATCH_UNINSTALL, false),
            launcherLiquidGlass = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_LIQUID_GLASS,
                PreferenceKeys.LAUNCHER_LIQUID_GLASS.default
            ),
            launcherInterruptSensitivity = prefsUtils.load(
                PreferenceKeys.LAUNCHER_INTERRUPT_SENSITIVITY
            ),
        )
    }

    fun saveForceStopMode(mode: ForceStopMode) {
        when (mode) {
            ForceStopMode.Default -> {
                prefsUtils.saveBooleanSetting(KEY_DISABLE_FORCE_STOP, false)
                prefsUtils.saveBooleanSetting(KEY_FORCE_STOP_WHITE_LIST_ENABLE, false)
            }
            ForceStopMode.AllApps -> {
                prefsUtils.saveBooleanSetting(KEY_DISABLE_FORCE_STOP, true)
                prefsUtils.saveBooleanSetting(KEY_FORCE_STOP_WHITE_LIST_ENABLE, false)
            }
            ForceStopMode.Whitelist -> {
                prefsUtils.saveBooleanSetting(KEY_DISABLE_FORCE_STOP, true)
                prefsUtils.saveBooleanSetting(KEY_FORCE_STOP_WHITE_LIST_ENABLE, true)
            }
        }
    }

    fun saveForceStopWhitelist(packageNames: List<String>) {
        prefsUtils.saveStringSetting(
            KEY_FORCE_STOP_WHITE_LIST,
            packageNames.joinToString(separator = ",", postfix = ",")
        )
    }

    fun saveCleanSearch(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLEAN_GLOBAL_SEARCH, false)
    }

    fun saveRemoveSearchRecommend(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX, false)
    }

    fun saveRemoveHotWordView(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_REMOVE_HOT_WORD_VIEW, false)
    }

    fun saveCloudFolderAutoDismiss(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOUD_FOLDER_DISMISS, enabled)
    }

    fun saveLauncherBatchUninstall(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_BATCH_UNINSTALL, enabled)
    }

    fun saveLauncherLiquidGlass(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_LIQUID_GLASS, enabled)
    }

    fun saveLauncherInterruptSensitivity(enabled: Boolean) {
        prefsUtils.save(PreferenceKeys.LAUNCHER_INTERRUPT_SENSITIVITY, enabled)
    }

    fun loadUserInstalledPackageNames(): List<String> {
        val packageManager = context.packageManager
        return packageManager.getInstalledPackages(0)
            .filter { packageInfo ->
                val appInfo = packageInfo.applicationInfo ?: return@filter false
                val isSystemApp = appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
                val isUpdatedSystemApp =
                    appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
                !isSystemApp || isUpdatedSystemApp
            }
            .map { it.packageName }
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    private fun loadForceStopWhitelist(): List<String> {
        return prefsUtils.loadStringSetting(KEY_FORCE_STOP_WHITE_LIST, "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private companion object {
        val KEY_DISABLE_FORCE_STOP = PreferenceKeys.DISABLE_FORCE_STOP.name
        val KEY_FORCE_STOP_WHITE_LIST_ENABLE = PreferenceKeys.FORCE_STOP_WHITE_LIST_ENABLE.name
        val KEY_FORCE_STOP_WHITE_LIST = PreferenceKeys.FORCE_STOP_WHITE_LIST.name
        val KEY_CLEAN_GLOBAL_SEARCH = PreferenceKeys.CLEAN_GLOBAL_SEARCH.name
        val KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX = PreferenceKeys.REMOVE_SEARCH_RECOMMEND.name
        val KEY_REMOVE_HOT_WORD_VIEW = PreferenceKeys.REMOVE_HOT_WORD_VIEW.name
        val KEY_CLOUD_FOLDER_DISMISS = PreferenceKeys.DISMISS_CLOUD_FOLDER_CONFIRMATION.name
        val KEY_LAUNCHER_BATCH_UNINSTALL = PreferenceKeys.LAUNCHER_BATCH_UNINSTALL.name
        val KEY_LAUNCHER_LIQUID_GLASS = PreferenceKeys.LAUNCHER_LIQUID_GLASS.name
    }
}
