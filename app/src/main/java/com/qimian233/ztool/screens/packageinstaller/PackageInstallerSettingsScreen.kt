package com.qimian233.ztool.screens.packageinstaller

import android.widget.Toast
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
import com.qimian233.ztool.data.packageinstaller.PackageInstallerSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.viewmodel.PackageInstallerSettingsUiState
import com.qimian233.ztool.viewmodel.PackageInstallerSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.search.SearchParentMode
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object PackageInstallerCatalog : ScreenCatalog(
    route = FeatureDestination.PackageInstaller.route,
    groupTitleRes = R.string.package_installer_app_name,
    requiresPackage = ScopeKeys.PACKAGE_INSTALLER.packageName
) {
    val SHOW_APP_DETAILS = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS,
        titleRes = R.string.package_installer_show_app_details_title,
        keywords = listOf("版本", "版本号", "版本代码", "SDK", "体积", "应用大小", "version", "size")
    )
    val ENABLE_ROW_STYLE = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK,
        titleRes = R.string.package_installer_enable_row_style_title
    )
    val V2_DARK_COLOR_FIX = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX,
        titleRes = R.string.package_installer_v2_dark_color_fix_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_ON
    )
    val OEM_DIALOG_STYLE = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE,
        titleRes = R.string.package_installer_oem_dialog_style_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val DISABLE_INSTALLER_AD = prefRow(
        pref = PreferenceKeys.DISABLE_INSTALLER_AD,
        titleRes = R.string.package_installer_disable_installer_ad_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val DISABLE_DELETE_PACKAGE = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_DISABLE_DELETE,
        titleRes = R.string.package_installer_disable_delete_package_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val LOCK_DELETE_CHECKBOX = prefRow(
        pref = PreferenceKeys.PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX,
        titleRes = R.string.package_installer_lock_delete_checkbox_title,
        parent = DISABLE_DELETE_PACKAGE,
        parentMode = SearchParentMode.REQUIRE_ON
    )
    val DISABLE_SCAN_APK = prefRow(
        pref = PreferenceKeys.DISABLE_SCAN_APK,
        titleRes = R.string.package_installer_disable_scan_apk_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val ONLY_ALLOW = prefRow(
        pref = PreferenceKeys.ALWAYS_ALLOW_PERMISSION,
        titleRes = R.string.package_installer_only_allow_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
    val SKIP_WARN_PAGE = prefRow(
        pref = PreferenceKeys.SKIP_WARN_PAGE,
        titleRes = R.string.package_installer_skip_warn_page_title,
        parent = ENABLE_ROW_STYLE,
        parentMode = SearchParentMode.REQUIRE_OFF
    )
}

@Composable
fun PackageInstallerSettingsRoute(
    title: String,
    packageName: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("PackageInstallerSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            PackageInstallerSettingsViewModelFactory(
                PackageInstallerSettingsRepository(context.applicationContext)
            )
        )[PackageInstallerSettingsViewModel::class.java]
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
        PackageInstallerSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = viewModel::showRestartConfirmDialog,
            onDisableScanApkChanged = viewModel::setDisableScanApk,
            onAlwaysAllowPermissionChanged = viewModel::setAlwaysAllowPermission,
            onSkipWarnPageChanged = viewModel::setSkipWarnPage,
            onDisableInstallerAdChanged = viewModel::setDisableInstallerAd,
            onPackageInstallerStyleHookChanged = viewModel::setPackageInstallerStyleHook,
            onV2DarkColorFixChanged = viewModel::setV2DarkColorFix,
            onDisableDeletePackageChanged = viewModel::setDisableDeletePackage,
            onLockDeleteCheckBoxChanged = viewModel::setLockDeleteCheckBox,
            onShowAppDetailsChanged = viewModel::setShowAppDetails,
            onOemDialogStyleChanged = viewModel::setOemDialogStyle,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (uiState.showRestartConfirmDialog) {
        RestartConfirmDialog(
            packageName = packageName,
            onConfirm = {
                viewModel.forceStopPackage(
                    onFailure = {
                        Toast.makeText(context, R.string.package_installer_restart_fail_simple, Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onDismiss = viewModel::dismissRestartConfirmDialog
        )
    }
}

internal class PackageInstallerSettingsViewModelFactory(
    private val repository: PackageInstallerSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PackageInstallerSettingsViewModel::class.java)) {
            return PackageInstallerSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
internal fun PackageInstallerSettingsScreen(
    title: String,
    state: PackageInstallerSettingsUiState,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onDisableScanApkChanged: (Boolean) -> Unit,
    onAlwaysAllowPermissionChanged: (Boolean) -> Unit,
    onSkipWarnPageChanged: (Boolean) -> Unit,
    onDisableInstallerAdChanged: (Boolean) -> Unit,
    onPackageInstallerStyleHookChanged: (Boolean) -> Unit,
    onV2DarkColorFixChanged: (Boolean) -> Unit,
    onDisableDeletePackageChanged: (Boolean) -> Unit,
    onLockDeleteCheckBoxChanged: (Boolean) -> Unit,
    onShowAppDetailsChanged: (Boolean) -> Unit,
    onOemDialogStyleChanged: (Boolean) -> Unit,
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
                    sections = packageInstallerSettingsSections(
                        state = state,
                        onDisableScanApkChanged = onDisableScanApkChanged,
                        onAlwaysAllowPermissionChanged = onAlwaysAllowPermissionChanged,
                        onSkipWarnPageChanged = onSkipWarnPageChanged,
                        onDisableInstallerAdChanged = onDisableInstallerAdChanged,
                        onPackageInstallerStyleHookChanged = onPackageInstallerStyleHookChanged,
                        onV2DarkColorFixChanged = onV2DarkColorFixChanged,
                        onDisableDeletePackageChanged = onDisableDeletePackageChanged,
                        onLockDeleteCheckBoxChanged = onLockDeleteCheckBoxChanged,
                        onShowAppDetailsChanged = onShowAppDetailsChanged,
                        onOemDialogStyleChanged = onOemDialogStyleChanged
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
internal fun packageInstallerSettingsSections(
    state: PackageInstallerSettingsUiState,
    onDisableScanApkChanged: (Boolean) -> Unit,
    onAlwaysAllowPermissionChanged: (Boolean) -> Unit,
    onSkipWarnPageChanged: (Boolean) -> Unit,
    onDisableInstallerAdChanged: (Boolean) -> Unit,
    onPackageInstallerStyleHookChanged: (Boolean) -> Unit,
    onV2DarkColorFixChanged: (Boolean) -> Unit,
    onDisableDeletePackageChanged: (Boolean) -> Unit,
    onLockDeleteCheckBoxChanged: (Boolean) -> Unit,
    onShowAppDetailsChanged: (Boolean) -> Unit,
    onOemDialogStyleChanged: (Boolean) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.package_installer_fun_title_function),
            items = buildList {
                add(
                    PackageInstallerCatalog.SHOW_APP_DETAILS.switchItem(
                        checked = state.showAppDetails,
                        onCheckedChange = onShowAppDetailsChanged
                    )
                )
                add(
                    PackageInstallerCatalog.ENABLE_ROW_STYLE.switchItem(
                        checked = state.packageInstallerStyleHook,
                        onCheckedChange = onPackageInstallerStyleHookChanged
                    )
                )
                if (state.packageInstallerStyleHook) {
                    add(
                        PackageInstallerCatalog.V2_DARK_COLOR_FIX.switchItem(
                            checked = state.v2DarkColorFix,
                            onCheckedChange = onV2DarkColorFixChanged
                        )
                    )
                }
                if (!state.packageInstallerStyleHook) {
                    add(
                        PackageInstallerCatalog.OEM_DIALOG_STYLE.switchItem(
                            checked = state.oemDialogStyle,
                            onCheckedChange = onOemDialogStyleChanged
                        )
                    )
                    add(
                        PackageInstallerCatalog.DISABLE_INSTALLER_AD.switchItem(
                            checked = state.disableInstallerAd,
                            onCheckedChange = onDisableInstallerAdChanged
                        )
                    )
                    add(
                        PackageInstallerCatalog.DISABLE_DELETE_PACKAGE.switchItem(
                            checked = state.disableDeletePackage,
                            onCheckedChange = onDisableDeletePackageChanged
                        )
                    )
                    if (state.disableDeletePackage) {
                        add(
                            PackageInstallerCatalog.LOCK_DELETE_CHECKBOX.switchItem(
                                checked = state.lockDeleteCheckBox,
                                onCheckedChange = onLockDeleteCheckBoxChanged
                            )
                        )
                    }
                    add(
                        PackageInstallerCatalog.DISABLE_SCAN_APK.switchItem(
                            checked = state.disableScanApk,
                            onCheckedChange = onDisableScanApkChanged
                        )
                    )
                    add(
                        PackageInstallerCatalog.ONLY_ALLOW.switchItem(
                            checked = state.alwaysAllowPermission,
                            onCheckedChange = onAlwaysAllowPermissionChanged
                        )
                    )
                    add(
                        PackageInstallerCatalog.SKIP_WARN_PAGE.switchItem(
                            checked = state.skipWarnPage,
                            onCheckedChange = onSkipWarnPageChanged
                        )
                    )
                }
            }
        )
    )
}

@Composable
internal fun RestartConfirmDialog(
    packageName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_restart_xp_title)) },
        text = {
            Text(
                stringResource(R.string.common_restart_xp_message_header) +
                    packageName +
                    stringResource(R.string.common_restart_xp_message)
            )
        },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = stringResource(R.string.common_restart_yes))
        },
        dismissButton = {
            ZToolTextButton(onClick = onDismiss, text = stringResource(R.string.common_restart_no), isPrimary = false)
        }
    )
}
