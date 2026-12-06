package com.qimian233.ztool.data.launcher

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherGridSettingsUiState
import kotlin.math.roundToInt

class LauncherGridSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): LauncherGridSettingsUiState {
        return LauncherGridSettingsUiState(
            noLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_NO_LABEL_MODE, false),
            drawerNoLabelMode = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_DRAWER_NO_LABEL_MODE, false),
            hideBluePoint = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_HIDE_BLUE_POINT, false),
            customGridSize = prefsUtils.loadBooleanSetting(KEY_CUSTOM_GRID_SIZE, false),
            customGridRow = prefsUtils.loadIntegerSetting(KEY_CUSTOM_LAUNCHER_ROW, DEFAULT_ROW)
                .coerceIn(GRID_MIN, GRID_MAX),
            customGridColumn = prefsUtils.loadIntegerSetting(KEY_CUSTOM_LAUNCHER_COLUMN, DEFAULT_COLUMN)
                .coerceIn(GRID_MIN, GRID_MAX),
            wideGrid = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_WIDE_GRID, false),
            wideGridSquare = prefsUtils.loadBooleanSetting(KEY_LAUNCHER_WIDE_GRID_SQUARE, false),
            wideGridSideInset = prefsUtils.loadIntegerSetting(KEY_LAUNCHER_WIDE_GRID_SIDE_INSET, WIDE_GRID_INSET_DEFAULT)
                .coerceIn(WIDE_GRID_INSET_MIN, WIDE_GRID_INSET_MAX),
        )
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

    fun saveCustomGridSize(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_GRID_SIZE, enabled)
    }

    fun saveGridValues(row: Int, column: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LAUNCHER_ROW, row.coerceIn(GRID_MIN, GRID_MAX))
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LAUNCHER_COLUMN, column.coerceIn(GRID_MIN, GRID_MAX))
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

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    companion object {
        const val GRID_MIN = 3
        const val GRID_MAX = 10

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

        private val KEY_LAUNCHER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_DRAWER_NO_LABEL_MODE = PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE.name
        private val KEY_LAUNCHER_HIDE_BLUE_POINT = PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT.name
        private val KEY_CUSTOM_GRID_SIZE = PreferenceKeys.CUSTOM_GRID_SIZE.name
        private val KEY_CUSTOM_LAUNCHER_ROW = PreferenceKeys.CUSTOM_LAUNCHER_ROW.name
        private val KEY_CUSTOM_LAUNCHER_COLUMN = PreferenceKeys.CUSTOM_LAUNCHER_COLUMN.name
        private val KEY_LAUNCHER_WIDE_GRID = PreferenceKeys.LAUNCHER_WIDE_GRID.name
        private val KEY_LAUNCHER_WIDE_GRID_SQUARE = PreferenceKeys.LAUNCHER_WIDE_GRID_SQUARE.name
        private val KEY_LAUNCHER_WIDE_GRID_SIDE_INSET = PreferenceKeys.LAUNCHER_WIDE_GRID_SIDE_INSET.name
    }
}
