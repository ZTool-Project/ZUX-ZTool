package com.qimian233.ztool.screens.ztoolsettings.advanced

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qimian233.ztool.BuildConfig
import com.qimian233.ztool.MainActivity
import com.qimian233.ztool.R
import com.qimian233.ztool.dexindex.base.DexIndexManager
import com.qimian233.ztool.dexindex.base.DexIndexRegistry
import com.qimian233.ztool.ui.components.DexIndexProgressDialog
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolCircularProgressIndicator
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.theme.LocalThemeRevealController
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.AdvancedSettingsUiState
import com.qimian233.ztool.viewmodel.AdvancedSettingsViewModel

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.actionItem

/** Searchable setting rows for this screen. */
internal object SettingsAdvancedCatalog : ScreenCatalog(
    route = HiddenRoute.SETTINGS_ADVANCED,
    groupTitleRes = R.string.page_settings_advanced_title
) {
    val PREFERENCE_EDITOR = row(
        id = "advanced_preference_editor",
        titleRes = R.string.preference_editor_title,
        summaryRes = R.string.preference_editor_summary
    )
    val IMPORT_XSHAREDPREFS = row(
        id = "advanced_import_xsharedprefs",
        titleRes = R.string.page_settings_advanced_import_title,
        summaryRes = R.string.page_settings_advanced_import_summary
    )
    val REFRESH_DEX_INDEX = row(
        id = "advanced_refresh_dex_index",
        titleRes = R.string.page_settings_refresh_dex_index
    )
    val RESET_PERSISTENT_VALUES = row(
        id = "advanced_reset_persistent_values",
        titleRes = R.string.page_settings_advanced_reset_title
    )
    val HOT_RELOAD = row(
        id = "advanced_hot_reload",
        titleRes = R.string.page_settings_advanced_hot_reload_title
    )
    val OPEN_FIRSTRUN = row(
        id = "advanced_open_firstrun",
        titleRes = R.string.page_settings_advanced_open_firstrun_title,
        summaryRes = R.string.page_settings_advanced_open_firstrun_summary
    )
    val HOME_CARD_PREVIEW = row(
        id = "advanced_home_card_preview",
        titleRes = R.string.page_settings_advanced_home_card_preview_title,
        summaryRes = R.string.page_settings_advanced_home_card_preview_summary,
        conditionNoteRes = R.string.search_condition_dev_build_only
    )
}

