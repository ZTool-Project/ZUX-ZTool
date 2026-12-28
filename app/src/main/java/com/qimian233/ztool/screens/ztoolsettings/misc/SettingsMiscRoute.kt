package com.qimian233.ztool.screens.ztoolsettings.misc

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qimian233.ztool.MainActivity
import com.qimian233.ztool.R
import com.qimian233.ztool.data.misc.FirmwareResult
import com.qimian233.ztool.data.misc.OtaRemoteChangelog
import com.qimian233.ztool.data.misc.PcFlashFirmwareRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolCircularProgressIndicator
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolOutlinedTextField
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTextInputRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.viewmodel.MiscSettingsUiState
import com.qimian233.ztool.viewmodel.MiscSettingsViewModel
import com.qimian233.ztool.viewmodel.OtaChangelogRecoveryUiState
import com.qimian233.ztool.viewmodel.PcFlashFirmwareUiState
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.actionItem
import com.qimian233.ztool.ui.components.customItem

/** Searchable setting rows for this screen. */
internal object SettingsMiscCatalog : ScreenCatalog(
    route = HiddenRoute.SETTINGS_MISC,
    groupTitleRes = R.string.page_settings_misc_title
) {
    val DELETE_OTA_PACKAGE = row(
        id = "misc_delete_ota_package",
        titleRes = R.string.page_settings_advanced_delete_ota_package_title,
        summaryRes = R.string.page_settings_advanced_delete_ota_package_summary
    )
    val FIX_NIGHT_MODE_OVERRIDE = prefRow(
        pref = PreferenceKeys.FIX_NIGHT_MODE_OVERRIDE,
        titleRes = R.string.system_framework_fix_night_mode_title,
        summaryRes = R.string.system_framework_fix_night_mode_summary
    )
    val ENGINEERING_CODES = row(
        id = "misc_engineering_codes",
        titleRes = R.string.engineering_codes_title,
        summaryRes = R.string.engineering_codes_summary
    )
    val OPEN_REDUCE_BRIGHT_COLORS = row(
        id = "misc_open_reduce_bright_colors",
        titleRes = R.string.page_settings_misc_open_reduce_bright_colors_title,
        summaryRes = R.string.page_settings_misc_open_reduce_bright_colors_summary
    )
    val OPEN_APP_BATTERY_USAGE = row(
        id = "misc_open_app_battery_usage",
        titleRes = R.string.page_settings_misc_open_app_battery_usage_title,
        summaryRes = R.string.page_settings_misc_open_app_battery_usage_summary
    )
    val API_VERSION = row(
        id = "misc_api_version",
        titleRes = R.string.page_settings_advanced_api_version
    )
    val PC_FLASH_FIRMWARE_FETCH = row(
        id = "misc_pc_flash_firmware_fetch",
        titleRes = R.string.system_update_pc_flash_firmware_fetch_title,
        summaryRes = R.string.system_update_pc_flash_firmware_fetch_summary
    )
    val OTA_CHANGELOG_ONLINE_FETCH = row(
        id = "misc_ota_changelog_online_fetch",
        titleRes = R.string.page_settings_misc_ota_changelog_online_fetch_title,
        summaryRes = R.string.page_settings_misc_ota_changelog_online_fetch_summary
    )
    val OTA_CHANGELOG_MANUAL_IMPORT = row(
        id = "misc_ota_changelog_manual_import",
        titleRes = R.string.page_settings_misc_ota_changelog_manual_import_title,
        summaryRes = R.string.page_settings_misc_ota_changelog_manual_import_summary
    )
}

private const val SETTINGS_PACKAGE = "com.android.settings"

