package com.qimian233.ztool.screens.systemui.lockscreen

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.OwnerInfoQuoteSources
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.LockScreenSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTextInputRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.ApiTestResult
import com.qimian233.ztool.viewmodel.LockScreenSettingsUiState
import com.qimian233.ztool.viewmodel.LockScreenSettingsViewModel

@Composable
fun LockScreenSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("LockScreenSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            LockScreenSettingsViewModelFactory(
                LockScreenSettingsRepository(context.applicationContext)
            )
        )[LockScreenSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val importSuccessText = stringResource(R.string.system_ui_lock_screen_owner_info_import_success_message)
    val importFailedText = stringResource(R.string.system_ui_lock_screen_owner_info_import_failed_error)
    val ownerInfoFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onOwnerInfoFileSelected(uri) { success ->
                Toast.makeText(
                    context,
                    if (success) importSuccessText else importFailedText,
                    Toast.LENGTH_SHORT
                ).show()
            }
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
        LockScreenSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onYiYanChanged = viewModel::setYiYanEnabled,
            onOwnerInfoSourceChanged = viewModel::setOwnerInfoSource,
            onImportOwnerInfoFile = { ownerInfoFileLauncher.launch(arrayOf("text/plain")) },
            onOverrideDeviceOwnerInfoChanged = viewModel::setOverrideDeviceOwnerInfo,
            onNativeAodChanged = viewModel::setNativeAodEnabled,
            onLenovoAodChanged = viewModel::setLenovoAodEnabled,
            onOpenLenovoAodSettings = viewModel::openLenovoAodSettings,
            onApiAddressChanged = viewModel::setApiAddress,
            onRegexChanged = viewModel::setRegex,
            onChargeWattsOptionChanged = viewModel::setChargeWattsOption,
            onShowVoltageChanged = viewModel::setShowVoltage,
            onShowCurrentChanged = viewModel::setShowCurrent,
            onShowPowerChanged = viewModel::setShowPower,
            onShowTemperatureChanged = viewModel::setShowTemperature,
            onShowIndicatorChanged = viewModel::setShowIndicator,
            onCustomFormatEnabledChanged = viewModel::setCustomFormatEnabled,
            onCustomFormatChanged = viewModel::setCustomFormat,
            onClockColorCustomChanged = viewModel::setClockColorCustom,
            onClockColorTextChanged = viewModel::setClockColorText,
            onClockColorEditingFinished = viewModel::finishClockColorEditing,
            onTestApi = {
                viewModel.testApiConnection {
                    Toast.makeText(context, R.string.system_ui_lock_screen_please_input_api_address, Toast.LENGTH_SHORT).show()
                }
            },
            onRestartScope = viewModel::showRestartDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (uiState.showRestartDialog) {
        val restartFailString = stringResource(R.string.common_restart_fail)
        RestartScopeDialog(
            packageName = ScopeKeys.SYSTEM_UI.packageName,
            onConfirm = {
                viewModel.forceStopScope { success, error ->
                    if (success) {
                        Toast.makeText(context, R.string.common_restart_success, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, restartFailString + error, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = viewModel::dismissRestartDialog
        )
    }

    if (uiState.showRootPermissionDialog) {
        RootPermissionDialog(
            onConfirm = viewModel::dismissRootPermissionDialog,
            onDoNotShowAgain = {
                viewModel.confirmSystemUiPermission()
                Toast.makeText(context, R.string.common_no_tip_next_time, Toast.LENGTH_SHORT).show()
            }
        )
    }

    uiState.apiTestResult?.let { result ->
        ApiTestResultDialog(
            result = result,
            onDismiss = viewModel::dismissApiTestResult
        )
    }

    if (uiState.pendingOwnerInfoImportUri != null) {
        OwnerInfoOverwriteDialog(
            onConfirm = {
                viewModel.confirmOwnerInfoFileImport { success ->
                    Toast.makeText(
                        context,
                        if (success) importSuccessText else importFailedText,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = viewModel::dismissOwnerInfoOverwriteDialog
        )
    }
}

private class LockScreenSettingsViewModelFactory(
    private val repository: LockScreenSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LockScreenSettingsViewModel::class.java)) {
            return LockScreenSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun LockScreenSettingsScreen(
    title: String,
    state: LockScreenSettingsUiState,
    onBack: () -> Unit,
    onYiYanChanged: (Boolean) -> Unit,
    onOwnerInfoSourceChanged: (String) -> Unit,
    onImportOwnerInfoFile: () -> Unit,
    onOverrideDeviceOwnerInfoChanged: (Boolean) -> Unit,
    onNativeAodChanged: (Boolean) -> Unit,
    onLenovoAodChanged: (Boolean) -> Unit,
    onOpenLenovoAodSettings: () -> Unit,
    onApiAddressChanged: (String) -> Unit,
    onRegexChanged: (String) -> Unit,
    onTestApi: () -> Unit,
    onChargeWattsOptionChanged: (String) -> Unit,
    onShowVoltageChanged: (Boolean) -> Unit,
    onShowCurrentChanged: (Boolean) -> Unit,
    onShowPowerChanged: (Boolean) -> Unit,
    onShowTemperatureChanged: (Boolean) -> Unit,
    onShowIndicatorChanged: (Boolean) -> Unit,
    onCustomFormatEnabledChanged: (Boolean) -> Unit,
    onCustomFormatChanged: (String) -> Unit,
    onClockColorCustomChanged: (Boolean) -> Unit,
    onClockColorTextChanged: (String) -> Unit,
    onClockColorEditingFinished: () -> Unit,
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
                    sections = lockScreenSettingsSections(
                        state = state,
                        onYiYanChanged = onYiYanChanged,
                        onOwnerInfoSourceChanged = onOwnerInfoSourceChanged,
                        onImportOwnerInfoFile = onImportOwnerInfoFile,
                        onOverrideDeviceOwnerInfoChanged = onOverrideDeviceOwnerInfoChanged,
                        onNativeAodChanged = onNativeAodChanged,
                        onLenovoAodChanged = onLenovoAodChanged,
                        onOpenLenovoAodSettings = onOpenLenovoAodSettings,
                        onApiAddressChanged = onApiAddressChanged,
                        onRegexChanged = onRegexChanged,
                        onTestApi = onTestApi,
                        onChargeWattsOptionChanged = onChargeWattsOptionChanged,
                        onShowVoltageChanged = onShowVoltageChanged,
                        onShowCurrentChanged = onShowCurrentChanged,
                        onShowPowerChanged = onShowPowerChanged,
                        onShowTemperatureChanged = onShowTemperatureChanged,
                        onShowIndicatorChanged = onShowIndicatorChanged,
                        onCustomFormatEnabledChanged = onCustomFormatEnabledChanged,
                        onCustomFormatChanged = onCustomFormatChanged,
                        onClockColorCustomChanged = onClockColorCustomChanged,
                        onClockColorTextChanged = onClockColorTextChanged,
                        onClockColorEditingFinished = onClockColorEditingFinished,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun lockScreenSettingsSections(
    state: LockScreenSettingsUiState,
    onYiYanChanged: (Boolean) -> Unit,
    onOwnerInfoSourceChanged: (String) -> Unit,
    onImportOwnerInfoFile: () -> Unit,
    onOverrideDeviceOwnerInfoChanged: (Boolean) -> Unit,
    onNativeAodChanged: (Boolean) -> Unit,
    onLenovoAodChanged: (Boolean) -> Unit,
    onOpenLenovoAodSettings: () -> Unit,
    onApiAddressChanged: (String) -> Unit,
    onRegexChanged: (String) -> Unit,
    onTestApi: () -> Unit,
    onChargeWattsOptionChanged: (String) -> Unit,
    onShowVoltageChanged: (Boolean) -> Unit,
    onShowCurrentChanged: (Boolean) -> Unit,
    onShowPowerChanged: (Boolean) -> Unit,
    onShowTemperatureChanged: (Boolean) -> Unit,
    onShowIndicatorChanged: (Boolean) -> Unit,
    onCustomFormatEnabledChanged: (Boolean) -> Unit,
    onCustomFormatChanged: (String) -> Unit,
    onClockColorCustomChanged: (Boolean) -> Unit,
    onClockColorTextChanged: (String) -> Unit,
    onClockColorEditingFinished: () -> Unit,
): List<SettingSection> {
    val lockScreenWidgetsItems = buildList {
        add(
            SettingItem.Switch(
                title = stringResource(R.string.system_ui_lock_screen_yi_yan_switch_title),
                checked = state.yiYanEnabled,
                onCheckedChange = onYiYanChanged,
                key = "lock_screen_yi_yan"
            )
        )
        if (state.yiYanEnabled) {
            val apiSourceLabel = stringResource(R.string.system_ui_lock_screen_owner_info_source_api_label)
            val localSourceLabel = stringResource(R.string.system_ui_lock_screen_owner_info_source_local_label)
            val sourceLabel: (String) -> String = {
                if (it == OwnerInfoQuoteSources.LOCAL_FILE) localSourceLabel else apiSourceLabel
            }
            add(
                SettingItem.Dropdown(
                    label = stringResource(R.string.system_ui_lock_screen_owner_info_source_title),
                    value = sourceLabel(state.ownerInfoSource),
                    options = OwnerInfoQuoteSources.entries,
                    optionLabel = sourceLabel,
                    onOptionSelected = onOwnerInfoSourceChanged,
                    key = "lock_screen_owner_info_source"
                )
            )
            if (state.ownerInfoSource == OwnerInfoQuoteSources.NETWORK_API) {
                add(
                    SettingItem.Custom(
                        key = "lock_screen_yi_yan_config",
                        content = {
                            YiYanConfigFields(
                                apiAddress = state.apiAddress,
                                regex = state.regex,
                                isTestingApi = state.isTestingApi,
                                onApiAddressChanged = onApiAddressChanged,
                                onRegexChanged = onRegexChanged,
                                onTestApi = onTestApi
                            )
                        }
                    )
                )
            } else {
                add(
                    SettingItem.Action(
                        title = stringResource(R.string.system_ui_lock_screen_owner_info_import_title),
                        summary = stringResource(R.string.system_ui_lock_screen_owner_info_import_summary),
                        onClick = onImportOwnerInfoFile,
                        enabled = !state.isImportingOwnerInfo,
                        trailingContent = {
                            Icon(
                                imageVector = ZToolIcons.ArrowForward,
                                contentDescription = null,
                                tint = LocalZToolColorScheme.current.onSurfaceVariant
                            )
                        },
                        key = "lock_screen_owner_info_import"
                    )
                )
            }
            add(
                SettingItem.Switch(
                    title = stringResource(R.string.system_ui_lock_screen_override_device_owner_title),
                    summary = stringResource(R.string.system_ui_lock_screen_override_device_owner_summary),
                    checked = state.overrideDeviceOwnerInfo,
                    onCheckedChange = onOverrideDeviceOwnerInfoChanged,
                    key = "lock_screen_override_device_owner"
                )
            )
        }
        add(
            SettingItem.Switch(
                title = stringResource(R.string.system_ui_lock_screen_clock_color_title),
                summary = stringResource(R.string.system_ui_lock_screen_clock_color_summary),
                checked = state.clockColorCustom,
                onCheckedChange = onClockColorCustomChanged,
                maxSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM,
                unsupportedHint = stringResource(R.string.system_ui_lock_screen_clock_color_native_summary),
                key = "lock_screen_clock_color"
            )
        )
        if (state.clockColorCustom &&
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.VANILLA_ICE_CREAM
        ) {
            add(
                SettingItem.Custom(
                    key = "lock_screen_clock_color_picker",
                    content = {
                        ZToolArgbColorTextFieldRow(
                            label = stringResource(R.string.system_ui_lock_screen_clock_color_picker_label),
                            value = state.clockColorText,
                            onValueChange = onClockColorTextChanged,
                            defaultText = "FFFFFFFF",
                            summary = "#%08X".format(state.clockColor),
                            errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                            onEditingFinished = onClockColorEditingFinished
                        )
                    }
                )
            )
        }
    }

    val aodItems = buildList {
        add(
            SettingItem.Switch(
                title = stringResource(R.string.system_ui_lock_screen_aod_native_enable_title),
                checked = state.nativeAod,
                onCheckedChange = onNativeAodChanged,
                key = "lock_screen_aod_native"
            )
        )
        add(
            SettingItem.Switch(
                title = stringResource(R.string.system_ui_lock_screen_aod_lenovo_enable_title),
                checked = state.lenovoAod,
                onCheckedChange = onLenovoAodChanged,
                key = "lock_screen_aod_lenovo"
            )
        )
        if (state.lenovoAod) {
            add(
                SettingItem.Action(
                    title = stringResource(R.string.system_ui_lock_screen_aod_lenovo_activity_title),
                    summary = stringResource(R.string.system_ui_lock_screen_aod_lenovo_activity_summary),
                    onClick = onOpenLenovoAodSettings,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    },
                    key = "lock_screen_aod_lenovo_activity"
                )
            )
        }
    }

    val chargeWattsItems = buildList {
        add(
            SettingItem.Custom(
                content = {
                    ChargeWattsSettingsContent(
                        state = state,
                        onChargeWattsOptionChanged = onChargeWattsOptionChanged,
                    )
                },
                key = "lock_screen_charge_watts"
            )
        )

        val isActualWatts = state.chargeWattsOption == stringResource(R.string.system_ui_common_watt_option_actual)
        if (isActualWatts) {
            if (!state.customFormatEnabled) {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_lock_screen_realwatts_show_power),
                        checked = state.showPower,
                        onCheckedChange = onShowPowerChanged,
                        key = "lock_screen_realwatts_show_power"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_lock_screen_realwatts_show_voltage),
                        checked = state.showVoltage,
                        onCheckedChange = onShowVoltageChanged,
                        key = "lock_screen_realwatts_show_voltage"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_lock_screen_realwatts_show_current),
                        checked = state.showCurrent,
                        onCheckedChange = onShowCurrentChanged,
                        key = "lock_screen_realwatts_show_current"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_lock_screen_realwatts_show_indicator),
                        checked = state.showIndicator,
                        onCheckedChange = onShowIndicatorChanged,
                        key = "lock_screen_realwatts_show_indicator"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_lock_screen_realwatts_show_temperature),
                        summary = stringResource(R.string.system_ui_lock_screen_realwatts_show_temperature_summary),
                        checked = state.showTemperature,
                        onCheckedChange = onShowTemperatureChanged,
                        key = "lock_screen_realwatts_show_temperature"
                    )
                )
            }
            add(
                SettingItem.Switch(
                    title = stringResource(R.string.system_ui_lock_screen_realwatts_custom_format_enabled),
                    checked = state.customFormatEnabled,
                    onCheckedChange = onCustomFormatEnabledChanged,
                    key = "lock_screen_realwatts_custom_format"
                )
            )
            if (state.customFormatEnabled) {
                add(
                    SettingItem.Custom(
                        key = "lock_screen_realwatts_custom_format_input",
                        content = {
                            CustomFormatInput(
                                value = state.customFormat,
                                onValueChange = onCustomFormatChanged
                            )
                        }
                    )
                )
            }
        }
    }

    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_lock_screen_widgets_title),
            items = lockScreenWidgetsItems
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_lock_screen_aod_title),
            items = aodItems
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_lock_screen_charge_watts_title),
            items = chargeWattsItems
        )
    )
}

