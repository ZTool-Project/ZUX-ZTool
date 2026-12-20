package com.qimian233.ztool.screens.systemui.controlcenter.portrait

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object ControlCenterPortraitCatalog : ScreenCatalog(
    route = HiddenRoute.SYSTEM_UI_CONTROL_CENTER_PORTRAIT,
    groupTitleRes = R.string.system_ui_app_name,
    groupSuffixRes = R.string.system_ui_control_center_title_suffix,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val EXPAND_QS_PANEL_PORTRAIT = prefRow(
        pref = PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT,
        titleRes = R.string.system_ui_control_center_expand_qs_panel_portrait_title
    )
    val PANEL_WIDTH_PERCENT = prefRow(
        pref = PreferenceKeys.QS_PANEL_WIDTH_PERCENT,
        titleRes = R.string.system_ui_control_center_panel_width_percent_title,
        parent = EXPAND_QS_PANEL_PORTRAIT
    )
    val TILE_COLUMNS = prefRow(
        pref = PreferenceKeys.QS_TILE_COLUMNS,
        titleRes = R.string.system_ui_control_center_tile_columns_title,
        parent = EXPAND_QS_PANEL_PORTRAIT
    )
    val PORTRAIT_SPLIT_SHADE = prefRow(
        pref = PreferenceKeys.PORTRAIT_SPLIT_SHADE,
        titleRes = R.string.system_ui_control_center_portrait_split_shade_title,
        summaryRes = R.string.system_ui_control_center_portrait_split_shade_summary
    )
    val PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS = prefRow(
        pref = PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS,
        titleRes = R.string.system_ui_control_center_portrait_split_shade_custom_columns_title,
        summaryRes = R.string.system_ui_control_center_portrait_split_shade_custom_columns_summary,
        parent = PORTRAIT_SPLIT_SHADE
    )
    val PORTRAIT_SPLIT_SHADE_TILE_COLUMNS = prefRow(
        pref = PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
        titleRes = R.string.system_ui_control_center_portrait_split_shade_tile_columns_title,
        parent = PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS
    )
}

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
                    sections = controlCenterPortraitSettingsSections(
                        state = state,
                        onExpandQsPanelPortraitChanged = onExpandQsPanelPortraitChanged,
                        onQsPanelWidthPercentChanged = onQsPanelWidthPercentChanged,
                        onQsTileColumnsChanged = onQsTileColumnsChanged,
                        onPortraitSplitShadeChanged = onPortraitSplitShadeChanged,
                        onPortraitSplitShadeCustomColumnsChanged = onPortraitSplitShadeCustomColumnsChanged,
                        onPortraitSplitShadeTileColumnsChanged = onPortraitSplitShadeTileColumnsChanged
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
    onPortraitSplitShadeTileColumnsChanged: (Int) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            items = buildList {
                add(
                    ControlCenterPortraitCatalog.EXPAND_QS_PANEL_PORTRAIT.switchItem(
                        checked = state.expandQsPanelPortrait,
                        onCheckedChange = onExpandQsPanelPortraitChanged
                    )
                )
                if (state.expandQsPanelPortrait) {
                    add(
                        ControlCenterPortraitCatalog.PANEL_WIDTH_PERCENT.sliderItem(
                            value = state.qsPanelWidthPercent.toFloat(),
                            valueText = stringResource(
                                R.string.system_ui_control_center_percent_unit,
                                state.qsPanelWidthPercent
                            ),
                            valueRange = 0f..100f,
                            steps = 19,
                            onValueChange = { onQsPanelWidthPercentChanged(snapToAccuratePercent(it)) }
                        )
                    )
                    add(
                        ControlCenterPortraitCatalog.TILE_COLUMNS.sliderItem(
                            value = state.qsTileColumns.toFloat(),
                            valueText = state.qsTileColumns.toString(),
                            valueRange = 0f..10f,
                            steps = 9,
                            onValueChange = { onQsTileColumnsChanged(it.toInt()) }
                        )
                    )
                }
            }
        ),
        SettingSection(
            items = buildList {
                add(
                    ControlCenterPortraitCatalog.PORTRAIT_SPLIT_SHADE.switchItem(
                        checked = state.portraitSplitShade,
                        onCheckedChange = onPortraitSplitShadeChanged
                    )
                )
                if (state.portraitSplitShade) {
                    add(
                        ControlCenterPortraitCatalog.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.switchItem(
                            checked = state.portraitSplitShadeCustomColumns,
                            onCheckedChange = onPortraitSplitShadeCustomColumnsChanged
                        )
                    )
                    if (state.portraitSplitShadeCustomColumns) {
                        add(
                            ControlCenterPortraitCatalog.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.sliderItem(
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
                                onValueChange = { onPortraitSplitShadeTileColumnsChanged(it.roundToInt()) }
                            )
                        )
                    }
                }
            }
        )
    )
}