@Composable
fun SettingsMiscRoute(
    onBack: () -> Unit,
    onOpenEngineeringCodes: () -> Unit = {},
    targetId: String? = null
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as MainActivity
    val viewModel = remember {
        ViewModelProvider(
            activity,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MiscSettingsViewModel(
                    context = context.applicationContext,
                    firmwareRepository = PcFlashFirmwareRepository(context.applicationContext)
                ) as T
                }
            }
        )[MiscSettingsViewModel::class.java]
    }
    val uiState by viewModel.uiState.collectAsState()
    val firmwareUiState by viewModel.firmwareUiState.collectAsState()
    val otaChangelogUiState by viewModel.otaChangelogUiState.collectAsState()

    val snDefaultHint = stringResource(R.string.system_update_sn_default_hint)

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

    val deleteOtaPackageStartingString = stringResource(R.string.page_settings_advanced_delete_ota_package_in_progress)

    if (uiState.showDeleteOtaPackageDialog) {
        DeleteOtaPackageConfirmDialog(
            onConfirm = {
                viewModel.performDeleteOtaPackage()
                Toast.makeText(context, deleteOtaPackageStartingString, Toast.LENGTH_SHORT).show()
            },
            onDismiss = viewModel::dismissDeleteOtaPackageDialog
        )
    }

    LaunchedEffect(uiState.deleteOtaPackageStatus) {
        uiState.deleteOtaPackageStatus?.let { status ->
            val message = when (status) {
                "SUCCEEDED" -> resources.getString(R.string.page_settings_advanced_delete_ota_package_result_success)
                "NOT_EXIST" -> resources.getString(R.string.page_settings_advanced_delete_ota_package_result_not_exist)
                else -> resources.getString(
                    R.string.page_settings_advanced_delete_ota_package_result_failed,
                    uiState.deleteOtaPackageMessage ?: ""
                )
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.consumeDeleteOtaPackageResult()
        }
    }

    LaunchedEffect(otaChangelogUiState.toastMessage) {
        otaChangelogUiState.toastMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.consumeOtaChangelogToast()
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
        SettingsMiscScreen(
            state = uiState,
            firmwareState = firmwareUiState,
            otaChangelogState = otaChangelogUiState,
            onBack = onBack,
            onDeleteOtaPackageClick = { viewModel.showDeleteOtaPackageConfirmDialog() },
            onFixNightModeOverride = viewModel::fixNightModeOverride,
            onOpenEngineeringCodes = onOpenEngineeringCodes,
            onFirmwareSnChanged = viewModel::setFirmwareSnInput,
            onFetchFirmware = { viewModel.fetchFirmware(snDefaultHint) },
            onOldVersionChanged = viewModel::setOldVersionInput,
            onQueryOnlineChangelog = viewModel::queryOnlineChangelog,
            onOpenManualImport = viewModel::openManualImportDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    firmwareUiState.errorDialogMessage?.let { message ->
        ZToolDialog(
            onDismissRequest = viewModel::dismissFirmwareErrorDialog,
            title = { Text(stringResource(R.string.common_error_title)) },
            text = { Text(message) },
            confirmButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissFirmwareErrorDialog,
                    text = stringResource(R.string.common_confirm)
                )
            }
        )
    }

    otaChangelogUiState.errorDialogMessage?.let { message ->
        ZToolDialog(
            onDismissRequest = viewModel::dismissOtaChangelogErrorDialog,
            title = { Text(stringResource(R.string.common_error_title)) },
            text = { Text(message) },
            confirmButton = {
                ZToolTextButton(
                    onClick = viewModel::dismissOtaChangelogErrorDialog,
                    text = stringResource(R.string.common_confirm)
                )
            }
        )
    }

    if (otaChangelogUiState.showManualImportDialog) {
        ManualChangelogImportDialog(
            versionInput = otaChangelogUiState.manualVersionInput,
            contentInput = otaChangelogUiState.manualContentInput,
            isImporting = otaChangelogUiState.isImporting,
            onVersionChanged = viewModel::setManualVersionInput,
            onContentChanged = viewModel::setManualContentInput,
            onConfirm = viewModel::confirmManualImport,
            onDismiss = viewModel::dismissManualImportDialog
        )
    }

    otaChangelogUiState.pendingOnlineConfirm?.let { remoteChangelog ->
        OnlineChangelogConfirmDialog(
            changelog = remoteChangelog,
            isImporting = otaChangelogUiState.isImporting,
            isChainQuerying = otaChangelogUiState.isChainQuerying,
            onCopyVersion = { version ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("OTA Version", version))
                Toast.makeText(
                    context,
                    R.string.page_settings_misc_ota_changelog_version_copied_message,
                    Toast.LENGTH_SHORT
                ).show()
            },
            onCopyChangelog = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("OTA Changelog", text))
                Toast.makeText(
                    context,
                    R.string.page_settings_misc_ota_changelog_copied_message,
                    Toast.LENGTH_SHORT
                ).show()
            },
            onChainQuery = viewModel::chainQueryFromIntermediate,
            onConfirmImport = viewModel::confirmOnlineImport,
            onDismiss = viewModel::dismissOnlineConfirmDialog
        )
    }
}

