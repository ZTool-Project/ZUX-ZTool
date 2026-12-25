package com.qimian233.ztool.screens.zuisetting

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
import com.qimian233.ztool.data.settings.SettingsDetailRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.SettingsDetailUiState
import com.qimian233.ztool.viewmodel.SettingsDetailViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object ZuiSettingsDetailCatalog : ScreenCatalog(
    route = FeatureDestination.SettingsDetail.route,
    groupTitleRes = R.string.settings_app_name,
    requiresPackage = ScopeKeys.SETTINGS.packageName
) {
    val FONT_MANAGER = row(
        id = "settings_detail_font_manager",
        titleRes = R.string.settings_font_manager_title,
        summaryRes = R.string.settings_font_manager_summary,
        keywords = listOf("font", "ttf", "otf", "字体", "导入字体", "导出字体", "export")
    )
    val ABOUT_DEVICE_INFO = row(
        id = "settings_detail_about_device_info",
        titleRes = R.string.settings_about_device_info_title,
        summaryRes = R.string.settings_about_device_info_master_summary,
        keywords = listOf("关于本机", "关于平板", "设备信息", "about device", "device info")
    )
    val NATIVE_PERMISSION_CONTROLLER = prefRow(
        pref = PreferenceKeys.PERMISSION_CONTROLLER_HOOK,
        titleRes = R.string.settings_native_permission_controller_enable_title,
        summaryRes = R.string.settings_native_permission_controller_enable_summary
    )
    val ALLOW_ADDING_LANGUAGE = prefRow(
        pref = PreferenceKeys.ALLOW_ADD_LANGUAGE,
        titleRes = R.string.settings_allow_adding_language
    )
    val ALLOW_DISABLE_DOLBY = prefRow(
        pref = PreferenceKeys.ALLOW_DISPLAY_DOLBY,
        titleRes = R.string.settings_allow_disable_dolby,
        summaryRes = R.string.settings_allow_disable_dolby_summary
    )
    val APP_DETAILS_COMPLETION = prefRow(
        pref = PreferenceKeys.APP_DETAILS,
        titleRes = R.string.settings_app_details_completion,
        summaryRes = R.string.settings_app_details_completion_summary
    )
    val APP_ICON_UNMASK = prefRow(
        pref = PreferenceKeys.SETTINGS_APP_ICON_UNMASK,
        titleRes = R.string.settings_app_icon_unmask_title,
        summaryRes = R.string.settings_app_icon_unmask_summary
    )
    val KEYBOARD_REPEAT_KEYS = prefRow(
        pref = PreferenceKeys.SETTINGS_KEYBOARD_REPEAT_KEYS,
        titleRes = R.string.settings_keyboard_repeat_keys_title,
        summaryRes = R.string.settings_keyboard_repeat_keys_summary
    )
}

@Composable
fun SettingsDetailRoute(
    title: String,
    onBack: () -> Unit,
    onOpenFontManager: () -> Unit = {},
    onOpenAboutDeviceInfo: () -> Unit = {},
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("SettingsDetailRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            SettingsDetailViewModelFactory(
                SettingsDetailRepository(context.applicationContext)
            )
        )[SettingsDetailViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()

    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val restartScopes = remember {
        listOf(
            ScopeKeys.SETTINGS,
            ScopeKeys.PERMISSION_CONTROLLER,
            ScopeKeys.ZUI_SAFE_CENTER,
            ScopeKeys.SYSTEM_UI
        )
    }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SettingsDetailScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry,
            onOpenFontManager = onOpenFontManager,
            onOpenAboutDeviceInfo = onOpenAboutDeviceInfo,
            onAllowNativePermissionControllerChanged = viewModel::setAllowNativePermissionController,
            onAllowDisableDolbyChanged = viewModel::setAllowDisableDolby,
            onAppDetailsChanged = viewModel::setAppDetails,
            onAppIconUnmaskChanged = viewModel::setAppIconUnmask,
            onKeyboardRepeatKeysChanged = viewModel::setKeyboardRepeatKeys,
            onAllowAddingLanguageChanged = viewModel::setAllowAddingLanguage,
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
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

private class SettingsDetailViewModelFactory(
    private val repository: SettingsDetailRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsDetailViewModel::class.java)) {
            return SettingsDetailViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun SettingsDetailScreen(
    title: String,
    state: SettingsDetailUiState,
    onBack: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
    onOpenFontManager: () -> Unit,
    onOpenAboutDeviceInfo: () -> Unit,
    onAllowNativePermissionControllerChanged: (Boolean) -> Unit,
    onAllowDisableDolbyChanged: (Boolean) -> Unit,
    onAppDetailsChanged: (Boolean) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    onKeyboardRepeatKeysChanged: (Boolean) -> Unit,
    onAllowAddingLanguageChanged: (Boolean) -> Unit,
    onRestartScope: () -> Unit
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
                onClick = onRestartScope,
                icon = {
                    Icon(
                        imageVector = ZToolIcons.Refresh,
                        contentDescription = null
                    )
                },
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
                    .padding(bottom = 88.dp)
            ) {
                ZToolSettingsList(
                    highlightRegistry = highlightRegistry,
                    sections = settingsDetailSections(
                        state = state,
                        onOpenFontManager = onOpenFontManager,
                        onOpenAboutDeviceInfo = onOpenAboutDeviceInfo,
                        onAllowNativePermissionControllerChanged = onAllowNativePermissionControllerChanged,
                        onAllowDisableDolbyChanged = onAllowDisableDolbyChanged,
                        onAppDetailsChanged = onAppDetailsChanged,
                        onAppIconUnmaskChanged = onAppIconUnmaskChanged,
                        onKeyboardRepeatKeysChanged = onKeyboardRepeatKeysChanged,
                        onAllowAddingLanguageChanged = onAllowAddingLanguageChanged,
                    )
                )
            }
        }
    }
}

