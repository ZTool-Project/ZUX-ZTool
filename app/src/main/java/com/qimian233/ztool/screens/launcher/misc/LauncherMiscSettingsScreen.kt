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
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherMiscCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_MISC,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val FORCE_STOP_MODE = prefRow(
        pref = PreferenceKeys.DISABLE_FORCE_STOP,
        titleRes = R.string.launcher_disable_force_stop_enable_title,
        summaryRes = R.string.launcher_disable_force_stop_enable_summary
    )
    val FORCE_STOP_WHITELIST = prefRow(
        pref = PreferenceKeys.FORCE_STOP_WHITE_LIST,
        titleRes = R.string.launcher_disable_force_stop_enable_title,
        summaryRes = R.string.launcher_protected_apps_summary,
        parent = FORCE_STOP_MODE
    )
    val CLOUD_FOLDER_AUTO_DISMISS = prefRow(
        pref = PreferenceKeys.DISMISS_CLOUD_FOLDER_CONFIRMATION,
        titleRes = R.string.launcher_cloud_folder_auto_dismiss_title
    )
    val BATCH_UNINSTALL = prefRow(
        pref = PreferenceKeys.LAUNCHER_BATCH_UNINSTALL,
        titleRes = R.string.launcher_launcher_batch_uninstall
    )
    val LIQUID_GLASS = prefRow(
        pref = PreferenceKeys.LAUNCHER_LIQUID_GLASS,
        titleRes = R.string.launcher_liquid_glass_title,
        summaryRes = R.string.launcher_liquid_glass_summary
    )
    val INTERRUPT_SENSITIVITY = prefRow(
        pref = PreferenceKeys.LAUNCHER_INTERRUPT_SENSITIVITY,
        titleRes = R.string.launcher_interrupt_sensitivity_title,
        summaryRes = R.string.launcher_interrupt_sensitivity_summary
    )
}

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
            onCloudFolderDismissChanged = viewModel::setCloudFolderAutoDismiss,
            onLauncherBatchUninstallChanged = viewModel::setLauncherBatchUninstall,
            onLauncherLiquidGlassChanged = viewModel::setLauncherLiquidGlass,
            onLauncherInterruptSensitivityChanged = viewModel::setLauncherInterruptSensitivity,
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
    onCloudFolderDismissChanged: (Boolean) -> Unit,
    onLauncherBatchUninstallChanged: (Boolean) -> Unit,
    onLauncherLiquidGlassChanged: (Boolean) -> Unit,
    onLauncherInterruptSensitivityChanged: (Boolean) -> Unit,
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
                        onCloudFolderDismissChanged = onCloudFolderDismissChanged,
                        onLauncherBatchUninstallChanged = onLauncherBatchUninstallChanged,
                        onLauncherLiquidGlassChanged = onLauncherLiquidGlassChanged,
                        onLauncherInterruptSensitivityChanged = onLauncherInterruptSensitivityChanged,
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
    onCloudFolderDismissChanged: (Boolean) -> Unit,
    onLauncherBatchUninstallChanged: (Boolean) -> Unit,
    onLauncherLiquidGlassChanged: (Boolean) -> Unit,
    onLauncherInterruptSensitivityChanged: (Boolean) -> Unit,
): List<SettingSection> {
    val items = buildList {
        add(
            LauncherMiscCatalog.FORCE_STOP_MODE.customItem(
                content = {
                    ForceStopModeRow(
                        selectedMode = state.forceStopMode,
                        onModeChanged = onForceStopModeChanged
                    )
                }
            )
        )
        if (state.forceStopMode == ForceStopMode.Whitelist) {
            add(
                LauncherMiscCatalog.FORCE_STOP_WHITELIST.customItem(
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
            LauncherMiscCatalog.CLOUD_FOLDER_AUTO_DISMISS.switchItem(
                checked = state.cloudFolderDismiss,
                onCheckedChange = onCloudFolderDismissChanged
            )
        )
        add(
            LauncherMiscCatalog.BATCH_UNINSTALL.switchItem(
                checked = state.launcherBatchUninstall,
                onCheckedChange = onLauncherBatchUninstallChanged
            )
        )
        add(
            LauncherMiscCatalog.LIQUID_GLASS.switchItem(
                checked = state.launcherLiquidGlass,
                onCheckedChange = onLauncherLiquidGlassChanged
            )
        )
        add(
            LauncherMiscCatalog.INTERRUPT_SENSITIVITY.switchItem(
                checked = state.launcherInterruptSensitivity,
                onCheckedChange = onLauncherInterruptSensitivityChanged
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
