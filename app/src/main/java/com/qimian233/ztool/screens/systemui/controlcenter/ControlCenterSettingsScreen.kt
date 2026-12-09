@file:Suppress("PackageName")

package com.qimian233.ztool.screens.systemui.controlcenter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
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
import com.qimian233.ztool.data.systemui.HeadUpTileOption
import com.qimian233.ztool.ui.components.QuickHelpExample
import com.qimian233.ztool.ui.components.QuickHelpItem
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.HighlightableSettingRow
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolQuickHelpDialog
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSliderRow
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTextInputRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.viewmodel.ControlCenterSettingsUiState
import com.qimian233.ztool.viewmodel.ControlCenterSettingsViewModel
import kotlin.math.roundToInt

private const val QS_ROUND_CORNER_MIN_RADIUS = 0
private const val QS_ROUND_CORNER_MAX_RADIUS = 96
private const val QS_ROUND_CORNER_STEP_INCREMENTAL = 8
private const val QS_ROUND_CORNER_STEPS =
    (QS_ROUND_CORNER_MAX_RADIUS - QS_ROUND_CORNER_MIN_RADIUS) / QS_ROUND_CORNER_STEP_INCREMENTAL - 1

private fun snapToAccurateRadius(value: Float): Int {
    return ((value / QS_ROUND_CORNER_STEP_INCREMENTAL).roundToInt() * QS_ROUND_CORNER_STEP_INCREMENTAL)
        .coerceIn(QS_ROUND_CORNER_MIN_RADIUS, QS_ROUND_CORNER_MAX_RADIUS)
}

private fun snapToAccuratePercent(value: Float): Int {
    return ((value / 5f).roundToInt() * 5).coerceIn(0, 100)
}

private class HeadUpTileColorCallbacks(
    val onEnabledChanged: (Int, Boolean) -> Unit,
    val onBgEnabledChanged: (Int, Boolean) -> Unit,
    val onBgColorTextChanged: (Int, String) -> Unit,
    val onBgColorEditingFinished: (Int) -> Unit,
    val onLabelEnabledChanged: (Int, Boolean) -> Unit,
    val onLabelColorTextChanged: (Int, String) -> Unit,
    val onLabelColorEditingFinished: (Int) -> Unit,
    val onSecondLabelEnabledChanged: (Int, Boolean) -> Unit,
    val onSecondLabelColorTextChanged: (Int, String) -> Unit,
    val onSecondLabelColorEditingFinished: (Int) -> Unit
)

