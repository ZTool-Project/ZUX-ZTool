package com.qimian233.ztool.screens.launcher.bigfolder

import android.os.Build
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
import com.qimian233.ztool.data.launcher.LauncherBigFolderSettingsRepository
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
import com.qimian233.ztool.viewmodel.LauncherBigFolderSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherBigFolderSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherBigFolderCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_BIG_FOLDER,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val BIG_FOLDER_ALIGN = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_ALIGN,
        titleRes = R.string.launcher_big_folder_align_title,
        summaryRes = R.string.launcher_big_folder_align_summary
    )
    val BIG_FOLDER_SQUARE_STYLE = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_SQUARE_STYLE,
        titleRes = R.string.launcher_big_folder_square_style_title,
        summaryRes = R.string.launcher_big_folder_square_style_summary,
        parent = BIG_FOLDER_ALIGN
    )
    val BIG_FOLDER_STRIP_STYLE = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_STRIP_STYLE,
        titleRes = R.string.launcher_big_folder_strip_style_title,
        summaryRes = R.string.launcher_big_folder_strip_style_summary,
        parent = BIG_FOLDER_ALIGN
    )
    val BIG_FOLDER_WIDE_STYLE = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_WIDE_STYLE,
        titleRes = R.string.launcher_big_folder_wide_style_title,
        summaryRes = R.string.launcher_big_folder_wide_style_summary,
        parent = BIG_FOLDER_ALIGN
    )
    val BIG_FOLDER_EXTERNAL_TITLE = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE,
        titleRes = R.string.launcher_big_folder_external_title_title,
        summaryRes = R.string.launcher_big_folder_external_title_summary
    )
    val BIG_FOLDER_DISABLE_BACKGROUND = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND,
        titleRes = R.string.launcher_big_folder_disable_background_title,
        summaryRes = R.string.launcher_big_folder_disable_background_summary
    )
    val BIG_FOLDER_BLUR_GUARD = prefRow(
        pref = PreferenceKeys.LAUNCHER_BIG_FOLDER_BLUR_GUARD,
        titleRes = R.string.launcher_big_folder_blur_guard_title,
        summaryRes = R.string.launcher_big_folder_blur_guard_summary
    )
}

@Composable
fun LauncherBigFolderSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherBigFolderSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherBigFolderSettingsViewModelFactory(
                LauncherBigFolderSettingsRepository(context.applicationContext)
            )
        )[LauncherBigFolderSettingsViewModel::class.java]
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
        LauncherBigFolderSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onBigFolderAlignChanged = viewModel::setBigFolderAlign,
            onBigFolderSquareStyleChanged = viewModel::setBigFolderSquareStyle,
            onBigFolderStripStyleChanged = viewModel::setBigFolderStripStyle,
            onBigFolderWideStyleChanged = viewModel::setBigFolderWideStyle,
            onBigFolderExternalTitleChanged = viewModel::setBigFolderExternalTitle,
            onBigFolderDisableBackgroundChanged = viewModel::setBigFolderDisableBackground,
            onBigFolderBlurGuardChanged = viewModel::setBigFolderBlurGuard,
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

private class LauncherBigFolderSettingsViewModelFactory(
    private val repository: LauncherBigFolderSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherBigFolderSettingsViewModel::class.java)) {
            return LauncherBigFolderSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherBigFolderSettingsScreen(
    title: String,
    state: LauncherBigFolderSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onBigFolderAlignChanged: (Boolean) -> Unit,
    onBigFolderSquareStyleChanged: (Boolean) -> Unit,
    onBigFolderStripStyleChanged: (Boolean) -> Unit,
    onBigFolderWideStyleChanged: (Boolean) -> Unit,
    onBigFolderExternalTitleChanged: (Boolean) -> Unit,
    onBigFolderDisableBackgroundChanged: (Boolean) -> Unit,
    onBigFolderBlurGuardChanged: (Boolean) -> Unit,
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
                    sections = launcherBigFolderSettingsSections(
                        state = state,
                        onBigFolderAlignChanged = onBigFolderAlignChanged,
                        onBigFolderSquareStyleChanged = onBigFolderSquareStyleChanged,
                        onBigFolderStripStyleChanged = onBigFolderStripStyleChanged,
                        onBigFolderWideStyleChanged = onBigFolderWideStyleChanged,
                        onBigFolderExternalTitleChanged = onBigFolderExternalTitleChanged,
                        onBigFolderDisableBackgroundChanged = onBigFolderDisableBackgroundChanged,
                        onBigFolderBlurGuardChanged = onBigFolderBlurGuardChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherBigFolderSettingsSections(
    state: LauncherBigFolderSettingsUiState,
    onBigFolderAlignChanged: (Boolean) -> Unit,
    onBigFolderSquareStyleChanged: (Boolean) -> Unit,
    onBigFolderStripStyleChanged: (Boolean) -> Unit,
    onBigFolderWideStyleChanged: (Boolean) -> Unit,
    onBigFolderExternalTitleChanged: (Boolean) -> Unit,
    onBigFolderDisableBackgroundChanged: (Boolean) -> Unit,
    onBigFolderBlurGuardChanged: (Boolean) -> Unit,
): List<SettingSection> {
    val items = buildList {
        add(
            LauncherBigFolderCatalog.BIG_FOLDER_ALIGN.switchItem(
                checked = state.bigFolderAlign,
                onCheckedChange = onBigFolderAlignChanged
            )
        )
        if (state.bigFolderAlign) {
            add(
                LauncherBigFolderCatalog.BIG_FOLDER_SQUARE_STYLE.switchItem(
                    checked = state.bigFolderSquareStyle,
                    onCheckedChange = onBigFolderSquareStyleChanged
                )
            )
            add(
                LauncherBigFolderCatalog.BIG_FOLDER_STRIP_STYLE.switchItem(
                    checked = state.bigFolderStripStyle,
                    onCheckedChange = onBigFolderStripStyleChanged
                )
            )
            add(
                LauncherBigFolderCatalog.BIG_FOLDER_WIDE_STYLE.switchItem(
                    checked = state.bigFolderWideStyle,
                    onCheckedChange = onBigFolderWideStyleChanged
                )
            )
        }
        add(
            LauncherBigFolderCatalog.BIG_FOLDER_EXTERNAL_TITLE.switchItem(
                checked = state.bigFolderExternalTitle,
                onCheckedChange = onBigFolderExternalTitleChanged
            )
        )
        add(
            LauncherBigFolderCatalog.BIG_FOLDER_DISABLE_BACKGROUND.switchItem(
                checked = state.bigFolderDisableBackground,
                onCheckedChange = onBigFolderDisableBackgroundChanged
            )
        )
        add(
            LauncherBigFolderCatalog.BIG_FOLDER_BLUR_GUARD.switchItem(
                checked = state.bigFolderBlurGuard,
                onCheckedChange = onBigFolderBlurGuardChanged,
                maxSdkVersion = Build.VERSION_CODES.BAKLAVA
            )
        )
    }
    return listOf(SettingSection(items = items))
}
