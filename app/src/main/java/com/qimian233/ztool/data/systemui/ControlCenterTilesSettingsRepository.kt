package com.qimian233.ztool.data.systemui

import android.content.Context
import android.graphics.Color
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ControlCenterTilesSettingsUiState
import com.qimian233.ztool.viewmodel.HeadUpTileColorUiState

class ControlCenterTilesSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): ControlCenterTilesSettingsUiState {
        return ControlCenterTilesSettingsUiState(
            qsHeadUpRoundCorner = loadRoundCornerSwitch(KEY_HEAD_UP_ROUND_CORNER),
            qsTileRoundCorner = loadRoundCornerSwitch(KEY_TILE_ROUND_CORNER),
            qsTileRoundCornerRadius = prefsUtils.loadIntegerSetting(KEY_TILE_QS_ROUND_CORNER_RADIUS, 96),
            qsHeadUpRoundCornerRadius = prefsUtils.loadIntegerSetting(KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS, 32),
            customQsColor = prefsUtils.loadBooleanSetting(KEY_CUSTOM_QS_COLOR, false),
            customLabelColor = prefsUtils.loadBooleanSetting(KEY_CUSTOM_LABEL_COLOR, false),
            customSecondLabelColor = prefsUtils.loadBooleanSetting(KEY_CUSTOM_SECOND_LABEL_COLOR, false),
            noTileLabels = prefsUtils.loadBooleanSetting(KEY_NO_TILE_LABELS, false),
            mediaOutputDialogCenter = prefsUtils.loadBooleanSetting(KEY_MEDIA_OUTPUT_DIALOG_CENTER, false),
            mediaOutputDialogColor = prefsUtils.loadBooleanSetting(KEY_MEDIA_OUTPUT_DIALOG_COLOR, true),
            customQsActiveColor = prefsUtils.loadIntegerSetting(KEY_CUSTOM_QS_ACTIVE_COLOR_VAL, DEFAULT_QS_ACTIVE_COLOR),
            customLabelActiveColor = prefsUtils.loadIntegerSetting(
                KEY_CUSTOM_LABEL_ACTIVE_COLOR_VAL,
                DEFAULT_LABEL_ACTIVE_COLOR
            ),
            customSecondLabelActiveColor = prefsUtils.loadIntegerSetting(
                KEY_CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL,
                DEFAULT_SECOND_LABEL_ACTIVE_COLOR
            ),
            headUpTile1Color = loadHeadUpTileColor(1),
            headUpTile2Color = loadHeadUpTileColor(2),
            customQsColorGeneralSwitch = prefsUtils.loadBooleanSetting(KEY_CUSTOM_QS_COLOR_GENERAL_SWITCH, false),
            controlCenterLongPressEnabled = prefsUtils.loadBooleanSetting(KEY_CONTROL_CENTER_LONG_PRESS, false),
            hideDetailIndicatorEnabled = prefsUtils.loadBooleanSetting(KEY_HIDE_DETAIL_INDICATOR, false),
            hideSmallTileDetailIndicatorEnabled = prefsUtils.load(PreferenceKeys.HIDE_SMALL_TILE_DETAIL_INDICATOR),
            smallTileLongPressDetailEnabled = prefsUtils.load(PreferenceKeys.SMALL_TILE_LONG_PRESS_DETAIL),
            customHeadUpTiles = prefsUtils.loadBooleanSetting(KEY_CUSTOM_HEAD_UP_TILES, false),
            headUpTileSlot1 = prefsUtils.loadStringSetting(KEY_HEAD_UP_TILE_SLOT_1, ""),
            headUpTileSlot2 = prefsUtils.loadStringSetting(KEY_HEAD_UP_TILE_SLOT_2, "")
        )
    }

    fun saveQsHeadUpRoundCorner(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_HEAD_UP_ROUND_CORNER, enabled)
    }

    fun saveQsTileRoundCorner(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_TILE_ROUND_CORNER, enabled)
    }

    fun saveQsHeadUpRoundCornerRadius(value: Int) {
        if (!prefsUtils.containsSetting(KEY_SLIDER_ROUND_CORNER_RADIUS) &&
            prefsUtils.loadBooleanSetting(KEY_QS_ROUND_CORNER, false)
        ) {
            val legacySliderRadius = prefsUtils.loadIntegerSetting(
                KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS,
                PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default
            )
            prefsUtils.saveIntegerSetting(
                KEY_SLIDER_ROUND_CORNER_RADIUS,
                legacySliderRadius.coerceIn(ROUND_CORNER_MIN_RADIUS, ROUND_CORNER_MAX_RADIUS)
            )
        }
        prefsUtils.saveIntegerSetting(
            KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS,
            value.coerceIn(ROUND_CORNER_MIN_RADIUS, ROUND_CORNER_MAX_RADIUS)
        )
    }

    fun saveQsTileRoundCornerRadius(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_TILE_QS_ROUND_CORNER_RADIUS,
            value.coerceIn(ROUND_CORNER_MIN_RADIUS, ROUND_CORNER_MAX_RADIUS)
        )
    }

    private fun loadRoundCornerSwitch(key: String): Boolean {
        return if (prefsUtils.containsSetting(key)) {
            prefsUtils.loadBooleanSetting(key, false)
        } else {
            prefsUtils.loadBooleanSetting(KEY_QS_ROUND_CORNER, false)
        }
    }

    fun saveCustomQsColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_QS_COLOR, enabled)
    }

    fun saveCustomLabelColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_LABEL_COLOR, enabled)
    }

    fun saveCustomSecondLabelColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_SECOND_LABEL_COLOR, enabled)
    }

    fun saveNoTileLabels(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NO_TILE_LABELS, enabled)
    }

    fun saveMediaOutputDialogCenter(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_MEDIA_OUTPUT_DIALOG_CENTER, enabled)
    }

    fun saveMediaOutputDialogColor(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_MEDIA_OUTPUT_DIALOG_COLOR, enabled)
    }

    fun saveCustomQsActiveColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_QS_ACTIVE_COLOR_VAL, color)
    }

    fun saveCustomLabelActiveColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LABEL_ACTIVE_COLOR_VAL, color)
    }

    fun saveCustomSecondLabelActiveColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL, color)
    }

    fun saveCustomQsColorSwitch(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_QS_COLOR_GENERAL_SWITCH, enabled)
    }

    fun saveHeadUpTileColorEnabled(slot: Int, enabled: Boolean) {
        prefsUtils.saveBooleanSetting(keysForSlot(slot).enabled, enabled)
    }

    fun saveHeadUpTileBgColorEnabled(slot: Int, enabled: Boolean) {
        prefsUtils.saveBooleanSetting(keysForSlot(slot).bgEnabled, enabled)
    }

    fun saveHeadUpTileBgColor(slot: Int, color: Int) {
        prefsUtils.saveIntegerSetting(keysForSlot(slot).bgColor, color)
    }

    fun saveHeadUpTileLabelColorEnabled(slot: Int, enabled: Boolean) {
        prefsUtils.saveBooleanSetting(keysForSlot(slot).labelEnabled, enabled)
    }

    fun saveHeadUpTileLabelColor(slot: Int, color: Int) {
        prefsUtils.saveIntegerSetting(keysForSlot(slot).labelColor, color)
    }

    fun saveHeadUpTileSecondLabelColorEnabled(slot: Int, enabled: Boolean) {
        prefsUtils.saveBooleanSetting(keysForSlot(slot).secondLabelEnabled, enabled)
    }

    fun saveHeadUpTileSecondLabelColor(slot: Int, color: Int) {
        prefsUtils.saveIntegerSetting(keysForSlot(slot).secondLabelColor, color)
    }

    fun saveControlCenterLongPressEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CONTROL_CENTER_LONG_PRESS, enabled)
    }

    fun saveHideDetailIndicatorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_HIDE_DETAIL_INDICATOR, enabled)
    }

    fun saveHideSmallTileDetailIndicatorEnabled(enabled: Boolean) {
        prefsUtils.save(PreferenceKeys.HIDE_SMALL_TILE_DETAIL_INDICATOR, enabled)
    }

    fun saveSmallTileLongPressDetailEnabled(enabled: Boolean) {
        prefsUtils.save(PreferenceKeys.SMALL_TILE_LONG_PRESS_DETAIL, enabled)
    }

    fun saveCustomHeadUpTiles(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_HEAD_UP_TILES, enabled)
    }

    fun saveHeadUpTileSlot(slot: Int, spec: String) {
        val key = if (slot == 1) KEY_HEAD_UP_TILE_SLOT_1 else KEY_HEAD_UP_TILE_SLOT_2
        prefsUtils.saveStringSetting(key, spec)
    }

    fun loadAvailableHeadUpTiles(): List<HeadUpTileOption> =
        HeadUpTileCatalog.loadAvailableSystemTiles(context)

    fun resolveHeadUpTileLabel(spec: String, options: List<HeadUpTileOption>): String =
        HeadUpTileCatalog.resolveDisplayLabel(context, spec, options)

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    private fun loadHeadUpTileColor(slot: Int): HeadUpTileColorUiState {
        val keys = keysForSlot(slot)
        return HeadUpTileColorUiState(
            enabled = prefsUtils.loadBooleanSetting(keys.enabled, false),
            bgEnabled = prefsUtils.loadBooleanSetting(keys.bgEnabled, false),
            bgColor = prefsUtils.loadIntegerSetting(keys.bgColor, DEFAULT_QS_ACTIVE_COLOR),
            labelEnabled = prefsUtils.loadBooleanSetting(keys.labelEnabled, false),
            labelColor = prefsUtils.loadIntegerSetting(keys.labelColor, DEFAULT_LABEL_ACTIVE_COLOR),
            secondLabelEnabled = prefsUtils.loadBooleanSetting(keys.secondLabelEnabled, false),
            secondLabelColor = prefsUtils.loadIntegerSetting(
                keys.secondLabelColor,
                DEFAULT_SECOND_LABEL_ACTIVE_COLOR
            )
        )
    }

    private fun keysForSlot(slot: Int): HeadUpColorKeys =
        if (slot == 1) HEAD_UP_SLOT_1_KEYS else HEAD_UP_SLOT_2_KEYS

    private data class HeadUpColorKeys(
        val enabled: String,
        val bgEnabled: String,
        val bgColor: String,
        val labelEnabled: String,
        val labelColor: String,
        val secondLabelEnabled: String,
        val secondLabelColor: String
    )

    companion object {
        const val ROUND_CORNER_MIN_RADIUS = 0
        const val ROUND_CORNER_MAX_RADIUS = 96

        val DEFAULT_QS_ACTIVE_COLOR: Int = Color.argb(0xbf, 0xad, 0xd8, 0xe6)
        val DEFAULT_LABEL_ACTIVE_COLOR: Int = Color.argb(0xff, 0xff, 0xff, 0xff)
        val DEFAULT_SECOND_LABEL_ACTIVE_COLOR: Int = Color.argb(0xbf, 0xff, 0xff, 0xff)

        private val KEY_QS_ROUND_CORNER = PreferenceKeys.QS_ROUND_CORNER.name
        private val KEY_HEAD_UP_ROUND_CORNER = PreferenceKeys.HEAD_UP_ROUND_CORNER.name
        private val KEY_TILE_ROUND_CORNER = PreferenceKeys.TILE_ROUND_CORNER.name
        private val KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS = PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.name
        private val KEY_TILE_QS_ROUND_CORNER_RADIUS = PreferenceKeys.TILE_ROUND_CORNER_RADIUS.name
        private val KEY_SLIDER_ROUND_CORNER_RADIUS = PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.name
        private val KEY_CUSTOM_QS_COLOR = PreferenceKeys.CUSTOM_QS_COLOR.name
        private val KEY_CUSTOM_LABEL_COLOR = PreferenceKeys.CUSTOM_LABEL_COLOR.name
        private val KEY_CUSTOM_SECOND_LABEL_COLOR = PreferenceKeys.CUSTOM_SECOND_LABEL_COLOR.name
        private val KEY_NO_TILE_LABELS = PreferenceKeys.CONTROL_CENTER_NO_TILE_LABELS.name
        private val KEY_MEDIA_OUTPUT_DIALOG_CENTER = PreferenceKeys.MEDIA_OUTPUT_DIALOG_CENTER.name
        private val KEY_MEDIA_OUTPUT_DIALOG_COLOR = PreferenceKeys.MEDIA_OUTPUT_DIALOG_COLOR.name
        private val KEY_CUSTOM_QS_ACTIVE_COLOR_VAL = PreferenceKeys.CUSTOM_QS_ACTIVE_COLOR_VAL.name
        private val KEY_CUSTOM_LABEL_ACTIVE_COLOR_VAL = PreferenceKeys.CUSTOM_LABEL_ACTIVE_COLOR_VAL.name
        private val KEY_CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL =
            PreferenceKeys.CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_COLOR = PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_BG_COLOR = PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_COLOR = PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_BG_COLOR = PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR.name
        private val KEY_CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL =
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL.name

        private val HEAD_UP_SLOT_1_KEYS = HeadUpColorKeys(
            enabled = KEY_CUSTOM_HEAD_UP_TILE_1_COLOR,
            bgEnabled = KEY_CUSTOM_HEAD_UP_TILE_1_BG_COLOR,
            bgColor = KEY_CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL,
            labelEnabled = KEY_CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR,
            labelColor = KEY_CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL,
            secondLabelEnabled = KEY_CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR,
            secondLabelColor = KEY_CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL
        )
        private val HEAD_UP_SLOT_2_KEYS = HeadUpColorKeys(
            enabled = KEY_CUSTOM_HEAD_UP_TILE_2_COLOR,
            bgEnabled = KEY_CUSTOM_HEAD_UP_TILE_2_BG_COLOR,
            bgColor = KEY_CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL,
            labelEnabled = KEY_CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR,
            labelColor = KEY_CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL,
            secondLabelEnabled = KEY_CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR,
            secondLabelColor = KEY_CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL
        )

        private val KEY_CUSTOM_QS_COLOR_GENERAL_SWITCH = PreferenceKeys.QS_COLOR.name
        private val KEY_CONTROL_CENTER_LONG_PRESS = PreferenceKeys.CONTROL_CENTER_LONG_PRESS.name
        private val KEY_HIDE_DETAIL_INDICATOR = PreferenceKeys.HIDE_DETAIL_INDICATOR.name
        private val KEY_CUSTOM_HEAD_UP_TILES = PreferenceKeys.CUSTOM_HEAD_UP_TILES.name
        private val KEY_HEAD_UP_TILE_SLOT_1 = PreferenceKeys.HEAD_UP_TILE_SLOT_1.name
        private val KEY_HEAD_UP_TILE_SLOT_2 = PreferenceKeys.HEAD_UP_TILE_SLOT_2.name
    }
}