@Composable
private fun settingsDetailSections(
    state: SettingsDetailUiState,
    onOpenFontManager: () -> Unit,
    onOpenAboutDeviceInfo: () -> Unit,
    onAllowNativePermissionControllerChanged: (Boolean) -> Unit,
    onAllowDisableDolbyChanged: (Boolean) -> Unit,
    onAppDetailsChanged: (Boolean) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    onKeyboardRepeatKeysChanged: (Boolean) -> Unit,
    onAllowAddingLanguageChanged: (Boolean) -> Unit,
): List<SettingSection> {
    return buildList {
        add(
            SettingSection(
                title = stringResource(R.string.settings_font_settings_title),
                items = listOf(
                    settingsDetailActionItem(
                        key = ZuiSettingsDetailCatalog.FONT_MANAGER.id,
                        title = stringResource(R.string.settings_font_manager_title),
                        summary = stringResource(R.string.settings_font_manager_summary),
                        onClick = onOpenFontManager
                    )
                )
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.settings_about_device_info_section_title),
                items = listOf(
                    settingsDetailActionItem(
                        key = ZuiSettingsDetailCatalog.ABOUT_DEVICE_INFO.id,
                        title = stringResource(R.string.settings_about_device_info_title),
                        summary = stringResource(R.string.settings_about_device_info_master_summary),
                        onClick = onOpenAboutDeviceInfo
                    )
                )
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.settings_misc),
                items = listOf(
                    ZuiSettingsDetailCatalog.NATIVE_PERMISSION_CONTROLLER.switchItem(
                        checked = state.allowNativePermissionController,
                        onCheckedChange = onAllowNativePermissionControllerChanged
                    ),
                    ZuiSettingsDetailCatalog.ALLOW_ADDING_LANGUAGE.switchItem(
                        checked = state.allowAddingLanguages,
                        onCheckedChange = onAllowAddingLanguageChanged
                    ),
                    ZuiSettingsDetailCatalog.ALLOW_DISABLE_DOLBY.switchItem(
                        checked = state.allowDisableDolby,
                        onCheckedChange = onAllowDisableDolbyChanged
                    ),
                    ZuiSettingsDetailCatalog.APP_DETAILS_COMPLETION.switchItem(
                        checked = state.appDetail,
                        onCheckedChange = onAppDetailsChanged
                    ),
                    ZuiSettingsDetailCatalog.APP_ICON_UNMASK.switchItem(
                        checked = state.appIconUnmask,
                        onCheckedChange = onAppIconUnmaskChanged
                    ),
                    ZuiSettingsDetailCatalog.KEYBOARD_REPEAT_KEYS.switchItem(
                        checked = state.keyboardRepeatKeys,
                        onCheckedChange = onKeyboardRepeatKeysChanged
                    ),
                )
            )
        )

    }
}

@Composable
private fun settingsDetailActionItem(
    title: String,
    summary: String,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    key: String
): SettingItem {
    return SettingItem.Action(
        key = key,
        title = title,
        summary = summary,
        onClick = onClick,
        trailingContent = {
            if (icon != null) {
                icon()
            } else {
                Icon(
                    imageVector = ZToolIcons.ArrowForward,
                    contentDescription = null,
                    tint = LocalZToolColorScheme.current.onSurfaceVariant
                )
            }
        }
    )
}
