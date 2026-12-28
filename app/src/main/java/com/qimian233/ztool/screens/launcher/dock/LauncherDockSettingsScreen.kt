package com.qimian233.ztool.screens.launcher.dock

import android.widget.Toast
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
import com.qimian233.ztool.data.launcher.LauncherDockSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.viewmodel.LauncherDockSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherDockSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.search.SearchParentMode
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherDockCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_DOCK,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val DISABLE_RECENT_APP_DISPLAY = prefRow(
        pref = PreferenceKeys.DISABLE_RECENT_APPS_DISPLAY,
        titleRes = R.string.launcher_disable_recent_app_display
    )
    val DISABLE_DOCK_BAR = prefRow(
        pref = PreferenceKeys.DISABLE_DOCK_BAR,
        titleRes = R.string.launcher_disable_dock_bar_title,
        summaryRes = R.string.launcher_disable_dock_bar_summary
    )
    val LARGER_DOCK = prefRow(
        pref = PreferenceKeys.ZUI_LAUNCHER_HOTSEAT,
        titleRes = R.string.launcher_larger_dock_title,
        parent = DISABLE_DOCK_BAR,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val DISABLE_DOCK_BACKGROUND = prefRow(
        pref = PreferenceKeys.DISABLE_DOCK_BACKGROUND,
        titleRes = R.string.launcher_disable_dock_background_title,
        summaryRes = R.string.launcher_disable_dock_background_summary,
        parent = DISABLE_DOCK_BAR,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
}

@Composable
fun LauncherDockSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherDockSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherDockSettingsViewModelFactory(
                LauncherDockSettingsRepository(context.applicationContext)
            )
        )[LauncherDockSettingsViewModel::class.java]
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
        LauncherDockSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onDisableRecentAppDisplayChanged = viewModel::setDisableRecentAppDisplay,
            onMoreBigDockChanged = viewModel::setMoreBigDock,
            onDisableDockBarChanged = viewModel::setDisableDockBar,
            onDisableDockBackgroundChanged = viewModel::setDisableDockBackground,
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

    if (uiState.showDisableDockWarningDialog) {
        DisableDockWarningDialog(
            onConfirm = viewModel::dismissDisableDockWarningDialog,
            onDoNotShowAgain = {
                viewModel.confirmDisableDockWarning()
                Toast.makeText(context, R.string.common_no_tip_next_time, Toast.LENGTH_SHORT).show()
            }
        )
    }
}

private class LauncherDockSettingsViewModelFactory(
    private val repository: LauncherDockSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherDockSettingsViewModel::class.java)) {
            return LauncherDockSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherDockSettingsScreen(
    title: String,
    state: LauncherDockSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onDisableRecentAppDisplayChanged: (Boolean) -> Unit,
    onMoreBigDockChanged: (Boolean) -> Unit,
    onDisableDockBarChanged: (Boolean) -> Unit,
    onDisableDockBackgroundChanged: (Boolean) -> Unit,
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
                    .fillMaxHeight()
                    .zToolContentWidthCap()
                    .verticalScroll(scrollState)
                    .zToolPagePadding()
            ) {
                ZToolSettingsList(
                    sections = launcherDockSettingsSections(
                        state = state,
                        onDisableRecentAppDisplayChanged = onDisableRecentAppDisplayChanged,
                        onMoreBigDockChanged = onMoreBigDockChanged,
                        onDisableDockBarChanged = onDisableDockBarChanged,
                        onDisableDockBackgroundChanged = onDisableDockBackgroundChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherDockSettingsSections(
    state: LauncherDockSettingsUiState,
    onDisableRecentAppDisplayChanged: (Boolean) -> Unit,
    onMoreBigDockChanged: (Boolean) -> Unit,
    onDisableDockBarChanged: (Boolean) -> Unit,
    onDisableDockBackgroundChanged: (Boolean) -> Unit,
): List<SettingSection> {
    val items = buildList {
        if (!state.disableDockBar) {
            add(
                LauncherDockCatalog.DISABLE_RECENT_APP_DISPLAY.switchItem(
                    checked = state.disableRecentAppDisplay,
                    onCheckedChange = onDisableRecentAppDisplayChanged
                )
            )
            add(
                LauncherDockCatalog.LARGER_DOCK.switchItem(
                    checked = state.moreBigDock,
                    onCheckedChange = onMoreBigDockChanged
                )
            )
        }
        add(
            LauncherDockCatalog.DISABLE_DOCK_BAR.switchItem(
                checked = state.disableDockBar,
                onCheckedChange = onDisableDockBarChanged
            )
        )
        if (!state.disableDockBar) {
            add(
                LauncherDockCatalog.DISABLE_DOCK_BACKGROUND.switchItem(
                    checked = state.disableDockBackground,
                    onCheckedChange = onDisableDockBackgroundChanged
                )
            )
        }
    }
    return listOf(SettingSection(items = items))
}

@Composable
private fun DisableDockWarningDialog(
    onConfirm: () -> Unit,
    onDoNotShowAgain: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onConfirm,
        title = { Text(stringResource(R.string.launcher_disable_dock_warning_title)) },
        text = { Text(stringResource(R.string.launcher_disable_dock_warning_message)) },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = stringResource(R.string.common_confirm))
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDoNotShowAgain,
                text = stringResource(R.string.common_do_not_show_again),
                isPrimary = false
            )
        }
    )
}
