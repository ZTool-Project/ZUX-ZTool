@file:Suppress("PackageName")

package com.qimian233.ztool.screens.systemui.controlcenter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.ControlCenterSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.HighlightableSettingRow
import com.qimian233.ztool.ui.components.QuickHelpExample
import com.qimian233.ztool.ui.components.QuickHelpItem
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolIconToggleButton
import com.qimian233.ztool.ui.components.ZToolOutlinedTextField
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolQuickHelpDialog
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.parseArgbColorOrNull
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.viewmodel.ControlCenterSettingsUiState
import com.qimian233.ztool.viewmodel.ControlCenterSettingsViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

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
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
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
                        onSliderRoundCornerRadiusChanged = onSliderRoundCornerRadiusChanged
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
    onSliderRoundCornerRadiusChanged: (Int) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_notification_center_background),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_notification_center_blur_title),
                        checked = state.notificationCenterBlurEnabled,
                        onCheckedChange = onNotificationCenterBlurEnabledChanged,
                        key = "control_center_notification_blur"
                    )
                )
                if (state.notificationCenterBlurEnabled) {
                    add(
                        SettingItem.Slider(
                            title = stringResource(
                                R.string.system_ui_control_center_notification_center_blur_strength_title
                            ),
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
                            },
                            key = "control_center_notification_blur_strength"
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
                    key = "control_center_hub_tiles"
                ),
                controlCenterNavigationItem(
                    title = stringResource(R.string.system_ui_control_center_portrait_page_title),
                    summary = stringResource(R.string.system_ui_control_center_portrait_entry_summary),
                    onClick = onOpenPortraitControlCenter,
                    key = "control_center_hub_portrait"
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_sliders),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_show_brightness_slider_percentage),
                        checked = state.brightnessSliderPercentageEnabled,
                        onCheckedChange = onBrightnessSliderPercentageChanged,
                        key = "control_center_brightness_slider_percentage"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_show_volume_slider_percentage),
                        checked = state.volumeSliderPercentageEnabled,
                        onCheckedChange = onVolumeSliderPercentageChanged,
                        key = "control_center_volume_slider_percentage"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_volume_slider_fidelity_title),
                        summary = stringResource(R.string.system_ui_volume_slider_fidelity_summary),
                        checked = state.volumeSliderFidelityEnabled,
                        onCheckedChange = onVolumeSliderFidelityChanged,
                        key = "volume_slider_fidelity"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_volume_detail_panel_title),
                        checked = state.volumeDetailPanelEnabled,
                        onCheckedChange = onVolumeDetailPanelChanged,
                        key = "volume_detail_panel"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_customize_slider_style_title),
                        checked = state.customizeSliderStyle,
                        onCheckedChange = onCustomizeSliderStyleChanged,
                        enabled = !state.sliderStyleForcedByQsPanel,
                        key = "control_center_customize_slider_style"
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
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                                )
                            }
                        )
                    )
                }
                if (state.customizeSliderStyle) {
                    add(
                        SettingItem.Custom(
                            content = {
                                SliderStyleDirectionRow(
                                    isVertical = state.sliderStyleIsVertical,
                                    enabled = !state.sliderStyleForcedByQsPanel,
                                    onDirectionChanged = onSliderStyleValueChanged
                                )
                            },
                            key = "control_center_slider_style_direction"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_swap_sliders_title),
                        summary = stringResource(R.string.system_ui_control_center_swap_sliders_summary),
                        checked = state.swapSlidersPosition,
                        onCheckedChange = onSwapSlidersPositionChanged,
                        key = "control_center_swap_sliders"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_slider_radius_title),
                        summary = stringResource(
                            R.string.system_ui_control_center_custom_control_center_tile_radius_summary
                        ),
                        checked = state.sliderRoundCorner,
                        onCheckedChange = onSliderRoundCornerChanged,
                        key = "control_center_custom_slider_radius"
                    )
                )
                if (state.sliderRoundCorner) {
                    add(
                        SettingItem.Slider(
                            title = stringResource(R.string.system_ui_control_center_slider_corner_radius_title),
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
                            },
                            key = "control_center_slider_corner_radius"
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_controller_date),
            items = buildList {
                add(
                    SettingItem.Custom(
                        content = {
                            CustomDateSettingsContent(
                                state = state,
                                onCustomDateChanged = onCustomDateChanged,
                                onDateFormatChanged = onDateFormatChanged,
                                onSaveDateFormat = onSaveDateFormat,
                                onShowFormatHelp = onShowFormatHelp,
                                onTextBoldChanged = onTextBoldChanged,
                                onLetterSpacingEnabledChanged = onLetterSpacingEnabledChanged,
                                onTextColorEnabledChanged = onTextColorEnabledChanged,
                                onTextSizeEnabledChanged = onTextSizeEnabledChanged
                            )
                        },
                        key = "control_center_custom_date_setting"
                    )
                )
                if (state.customDate) {
                    if (state.letterSpacingEnabled) {
                        add(
                            SettingItem.Slider(
                                title = stringResource(
                                    R.string.system_ui_control_center_date_letter_spacing_label
                                ),
                                value = state.letterSpacing,
                                valueText = "%.1f".format(state.letterSpacing),
                                valueRange = 0f..2f,
                                steps = 19,
                                onValueChange = onLetterSpacingChanged,
                                key = "dyn_control_center_clock_letter_spacing_slider"
                            )
                        )
                    }
                    if (state.controlCenterTextColorEnabled) {
                        add(
                            SettingItem.Custom(
                                key = "control_center_custom_clock_text_color_picker",
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_common_select_font_color_title),
                                        value = state.controlCenterTextColorText,
                                        onValueChange = onControlCenterClockColorChange,
                                        defaultText = "FFFFFFFF",
                                        summary = stringResource(
                                            R.string.system_ui_common_custom_qs_active_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onFinishControlCenterClockTextColorEditing
                                    )
                                }
                            )
                        )
                    }
                    if (state.textSizeEnabled) {
                        add(
                            SettingItem.Slider(
                                title = stringResource(
                                    R.string.system_ui_control_center_date_text_size_label
                                ),
                                value = state.textSize,
                                valueText = stringResource(
                                    R.string.system_ui_common_sp_unit,
                                    state.textSize
                                ),
                                valueRange = 10f..30f,
                                steps = 39,
                                onValueChange = onTextSizeChanged,
                                key = "dyn_control_center_clock_text_size_slider"
                            )
                        )
                    }
                }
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
        CustomDateConfig(
            state = state,
            onShowFormatHelp = onShowFormatHelp,
            onDateFormatChanged = onDateFormatChanged,
            onSaveDateFormat = onSaveDateFormat,
            onTextBoldChanged = onTextBoldChanged,
            onLetterSpacingEnabledChanged = onLetterSpacingEnabledChanged,
            onTextColorEnabledChanged = onTextColorEnabledChanged,
            onTextSizeEnabledChanged = onTextSizeEnabledChanged
        )
    }
}

