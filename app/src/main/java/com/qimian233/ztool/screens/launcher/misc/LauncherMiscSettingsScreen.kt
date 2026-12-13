package com.qimian233.ztool.screens.launcher.misc

import android.app.Activity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.launcher.LauncherMiscSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.utils.AppChooserDialog
import com.qimian233.ztool.viewmodel.ForceStopMode
import com.qimian233.ztool.viewmodel.LauncherMiscSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherMiscSettingsViewModel

@Composable
fun LauncherMiscSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherMiscSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherMiscSettingsViewModelFactory(
                LauncherMiscSettingsRepository(context.applicationContext)
            )
        )[LauncherMiscSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val forceStopTitleString = stringResource(R.string.launcher_force_stop_title)
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val restartScopes = remember { listOf(ScopeKeys.LAUNCHER) }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        LauncherMiscSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onForceStopModeChanged = viewModel::setForceStopMode,
            onSelectForceStopWhitelist = {
                val activity = context as? Activity
                if (activity != null) {
                    AppChooserDialog.show(
                        activity,
                        viewModel.loadUserInstalledPackageNames(),
                        uiState.forceStopWhitelist,
                        forceStopTitleString,
                        object : AppChooserDialog.AppSelectionCallback {
                            override fun onSelected(selectedApps: List<AppChooserDialog.AppInfo>) {
                                viewModel.setForceStopWhitelist(selectedApps.map { it.packageName })
                            }

                            override fun onCancel() = Unit
                        }
                    )
                }
            },
            onCleanSearchChanged = viewModel::setCleanSearch,
            onRemoveSearchRecommendationChanged = viewModel::setRemoveSearchRecommend,
            onRemoveHotWordViewChanged = viewModel::setRemoveHotWordView,
            onCloudFolderDismissChanged = viewModel::setCloudFolderAutoDismiss,
            onLauncherBatchUninstallChanged = viewModel::setLauncherBatchUninstall,
            onLauncherLiquidGlassChanged = viewModel::setLauncherLiquidGlass,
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

private class LauncherMiscSettingsViewModelFactory(
    private val repository: LauncherMiscSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherMiscSettingsViewModel::class.java)) {
            return LauncherMiscSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherMiscSettingsScreen(
    title: String,
    state: LauncherMiscSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onForceStopModeChanged: (ForceStopMode) -> Unit,
    onSelectForceStopWhitelist: () -> Unit,
    onCleanSearchChanged: (Boolean) -> Unit,
    onRemoveSearchRecommendationChanged: (Boolean) -> Unit,
    onRemoveHotWordViewChanged: (Boolean) -> Unit,
    onCloudFolderDismissChanged: (Boolean) -> Unit,
    onLauncherBatchUninstallChanged: (Boolean) -> Unit,
    onLauncherLiquidGlassChanged: (Boolean) -> Unit,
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
                    sections = launcherMiscSettingsSections(
                        state = state,
                        onForceStopModeChanged = onForceStopModeChanged,
                        onSelectForceStopWhitelist = onSelectForceStopWhitelist,
                        onCleanSearchChanged = onCleanSearchChanged,
                        onRemoveSearchRecommendationChanged = onRemoveSearchRecommendationChanged,
                        onRemoveHotWordViewChanged = onRemoveHotWordViewChanged,
                        onCloudFolderDismissChanged = onCloudFolderDismissChanged,
                        onLauncherBatchUninstallChanged = onLauncherBatchUninstallChanged,
                        onLauncherLiquidGlassChanged = onLauncherLiquidGlassChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherMiscSettingsSections(
    state: LauncherMiscSettingsUiState,
    onForceStopModeChanged: (ForceStopMode) -> Unit,
    onSelectForceStopWhitelist: () -> Unit,
    onCleanSearchChanged: (Boolean) -> Unit,
    onRemoveSearchRecommendationChanged: (Boolean) -> Unit,
    onRemoveHotWordViewChanged: (Boolean) -> Unit,
    onCloudFolderDismissChanged: (Boolean) -> Unit,
    onLauncherBatchUninstallChanged: (Boolean) -> Unit,
    onLauncherLiquidGlassChanged: (Boolean) -> Unit,
): List<SettingSection> {
    val items = buildList {
        add(
            SettingItem.Custom(
                content = {
                    ForceStopModeRow(
                        selectedMode = state.forceStopMode,
                        onModeChanged = onForceStopModeChanged
                    )
                },
                key = "launcher_force_stop_mode"
            )
        )
        if (state.forceStopMode == ForceStopMode.Whitelist) {
            add(
                SettingItem.Custom(
                    key = "launcher_force_stop_whitelist",
                    content = {
                        WhitelistRow(
                            whitelistCount = state.forceStopWhitelistCount,
                            onClick = onSelectForceStopWhitelist
                        )
                    }
                )
            )
        }
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_clean_search),
                checked = state.cleanGlobalSearch,
                onCheckedChange = onCleanSearchChanged,
                key = "launcher_clean_search"
            )
        )
        if (state.cleanGlobalSearch) {
            add(
                SettingItem.Switch(
                    title = stringResource(R.string.launcher_remove_search_recommend),
                    checked = state.removeSearchRecommend,
                    onCheckedChange = onRemoveSearchRecommendationChanged,
                    key = "launcher_remove_search_recommend"
                )
            )
            add(
                SettingItem.Switch(
                    title = stringResource(R.string.launcher_remove_hot_word_view),
                    checked = state.removeHotWordView,
                    onCheckedChange = onRemoveHotWordViewChanged,
                    key = "launcher_remove_hot_word_view"
                )
            )
        }
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_cloud_folder_auto_dismiss_title),
                checked = state.cloudFolderDismiss,
                onCheckedChange = onCloudFolderDismissChanged,
                key = "launcher_cloud_folder_auto_dismiss"
            )
        )
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_launcher_batch_uninstall),
                checked = state.launcherBatchUninstall,
                onCheckedChange = onLauncherBatchUninstallChanged,
                key = "launcher_batch_uninstall"
            )
        )
        add(
            SettingItem.Switch(
                title = stringResource(R.string.launcher_liquid_glass_title),
                summary = stringResource(R.string.launcher_liquid_glass_summary),
                checked = state.launcherLiquidGlass,
                onCheckedChange = onLauncherLiquidGlassChanged,
                key = "launcher_liquid_glass"
            )
        )
    }
    return listOf(SettingSection(items = items))
}

@Composable
private fun ForceStopModeRow(
    selectedMode: ForceStopMode,
    onModeChanged: (ForceStopMode) -> Unit
) {
    val options = listOf(
        ForceStopMode.Default to stringResource(R.string.common_select_default),
        ForceStopMode.AllApps to stringResource(R.string.launcher_select_all_app),
        ForceStopMode.Whitelist to stringResource(R.string.common_select_white_list)
    )
    val selectedLabel = options.first { it.first == selectedMode }.second

    ZToolPopupMenuSettingRow(
        title = stringResource(R.string.launcher_disable_force_stop_enable_title),
        summary = stringResource(R.string.launcher_disable_force_stop_enable_summary),
        value = selectedLabel,
        options = options,
        optionLabel = { it.second },
        onOptionSelected = { (mode, _) -> onModeChanged(mode) }
    )
}

@Composable
private fun WhitelistRow(
    whitelistCount: Int,
    onClick: () -> Unit,
    labelRes: Int = R.string.launcher_protected_apps_summary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(labelRes, whitelistCount),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalZToolColorScheme.current.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Icon(
            imageVector = ZToolIcons.ArrowForward,
            contentDescription = null,
            tint = LocalZToolColorScheme.current.onSurfaceVariant
        )
    }
}