@Composable
fun SettingsAdvancedRoute(
    onBack: () -> Unit,
    onOpenPreferenceEditor: () -> Unit = {},
    onOpenHomeCardPreview: () -> Unit = {},
    targetId: String? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as MainActivity
    val viewModel = remember {
        ViewModelProvider(
            activity,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AdvancedSettingsViewModel() as T
                }
            }
        )[AdvancedSettingsViewModel::class.java]
    }
    val uiState by viewModel.uiState.collectAsState()
    val dexIndexState by viewModel.dexIndexState.collectAsState()

    DisposableEffect(lifecycleOwner) {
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

    val hotReloadResultSummary = buildHotReloadResultSummary(uiState, context)
    val hotReloadStartingString = stringResource(R.string.page_settings_advanced_hot_reload_starting)
    val resetResultSummary = buildResetResultSummary(uiState, context)
    val resetStartingString = stringResource(R.string.page_settings_advanced_reset_starting)
    val importStartingString = stringResource(R.string.page_settings_advanced_import_starting)

    if (uiState.showImportDialog) {
        ImportConfirmDialog(
            onConfirm = {
                viewModel.performImport(context)
                Toast.makeText(context, importStartingString, Toast.LENGTH_SHORT).show()
            },
            onDismiss = viewModel::dismissImportConfirmDialog
        )
    }

    LaunchedEffect(uiState.importResultRes) {
        uiState.importResultRes?.let { res ->
            Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
            viewModel.consumeImportResult()
        }
    }

    if (uiState.showHotReloadDialog) {
        HotReloadConfirmDialog(
            runningTargetCount = uiState.runningTargetCount,
            onConfirm = {
                viewModel.performHotReload()
                Toast.makeText(context, hotReloadStartingString, Toast.LENGTH_SHORT).show()
            },
            onDismiss = viewModel::dismissHotReloadDialog
        )
    }

    if (uiState.showResetDialog) {
        ResetConfirmDialog(
            onConfirm = {
                viewModel.performResetPersistentValues()
                Toast.makeText(context, resetStartingString, Toast.LENGTH_SHORT).show()
            },
            onDismiss = viewModel::dismissResetDialog
        )
    }

    if (dexIndexState.refreshing) {
        DexIndexProgressDialog(progress = dexIndexState.progress)
    }

    var dexIndexSummary by remember { mutableStateOf(buildDexIndexSummary(context)) }

    LaunchedEffect(dexIndexState.resultRes) {
        dexIndexState.resultRes?.let { res ->
            dexIndexSummary = buildDexIndexSummary(context)
            Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
            viewModel.consumeDexIndexResult()
        }
    }

    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SettingsAdvancedScreen(
            state = uiState,
            onBack = onBack,
            hotReloadResultSummary = hotReloadResultSummary,
            resetResultSummary = resetResultSummary,
            dexIndexInProgress = dexIndexState.refreshing,
            dexIndexSummary = dexIndexSummary,
            onHotReloadClick = { viewModel.showHotReloadConfirmDialog() },
            onResetClick = { viewModel.showResetConfirmDialog() },
            onImportClick = { viewModel.showImportConfirmDialog() },
            onRefreshDexIndex = { viewModel.refreshDexIndex(context) },
            onOpenFirstrun = { activity.reopenFirstrun() },
            onOpenPreferenceEditor = onOpenPreferenceEditor,
            onOpenHomeCardPreview = onOpenHomeCardPreview,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }
}
@Composable
private fun SettingsAdvancedScreen(
    state: AdvancedSettingsUiState,
    onBack: () -> Unit,
    hotReloadResultSummary: String?,
    resetResultSummary: String?,
    dexIndexInProgress: Boolean,
    dexIndexSummary: String,
    onHotReloadClick: () -> Unit,
    onResetClick: () -> Unit,
    onImportClick: () -> Unit,
    onRefreshDexIndex: () -> Unit,
    onOpenFirstrun: () -> Unit,
    onOpenPreferenceEditor: () -> Unit,
    onOpenHomeCardPreview: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = stringResource(R.string.page_settings_advanced_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = ZToolIcons.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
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
                ZToolSettingsList(
                    highlightRegistry = highlightRegistry,
                    sections = advancedSettingsSections(
                        state = state,
                        hotReloadResultSummary = hotReloadResultSummary,
                        resetResultSummary = resetResultSummary,
                        onHotReloadClick = onHotReloadClick,
                        onResetClick = onResetClick,
                        onImportClick = onImportClick,
                        dexIndexInProgress = dexIndexInProgress,
                        dexIndexSummary = dexIndexSummary,
                        onRefreshDexIndex = onRefreshDexIndex,
                        onOpenFirstrun = onOpenFirstrun,
                        onOpenPreferenceEditor = onOpenPreferenceEditor,
                        onOpenHomeCardPreview = onOpenHomeCardPreview
                    ),
                    bottomPadding = 32.dp
                )
            }
        }
    }
}

