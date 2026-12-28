package com.qimian233.ztool.screens.safecenter

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.safecenter.SafeCenterSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.viewmodel.SafeCenterSettingsUiState
import com.qimian233.ztool.viewmodel.SafeCenterSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object SafeCenterCatalog : ScreenCatalog(
    route = FeatureDestination.SafeCenter.route,
    groupTitleRes = R.string.safe_center_app_name,
    requiresPackage = ScopeKeys.ZUI_SAFE_CENTER.packageName
) {
    val DEFAULT_ALLOW_AUTORUN = prefRow(
        pref = PreferenceKeys.DEFAULT_ENABLE_AUTORUN,
        titleRes = R.string.safe_center_default_allow_autorun_enable_title,
        summaryRes = R.string.safe_center_default_allow_autorun_enable_summary
    )
    val DISABLE_ALL_VIRUS_SCAN = prefRow(
        pref = PreferenceKeys.DISABLE_ALL_VIRUS_SCANS,
        titleRes = R.string.safe_center_disable_all_virus_scan,
        summaryRes = R.string.safe_center_disable_all_virus_scan_summary
    )
    val BYPASS_DOCUMENTS_UI = prefRow(
        pref = PreferenceKeys.DOCUMENTS_UI_BYPASS,
        titleRes = R.string.safe_center_bypass_docements_ui,
        summaryRes = R.string.safe_center_bypass_docements_ui_summary
    )
}

@Composable
fun SafeCenterSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("SafeCenterSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            SafeCenterSettingsViewModelFactory(
                SafeCenterSettingsRepository(context.applicationContext)
            )
        )[SafeCenterSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    val restartScopes = remember {
        listOf(
            ScopeKeys.ZUI_SAFE_CENTER,
            ScopeKeys.LENOVO_SAFE_CENTER,
            ScopeKeys.DOCUMENTS_UI
        )
    }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SafeCenterSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onDefaultEnableAutorunChanged = viewModel::setDefaultEnableAutorun,
            onDisableAllVirusScanChanged = viewModel::setDisableAllVirusScan,
            onDocumentsUiBypassChanged = viewModel::setDocumentsUiBypass,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog
    )
}

internal class SafeCenterSettingsViewModelFactory(
    private val repository: SafeCenterSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SafeCenterSettingsViewModel::class.java)) {
            return SafeCenterSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
internal fun SafeCenterSettingsScreen(
    title: String,
    state: SafeCenterSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onDefaultEnableAutorunChanged: (Boolean) -> Unit,
    onDisableAllVirusScanChanged: (Boolean) -> Unit,
    onDocumentsUiBypassChanged: (Boolean) -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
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
                icon = {Icon(imageVector = ZToolIcons.Refresh, contentDescription = null)},
                text = {Text(stringResource(R.string.common_restart_yes))})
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
                    sections = safeCenterSettingsSections(
                        state = state,
                        onDefaultEnableAutorunChanged = onDefaultEnableAutorunChanged,
                        onDisableAllVirusScanChanged = onDisableAllVirusScanChanged,
                        onDocumentsUiBypassChanged = onDocumentsUiBypassChanged
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
internal fun safeCenterSettingsSections(
    state: SafeCenterSettingsUiState,
    onDefaultEnableAutorunChanged: (Boolean) -> Unit,
    onDisableAllVirusScanChanged: (Boolean) -> Unit,
    onDocumentsUiBypassChanged: (Boolean) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.safe_center_default_allow_autorun_title),
            items = listOf(
                SafeCenterCatalog.DEFAULT_ALLOW_AUTORUN.switchItem(
                    checked = state.defaultEnableAutorun,
                    onCheckedChange = onDefaultEnableAutorunChanged
                ),
            )
        ),
        SettingSection(
            title = stringResource(R.string.common_sec_title_function),
            items = listOf(
                SafeCenterCatalog.DISABLE_ALL_VIRUS_SCAN.switchItem(
                    checked = state.disableAllVirusScan,
                    onCheckedChange = onDisableAllVirusScanChanged
                ),
                SafeCenterCatalog.BYPASS_DOCUMENTS_UI.switchItem(
                    checked = state.documentsUiBypass,
                    onCheckedChange = onDocumentsUiBypassChanged
                )
            )
        )
    )
}
