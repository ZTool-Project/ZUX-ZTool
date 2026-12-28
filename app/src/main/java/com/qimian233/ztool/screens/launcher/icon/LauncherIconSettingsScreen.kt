package com.qimian233.ztool.screens.launcher.icon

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
import com.qimian233.ztool.data.launcher.IconPackInfo
import com.qimian233.ztool.data.launcher.LauncherIconSettingsRepository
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
import com.qimian233.ztool.viewmodel.LauncherIconSettingsUiState
import com.qimian233.ztool.viewmodel.LauncherIconSettingsViewModel
import java.util.Locale
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object LauncherIconCatalog : ScreenCatalog(
    route = HiddenRoute.LAUNCHER_ICON,
    groupTitleRes = R.string.launcher_app_name,
    requiresPackage = ScopeKeys.LAUNCHER.packageName
) {
    val NO_LABEL_MODE = prefRow(
        pref = PreferenceKeys.LAUNCHER_NO_LABEL_MODE,
        titleRes = R.string.launcher_launcher_no_label_mode_title
    )
    val LABEL_TEXT_SCALE = prefRow(
        pref = PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE,
        titleRes = R.string.launcher_label_text_scale_title,
        summaryRes = R.string.launcher_label_text_scale_summary
    )
    val LABEL_TEXT_SCALE_VALUE = prefRow(
        pref = PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE_VALUE,
        titleRes = R.string.launcher_label_text_scale_value_title,
        parent = LABEL_TEXT_SCALE
    )
    val DRAWER_NO_LABEL_MODE = prefRow(
        pref = PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE,
        titleRes = R.string.launcher_launcher_drawer_no_label_mode_title
    )
    val DRAWER_LABEL_TEXT_SCALE = prefRow(
        pref = PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE,
        titleRes = R.string.launcher_drawer_label_text_scale_title,
        summaryRes = R.string.launcher_drawer_label_text_scale_summary
    )
    val DRAWER_LABEL_TEXT_SCALE_VALUE = prefRow(
        pref = PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE,
        titleRes = R.string.launcher_drawer_label_text_scale_value_title,
        parent = DRAWER_LABEL_TEXT_SCALE
    )
    val HIDE_BLUE_POINT = prefRow(
        pref = PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT,
        titleRes = R.string.launcher_launcher_hide_blue_point_title
    )
    val ICON_SCALE_OVERRIDE = prefRow(
        pref = PreferenceKeys.LAUNCHER_ICON_SCALE_OVERRIDE,
        titleRes = R.string.launcher_icon_scale_override_title,
        summaryRes = R.string.launcher_icon_scale_override_summary
    )
    val ICON_SCALE_VALUE = prefRow(
        pref = PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE,
        titleRes = R.string.launcher_icon_scale_value_title,
        parent = ICON_SCALE_OVERRIDE
    )
    val APP_ICON_UNMASK = prefRow(
        pref = PreferenceKeys.LAUNCHER_APP_ICON_UNMASK,
        titleRes = R.string.launcher_app_icon_unmask_title,
        summaryRes = R.string.launcher_app_icon_unmask_summary
    )
    val APP_ICON_UNMASK_DYNAMIC = prefRow(
        pref = PreferenceKeys.LAUNCHER_APP_ICON_UNMASK_DYNAMIC,
        titleRes = R.string.launcher_app_icon_unmask_dynamic_title,
        summaryRes = R.string.launcher_app_icon_unmask_dynamic_summary,
        parent = APP_ICON_UNMASK
    )
    val ICON_PACK = prefRow(
        pref = PreferenceKeys.LAUNCHER_ICON_PACK,
        titleRes = R.string.launcher_icon_pack_title,
        summaryRes = R.string.launcher_icon_pack_summary,
        keywords = listOf("图标包", "icon pack", "ADW", "CandyBar")
    )
    val ICON_PACK_PACKAGE = prefRow(
        pref = PreferenceKeys.LAUNCHER_ICON_PACK_PACKAGE,
        titleRes = R.string.launcher_icon_pack_package_title,
        summaryRes = R.string.launcher_icon_pack_package_summary,
        parent = ICON_PACK
    )
    val SMALL_FOLDER_DISABLE_BACKGROUND = prefRow(
        pref = PreferenceKeys.LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND,
        titleRes = R.string.launcher_small_folder_disable_background_title,
        summaryRes = R.string.launcher_small_folder_disable_background_summary,
        keywords = listOf("小文件夹", "文件夹背景", "透明文件夹", "small folder")
    )
}

