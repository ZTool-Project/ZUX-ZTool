package com.qimian233.ztool.screens.launcher.shortcuts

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
import com.qimian233.ztool.data.launcher.LauncherShortcutsSettingsRepository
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
import com.qimian233.ztool.viewmodel.LauncherShortcutsSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherShortcutsSettingsViewModel
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherShortcutsCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_SHORTCUTS,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val SHARE_APP_SHORTCUT = prefRow(
        pref = PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT,
        titleRes = R.string.launcher_share_app_shortcut_title
    )
    val SHARE_APP_RENAME = prefRow(
        pref = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME,
        titleRes = R.string.launcher_share_app_rename_title,
        parent = SHARE_APP_SHORTCUT
    )
    val SHARE_APP_APKS = prefRow(
        pref = PreferenceKeys.LAUNCHER_SHARE_APP_APKS,
        titleRes = R.string.launcher_share_app_apks_title,
        parent = SHARE_APP_SHORTCUT
    )
    val POPUP_SHORTCUT_COLUMNS = prefRow(
        pref = PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS,
        titleRes = R.string.launcher_popup_shortcut_columns_title,
        summaryRes = R.string.launcher_popup_shortcut_columns_summary
    )
    val POPUP_SHORTCUT_COLUMNS_COUNT = prefRow(
        pref = PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT,
        titleRes = R.string.launcher_popup_shortcut_columns_count_title,
        parent = POPUP_SHORTCUT_COLUMNS
    )
}

@Composable
fun LauncherShortcutsSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherShortcutsSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherShortcutsSettingsViewModelFactory(
                LauncherShortcutsSettingsRepository(context.applicationContext)
            )
        )[LauncherShortcutsSettingsViewModel::class.java]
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
        LauncherShortcutsSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onShareAppShortcutChanged = viewModel::setShareAppShortcut,
            onShareAppRenameChanged = viewModel::setShareAppRename,
            onShareAppApksChanged = viewModel::setShareAppApks,
            onPopupShortcutColumnsChanged = viewModel::setPopupShortcutColumns,
            onPopupShortcutColumnsCountChanged = viewModel::setPopupShortcutColumnsCount,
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

private class LauncherShortcutsSettingsViewModelFactory(
    private val repository: LauncherShortcutsSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherShortcutsSettingsViewModel::class.java)) {
            return LauncherShortcutsSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherShortcutsSettingsScreen(
    title: String,
    state: LauncherShortcutsSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onShareAppShortcutChanged: (Boolean) -> Unit,
    onShareAppRenameChanged: (Boolean) -> Unit,
    onShareAppApksChanged: (Boolean) -> Unit,
    onPopupShortcutColumnsChanged: (Boolean) -> Unit,
    onPopupShortcutColumnsCountChanged: (Int) -> Unit,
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
                    sections = launcherShortcutsSettingsSections(
                        state = state,
                        onShareAppShortcutChanged = onShareAppShortcutChanged,
                        onShareAppRenameChanged = onShareAppRenameChanged,
                        onShareAppApksChanged = onShareAppApksChanged,
                        onPopupShortcutColumnsChanged = onPopupShortcutColumnsChanged,
                        onPopupShortcutColumnsCountChanged = onPopupShortcutColumnsCountChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherShortcutsSettingsSections(
    state: LauncherShortcutsSettingsUiState,
    onShareAppShortcutChanged: (Boolean) -> Unit,
    onShareAppRenameChanged: (Boolean) -> Unit,
    onShareAppApksChanged: (Boolean) -> Unit,
    onPopupShortcutColumnsChanged: (Boolean) -> Unit,
    onPopupShortcutColumnsCountChanged: (Int) -> Unit,
): List<SettingSection> {
    val items = buildList {
        add(
            LauncherShortcutsCatalog.SHARE_APP_SHORTCUT.switchItem(
                checked = state.shareAppShortcut,
                onCheckedChange = onShareAppShortcutChanged
            )
        )
        if (state.shareAppShortcut) {
            add(
                LauncherShortcutsCatalog.SHARE_APP_RENAME.switchItem(
                    checked = state.shareAppRename,
                    onCheckedChange = onShareAppRenameChanged
                )
            )
            add(
                LauncherShortcutsCatalog.SHARE_APP_APKS.switchItem(
                    checked = state.shareAppApks,
                    onCheckedChange = onShareAppApksChanged
                )
            )
        }
        add(
            LauncherShortcutsCatalog.POPUP_SHORTCUT_COLUMNS.switchItem(
                checked = state.popupShortcutColumns,
                onCheckedChange = onPopupShortcutColumnsChanged
            )
        )
        if (state.popupShortcutColumns) {
            add(
                LauncherShortcutsCatalog.POPUP_SHORTCUT_COLUMNS_COUNT.sliderItem(
                    value = state.popupShortcutColumnsCount.toFloat(),
                    valueText = state.popupShortcutColumnsCount.toString(),
                    valueRange = LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MIN.toFloat()..
                        LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MAX.toFloat(),
                    steps = LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MAX -
                        LauncherShortcutsSettingsRepository.POPUP_SHORTCUT_COLUMNS_MIN - 1,
                    onValueChange = { onPopupShortcutColumnsCountChanged(it.roundToInt()) }
                )
            )
        }
    }
    return listOf(SettingSection(items = items))
}
