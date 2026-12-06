package com.qimian233.ztool.screens.launcher.grid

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
import com.qimian233.ztool.data.launcher.LauncherGridSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSliderRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.viewmodel.LauncherGridSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherGridSettingsViewModel

@Composable
fun LauncherGridSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherGridSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherGridSettingsViewModelFactory(
                LauncherGridSettingsRepository(context.applicationContext)
            )
        )[LauncherGridSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val restartScopes = remember { listOf(ScopeKeys.LAUNCHER) }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        LauncherGridSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onLauncherNoLabelModeChanged = viewModel::setLauncherNoLabelMode,
            onLauncherDrawerNoLabelModeChanged = viewModel::setLauncherDrawerNoLabelMode,
            onLauncherHideBluePointChanged = viewModel::setLauncherHideBluePoint,
            onCustomGridSizeChanged = viewModel::setCustomGridSize,
            onCustomGridRowChanged = viewModel::setCustomGridRow,
            onCustomGridColumnChanged = viewModel::setCustomGridColumn,
            onWideGridChanged = viewModel::setWideGrid,
            onWideGridSquareChanged = viewModel::setWideGridSquare,
            onWideGridSideInsetChanged = viewModel::setWideGridSideInset,
            onWideGridParityPreset = viewModel::applyColorOsSideInsetPreset,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog,
        onConfirmSystemReboot = viewModel::restartSystem,
        onDismissSystemDialog = viewModel::dismissRestartSystemDialog
    )
}

