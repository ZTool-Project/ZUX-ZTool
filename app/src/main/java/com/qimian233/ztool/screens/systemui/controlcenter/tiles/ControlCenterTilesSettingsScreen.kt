package com.qimian233.ztool.screens.systemui.controlcenter.tiles

import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.ControlCenterTilesSettingsRepository
import com.qimian233.ztool.data.systemui.HeadUpTileOption
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.ControlCenterTilesSettingsUiState
import com.qimian233.ztool.viewmodel.ControlCenterTilesSettingsViewModel
import com.qimian233.ztool.viewmodel.HeadUpTileColorUiState
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding

private const val QS_ROUND_CORNER_MIN_RADIUS = 0
private const val QS_ROUND_CORNER_MAX_RADIUS = 96
private const val QS_ROUND_CORNER_STEP_INCREMENTAL = 8
private const val QS_ROUND_CORNER_STEPS =
    (QS_ROUND_CORNER_MAX_RADIUS - QS_ROUND_CORNER_MIN_RADIUS) / QS_ROUND_CORNER_STEP_INCREMENTAL - 1

private fun snapToAccurateRadius(value: Float): Int {
    return ((value / QS_ROUND_CORNER_STEP_INCREMENTAL).roundToInt() * QS_ROUND_CORNER_STEP_INCREMENTAL)
        .coerceIn(QS_ROUND_CORNER_MIN_RADIUS, QS_ROUND_CORNER_MAX_RADIUS)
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
fun ControlCenterTilesSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("ControlCenterTilesSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            ControlCenterTilesSettingsViewModelFactory(
                ControlCenterTilesSettingsRepository(context.applicationContext)
            )
        )[ControlCenterTilesSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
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
    val restartScopes = remember { listOf(ScopeKeys.SYSTEM_UI) }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        ControlCenterTilesSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onQsHeadUpRoundCornerChanged = viewModel::setQsHeadUpRoundCorner,
            onQsTileRoundCornerChanged = viewModel::setQsTileRoundCorner,
            onQsHeadUpRoundCornerRadiusChanged = viewModel::setQsHeadUpRoundCornerRadius,
            onQsTileRoundCornerRadiusChanged = viewModel::setQsTileRoundCornerRadius,
            onCustomQsColorSwitchChanged = viewModel::setCustomQsColorSwitch,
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
            onControlCenterLongPressChanged = viewModel::setControlCenterLongPressEnabled,
            onHideDetailIndicatorChanged = viewModel::setHideDetailIndicatorEnabled,
            onCustomHeadUpTilesChanged = viewModel::setCustomHeadUpTiles,
            onOpenHeadUpSlotPicker = viewModel::openHeadUpSlotPicker,
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog
    )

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

