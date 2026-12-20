@file:Suppress("PackageName")

package com.qimian233.ztool.screens.systemui.controlcenter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.ControlCenterSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.QuickHelpExample
import com.qimian233.ztool.ui.components.QuickHelpItem
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolFormatStyleEditor
import com.qimian233.ztool.ui.components.ZToolFormatStyleToggle
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolQuickHelpDialog
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.customFormatStyleDetailItems
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.ControlCenterSettingsUiState
import com.qimian233.ztool.viewmodel.ControlCenterSettingsViewModel
import kotlin.math.roundToInt
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object ControlCenterCatalog : ScreenCatalog(
    route = HiddenRoute.SYSTEM_UI_CONTROL_CENTER,
    groupTitleRes = R.string.system_ui_app_name,
    groupSuffixRes = R.string.system_ui_control_center_title_suffix,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val NOTIFICATION_BLUR = prefRow(
        pref = PreferenceKeys.NOTIFICATION_CENTER_BLUR,
        titleRes = R.string.system_ui_control_center_notification_center_blur_title
    )
    val NOTIFICATION_BLUR_STRENGTH = prefRow(
        pref = PreferenceKeys.NOTIFICATION_CENTER_BLUR_PERCENT,
        titleRes = R.string.system_ui_control_center_notification_center_blur_strength_title,
        parent = NOTIFICATION_BLUR
    )
    val HUB_TILES = row(
        id = "control_center_hub_tiles",
        titleRes = R.string.system_ui_control_center_tiles,
        summaryRes = R.string.system_ui_control_center_tiles_entry_summary
    )
    val HUB_PORTRAIT = row(
        id = "control_center_hub_portrait",
        titleRes = R.string.system_ui_control_center_portrait_page_title,
        summaryRes = R.string.system_ui_control_center_portrait_entry_summary
    )
    val BRIGHTNESS_SLIDER_PERCENTAGE = prefRow(
        pref = PreferenceKeys.BRIGHTNESS_SLIDER_PERCENTAGE,
        titleRes = R.string.system_ui_control_center_show_brightness_slider_percentage
    )
    val VOLUME_SLIDER_PERCENTAGE = prefRow(
        pref = PreferenceKeys.VOLUME_SLIDER_PERCENTAGE,
        titleRes = R.string.system_ui_control_center_show_volume_slider_percentage
    )
    val VOLUME_SLIDER_FIDELITY = prefRow(
        pref = PreferenceKeys.VOLUME_SLIDER_FIDELITY,
        titleRes = R.string.system_ui_volume_slider_fidelity_title,
        summaryRes = R.string.system_ui_volume_slider_fidelity_summary
    )
    val VOLUME_DETAIL_PANEL = prefRow(
        pref = PreferenceKeys.VOLUME_DETAIL_PANEL,
        titleRes = R.string.system_ui_volume_detail_panel_title
    )
    val CUSTOMIZE_SLIDER_STYLE = prefRow(
        pref = PreferenceKeys.CUSTOMIZE_SLIDER_STYLE,
        titleRes = R.string.system_ui_control_center_customize_slider_style_title
    )
    val SLIDER_STYLE_DIRECTION = prefRow(
        pref = PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE,
        titleRes = R.string.system_ui_control_center_slider_style_direction_title,
        parent = CUSTOMIZE_SLIDER_STYLE
    )
    val SWAP_SLIDERS = prefRow(
        pref = PreferenceKeys.SWAP_SLIDERS_POSITION,
        titleRes = R.string.system_ui_control_center_swap_sliders_title,
        summaryRes = R.string.system_ui_control_center_swap_sliders_summary
    )
    val CUSTOM_SLIDER_RADIUS = prefRow(
        pref = PreferenceKeys.SLIDER_ROUND_CORNER,
        titleRes = R.string.system_ui_control_center_custom_slider_radius_title,
        summaryRes = R.string.system_ui_control_center_custom_control_center_tile_radius_summary
    )
    val SLIDER_CORNER_RADIUS = prefRow(
        pref = PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS,
        titleRes = R.string.system_ui_control_center_slider_corner_radius_title,
        parent = CUSTOM_SLIDER_RADIUS
    )
    val CUSTOM_SLIDER_COLOR = prefRow(
        pref = PreferenceKeys.SLIDER_COLOR,
        titleRes = R.string.system_ui_control_center_custom_slider_color_title,
        summaryRes = R.string.system_ui_control_center_custom_slider_color_summary
    )
    val SLIDER_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SLIDER_COLOR_VALUE,
        titleRes = R.string.system_ui_control_center_slider_color_title,
        parent = CUSTOM_SLIDER_COLOR
    )
    val CUSTOM_DATE_SETTING = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE,
        titleRes = R.string.system_ui_control_center_custom_date_setting_title
    )
    val CUSTOM_CLOCK_TEXT_SIZE = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED,
        titleRes = R.string.system_ui_control_center_custom_clock_text_size_title,
        parent = CUSTOM_DATE_SETTING
    )
    val CUSTOM_CLOCK_LETTER_SPACING = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED,
        titleRes = R.string.system_ui_control_center_custom_clock_letter_spacing_title,
        parent = CUSTOM_DATE_SETTING
    )
    val CUSTOM_CLOCK_TEXT_COLOR = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED,
        titleRes = R.string.system_ui_control_center_custom_clock_text_color_title,
        parent = CUSTOM_DATE_SETTING
    )
    val CUSTOM_CLOCK_TEXT_BOLD = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD,
        titleRes = R.string.system_ui_control_center_custom_clock_text_bold_title,
        parent = CUSTOM_DATE_SETTING
    )
    val CUSTOM_CLOCK_TEXT_ITALIC = prefRow(
        pref = PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_ITALIC,
        titleRes = R.string.system_ui_control_center_custom_clock_text_italic_title,
        parent = CUSTOM_DATE_SETTING
    )
}

