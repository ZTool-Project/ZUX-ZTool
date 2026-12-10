package com.qimian233.ztool.data.systemui

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ControlCenterPortraitSettingsUiState

class ControlCenterPortraitSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): ControlCenterPortraitSettingsUiState {
        return ControlCenterPortraitSettingsUiState(
            expandQsPanelPortrait = prefsUtils.loadBooleanSetting(KEY_EXPAND_QS_PANEL_PORTRAIT, false),
            qsPanelWidthPercent = prefsUtils.loadIntegerSetting(
                KEY_QS_PANEL_WIDTH_PERCENT,
                DEFAULT_QS_PANEL_WIDTH_PERCENT
            ).coerceIn(QS_PANEL_WIDTH_MIN, QS_PANEL_WIDTH_MAX),
            qsTileColumns = prefsUtils.loadIntegerSetting(
                KEY_QS_TILE_COLUMNS,
                DEFAULT_QS_TILE_COLUMNS
            ).coerceIn(QS_TILE_COLUMNS_MIN, QS_TILE_COLUMNS_MAX),
            portraitSplitShade = prefsUtils.loadBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE, false),
            portraitSplitShadeCustomColumns = prefsUtils.loadBooleanSetting(
                KEY_PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS,
                false
            ),
            portraitSplitShadeTileColumns = prefsUtils.loadIntegerSetting(
                KEY_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
                DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS
            ).coerceIn(PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN, PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX),
            splitShadeAlignNotifications = prefsUtils.loadBooleanSetting(
                KEY_SPLIT_SHADE_ALIGN_NOTIFICATIONS,
                false
            )
        )
    }

    fun saveExpandQsPanelPortrait(enabled: Boolean) {
        if (enabled && prefsUtils.loadBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE, false)) {
            prefsUtils.saveBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE, false)
        }
        if (enabled) {
            val currentStyle = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, false)
            val currentValue = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_VALUE, false)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS, currentStyle)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE, currentValue)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, true)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_VALUE, false)
        } else {
            val previousStyle = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS, false)
            val previousValue = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE, false)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, previousStyle)
            prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_VALUE, previousValue)
        }
        prefsUtils.saveBooleanSetting(KEY_EXPAND_QS_PANEL_PORTRAIT, enabled)
    }

    fun saveQsPanelWidthPercent(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_QS_PANEL_WIDTH_PERCENT,
            value.coerceIn(QS_PANEL_WIDTH_MIN, QS_PANEL_WIDTH_MAX)
        )
    }

    fun saveQsTileColumns(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_QS_TILE_COLUMNS,
            value.coerceIn(QS_TILE_COLUMNS_MIN, QS_TILE_COLUMNS_MAX)
        )
    }

    fun savePortraitSplitShade(enabled: Boolean) {
        if (enabled && prefsUtils.loadBooleanSetting(KEY_EXPAND_QS_PANEL_PORTRAIT, false)) {
            saveExpandQsPanelPortrait(false)
        }
        prefsUtils.saveBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE, enabled)
    }

    fun savePortraitSplitShadeCustomColumns(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS, enabled)
    }

    fun savePortraitSplitShadeTileColumns(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
            value.coerceIn(
                PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN,
                PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX
            )
        )
    }

    fun saveSplitShadeAlignNotifications(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SPLIT_SHADE_ALIGN_NOTIFICATIONS, enabled)
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    companion object {
        const val QS_PANEL_WIDTH_MIN = 0
        const val QS_PANEL_WIDTH_MAX = 100
        const val DEFAULT_QS_PANEL_WIDTH_PERCENT = 80
        const val QS_TILE_COLUMNS_MIN = 0
        const val QS_TILE_COLUMNS_MAX = 10
        const val DEFAULT_QS_TILE_COLUMNS = 7
        const val PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN = 2
        const val PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX = 8
        const val DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS = 4

        private val KEY_EXPAND_QS_PANEL_PORTRAIT = PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.name
        private val KEY_QS_PANEL_WIDTH_PERCENT = PreferenceKeys.QS_PANEL_WIDTH_PERCENT.name
        private val KEY_QS_TILE_COLUMNS = PreferenceKeys.QS_TILE_COLUMNS.name
        private val KEY_PORTRAIT_SPLIT_SHADE = PreferenceKeys.PORTRAIT_SPLIT_SHADE.name
        private val KEY_PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS =
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.name
        private val KEY_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS =
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.name
        private val KEY_SPLIT_SHADE_ALIGN_NOTIFICATIONS =
            PreferenceKeys.SPLIT_SHADE_ALIGN_NOTIFICATIONS.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE = PreferenceKeys.CUSTOMIZE_SLIDER_STYLE.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE_VALUE =
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS =
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE =
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE.name
    }
}