@Composable
private fun ChargeWattsSettingsContent(
    state: LockScreenSettingsUiState,
    onChargeWattsOptionChanged: (String) -> Unit,
) {
    ZToolPopupMenuSettingRow(
        title = stringResource(R.string.system_ui_lock_screen_charge_watts_enable_title),
        summary = stringResource(R.string.system_ui_lock_screen_charge_watts_summary),
        options = stringArrayResource(R.array.watt_options).toList(),
        value = state.chargeWattsOption,
        optionLabel = { it },
        onOptionSelected = onChargeWattsOptionChanged
    )
}

@Composable
private fun YiYanConfigFields(
    apiAddress: String,
    regex: String,
    isTestingApi: Boolean,
    onApiAddressChanged: (String) -> Unit,
    onRegexChanged: (String) -> Unit,
    onTestApi: () -> Unit
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    val testButtonText = if (isTestingApi) {
        stringResource(R.string.system_ui_lock_screen_testing_api_connection)
    } else {
        stringResource(R.string.system_ui_lock_screen_test)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = layoutSpec.rowHorizontalPadding, vertical = 8.dp)
    ) {
        if (layoutSpec.tier == Tier.Narrow) {
            ZToolTextInputRow(
                value = apiAddress,
                onValueChange = onApiAddressChanged,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.system_ui_lock_screen_api_address_hint),
                singleLine = true,
                horizontalPadding = 0.dp
            )
            ZToolTextInputRow(
                value = regex,
                onValueChange = onRegexChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                label = stringResource(R.string.system_ui_lock_screen_regex_label),
                singleLine = true,
                horizontalPadding = 0.dp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                ZToolButton(
                    onClick = onTestApi,
                    enabled = !isTestingApi
                ) {
                    Text(testButtonText)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZToolTextInputRow(
                    value = apiAddress,
                    onValueChange = onApiAddressChanged,
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.system_ui_lock_screen_api_address_hint),
                    singleLine = true,
                    horizontalPadding = 0.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                ZToolButton(
                    onClick = onTestApi,
                    enabled = !isTestingApi
                ) {
                    Text(testButtonText)
                }
            }
            ZToolTextInputRow(
                value = regex,
                onValueChange = onRegexChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                label = stringResource(R.string.system_ui_lock_screen_regex_label),
                singleLine = true,
                horizontalPadding = 0.dp
            )
        }
    }
}