@Composable
fun ControlCenterSettingsRoute(
    title: String,
    onBack: () -> Unit,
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
        Toast.makeText(context, R.string.system_ui_common_example_copied_message, Toast.LENGTH_SHORT).show()
    }

    val uiState by viewModel.uiState.collectAsState()
    val headUpTileColorCallbacks = remember(viewModel) {
        HeadUpTileColorCallbacks(
            onEnabledChanged = viewModel::setHeadUpTileColorEnabled,
            onBgEnabledChanged = viewModel::setHeadUpTileBgColorEnabled,
            onBgColorTextChanged = viewModel::setHeadUpTileBgColorText,
            onBgColorEditingFinished = viewModel::finishHeadUpTileBgColorEditing,
            onLabelEnabledChanged = viewModel::setHeadUpTileLabelColorEnabled,
            onLabelColorTextChanged = viewModel::setHeadUpTileLabelColorText,
            onLabelColorEditingFinished = viewModel::finishHeadUpTileLabelColorEditing,
            onSecondLabelEnabledChanged = viewModel::setHeadUpTileSecondLabelColorEnabled,
            onSecondLabelColorTextChanged = viewModel::setHeadUpTileSecondLabelColorText,
            onSecondLabelColorEditingFinished = viewModel::finishHeadUpTileSecondLabelColorEditing
        )
    }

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
            onQsRoundCornerChanged = viewModel::setQsRoundCorner,
            onQsHeadUpRoundCornerRadiusChanged = viewModel::setQsHeadUpRoundCornerRadius,
            onQsTileRoundCornerRadiusChanged = viewModel::setQsTileRoundCornerRadius,
            onCustomQsColorChanged = viewModel::setCustomQsColor,
            onCustomQsActiveColorTextChanged = viewModel::setCustomQsActiveColorText,
            onCustomQsActiveColorEditingFinished = viewModel::finishCustomQsActiveColorEditing,
            onCustomLabelColorChanged = viewModel::setCustomLabelColor,
            onCustomLabelActiveColorTextChanged = viewModel::setCustomLabelActiveColorText,
            onCustomLabelActiveColorEditingFinished = viewModel::finishCustomLabelActiveColorEditing,
            onCustomSecondLabelColorChanged = viewModel::setCustomSecondLabelColor,
            onCustomSecondLabelActiveColorTextChanged = viewModel::setCustomSecondLabelActiveColorText,
            onCustomSecondLabelActiveColorEditingFinished = viewModel::finishCustomSecondLabelActiveColorEditing,
            headUpTileColorCallbacks = headUpTileColorCallbacks,
            onNoTileLabelsChanged = viewModel::setNoTileLabels,
            onMediaOutputDialogCenterChanged = viewModel::setMediaOutputDialogCenter,
            onMediaOutputDialogColorChanged = viewModel::setMediaOutputDialogColor,
            onCustomQsColorSwitchChanged = viewModel::setCustomQsColorSwitch,
            onNotificationCenterBlurEnabledChanged = viewModel::setNotificationCenterBlurEnabled,
            onNotificationCenterBlurPercentChanged = viewModel::setNotificationCenterBlurPercent,
            onBrightnessSliderPercentageChanged = viewModel::setBrightnessSliderPercentageEnabled,
            onVolumeSliderPercentageChanged = viewModel::setVolumeSliderPercentageEnabled,
            onVolumeSliderFidelityChanged = viewModel::setVolumeSliderFidelityEnabled,
            onControlCenterLongPressChanged = viewModel::setControlCenterLongPressEnabled,
            onVolumeDetailPanelChanged = viewModel::setVolumeDetailPanelEnabled,
            onHideDetailIndicatorChanged = viewModel::setHideDetailIndicatorEnabled,
            onCustomHeadUpTilesChanged = viewModel::setCustomHeadUpTiles,
            onOpenHeadUpSlotPicker = viewModel::openHeadUpSlotPicker,
            onExpandQsPanelPortraitChanged = viewModel::setExpandQsPanelPortrait,
            onQsPanelWidthPercentChanged = viewModel::setQsPanelWidthPercent,
            onQsTileColumnsChanged = viewModel::setQsTileColumns,
            onPortraitSplitShadeChanged = viewModel::setPortraitSplitShade,
            onPortraitSplitShadeCustomColumnsChanged = viewModel::setPortraitSplitShadeCustomColumns,
            onPortraitSplitShadeTileColumnsChanged = viewModel::setPortraitSplitShadeTileColumns,
            onSplitShadeAlignNotificationsChanged = viewModel::setSplitShadeAlignNotifications,
            onCustomizeSliderStyleChanged = viewModel::setCustomizeSliderStyle,
            onSliderStyleValueChanged = viewModel::setSliderStyleValue,
            onSwapSlidersPositionChanged = viewModel::setSwapSlidersPosition,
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
                        Toast.makeText(context, R.string.common_restart_success, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, restartFailString + error, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = viewModel::dismissRestartDialog
        )
    }

    uiState.activeHeadUpSlotPicker?.let { slot ->
        val selectedSpec = if (slot == 1) uiState.headUpTileSlot1 else uiState.headUpTileSlot2
        val otherSlotSpec = if (slot == 1) uiState.headUpTileSlot2 else uiState.headUpTileSlot1
        HeadUpTilePickerDialog(
            slot = slot,
            selectedSpec = selectedSpec,
            otherSlotSpec = otherSlotSpec,
            options = uiState.availableHeadUpTiles,
            isLoading = uiState.isLoadingHeadUpTiles,
            onSelect = { spec -> viewModel.selectHeadUpTile(slot, spec) },
            onDismiss = viewModel::dismissHeadUpSlotPicker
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
    onQsRoundCornerChanged: (Boolean) -> Unit,
    onQsHeadUpRoundCornerRadiusChanged: (Int) -> Unit,
    onQsTileRoundCornerRadiusChanged: (Int) -> Unit,
    onCustomQsColorChanged: (Boolean) -> Unit,
    onCustomQsActiveColorTextChanged: (String) -> Unit,
    onCustomQsActiveColorEditingFinished: () -> Unit,
    onCustomLabelColorChanged: (Boolean) -> Unit,
    onCustomLabelActiveColorTextChanged: (String) -> Unit,
    onCustomLabelActiveColorEditingFinished: () -> Unit,
    onCustomSecondLabelColorChanged: (Boolean) -> Unit,
    onCustomSecondLabelActiveColorTextChanged: (String) -> Unit,
    onCustomSecondLabelActiveColorEditingFinished: () -> Unit,
    headUpTileColorCallbacks: HeadUpTileColorCallbacks,
    onNoTileLabelsChanged: (Boolean) -> Unit,
    onMediaOutputDialogCenterChanged: (Boolean) -> Unit,
    onMediaOutputDialogColorChanged: (Boolean) -> Unit,
    onCustomQsColorSwitchChanged: (Boolean) -> Unit,
    onNotificationCenterBlurEnabledChanged: (Boolean) -> Unit,
    onNotificationCenterBlurPercentChanged: (Int) -> Unit,
    onControlCenterClockColorChange: (String) -> Unit,
    onFinishControlCenterClockTextColorEditing: () -> Unit,
    onBrightnessSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderFidelityChanged: (Boolean) -> Unit,
    onControlCenterLongPressChanged: (Boolean) -> Unit,
    onVolumeDetailPanelChanged: (Boolean) -> Unit,
    onHideDetailIndicatorChanged: (Boolean) -> Unit,
    onCustomHeadUpTilesChanged: (Boolean) -> Unit,
    onOpenHeadUpSlotPicker: (Int) -> Unit,
    onExpandQsPanelPortraitChanged: (Boolean) -> Unit,
    onQsPanelWidthPercentChanged: (Int) -> Unit,
    onQsTileColumnsChanged: (Int) -> Unit,
    onPortraitSplitShadeChanged: (Boolean) -> Unit,
    onPortraitSplitShadeCustomColumnsChanged: (Boolean) -> Unit,
    onPortraitSplitShadeTileColumnsChanged: (Int) -> Unit,
    onSplitShadeAlignNotificationsChanged: (Boolean) -> Unit,
    onCustomizeSliderStyleChanged: (Boolean) -> Unit,
    onSliderStyleValueChanged: (Boolean) -> Unit,
    onSwapSlidersPositionChanged: (Boolean) -> Unit,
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
                ControlCenterPreviewCard(
                    config = state.previewConfig,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                ZToolSettingsList(
                    sections = controlCenterSettingsSections(
                        state = state,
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
                        onQsRoundCornerChanged = onQsRoundCornerChanged,
                        onQsHeadUpRoundCornerRadiusChanged = onQsHeadUpRoundCornerRadiusChanged,
                        onQsTileRoundCornerRadiusChanged = onQsTileRoundCornerRadiusChanged,
                        onCustomQsColorChanged = onCustomQsColorChanged,
                        onCustomQsActiveColorTextChanged = onCustomQsActiveColorTextChanged,
                        onCustomQsActiveColorEditingFinished = onCustomQsActiveColorEditingFinished,
                        onCustomLabelColorChanged = onCustomLabelColorChanged,
                        onCustomLabelActiveColorTextChanged = onCustomLabelActiveColorTextChanged,
                        onCustomLabelActiveColorEditingFinished = onCustomLabelActiveColorEditingFinished,
                        onCustomSecondLabelColorChanged = onCustomSecondLabelColorChanged,
                        onCustomSecondLabelActiveColorTextChanged = onCustomSecondLabelActiveColorTextChanged,
                        onCustomSecondLabelActiveColorEditingFinished = onCustomSecondLabelActiveColorEditingFinished,
                        headUpTileColorCallbacks = headUpTileColorCallbacks,
                        onNoTileLabelsChanged = onNoTileLabelsChanged,
                        onMediaOutputDialogCenterChanged = onMediaOutputDialogCenterChanged,
                        onMediaOutputDialogColorChanged = onMediaOutputDialogColorChanged,
                        onCustomQsColorSwitchChanged = onCustomQsColorSwitchChanged,
                        onNotificationCenterBlurEnabledChanged = onNotificationCenterBlurEnabledChanged,
                        onNotificationCenterBlurPercentChanged = onNotificationCenterBlurPercentChanged,
                        onFinishControlCenterClockTextColorEditing = onFinishControlCenterClockTextColorEditing,
                        onControlCenterClockColorChange = onControlCenterClockColorChange,
                        onBrightnessSliderPercentageChanged = onBrightnessSliderPercentageChanged,
                        onVolumeSliderPercentageChanged = onVolumeSliderPercentageChanged,
                        onVolumeSliderFidelityChanged = onVolumeSliderFidelityChanged,
                        onControlCenterLongPressChanged = onControlCenterLongPressChanged,
                        onVolumeDetailPanelChanged = onVolumeDetailPanelChanged,
                        onHideDetailIndicatorChanged = onHideDetailIndicatorChanged,
                        onCustomHeadUpTilesChanged = onCustomHeadUpTilesChanged,
                        onOpenHeadUpSlotPicker = onOpenHeadUpSlotPicker,
                        onExpandQsPanelPortraitChanged = onExpandQsPanelPortraitChanged,
                        onQsPanelWidthPercentChanged = onQsPanelWidthPercentChanged,
                        onQsTileColumnsChanged = onQsTileColumnsChanged,
                        onPortraitSplitShadeChanged = onPortraitSplitShadeChanged,
                        onPortraitSplitShadeCustomColumnsChanged = onPortraitSplitShadeCustomColumnsChanged,
                        onPortraitSplitShadeTileColumnsChanged = onPortraitSplitShadeTileColumnsChanged,
                        onSplitShadeAlignNotificationsChanged = onSplitShadeAlignNotificationsChanged,
                        onCustomizeSliderStyleChanged = onCustomizeSliderStyleChanged,
                        onSliderStyleValueChanged = onSliderStyleValueChanged,
                        onSwapSlidersPositionChanged = onSwapSlidersPositionChanged,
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
    onQsRoundCornerChanged: (Boolean) -> Unit,
    onQsHeadUpRoundCornerRadiusChanged: (Int) -> Unit,
    onQsTileRoundCornerRadiusChanged: (Int) -> Unit,
    onCustomQsColorChanged: (Boolean) -> Unit,
    onCustomQsActiveColorTextChanged: (String) -> Unit,
    onCustomQsActiveColorEditingFinished: () -> Unit,
    onCustomLabelColorChanged: (Boolean) -> Unit,
    onCustomLabelActiveColorTextChanged: (String) -> Unit,
    onCustomLabelActiveColorEditingFinished: () -> Unit,
    onCustomSecondLabelColorChanged: (Boolean) -> Unit,
    onCustomSecondLabelActiveColorTextChanged: (String) -> Unit,
    onCustomSecondLabelActiveColorEditingFinished: () -> Unit,
    headUpTileColorCallbacks: HeadUpTileColorCallbacks,
    onNoTileLabelsChanged: (Boolean) -> Unit,
    onMediaOutputDialogCenterChanged: (Boolean) -> Unit,
    onMediaOutputDialogColorChanged: (Boolean) -> Unit,
    onCustomQsColorSwitchChanged: (Boolean) -> Unit,
    onNotificationCenterBlurEnabledChanged: (Boolean) -> Unit,
    onNotificationCenterBlurPercentChanged: (Int) -> Unit,
    onVolumeSliderPercentageChanged: (Boolean) -> Unit,
    onVolumeSliderFidelityChanged: (Boolean) -> Unit,
    onBrightnessSliderPercentageChanged: (Boolean) -> Unit,
    onControlCenterLongPressChanged: (Boolean) -> Unit,
    onVolumeDetailPanelChanged: (Boolean) -> Unit,
    onHideDetailIndicatorChanged: (Boolean) -> Unit,
    onCustomHeadUpTilesChanged: (Boolean) -> Unit,
    onOpenHeadUpSlotPicker: (Int) -> Unit,
    onExpandQsPanelPortraitChanged: (Boolean) -> Unit,
    onQsPanelWidthPercentChanged: (Int) -> Unit,
    onQsTileColumnsChanged: (Int) -> Unit,
    onPortraitSplitShadeChanged: (Boolean) -> Unit,
    onPortraitSplitShadeCustomColumnsChanged: (Boolean) -> Unit,
    onPortraitSplitShadeTileColumnsChanged: (Int) -> Unit,
    onSplitShadeAlignNotificationsChanged: (Boolean) -> Unit,
    onCustomizeSliderStyleChanged: (Boolean) -> Unit,
    onSliderStyleValueChanged: (Boolean) -> Unit,
    onSwapSlidersPositionChanged: (Boolean) -> Unit,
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
                            title = stringResource(R.string.system_ui_control_center_notification_center_blur_strength_title),
                            value = state.notificationCenterBlurPercent.toFloat(),
                            valueText = stringResource(
                                R.string.system_ui_control_center_percent_unit,
                                state.notificationCenterBlurPercent
                            ),
                            valueRange = 0f..100f,
                            steps = 19,
                            onValueChange = { onNotificationCenterBlurPercentChanged(snapToAccuratePercent(it)) },
                            key = "control_center_notification_blur_strength"
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_tiles),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_hide_detail_indicator_title),
                        checked = state.hideDetailIndicatorEnabled,
                        onCheckedChange = onHideDetailIndicatorChanged,
                        key = "control_center_hide_detail_indicator"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_head_up_tiles_title),
                        summary = stringResource(R.string.system_ui_control_center_custom_head_up_tiles_summary),
                        checked = state.customHeadUpTiles,
                        onCheckedChange = onCustomHeadUpTilesChanged,
                        key = "control_center_custom_head_up_tiles"
                    )
                )
                if (state.customHeadUpTiles) {
                    add(
                        SettingItem.Action(
                            title = stringResource(R.string.system_ui_control_center_head_up_tile_slot_1_title),
                            summary = state.headUpTileSlot1Label.ifBlank {
                                stringResource(R.string.system_ui_control_center_head_up_tile_default_label)
                            },
                            trailingContent = {
                                Icon(ZToolIcons.ArrowForward, contentDescription = null)
                            },
                            onClick = { onOpenHeadUpSlotPicker(1) },
                            key = "control_center_head_up_tile_slot_1"
                        )
                    )
                    add(
                        SettingItem.Action(
                            title = stringResource(R.string.system_ui_control_center_head_up_tile_slot_2_title),
                            summary = state.headUpTileSlot2Label.ifBlank {
                                stringResource(R.string.system_ui_control_center_head_up_tile_default_label)
                            },
                            trailingContent = {
                                Icon(ZToolIcons.ArrowForward, contentDescription = null)
                            },
                            onClick = { onOpenHeadUpSlotPicker(2) },
                            key = "control_center_head_up_tile_slot_2"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_long_press_title),
                        checked = state.controlCenterLongPressEnabled,
                        onCheckedChange = onControlCenterLongPressChanged,
                        key = "control_center_long_press"
                    )
                )
                SettingItem.Switch(
                    title = stringResource(R.string.system_ui_media_output_dialog_center_title),
                    summary = stringResource(R.string.system_ui_media_output_dialog_center_summary),
                    checked = state.mediaOutputDialogCenter,
                    onCheckedChange = onMediaOutputDialogCenterChanged,
                    maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                    unsupportedHint = stringResource(R.string.system_ui_media_output_dialog_center_native_summary),
                    key = "control_center_media_output_dialog_center"
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_media_output_dialog_color_title),
                        summary = stringResource(R.string.system_ui_media_output_dialog_color_summary),
                        checked = state.mediaOutputDialogColor,
                        onCheckedChange = onMediaOutputDialogColorChanged,
                        key = "control_center_media_output_dialog_color"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_expand_qs_panel_portrait_title),
                        checked = state.expandQsPanelPortrait,
                        onCheckedChange = onExpandQsPanelPortraitChanged,
                        key = "control_center_expand_qs_panel_portrait"
                    )
                )
                if (state.expandQsPanelPortrait) {
                    add(
                        SettingItem.Slider(
                            title = stringResource(R.string.system_ui_control_center_panel_width_percent_title),
                            value = state.qsPanelWidthPercent.toFloat(),
                            valueText = stringResource(
                                R.string.system_ui_control_center_percent_unit,
                                state.qsPanelWidthPercent
                            ),
                            valueRange = 0f..100f,
                            steps = 19,
                            onValueChange = { onQsPanelWidthPercentChanged(snapToAccuratePercent(it)) },
                            key = "control_center_panel_width_percent"
                        )
                    )
                    add(
                        SettingItem.Slider(
                            title = stringResource(R.string.system_ui_control_center_tile_columns_title),
                            value = state.qsTileColumns.toFloat(),
                            valueText = state.qsTileColumns.toString(),
                            valueRange = 0f..10f,
                            steps = 9,
                            onValueChange = { onQsTileColumnsChanged(it.toInt()) },
                            key = "control_center_tile_columns"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_portrait_split_shade_title),
                        summary = stringResource(R.string.system_ui_control_center_portrait_split_shade_summary),
                        checked = state.portraitSplitShade,
                        onCheckedChange = onPortraitSplitShadeChanged,
                        key = "control_center_portrait_split_shade"
                    )
                )
                if (state.portraitSplitShade) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_portrait_split_shade_custom_columns_title),
                            summary = stringResource(R.string.system_ui_control_center_portrait_split_shade_custom_columns_summary),
                            checked = state.portraitSplitShadeCustomColumns,
                            onCheckedChange = onPortraitSplitShadeCustomColumnsChanged,
                            key = "control_center_portrait_split_shade_custom_columns"
                        )
                    )
                    if (state.portraitSplitShadeCustomColumns) {
                        add(
                            SettingItem.Slider(
                                title = stringResource(R.string.system_ui_control_center_portrait_split_shade_tile_columns_title),
                                value = state.portraitSplitShadeTileColumns.toFloat(),
                                valueText = state.portraitSplitShadeTileColumns.toString(),
                                valueRange = ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN.toFloat()..
                                    ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX.toFloat(),
                                steps = ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX -
                                    ControlCenterSettingsRepository.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN - 1,
                                onValueChange = { onPortraitSplitShadeTileColumnsChanged(it.roundToInt()) },
                                key = "control_center_portrait_split_shade_tile_columns"
                            )
                        )
                    }
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_split_shade_align_notifications_title),
                        summary = stringResource(R.string.system_ui_control_center_split_shade_align_notifications_summary),
                        checked = state.splitShadeAlignNotifications,
                        onCheckedChange = onSplitShadeAlignNotificationsChanged,
                        key = "control_center_split_shade_align_notifications"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_control_center_tile_radius),
                        summary = stringResource(R.string.system_ui_control_center_custom_control_center_tile_radius_summary),
                        checked = state.qsRoundCorner,
                        onCheckedChange = onQsRoundCornerChanged,
                        key = "control_center_custom_tile_radius"
                    )
                )
                add(
                    SettingItem.Custom(
                        content = {
                            QsRoundCornerRadius(
                                state = state,
                                onQsHeadUpRoundCornerRadiusChanged = onQsHeadUpRoundCornerRadiusChanged,
                                onQsTileRoundCornerRadiusChanged = onQsTileRoundCornerRadiusChanged
                            )
                        },
                        key = "control_center_head_up_corner_radius"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_qs_color_general_switch),
                        checked = state.customQsColorGeneralSwitch,
                        onCheckedChange = onCustomQsColorSwitchChanged,
                        key = "control_center_custom_qs_color_general"
                    )
                )
                if (state.customQsColorGeneralSwitch) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_qs_color_title),
                            checked = state.customQsColor,
                            onCheckedChange = onCustomQsColorChanged,
                            key = "control_center_custom_qs_color"
                        )
                    )
                    if (state.customQsColor) {
                        add(
                            SettingItem.Custom(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_control_center_custom_qs_active_color_title),
                                        value = state.customQsActiveColorText,
                                        onValueChange = onCustomQsActiveColorTextChanged,
                                        defaultText = "BFADD8E6",
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = onCustomQsActiveColorEditingFinished
                                    )
                                },
                                key = "control_center_custom_qs_active_color"
                            )
                        )
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_label_color_title),
                            checked = state.customLabelColor,
                            onCheckedChange = onCustomLabelColorChanged,
                            key = "control_center_custom_label_color"
                        )
                    )
                    if (state.customLabelColor) {
                        add(
                            SettingItem.Custom(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_control_center_custom_label_active_color_title),
                                        value = state.customLabelActiveColorText,
                                        onValueChange = onCustomLabelActiveColorTextChanged,
                                        defaultText = "FFFFFFFF",
                                        summary = stringResource(R.string.system_ui_control_center_custom_label_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = onCustomLabelActiveColorEditingFinished
                                    )
                                },
                                key = "control_center_custom_label_active_color"
                            )
                        )
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_second_label_color_title),
                            checked = state.customSecondLabelColor,
                            onCheckedChange = onCustomSecondLabelColorChanged,
                            key = "control_center_custom_second_label_color"
                        )
                    )
                    if (state.customSecondLabelColor) {
                        add(
                            SettingItem.Custom(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_control_center_custom_second_label_active_color_title),
                                        value = state.customSecondLabelActiveColorText,
                                        onValueChange = onCustomSecondLabelActiveColorTextChanged,
                                        defaultText = "BFFFFFFF",
                                        summary = stringResource(R.string.system_ui_control_center_custom_second_label_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = onCustomSecondLabelActiveColorEditingFinished
                                    )
                                },
                                key = "control_center_custom_second_label_active_color"
                            )
                        )
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_head_up_1_color_title),
                            summary = stringResource(R.string.system_ui_control_center_custom_head_up_1_color_summary),
                            checked = state.headUpTile1Color.enabled,
                            onCheckedChange = { headUpTileColorCallbacks.onEnabledChanged(1, it) },
                            key = "control_center_custom_head_up_1_color"
                        )
                    )
                    if (state.headUpTile1Color.enabled) {
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_1_bg_color_title,
                            checked = state.headUpTile1Color.bgEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onBgEnabledChanged(1, it) },
                            key = "control_center_custom_head_up_1_bg_color"
                        )
                        if (state.headUpTile1Color.bgEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_1_bg_active_color_title,
                                summaryRes = R.string.system_ui_common_custom_qs_active_color_summary,
                                value = state.headUpTile1Color.bgColorText,
                                defaultText = "BFADD8E6",
                                onValueChange = { headUpTileColorCallbacks.onBgColorTextChanged(1, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onBgColorEditingFinished(1) },
                                key = "control_center_custom_head_up_1_bg_active_color"
                            )
                        }
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_1_label_color_title,
                            checked = state.headUpTile1Color.labelEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onLabelEnabledChanged(1, it) },
                            key = "control_center_custom_head_up_1_label_color"
                        )
                        if (state.headUpTile1Color.labelEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_1_label_active_color_title,
                                summaryRes = R.string.system_ui_control_center_custom_label_active_color_summary,
                                value = state.headUpTile1Color.labelColorText,
                                defaultText = "FFFFFFFF",
                                onValueChange = { headUpTileColorCallbacks.onLabelColorTextChanged(1, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onLabelColorEditingFinished(1) },
                                key = "control_center_custom_head_up_1_label_active_color"
                            )
                        }
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_1_second_label_color_title,
                            checked = state.headUpTile1Color.secondLabelEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onSecondLabelEnabledChanged(1, it) },
                            key = "control_center_custom_head_up_1_second_label_color"
                        )
                        if (state.headUpTile1Color.secondLabelEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_1_second_label_active_color_title,
                                summaryRes = R.string.system_ui_control_center_custom_second_label_active_color_summary,
                                value = state.headUpTile1Color.secondLabelColorText,
                                defaultText = "BFFFFFFF",
                                onValueChange = { headUpTileColorCallbacks.onSecondLabelColorTextChanged(1, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onSecondLabelColorEditingFinished(1) },
                                key = "control_center_custom_head_up_1_second_label_active_color"
                            )
                        }
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_head_up_2_color_title),
                            summary = stringResource(R.string.system_ui_control_center_custom_head_up_2_color_summary),
                            checked = state.headUpTile2Color.enabled,
                            onCheckedChange = { headUpTileColorCallbacks.onEnabledChanged(2, it) },
                            key = "control_center_custom_head_up_2_color"
                        )
                    )
                    if (state.headUpTile2Color.enabled) {
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_2_bg_color_title,
                            checked = state.headUpTile2Color.bgEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onBgEnabledChanged(2, it) },
                            key = "control_center_custom_head_up_2_bg_color"
                        )
                        if (state.headUpTile2Color.bgEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_2_bg_active_color_title,
                                summaryRes = R.string.system_ui_common_custom_qs_active_color_summary,
                                value = state.headUpTile2Color.bgColorText,
                                defaultText = "BFADD8E6",
                                onValueChange = { headUpTileColorCallbacks.onBgColorTextChanged(2, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onBgColorEditingFinished(2) },
                                key = "control_center_custom_head_up_2_bg_active_color"
                            )
                        }
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_2_label_color_title,
                            checked = state.headUpTile2Color.labelEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onLabelEnabledChanged(2, it) },
                            key = "control_center_custom_head_up_2_label_color"
                        )
                        if (state.headUpTile2Color.labelEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_2_label_active_color_title,
                                summaryRes = R.string.system_ui_control_center_custom_label_active_color_summary,
                                value = state.headUpTile2Color.labelColorText,
                                defaultText = "FFFFFFFF",
                                onValueChange = { headUpTileColorCallbacks.onLabelColorTextChanged(2, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onLabelColorEditingFinished(2) },
                                key = "control_center_custom_head_up_2_label_active_color"
                            )
                        }
                        addHeadUpColorChannelSwitch(
                            titleRes = R.string.system_ui_control_center_custom_head_up_2_second_label_color_title,
                            checked = state.headUpTile2Color.secondLabelEnabled,
                            onCheckedChange = { headUpTileColorCallbacks.onSecondLabelEnabledChanged(2, it) },
                            key = "control_center_custom_head_up_2_second_label_color"
                        )
                        if (state.headUpTile2Color.secondLabelEnabled) {
                            addHeadUpColorChannelInput(
                                labelRes = R.string.system_ui_control_center_custom_head_up_2_second_label_active_color_title,
                                summaryRes = R.string.system_ui_control_center_custom_second_label_active_color_summary,
                                value = state.headUpTile2Color.secondLabelColorText,
                                defaultText = "BFFFFFFF",
                                onValueChange = { headUpTileColorCallbacks.onSecondLabelColorTextChanged(2, it) },
                                onEditingFinished = { headUpTileColorCallbacks.onSecondLabelColorEditingFinished(2) },
                                key = "control_center_custom_head_up_2_second_label_active_color"
                            )
                        }
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_no_tile_labels_title),
                            checked = state.noTileLabels,
                            onCheckedChange = onNoTileLabelsChanged,
                            key = "control_center_no_tile_labels"
                        )
                    )
                }
            }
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
                                    text = stringResource(R.string.system_ui_control_center_slider_style_forced_by_qs_panel),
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
                                onShowFormatHelp = onShowFormatHelp
                            )
                        },
                        key = "control_center_custom_date_setting"
                    )
                )
                if (state.customDate) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_clock_text_size_title),
                            checked = state.textSizeEnabled,
                            onCheckedChange = onTextSizeEnabledChanged,
                            key = "control_center_custom_clock_text_size"
                        )
                    )
                }
                if (state.textSizeEnabled) {
                    add(
                        SettingItem.Custom(
                            key = "dyn_control_center_clock_text_size_slider",
                            content = {
                                ClockFormatSlider(
                                    value = state.textSize,
                                    valueText = stringResource(R.string.system_ui_common_sp_unit, state.textSize),
                                    valueRange = 10f..30f,
                                    steps = 39,
                                    onValueChanged = onTextSizeChanged
                                )
                            }
                        )
                    )
                }
                if (state.customDate) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_control_center_custom_clock_letter_spacing_title),
                            checked = state.letterSpacingEnabled,
                            onCheckedChange = onLetterSpacingEnabledChanged,
                            key = "control_center_custom_clock_letter_spacing"
                        )
                    )
                }
                if (state.letterSpacingEnabled) {
                    add(
                        SettingItem.Custom(
                            key = "dyn_control_center_clock_letter_spacing_slider",
                            content = {
                                ClockFormatSlider(
                                    value = state.letterSpacing,
                                    valueText = "%.1f".format(state.letterSpacing),
                                    valueRange = 0f..2f,
                                    steps = 19,
                                    onValueChanged = onLetterSpacingChanged
                                )
                            }
                        )
                    )
                }
                if (state.customDate) {
                    add(
                        SettingItem.Custom(
                            key = "control_center_custom_clock_text_bold",
                            content = {
                                ZToolSwitchRow(
                                    title = stringResource(R.string.system_ui_control_center_custom_clock_text_bold_title),
                                    checked = state.textBold,
                                    onCheckedChange = onTextBoldChanged
                                )
                            }
                        )
                    )
                    add(
                        SettingItem.Custom(
                            key = "control_center_custom_clock_text_color",
                            content = {
                                ZToolSwitchRow(
                                    title = stringResource(R.string.system_ui_control_center_custom_clock_text_color_title),
                                    summary = "#%08X".format(state.controlCenterTextColor),
                                    checked = state.controlCenterTextColorEnabled,
                                    onCheckedChange = onTextColorEnabledChanged
                                )
                                if (state.controlCenterTextColorEnabled) {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_common_select_font_color_title),
                                        value = state.controlCenterTextColorText,
                                        onValueChange = onControlCenterClockColorChange,
                                        defaultText = "FFFFFFFF",
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = onFinishControlCenterClockTextColorEditing
                                    )
                                }
                            }
                        )
                    )
                }
            }
        )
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
private fun QsRoundCornerRadius(
    state: ControlCenterSettingsUiState,
    onQsHeadUpRoundCornerRadiusChanged: (Int) -> Unit,
    onQsTileRoundCornerRadiusChanged: (Int) -> Unit
) {
    if (state.qsRoundCorner) {
        Column(modifier = Modifier
            .fillMaxWidth()) {
            ZToolSliderRow(
                title = stringResource(R.string.system_ui_control_center_head_up_corner_radius),
                value = state.qsHeadUpRoundCornerRadius.toFloat(),
                onValueChange = {
                    onQsHeadUpRoundCornerRadiusChanged(
                        snapToAccurateRadius(it)
                    )
                },
                steps = QS_ROUND_CORNER_STEPS,
                valueRange = 0.0f..96.0f,
                valueText = state.qsHeadUpRoundCornerRadius.toString() + "dp",
            )
            HighlightableSettingRow(highlightKey = "control_center_normal_tile_corner_radius") {
                ZToolSliderRow(
                    title = stringResource(R.string.system_ui_control_center_normal_tile_corner_radius),
                    value = state.qsTileRoundCornerRadius.toFloat(),
                    onValueChange = {
                        onQsTileRoundCornerRadiusChanged(
                            snapToAccurateRadius(it)
                        )
                    },
                    steps = QS_ROUND_CORNER_STEPS,
                    valueRange = 0.0f..96.0f,
                    valueText = state.qsTileRoundCornerRadius.toString() + "dp"
                )
            }
        }
    }
}