private class ControlCenterTilesSettingsViewModelFactory(
    private val repository: ControlCenterTilesSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ControlCenterTilesSettingsViewModel::class.java)) {
            return ControlCenterTilesSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun ControlCenterTilesSettingsScreen(
    title: String,
    state: ControlCenterTilesSettingsUiState,
    onBack: () -> Unit,
    onQsHeadUpRoundCornerChanged: (Boolean) -> Unit,
    onQsTileRoundCornerChanged: (Boolean) -> Unit,
    onQsHeadUpRoundCornerRadiusChanged: (Int) -> Unit,
    onQsTileRoundCornerRadiusChanged: (Int) -> Unit,
    onCustomQsColorSwitchChanged: (Boolean) -> Unit,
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
    onControlCenterLongPressChanged: (Boolean) -> Unit,
    onHideDetailIndicatorChanged: (Boolean) -> Unit,
    onCustomHeadUpTilesChanged: (Boolean) -> Unit,
    onOpenHeadUpSlotPicker: (Int) -> Unit,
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
                    sections = controlCenterTilesSettingsSections(
                        state = state,
                        onQsHeadUpRoundCornerChanged = onQsHeadUpRoundCornerChanged,
                        onQsTileRoundCornerChanged = onQsTileRoundCornerChanged,
                        onQsHeadUpRoundCornerRadiusChanged = onQsHeadUpRoundCornerRadiusChanged,
                        onQsTileRoundCornerRadiusChanged = onQsTileRoundCornerRadiusChanged,
                        onCustomQsColorSwitchChanged = onCustomQsColorSwitchChanged,
                        onCustomQsColorChanged = onCustomQsColorChanged,
                        onCustomQsActiveColorTextChanged = onCustomQsActiveColorTextChanged,
                        onCustomQsActiveColorEditingFinished = onCustomQsActiveColorEditingFinished,
                        onCustomLabelColorChanged = onCustomLabelColorChanged,
                        onCustomLabelActiveColorTextChanged = onCustomLabelActiveColorTextChanged,
                        onCustomLabelActiveColorEditingFinished = onCustomLabelActiveColorEditingFinished,
                        onCustomSecondLabelColorChanged = onCustomSecondLabelColorChanged,
                        onCustomSecondLabelActiveColorTextChanged = onCustomSecondLabelActiveColorTextChanged,
                        onCustomSecondLabelActiveColorEditingFinished =
                            onCustomSecondLabelActiveColorEditingFinished,
                        headUpTileColorCallbacks = headUpTileColorCallbacks,
                        onNoTileLabelsChanged = onNoTileLabelsChanged,
                        onMediaOutputDialogCenterChanged = onMediaOutputDialogCenterChanged,
                        onMediaOutputDialogColorChanged = onMediaOutputDialogColorChanged,
                        onControlCenterLongPressChanged = onControlCenterLongPressChanged,
                        onHideDetailIndicatorChanged = onHideDetailIndicatorChanged,
                        onCustomHeadUpTilesChanged = onCustomHeadUpTilesChanged,
                        onOpenHeadUpSlotPicker = onOpenHeadUpSlotPicker
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun controlCenterTilesSettingsSections(
    state: ControlCenterTilesSettingsUiState,
    onQsHeadUpRoundCornerChanged: (Boolean) -> Unit,
    onQsTileRoundCornerChanged: (Boolean) -> Unit,
    onQsHeadUpRoundCornerRadiusChanged: (Int) -> Unit,
    onQsTileRoundCornerRadiusChanged: (Int) -> Unit,
    onCustomQsColorSwitchChanged: (Boolean) -> Unit,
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
    onControlCenterLongPressChanged: (Boolean) -> Unit,
    onHideDetailIndicatorChanged: (Boolean) -> Unit,
    onCustomHeadUpTilesChanged: (Boolean) -> Unit,
    onOpenHeadUpSlotPicker: (Int) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_tiles_head_up_title),
            items = buildList {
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
                            labelRes =
                                R.string.system_ui_control_center_custom_head_up_1_second_label_active_color_title,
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
                            labelRes =
                                R.string.system_ui_control_center_custom_head_up_2_second_label_active_color_title,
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
                        title = stringResource(R.string.system_ui_control_center_hide_detail_indicator_title),
                        checked = state.hideDetailIndicatorEnabled,
                        onCheckedChange = onHideDetailIndicatorChanged,
                        key = "control_center_hide_detail_indicator"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_head_up_radius_title),
                        summary = stringResource(
                            R.string.system_ui_control_center_custom_control_center_tile_radius_summary
                        ),
                        checked = state.qsHeadUpRoundCorner,
                        onCheckedChange = onQsHeadUpRoundCornerChanged,
                        key = "control_center_custom_head_up_radius"
                    )
                )
                if (state.qsHeadUpRoundCorner) {
                    add(
                        SettingItem.Slider(
                            title = stringResource(R.string.system_ui_control_center_head_up_corner_radius),
                            value = state.qsHeadUpRoundCornerRadius.toFloat(),
                            valueText = "${state.qsHeadUpRoundCornerRadius}dp",
                            valueRange = QS_ROUND_CORNER_MIN_RADIUS.toFloat()..QS_ROUND_CORNER_MAX_RADIUS.toFloat(),
                            steps = QS_ROUND_CORNER_STEPS,
                            onValueChange = { onQsHeadUpRoundCornerRadiusChanged(snapToAccurateRadius(it)) },
                            key = "control_center_head_up_corner_radius"
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_control_center_tiles_small_title),
            items = buildList {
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
                                        label = stringResource(
                                            R.string.system_ui_control_center_custom_qs_active_color_title
                                        ),
                                        value = state.customQsActiveColorText,
                                        onValueChange = onCustomQsActiveColorTextChanged,
                                        defaultText = "BFADD8E6",
                                        summary = stringResource(
                                            R.string.system_ui_common_custom_qs_active_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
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
                                        label = stringResource(
                                            R.string.system_ui_control_center_custom_label_active_color_title
                                        ),
                                        value = state.customLabelActiveColorText,
                                        onValueChange = onCustomLabelActiveColorTextChanged,
                                        defaultText = "FFFFFFFF",
                                        summary = stringResource(
                                            R.string.system_ui_control_center_custom_label_active_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onCustomLabelActiveColorEditingFinished
                                    )
                                },
                                key = "control_center_custom_label_active_color"
                            )
                        )
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(
                                R.string.system_ui_control_center_custom_second_label_color_title
                            ),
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
                                        label = stringResource(
                                            R.string.system_ui_control_center_custom_second_label_active_color_title
                                        ),
                                        value = state.customSecondLabelActiveColorText,
                                        onValueChange = onCustomSecondLabelActiveColorTextChanged,
                                        defaultText = "BFFFFFFF",
                                        summary = stringResource(
                                            R.string.system_ui_control_center_custom_second_label_active_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onCustomSecondLabelActiveColorEditingFinished
                                    )
                                },
                                key = "control_center_custom_second_label_active_color"
                            )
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
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_custom_normal_tile_radius_title),
                        summary = stringResource(
                            R.string.system_ui_control_center_custom_control_center_tile_radius_summary
                        ),
                        checked = state.qsTileRoundCorner,
                        onCheckedChange = onQsTileRoundCornerChanged,
                        key = "control_center_custom_normal_tile_radius"
                    )
                )
                if (state.qsTileRoundCorner) {
                    add(
                        SettingItem.Slider(
                            title = stringResource(R.string.system_ui_control_center_normal_tile_corner_radius),
                            value = state.qsTileRoundCornerRadius.toFloat(),
                            valueText = "${state.qsTileRoundCornerRadius}dp",
                            valueRange = QS_ROUND_CORNER_MIN_RADIUS.toFloat()..QS_ROUND_CORNER_MAX_RADIUS.toFloat(),
                            steps = QS_ROUND_CORNER_STEPS,
                            onValueChange = { onQsTileRoundCornerRadiusChanged(snapToAccurateRadius(it)) },
                            key = "control_center_normal_tile_corner_radius"
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_common_misc),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_control_center_long_press_title),
                        checked = state.controlCenterLongPressEnabled,
                        onCheckedChange = onControlCenterLongPressChanged,
                        key = "control_center_long_press"
                    )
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
                        title = stringResource(R.string.system_ui_media_output_dialog_center_title),
                        summary = stringResource(R.string.system_ui_media_output_dialog_center_summary),
                        checked = state.mediaOutputDialogCenter,
                        onCheckedChange = onMediaOutputDialogCenterChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = stringResource(
                            R.string.system_ui_media_output_dialog_center_native_summary
                        ),
                        key = "control_center_media_output_dialog_center"
                    )
                )
            }
        )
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
