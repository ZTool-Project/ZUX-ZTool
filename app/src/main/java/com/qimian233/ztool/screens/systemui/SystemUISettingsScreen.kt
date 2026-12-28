package com.qimian233.ztool.screens.systemui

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
import com.qimian233.ztool.ui.icons.ZToolIcons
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
import com.qimian233.ztool.data.systemui.SystemUiSettingsRepository
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.SystemUiSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.search.ScreenCatalog

/** Searchable setting rows for this screen. */
internal object SystemUiHubCatalog : ScreenCatalog(
    route = FeatureDestination.SystemUi.route,
    groupTitleRes = R.string.system_ui_app_name,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val HUB_STATUS_BAR = row(
        id = "system_ui_hub_status_bar",
        titleRes = R.string.system_ui_status_bar_page_title
    )
    val HUB_LOCK_SCREEN = row(
        id = "system_ui_hub_lock_screen",
        titleRes = R.string.system_ui_lock_screen_page_title
    )
    val HUB_CONTROL_CENTER = row(
        id = "system_ui_hub_control_center",
        titleRes = R.string.system_ui_control_center_page_title
    )
    val HUB_ANIMATION_WALLPAPER = row(
        id = "system_ui_hub_animation_wallpaper",
        titleRes = R.string.system_ui_animation_wallpaper_setting_title
    )
    val HUB_MISC = row(
        id = "system_ui_hub_misc",
        titleRes = R.string.system_ui_common_misc
    )
}

@Composable
fun SystemUiSettingsRoute(
    title: String,
    onBack: () -> Unit,
    onOpenStatusBar: () -> Unit,
    onOpenLockScreen: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAnimationWallpaper: () -> Unit,
    onOpenMisc: () -> Unit
) {
    val owner = LocalViewModelStoreOwner.current
        ?: error("SystemUiSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            SystemUiSettingsViewModelFactory(
                SystemUiSettingsRepository()
            )
        )[SystemUiSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val restartScopes = remember {
        listOf(
            ScopeKeys.SYSTEM_UI,
            ScopeKeys.LAUNCHER,
            ScopeKeys.WALLPAPER_SETTINGS,
            ScopeKeys.SYSTEM_SERVER
        )
    }

    SystemUiSettingsScreen(
        title = title,
        onBack = onBack,
        onOpenStatusBar = onOpenStatusBar,
        onOpenLockScreen = onOpenLockScreen,
        onOpenControlCenter = onOpenControlCenter,
        onOpenAnimationWallpaper = onOpenAnimationWallpaper,
        onOpenMisc = onOpenMisc,
        onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
    )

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

private class SystemUiSettingsViewModelFactory(
    private val repository: SystemUiSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SystemUiSettingsViewModel::class.java)) {
            return SystemUiSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun SystemUiSettingsScreen(
    title: String,
    onBack: () -> Unit,
    onOpenStatusBar: () -> Unit,
    onOpenLockScreen: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAnimationWallpaper: () -> Unit,
    onOpenMisc: () -> Unit,
    onRestartScope: () -> Unit,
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
                    .verticalScroll(rememberScrollState())
                    .zToolPagePadding()
                    .padding(bottom = 88.dp)
            ) {
                ZToolSettingsList(
                    sections = systemUiSettingsSections(
                        onOpenStatusBar = onOpenStatusBar,
                        onOpenLockScreen = onOpenLockScreen,
                        onOpenControlCenter = onOpenControlCenter,
                        onOpenAnimationWallpaper = onOpenAnimationWallpaper,
                        onOpenMisc = onOpenMisc,
                    )
                )
            }
        }
    }
}

@Composable
private fun systemUiSettingsSections(
    onOpenStatusBar: () -> Unit,
    onOpenLockScreen: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAnimationWallpaper: () -> Unit,
    onOpenMisc: () -> Unit,
): List<SettingSection> {

    return listOf(
        SettingSection(
            items = listOf(
                systemUiNavigationItem(
                    title = stringResource(R.string.system_ui_status_bar_page_title),
                    onClick = onOpenStatusBar,
                    key = SystemUiHubCatalog.HUB_STATUS_BAR.id
                ),
                systemUiNavigationItem(
                    title = stringResource(R.string.system_ui_lock_screen_page_title),
                    onClick = onOpenLockScreen,
                    key = SystemUiHubCatalog.HUB_LOCK_SCREEN.id
                ),
                systemUiNavigationItem(
                    title = stringResource(R.string.system_ui_control_center_page_title),
                    onClick = onOpenControlCenter,
                    key = SystemUiHubCatalog.HUB_CONTROL_CENTER.id
                ),
                systemUiNavigationItem(
                    title = stringResource(R.string.system_ui_animation_wallpaper_setting_title),
                    onClick = onOpenAnimationWallpaper,
                    key = SystemUiHubCatalog.HUB_ANIMATION_WALLPAPER.id
                ),
                systemUiNavigationItem(
                    title = stringResource(R.string.system_ui_common_misc),
                    onClick = onOpenMisc,
                    key = SystemUiHubCatalog.HUB_MISC.id
                )
            )
        ),
    )
}

@Composable
private fun systemUiNavigationItem(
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
