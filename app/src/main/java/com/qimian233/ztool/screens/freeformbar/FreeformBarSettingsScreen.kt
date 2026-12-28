package com.qimian233.ztool.screens.freeformbar

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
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
import com.qimian233.ztool.data.freeformbar.FreeformBarSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.FreeformBarSettingsUiState
import com.qimian233.ztool.viewmodel.FreeformBarSettingsViewModel
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.search.SearchParentMode
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object FreeformBarCatalog : ScreenCatalog(
    route = FeatureDestination.FreeformBar.route,
    groupTitleRes = R.string.freeform_sidebar_app_name,
    requiresPackage = ScopeKeys.FREEFORM_SIDEBAR.packageName
) {
    val SIDEBAR_DRAWER_ENHANCE = prefRow(
        pref = PreferenceKeys.SIDEBAR_DRAWER_ENHANCE,
        titleRes = R.string.freeform_sidebar_drawer_enhance_title,
        summaryRes = R.string.freeform_sidebar_drawer_enhance_summary
    )
    val SIDEBAR_DRAWER_EDITABLE = prefRow(
        pref = PreferenceKeys.SIDEBAR_DRAWER_EDITABLE,
        titleRes = R.string.freeform_sidebar_drawer_editable_title,
        summaryRes = R.string.freeform_sidebar_drawer_editable_summary,
        parent = SIDEBAR_DRAWER_ENHANCE,
        parentMode = SearchParentMode.REQUIRE_ON
    )
    val SIDEBAR_DRAWER_SLOTS = prefRow(
        pref = PreferenceKeys.SIDEBAR_DRAWER_SLOTS,
        titleRes = R.string.freeform_sidebar_drawer_slots_title,
        summaryRes = R.string.freeform_sidebar_drawer_slots_summary,
        parent = SIDEBAR_DRAWER_ENHANCE
    )
    val SIDEBAR_DRAWER_RECENT_SLOTS = prefRow(
        pref = PreferenceKeys.SIDEBAR_DRAWER_RECENT_SLOTS,
        titleRes = R.string.freeform_sidebar_drawer_recent_slots_title,
        summaryRes = R.string.freeform_sidebar_drawer_recent_slots_summary,
        parent = SIDEBAR_DRAWER_ENHANCE
    )
    val SIDEBAR_ALLAPPS_SECTIONS = prefRow(
        pref = PreferenceKeys.SIDEBAR_ALLAPPS_SECTIONS,
        titleRes = R.string.freeform_sidebar_allapps_sections_title,
        summaryRes = R.string.freeform_sidebar_allapps_sections_summary,
        parent = SIDEBAR_DRAWER_ENHANCE,
        parentMode = SearchParentMode.REQUIRE_ON
    )
    val SIDEBAR_ALLAPPS_SEARCH = prefRow(
        pref = PreferenceKeys.SIDEBAR_ALLAPPS_SEARCH,
        titleRes = R.string.freeform_sidebar_allapps_search_title,
        summaryRes = R.string.freeform_sidebar_allapps_search_summary,
        parent = SIDEBAR_DRAWER_ENHANCE,
        parentMode = SearchParentMode.REQUIRE_ON
    )
    val SIDEBAR_DISABLE_AUTO_HIDE = prefRow(
        pref = PreferenceKeys.SIDEBAR_DISABLE_AUTO_HIDE,
        titleRes = R.string.freeform_sidebar_disable_auto_hide_title,
        summaryRes = R.string.freeform_sidebar_disable_auto_hide_summary
    )
}

