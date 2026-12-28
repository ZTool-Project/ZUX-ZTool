package com.qimian233.ztool.screens.tbengine

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.qimian233.ztool.data.tbengine.TbEngineSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTextInputRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.viewmodel.TbEngineSettingsUiState
import com.qimian233.ztool.viewmodel.TbEngineSettingsViewModel
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object TbEngineCatalog : ScreenCatalog(
    route = FeatureDestination.TbEngine.route,
    groupTitleRes = R.string.tb_engine_app_name,
    requiresPackage = ScopeKeys.TB_ENGINE.packageName
) {
    val DISABLE_AUTO_DOWNLOAD = prefRow(
        pref = PreferenceKeys.DISABLE_TB_ENGINE_AUTO_DOWNLOAD,
        titleRes = R.string.tb_engine_disable_auto_download_title,
        summaryRes = R.string.tb_engine_disable_auto_download_summary
    )
    val DISABLE_AUTO_INSTALL = prefRow(
        pref = PreferenceKeys.DISABLE_TB_ENGINE_AUTO_INSTALL,
        titleRes = R.string.tb_engine_disable_auto_install_title,
        summaryRes = R.string.tb_engine_disable_auto_install_summary
    )
    val DISABLE_APP_UPDATE = prefRow(
        pref = PreferenceKeys.DISABLE_TB_ENGINE_APP_UPDATE,
        titleRes = R.string.tb_engine_disable_app_update_title,
        summaryRes = R.string.tb_engine_disable_app_update_summary
    )
    val DISABLE_PUSH = prefRow(
        pref = PreferenceKeys.DISABLE_TB_ENGINE_PUSH,
        titleRes = R.string.tb_engine_disable_push_title,
        summaryRes = R.string.tb_engine_disable_push_summary
    )
    val DISABLE_REPORTING = prefRow(
        pref = PreferenceKeys.DISABLE_TB_ENGINE_REPORTING,
        titleRes = R.string.tb_engine_disable_reporting_title,
        summaryRes = R.string.tb_engine_disable_reporting_summary
    )
    val SIGN_LOCAL_OTA = prefRow(
        pref = PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA,
        titleRes = R.string.tb_engine_sign_local_ota_title,
        summaryRes = R.string.tb_engine_sign_local_ota_summary
    )
    val CUSTOM_PARAMS = prefRow(
        pref = PreferenceKeys.CUSTOM_OTA_PARAMETERS,
        titleRes = R.string.system_update_custom_params_title
    )
}