@Composable
private fun SettingsMiscScreen(
    state: MiscSettingsUiState,
    firmwareState: PcFlashFirmwareUiState,
    otaChangelogState: OtaChangelogRecoveryUiState,
    onBack: () -> Unit,
    onDeleteOtaPackageClick: () -> Unit,
    onFixNightModeOverride: () -> Unit,
    onOpenEngineeringCodes: () -> Unit,
    onFirmwareSnChanged: (String) -> Unit,
    onFetchFirmware: () -> Unit,
    onOldVersionChanged: (String) -> Unit,
    onQueryOnlineChangelog: () -> Unit,
    onOpenManualImport: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = stringResource(R.string.page_settings_misc_title),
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
                    sections = miscSettingsSections(
                        state = state,
                        firmwareState = firmwareState,
                        otaChangelogState = otaChangelogState,
                        onDeleteOtaPackageClick = onDeleteOtaPackageClick,
                        onFixNightModeOverride = onFixNightModeOverride,
                        onOpenEngineeringCodes = onOpenEngineeringCodes,
                        onFirmwareSnChanged = onFirmwareSnChanged,
                        onFetchFirmware = onFetchFirmware,
                        onOldVersionChanged = onOldVersionChanged,
                        onQueryOnlineChangelog = onQueryOnlineChangelog,
                        onOpenManualImport = onOpenManualImport
                    ),
                    bottomPadding = 32.dp
                )
            }
        }
    }
}

