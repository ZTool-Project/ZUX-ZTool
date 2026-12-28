package com.qimian233.ztool.screens.ztoolsettings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qimian233.ztool.MainActivity
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.LogLevel
import com.qimian233.ztool.screens.search.FeatureSearchBar
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.LocalSearchOverlayState
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolCheckbox
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.utils.LogExportOptions
import com.qimian233.ztool.viewmodel.SettingsUiState
import com.qimian233.ztool.viewmodel.rememberSettingsViewModel
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.MainRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.actionItem
import com.qimian233.ztool.ui.components.dropdownItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object AppSettingsCatalog : ScreenCatalog(
    route = MainRoute.Settings.name,
    groupTitleRes = R.string.page_settings_title
) {
    val BACKUP_CONFIG = row(
        id = "app_settings_backup_config",
        titleRes = R.string.page_settings_backup_config_to_file
    )
    val RESTORE_CONFIG = row(
        id = "app_settings_restore_config",
        titleRes = R.string.page_settings_restore_config_from_file
    )
    val RESTORE_DEFAULT = row(
        id = "app_settings_restore_default",
        titleRes = R.string.page_settings_restore_default_config
    )
    val DISPLAY_ENTRY_IN_SETTINGS = prefRow(
        pref = PreferenceKeys.ZTOOL_SETTINGS_ENTRY,
        titleRes = R.string.page_settings_display_entry_in_settings,
        summaryRes = R.string.page_settings_display_entry_in_settings_summary
    )
    val SHOW_ALL_APPS = prefRow(
        pref = PreferenceKeys.ZTOOL_SETTINGS_SHOW_ALL_APPS,
        titleRes = R.string.page_settings_show_all_apps,
        summaryRes = R.string.page_settings_show_all_apps_summary
    )
    val HIDE_FROM_RECENTS = prefRow(
        pref = PreferenceKeys.HIDE_FROM_RECENTS,
        titleRes = R.string.page_settings_hide_from_recents
    )
    val HIDE_LAUNCHER_ICON = row(
        id = "app_settings_hide_launcher_icon",
        titleRes = R.string.page_settings_hide_launcher_icon,
        summaryRes = R.string.page_settings_hide_launcher_icon_summary
    )
    val AUTO_CHECK_UPDATE = prefRow(
        pref = PreferenceKeys.AUTO_CHECK_UPDATE,
        titleRes = R.string.page_settings_auto_check_update_title
    )
    val USE_GH_PROXY_UPDATE = prefRow(
        pref = PreferenceKeys.USE_GH_PROXY_FOR_UPDATE,
        titleRes = R.string.page_settings_use_gh_proxy_update_title
    )
    val LOG_LEVEL = prefRow(
        pref = PreferenceKeys.LOG_LEVEL,
        titleRes = R.string.page_settings_log_level,
        summaryRes = R.string.page_settings_log_level_summary
    )
    val EXPORT_LOGS = row(
        id = "app_settings_export_logs",
        titleRes = R.string.page_settings_export_logs
    )
    val DELETE_ALL_LOGS = row(
        id = "app_settings_delete_all_logs",
        titleRes = R.string.page_settings_delete_all_logs,
        summaryRes = R.string.page_settings_delete_all_logs_summary
    )
    val UI_THEME = row(
        id = "app_settings_ui_theme",
        titleRes = R.string.page_settings_app_ui_theme_settings
    )
    val LANGUAGE = row(
        id = "app_settings_language",
        titleRes = R.string.page_settings_app_language_settings
    )
    val ADVANCED = row(
        id = "app_settings_advanced",
        titleRes = R.string.page_settings_advanced_title
    )
    val MISC = row(
        id = "app_settings_misc",
        titleRes = R.string.page_settings_misc_title,
        summaryRes = R.string.page_settings_misc_summary
    )
    val ABOUT = row(
        id = "app_settings_about",
        titleRes = R.string.page_settings_show_about_page
    )
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SettingsMainRoute(
    onOpenThemeSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenMisc: () -> Unit,
    onOpenSearchResult: (String) -> Unit = {},
    targetId: String? = null
) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel = rememberSettingsViewModel(activity)
    val uiState by viewModel.uiState.collectAsState()
    var showRestoreConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteLogsConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showExportLogsDialog by rememberSaveable { mutableStateOf(false) }
    var exportIncludeAppLogs by rememberSaveable { mutableStateOf(true) }
    var exportIncludeLsposedLogs by rememberSaveable { mutableStateOf(true) }
    var exportIncludeSystemBrief by rememberSaveable { mutableStateOf(true) }
    var exportIncludeLogcat by rememberSaveable { mutableStateOf(false) }
    fun resetExportOptions() {
        val defaults = LogExportOptions()
        exportIncludeAppLogs = defaults.includeAppLogs
        exportIncludeLsposedLogs = defaults.includeLsposedLogs
        exportIncludeSystemBrief = defaults.includeSystemBrief
        exportIncludeLogcat = defaults.includeLogcat
    }
    val currentExportOptions = LogExportOptions(
        includeAppLogs = exportIncludeAppLogs,
        includeLsposedLogs = exportIncludeLsposedLogs,
        includeSystemBrief = exportIncludeSystemBrief,
        includeLogcat = exportIncludeLogcat,
    )
    val defaultConfigRestoredStr = stringResource(R.string.page_settings_default_config_restored)
    // Docked search is permanently docked under the top bar; only the expanded
    // result state toggles.
    var searchExpanded by remember { mutableStateOf(false) }
    
    val backupSuccessStr = stringResource(R.string.page_settings_config_backup_success)
    val restoreSuccessStr = stringResource(R.string.page_settings_config_restore_success)
    val exportLogsSuccessStr = stringResource(R.string.page_settings_export_logs_success)
    val exportLogsStartedStr = stringResource(R.string.page_settings_export_logs_started)
    val exportLogsFailedStr = stringResource(R.string.page_settings_export_logs_failed)

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.backupConfig(uri) { result ->
                activity.runOnUiThread {
                    if (result) {
                        showSettingsToast(context, backupSuccessStr)
                    }
                }
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreConfig(uri) { result ->
                activity.runOnUiThread {
                    if (result) {
                        showSettingsToast(context, restoreSuccessStr)
                    }
                }
            }
        }
    }
    val exportLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val options = currentExportOptions
        resetExportOptions()
        if (uri != null) {
            // The export now runs logcat/LSPosed sync before zipping, so give
            // immediate feedback instead of a silent multi-second wait.
            Toast.makeText(context, exportLogsStartedStr, Toast.LENGTH_SHORT).show()
            viewModel.exportLogsToUri(uri, options) { success, error ->
                activity.runOnUiThread {
                    Toast.makeText(
                        context,
                        when {
                            success -> exportLogsSuccessStr
                            error != null -> exportLogsFailedStr + error
                            else -> exportLogsFailedStr
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val deleteLogsSuccessStr = stringResource(R.string.page_settings_delete_logs_success)
    val deleteLogsFailedStr = stringResource(R.string.page_settings_delete_logs_failed)

    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SettingsRoute(
            state = uiState,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry,
            onBackup = { backupLauncher.launch(viewModel.backupFileName()) },
            onRestore = { restoreLauncher.launch(arrayOf("application/json")) },
            onRestoreDefault = { showRestoreConfirmDialog = true },
            onOpenThemeSettings = {
                showRestoreConfirmDialog = false
                onOpenThemeSettings()
            },
            onOpenLanguageSettings = { openAppLanguageSettings(context) },
            onLogLevelChanged = viewModel::setLogLevel,
            onEntryDisplayChanged = viewModel::setDisplayEntryInSettings,
            onShowAllAppsChanged = viewModel::setShowAllAppsEnabled,
            onHideFromRecentsChanged = viewModel::setHideFromRecentsEnabled,
            onHideLauncherIconChanged = viewModel::setLauncherIconHidden,
            onAbout = {
                showRestoreConfirmDialog = false
                onOpenAbout()
            },
            onExportLogs = {
                resetExportOptions()
                showExportLogsDialog = true
            },
            onDeleteAllLogs = { showDeleteLogsConfirmDialog = true },
            onOpenAdvanced = onOpenAdvanced,
            onOpenMisc = onOpenMisc,
            onAutoCheckUpdateChanged = viewModel::setAutoCheckUpdateEnabled,
            onGhProxyUpdateChanged = viewModel::setGhProxyUpdateEnabled,
            searchExpanded = searchExpanded,
            onSearchExpandedChange = { expanded ->
                searchExpanded = expanded
            },
            onOpenEntry = { entry ->
                searchExpanded = false
                val route = com.qimian233.ztool.search.SearchIndex.byId(entry.id)?.let {
                    com.qimian233.ztool.search.SearchIndex.targetRoute(it)
                } ?: return@SettingsRoute
                onOpenSearchResult(route)
            }
        )
    }

    SettingsDialogs(
        showRestoreConfirmDialog = showRestoreConfirmDialog,
        showDeleteLogsConfirmDialog = showDeleteLogsConfirmDialog,
        showExportLogsDialog = showExportLogsDialog,
        exportOptions = currentExportOptions,
        onExportOptionsChange = { updated ->
            exportIncludeAppLogs = updated.includeAppLogs
            exportIncludeLsposedLogs = updated.includeLsposedLogs
            exportIncludeSystemBrief = updated.includeSystemBrief
            exportIncludeLogcat = updated.includeLogcat
        },
        onExportLogsConfirm = {
            showExportLogsDialog = false
            exportLogLauncher.launch(viewModel.exportFileName())
        },
        onExportLogsDismiss = {
            showExportLogsDialog = false
            resetExportOptions()
        },
        onRestoreConfirm = {
            viewModel.restoreDefaultConfig()
            showRestoreConfirmDialog = false
            showSettingsToast(context, defaultConfigRestoredStr)
        },
        onRestoreDismiss = {
            showRestoreConfirmDialog = false
        },
        onDeleteLogsConfirm = {
            showDeleteLogsConfirmDialog = false
            viewModel.deleteAllLogs { success ->
                activity.runOnUiThread {
                    showSettingsToast(
                        context,
                        if (success) deleteLogsSuccessStr else deleteLogsFailedStr
                    )
                }
            }
        },
        onDeleteLogsDismiss = {
            showDeleteLogsConfirmDialog = false
        }
    )
}

@Composable
private fun SettingsDialogs(
    showRestoreConfirmDialog: Boolean,
    showDeleteLogsConfirmDialog: Boolean,
    showExportLogsDialog: Boolean,
    exportOptions: LogExportOptions,
    onExportOptionsChange: (LogExportOptions) -> Unit,
    onExportLogsConfirm: () -> Unit,
    onExportLogsDismiss: () -> Unit,
    onRestoreConfirm: () -> Unit,
    onRestoreDismiss: () -> Unit,
    onDeleteLogsConfirm: () -> Unit,
    onDeleteLogsDismiss: () -> Unit
) {
    if (showRestoreConfirmDialog) {
        RestoreDefaultDialog(
            onConfirm = onRestoreConfirm,
            onDismiss = onRestoreDismiss
        )
    }
    if (showDeleteLogsConfirmDialog) {
        DeleteLogsConfirmDialog(
            onConfirm = onDeleteLogsConfirm,
            onDismiss = onDeleteLogsDismiss
        )
    }
    if (showExportLogsDialog) {
        ExportLogsDialog(
            options = exportOptions,
            onOptionsChange = onExportOptionsChange,
            onConfirm = onExportLogsConfirm,
            onDismiss = onExportLogsDismiss
        )
    }
}

private fun openAppLanguageSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        showSettingsToast(context, context.getString(R.string.page_settings_open_app_language_settings_failed))
    }
}

private fun showSettingsToast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

@Composable
private fun SettingsRoute(
    state: SettingsUiState,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onRestoreDefault: () -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenLanguageSettings: () -> Unit,
    onEntryDisplayChanged: (Boolean) -> Unit,
    onShowAllAppsChanged: (Boolean) -> Unit,
    onHideFromRecentsChanged: (Boolean) -> Unit,
    onHideLauncherIconChanged: (Boolean) -> Unit,
    onLogLevelChanged: (LogLevel) -> Unit,
    onAbout: () -> Unit,
    onExportLogs: () -> Unit,
    onDeleteAllLogs: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenMisc: () -> Unit,
    onAutoCheckUpdateChanged: (Boolean) -> Unit,
    onGhProxyUpdateChanged: (Boolean) -> Unit,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    onOpenEntry: (com.qimian233.ztool.search.SearchEntry) -> Unit
) {
    // The dim layer lives in the app shell so it can cover the bottom bar too; this
    // screen only publishes where the search bar is and how to dismiss it.
    val searchOverlay = LocalSearchOverlayState.current
    SideEffect {
        searchOverlay.visible = searchExpanded
        searchOverlay.onDismiss = { onSearchExpandedChange(false) }
    }
    DisposableEffect(searchOverlay) {
        onDispose { searchOverlay.visible = false }
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        ZToolScaffold(
            topBar = {
                ZToolTopAppBar(
                    title = stringResource(R.string.page_settings_title),
                    addNavIcon = false
                )
            }
        ) { innerPadding ->
            ZToolPageSurface(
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
                    FeatureSearchBar(
                        visible = true,
                        expanded = searchExpanded,
                        onExpandedChange = onSearchExpandedChange,
                        onOpenEntry = onOpenEntry,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    ZToolSettingsList(
                        highlightRegistry = highlightRegistry,
                        sections = settingsSections(
                            state = state,
                            onBackup = onBackup,
                            onRestore = onRestore,
                            onRestoreDefault = onRestoreDefault,
                            onOpenThemeSettings = onOpenThemeSettings,
                            onOpenLanguageSettings = onOpenLanguageSettings,
                            onEntryDisplayChanged = onEntryDisplayChanged,
                            onShowAllAppsChanged = onShowAllAppsChanged,
                            onHideFromRecentsChanged = onHideFromRecentsChanged,
                            onHideLauncherIconChanged = onHideLauncherIconChanged,
                            onLogLevelChanged = onLogLevelChanged,
                            onAbout = onAbout,
                            onExportLogs = onExportLogs,
                            onDeleteAllLogs = onDeleteAllLogs,
                            onOpenAdvanced = onOpenAdvanced,
                            onOpenMisc = onOpenMisc,
                            onAutoCheckUpdateChanged = onAutoCheckUpdateChanged,
                            onGhProxyUpdateChanged = onGhProxyUpdateChanged,
                        ),
                        bottomPadding = 32.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun settingsSections(
    state: SettingsUiState,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onRestoreDefault: () -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenLanguageSettings: () -> Unit,
    onEntryDisplayChanged: (Boolean) -> Unit,
    onShowAllAppsChanged: (Boolean) -> Unit,
    onHideFromRecentsChanged: (Boolean) -> Unit,
    onHideLauncherIconChanged: (Boolean) -> Unit,
    onLogLevelChanged: (LogLevel) -> Unit,
    onAbout: () -> Unit,
    onExportLogs: () -> Unit,
    onDeleteAllLogs: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenMisc: () -> Unit,
    onAutoCheckUpdateChanged: (Boolean) -> Unit,
    onGhProxyUpdateChanged: (Boolean) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.page_settings_backup_and_restore),
            items = listOf(
                AppSettingsCatalog.BACKUP_CONFIG.actionItem(
                    onClick = onBackup,
                    icon = ZToolIcons.Backup,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.RESTORE_CONFIG.actionItem(
                    onClick = onRestore,
                    icon = ZToolIcons.RestorePage,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.RESTORE_DEFAULT.actionItem(
                    onClick = onRestoreDefault,
                    icon = ZToolIcons.SettingsBackupRestore,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.page_settings_more_settings),
            items = listOf(
                AppSettingsCatalog.DISPLAY_ENTRY_IN_SETTINGS.switchItem(
                    checked = state.isEntryDisplayedInSettings,
                    onCheckedChange = onEntryDisplayChanged,
                    icon = ZToolIcons.OpenInNew
                ),
                AppSettingsCatalog.SHOW_ALL_APPS.switchItem(
                    checked = state.isShowAllAppsEnabled,
                    onCheckedChange = onShowAllAppsChanged,
                    icon = ZToolIcons.Apps
                ),
                AppSettingsCatalog.HIDE_LAUNCHER_ICON.switchItem(
                    checked = state.isLauncherIconHidden,
                    onCheckedChange = onHideLauncherIconChanged,
                    icon = ZToolIcons.HideSource
                ),
                AppSettingsCatalog.HIDE_FROM_RECENTS.switchItem(
                    checked = state.isHideFromRecentsEnabled,
                    onCheckedChange = onHideFromRecentsChanged,
                    icon = ZToolIcons.VisibilityOff
                ),
                AppSettingsCatalog.AUTO_CHECK_UPDATE.switchItem(
                    checked = state.isAutoCheckUpdateEnabled,
                    onCheckedChange = onAutoCheckUpdateChanged,
                    icon = ZToolIcons.Update
                ),
                AppSettingsCatalog.USE_GH_PROXY_UPDATE.switchItem(
                    checked = state.isGhProxyUpdateEnabled,
                    onCheckedChange = onGhProxyUpdateChanged,
                    icon = ZToolIcons.Speed
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.page_settings_log_settings_title),
            items = listOf(
                AppSettingsCatalog.LOG_LEVEL.dropdownItem(
                    value = state.logLevel.name,
                    options = LogLevel.entries,
                    optionLabel = { it.name },
                    onOptionSelected = onLogLevelChanged,
                    icon = ZToolIcons.Article
                ),
                AppSettingsCatalog.EXPORT_LOGS.actionItem(
                    onClick = onExportLogs,
                    icon = ZToolIcons.Save,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.DELETE_ALL_LOGS.actionItem(
                    onClick = onDeleteAllLogs,
                    icon = ZToolIcons.DeleteForever,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        ),
        SettingSection(
            items = listOf(
                AppSettingsCatalog.UI_THEME.actionItem(
                    onClick = onOpenThemeSettings,
                    icon = ZToolIcons.Palette,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.LANGUAGE.actionItem(
                    onClick = onOpenLanguageSettings,
                    icon = ZToolIcons.Language,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.MISC.actionItem(
                    onClick = onOpenMisc,
                    icon = ZToolIcons.Category,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                ),
                AppSettingsCatalog.ADVANCED.actionItem(
                    summary = stringResource(R.string.page_settings_advanced_summary),
                    onClick = onOpenAdvanced,
                    icon = ZToolIcons.Build,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        ),
        SettingSection(
            items = listOf(
                AppSettingsCatalog.ABOUT.actionItem(
                    onClick = onAbout,
                    icon = ZToolIcons.Info,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        )
    )
}

@Composable
private fun RestoreDefaultDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_final_confirmation_title)) },
        text = { Text(stringResource(R.string.page_settings_restore_default_confirmation)) },
        confirmButton = {
            ZToolTextButton(
                onClick = onConfirm,
                text = stringResource(R.string.common_confirm)
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_restart_no),
                isPrimary = false
            )
        }
    )
}

@Composable
private fun DeleteLogsConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_delete_all_logs)) },
        text = { Text(stringResource(R.string.page_settings_delete_logs_confirmation)) },
        confirmButton = {
            ZToolTextButton(
                onClick = onConfirm,
                text = stringResource(R.string.common_confirm))
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_restart_no),
                isPrimary = false
            )
        }
    )
}

@Composable
private fun ExportLogsDialog(
    options: LogExportOptions,
    onOptionsChange: (LogExportOptions) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalZToolColorScheme.current
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_export_logs)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                ExportLogOptionRow(
                    title = stringResource(R.string.page_settings_export_logs_app_title),
                    summary = stringResource(R.string.page_settings_export_logs_app_summary),
                    checked = options.includeAppLogs,
                    onCheckedChange = { onOptionsChange(options.copy(includeAppLogs = it)) }
                )
                ExportLogOptionRow(
                    title = stringResource(R.string.page_settings_export_logs_lsposed_title),
                    summary = stringResource(R.string.page_settings_export_logs_lsposed_summary),
                    checked = options.includeLsposedLogs,
                    onCheckedChange = { onOptionsChange(options.copy(includeLsposedLogs = it)) }
                )
                ExportLogOptionRow(
                    title = stringResource(R.string.page_settings_export_logs_system_brief_title),
                    summary = stringResource(R.string.page_settings_export_logs_system_brief_summary),
                    checked = options.includeSystemBrief,
                    onCheckedChange = { onOptionsChange(options.copy(includeSystemBrief = it)) }
                )
                ExportLogOptionRow(
                    title = stringResource(R.string.page_settings_export_logs_logcat_title),
                    summary = stringResource(R.string.page_settings_export_logs_logcat_summary),
                    summaryColor = colors.error,
                    checked = options.includeLogcat,
                    onCheckedChange = { onOptionsChange(options.copy(includeLogcat = it)) }
                )
            }
        },
        confirmButton = {
            ZToolTextButton(
                enabled = options.hasAnySelected,
                onClick = onConfirm,
                text = stringResource(R.string.common_confirm)
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_cancel),
                isPrimary = false
            )
        }
    )
}

@Composable
private fun ExportLogOptionRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summaryColor: androidx.compose.ui.graphics.Color = LocalZToolColorScheme.current.onSurfaceVariant
) {
    val colors = LocalZToolColorScheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZToolCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = summaryColor
            )
        }
    }
}
