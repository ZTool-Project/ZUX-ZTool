package com.qimian233.ztool.data.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.freeform.LauncherFreeformTriggerConfig
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ForceStopMode
import com.qimian233.ztool.viewmodel.LauncherSettingsUiState
import kotlin.math.roundToInt

class LauncherSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherSettingsUiState {
        val disableForceStop = prefsUtils.loadBooleanSetting(KEY_DISABLE_FORCE_STOP, false)
        val whitelistEnabled = prefsUtils.loadBooleanSetting(KEY_FORCE_STOP_WHITE_LIST_ENABLE, false)
        val forceStopMode = when {
            disableForceStop && whitelistEnabled -> ForceStopMode.Whitelist
            disableForceStop -> ForceStopMode.AllApps
            else -> ForceStopMode.Default
        }

        val (swipeLeftPercent, swipeRightPercent) = LauncherFreeformTriggerConfig.normalizeMargins(
            prefsUtils.loadIntegerSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT,
                LauncherFreeformTriggerConfig.LEFT_PERCENT_DEFAULT
            ),
            prefsUtils.loadIntegerSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT,
                LauncherFreeformTriggerConfig.RIGHT_PERCENT_DEFAULT
            )
        )

        return LauncherSettingsUiState(
            forceStopMode = forceStopMode,
            forceStopWhitelist = loadForceStopWhitelist(),
            moreBigDock = prefsUtils.loadBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, false),
            forceFreeformEntry = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_FORCE_FREEFORM_ENTRY, false),
            freeformSwipeTrigger = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER, false),
            freeformSwipeTopPercent = LauncherFreeformTriggerConfig.normalizeTopPercent(
                prefsUtils.loadIntegerSetting(
                    KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
                    LauncherFreeformTriggerConfig.TOP_PERCENT_DEFAULT
                )
            ),
            freeformSwipeLeftPercent = swipeLeftPercent,
            freeformSwipeRightPercent = swipeRightPercent,
            freeformSwipeRounded = prefsUtils.loadBooleanSetting(
                KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED,
                false
            ),
            freeformSwipeCornerRadiusDp = LauncherFreeformTriggerConfig.normalizeCornerRadiusDp(
                prefsUtils.loadIntegerSetting(
                    KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
                    LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_DEFAULT
                )
            ),
            customGridSize = prefsUtils.loadBooleanSetting(KEY_CUSTOM_GRID_SIZE, false),
            customGridRow = prefsUtils.loadIntegerSetting(KEY_CUSTOM_LAUNCHER_ROW, DEFAULT_ROW)
                .coerceIn(GRID_MIN, GRID_MAX),
            customGridColumn = prefsUtils.loadIntegerSetting(KEY_CUSTOM_LAUNCHER_COLUMN, DEFAULT_COLUMN)
                .coerceIn(GRID_MIN, GRID_MAX),
            cleanGlobalSearch = prefsUtils.loadBooleanSetting(KEY_CLEAN_GLOBAL_SEARCH, false),
            removeSearchRecommend = prefsUtils.loadBooleanSetting(KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX, false),
            removeHotWordView = prefsUtils.loadBooleanSetting(KEY_REMOVE_HOT_WORD_VIEW, false),
            showRamInfo = prefsUtils.loadBooleanSetting(KEY_SHOW_RAM_INFO, false),
            beautifyRamInfo = prefsUtils.loadBooleanSetting(KEY_BEAUTIFY_RAM_INFO, false),
            disableDockBar = prefsUtils.loadBooleanSetting(KEY_DISABLE_DOCK_BAR, false),
            disableDockBackground = prefsUtils.loadBooleanSetting(KEY_DISABLE_DOCK_BACKGROUND, false),
            noLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_NO_LABEL_MODE, false),
            drawerNoLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_DRAWER_NO_LABEL_MODE, false),
            hideBluePoint = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_HIDE_BLUE_POINT, false),
            cloudFolderDismiss = prefsUtils.loadBooleanSetting(KEY_CLOUD_FOLDER_DISMISS, false),
            disableRecentAppDisplay = prefsUtils.loadBooleanSetting(KEY_DISABLE_RECENT_APP_DISPLAY, false),
            launcherBatchUninstall = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_BATCH_UNINSTALL, false),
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
            bigFolderBlurGuard =
                prefsUtils.loadBooleanSetting(KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD, true),
            appIconUnmask = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK, false),
            appIconUnmaskDynamic = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC, false),
            wideGrid = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_WIDE_GRID, false),
            wideGridSquare = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_WIDE_GRID_SQUARE, false),
            wideGridSideInset = prefsUtils.loadIntegerSetting(KEY_LAUNCHER_WIDE_GRID_SIDE_INSET, WIDE_GRID_INSET_DEFAULT)
                .coerceIn(WIDE_GRID_INSET_MIN, WIDE_GRID_INSET_MAX),
            iconScaleOverride = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_ICON_SCALE_OVERRIDE, false),
            iconScaleValue = prefsUtils.loadFloatSetting(KEY_LAUNCHER_ICON_SCALE_VALUE, ICON_SCALE_DEFAULT)
                .coerceIn(ICON_SCALE_MIN, ICON_SCALE_MAX),
            iconPackEnabled = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_ICON_PACK, false),
            iconPackPackage = prefsUtils.loadStringSetting(KEY_LAUNCHER_ICON_PACK_PACKAGE, ""),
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

    fun saveMoreBigDock(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_ZUI_LAUNCHER_HOTSEAT, enabled)
    }

    fun saveForceFreeformEntry(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FORCE_FREEFORM_ENTRY, enabled)
    }

    fun saveFreeformSwipeTrigger(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER, enabled)
    }

    fun saveFreeformSwipeTopPercent(percent: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
            LauncherFreeformTriggerConfig.normalizeTopPercent(percent)
        )
    }

    fun saveFreeformSwipeMargins(left: Int, right: Int) {
        val (normLeft, normRight) = LauncherFreeformTriggerConfig.normalizeMargins(left, right)
        prefsUtils.saveIntegerSetting(KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT, normLeft)
        prefsUtils.saveIntegerSetting(KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT, normRight)
    }

    fun saveFreeformSwipeRounded(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED, enabled)
    }

    fun saveFreeformSwipeCornerRadiusDp(dp: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
            LauncherFreeformTriggerConfig.normalizeCornerRadiusDp(dp)
        )
    }

    fun saveCustomGridSize(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_GRID_SIZE, enabled)
    }

    fun saveGridValues(row: Int, column: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LAUNCHER_ROW, row.coerceIn(GRID_MIN, GRID_MAX))
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LAUNCHER_COLUMN, column.coerceIn(GRID_MIN, GRID_MAX))
    }

    fun saveCleanSearch(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLEAN_GLOBAL_SEARCH, enabled)
    }

    fun saveRemoveSearchRecommend(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX, enabled)
    }

    fun saveRemoveHotWordView(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_REMOVE_HOT_WORD_VIEW, enabled)
    }

    fun saveShowRamInfo(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SHOW_RAM_INFO, enabled)
    }

    fun saveBeautifyRamInfo(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BEAUTIFY_RAM_INFO, enabled)
    }

    fun saveLauncherNoLabelMode(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_NO_LABEL_MODE, enabled)
    }

    fun saveLauncherDrawerNoLabelMode(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_DRAWER_NO_LABEL_MODE, enabled)
    }

    fun saveLauncherHideBluePoint(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_HIDE_BLUE_POINT, enabled)
    }

    fun saveCloudFolderAutoDismiss(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOUD_FOLDER_DISMISS, enabled)
    }

    fun saveDisableRecentAppDisplay(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_RECENT_APP_DISPLAY,enabled)
    }

    fun saveLauncherBatchUninstall(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_BATCH_UNINSTALL, enabled)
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

    fun saveAppIconUnmask(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK, enabled)
    }

    fun saveAppIconUnmaskDynamic(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC, enabled)
    }

    fun saveWideGrid(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_WIDE_GRID, enabled)
    }

    fun saveWideGridSquare(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_WIDE_GRID_SQUARE, enabled)
    }

    fun saveWideGridSideInset(inset: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_LAUNCHER_WIDE_GRID_SIDE_INSET,
            inset.coerceIn(WIDE_GRID_INSET_MIN, WIDE_GRID_INSET_MAX)
        )
    }

    /**
     * Side inset (dp) that reproduces the ColorOS side margins on this screen: the measured
     * ColorOS reference leaves ~9 % of the width free on each side (2590 px screen, ~235 px).
     */
    fun paritySideInsetDp(): Int {
        val metrics = context.resources.displayMetrics
        return (metrics.widthPixels * PARITY_MARGIN_FRACTION / metrics.density)
            .roundToInt()
            .coerceIn(WIDE_GRID_INSET_MIN, WIDE_GRID_INSET_MAX)
    }

    fun saveBigFolderBlurGuard(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD, enabled)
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

    fun saveIconPackEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LAUNCHER_ICON_PACK, enabled)
    }

    fun saveIconPackPackage(packageName: String) {
        prefsUtils.saveStringSetting(KEY_LAUNCHER_ICON_PACK_PACKAGE, packageName.trim())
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

    companion object {
        const val GRID_MIN = 3
        const val GRID_MAX = 10
        const val POPUP_SHORTCUT_COLUMNS_MIN = 3
        const val POPUP_SHORTCUT_COLUMNS_MAX = 10

        // Side inset slider bounds, in dp: 0 = flush to the screen edge.
        // The hook converts dp to px with the launcher process density. The upper bound
        // covers the ColorOS-like parity margin (~9 % of the width per side).
        const val WIDE_GRID_INSET_MIN = 0
        const val WIDE_GRID_INSET_MAX = 160
        private const val WIDE_GRID_INSET_DEFAULT = 0

        /** Free width per side that ColorOS leaves in the measured 10x6 tablet reference. */
        private const val PARITY_MARGIN_FRACTION = 0.09f
        private const val DEFAULT_ROW = 4
        private const val DEFAULT_COLUMN = 6

        private val KEY_DISABLE_FORCE_STOP = PreferenceKeys.DISABLE_FORCE_STOP.name
        private val KEY_FORCE_STOP_WHITE_LIST_ENABLE = PreferenceKeys.FORCE_STOP_WHITE_LIST_ENABLE.name
        private val KEY_FORCE_STOP_WHITE_LIST = PreferenceKeys.FORCE_STOP_WHITE_LIST.name
        private val KEY_ZUI_LAUNCHER_HOTSEAT = PreferenceKeys.ZUI_LAUNCHER_HOTSEAT.name
        private val KEY_LAUNCHER_FORCE_FREEFORM_ENTRY = PreferenceKeys.LAUNCHER_FORCE_FREEFORM_ENTRY.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_TRIGGER =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TRIGGER.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_ROUNDED =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_ROUNDED.name
        private val KEY_LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP =
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP.name
        private val KEY_ZUI_LAUNCHER_HOTSEAT_BACKUP = PreferenceKeys.ZUI_LAUNCHER_HOTSEAT_BACKUP.name
        private val KEY_CUSTOM_GRID_SIZE = PreferenceKeys.CUSTOM_GRID_SIZE.name
        private val KEY_CUSTOM_LAUNCHER_ROW = PreferenceKeys.CUSTOM_LAUNCHER_ROW.name
        private val KEY_CUSTOM_LAUNCHER_COLUMN = PreferenceKeys.CUSTOM_LAUNCHER_COLUMN.name
        private val KEY_CLEAN_GLOBAL_SEARCH = PreferenceKeys.CLEAN_GLOBAL_SEARCH.name
        private val KEY_REMOVE_HOT_WORD_IN_SEARCH_BOX = PreferenceKeys.REMOVE_SEARCH_RECOMMEND.name
        private val KEY_REMOVE_HOT_WORD_VIEW = PreferenceKeys.REMOVE_HOT_WORD_VIEW.name
        private val KEY_SHOW_RAM_INFO = PreferenceKeys.LAUNCHER_RECENT_TASK_MEMORY_VIEW.name
        private val KEY_BEAUTIFY_RAM_INFO = PreferenceKeys.BEAUTIFY_RAM_INFO.name
        private val KEY_DISABLE_DOCK_BAR = PreferenceKeys.DISABLE_DOCK_BAR.name
        private val KEY_DISABLE_DOCK_BACKGROUND = PreferenceKeys.DISABLE_DOCK_BACKGROUND.name
        private val KEY_DISABLE_DOCK_WARNING_CONFIRMED = PreferenceKeys.DISABLE_DOCK_WARNING_CONFIRMED.name
        private val KEY_LAUNCHER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_DRAWER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_HIDE_BLUE_POINT = PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT.name
        private val KEY_CLOUD_FOLDER_DISMISS = PreferenceKeys.DISMISS_CLOUD_FOLDER_CONFIRMATION.name
        private val KEY_DISABLE_RECENT_APP_DISPLAY = PreferenceKeys.DISABLE_RECENT_APPS_DISPLAY.name
        private val KEY_LAUNCHER_BATCH_UNINSTALL = PreferenceKeys.LAUNCHER_BATCH_UNINSTALL.name
        private val KEY_LAUNCHER_SHARE_APP_SHORTCUT = PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.name
        private val KEY_LAUNCHER_SHARE_APP_RENAME = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.name
        private val KEY_LAUNCHER_SHARE_APP_APKS = PreferenceKeys.LAUNCHER_SHARE_APP_APKS.name
        private val KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS =
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS.name
        private val KEY_LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT =
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT.name
        private val KEY_BIG_FOLDER_ALIGN = PreferenceKeys.LAUNCHER_BIG_FOLDER_ALIGN.name
        private val KEY_BIG_FOLDER_SQUARE_STYLE =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_SQUARE_STYLE.name
        private val KEY_BIG_FOLDER_STRIP_STYLE =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_STRIP_STYLE.name
        private val KEY_BIG_FOLDER_WIDE_STYLE =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_WIDE_STYLE.name
        private val KEY_BIG_FOLDER_EXTERNAL_TITLE =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE.name
        private val KEY_LAUNCHER_BIG_FOLDER_BLUR_GUARD =
            PreferenceKeys.LAUNCHER_BIG_FOLDER_BLUR_GUARD.name
        private val KEY_LAUNCHER_APP_ICON_UNMASK = PreferenceKeys.LAUNCHER_APP_ICON_UNMASK.name
        private val KEY_LAUNCHER_APP_ICON_UNMASK_DYNAMIC =
            PreferenceKeys.LAUNCHER_APP_ICON_UNMASK_DYNAMIC.name
        private val KEY_LAUNCHER_WIDE_GRID = PreferenceKeys.LAUNCHER_WIDE_GRID.name
        private val KEY_LAUNCHER_WIDE_GRID_SQUARE = PreferenceKeys.LAUNCHER_WIDE_GRID_SQUARE.name
        private val KEY_LAUNCHER_WIDE_GRID_SIDE_INSET = PreferenceKeys.LAUNCHER_WIDE_GRID_SIDE_INSET.name
        private val KEY_LAUNCHER_ICON_SCALE_OVERRIDE = PreferenceKeys.LAUNCHER_ICON_SCALE_OVERRIDE.name
        private val KEY_LAUNCHER_ICON_SCALE_VALUE = PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE.name
        private val KEY_LAUNCHER_ICON_PACK = PreferenceKeys.LAUNCHER_ICON_PACK.name
        private val KEY_LAUNCHER_ICON_PACK_PACKAGE = PreferenceKeys.LAUNCHER_ICON_PACK_PACKAGE.name
        private val KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM =
            PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name
        private val KEY_LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE =
            PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.name

        /** Intent action declared by ADW / CandyBar icon packs. */
        private const val ICON_PACK_ACTION = "org.adw.launcher.THEMES"

        // Icon scale slider bounds; the hook bypasses the launcher's 0.6~1.3 clamp,
        // so the UI range is the authoritative one.
        const val ICON_SCALE_MIN = 0.5f
        const val ICON_SCALE_MAX = 3.0f
        private const val ICON_SCALE_DEFAULT = 1.0f
    }
}

/** One installed third-party icon pack, as listed in the picker. */
data class IconPackInfo(val packageName: String, val label: String)
