package com.qimian233.ztool.data.packageinstaller

import android.content.Context
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.PackageInstallerSettingsUiState

class PackageInstallerSettingsRepository(
    context: Context
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): PackageInstallerSettingsUiState {
        return PackageInstallerSettingsUiState(
            disableScanApk = prefsUtils.loadBooleanSetting(KEY_DISABLE_SCAN_APK, false),
            alwaysAllowPermission = prefsUtils.loadBooleanSetting(KEY_ALWAYS_ALLOW_PERMISSION, false),
            skipWarnPage = prefsUtils.loadBooleanSetting(KEY_SKIP_WARN_PAGE, false),
            disableInstallerAd = prefsUtils.loadBooleanSetting(KEY_DISABLE_INSTALLER_AD, false),
            packageInstallerStyleHook = prefsUtils.loadBooleanSetting(KEY_PACKAGE_INSTALLER_STYLE_HOOK, false),
            v2DarkColorFix = prefsUtils.loadBooleanSetting(
                KEY_V2_DARK_COLOR_FIX,
                PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX.default
            ),
            disableDeletePackage = prefsUtils.loadBooleanSetting(KEY_DISABLE_DELETE_PACKAGE, false),
            lockDeleteCheckBox = prefsUtils.loadBooleanSetting(
                KEY_LOCK_DELETE_CHECKBOX,
                PreferenceKeys.PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX.default
            ),
            showAppDetails = prefsUtils.loadBooleanSetting(
                KEY_SHOW_APP_DETAILS,
                PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS.default
            ),
            oemDialogStyle = prefsUtils.loadBooleanSetting(
                KEY_OEM_DIALOG_STYLE,
                PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.default
            )
        )
    }

    fun saveDisableScanApk(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_SCAN_APK, enabled)
    }

    fun saveAlwaysAllowPermission(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_ALWAYS_ALLOW_PERMISSION, enabled)
    }

    fun saveSkipWarnPage(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SKIP_WARN_PAGE, enabled)
    }

    fun saveDisableInstallerAd(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_INSTALLER_AD, enabled)
    }

    fun savePackageInstallerStyleHook(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_PACKAGE_INSTALLER_STYLE_HOOK, enabled)
    }

    fun saveV2DarkColorFix(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_V2_DARK_COLOR_FIX, enabled)
    }

    fun saveDisableDeletePackage(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_DELETE_PACKAGE, enabled)
    }

    fun saveLockDeleteCheckBox(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LOCK_DELETE_CHECKBOX, enabled)
    }

    fun saveShowAppDetails(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SHOW_APP_DETAILS, enabled)
    }

    fun saveOemDialogStyle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_OEM_DIALOG_STYLE, enabled)
    }

    fun forceStopPackage(): RestartPackageResult {
        val scopes = ScopeUtils.getScopes(FeatureDestination.PackageInstaller)
        return when (val result = ScopeUtils.restartScope(scopes)) {
            is ScopeUtils.RestartResult.Success -> RestartPackageResult(success = true, error = "")
            is ScopeUtils.RestartResult.PartialSuccess -> RestartPackageResult(
                success = false,
                error = "Partial failure: ${result.failed.joinToString()}"
            )
            is ScopeUtils.RestartResult.Failure -> RestartPackageResult(
                success = false,
                error = result.message
            )
        }
    }

    companion object {
        private val KEY_DISABLE_SCAN_APK = PreferenceKeys.DISABLE_SCAN_APK.name
        private val KEY_ALWAYS_ALLOW_PERMISSION = PreferenceKeys.ALWAYS_ALLOW_PERMISSION.name
        private val KEY_SKIP_WARN_PAGE = PreferenceKeys.SKIP_WARN_PAGE.name
        private val KEY_DISABLE_INSTALLER_AD = PreferenceKeys.DISABLE_INSTALLER_AD.name
        private val KEY_PACKAGE_INSTALLER_STYLE_HOOK = PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK.name
        private val KEY_V2_DARK_COLOR_FIX = PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX.name
        private val KEY_DISABLE_DELETE_PACKAGE = PreferenceKeys.PACKAGE_INSTALLER_DISABLE_DELETE.name
        private val KEY_LOCK_DELETE_CHECKBOX = PreferenceKeys.PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX.name
        private val KEY_SHOW_APP_DETAILS = PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS.name
        private val KEY_OEM_DIALOG_STYLE = PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.name
    }
}

data class RestartPackageResult(
    val success: Boolean,
    val error: String
)
