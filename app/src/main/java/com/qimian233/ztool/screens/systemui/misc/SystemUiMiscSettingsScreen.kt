package com.qimian233.ztool.screens.systemui.misc

import android.os.Build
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
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsUiState
import com.qimian233.ztool.viewmodel.SystemUiMiscSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding

@Composable
fun SystemUiMiscSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("SystemUiMiscSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            SystemUiMiscSettingsViewModelFactory(
                SystemUiMiscSettingsRepository(context.applicationContext)
            )
        )[SystemUiMiscSettingsViewModel::class.java]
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
        SystemUiMiscSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onGuestModeChanged = viewModel::setGuestModeController,
            onBypassFaceAuthTimeoutChanged = viewModel::setBypassFaceAuthTimeout,
            onAospScrollCaptureChanged = viewModel::setAospScrollCapture,
            onShadeReboundFixChanged = viewModel::setShadeReboundFix,
            onScreenshotRemoveMinCropSizeChanged = viewModel::setScreenshotRemoveMinCropSize,
            onAospScreenRecordChanged = viewModel::setAospScreenRecord,
            onAospPowerMenuChanged = viewModel::setAospPowerMenu,
            onAospPowerMenuCompleteActionsChanged = viewModel::setAospPowerMenuCompleteActions,
            onZuiPhonePowerMenuChanged = viewModel::setZuiPhonePowerMenu,
            onZuiScreenRecordLiveChipChanged = viewModel::setZuiScreenRecordLiveChip,
            onZuiScreenRecordEnhanceChanged = viewModel::setZuiScreenRecordEnhance,
            onRestartScope = viewModel::showRestartDialog,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (uiState.showRestartDialog) {
        val restartFailString = stringResource(R.string.common_restart_fail)
        RestartScopeDialog(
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
}

private class SystemUiMiscSettingsViewModelFactory(
    private val repository: SystemUiMiscSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SystemUiMiscSettingsViewModel::class.java)) {
            return SystemUiMiscSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun SystemUiMiscSettingsScreen(
    title: String,
    state: SystemUiMiscSettingsUiState,
    onBack: () -> Unit,
    onGuestModeChanged: (Boolean) -> Unit,
    onBypassFaceAuthTimeoutChanged: (Boolean) -> Unit,
    onAospScrollCaptureChanged: (Boolean) -> Unit,
    onShadeReboundFixChanged: (Boolean) -> Unit,
    onScreenshotRemoveMinCropSizeChanged: (Boolean) -> Unit,
    onAospScreenRecordChanged: (Boolean) -> Unit,
    onAospPowerMenuChanged: (Boolean) -> Unit,
    onAospPowerMenuCompleteActionsChanged: (Boolean) -> Unit,
    onZuiPhonePowerMenuChanged: (Boolean) -> Unit,
    onZuiScreenRecordLiveChipChanged: (Boolean) -> Unit,
    onZuiScreenRecordEnhanceChanged: (Boolean) -> Unit,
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
                    sections = systemUiMiscSettingsSections(
                        state = state,
                        onGuestModeChanged = onGuestModeChanged,
                        onBypassFaceAuthTimeoutChanged = onBypassFaceAuthTimeoutChanged,
                        onAospScrollCaptureChanged = onAospScrollCaptureChanged,
                        onShadeReboundFixChanged = onShadeReboundFixChanged,
                        onScreenshotRemoveMinCropSizeChanged = onScreenshotRemoveMinCropSizeChanged,
                        onAospScreenRecordChanged = onAospScreenRecordChanged,
                        onAospPowerMenuChanged = onAospPowerMenuChanged,
                        onAospPowerMenuCompleteActionsChanged = onAospPowerMenuCompleteActionsChanged,
                        onZuiPhonePowerMenuChanged = onZuiPhonePowerMenuChanged,
                        onZuiScreenRecordLiveChipChanged = onZuiScreenRecordLiveChipChanged,
                        onZuiScreenRecordEnhanceChanged = onZuiScreenRecordEnhanceChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun systemUiMiscSettingsSections(
    state: SystemUiMiscSettingsUiState,
    onGuestModeChanged: (Boolean) -> Unit,
    onBypassFaceAuthTimeoutChanged: (Boolean) -> Unit,
    onAospScrollCaptureChanged: (Boolean) -> Unit,
    onShadeReboundFixChanged: (Boolean) -> Unit,
    onScreenshotRemoveMinCropSizeChanged: (Boolean) -> Unit,
    onAospScreenRecordChanged: (Boolean) -> Unit,
    onAospPowerMenuChanged: (Boolean) -> Unit,
    onAospPowerMenuCompleteActionsChanged: (Boolean) -> Unit,
    onZuiPhonePowerMenuChanged: (Boolean) -> Unit,
    onZuiScreenRecordLiveChipChanged: (Boolean) -> Unit,
    onZuiScreenRecordEnhanceChanged: (Boolean) -> Unit,
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_common_misc),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_disable_guest_user_enable_title),
                        summary = stringResource(R.string.system_ui_misc_disable_guest_user_enable_summary),
                        checked = state.guestModeController,
                        onCheckedChange = onGuestModeChanged,
                        key = "system_ui_misc_disable_guest_user"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_bypass_face_auth_timeout_title),
                        summary = stringResource(R.string.system_ui_misc_bypass_face_auth_timeout_summary),
                        checked = state.bypassFaceAuthTimeout,
                        onCheckedChange = onBypassFaceAuthTimeoutChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = stringResource(R.string.system_ui_misc_bypass_face_auth_timeout_unsupported_hint),
                        key = "system_ui_misc_bypass_face_auth_timeout"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_aosp_scroll_capture_title),
                        summary = stringResource(R.string.system_ui_misc_aosp_scroll_capture_summary),
                        checked = state.aospScrollCapture,
                        onCheckedChange = onAospScrollCaptureChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        key = "system_ui_misc_aosp_scroll_capture"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_shade_rebound_fix_title),
                        summary = stringResource(R.string.system_ui_misc_shade_rebound_fix_summary),
                        checked = state.shadeReboundFix,
                        onCheckedChange = onShadeReboundFixChanged,
                        minSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.BAKLAVA) {
                            stringResource(R.string.system_ui_misc_shade_rebound_fix_fixed_summary)
                        } else {
                            null
                        },
                        key = "system_ui_misc_shade_rebound_fix"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_screenshot_remove_min_crop_size_title),
                        checked = state.screenshotRemoveMinCropSize,
                        onCheckedChange = onScreenshotRemoveMinCropSizeChanged,
                        key = "system_ui_misc_screenshot_remove_min_crop_size"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_aosp_screen_record_title),
                        checked = state.aospScreenRecord,
                        onCheckedChange = onAospScreenRecordChanged,
                        key = "system_ui_misc_aosp_screen_record"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_zui_screen_record_live_chip_title),
                        checked = state.zuiScreenRecordLiveChip,
                        onCheckedChange = onZuiScreenRecordLiveChipChanged,
                        key = "system_ui_misc_zui_screen_record_live_chip"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_zui_screen_record_enhance_title),
                        summary = stringResource(R.string.system_ui_misc_zui_screen_record_enhance_summary),
                        checked = state.zuiScreenRecordEnhance,
                        onCheckedChange = onZuiScreenRecordEnhanceChanged,
                        key = "system_ui_misc_zui_screen_record_enhance"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_aosp_power_menu_title),
                        checked = state.aospPowerMenu,
                        onCheckedChange = onAospPowerMenuChanged,
                        key = "system_ui_misc_aosp_power_menu"
                    )
                )
                if (state.aospPowerMenu) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_misc_aosp_power_menu_complete_actions_title),
                            summary = stringResource(R.string.system_ui_misc_aosp_power_menu_complete_actions_summary),
                            checked = state.aospPowerMenuCompleteActions,
                            onCheckedChange = onAospPowerMenuCompleteActionsChanged,
                            key = "system_ui_misc_aosp_power_menu_complete_actions"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_misc_zui_phone_power_menu_title),
                        checked = state.zuiPhonePowerMenu,
                        onCheckedChange = onZuiPhonePowerMenuChanged,
                        key = "system_ui_misc_zui_phone_power_menu"
                    )
                )
            }
        )
    )
}

@Composable
private fun RestartScopeDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_restart_xp_title)) },
        text = {
            Text(
                stringResource(R.string.common_restart_xp_message_header) +
                    ScopeKeys.SYSTEM_UI.packageName +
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
