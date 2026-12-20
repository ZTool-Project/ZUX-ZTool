package com.qimian233.ztool.screens.launcher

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.launcher.LauncherSettingsRepository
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
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.LauncherSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.search.ScreenCatalog

/** Searchable setting rows for this screen. */
internal object LauncherHubCatalog : ScreenCatalog(
    route = FeatureDestination.Launcher.route,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val HUB_GRID = row(
        id = "launcher_hub_grid",
        titleRes = R.string.launcher_grid_title
    )
    val HUB_ICON = row(
        id = "launcher_hub_icon",
        titleRes = R.string.launcher_icon_title
    )
    val HUB_BIG_FOLDER = row(
        id = "launcher_hub_big_folder",
        titleRes = R.string.launcher_big_folder_title
    )
    val HUB_DOCK = row(
        id = "launcher_hub_dock",
        titleRes = R.string.launcher_dock_title
    )
    val HUB_RECENTS = row(
        id = "launcher_hub_recents",
        titleRes = R.string.launcher_recents_title
    )
    val HUB_SHORTCUTS = row(
        id = "launcher_hub_shortcuts",
        titleRes = R.string.launcher_shortcuts_title
    )
    val HUB_MISC = row(
        id = "launcher_hub_misc",
        titleRes = R.string.launcher_misc_title
    )
}

@Composable
fun LauncherSettingsRoute(
    title: String,
    onBack: () -> Unit,
    onOpenGrid: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenBigFolder: () -> Unit,
    onOpenDock: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenMisc: () -> Unit,
    targetId: String? = null
) {
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherSettingsViewModelFactory(LauncherSettingsRepository())
        )[LauncherSettingsViewModel::class.java]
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
        LauncherSettingsScreen(
            title = title,
            onBack = onBack,
            onOpenGrid = onOpenGrid,
            onOpenIcon = onOpenIcon,
            onOpenBigFolder = onOpenBigFolder,
            onOpenDock = onOpenDock,
            onOpenRecents = onOpenRecents,
            onOpenShortcuts = onOpenShortcuts,
            onOpenMisc = onOpenMisc,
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
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog,
        onConfirmSystemReboot = viewModel::restartSystem,
        onDismissSystemDialog = viewModel::dismissRestartSystemDialog
    )
}

private class LauncherSettingsViewModelFactory(
    private val repository: LauncherSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherSettingsViewModel::class.java)) {
            return LauncherSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherSettingsScreen(
    title: String,
    onBack: () -> Unit,
    onOpenGrid: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenBigFolder: () -> Unit,
    onOpenDock: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenMisc: () -> Unit,
    onRestartScope: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(ZToolIcons.ArrowBack, contentDescription = null)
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
                    sections = launcherSettingsSections(
                        onOpenGrid = onOpenGrid,
                        onOpenIcon = onOpenIcon,
                        onOpenBigFolder = onOpenBigFolder,
                        onOpenDock = onOpenDock,
                        onOpenRecents = onOpenRecents,
                        onOpenShortcuts = onOpenShortcuts,
                        onOpenMisc = onOpenMisc,
                    ),
                    bottomPadding = 88.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherSettingsSections(
    onOpenGrid: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenBigFolder: () -> Unit,
    onOpenDock: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenMisc: () -> Unit,
): List<SettingSection> {
    return listOf(
        SettingSection(
            items = listOf(
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_grid_title),
                    onClick = onOpenGrid,
                    key = LauncherHubCatalog.HUB_GRID.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_icon_title),
                    onClick = onOpenIcon,
                    key = LauncherHubCatalog.HUB_ICON.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_big_folder_title),
                    onClick = onOpenBigFolder,
                    key = LauncherHubCatalog.HUB_BIG_FOLDER.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_dock_title),
                    onClick = onOpenDock,
                    key = LauncherHubCatalog.HUB_DOCK.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_recents_title),
                    onClick = onOpenRecents,
                    key = LauncherHubCatalog.HUB_RECENTS.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_shortcuts_title),
                    onClick = onOpenShortcuts,
                    key = LauncherHubCatalog.HUB_SHORTCUTS.id
                ),
                launcherNavigationItem(
                    title = stringResource(R.string.launcher_misc_title),
                    onClick = onOpenMisc,
                    key = LauncherHubCatalog.HUB_MISC.id
                ),
            )
        )
    )
}

@Composable
private fun launcherNavigationItem(
    title: String,
    onClick: () -> Unit,
    key: String
): SettingItem {
    return SettingItem.Entry(
        title = title,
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
