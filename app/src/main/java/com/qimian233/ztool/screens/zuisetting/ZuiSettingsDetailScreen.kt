package com.qimian233.ztool.screens.zuisetting

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.qimian233.ztool.data.settings.AboutDeviceRealInfo
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoRepository
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState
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

@Composable
fun SettingsDetailRoute(
    title: String,
    onBack: () -> Unit,
    onOpenFontManager: () -> Unit = {},
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("SettingsDetailRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            SettingsDetailViewModelFactory(
                SettingsDetailRepository(context.applicationContext),
                CustomizeAboutDeviceInfoRepository(context.applicationContext)
            )
        )[SettingsDetailViewModel::class.java]
    }
    val aboutDeviceInfoImageSavedText = stringResource(R.string.settings_about_device_info_image_saved)
    val aboutDeviceInfoImageSaveFailedText = stringResource(R.string.settings_about_device_info_image_save_failed)
    var activeAboutDialog by remember { mutableStateOf<AboutDeviceInfoDialog?>(null) }
    var pendingHeaderImageUri by remember { mutableStateOf<Uri?>(null) }
    val aboutDeviceInfoImageLauncher = rememberLauncherForActivityResult(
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
            onAllowNativePermissionControllerChanged = viewModel::setAllowNativePermissionController,
            onAllowDisableDolbyChanged = viewModel::setAllowDisableDolby,
            onAppDetailsChanged = viewModel::setAppDetails,
            onAppIconUnmaskChanged = viewModel::setAppIconUnmask,
            aboutDeviceInfoState = uiState.aboutDeviceInfoState,
            aboutDeviceRealInfo = uiState.aboutDeviceRealInfo,
            aboutDeviceInfoHeaderPreview = uiState.aboutDeviceInfoHeaderPreview,
            onAboutDeviceInfoEnabledChanged = viewModel::setAboutDeviceInfoEnabled,
            onOpenAboutDeviceInfoDialog = { dialog ->
                if (dialog == AboutDeviceInfoDialog.HEADER) {
                    pendingHeaderImageUri = null
                }
                activeAboutDialog = dialog
            },
            onAllowAddingLanguageChanged = viewModel::setAllowAddingLanguage,
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
        )
    }

    val aboutState = uiState.aboutDeviceInfoState
    when (activeAboutDialog) {
        AboutDeviceInfoDialog.HEADER -> {
            AboutDeviceInfoHeaderEditDialog(
                state = aboutState,
                pendingImageUri = pendingHeaderImageUri,
                onPickImage = { aboutDeviceInfoImageLauncher.launch(arrayOf("image/*")) },
                onDismiss = {
                    pendingHeaderImageUri = null
                    activeAboutDialog = null
                },
                onConfirm = { enabled, autoFrame, extractFrame, fitMode ->
                    val imageUri = pendingHeaderImageUri
                    viewModel.commitAboutDeviceInfoHeaderSettings(
                        enabled = enabled,
                        autoFrameEnabled = autoFrame,
                        extractDeviceFrameEnabled = extractFrame,
                        frameFitMode = fitMode,
                        pendingImageUri = imageUri,
                        onImageSaveResult = { saved ->
                            Toast.makeText(
                                context,
                                if (saved) aboutDeviceInfoImageSavedText else aboutDeviceInfoImageSaveFailedText,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                    pendingHeaderImageUri = null
                    activeAboutDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.MODEL -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_model_title),
                switchTitle = stringResource(R.string.settings_about_device_info_model_title),
                inputLabel = stringResource(R.string.settings_about_device_info_model_label),
                initialEnabled = aboutState.modelEnabled,
                initialValue = aboutState.model,
                onDismiss = { activeAboutDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.modelEnabled) viewModel.setAboutDeviceInfoModelEnabled(enabled)
                    if (value != aboutState.model) viewModel.setAboutDeviceInfoModel(value)
                    activeAboutDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.CPU -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_cpu_title),
                switchTitle = stringResource(R.string.settings_about_device_info_cpu_title),
                inputLabel = stringResource(R.string.settings_about_device_info_cpu_label),
                initialEnabled = aboutState.cpuEnabled,
                initialValue = aboutState.cpu,
                onDismiss = { activeAboutDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.cpuEnabled) viewModel.setAboutDeviceInfoCpuEnabled(enabled)
                    if (value != aboutState.cpu) viewModel.setAboutDeviceInfoCpu(value)
                    activeAboutDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.RAM -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_ram_title),
                switchTitle = stringResource(R.string.settings_about_device_info_ram_title),
                inputLabel = stringResource(R.string.settings_about_device_info_ram_label),
                initialEnabled = aboutState.ramEnabled,
                initialValue = aboutState.ram,
                onDismiss = { activeAboutDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.ramEnabled) viewModel.setAboutDeviceInfoRamEnabled(enabled)
                    if (value != aboutState.ram) viewModel.setAboutDeviceInfoRam(value)
                    activeAboutDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.ROM -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_rom_title),
                switchTitle = stringResource(R.string.settings_about_device_info_rom_title),
                inputLabel = stringResource(R.string.settings_about_device_info_rom_label),
                initialEnabled = aboutState.romEnabled,
                initialValue = aboutState.rom,
                onDismiss = { activeAboutDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.romEnabled) viewModel.setAboutDeviceInfoRomEnabled(enabled)
                    if (value != aboutState.rom) viewModel.setAboutDeviceInfoRom(value)
                    activeAboutDialog = null
                }
            )
        }
        AboutDeviceInfoDialog.SOFTWARE -> {
            AboutDeviceInfoTextEditDialog(
                title = stringResource(R.string.settings_about_device_info_software_title),
                switchTitle = stringResource(R.string.settings_about_device_info_software_title),
                inputLabel = stringResource(R.string.settings_about_device_info_software_label),
                initialEnabled = aboutState.softwareEnabled,
                initialValue = aboutState.software,
                onDismiss = { activeAboutDialog = null },
                onConfirm = { enabled, value ->
                    if (enabled != aboutState.softwareEnabled) viewModel.setAboutDeviceInfoSoftwareEnabled(enabled)
                    if (value != aboutState.software) viewModel.setAboutDeviceInfoSoftware(value)
                    activeAboutDialog = null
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

private class SettingsDetailViewModelFactory(
    private val repository: SettingsDetailRepository,
    private val aboutDeviceInfoRepository: CustomizeAboutDeviceInfoRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsDetailViewModel::class.java)) {
            return SettingsDetailViewModel(repository, aboutDeviceInfoRepository) as T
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
    onAllowNativePermissionControllerChanged: (Boolean) -> Unit,
    onAllowDisableDolbyChanged: (Boolean) -> Unit,
    onAppDetailsChanged: (Boolean) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    aboutDeviceInfoState: CustomizeAboutDeviceInfoState,
    aboutDeviceRealInfo: AboutDeviceRealInfo,
    aboutDeviceInfoHeaderPreview: Bitmap?,
    onAboutDeviceInfoEnabledChanged: (Boolean) -> Unit,
    onOpenAboutDeviceInfoDialog: (AboutDeviceInfoDialog) -> Unit,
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
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .padding(bottom = 88.dp)
            ) {
                ZToolSettingsList(
                    highlightRegistry = highlightRegistry,
                    sections = settingsDetailSections(
                        state = state,
                        onOpenFontManager = onOpenFontManager,
                        onAllowNativePermissionControllerChanged = onAllowNativePermissionControllerChanged,
                        onAllowDisableDolbyChanged = onAllowDisableDolbyChanged,
                        onAppDetailsChanged = onAppDetailsChanged,
                        onAppIconUnmaskChanged = onAppIconUnmaskChanged,
                        aboutDeviceInfoState = aboutDeviceInfoState,
                        aboutDeviceRealInfo = aboutDeviceRealInfo,
                        aboutDeviceInfoHeaderPreview = aboutDeviceInfoHeaderPreview,
                        onAboutDeviceInfoEnabledChanged = onAboutDeviceInfoEnabledChanged,
                        onOpenAboutDeviceInfoDialog = onOpenAboutDeviceInfoDialog,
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
    onAllowNativePermissionControllerChanged: (Boolean) -> Unit,
    onAllowDisableDolbyChanged: (Boolean) -> Unit,
    onAppDetailsChanged: (Boolean) -> Unit,
    onAppIconUnmaskChanged: (Boolean) -> Unit,
    aboutDeviceInfoState: CustomizeAboutDeviceInfoState,
    aboutDeviceRealInfo: AboutDeviceRealInfo,
    aboutDeviceInfoHeaderPreview: Bitmap?,
    onAboutDeviceInfoEnabledChanged: (Boolean) -> Unit,
    onOpenAboutDeviceInfoDialog: (AboutDeviceInfoDialog) -> Unit,
    onAllowAddingLanguageChanged: (Boolean) -> Unit,
): List<SettingSection> {
    return buildList {
        add(
            SettingSection(
                title = stringResource(R.string.settings_font_settings_title),
                items = listOf(
                    settingsDetailActionItem(
                        key = "settings_detail_font_manager",
                        title = stringResource(R.string.settings_font_manager_title),
                        summary = stringResource(R.string.settings_font_manager_summary),
                        onClick = onOpenFontManager
                    )
                )
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.settings_about_device_info_title),
                items = buildList {
                    add(
                        SettingItem.Switch(
                            key = "settings_detail_about_device_info_master",
                            title = stringResource(R.string.settings_about_device_info_master),
                            summary = stringResource(R.string.settings_about_device_info_master_summary),
                            checked = aboutDeviceInfoState.enabled,
                            onCheckedChange = onAboutDeviceInfoEnabledChanged
                        )
                    )
                    if (aboutDeviceInfoState.enabled) {
                        add(
                            SettingItem.Custom(
                                key = "deco_about_device_info_preview_card",
                                content = {
                                    AboutDeviceInfoCard(
                                        state = aboutDeviceInfoState,
                                        realInfo = aboutDeviceRealInfo,
                                        headerPreviewBitmap = aboutDeviceInfoHeaderPreview,
                                        onOpenDialog = onOpenAboutDeviceInfoDialog
                                    )
                                }
                            )
                        )
                    }
                }
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.settings_misc),
                items = listOf(
                    SettingItem.Switch(
                        key = "settings_detail_native_permission_controller",
                        title = stringResource(R.string.settings_native_permission_controller_enable_title),
                        summary = stringResource(R.string.settings_native_permission_controller_enable_summary),
                        checked = state.allowNativePermissionController,
                        onCheckedChange = onAllowNativePermissionControllerChanged
                    ),
                    SettingItem.Switch(
                        key = "settings_detail_allow_adding_language",
                        title = stringResource(R.string.settings_allow_adding_language),
                        checked = state.allowAddingLanguages,
                        onCheckedChange = onAllowAddingLanguageChanged
                    ),
                    SettingItem.Switch(
                        key = "settings_detail_allow_disable_dolby",
                        title = stringResource(R.string.settings_allow_disable_dolby),
                        summary = stringResource(R.string.settings_allow_disable_dolby_summary),
                        checked = state.allowDisableDolby,
                        onCheckedChange = onAllowDisableDolbyChanged
                    ),
                    SettingItem.Switch(
                        key = "settings_detail_app_details_completion",
                        title = stringResource(R.string.settings_app_details_completion),
                        summary = stringResource(R.string.settings_app_details_completion_summary),
                        checked = state.appDetail,
                        onCheckedChange = onAppDetailsChanged
                    ),
                    SettingItem.Switch(
                        key = "settings_detail_app_icon_unmask",
                        title = stringResource(R.string.settings_app_icon_unmask_title),
                        summary = stringResource(R.string.settings_app_icon_unmask_summary),
                        checked = state.appIconUnmask,
                        onCheckedChange = onAppIconUnmaskChanged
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