private class LauncherGridSettingsViewModelFactory(
    private val repository: LauncherGridSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherGridSettingsViewModel::class.java)) {
            return LauncherGridSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherGridSettingsScreen(
    title: String,
    state: LauncherGridSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onLauncherNoLabelModeChanged: (Boolean) -> Unit,
    onLauncherDrawerNoLabelModeChanged: (Boolean) -> Unit,
    onLauncherHideBluePointChanged: (Boolean) -> Unit,
    onCustomGridSizeChanged: (Boolean) -> Unit,
    onCustomGridRowChanged: (Int) -> Unit,
    onCustomGridColumnChanged: (Int) -> Unit,
    onWideGridChanged: (Boolean) -> Unit,
    onWideGridSquareChanged: (Boolean) -> Unit,
    onWideGridSideInsetChanged: (Int) -> Unit,
    onWideGridParityPreset: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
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
                onClick = onRestart,
                icon = { Icon(imageVector = ZToolIcons.Refresh, contentDescription = null) },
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
                    sections = launcherGridSettingsSections(
                        state = state,
                        onLauncherNoLabelModeChanged = onLauncherNoLabelModeChanged,
                        onLauncherDrawerNoLabelModeChanged = onLauncherDrawerNoLabelModeChanged,
                        onLauncherHideBluePointChanged = onLauncherHideBluePointChanged,
                        onCustomGridSizeChanged = onCustomGridSizeChanged,
                        onCustomGridRowChanged = onCustomGridRowChanged,
                        onCustomGridColumnChanged = onCustomGridColumnChanged,
                        onWideGridChanged = onWideGridChanged,
                        onWideGridSquareChanged = onWideGridSquareChanged,
                        onWideGridSideInsetChanged = onWideGridSideInsetChanged,
                        onWideGridParityPreset = onWideGridParityPreset,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherGridSettingsSections(
    state: LauncherGridSettingsUiState,
    onLauncherNoLabelModeChanged: (Boolean) -> Unit,
    onLauncherDrawerNoLabelModeChanged: (Boolean) -> Unit,
    onLauncherHideBluePointChanged: (Boolean) -> Unit,
    onCustomGridSizeChanged: (Boolean) -> Unit,
    onCustomGridRowChanged: (Int) -> Unit,
    onCustomGridColumnChanged: (Int) -> Unit,
    onWideGridChanged: (Boolean) -> Unit,
    onWideGridSquareChanged: (Boolean) -> Unit,
    onWideGridSideInsetChanged: (Int) -> Unit,
    onWideGridParityPreset: () -> Unit,
): List<SettingSection> {
    val labelAndBadgeItems = listOf(
        SettingItem.Switch(
            title = stringResource(R.string.launcher_launcher_no_label_mode_title),
            checked = state.noLabelMode,
            onCheckedChange = onLauncherNoLabelModeChanged,
            key = "launcher_no_label_mode"
        ),
        SettingItem.Switch(
            title = stringResource(R.string.launcher_launcher_drawer_no_label_mode_title),
            checked = state.drawerNoLabelMode,
            onCheckedChange = onLauncherDrawerNoLabelModeChanged,
            key = "launcher_drawer_no_label_mode"
        ),
        SettingItem.Switch(
            title = stringResource(R.string.launcher_launcher_hide_blue_point_title),
            checked = state.hideBluePoint,
            onCheckedChange = onLauncherHideBluePointChanged,
            key = "launcher_hide_blue_point"
        ),
    )

    val customGridItems = buildList {
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_custom_grid_title),
                summary = stringResource(R.string.launcher_custom_grid_summary),
                checked = state.customGridSize,
                onCheckedChange = onCustomGridSizeChanged,
                key = "launcher_custom_grid"
            )
        )
        if (state.customGridSize) {
            add(
                SettingItem.Custom(
                    content = {
                        GridSliderRow(
                            label = stringResource(R.string.launcher_input_row_number_here),
                            value = state.customGridRow,
                            onValueChanged = onCustomGridRowChanged
                        )
                    },
                    key = "launcher_custom_grid_row"
                )
            )
            add(
                SettingItem.Custom(
                    content = {
                        GridSliderRow(
                            label = stringResource(R.string.launcher_input_column_number_here),
                            value = state.customGridColumn,
                            onValueChanged = onCustomGridColumnChanged
                        )
                    },
                    key = "launcher_custom_grid_column"
                )
            )
        }
    }

    val wideGridItems = buildList {
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_wide_grid_title),
                summary = stringResource(R.string.launcher_wide_grid_summary),
                checked = state.wideGrid,
                onCheckedChange = onWideGridChanged,
                key = "launcher_wide_grid"
            )
        )
        if (state.wideGrid) {
            add(
                SettingItem.Switch(
                    title = stringResource(R.string.launcher_wide_grid_square_title),
                    summary = stringResource(R.string.launcher_wide_grid_square_summary),
                    checked = state.wideGridSquare,
                    onCheckedChange = onWideGridSquareChanged,
                    key = "launcher_wide_grid_square"
                )
            )
            add(
                SettingItem.Slider(
                    title = stringResource(R.string.launcher_wide_grid_side_inset_title),
                    summary = stringResource(R.string.launcher_wide_grid_side_inset_summary),
                    value = state.wideGridSideInset.toFloat(),
                    valueText = stringResource(
                        R.string.launcher_wide_grid_side_inset_value,
                        state.wideGridSideInset
                    ),
                    valueRange = LauncherGridSettingsRepository.WIDE_GRID_INSET_MIN.toFloat()..
                        LauncherGridSettingsRepository.WIDE_GRID_INSET_MAX.toFloat(),
                    steps = LauncherGridSettingsRepository.WIDE_GRID_INSET_MAX -
                        LauncherGridSettingsRepository.WIDE_GRID_INSET_MIN - 1,
                    enabled = !state.wideGridSquare,
                    onValueChange = { onWideGridSideInsetChanged(it.toInt()) },
                    key = "launcher_wide_grid_side_inset"
                )
            )
            add(
                SettingItem.Action(
                    title = stringResource(R.string.launcher_wide_grid_parity_preset_title),
                    summary = stringResource(R.string.launcher_wide_grid_parity_preset_summary),
                    onClick = onWideGridParityPreset,
                    enabled = !state.wideGridSquare,
                    key = "launcher_wide_grid_parity_preset"
                )
            )
        }
    }

    return listOf(
        SettingSection(items = labelAndBadgeItems),
        SettingSection(items = customGridItems),
        SettingSection(items = wideGridItems),
    )
}

@Composable
private fun GridSliderRow(
    label: String,
    value: Int,
    onValueChanged: (Int) -> Unit
) {
    ZToolSliderRow(
        title = label,
        value = value.toFloat(),
        valueText = value.toString(),
        onValueChange = { onValueChanged(it.toInt()) },
        valueRange = LauncherGridSettingsRepository.GRID_MIN.toFloat()..
            LauncherGridSettingsRepository.GRID_MAX.toFloat(),
        steps = LauncherGridSettingsRepository.GRID_MAX -
            LauncherGridSettingsRepository.GRID_MIN - 1,
    )
}
