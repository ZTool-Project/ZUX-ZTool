package com.qimian233.ztool.screens.zuisetting

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.qimian233.ztool.data.settings.AboutDeviceRomFormatter
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoRepository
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
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.AboutDeviceInfoUiState
import com.qimian233.ztool.viewmodel.AboutDeviceInfoViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding

/** Dedicated secondary route for customizing ZUI Settings' "About device" page. */
@Composable
fun AboutDeviceInfoRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("AboutDeviceInfoRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            AboutDeviceInfoViewModelFactory(
                CustomizeAboutDeviceInfoRepository(context.applicationContext)
            )
        )[AboutDeviceInfoViewModel::class.java]
    }
    val imageSavedText = stringResource(R.string.settings_about_device_info_image_saved)
    val imageSaveFailedText = stringResource(R.string.settings_about_device_info_image_save_failed)
    val deviceNameMessageText = stringResource(R.string.settings_about_device_info_device_name_message)
    var isDeviceNameEnabled by rememberSaveable { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<AboutDeviceInfoDialog?>(null) }
    var pendingHeaderImageUri by remember { mutableStateOf<Uri?>(null) }
    val imageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingHeaderImageUri = uri
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val restartScopes = remember { listOf(ScopeKeys.SETTINGS) }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        AboutDeviceInfoScreen(
            title = title,
            state = uiState,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry,
            deviceNameEnabled = isDeviceNameEnabled,
            onDeviceNameClick = {
                if (isDeviceNameEnabled) {
                    isDeviceNameEnabled = false
                    Toast.makeText(context, deviceNameMessageText, Toast.LENGTH_SHORT).show()
                }
            },
            onBack = onBack,
            onOpenDialog = { dialog ->
                if (dialog == AboutDeviceInfoDialog.HEADER) {
                    pendingHeaderImageUri = null
                }
                activeDialog = dialog
            },
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) }
        )
    }

    val aboutState = uiState.aboutDeviceInfoState
    when (activeDialog) {
        AboutDeviceInfoDialog.HEADER -> {
            AboutDeviceInfoHeaderEditDialog(
                state = aboutState,
                pendingImageUri = pendingHeaderImageUri,
                onPickImage = { imageLauncher.launch(arrayOf("image/*")) },
                onDismiss = {
                    pendingHeaderImageUri = null
                    activeDialog = null
                },
                onConfirm = { enabled, autoFrame, extractFrame, fitMode ->
                    val imageUri = pendingHeaderImageUri
                    viewModel.commitHeaderSettings(
                        enabled = enabled,
                        autoFrameEnabled = autoFrame,
                        extractDeviceFrameEnabled = extractFrame,
                        frameFitMode = fitMode,
                        pendingImageUri = imageUri,
                        onImageSaveResult = { saved ->
                            Toast.makeText(
                                context,
                                if (saved) imageSavedText else imageSaveFailedText,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                    pendingHeaderImageUri = null
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.MODEL -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_model_title),
                inputLabel = stringResource(R.string.settings_about_device_info_model_label),
                initialEnabled = aboutState.modelEnabled,
                initialValue = aboutState.model,
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.modelEnabled) viewModel.setModelEnabled(enabled)
                    if (value != aboutState.model) viewModel.setModel(value)
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.CPU -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_cpu_title),
                inputLabel = stringResource(R.string.settings_about_device_info_cpu_label),
                initialEnabled = aboutState.cpuEnabled,
                initialValue = aboutState.cpu,
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.cpuEnabled) viewModel.setCpuEnabled(enabled)
                    if (value != aboutState.cpu) viewModel.setCpu(value)
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.RAM -> {
            AboutDeviceInfoRamEditDialog(
                state = aboutState,
                realInfo = uiState.aboutDeviceRealInfo,
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, ram, expansionI18n, expansionAuto, expansion ->
                    if (enabled != aboutState.ramEnabled) viewModel.setRamEnabled(enabled)
                    if (ram != aboutState.ram) viewModel.setRam(ram)
                    if (expansionI18n != aboutState.ramExpansionI18nEnabled) {
                        viewModel.setRamExpansionI18nEnabled(expansionI18n)
                    }
                    if (expansionAuto != aboutState.ramExpansionAutoEnabled) {
                        viewModel.setRamExpansionAutoEnabled(expansionAuto)
                    }
                    if (expansion != aboutState.ramExpansion) viewModel.setRamExpansion(expansion)
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.ROM -> {
            val availablePlaceholder = AboutDeviceRomFormatter.PLACEHOLDER_AVAILABLE_SPACE
            val availableI18nPlaceholder = AboutDeviceRomFormatter.PLACEHOLDER_AVAILABLE_SPACE_I18N
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_rom_title),
                inputLabel = stringResource(R.string.settings_about_device_info_rom_label),
                initialEnabled = aboutState.romEnabled,
                initialValue = aboutState.rom,
                variableSupport = AboutDeviceVariableSupport(
                    chips = listOf(
                        AboutDeviceVariableChip(
                            token = availablePlaceholder,
                            label = stringResource(
                                R.string.settings_about_device_info_rom_insert_variable_button,
                                availablePlaceholder
                            )
                        ),
                        AboutDeviceVariableChip(
                            token = availableI18nPlaceholder,
                            label = stringResource(
                                R.string.settings_about_device_info_rom_insert_variable_button,
                                availableI18nPlaceholder
                            )
                        )
                    ),
                    hintText = stringResource(
                        R.string.settings_about_device_info_rom_variable_hint,
                        availablePlaceholder,
                        availableI18nPlaceholder
                    ),
                    formatPreview = { template ->
                        AboutDeviceRomFormatter.format(
                            template = template,
                            availableSpace = uiState.aboutDeviceRealInfo.availableRomSpace,
                            availableSpaceI18n = uiState.aboutDeviceRealInfo.availableRomSpaceI18n
                        )
                    }
                ),
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.romEnabled) viewModel.setRomEnabled(enabled)
                    if (value != aboutState.rom) viewModel.setRom(value)
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.SOFTWARE -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_software_title),
                inputLabel = stringResource(R.string.settings_about_device_info_software_label),
                initialEnabled = aboutState.softwareEnabled,
                initialValue = aboutState.software,
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.softwareEnabled) viewModel.setSoftwareEnabled(enabled)
                    if (value != aboutState.software) viewModel.setSoftware(value)
                    activeDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.ANDROID_VERSION -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_android_version_title),
                inputLabel = stringResource(R.string.settings_about_device_info_android_version_label),
                initialEnabled = aboutState.androidVersionEnabled,
                initialValue = aboutState.androidVersion,
                onDismiss = { activeDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.androidVersionEnabled) {
                        viewModel.setAndroidVersionEnabled(enabled)
                    }
                    if (value != aboutState.androidVersion) {
                        viewModel.setAndroidVersion(value)
                    }
                    activeDialog = null
                }
            )
        }
        null -> Unit
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog
    )
}