@Composable
fun FreeformBarSettingsRoute(
    title: String,
    packageName: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("FreeformBarSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            FreeformBarSettingsViewModelFactory(
                FreeformBarSettingsRepository(context.applicationContext)
            )
        )[FreeformBarSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        FreeformBarSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onEnhanceChanged = viewModel::setEnhance,
            onEditableChanged = viewModel::setEditable,
            onDrawerSlotsChanged = viewModel::setDrawerSlots,
            onRecentSlotsChanged = viewModel::setRecentSlots,
            onAllAppsSectionsChanged = viewModel::setAllAppsSections,
            onAllAppsSearchChanged = viewModel::setAllAppsSearch,
            onDisableAutoHideChanged = viewModel::setDisableAutoHide,
            onRestartScope = viewModel::showRestartDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (uiState.showRestartDialog) {
        ZToolDialog(
            onDismissRequest = viewModel::dismissRestartDialog,
            title = { Text(stringResource(R.string.common_restart_xp_title)) },
            text = {
                Text(
                    stringResource(R.string.common_restart_xp_message_header) +
                            packageName + " " +
                            stringResource(R.string.common_restart_xp_message)
                )
            },
            confirmButton = {
                ZToolTextButton(
                    onClick = {
                        viewModel.restartScope(
                            onFailure = {
                                Toast.makeText(
                                    context,
                                    R.string.system_update_restart_failed,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    },
                    text = stringResource(R.string.common_restart_yes)
                )
            },
            dismissButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissRestartDialog,
                    text = stringResource(R.string.common_restart_no),
                    isPrimary = false
                )
            }
        )
    }
}

private class FreeformBarSettingsViewModelFactory(
    private val repository: FreeformBarSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FreeformBarSettingsViewModel::class.java)) {
            return FreeformBarSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun FreeformBarSettingsScreen(
    title: String,
    state: FreeformBarSettingsUiState,
    onBack: () -> Unit,
    onEnhanceChanged: (Boolean) -> Unit,
    onEditableChanged: (Boolean) -> Unit,
    onDrawerSlotsChanged: (Int) -> Unit,
    onRecentSlotsChanged: (Int) -> Unit,
    onAllAppsSectionsChanged: (Boolean) -> Unit,
    onAllAppsSearchChanged: (Boolean) -> Unit,
    onDisableAutoHideChanged: (Boolean) -> Unit,
    onRestartScope: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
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
                    sections = freeformBarSettingsSections(
                        state = state,
                        onEnhanceChanged = onEnhanceChanged,
                        onEditableChanged = onEditableChanged,
                        onDrawerSlotsChanged = onDrawerSlotsChanged,
                        onRecentSlotsChanged = onRecentSlotsChanged,
                        onAllAppsSectionsChanged = onAllAppsSectionsChanged,
                        onAllAppsSearchChanged = onAllAppsSearchChanged,
                        onDisableAutoHideChanged = onDisableAutoHideChanged
                    ),
                    bottomPadding = 88.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun freeformBarSettingsSections(
    state: FreeformBarSettingsUiState,
    onEnhanceChanged: (Boolean) -> Unit,
    onEditableChanged: (Boolean) -> Unit,
    onDrawerSlotsChanged: (Int) -> Unit,
    onRecentSlotsChanged: (Int) -> Unit,
    onAllAppsSectionsChanged: (Boolean) -> Unit,
    onAllAppsSearchChanged: (Boolean) -> Unit,
    onDisableAutoHideChanged: (Boolean) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.freeform_sidebar_drawer_section_title),
            items = buildList {
                add(
                    FreeformBarCatalog.SIDEBAR_DRAWER_ENHANCE.switchItem(
                        checked = state.enhanceEnabled,
                        onCheckedChange = onEnhanceChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = stringResource(
                            R.string.freeform_sidebar_drawer_enhance_native_summary
                        )
                    )
                )
                if (state.enhanceEnabled && Build.VERSION.SDK_INT <= Build.VERSION_CODES.BAKLAVA) {
                    add(
                        FreeformBarCatalog.SIDEBAR_ALLAPPS_SECTIONS.switchItem(
                            checked = state.allAppsSections,
                            onCheckedChange = onAllAppsSectionsChanged
                        )
                    )
                    add(
                        FreeformBarCatalog.SIDEBAR_ALLAPPS_SEARCH.switchItem(
                            checked = state.allAppsSearch,
                            onCheckedChange = onAllAppsSearchChanged
                        )
                    )
                    add(
                        FreeformBarCatalog.SIDEBAR_DRAWER_EDITABLE.switchItem(
                            checked = state.editable,
                            onCheckedChange = onEditableChanged
                        )
                    )
                    add(
                        FreeformBarCatalog.SIDEBAR_DRAWER_SLOTS.sliderItem(
                            value = state.drawerSlots.toFloat(),
                            valueText = state.drawerSlots.toString(),
                            valueRange = FreeformBarSettingsRepository.SLOTS_MIN.toFloat()..
                                FreeformBarSettingsRepository.SLOTS_MAX.toFloat(),
                            steps = FreeformBarSettingsRepository.SLOTS_MAX -
                                FreeformBarSettingsRepository.SLOTS_MIN - 1,
                            onValueChange = { onDrawerSlotsChanged(it.toInt()) }
                        )
                    )
                    add(
                        FreeformBarCatalog.SIDEBAR_DRAWER_RECENT_SLOTS.sliderItem(
                            value = state.recentSlots.toFloat(),
                            valueText = state.recentSlots.toString(),
                            valueRange = FreeformBarSettingsRepository.RECENT_SLOTS_MIN.toFloat()..
                                FreeformBarSettingsRepository.RECENT_SLOTS_MAX.toFloat(),
                            steps = FreeformBarSettingsRepository.RECENT_SLOTS_MAX -
                                FreeformBarSettingsRepository.RECENT_SLOTS_MIN - 1,
                            onValueChange = { onRecentSlotsChanged(it.toInt()) }
                        )
                    )
                }
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.BAKLAVA) {
                    add(
                        SettingItem.Custom(
                            key = "deco_freeform_sidebar_drawer_usage",
                            content = { FreeformBarUsageNote() }
                        )
                    )
                }
                add(
                    FreeformBarCatalog.SIDEBAR_DISABLE_AUTO_HIDE.switchItem(
                        checked = state.disableAutoHide,
                        onCheckedChange = onDisableAutoHideChanged
                    )
                )
            }
        )
    )
}

@Composable
private fun FreeformBarUsageNote() {
    Text(
        text = stringResource(R.string.freeform_sidebar_drawer_usage_summary),
        style = MaterialTheme.typography.bodySmall,
        color = LocalZToolColorScheme.current.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
            vertical = 8.dp
        )
    )
}