@Composable
private fun CustomDateSettingsContent(
    state: ControlCenterSettingsUiState,
    onCustomDateChanged: (Boolean) -> Unit,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit,
    onShowFormatHelp: () -> Unit
) {
    ZToolSwitchRow(
        title = stringResource(R.string.system_ui_control_center_custom_date_setting_title),
        checked = state.customDate,
        onCheckedChange = onCustomDateChanged
    )
    if (state.customDate) {
        IconButton(
            onClick = onShowFormatHelp,
            modifier = Modifier.padding(start = 12.dp)
        ) {
            Icon(
                imageVector = ZToolIcons.Info,
                contentDescription = stringResource(R.string.system_ui_common_tooltip_content_description),
                tint = LocalZToolColorScheme.current.onSurfaceVariant
            )
        }
        CustomDateConfig(
            dateFormat = state.dateFormat,
            datePreview = state.datePreview,
            onDateFormatChanged = onDateFormatChanged,
            onSaveDateFormat = onSaveDateFormat
        )
    }
}

@Composable
private fun CustomDateConfig(
    dateFormat: String,
    datePreview: String,
    onDateFormatChanged: (String) -> Unit,
    onSaveDateFormat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZToolTextInputRow(
                value = dateFormat,
                onValueChange = onDateFormatChanged,
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.system_ui_control_center_controller_date_format),
                horizontalPadding = 0.dp,
                singleLine = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            ZToolButton(onClick = onSaveDateFormat) {
                Text(stringResource(R.string.system_ui_common_save))
            }
        }
        Text(
            text = datePreview,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalZToolColorScheme.current.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
/**
 * Slider-only body for the clock format sub-rows; the enabling switch is a separate
 * SettingItem.Switch so the row heights stay under the shared funnel's control.
 */
private fun ClockFormatSlider(
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChanged: (Float) -> Unit
) {
    ZToolSliderRow(
        value = value,
        valueText = valueText,
        onValueChange = onValueChanged,
        valueRange = valueRange,
        steps = steps
    )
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
            QuickHelpItem("yyyy", stringResource(R.string.system_ui_control_center_format_help_year)),
            QuickHelpItem("MM", stringResource(R.string.system_ui_control_center_format_help_month)),
            QuickHelpItem("dd", stringResource(R.string.system_ui_control_center_format_help_day)),
            QuickHelpItem("E", stringResource(R.string.system_ui_common_format_help_weekday)),
            QuickHelpItem("N", stringResource(R.string.system_ui_common_format_help_lunar_date)),
            QuickHelpItem("J", stringResource(R.string.system_ui_control_center_format_help_solar_term))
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
private fun HeadUpTilePickerDialog(
    slot: Int,
    selectedSpec: String,
    otherSlotSpec: String,
    options: List<HeadUpTileOption>,
    isLoading: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalZToolColorScheme.current
    val scrollState = rememberScrollState()
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.system_ui_control_center_head_up_tile_picker_title, slot))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(scrollState)
            ) {
                HeadUpTilePickerOptionRow(
                    title = stringResource(R.string.system_ui_control_center_head_up_tile_default_label),
                    subtitle = null,
                    selected = selectedSpec.isBlank(),
                    enabled = true,
                    onClick = { onSelect("") }
                )
                when {
                    isLoading && options.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.system_ui_control_center_head_up_tile_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                    options.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.system_ui_control_center_head_up_tile_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                    else -> {
                        options.forEach { option ->
                            val usedByOther = option.spec == otherSlotSpec
                            val subtitle = if (usedByOther) {
                                stringResource(
                                    R.string.system_ui_control_center_head_up_tile_used_by_other_slot
                                )
                            } else {
                                option.spec
                            }
                            HeadUpTilePickerOptionRow(
                                title = option.label,
                                subtitle = subtitle,
                                selected = selectedSpec == option.spec,
                                enabled = !usedByOther,
                                onClick = { onSelect(option.spec) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_cancel),
                isPrimary = false
            )
        }
    )
}

@Composable
private fun HeadUpTilePickerOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalZToolColorScheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = ZToolIcons.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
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
            ZToolTextButton(onClick = onDismiss, text = stringResource(R.string.common_restart_no), isPrimary = false)
        }
    )
}

@Composable
private fun MutableList<SettingItem>.addHeadUpColorChannelSwitch(
    titleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    key: String
) {
    add(
        SettingItem.Switch(
            title = stringResource(titleRes),
            checked = checked,
            onCheckedChange = onCheckedChange,
            key = key
        )
    )
}

@Composable
private fun MutableList<SettingItem>.addHeadUpColorChannelInput(
    labelRes: Int,
    summaryRes: Int,
    value: String,
    defaultText: String,
    onValueChange: (String) -> Unit,
    onEditingFinished: () -> Unit,
    key: String
) {
    add(
        SettingItem.Custom(
            content = {
                ZToolArgbColorTextFieldRow(
                    label = stringResource(labelRes),
                    value = value,
                    onValueChange = onValueChange,
                    defaultText = defaultText,
                    summary = stringResource(summaryRes),
                    errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                    onEditingFinished = onEditingFinished
                )
            },
            key = key
        )
    )
}