@Composable
private fun miscSettingsSections(
    state: MiscSettingsUiState,
    firmwareState: PcFlashFirmwareUiState,
    otaChangelogState: OtaChangelogRecoveryUiState,
    onDeleteOtaPackageClick: () -> Unit,
    onFixNightModeOverride: () -> Unit,
    onOpenEngineeringCodes: () -> Unit,
    onFirmwareSnChanged: (String) -> Unit,
    onFetchFirmware: () -> Unit,
    onOldVersionChanged: (String) -> Unit,
    onQueryOnlineChangelog: () -> Unit,
    onOpenManualImport: () -> Unit
): List<SettingSection> {
    val context = LocalContext.current
    val deleteOtaPackageInProgressString = stringResource(R.string.page_settings_advanced_delete_ota_package_in_progress)
    val deleteOtaPackageDefaultSummary = stringResource(R.string.page_settings_advanced_delete_ota_package_summary)
    return listOf(
        SettingSection(
            items = listOf(
                SettingsMiscCatalog.DELETE_OTA_PACKAGE.actionItem(
                    summary = if (state.deleteOtaPackageInProgress) {
                        deleteOtaPackageInProgressString
                    } else {
                        deleteOtaPackageDefaultSummary
                    },
                    onClick = onDeleteOtaPackageClick,
                    enabled = !state.deleteOtaPackageInProgress,
                    icon = if (state.deleteOtaPackageInProgress) null else ZToolIcons.DeleteForever,
                    trailingContent = if (state.deleteOtaPackageInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsMiscCatalog.FIX_NIGHT_MODE_OVERRIDE.actionItem(
                    onClick = onFixNightModeOverride,
                    enabled = !state.fixNightModeOverrideInProgress,
                    icon = if (state.fixNightModeOverrideInProgress) null else ZToolIcons.Brightness4,
                    trailingContent = if (state.fixNightModeOverrideInProgress) {
                        {
                            ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else null
                ),
                SettingsMiscCatalog.ENGINEERING_CODES.actionItem(
                    onClick = onOpenEngineeringCodes,
                    icon = ZToolIcons.BuildCircle
                ),
                SettingsMiscCatalog.OPEN_REDUCE_BRIGHT_COLORS.actionItem(
                    onClick = {
                        openSettingsActivity(
                            context,
                            "com.android.settings.Settings\$ReduceBrightColorsSettingsActivity"
                        )
                    },
                    icon = ZToolIcons.DarkMode
                ),
                SettingsMiscCatalog.OPEN_APP_BATTERY_USAGE.actionItem(
                    onClick = {
                        openSettingsActivity(
                            context,
                            "com.android.settings.Settings\$AppBatteryUsageActivity"
                        )
                    },
                    icon = ZToolIcons.BatterySaver
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.system_update_pc_flash_firmware_fetch_title),
            items = listOf(
                SettingsMiscCatalog.PC_FLASH_FIRMWARE_FETCH.customItem(
                    content = {
                        FirmwareContent(
                            sn = firmwareState.snInput,
                            currentSn = firmwareState.currentSn,
                            isFetching = firmwareState.isFetching,
                            result = firmwareState.firmwareResult,
                            onSnChanged = onFirmwareSnChanged,
                            onFetch = onFetchFirmware
                        )
                    }
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.page_settings_misc_ota_changelog_recovery_title),
            items = listOf(
                SettingsMiscCatalog.OTA_CHANGELOG_ONLINE_FETCH.customItem(
                    content = {
                        OtaChangelogOnlineFetchContent(
                            state = otaChangelogState,
                            onOldVersionChanged = onOldVersionChanged,
                            onQuery = onQueryOnlineChangelog
                        )
                    }
                ),
                SettingsMiscCatalog.OTA_CHANGELOG_MANUAL_IMPORT.actionItem(
                    onClick = onOpenManualImport,
                    icon = ZToolIcons.Article
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.page_settings_advanced_info_title),
            items = listOf(
                SettingsMiscCatalog.API_VERSION.actionItem(
                    summary = "${state.apiVersion}",
                    onClick = {},
                    enabled = false,
                    icon = ZToolIcons.Build
                )
            )
        )
    )
}

/** Opens a Settings sub-page and displays launch failures. */
internal fun openSettingsActivity(context: Context, activityClassName: String) {
    try {
        context.startActivity(Intent().apply {
            setClassName(SETTINGS_PACKAGE, activityClassName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(
            context,
            context.getString(R.string.common_open_settings_page_failed, e.message ?: ""),
            Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
private fun DeleteOtaPackageConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_advanced_delete_ota_package_confirm_title)) },
        text = {
            Text(stringResource(R.string.page_settings_advanced_delete_ota_package_confirm_message))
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
private fun FirmwareContent(
    sn: String,
    currentSn: String,
    isFetching: Boolean,
    result: FirmwareResult?,
    onSnChanged: (String) -> Unit,
    onFetch: () -> Unit
) {
    val context = LocalContext.current
    val clipboardLabel = stringResource(R.string.system_update_ota_info_clipboard_label)

    fun copyToClipboard(text: String, toastRes: Int) {
        val clipboard =
            context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(clipboardLabel, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }

    val rowHorizontalPadding = LocalZToolLayoutSpec.current.rowHorizontalPadding
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = rowHorizontalPadding, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.system_update_pc_flash_firmware_fetch_summary),
                style = MaterialTheme.typography.titleMedium,
                color = LocalZToolColorScheme.current.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZToolTextInputRow(
                    value = sn,
                    onValueChange = onSnChanged,
                    modifier = Modifier.weight(1f),
                    label = if (currentSn.isNotEmpty() && currentSn != stringResource(R.string.system_update_loading_ellipsis)) {
                        stringResource(R.string.system_update_sn_current_machine_hint, currentSn)
                    } else {
                        stringResource(R.string.system_update_sn_default_hint)
                    },
                    singleLine = true,
                    horizontalPadding = 0.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                ZToolButton(
                    onClick = onFetch,
                    enabled = !isFetching,
                ) {
                    Text(
                        if (isFetching) stringResource(R.string.system_update_fetching_firmware_info)
                        else stringResource(R.string.common_confirm)
                    )
                }
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(modifier = Modifier.padding(horizontal = rowHorizontalPadding))
                Spacer(modifier = Modifier.height(16.dp))
                ResultText(
                    title = stringResource(R.string.system_update_pc_flash_firmware_fetch_result),
                    body = buildString {
                        append(stringResource(R.string.system_update_firmware_download_link))
                            .append(result.downloadUrl)
                            .append("\n")
                        append(stringResource(R.string.system_update_firmware_extract_password))
                            .append(result.password)
                            .append("\n")
                        append(stringResource(R.string.system_update_firmware_platform_and_method))
                            .append(result.platform)
                            .append(stringResource(R.string.system_update_firmware_platform_suffix))
                            .append(result.method)
                            .append("\n")
                        append(stringResource(R.string.system_update_firmware_first_upload_time))
                            .append(result.firstUploadTime)
                            .append("\n")
                        append(stringResource(R.string.system_update_firmware_last_update_time))
                            .append(result.lastUpdateTime)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (LocalZToolThemeSpec.current.style == FrontendStyle.Material3Expressive) {
                    Row {
                        Spacer(modifier = Modifier.weight(1f))
                        ZToolTextButton(
                            onClick = {
                                copyToClipboard(result.password, R.string.system_update_password_copied)
                            },
                            text = stringResource(R.string.system_update_copy_password),
                            isPrimary = false,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        ZToolTextButton(
                            onClick = {
                                copyToClipboard(result.downloadUrl, R.string.system_update_download_link_copied)
                            },
                            text = stringResource(R.string.system_update_copy_download_link),
                        )
                    }
                } else {
                    Column {
                        ZToolTextButton(
                            onClick = {
                                copyToClipboard(result.password, R.string.system_update_password_copied)
                            },
                            text = stringResource(R.string.system_update_copy_password),
                            isPrimary = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ZToolTextButton(
                            onClick = {
                                copyToClipboard(result.downloadUrl, R.string.system_update_download_link_copied)
                            },
                            text = stringResource(R.string.system_update_copy_download_link),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultText(
    title: String,
    body: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = LocalZToolColorScheme.current.onSurfaceVariant
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalZToolColorScheme.current.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun OtaChangelogOnlineFetchContent(
    state: OtaChangelogRecoveryUiState,
    onOldVersionChanged: (String) -> Unit,
    onQuery: () -> Unit
) {
    val unknownText = stringResource(R.string.common_unknown)
    val deviceContext = state.deviceContext
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.page_settings_misc_ota_changelog_online_fetch_summary),
            style = MaterialTheme.typography.titleMedium,
            color = LocalZToolColorScheme.current.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(
                R.string.page_settings_misc_ota_changelog_device_info_label,
                deviceContext?.currentVersion?.ifEmpty { unknownText } ?: unknownText,
                deviceContext?.gsn?.ifEmpty { unknownText } ?: unknownText
            ),
            style = MaterialTheme.typography.bodySmall,
            color = LocalZToolColorScheme.current.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZToolTextInputRow(
                value = state.oldVersionInput,
                onValueChange = onOldVersionChanged,
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.page_settings_misc_ota_changelog_online_fetch_hint),
                singleLine = true,
                enabled = !state.isQuerying && !state.isChainQuerying && !state.isImporting,
                horizontalPadding = 0.dp
            )
            Spacer(modifier = Modifier.width(16.dp))
            ZToolButton(
                onClick = onQuery,
                enabled = !state.isQuerying && !state.isChainQuerying && !state.isImporting
            ) {
                Text(
                    if (state.isQuerying) {
                        stringResource(R.string.page_settings_misc_ota_changelog_online_fetch_loading_label)
                    } else {
                        stringResource(R.string.page_settings_misc_ota_changelog_online_fetch_button)
                    }
                )
            }
        }
    }
}

@Composable
private fun ManualChangelogImportDialog(
    versionInput: String,
    contentInput: String,
    isImporting: Boolean,
    onVersionChanged: (String) -> Unit,
    onContentChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_settings_misc_ota_changelog_manual_import_dialog_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ZToolOutlinedTextField(
                    value = versionInput,
                    onValueChange = onVersionChanged,
                    label = stringResource(R.string.page_settings_misc_ota_changelog_manual_import_version_hint),
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                ZToolOutlinedTextField(
                    value = contentInput,
                    onValueChange = onContentChanged,
                    label = stringResource(R.string.page_settings_misc_ota_changelog_manual_import_content_hint),
                    singleLine = false,
                    enabled = !isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 240.dp)
                )
            }
        },
        confirmButton = {
            ZToolTextButton(
                onClick = onConfirm,
                enabled = contentInput.isNotBlank() && !isImporting,
                text = if (isImporting) {
                    stringResource(R.string.page_settings_misc_ota_changelog_importing_label)
                } else {
                    stringResource(R.string.page_settings_misc_ota_changelog_manual_import_button)
                }
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                enabled = !isImporting,
                text = stringResource(R.string.common_cancel),
                isPrimary = false
            )
        }
    )
}

@Composable
private fun OnlineChangelogConfirmDialog(
    changelog: OtaRemoteChangelog,
    isImporting: Boolean,
    isChainQuerying: Boolean,
    onCopyVersion: (String) -> Unit,
    onCopyChangelog: (String) -> Unit,
    onChainQuery: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val unknownText = stringResource(R.string.common_unknown)
    val formatLabel = if (changelog.pictureUrl.isNotEmpty()) {
        stringResource(R.string.page_settings_misc_ota_changelog_type_rich_label)
    } else {
        stringResource(R.string.page_settings_misc_ota_changelog_type_text_label)
    }
    val scrollState = rememberScrollState()

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (changelog.matchesCurrentVersion) {
                        R.string.page_settings_misc_ota_changelog_confirm_title
                    } else {
                        R.string.page_settings_misc_ota_changelog_mismatch_title
                    }
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(scrollState)
            ) {
                if (!changelog.matchesCurrentVersion) {
                    Surface(
                        color = LocalZToolColorScheme.current.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = ZToolIcons.Warning,
                                contentDescription = null,
                                tint = LocalZToolColorScheme.current.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.page_settings_misc_ota_changelog_mismatch_warning_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalZToolColorScheme.current.onErrorContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text(
                    text = stringResource(
                        R.string.page_settings_misc_ota_changelog_version_detail_label,
                        changelog.queriedFromVersion.ifEmpty { unknownText },
                        changelog.updateToVersion.ifEmpty { unknownText },
                        changelog.currentDeviceVersion.ifEmpty { unknownText },
                        formatLabel
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalZToolColorScheme.current.onSurfaceVariant
                )

                val showMismatchActions = !changelog.matchesCurrentVersion && changelog.updateToVersion.isNotEmpty()
                val showCopyChangelogAction = changelog.changelog.isNotBlank()

                if (showMismatchActions) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ZToolButton(
                        onClick = { onCopyVersion(changelog.updateToVersion) },
                        isPrimary = false,
                        enabled = !isImporting && !isChainQuerying,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.page_settings_misc_ota_changelog_copy_version_button))
                    }
                }

                if (showCopyChangelogAction) {
                    Spacer(modifier = Modifier.height(if (showMismatchActions) 8.dp else 12.dp))
                    ZToolButton(
                        onClick = { onCopyChangelog(changelog.changelog) },
                        isPrimary = false,
                        enabled = !isImporting && !isChainQuerying,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.page_settings_misc_ota_changelog_copy_changelog_button))
                    }
                }

                if (showMismatchActions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ZToolButton(
                        onClick = onChainQuery,
                        isPrimary = true,
                        enabled = !isImporting && !isChainQuerying,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isChainQuerying) {
                                stringResource(R.string.page_settings_misc_ota_changelog_chain_querying_label)
                            } else {
                                stringResource(R.string.page_settings_misc_ota_changelog_chain_query_button)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.page_settings_misc_ota_changelog_preview_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LocalZToolColorScheme.current.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = changelog.changelog,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalZToolColorScheme.current.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                onClick = onConfirmImport,
                enabled = !isImporting && !isChainQuerying && changelog.changelog.isNotBlank(),
                text = when {
                    isImporting -> stringResource(R.string.page_settings_misc_ota_changelog_importing_label)
                    changelog.matchesCurrentVersion -> stringResource(R.string.page_settings_misc_ota_changelog_confirm_button)
                    else -> stringResource(R.string.page_settings_misc_ota_changelog_mismatch_force_import_button)
                }
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                enabled = !isImporting && !isChainQuerying,
                text = stringResource(R.string.common_cancel),
                isPrimary = false
            )
        }
    )
}
