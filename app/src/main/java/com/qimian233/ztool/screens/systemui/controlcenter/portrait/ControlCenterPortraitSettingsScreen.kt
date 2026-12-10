package com.qimian233.ztool.screens.systemui.controlcenter.portrait

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.qimian233.ztool.data.systemui.ControlCenterPortraitSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.viewmodel.ControlCenterPortraitSettingsUiState
import com.qimian233.ztool.viewmodel.ControlCenterPortraitSettingsViewModel
import kotlin.math.roundToInt

private fun snapToAccuratePercent(value: Float): Int {
    return ((value / 5f).roundToInt() * 5).coerceIn(0, 100)
}

@Composable
fun ControlCenterPortraitSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("ControlCenterPortraitSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            ControlCenterPortraitSettingsViewModelFactory(
                ControlCenterPortraitSettingsRepository(context.applicationContext)
            )
        )[ControlCenterPortraitSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val restartScopes = remember { listOf(ScopeKeys.SYSTEM_UI) }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        ControlCenterPortraitSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onExpandQsPanelPortraitChanged = viewModel::setExpandQsPanelPortrait,
            onQsPanelWidthPercentChanged = viewModel::setQsPanelWidthPercent,
            onQsTileColumnsChanged = viewModel::setQsTileColumns,
            onPortraitSplitShadeChanged = viewModel::setPortraitSplitShade,
            onPortraitSplitShadeCustomColumnsChanged = viewModel::setPortraitSplitShadeCustomColumns,
            onPortraitSplitShadeTileColumnsChanged = viewModel::setPortraitSplitShadeTileColumns,
            onSplitShadeAlignNotificationsChanged = viewModel::setSplitShadeAlignNotifications,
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
}

private class ControlCenterPortraitSettingsViewModelFactory(
    private val repository: ControlCenterPortraitSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ControlCenterPortraitSettingsViewModel::class.java)) {
            return ControlCenterPortraitSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun ControlCenterPortraitSettingsScreen(
    title: String,
    state: ControlCenterPortraitSettingsUiState,
    onBack: () -> Unit,
    onExpandQsPanelPortraitChanged: (Boolean) -> Unit,
    onQsPanelWidthPercentChanged: (Int) -> Unit,
    onQsTileColumnsChanged: (Int) -> Unit,
    onPortraitSplitShadeChanged: (Boolean) -> Unit,
    onPortraitSplitShadeCustomColumnsChanged: (Boolean) -> Unit,
    onPortraitSplitShadeTileColumnsChanged: (Int) -> Unit,
    onSplitShadeAlignNotificationsChanged: (Boolean) -> Unit,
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
                    sections = controlCenterPortraitSettingsSections(
                        state = state,
                        onExpandQsPanelPortraitChanged = onExpandQsPanelPortraitChanged,
                        onQsPanelWidthPercentChanged = onQsPanelWidthPercentChanged,
                        onQsTileColumnsChanged = onQsTileColumnsChanged,
                        onPortraitSplitShadeChanged = onPortraitSplitShadeChanged,
                        onPortraitSplitShadeCustomColumnsChanged = onPortraitSplitShadeCustomColumnsChanged,
                        onPortraitSplitShadeTileColumnsChanged = onPortraitSplitShadeTileColumnsChanged,
                        onSplitShadeAlignNotificationsChanged = onSplitShadeAlignNotificationsChanged
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun controlCenterPortraitSettingsSections(
    state: ControlCenterPortraitSettingsUiState,
    onExpandQsPanelPortraitChanged: (Boolean) -> Unit,
    onQsPanelWidthPercentChanged: (Int) -> Unit,
    onQsTileColumnsChanged: (Int) -> Unit,
    onPortraitSplitShadeChanged: (Boolean) -> Unit,
    onPortraitSplitShadeCustomColumnsChanged: (Boolean) -> Unit,
    onPortraitSplitShadeTileColumnsChanged: (Int) -> Unit,
    onSplitShadeAlignNotificationsChanged: (Boolean) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            items = buildList {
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
            }
        ),
        SettingSection(
            items = buildList {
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
                            title = stringResource(
                                R.string.system_ui_control_center_portrait_split_shade_custom_columns_title
                            ),
                            summary = stringResource(
                                R.string.system_ui_control_center_portrait_split_shade_custom_columns_summary
                            ),
                            checked = state.portraitSplitShadeCustomColumns,
                            onCheckedChange = onPortraitSplitShadeCustomColumnsChanged,
                            key = "control_center_portrait_split_shade_custom_columns"
                        )
                    )
                    if (state.portraitSplitShadeCustomColumns) {
                        add(
                            SettingItem.Slider(
                                title = stringResource(
                                    R.string.system_ui_control_center_portrait_split_shade_tile_columns_title
                                ),
                                value = state.portraitSplitShadeTileColumns.toFloat(),
                                valueText = state.portraitSplitShadeTileColumns.toString(),
                                valueRange = ControlCenterPortraitSettingsRepository
                                    .PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN.toFloat()..
                                    ControlCenterPortraitSettingsRepository
                                        .PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX.toFloat(),
                                steps = ControlCenterPortraitSettingsRepository
                                    .PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MAX -
                                    ControlCenterPortraitSettingsRepository
                                        .PORTRAIT_SPLIT_SHADE_TILE_COLUMNS_MIN - 1,
                                onValueChange = { onPortraitSplitShadeTileColumnsChanged(it.roundToInt()) },
                                key = "control_center_portrait_split_shade_tile_columns"
                            )
                        )
                    }
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(
                            R.string.system_ui_control_center_split_shade_align_notifications_title
                        ),
                        summary = stringResource(
                            R.string.system_ui_control_center_split_shade_align_notifications_summary
                        ),
                        checked = state.splitShadeAlignNotifications,
                        onCheckedChange = onSplitShadeAlignNotificationsChanged,
                        key = "control_center_split_shade_align_notifications"
                    )
                )
            }
        )
    )
}