private class AboutDeviceInfoViewModelFactory(
    private val repository: CustomizeAboutDeviceInfoRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AboutDeviceInfoViewModel::class.java)) {
            return AboutDeviceInfoViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun AboutDeviceInfoScreen(
    title: String,
    state: AboutDeviceInfoUiState,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
    deviceNameEnabled: Boolean,
    onDeviceNameClick: () -> Unit,
    onBack: () -> Unit,
    onOpenDialog: (AboutDeviceInfoDialog) -> Unit,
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
                Text(
                    text = stringResource(R.string.settings_about_device_info_tap_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                )
                ZToolSettingsList(
                    highlightRegistry = highlightRegistry,
                    sections = listOf(
                        SettingSection(
                            items = listOf(
                                SettingItem.Custom(
                                    key = "deco_about_device_info_preview_card",
                                    content = {
                                        AboutDeviceInfoCard(
                                            state = state.aboutDeviceInfoState,
                                            realInfo = state.aboutDeviceRealInfo,
                                            headerPreviewBitmap = state.headerPreview,
                                            deviceNameEnabled = deviceNameEnabled,
                                            onDeviceNameClick = onDeviceNameClick,
                                            onOpenDialog = onOpenDialog
                                        )
                                    }
                                )
                            )
                        )
                    )
                )
            }
        }
    }
}