@Composable
fun LauncherIconSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LauncherIconSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LauncherIconSettingsViewModelFactory(
                LauncherIconSettingsRepository(context.applicationContext)
            )
        )[LauncherIconSettingsViewModel::class.java]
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
        LauncherIconSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = { viewModel.showRestartScopeDialog(restartScopes) },
            onLauncherNoLabelModeChanged = viewModel::setLauncherNoLabelMode,
            onLabelTextScaleEnabledChanged = viewModel::setLabelTextScaleEnabled,
            onLabelTextScaleValueChanged = viewModel::setLabelTextScaleValue,
            onLauncherDrawerNoLabelModeChanged = viewModel::setLauncherDrawerNoLabelMode,
            onDrawerLabelTextScaleEnabledChanged = viewModel::setDrawerLabelTextScaleEnabled,
            onDrawerLabelTextScaleValueChanged = viewModel::setDrawerLabelTextScaleValue,
            onLauncherHideBluePointChanged = viewModel::setLauncherHideBluePoint,
            onIconScaleOverrideChanged = viewModel::setIconScaleOverride,
            onIconScaleValueChanged = viewModel::setIconScaleValue,
            onAppIconUnmaskChanged = viewModel::setAppIconUnmask,
            onAppIconUnmaskDynamicChanged = viewModel::setAppIconUnmaskDynamic,
            onIconPackEnabledChanged = viewModel::setIconPackEnabled,
            onIconPackPackageChanged = viewModel::setIconPackPackage,
            onSmallFolderDisableBackgroundChanged = viewModel::setSmallFolderDisableBackground,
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

