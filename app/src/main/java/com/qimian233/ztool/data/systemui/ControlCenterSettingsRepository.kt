package com.qimian233.ztool.data.systemui

import android.content.Context
import android.graphics.Color
import android.util.Log
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.modules.systemui.misc.CustomDateFormatter
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ControlCenterSettingsUiState
import java.util.Date

class ControlCenterSettingsRepository(
    private val context: Context
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): ControlCenterSettingsUiState {
        val loadedDateFormat = prefsUtils.loadStringSetting(
            KEY_DATE_FORMAT,
            context.getString(R.string.system_ui_default_date_format)
        )
        return ControlCenterSettingsUiState(
            customDate = prefsUtils.loadBooleanSetting(KEY_CUSTOM_DATE, false),
            dateFormat = loadedDateFormat,
            datePreview = buildDatePreview(loadedDateFormat),
            dateSample = formatDateSample(loadedDateFormat),
            textSize = prefsUtils.loadFloatSetting(KEY_TEXT_SIZE, 16.0f),
            textSizeEnabled = prefsUtils.loadBooleanSetting(KEY_TEXT_SIZE_ENABLED, false),
            letterSpacing = prefsUtils.loadFloatSetting(KEY_LETTER_SPACING, 0.1f),
            letterSpacingEnabled = prefsUtils.loadBooleanSetting(KEY_LETTER_SPACING_ENABLED, false),
            controlCenterTextColor = prefsUtils.loadIntegerSetting(KEY_TEXT_COLOR, 0xFFFFFFFF.toInt()),
            controlCenterTextColorEnabled = prefsUtils.loadBooleanSetting(KEY_TEXT_COLOR_ENABLED, false),
            textBold = prefsUtils.loadBooleanSetting(KEY_TEXT_BOLD, false),
            qsHeadUpRoundCorner = loadRoundCornerSwitch(KEY_HEAD_UP_ROUND_CORNER),
            qsTileRoundCorner = loadRoundCornerSwitch(KEY_TILE_ROUND_CORNER),
            qsTileRoundCornerRadius = prefsUtils.loadIntegerSetting(KEY_TILE_QS_ROUND_CORNER_RADIUS, 96),
            qsHeadUpRoundCornerRadius = prefsUtils.loadIntegerSetting(KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS, 32),
            sliderRoundCorner = loadRoundCornerSwitch(KEY_SLIDER_ROUND_CORNER),
            sliderRoundCornerRadius = loadSliderRoundCornerRadius(),
            notificationCenterBlurEnabled = prefsUtils.loadBooleanSetting(KEY_NOTIFICATION_CENTER_BLUR_ENABLED, false),
            notificationCenterBlurPercent = prefsUtils.loadIntegerSetting(
                KEY_NOTIFICATION_CENTER_BLUR_PERCENT,
                DEFAULT_NOTIFICATION_CENTER_BLUR_PERCENT
            ).coerceIn(NOTIFICATION_CENTER_BLUR_MIN_PERCENT, NOTIFICATION_CENTER_BLUR_MAX_PERCENT),
            brightnessSliderPercentageEnabled = prefsUtils.loadBooleanSetting(KEY_BRIGHTNESS_SLIDER_PERCENTAGE, false),
            volumeSliderPercentageEnabled = prefsUtils.loadBooleanSetting(KEY_VOLUME_SLIDER_PERCENTAGE, false),
            volumeSliderFidelityEnabled = prefsUtils.loadBooleanSetting(KEY_VOLUME_SLIDER_FIDELITY, false),
            volumeDetailPanelEnabled = prefsUtils.loadBooleanSetting(KEY_VOLUME_DETAIL_PANEL, false),
            hideDetailIndicatorEnabled = prefsUtils.loadBooleanSetting(KEY_HIDE_DETAIL_INDICATOR, false),
            expandQsPanelPortrait = prefsUtils.loadBooleanSetting(KEY_EXPAND_QS_PANEL_PORTRAIT, false),
            qsPanelWidthPercent = prefsUtils.loadIntegerSetting(
                KEY_QS_PANEL_WIDTH_PERCENT,
                ControlCenterPortraitSettingsRepository.DEFAULT_QS_PANEL_WIDTH_PERCENT
            ),
            qsTileColumns = prefsUtils.loadIntegerSetting(
                KEY_QS_TILE_COLUMNS,
                ControlCenterPortraitSettingsRepository.DEFAULT_QS_TILE_COLUMNS
            ),
            portraitSplitShade = prefsUtils.loadBooleanSetting(KEY_PORTRAIT_SPLIT_SHADE, false),
            portraitSplitShadeCustomColumns = prefsUtils.loadBooleanSetting(
                KEY_PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS,
                false
            ),
            portraitSplitShadeTileColumns = prefsUtils.loadIntegerSetting(
                KEY_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
                ControlCenterPortraitSettingsRepository.DEFAULT_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS
            ).coerceIn(
                ControlCenterPortraitSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN,
                ControlCenterPortraitSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX
            ),
            customizeSliderStyle = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, false),
            sliderStyleIsVertical = prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_VALUE, false),
            swapSlidersPosition = prefsUtils.loadBooleanSetting(KEY_SWAP_SLIDERS_POSITION, false),
            sliderStyleForcedByQsPanel = prefsUtils.loadBooleanSetting(KEY_EXPAND_QS_PANEL_PORTRAIT, false) &&
                prefsUtils.loadBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, false)
        )
    }

    fun getDefaultDateFormat(): String {
        return context.getString(R.string.system_ui_default_date_format)
    }

    fun buildDatePreview(format: String): String {
        return if (format.isEmpty()) {
            context.getString(R.string.system_ui_preview_default)
        } else {
            try {
                context.getString(
                    R.string.system_ui_preview_display,
                    CustomDateFormatter.format(format, Date(), context.resources)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error formatting date: $format", e)
                context.getString(R.string.system_ui_preview_invalid) +
                    "\n" +
                    context.getString(R.string.common_error_prefix) +
                    e.message
            }
        }
    }

    /** Formats [format] against the current time; an invalid pattern falls back to the raw text. */
    fun formatDateSample(format: String): String =
        runCatching { CustomDateFormatter.format(format, Date(), context.resources) }.getOrDefault(format)

    fun saveCustomDate(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_DATE, enabled)
    }

    fun saveDateFormat(format: String) {
        prefsUtils.saveStringSetting(KEY_DATE_FORMAT, format)
    }

    fun saveTextSizeEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_TEXT_SIZE_ENABLED, enabled)
    }

    fun saveTextSize(value: Float) {
        prefsUtils.saveFloatSetting(KEY_TEXT_SIZE, value)
    }

    fun saveLetterSpacingEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_LETTER_SPACING_ENABLED, enabled)
    }

    fun saveLetterSpacing(value: Float) {
        prefsUtils.saveFloatSetting(KEY_LETTER_SPACING, value)
    }

    fun saveTextColorEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_TEXT_COLOR_ENABLED, enabled)
    }

    fun saveTextColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_TEXT_COLOR, color)
    }

    fun saveTextBold(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_TEXT_BOLD, enabled)
    }

    fun saveNotificationCenterBlurEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NOTIFICATION_CENTER_BLUR_ENABLED, enabled)
    }

    fun saveNotificationCenterBlurPercent(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_NOTIFICATION_CENTER_BLUR_PERCENT,
            value.coerceIn(NOTIFICATION_CENTER_BLUR_MIN_PERCENT, NOTIFICATION_CENTER_BLUR_MAX_PERCENT)
        )
    }

    fun saveVolumeSliderPercentageEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_VOLUME_SLIDER_PERCENTAGE, enabled)
    }

    fun saveVolumeSliderFidelityEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_VOLUME_SLIDER_FIDELITY, enabled)
    }

    fun saveVolumeDetailPanelEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_VOLUME_DETAIL_PANEL, enabled)
    }

    fun saveBrightnessSliderPercentageEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_BRIGHTNESS_SLIDER_PERCENTAGE, enabled)
    }

    fun saveCustomizeSliderStyle(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE, enabled)
    }

    fun saveSliderStyleValue(isVertical: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CUSTOMIZE_SLIDER_STYLE_VALUE, isVertical)
    }

    fun saveSwapSlidersPosition(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SWAP_SLIDERS_POSITION, enabled)
    }

    fun saveSliderRoundCorner(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_SLIDER_ROUND_CORNER, enabled)
    }

    fun saveSliderRoundCornerRadius(value: Int) {
        prefsUtils.saveIntegerSetting(
            KEY_SLIDER_ROUND_CORNER_RADIUS,
            value.coerceIn(SLIDER_ROUND_CORNER_MIN_RADIUS, SLIDER_ROUND_CORNER_MAX_RADIUS)
        )
    }

    private fun loadRoundCornerSwitch(key: String): Boolean {
        return if (prefsUtils.containsSetting(key)) {
            prefsUtils.loadBooleanSetting(key, false)
        } else {
            prefsUtils.loadBooleanSetting(KEY_QS_ROUND_CORNER, false)
        }
    }

    private fun loadSliderRoundCornerRadius(): Int {
        return when {
            prefsUtils.containsSetting(KEY_SLIDER_ROUND_CORNER_RADIUS) ->
                prefsUtils.loadIntegerSetting(
                    KEY_SLIDER_ROUND_CORNER_RADIUS,
                    DEFAULT_SLIDER_ROUND_CORNER_RADIUS
                )
            prefsUtils.loadBooleanSetting(KEY_QS_ROUND_CORNER, false) ->
                prefsUtils.loadIntegerSetting(
                    KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS,
                    PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default
                )
            else -> DEFAULT_SLIDER_ROUND_CORNER_RADIUS
        }.coerceIn(SLIDER_ROUND_CORNER_MIN_RADIUS, SLIDER_ROUND_CORNER_MAX_RADIUS)
    }

    fun forceStopScope(): ShellActionResult {
        val scopes = listOf(ScopeKeys.SYSTEM_UI)
        return when (val result = ScopeUtils.restartScope(scopes)) {
            is ScopeUtils.RestartResult.Success -> ShellActionResult(success = true, error = "", exitCode = 0)
            is ScopeUtils.RestartResult.PartialSuccess -> ShellActionResult(
                success = false,
                error = "Partial failure: ${result.failed.joinToString()}",
                exitCode = -1
            )
            is ScopeUtils.RestartResult.Failure -> ShellActionResult(
                success = false,
                error = result.message,
                exitCode = -1
            )
        }
    }

    companion object {
        private const val TAG = "ControlCenterSettingsRepository"
        const val NOTIFICATION_CENTER_BLUR_MIN_PERCENT = 0
        const val NOTIFICATION_CENTER_BLUR_MAX_PERCENT = 100
        const val DEFAULT_NOTIFICATION_CENTER_BLUR_PERCENT = 0
        const val SLIDER_ROUND_CORNER_MIN_RADIUS = 0
        const val SLIDER_ROUND_CORNER_MAX_RADIUS = 96
        val DEFAULT_SLIDER_ROUND_CORNER_RADIUS = PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.default
        val DEFAULT_CONTROL_CENTER_DATE_COLOR: Int = Color.argb(0xff, 0xff, 0xff, 0xff)

        private val KEY_CUSTOM_DATE = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE.name
        private val KEY_DATE_FORMAT = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_FORMAT.name
        private val KEY_TEXT_SIZE = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE.name
        private val KEY_TEXT_SIZE_ENABLED = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED.name
        private val KEY_LETTER_SPACING = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING.name
        private val KEY_LETTER_SPACING_ENABLED = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED.name
        private val KEY_TEXT_COLOR = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR.name
        private val KEY_TEXT_COLOR_ENABLED = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED.name
        private val KEY_TEXT_BOLD = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD.name
        private val KEY_QS_ROUND_CORNER = PreferenceKeys.QS_ROUND_CORNER.name
        private val KEY_HEAD_UP_ROUND_CORNER = PreferenceKeys.HEAD_UP_ROUND_CORNER.name
        private val KEY_TILE_ROUND_CORNER = PreferenceKeys.TILE_ROUND_CORNER.name
        private val KEY_HEAD_UP_QS_ROUND_CORNER_RADIUS = PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.name
        private val KEY_TILE_QS_ROUND_CORNER_RADIUS = PreferenceKeys.TILE_ROUND_CORNER_RADIUS.name
        private val KEY_SLIDER_ROUND_CORNER = PreferenceKeys.SLIDER_ROUND_CORNER.name
        private val KEY_SLIDER_ROUND_CORNER_RADIUS = PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.name
        private val KEY_NOTIFICATION_CENTER_BLUR_ENABLED = PreferenceKeys.NOTIFICATION_CENTER_BLUR.name
        private val KEY_NOTIFICATION_CENTER_BLUR_PERCENT = PreferenceKeys.NOTIFICATION_CENTER_BLUR_PERCENT.name
        private val KEY_VOLUME_SLIDER_PERCENTAGE = PreferenceKeys.VOLUME_SLIDER_PERCENTAGE.name
        private val KEY_VOLUME_SLIDER_FIDELITY = PreferenceKeys.VOLUME_SLIDER_FIDELITY.name
        private val KEY_BRIGHTNESS_SLIDER_PERCENTAGE = PreferenceKeys.BRIGHTNESS_SLIDER_PERCENTAGE.name
        private val KEY_VOLUME_DETAIL_PANEL = PreferenceKeys.VOLUME_DETAIL_PANEL.name
        private val KEY_HIDE_DETAIL_INDICATOR = PreferenceKeys.HIDE_DETAIL_INDICATOR.name
        private val KEY_EXPAND_QS_PANEL_PORTRAIT = PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.name
        private val KEY_QS_PANEL_WIDTH_PERCENT = PreferenceKeys.QS_PANEL_WIDTH_PERCENT.name
        private val KEY_QS_TILE_COLUMNS = PreferenceKeys.QS_TILE_COLUMNS.name
        private val KEY_PORTRAIT_SPLIT_SHADE = PreferenceKeys.PORTRAIT_SPLIT_SHADE.name
        private val KEY_PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS =
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.name
        private val KEY_PORTRAIT_SPLIT_SHADE_TILE_COLUMNS =
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE = PreferenceKeys.CUSTOMIZE_SLIDER_STYLE.name
        private val KEY_CUSTOMIZE_SLIDER_STYLE_VALUE = PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE.name
        private val KEY_SWAP_SLIDERS_POSITION = PreferenceKeys.SWAP_SLIDERS_POSITION.name
    }
}
