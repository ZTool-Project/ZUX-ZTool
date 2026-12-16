package com.qimian233.ztool.data.launcher

import android.content.Context
import android.content.Intent
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherIconSettingsUiState

class LauncherIconSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherIconSettingsUiState {
        return LauncherIconSettingsUiState(
            noLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_NO_LABEL_MODE, false),
            labelTextScaleEnabled = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_LABEL_TEXT_SCALE, false),
            labelTextScaleValue = prefsUtils.loadFloatSetting(
                KEY_LAUNCHER_LABEL_TEXT_SCALE_VALUE,
                LABEL_TEXT_SCALE_DEFAULT
            ).coerceIn(LABEL_TEXT_SCALE_MIN, LABEL_TEXT_SCALE_MAX),
            drawerNoLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_DRAWER_NO_LABEL_MODE, false),
            drawerLabelTextScaleEnabled = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE,
                false
            ),
            drawerLabelTextScaleValue = prefsUtils.loadFloatSetting(
                KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE,
                LABEL_TEXT_SCALE_DEFAULT
            ).coerceIn(LABEL_TEXT_SCALE_MIN, LABEL_TEXT_SCALE_MAX),
            hideBluePoint = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_HIDE_BLUE_POINT, false),
            iconScaleOverride = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_ICON_SCALE_OVERRIDE, false),
            iconScaleValue = prefsUtils.loadFloatSetting(KEY_LAUNCHER_ICON_SCALE_VALUE, ICON_SCALE_DEFAULT)
                .coerceIn(ICON_SCALE_MIN, ICON_SCALE_MAX),
            appIconUnmask = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK, false),
            appIconUnmaskDynamic = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC, false),
            iconPackEnabled = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_ICON_PACK, false),
            iconPackPackage = prefsUtils.loadStringSetting(KEY_LAUNCHER_ICON_PACK_PACKAGE, ""),
            smallFolderDisableBackground = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND,
                PreferenceKeys.LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND.default
            ),
        )
    }

    fun saveLauncherNoLabelMode(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_NO_LABEL_MODE, enabled)
    }

    fun saveLauncherDrawerNoLabelMode(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_DRAWER_NO_LABEL_MODE, enabled)
    }

    fun saveLabelTextScaleEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_LABEL_TEXT_SCALE, enabled)
    }

    fun saveLabelTextScaleValue(scale: Float) {
        prefsUtils.saveFloatSetting(
            KEY_LAUNCHER_LABEL_TEXT_SCALE_VALUE,
            scale.coerceIn(LABEL_TEXT_SCALE_MIN, LABEL_TEXT_SCALE_MAX)
        )
    }

    fun saveDrawerLabelTextScaleEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE, enabled)
    }

    fun saveDrawerLabelTextScaleValue(scale: Float) {
        prefsUtils.saveFloatSetting(
            KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE,
            scale.coerceIn(LABEL_TEXT_SCALE_MIN, LABEL_TEXT_SCALE_MAX)
        )
    }

    fun saveLauncherHideBluePoint(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_HIDE_BLUE_POINT, enabled)
    }

    fun saveIconScaleOverride(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_ICON_SCALE_OVERRIDE, enabled)
    }

    fun saveIconScaleValue(scale: Float) {
        prefsUtils.saveFloatSetting(
            KEY_LAUNCHER_ICON_SCALE_VALUE,
            scale.coerceIn(ICON_SCALE_MIN, ICON_SCALE_MAX)
        )
    }

    fun saveAppIconUnmask(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK, enabled)
    }

    fun saveAppIconUnmaskDynamic(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC, enabled)
    }

    fun saveIconPackEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_ICON_PACK, enabled)
    }

    fun saveIconPackPackage(packageName: String) {
        prefsUtils.saveStringSetting(KEY_LAUNCHER_ICON_PACK_PACKAGE, packageName.trim())
    }

    fun saveSmallFolderDisableBackground(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND, enabled)
    }

    /** Installed ADW / CandyBar icon packs, one entry per package, sorted by label. */
    fun loadInstalledIconPacks(): List<IconPackInfo> {
        val packageManager = context.packageManager
        val resolved = try {
            packageManager.queryIntentActivities(Intent(ICON_PACK_ACTION), 0)
        } catch (t: Throwable) {
            return emptyList()
        }
        return resolved.mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(packageManager).toString().trim()
                .takeIf { it.isNotEmpty() }
                ?: packageName
            IconPackInfo(packageName, label)
        }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    companion object {
        /** Intent action declared by ADW / CandyBar icon packs. */
        private const val ICON_PACK_ACTION = "org.adw.launcher.THEMES"

        // Icon scale slider bounds; the hook bypasses the launcher's 0.6~1.3 clamp,
        // so the UI range is the authoritative one.
        const val ICON_SCALE_MIN = 0.5f
        const val ICON_SCALE_MAX = 3.0f
        private const val ICON_SCALE_DEFAULT = 1.0f

        const val LABEL_TEXT_SCALE_MIN = 0.5f
        const val LABEL_TEXT_SCALE_MAX = 2.0f
        private const val LABEL_TEXT_SCALE_DEFAULT = 1.0f

        private val KEY_LAUNCHER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_LABEL_TEXT_SCALE = PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE.name
        private val KEY_LAUNCHER_LABEL_TEXT_SCALE_VALUE =
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE_VALUE.name
        private val KEY_LAUNCHER_DRAWER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE =
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE.name
        private val KEY_LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE =
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE.name
        private val KEY_LAUNCHER_HIDE_BLUE_POINT = PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT.name
        private val KEY_LAUNCHER_ICON_SCALE_OVERRIDE = PreferenceKeys.LAUNCHER_ICON_SCALE_OVERRIDE.name
        private val KEY_LAUNCHER_ICON_SCALE_VALUE = PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE.name
        private val KEY_LAUNCHER_APP_ICON_UNMASK = PreferenceKeys.LAUNCHER_APP_ICON_UNMASK.name
        private val KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC =
            PreferenceKeys.LAUNCHER_APP_ICON_UNMASK_DYNAMIC.name
        private val KEY_LAUNCHER_ICON_PACK = PreferenceKeys.LAUNCHER_ICON_PACK.name
        private val KEY_LAUNCHER_ICON_PACK_PACKAGE = PreferenceKeys.LAUNCHER_ICON_PACK_PACKAGE.name
        private val KEY_LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND =
            PreferenceKeys.LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND.name
    }
}

/** One installed third-party icon pack, as listed in the picker. */
data class IconPackInfo(val packageName: String, val label: String)