private const val SLIDER_ROUND_CORNER_MIN_RADIUS = 0
private const val SLIDER_ROUND_CORNER_MAX_RADIUS = 96
private const val SLIDER_ROUND_CORNER_STEP_INCREMENTAL = 8
private const val SLIDER_ROUND_CORNER_STEPS =
    (SLIDER_ROUND_CORNER_MAX_RADIUS - SLIDER_ROUND_CORNER_MIN_RADIUS) / SLIDER_ROUND_CORNER_STEP_INCREMENTAL - 1

private fun snapToAccuratePercent(value: Float): Int {
    return ((value / 5f).roundToInt() * 5).coerceIn(0, 100)
}

private fun snapToAccurateRadius(value: Float): Int {
    return ((value / SLIDER_ROUND_CORNER_STEP_INCREMENTAL).roundToInt() * SLIDER_ROUND_CORNER_STEP_INCREMENTAL)
        .coerceIn(SLIDER_ROUND_CORNER_MIN_RADIUS, SLIDER_ROUND_CORNER_MAX_RADIUS)
}

@Composable
fun ControlCenterSettingsRoute(
    title: String,
    onBack: () -> Unit,
    onOpenTiles: () -> Unit,
    onOpenPortraitControlCenter: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("ControlCenterSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            ControlCenterSettingsViewModelFactory(
                ControlCenterSettingsRepository(context.applicationContext)
            )
        )[ControlCenterSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val dateFormatExample = stringResource(R.string.system_ui_control_center_date_format_example)
    val dateFormatSample = stringResource(R.string.system_ui_control_center_date_format_sample)

    fun copyDateFormatExample() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(
            dateFormatExample,
            dateFormatSample
        )
        clipboard.setPrimaryClip(clip)
        Toast.makeText(
            context,
            R.string.system_ui_common_example_copied_message,
            Toast.LENGTH_SHORT
        ).show()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        ControlCenterSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onOpenTiles = onOpenTiles,
            onOpenPortraitControlCenter = onOpenPortraitControlCenter,
            onCustomDateChanged = viewModel::setCustomDate,
            onDateFormatChanged = viewModel::setDateFormat,
            onSaveDateFormat = viewModel::saveDateFormat,
            onShowFormatHelp = viewModel::showFormatHelpDialog,
            onTextSizeEnabledChanged = viewModel::setTextSizeEnabled,
            onTextSizeChanged = viewModel::setTextSize,
            onLetterSpacingEnabledChanged = viewModel::setLetterSpacingEnabled,
            onLetterSpacingChanged = viewModel::setLetterSpacing,
            onTextColorEnabledChanged = viewModel::setTextColorEnabled,
            onControlCenterClockColorChange = viewModel::setControlCenterClockColorText,
            onFinishControlCenterClockTextColorEditing = viewModel::finishControlCenterClockColorEditing,
            onTextBoldChanged = viewModel::setTextBold,
            onTextItalicChanged = viewModel::setTextItalic,
            onNotificationCenterBlurEnabledChanged = viewModel::setNotificationCenterBlurEnabled,
            onNotificationCenterBlurPercentChanged = viewModel::setNotificationCenterBlurPercent,
            onBrightnessSliderPercentageChanged = viewModel::setBrightnessSliderPercentageEnabled,
            onVolumeSliderPercentageChanged = viewModel::setVolumeSliderPercentageEnabled,
            onVolumeSliderFidelityChanged = viewModel::setVolumeSliderFidelityEnabled,
            onVolumeDetailPanelChanged = viewModel::setVolumeDetailPanelEnabled,
            onCustomizeSliderStyleChanged = viewModel::setCustomizeSliderStyle,
            onSliderStyleValueChanged = viewModel::setSliderStyleValue,
            onSwapSlidersPositionChanged = viewModel::setSwapSlidersPosition,
            onSliderRoundCornerChanged = viewModel::setSliderRoundCorner,
            onSliderRoundCornerRadiusChanged = viewModel::setSliderRoundCornerRadius,
            onSliderColorEnabledChanged = viewModel::setSliderColorEnabled,
            onSliderColorTextChanged = viewModel::setSliderColorText,
            onSliderColorEditingFinished = viewModel::finishSliderColorEditing,
            onRestartScope = viewModel::showRestartDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (uiState.showFormatHelpDialog) {
        FormatHelpDialog(
            onDismiss = viewModel::dismissFormatHelpDialog,
            onCopyExample = {
                viewModel.dismissFormatHelpDialog()
                copyDateFormatExample()
            }
        )
    }

    if (uiState.showSaveSuccessDialog) {
        ZToolDialog(
            onDismissRequest = viewModel::dismissSaveSuccessDialog,
            title = { Text(stringResource(R.string.system_ui_common_save_success_title)) },
            text = { Text(stringResource(R.string.system_ui_control_center_date_format_saved_message)) },
            confirmButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissSaveSuccessDialog,
                    text = stringResource(R.string.common_confirm)
                )
            }
        )
    }

    if (uiState.showRestartDialog) {
        val restartFailString = stringResource(R.string.common_restart_fail)
        RestartScopeDialog(
            packageName = ScopeKeys.SYSTEM_UI.packageName,
            onConfirm = {
                viewModel.forceStopScope { success, error ->
                    if (success) {
                        Toast.makeText(context, R.string.common_restart_success, Toast.LENGTH_SHORT)
                            .show()
                    } else {
                        Toast.makeText(context, restartFailString + error, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            },
            onDismiss = viewModel::dismissRestartDialog
        )
    }
}

private class ControlCenterSettingsViewModelFactory(
    private val repository: ControlCenterSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ControlCenterSettingsViewModel::class.java)) {
            return ControlCenterSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun ControlCenterSettingsScreen(
    title: String,
    state: ControlCenterSettingsUiState,
    onBack: () -> Unit,
    onOpenTiles: () -> Unit,
    onOpenPortraitControlCenter: () -> Unit,
    onCustomDateChanged: (Boolean) -> Unit,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit,
    onTextSizeChanged: (Float) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onLetterSpacingChanged: (Float) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onTextItalicChanged: (Boolean) -> Unit,
    onNotificationCenterBlurEnabledChanged: (Boolean) -> Unit,
    onNotificationCenterBlurPercentChanged: (Int) -> Unit,
    onControlCenterClockColorChange: (String) -> Unit,
    onFinishControlCenterClockTextColorEditing: () -> Unit,
    onBrightnessSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderFidelityChanged: (Boolean) -> Unit,
    onVolumeDetailPanelChanged: (Boolean) -> Unit,
    onCustomizeSliderStyleChanged: (Boolean) -> Unit,
    onSliderStyleValueChanged: (Boolean) -> Unit,
    onSwapSlidersPositionChanged: (Boolean) -> Unit,
    onSliderRoundCornerChanged: (Boolean) -> Unit,
    onSliderRoundCornerRadiusChanged: (Int) -> Unit,
    onSliderColorEnabledChanged: (Boolean) -> Unit,
    onSliderColorTextChanged: (String) -> Unit,
    onSliderColorEditingFinished: () -> Unit,
    onRestartScope: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = ZToolIcons.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ZToolExtendedFloatingActionButton(
                onClick = onRestartScope,
                icon = { Icon(ZToolIcons.Refresh, contentDescription = null) },
                text = { Text(stringResource(R.string.common_restart_yes)) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .zToolContentWidthCap()
                    .verticalScroll(scrollState)
                    .zToolPagePadding()
            ) {
                ZToolSettingsList(
                    sections = controlCenterSettingsSections(
                        state = state,
                        onOpenTiles = onOpenTiles,
                        onOpenPortraitControlCenter = onOpenPortraitControlCenter,
                        onCustomDateChanged = onCustomDateChanged,
                        onDateFormatChanged = onDateFormatChanged,
                        onSaveDateFormat = onSaveDateFormat,
                        onShowFormatHelp = onShowFormatHelp,
                        onTextSizeEnabledChanged = onTextSizeEnabledChanged,
                        onTextSizeChanged = onTextSizeChanged,
                        onLetterSpacingEnabledChanged = onLetterSpacingEnabledChanged,
                        onLetterSpacingChanged = onLetterSpacingChanged,
                        onTextColorEnabledChanged = onTextColorEnabledChanged,
                        onTextBoldChanged = onTextBoldChanged,
                        onTextItalicChanged = onTextItalicChanged,
                        onNotificationCenterBlurEnabledChanged = onNotificationCenterBlurEnabledChanged,
                        onNotificationCenterBlurPercentChanged = onNotificationCenterBlurPercentChanged,
                        onFinishControlCenterClockTextColorEditing = onFinishControlCenterClockTextColorEditing,
                        onControlCenterClockColorChange = onControlCenterClockColorChange,
                        onBrightnessSliderPercentageChanged = onBrightnessSliderPercentageChanged,
                        onVolumeSliderPercentageChanged = onVolumeSliderPercentageChanged,
                        onVolumeSliderFidelityChanged = onVolumeSliderFidelityChanged,
                        onVolumeDetailPanelChanged = onVolumeDetailPanelChanged,
                        onCustomizeSliderStyleChanged = onCustomizeSliderStyleChanged,
                        onSliderStyleValueChanged = onSliderStyleValueChanged,
                        onSwapSlidersPositionChanged = onSwapSlidersPositionChanged,
                        onSliderRoundCornerChanged = onSliderRoundCornerChanged,
                        onSliderRoundCornerRadiusChanged = onSliderRoundCornerRadiusChanged,
                        onSliderColorEnabledChanged = onSliderColorEnabledChanged,
                        onSliderColorTextChanged = onSliderColorTextChanged,
                        onSliderColorEditingFinished = onSliderColorEditingFinished
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun controlCenterSettingsSections(
    state: ControlCenterSettingsUiState,
    onOpenTiles: () -> Unit,
    onOpenPortraitControlCenter: () -> Unit,
    onCustomDateChanged: (Boolean) -> Unit,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit,
    onTextSizeChanged: (Float) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onLetterSpacingChanged: (Float) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onFinishControlCenterClockTextColorEditing: () -> Unit,
    onControlCenterClockColorChange: (String) -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onTextItalicChanged: (Boolean) -> Unit,
    onNotificationCenterBlurEnabledChanged: (Boolean) -> Unit,
    onNotificationCenterBlurPercentChanged: (Int) -> Unit,
    onVolumeSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderFidelityChanged: (Boolean) -> Unit,
    onBrightnessSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeDetailPanelChanged: (Boolean) -> Unit,
    onCustomizeSliderStyleChanged: (Boolean) -> Unit,
    onSliderStyleValueChanged: (Boolean) -> Unit,
    onSwapSlidersPositionChanged: (Boolean) -> Unit,
    onSliderRoundCornerChanged: (Boolean) -> Unit,
    onSliderRoundCornerRadiusChanged: (Int) -> Unit,
    onSliderColorEnabledChanged: (Boolean) -> Unit,
    onSliderColorTextChanged: (String) -> Unit,
    onSliderColorEditingFinished: () -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_notification_center_background),
            items = buildList {
                add(
                    ControlCenterCatalog.NOTIFICATION_BLUR.switchItem(
                        checked = state.notificationCenterBlurEnabled,
                        onCheckedChange = onNotificationCenterBlurEnabledChanged
                    )
                )
                if (state.notificationCenterBlurEnabled) {
                    add(
                        ControlCenterCatalog.NOTIFICATION_BLUR_STRENGTH.sliderItem(
                            value = state.notificationCenterBlurPercent.toFloat(),
                            valueText = stringResource(
                                R.string.system_ui_control_center_percent_unit,
                                state.notificationCenterBlurPercent
                            ),
                            valueRange = 0f..100f,
                            steps = 19,
                            onValueChange = {
                                onNotificationCenterBlurPercentChanged(
                                    snapToAccuratePercent(it)
                                )
                            }
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_tiles),
            items = listOf(
                controlCenterNavigationItem(
                    title = stringResource(R.string.system_ui_control_center_tiles),
                    summary = stringResource(R.string.system_ui_control_center_tiles_entry_summary),
                    onClick = onOpenTiles,
                    key = ControlCenterCatalog.HUB_TILES.id
                ),
                controlCenterNavigationItem(
                    title = stringResource(R.string.system_ui_control_center_portrait_page_title),
                    summary = stringResource(R.string.system_ui_control_center_portrait_entry_summary),
                    onClick = onOpenPortraitControlCenter,
                    key = ControlCenterCatalog.HUB_PORTRAIT.id
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_sliders),
            items = buildList {
                add(
                    ControlCenterCatalog.BRIGHTNESS_SLIDER_PERCENTAGE.switchItem(
                        checked = state.brightnessSliderPercentageEnabled,
                        onCheckedChange = onBrightnessSliderPercentageChanged
                    )
                )
                add(
                    ControlCenterCatalog.VOLUME_SLIDER_PERCENTAGE.switchItem(
                        checked = state.volumeSliderPercentageEnabled,
                        onCheckedChange = onVolumeSliderPercentageChanged
                    )
                )
                add(
                    ControlCenterCatalog.VOLUME_SLIDER_FIDELITY.switchItem(
                        checked = state.volumeSliderFidelityEnabled,
                        onCheckedChange = onVolumeSliderFidelityChanged
                    )
                )
                add(
                    ControlCenterCatalog.VOLUME_DETAIL_PANEL.switchItem(
                        checked = state.volumeDetailPanelEnabled,
                        onCheckedChange = onVolumeDetailPanelChanged
                    )
                )
                add(
                    ControlCenterCatalog.CUSTOMIZE_SLIDER_STYLE.switchItem(
                        checked = state.customizeSliderStyle,
                        onCheckedChange = onCustomizeSliderStyleChanged,
                        enabled = !state.sliderStyleForcedByQsPanel
                    )
                )
                if (state.sliderStyleForcedByQsPanel) {
                    add(
                        SettingItem.Custom(
                            key = "deco_control_center_slider_style_forced_note",
                            content = {
                                Text(
                                    text = stringResource(
                                        R.string.system_ui_control_center_slider_style_forced_by_qs_panel
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
                                        vertical = 4.dp
                                    )
                                )
                            }
                        )
                    )
                }
                if (state.customizeSliderStyle) {
                    add(
                        ControlCenterCatalog.SLIDER_STYLE_DIRECTION.customItem(
                            content = {
                                SliderStyleDirectionRow(
                                    isVertical = state.sliderStyleIsVertical,
                                    enabled = !state.sliderStyleForcedByQsPanel,
                                    onDirectionChanged = onSliderStyleValueChanged
                                )
                            }
                        )
                    )
                }
                add(
                    ControlCenterCatalog.SWAP_SLIDERS.switchItem(
                        checked = state.swapSlidersPosition,
                        onCheckedChange = onSwapSlidersPositionChanged
                    )
                )
                add(
                    ControlCenterCatalog.CUSTOM_SLIDER_RADIUS.switchItem(
                        checked = state.sliderRoundCorner,
                        onCheckedChange = onSliderRoundCornerChanged
                    )
                )
                if (state.sliderRoundCorner) {
                    add(
                        ControlCenterCatalog.SLIDER_CORNER_RADIUS.sliderItem(
                            value = state.sliderRoundCornerRadius.toFloat(),
                            valueText = "${state.sliderRoundCornerRadius}dp",
                            valueRange = SLIDER_ROUND_CORNER_MIN_RADIUS.toFloat()..SLIDER_ROUND_CORNER_MAX_RADIUS.toFloat(),
                            steps = SLIDER_ROUND_CORNER_STEPS,
                            onValueChange = {
                                onSliderRoundCornerRadiusChanged(
                                    snapToAccurateRadius(
                                        it
                                    )
                                )
                            }
                        )
                    )
                }
                add(
                    ControlCenterCatalog.CUSTOM_SLIDER_COLOR.switchItem(
                        checked = state.sliderColorEnabled,
                        onCheckedChange = onSliderColorEnabledChanged
                    )
                )
                if (state.sliderColorEnabled) {
                    add(
                        ControlCenterCatalog.SLIDER_COLOR_VALUE.customItem(
                            content = {
                                ZToolArgbColorTextFieldRow(
                                    label = stringResource(
                                        R.string.system_ui_control_center_slider_color_title
                                    ),
                                    value = state.sliderColorText,
                                    onValueChange = onSliderColorTextChanged,
                                    defaultText = ControlCenterSettingsRepository.DEFAULT_SLIDER_COLOR_TEXT,
                                    summary = stringResource(
                                        R.string.system_ui_common_custom_qs_active_color_summary
                                    ),
                                    errorText = stringResource(
                                        R.string.system_ui_common_argb_color_input_error
                                    ),
                                    onEditingFinished = onSliderColorEditingFinished
                                )
                            }
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_controller_date),
            items = buildList {
                add(
                    ControlCenterCatalog.CUSTOM_DATE_SETTING.customItem(
                        content = {
                            CustomDateSettingsContent(
                                state = state,
                                onCustomDateChanged = onCustomDateChanged,
                                onDateFormatChanged = onDateFormatChanged,
                                onSaveDateFormat = onSaveDateFormat,
                                onShowFormatHelp = onShowFormatHelp,
                                onTextBoldChanged = onTextBoldChanged,
                                onTextItalicChanged = onTextItalicChanged,
                                onLetterSpacingEnabledChanged = onLetterSpacingEnabledChanged,
                                onTextColorEnabledChanged = onTextColorEnabledChanged,
                                onTextSizeEnabledChanged = onTextSizeEnabledChanged
                            )
                        }
                    )
                )
                addAll(
                    customFormatStyleDetailItems(
                        enabled = state.customDate,
                        letterSpacingActive = state.letterSpacingEnabled,
                        letterSpacing = state.letterSpacing,
                        onLetterSpacingChanged = onLetterSpacingChanged,
                        letterSpacingSliderKey = "dyn_control_center_clock_letter_spacing_slider",
                        textColorActive = state.controlCenterTextColorEnabled,
                        textColorText = state.controlCenterTextColorText,
                        onTextColorTextChanged = onControlCenterClockColorChange,
                        onTextColorEditingFinished = onFinishControlCenterClockTextColorEditing,
                        textColorPickerKey = "dyn_control_center_clock_text_color_picker",
                        textSizeActive = state.textSizeEnabled,
                        textSize = state.textSize,
                        onTextSizeChanged = onTextSizeChanged,
                        textSizeSliderKey = "dyn_control_center_clock_text_size_slider"
                    )
                )
            }
        )
    )
}

@Composable
private fun controlCenterNavigationItem(
    title: String,
    summary: String,
    onClick: () -> Unit,
    key: String
): SettingItem {
    return SettingItem.Entry(
        title = title,
        summary = summary,
        onClick = onClick,
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = ZToolIcons.ArrowForward,
                    contentDescription = null,
                    tint = LocalZToolColorScheme.current.primary
                )
            }
        },
        key = key
    )
}

@Composable
private fun SliderStyleDirectionRow(
    isVertical: Boolean,
    enabled: Boolean,
    onDirectionChanged: (Boolean) -> Unit
) {
    val options = listOf(
        false to stringResource(R.string.system_ui_control_center_slider_style_horizontal),
        true to stringResource(R.string.system_ui_control_center_slider_style_vertical)
    )
    val selectedLabel = options.first { it.first == isVertical }.second

    ZToolPopupMenuSettingRow(
        title = stringResource(R.string.system_ui_control_center_slider_style_direction_title),
        value = selectedLabel,
        options = options,
        optionLabel = { it.second },
        onOptionSelected = { (vertical, _) -> onDirectionChanged(vertical) },
        enabled = enabled
    )
}

@Composable
private fun CustomDateSettingsContent(
    state: ControlCenterSettingsUiState,
    onCustomDateChanged: (Boolean) -> Unit,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onTextItalicChanged: (Boolean) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit
) {
    ZToolSwitchRow(
        title = stringResource(R.string.system_ui_control_center_custom_date_setting_title),
        checked = state.customDate,
        onCheckedChange = onCustomDateChanged
    )
    if (state.customDate) {
        ZToolFormatStyleEditor(
            format = state.dateFormat,
            onFormatChanged = onDateFormatChanged,
            formatLabel = stringResource(R.string.system_ui_control_center_controller_date_format),
            onSaveFormat = onSaveDateFormat,
            onShowFormatHelp = onShowFormatHelp,
            previewFallbackText = state.datePreview,
            previewFormattedText = state.datePreviewFormatted,
            bold = ZToolFormatStyleToggle(
                checked = state.textBold,
                onCheckedChange = onTextBoldChanged,
                contentDescription = stringResource(
                    R.string.system_ui_control_center_custom_clock_text_bold_title
                ),
                highlightKey = ControlCenterCatalog.CUSTOM_CLOCK_TEXT_BOLD.id
            ),
            italic = ZToolFormatStyleToggle(
                checked = state.textItalic,
                onCheckedChange = onTextItalicChanged,
                contentDescription = stringResource(
                    R.string.system_ui_control_center_custom_clock_text_italic_title
                ),
                highlightKey = ControlCenterCatalog.CUSTOM_CLOCK_TEXT_ITALIC.id
            ),
            letterSpacing = ZToolFormatStyleToggle(
                checked = state.letterSpacingEnabled,
                onCheckedChange = onLetterSpacingEnabledChanged,
                contentDescription = stringResource(
                    R.string.system_ui_control_center_custom_clock_letter_spacing_title
                ),
                highlightKey = ControlCenterCatalog.CUSTOM_CLOCK_LETTER_SPACING.id
            ),
            textColor = ZToolFormatStyleToggle(
                checked = state.controlCenterTextColorEnabled,
                onCheckedChange = onTextColorEnabledChanged,
                contentDescription = stringResource(
                    R.string.system_ui_control_center_custom_clock_text_color_title
                ),
                highlightKey = ControlCenterCatalog.CUSTOM_CLOCK_TEXT_COLOR.id
            ),
            textSize = ZToolFormatStyleToggle(
                checked = state.textSizeEnabled,
                onCheckedChange = onTextSizeEnabledChanged,
                contentDescription = stringResource(
                    R.string.system_ui_control_center_custom_clock_text_size_title
                ),
                highlightKey = ControlCenterCatalog.CUSTOM_CLOCK_TEXT_SIZE.id
            ),
            letterSpacingValue = state.letterSpacing,
            textColorValue = state.controlCenterTextColor,
            textColorText = state.controlCenterTextColorText,
            textSizeValue = state.textSize
        )
    }
}

@Composable
private fun FormatHelpDialog(
    onDismiss: () -> Unit,
    onCopyExample: () -> Unit
) {
    ZToolQuickHelpDialog(
        title = stringResource(R.string.system_ui_control_center_date_format_help_title),
        summary = stringResource(R.string.system_ui_control_center_date_format_quick_help_summary),
        quickLabel = stringResource(R.string.common_quick_help_lookup_title),
        examplesLabel = stringResource(R.string.common_quick_help_examples_title),
        items = listOf(
            QuickHelpItem(
                "yyyy",
                stringResource(R.string.system_ui_control_center_format_help_year)
            ),
            QuickHelpItem(
                "MM",
                stringResource(R.string.system_ui_control_center_format_help_month)
            ),
            QuickHelpItem("dd", stringResource(R.string.system_ui_control_center_format_help_day)),
            QuickHelpItem("E", stringResource(R.string.system_ui_common_format_help_weekday)),
            QuickHelpItem("N", stringResource(R.string.system_ui_common_format_help_lunar_date)),
            QuickHelpItem(
                "J",
                stringResource(R.string.system_ui_control_center_format_help_solar_term)
            )
        ),
        examples = listOf(
            QuickHelpExample(
                stringResource(R.string.system_ui_control_center_format_help_date_pattern_full),
                stringResource(R.string.system_ui_control_center_format_help_date_example_full)
            ),
            QuickHelpExample(
                stringResource(R.string.system_ui_control_center_format_help_date_pattern_short),
                stringResource(R.string.system_ui_control_center_format_help_date_example_short)
            ),
            QuickHelpExample(
                stringResource(R.string.system_ui_control_center_format_help_date_pattern_time),
                stringResource(R.string.system_ui_control_center_format_help_date_example_time)
            )
        ),
        note = stringResource(R.string.system_ui_control_center_date_format_quick_help_note),
        onDismiss = onDismiss,
        onCopyExample = onCopyExample,
        copyButtonText = stringResource(R.string.system_ui_common_copy_example_button),
        confirmButtonText = stringResource(R.string.common_confirm)
    )
}

@Composable
private fun RestartScopeDialog(
    packageName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_restart_xp_title)) },
        text = {
            Text(
                stringResource(R.string.common_restart_xp_message_header) +
                        packageName +
                        stringResource(R.string.common_restart_xp_message)
            )
        },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = stringResource(R.string.common_restart_yes))
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_restart_no),
                isPrimary = false
            )
        }
    )
}