@Composable
private fun CustomDateConfig(
    state: ControlCenterSettingsUiState,
    onShowFormatHelp: () -> Unit,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZToolOutlinedTextField(
                value = state.dateFormat,
                onValueChange = onDateFormatChanged,
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.system_ui_control_center_controller_date_format),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            ZToolButton(onClick = onSaveDateFormat) {
                Text(stringResource(R.string.system_ui_common_save))
            }
            Spacer(modifier = Modifier.width(12.dp))
            ZToolButton(
                onClick = onShowFormatHelp,
                isPrimary = false
            ) {
                Text(stringResource(R.string.system_ui_common_tooltip_content_description))
            }
        }
        val formattedPreview = state.datePreviewFormatted
        if (formattedPreview != null) {
            val previewColor = if (state.controlCenterTextColorEnabled) {
                state.controlCenterTextColorText.parseArgbColorOrNull()
                    ?: Color(state.controlCenterTextColor)
            } else {
                LocalZToolColorScheme.current.onSurface
            }
            val surfaceColor = if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
                LocalZToolColorScheme.current.surfaceContainer
            } else {
                LocalZToolColorScheme.current.surfaceContainerHigh
            }
            val needsBackdrop = state.controlCenterTextColorEnabled &&
                abs(previewColor.luminance() - surfaceColor.luminance()) < 0.25f

            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.system_ui_preview_display, ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant
                )
                Box(
                    modifier = if (needsBackdrop) {
                        Modifier
                            .background(
                                color = if (previewColor.luminance() > 0.5f) {
                                    Color(0xCC1E1E1E)
                                } else {
                                    Color(0xCCF2F2F2)
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    } else {
                        Modifier
                    }
                ) {
                    Text(
                        text = formattedPreview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (state.textBold) FontWeight.Bold else FontWeight.Normal,
                            fontSize = if (state.textSizeEnabled) {
                                state.textSize.sp
                            } else {
                                MaterialTheme.typography.bodyMedium.fontSize
                            },
                            letterSpacing = if (state.letterSpacingEnabled) {
                                (state.letterSpacing * 0.1f).em
                            } else {
                                TextUnit.Unspecified
                            },
                            color = previewColor
                        )
                    )
                }
            }
        } else {
            Text(
                text = state.datePreview,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HighlightableSettingRow(
                highlightKey = "control_center_custom_clock_text_bold",
                fillMaxWidth = false,
                shape = RoundedCornerShape(12.dp)
            ) {
                ZToolIconToggleButton(
                    checked = state.textBold,
                    onCheckedChange = onTextBoldChanged,
                    icon = ZToolIcons.FormatBold,
                    contentDescription = stringResource(
                        R.string.system_ui_control_center_custom_clock_text_bold_title
                    )
                )
            }
            HighlightableSettingRow(
                highlightKey = "control_center_custom_clock_letter_spacing",
                fillMaxWidth = false,
                shape = RoundedCornerShape(12.dp)
            ) {
                ZToolIconToggleButton(
                    checked = state.letterSpacingEnabled,
                    onCheckedChange = onLetterSpacingEnabledChanged,
                    icon = ZToolIcons.FormatLetterSpacing,
                    contentDescription = stringResource(
                        R.string.system_ui_control_center_custom_clock_letter_spacing_title
                    )
                )
            }
            HighlightableSettingRow(
                highlightKey = "control_center_custom_clock_text_color",
                fillMaxWidth = false,
                shape = RoundedCornerShape(12.dp)
            ) {
                ZToolIconToggleButton(
                    checked = state.controlCenterTextColorEnabled,
                    onCheckedChange = onTextColorEnabledChanged,
                    icon = ZToolIcons.Colorize,
                    contentDescription = stringResource(
                        R.string.system_ui_control_center_custom_clock_text_color_title
                    )
                )
            }
            HighlightableSettingRow(
                highlightKey = "control_center_custom_clock_text_size",
                fillMaxWidth = false,
                shape = RoundedCornerShape(12.dp)
            ) {
                ZToolIconToggleButton(
                    checked = state.textSizeEnabled,
                    onCheckedChange = onTextSizeEnabledChanged,
                    icon = ZToolIcons.FormatSize,
                    contentDescription = stringResource(
                        R.string.system_ui_control_center_custom_clock_text_size_title
                    )
                )
            }
        }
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