@Composable
fun TbEngineSettingsRoute(
    title: String,
    packageName: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("TbEngineSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            TbEngineSettingsViewModelFactory(
                TbEngineSettingsRepository(context.applicationContext)
            )
        )[TbEngineSettingsViewModel::class.java]
    }
    val unknownText = stringResource(R.string.common_unknown)

    LaunchedEffect(viewModel) {
        viewModel.initialize(unknownText)
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val certUnmountSuccessString = stringResource(R.string.tb_engine_cert_unmount_success)

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        TbEngineSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onDisableAutoDownloadChanged = viewModel::setDisableAutoDownload,
            onDisableAutoInstallChanged = viewModel::setDisableAutoInstall,
            onDisableAppUpdateChanged = viewModel::setDisableAppUpdate,
            onDisablePushChanged = viewModel::setDisablePush,
            onDisableReportingChanged = viewModel::setDisableReporting,
            onSignLocalOtaChanged = { enabled ->
                if (enabled) {
                    viewModel.requestEnableSignLocalOta()
                } else {
                    viewModel.disarmLocalOtaSign { error ->
                        Toast.makeText(
                            context,
                            error ?: certUnmountSuccessString,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onCustomVersionChanged = viewModel::setCustomVersion,
            onCustomDeviceIdChanged = viewModel::setCustomDeviceId,
            onRestartScope = viewModel::showRestartDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    uiState.errorDialogMessage?.let { message ->
        ZToolDialog(
            onDismissRequest = viewModel::dismissErrorDialog,
            title = { Text(stringResource(R.string.common_error_title)) },
            text = { Text(message) },
            confirmButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissErrorDialog,
                    text = stringResource(R.string.common_confirm)
                )
            }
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

    if (uiState.showCertMountDialog) {
        val certMountSuccessString = stringResource(R.string.tb_engine_cert_mount_success)
        ZToolDialog(
            onDismissRequest = viewModel::dismissCertMountDialog,
            title = { Text(stringResource(R.string.tb_engine_cert_mount_confirm_title)) },
            text = { Text(stringResource(R.string.tb_engine_cert_mount_confirm_message)) },
            confirmButton = {
                ZToolTextButton(
                    onClick = {
                        viewModel.confirmArmLocalOtaSign { error ->
                            Toast.makeText(
                                context,
                                error ?: certMountSuccessString,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    text = stringResource(R.string.tb_engine_cert_mount_confirm_action)
                )
            },
            dismissButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissCertMountDialog,
                    text = stringResource(R.string.common_cancel),
                    isPrimary = false
                )
            }
        )
    }
}

private class TbEngineSettingsViewModelFactory(
    private val repository: TbEngineSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TbEngineSettingsViewModel::class.java)) {
            return TbEngineSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun TbEngineSettingsScreen(
    title: String,
    state: TbEngineSettingsUiState,
    onBack: () -> Unit,
    onDisableAutoDownloadChanged: (Boolean) -> Unit,
    onDisableAutoInstallChanged: (Boolean) -> Unit,
    onDisableAppUpdateChanged: (Boolean) -> Unit,
    onDisablePushChanged: (Boolean) -> Unit,
    onDisableReportingChanged: (Boolean) -> Unit,
    onSignLocalOtaChanged: (Boolean) -> Unit,
    onCustomVersionChanged: (String) -> Unit,
    onCustomDeviceIdChanged: (String) -> Unit,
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
                    sections = tbEngineSettingsSections(
                        state = state,
                        onDisableAutoDownloadChanged = onDisableAutoDownloadChanged,
                        onDisableAutoInstallChanged = onDisableAutoInstallChanged,
                        onDisableAppUpdateChanged = onDisableAppUpdateChanged,
                        onDisablePushChanged = onDisablePushChanged,
                        onDisableReportingChanged = onDisableReportingChanged,
                        onSignLocalOtaChanged = onSignLocalOtaChanged,
                        onCustomVersionChanged = onCustomVersionChanged,
                        onCustomDeviceIdChanged = onCustomDeviceIdChanged
                    ),
                    bottomPadding = 88.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun tbEngineSettingsSections(
    state: TbEngineSettingsUiState,
    onDisableAutoDownloadChanged: (Boolean) -> Unit,
    onDisableAutoInstallChanged: (Boolean) -> Unit,
    onDisableAppUpdateChanged: (Boolean) -> Unit,
    onDisablePushChanged: (Boolean) -> Unit,
    onDisableReportingChanged: (Boolean) -> Unit,
    onSignLocalOtaChanged: (Boolean) -> Unit,
    onCustomVersionChanged: (String) -> Unit,
    onCustomDeviceIdChanged: (String) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.tb_engine_setting_title),
            items = listOf(
                TbEngineCatalog.DISABLE_AUTO_DOWNLOAD.switchItem(
                    checked = state.disableAutoDownload,
                    onCheckedChange = onDisableAutoDownloadChanged
                ),
                TbEngineCatalog.DISABLE_AUTO_INSTALL.switchItem(
                    checked = state.disableAutoInstall,
                    onCheckedChange = onDisableAutoInstallChanged
                ),
                TbEngineCatalog.DISABLE_APP_UPDATE.switchItem(
                    checked = state.disableAppUpdate,
                    onCheckedChange = onDisableAppUpdateChanged
                ),
                TbEngineCatalog.DISABLE_PUSH.switchItem(
                    checked = state.disablePush,
                    onCheckedChange = onDisablePushChanged
                ),
                TbEngineCatalog.DISABLE_REPORTING.switchItem(
                    checked = state.disableReporting,
                    onCheckedChange = onDisableReportingChanged
                ),
                TbEngineCatalog.SIGN_LOCAL_OTA.switchItem(
                    checked = state.signLocalOta,
                    onCheckedChange = onSignLocalOtaChanged,
                    enabled = !state.isBusyWithOtaCert
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.system_update_custom_params_title),
            items = listOf(
                TbEngineCatalog.CUSTOM_PARAMS.customItem(
                    content = {
                        TbEngineCustomParamsContent(
                            state = state,
                            onCustomVersionChanged = onCustomVersionChanged,
                            onCustomDeviceIdChanged = onCustomDeviceIdChanged
                        )
                    }
                )
            )
        )
    )
}

@Composable
private fun TbEngineCustomParamsContent(
    state: TbEngineSettingsUiState,
    onCustomVersionChanged: (String) -> Unit,
    onCustomDeviceIdChanged: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.system_update_custom_params_desc),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        ZToolTextInputRow(
            value = state.customVersion,
            onValueChange = onCustomVersionChanged,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            label = stringResource(R.string.system_update_current_version_fmt, state.currentVersion),
            singleLine = true,
            horizontalPadding = 0.dp
        )
        ZToolTextInputRow(
            value = state.customDeviceId,
            onValueChange = onCustomDeviceIdChanged,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            label = stringResource(R.string.system_update_current_sn_fmt, state.currentSn),
            singleLine = true,
            horizontalPadding = 0.dp
        )
    }
}