@Composable
private fun advancedSettingsSections(
    state: AdvancedSettingsUiState,
    hotReloadResultSummary: String?,
    resetResultSummary: String?,
    onHotReloadClick: () -> Unit,
    onResetClick: () -> Unit,
    onImportClick: () -> Unit,
    dexIndexInProgress: Boolean,
    dexIndexSummary: String,
    onRefreshDexIndex: () -> Unit,
    onOpenFirstrun: () -> Unit,
    onOpenPreferenceEditor: () -> Unit,
    onOpenHomeCardPreview: () -> Unit
): List<SettingSection> {
    val hotReloadSupported = state.apiVersion >= 102
    val hasTargets = state.runningTargetCount > 0
    val revealController = LocalThemeRevealController.current
    var firstrunRowAnchor by remember { mutableStateOf(Offset.Zero) }

    return listOf(
        SettingSection(
            items = listOf(
                SettingsAdvancedCatalog.PREFERENCE_EDITOR.actionItem(
                    onClick = onOpenPreferenceEditor,
                    icon = ZToolIcons.DataObject
                ),
                SettingsAdvancedCatalog.IMPORT_XSHAREDPREFS.actionItem(
                    summary = buildImportSummary(inProgress = state.importInProgress),
                    onClick = onImportClick,
                    enabled = !state.importInProgress,
                    icon = if (state.importInProgress) null else ZToolIcons.SettingsBackupRestore,
                    trailingContent = if (state.importInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsAdvancedCatalog.REFRESH_DEX_INDEX.actionItem(
                    summary = dexIndexSummary,
                    onClick = onRefreshDexIndex,
                    enabled = !dexIndexInProgress,
                    icon = if (dexIndexInProgress) null else ZToolIcons.Search,
                    trailingContent = if (dexIndexInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsAdvancedCatalog.RESET_PERSISTENT_VALUES.actionItem(
                    summary = buildResetSummary(
                        inProgress = state.resetInProgress,
                        resultSummary = resetResultSummary
                    ),
                    onClick = onResetClick,
                    enabled = !state.resetInProgress,
                    icon = if (state.resetInProgress) null else ZToolIcons.Restore,
                    trailingContent = if (state.resetInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsAdvancedCatalog.HOT_RELOAD.actionItem(
                    summary = buildHotReloadSummary(
                        hotReloadSupported = hotReloadSupported,
                        hasTargets = hasTargets,
                        targetCount = state.runningTargetCount,
                        inProgress = state.hotReloadInProgress,
                        resultSummary = hotReloadResultSummary
                    ),
                    onClick = onHotReloadClick,
                    enabled = hotReloadSupported && hasTargets && !state.hotReloadInProgress,
                    icon = if (state.hotReloadInProgress) null else ZToolIcons.Refresh,
                    trailingContent = if (state.hotReloadInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsAdvancedCatalog.OPEN_FIRSTRUN.actionItem(
                    onClick = {
                        revealController.triggerReveal(
                            onAction = onOpenFirstrun,
                            anchor = firstrunRowAnchor
                        )
                    },
                    icon = ZToolIcons.RocketLaunch,
                    trailingContent = {
                        Box(
                            modifier = Modifier
                                .size(1.dp)
                                .onGloballyPositioned { coordinates ->
                                    firstrunRowAnchor = coordinates.positionInRoot()
                                }
                        )
                    }
                )
            ) + if (BuildConfig.IS_DEV_BUILD) {
                devOnlyAdvancedRows(onOpenHomeCardPreview)
            } else {
                emptyList()
            }
        )
    ) + buildResetDetailSection(state) + buildHotReloadDetailSection(state)
}

@Composable
private fun devOnlyAdvancedRows(onOpenHomeCardPreview: () -> Unit): List<SettingItem> = listOf(
    SettingsAdvancedCatalog.HOME_CARD_PREVIEW.actionItem(
        onClick = onOpenHomeCardPreview,
        icon = ZToolIcons.Widgets
    )
)

@Composable
private fun buildResetDetailSection(
    state: AdvancedSettingsUiState
): List<SettingSection> {
    if (state.resetInProgress || state.resetDetails.isEmpty()) return emptyList()
    return listOf(
        SettingSection(
            title = stringResource(R.string.page_settings_advanced_reset_detail_title),
            items = state.resetDetails.map { detail ->
                val statusColor = when (detail.status) {
                    "SUCCEEDED" -> LocalZToolColorScheme.current.primary
                    "FAILED" -> LocalZToolColorScheme.current.error
                    "UNSUPPORTED" -> LocalZToolColorScheme.current.error
                    else -> LocalZToolColorScheme.current.onSurfaceVariant
                }
                SettingItem.Action(
                    key = "reset_${detail.key}",
                    title = resetItemDisplayName(detail.key),
                    summary = "[${detail.status}] ${detail.message}",
                    onClick = {},
                    enabled = false,
                    icon = null,
                    leadingContent = {
                        Text(
                            text = when (detail.status) {
                                "SUCCEEDED" -> "✓"
                                "FAILED" -> "✗"
                                "UNSUPPORTED" -> "⊘"
                                else -> "?"
                            },
                            color = statusColor,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                )
            }
        )
    )
}

@Composable
private fun resetItemDisplayName(key: String): String = when (key) {
    "doze_always_on" -> stringResource(R.string.page_settings_advanced_reset_item_aod)
    "autorun" -> stringResource(R.string.page_settings_advanced_reset_item_autorun)
    "mistouch" -> stringResource(R.string.page_settings_advanced_reset_item_mistouch)
    else -> key
}

@Composable
private fun buildHotReloadDetailSection(
    state: AdvancedSettingsUiState
): List<SettingSection> {
    if (state.hotReloadInProgress || state.hotReloadDetails.isEmpty()) return emptyList()
    return listOf(
        SettingSection(
            title = stringResource(R.string.page_settings_advanced_hot_reload_detail_title),
            items = state.hotReloadDetails.map { detail ->
                val statusColor = when (detail.status) {
                    "SUCCEEDED" -> LocalZToolColorScheme.current.primary
                    "FAILED" -> LocalZToolColorScheme.current.error
                    "UNSUPPORTED" -> LocalZToolColorScheme.current.error
                    "PROCESS_DIED" -> LocalZToolColorScheme.current.error
                    else -> LocalZToolColorScheme.current.onSurfaceVariant
                }
                SettingItem.Action(
                    key = "detail_${detail.processName}",
                    title = detail.processName,
                    summary = "[${detail.status}] ${detail.message}",
                    onClick = {},
                    enabled = false,
                    icon = null,
                    leadingContent = {
                        Text(
                            text = when (detail.status) {
                                "SUCCEEDED" -> "✓"
                                "FAILED" -> "✗"
                                "UNSUPPORTED" -> "⊘"
                                "PROCESS_DIED" -> "☠"
                                else -> "?"
                            },
                            color = statusColor,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                )
            }
        )
    )
}

@Composable
private fun buildHotReloadSummary(
    hotReloadSupported: Boolean,
    hasTargets: Boolean,
    targetCount: Int,
    inProgress: Boolean,
    resultSummary: String?
): String {
    val hotReloadInProgressString = stringResource(R.string.page_settings_advanced_hot_reload_in_progress)
    val hotReloadNotSupportedString = stringResource(R.string.page_settings_advanced_hot_reload_unsupported)
    val hotReloadNoTargetsString = stringResource(R.string.page_settings_advanced_hot_reload_no_targets)
    val hotReloadSummaryString = stringResource(R.string.page_settings_advanced_hot_reload_summary, targetCount)
    return when {
        inProgress -> hotReloadInProgressString
        !hotReloadSupported -> hotReloadNotSupportedString
        !hasTargets -> hotReloadNoTargetsString
        resultSummary != null -> resultSummary
        else -> hotReloadSummaryString
    }
}

private fun buildHotReloadResultSummary(
    state: AdvancedSettingsUiState,
    context: Context
): String? {
    if (state.hotReloadInProgress) return null
    val total = state.hotReloadResultSucceeded + state.hotReloadResultFailed +
            state.hotReloadResultUnsupported + state.hotReloadResultDied
    if (total == 0) return null
    return context.getString(
        R.string.page_settings_advanced_hot_reload_result,
        state.hotReloadResultSucceeded,
        state.hotReloadResultFailed,
        state.hotReloadResultUnsupported,
        state.hotReloadResultDied
    )
}

@Composable
private fun buildResetSummary(
    inProgress: Boolean,
    resultSummary: String?
): String {
    val resetInProgressString = stringResource(R.string.page_settings_advanced_reset_in_progress)
    val resetDefaultSummary = stringResource(R.string.page_settings_advanced_reset_summary)
    return when {
        inProgress -> resetInProgressString
        resultSummary != null -> resultSummary
        else -> resetDefaultSummary
    }
}

private fun buildResetResultSummary(
    state: AdvancedSettingsUiState,
    context: Context
): String? {
    if (state.resetInProgress) return null
    val total = state.resetResultSucceeded + state.resetResultFailed + state.resetResultUnsupported
    if (total == 0) return null
    return context.getString(
        R.string.page_settings_advanced_reset_result,
        state.resetResultSucceeded,
        state.resetResultFailed,
        state.resetResultUnsupported
    )
}

@Composable
private fun buildImportSummary(inProgress: Boolean): String {
    val importInProgressString = stringResource(R.string.page_settings_advanced_import_in_progress)
    val importDefaultSummary = stringResource(R.string.page_settings_advanced_import_summary)
    return if (inProgress) importInProgressString else importDefaultSummary
}

@Composable
private fun ImportConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_advanced_import_confirm_title)) },
        text = {
            Text(stringResource(R.string.page_settings_advanced_import_confirm_message))
        },
        confirmButton = {
            ZToolTextButton(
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
private fun ResetConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_advanced_reset_confirm_title)) },
        text = {
            Text(stringResource(R.string.page_settings_advanced_reset_confirm_message))
        },
        confirmButton = {
            ZToolTextButton(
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
private fun HotReloadConfirmDialog(
    runningTargetCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_advanced_hot_reload_confirm_title)) },
        text = {
            Text(stringResource(R.string.page_settings_advanced_hot_reload_confirm_message, runningTargetCount))
        },
        confirmButton = {
            ZToolTextButton(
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

private fun buildDexIndexSummary(context: Context): String {
    val latest = DexIndexRegistry.indexers
        .map { DexIndexManager.lastIndexedAt(context, it.scopePackage) }
        .filter { it > 0L }
        .maxOrNull()
    return if (latest != null) {
        context.getString(
            R.string.page_settings_dex_index_last_indexed_at,
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(latest))
        )
    } else {
        context.getString(R.string.page_settings_dex_index_not_generated)
    }
}
