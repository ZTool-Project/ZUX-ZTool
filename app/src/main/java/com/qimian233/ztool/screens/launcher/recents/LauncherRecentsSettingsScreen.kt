package com.qimian233.ztool.screens.launcher.recents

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
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.data.launcher.LauncherRecentsSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.wallpaperZoomModeDropdown
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.viewmodel.LauncherRecentsSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherRecentsSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherRecentsCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_RECENTS,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val SHOW_RAM_INFO = prefRow(
        pref = PreferenceKeys.LAUNCHER_RECENT_TASK_MEMORY_VIEW,
        titleRes = R.string.launcher_show_ram_info,
        summaryRes = R.string.launcher_show_ram_info_summary
    )
    val BEAUTIFY_RAM_INFO = prefRow(
        pref = PreferenceKeys.BEAUTIFY_RAM_INFO,
        titleRes = R.string.launcher_beautify_ram_info,
        summaryRes = R.string.launcher_beautify_ram_info_summary,
        parent = SHOW_RAM_INFO
    )
    val QUICKSTEP_WALLPAPER_ZOOM = prefRow(
        pref = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM,
        titleRes = R.string.launcher_quickstep_wallpaper_zoom_title,
        summaryRes = R.string.launcher_quickstep_wallpaper_zoom_summary
    )
    val QUICKSTEP_WALLPAPER_ZOOM_MODE = prefRow(
        pref = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE,
        titleRes = R.string.common_wallpaper_zoom_mode_title,
        parent = QUICKSTEP_WALLPAPER_ZOOM
    )
}

@Composable
fun LauncherRecentsSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherRecentsSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherRecentsSettingsViewModelFactory(
                LauncherRecentsSettingsRepository(context.applicationContext)
            )
        )[LauncherRecentsSettingsViewModel::class.java]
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
        LauncherRecentsSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onShowRamInfoChanged = viewModel::setShowRamInfo,
            onBeautifyRamInfoChanged = viewModel::setBeautifyRamInfo,
            onQuickstepWallpaperZoomChanged = viewModel::setQuickstepWallpaperZoom,
            onQuickstepWallpaperZoomModeChanged = viewModel::setQuickstepWallpaperZoomMode,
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

private class LauncherRecentsSettingsViewModelFactory(
    private val repository: LauncherRecentsSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherRecentsSettingsViewModel::class.java)) {
            return LauncherRecentsSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherRecentsSettingsScreen(
    title: String,
    state: LauncherRecentsSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onShowRamInfoChanged: (Boolean) -> Unit,
    onBeautifyRamInfoChanged: (Boolean) -> Unit,
    onQuickstepWallpaperZoomChanged: (Boolean) -> Unit,
    onQuickstepWallpaperZoomModeChanged: (String) -> Unit,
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
                    sections = launcherRecentsSettingsSections(
                        state = state,
                        onShowRamInfoChanged = onShowRamInfoChanged,
                        onBeautifyRamInfoChanged = onBeautifyRamInfoChanged,
                        onQuickstepWallpaperZoomChanged = onQuickstepWallpaperZoomChanged,
                        onQuickstepWallpaperZoomModeChanged = onQuickstepWallpaperZoomModeChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherRecentsSettingsSections(
    state: LauncherRecentsSettingsUiState,
    onShowRamInfoChanged: (Boolean) -> Unit,
    onBeautifyRamInfoChanged: (Boolean) -> Unit,
    onQuickstepWallpaperZoomChanged: (Boolean) -> Unit,
    onQuickstepWallpaperZoomModeChanged: (String) -> Unit,
): List<SettingSection> {
    val items = buildList {
        add(
            LauncherRecentsCatalog.SHOW_RAM_INFO.switchItem(
                checked = state.showRamInfo,
                onCheckedChange = onShowRamInfoChanged
            )
        )
        if (state.showRamInfo) {
            add(
                LauncherRecentsCatalog.BEAUTIFY_RAM_INFO.switchItem(
                    checked = state.beautifyRamInfo,
                    onCheckedChange = onBeautifyRamInfoChanged
                )
            )
        }
        add(
            LauncherRecentsCatalog.QUICKSTEP_WALLPAPER_ZOOM.switchItem(
                checked = state.quickstepWallpaperZoom,
                onCheckedChange = onQuickstepWallpaperZoomChanged
            )
        )
        if (state.quickstepWallpaperZoom) {
            add(
                wallpaperZoomModeDropdown(
                    selectedMode = state.quickstepWallpaperZoomMode,
                    onModeSelected = onQuickstepWallpaperZoomModeChanged,
                    key = LauncherRecentsCatalog.QUICKSTEP_WALLPAPER_ZOOM_MODE.id,
                    options = WallpaperZoomModes.quickstepEntries
                )
            )
        }
    }
    return listOf(SettingSection(items = items))
}