@Composable
private fun CustomFormatInput(
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding, vertical = 8.dp)
    ) {
        ZToolTextInputRow(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.system_ui_lock_screen_realwatts_custom_format_label),
            singleLine = false,
            horizontalPadding = 0.dp
        )
        Text(
            text = stringResource(R.string.system_ui_lock_screen_realwatts_custom_format_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun RootPermissionDialog(
    onConfirm: () -> Unit,
    onDoNotShowAgain: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onConfirm,
        title = { Text(stringResource(R.string.system_ui_common_tooltip_content_description)) },
        text = { Text(stringResource(R.string.system_ui_lock_screen_root_permission_required_message)) },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = stringResource(R.string.common_confirm))
        },
        dismissButton = {
            ZToolTextButton(onClick = onDoNotShowAgain, text = stringResource(R.string.common_do_not_show_again), isPrimary = false)
        }
    )
}

@Composable
private fun ApiTestResultDialog(
    result: ApiTestResult,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(result.title) },
        text = { Text(result.message) },
        confirmButton = {
            ZToolTextButton(onClick = onDismiss, text = stringResource(R.string.common_confirm))
        }
    )
}

@Composable
private fun OwnerInfoOverwriteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.system_ui_lock_screen_owner_info_overwrite_title)) },
        text = { Text(stringResource(R.string.system_ui_lock_screen_owner_info_overwrite_message)) },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = stringResource(R.string.common_confirm))
        },
        dismissButton = {
            ZToolTextButton(onClick = onDismiss, text = stringResource(R.string.common_cancel), isPrimary = false)
        }
    )
}

@Composable
private fun RestartScopeDialog(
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