private class LauncherIconSettingsViewModelFactory(
    private val repository: LauncherIconSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherIconSettingsViewModel::class.java)) {
            return LauncherIconSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LauncherIconSettingsScreen(
    title: String,
    state: LauncherIconSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onLauncherNoLabelModeChanged: (Boolean) -> Unit,
    onLabelTextScaleEnabledChanged: (Boolean) -> Unit,
    onLabelTextScaleValueChanged: (Float) -> Unit,
    onLauncherDrawerNoLabelModeChanged: (Boolean) -> Unit,
    onDrawerLabelTextScaleEnabledChanged: (Boolean) -> Unit,
    onDrawerLabelTextScaleValueChanged: (Float) -> Unit,
    onLauncherHideBluePointChanged: (Boolean) -> Unit,
    onIconScaleOverrideChanged: (Boolean) -> Unit,
    onIconScaleValueChanged: (Float) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    onAppIconUnmaskDynamicChanged: (Boolean) -> Unit,
    onIconPackEnabledChanged: (Boolean) -> Unit,
    onIconPackPackageChanged: (String) -> Unit,
    onSmallFolderDisableBackgroundChanged: (Boolean) -> Unit,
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
                    sections = launcherIconSettingsSections(
                        state = state,
                        onLauncherNoLabelModeChanged = onLauncherNoLabelModeChanged,
                        onLabelTextScaleEnabledChanged = onLabelTextScaleEnabledChanged,
                        onLabelTextScaleValueChanged = onLabelTextScaleValueChanged,
                        onLauncherDrawerNoLabelModeChanged = onLauncherDrawerNoLabelModeChanged,
                        onDrawerLabelTextScaleEnabledChanged = onDrawerLabelTextScaleEnabledChanged,
                        onDrawerLabelTextScaleValueChanged = onDrawerLabelTextScaleValueChanged,
                        onLauncherHideBluePointChanged = onLauncherHideBluePointChanged,
                        onIconScaleOverrideChanged = onIconScaleOverrideChanged,
                        onIconScaleValueChanged = onIconScaleValueChanged,
                        onAppIconUnmaskChanged = onAppIconUnmaskChanged,
                        onAppIconUnmaskDynamicChanged = onAppIconUnmaskDynamicChanged,
                        onIconPackEnabledChanged = onIconPackEnabledChanged,
                        onIconPackPackageChanged = onIconPackPackageChanged,
                        onSmallFolderDisableBackgroundChanged = onSmallFolderDisableBackgroundChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun launcherIconSettingsSections(
    state: LauncherIconSettingsUiState,
    onLauncherNoLabelModeChanged: (Boolean) -> Unit,
    onLabelTextScaleEnabledChanged: (Boolean) -> Unit,
    onLabelTextScaleValueChanged: (Float) -> Unit,
    onLauncherDrawerNoLabelModeChanged: (Boolean) -> Unit,
    onDrawerLabelTextScaleEnabledChanged: (Boolean) -> Unit,
    onDrawerLabelTextScaleValueChanged: (Float) -> Unit,
    onLauncherHideBluePointChanged: (Boolean) -> Unit,
    onIconScaleOverrideChanged: (Boolean) -> Unit,
    onIconScaleValueChanged: (Float) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    onAppIconUnmaskDynamicChanged: (Boolean) -> Unit,
    onIconPackEnabledChanged: (Boolean) -> Unit,
    onIconPackPackageChanged: (String) -> Unit,
    onSmallFolderDisableBackgroundChanged: (Boolean) -> Unit,
): List<SettingSection> {
    val labelAndBadgeItems = buildList {
        add(
            LauncherIconCatalog.NO_LABEL_MODE.switchItem(
                checked = state.noLabelMode,
                onCheckedChange = onLauncherNoLabelModeChanged
            )
        )
        add(
            LauncherIconCatalog.LABEL_TEXT_SCALE.switchItem(
                checked = state.labelTextScaleEnabled,
                onCheckedChange = onLabelTextScaleEnabledChanged,
                enabled = !state.noLabelMode
            )
        )
        if (state.labelTextScaleEnabled && !state.noLabelMode) {
            add(
                SettingItem.Slider(
                    title = stringResource(R.string.launcher_label_text_scale_value_title),
                    value = state.labelTextScaleValue,
                    valueText = String.format(Locale.US, "%.2fx", state.labelTextScaleValue),
                    valueRange = LauncherIconSettingsRepository.LABEL_TEXT_SCALE_MIN..
                        LauncherIconSettingsRepository.LABEL_TEXT_SCALE_MAX,
                    // 0.05 step from 0.50 to 2.00 -> 29 intermediate steps
                    steps = 29,
                    onValueChange = {
                        onLabelTextScaleValueChanged((it * 20f).roundToInt() / 20f)
                    },
                    key = LauncherIconCatalog.LABEL_TEXT_SCALE_VALUE.id
                )
            )
        }
        add(
            LauncherIconCatalog.DRAWER_NO_LABEL_MODE.switchItem(
                checked = state.drawerNoLabelMode,
                onCheckedChange = onLauncherDrawerNoLabelModeChanged
            )
        )
        add(
            LauncherIconCatalog.DRAWER_LABEL_TEXT_SCALE.switchItem(
                checked = state.drawerLabelTextScaleEnabled,
                onCheckedChange = onDrawerLabelTextScaleEnabledChanged,
                enabled = !state.drawerNoLabelMode
            )
        )
        if (state.drawerLabelTextScaleEnabled && !state.drawerNoLabelMode) {
            add(
                LauncherIconCatalog.DRAWER_LABEL_TEXT_SCALE_VALUE.sliderItem(
                    value = state.drawerLabelTextScaleValue,
                    valueText = String.format(Locale.US, "%.2fx", state.drawerLabelTextScaleValue),
                    valueRange = LauncherIconSettingsRepository.LABEL_TEXT_SCALE_MIN..
                        LauncherIconSettingsRepository.LABEL_TEXT_SCALE_MAX,
                    steps = 29,
                    onValueChange = {
                        onDrawerLabelTextScaleValueChanged((it * 20f).roundToInt() / 20f)
                    }
                )
            )
        }
        add(
            LauncherIconCatalog.HIDE_BLUE_POINT.switchItem(
                checked = state.hideBluePoint,
                onCheckedChange = onLauncherHideBluePointChanged
            )
        )
    }

    val iconItems = buildList {
        add(
            LauncherIconCatalog.ICON_SCALE_OVERRIDE.switchItem(
                checked = state.iconScaleOverride,
                onCheckedChange = onIconScaleOverrideChanged
            )
        )
        if (state.iconScaleOverride) {
            add(
                SettingItem.Slider(
                    title = stringResource(R.string.launcher_icon_scale_value_title),
                    value = state.iconScaleValue,
                    valueText = String.format(Locale.US, "%.1f", state.iconScaleValue),
                    valueRange = LauncherIconSettingsRepository.ICON_SCALE_MIN..
                        LauncherIconSettingsRepository.ICON_SCALE_MAX,
                    // 0.1 step from 0.5 to 3.0 -> 25 intermediate steps
                    steps = 25,
                    onValueChange = {
                        onIconScaleValueChanged((it * 10).toInt() / 10f)
                    },
                    key = LauncherIconCatalog.ICON_SCALE_VALUE.id
                )
            )
        }
        add(
            LauncherIconCatalog.APP_ICON_UNMASK.switchItem(
                checked = state.appIconUnmask,
                onCheckedChange = onAppIconUnmaskChanged
            )
        )
        if (state.appIconUnmask) {
            add(
                LauncherIconCatalog.APP_ICON_UNMASK_DYNAMIC.switchItem(
                    checked = state.appIconUnmaskDynamic,
                    onCheckedChange = onAppIconUnmaskDynamicChanged
                )
            )
        }
        add(
            LauncherIconCatalog.ICON_PACK.switchItem(
                checked = state.iconPackEnabled,
                onCheckedChange = onIconPackEnabledChanged
            )
        )
        if (state.iconPackEnabled) {
            add(
                LauncherIconCatalog.ICON_PACK_PACKAGE.customItem(
                    content = {
                        IconPackRow(
                            packs = state.iconPacks,
                            selectedPackage = state.iconPackPackage,
                            onSelect = onIconPackPackageChanged
                        )
                    }
                )
            )
        }
        add(
            LauncherIconCatalog.SMALL_FOLDER_DISABLE_BACKGROUND.switchItem(
                checked = state.smallFolderDisableBackground,
                onCheckedChange = onSmallFolderDisableBackgroundChanged
            )
        )
    }
    return listOf(
        SettingSection(items = labelAndBadgeItems),
        SettingSection(items = iconItems),
    )
}

@Composable
private fun IconPackRow(
    packs: List<IconPackInfo>,
    selectedPackage: String,
    onSelect: (String) -> Unit
) {
    val defaultLabel = stringResource(R.string.launcher_icon_pack_default)
    val emptyLabel = stringResource(R.string.launcher_icon_pack_none_installed)
    val options = remember(packs, defaultLabel) {
        buildList {
            add(IconPackChoice("", defaultLabel))
            packs.forEach { add(IconPackChoice(it.packageName, it.label)) }
        }
    }
    val value = options.firstOrNull { it.packageName == selectedPackage }?.label ?: defaultLabel
    ZToolPopupMenuSettingRow(
        title = stringResource(R.string.launcher_icon_pack_package_title),
        summary = if (packs.isEmpty()) {
            emptyLabel
        } else {
            stringResource(R.string.launcher_icon_pack_package_summary)
        },
        value = value,
        options = options,
        optionLabel = { it.label },
        onOptionSelected = { onSelect(it.packageName) }
    )
}

private data class IconPackChoice(val packageName: String, val label: String)
