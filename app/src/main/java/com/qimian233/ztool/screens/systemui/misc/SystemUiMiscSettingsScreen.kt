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
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.modules.systemui.misc.AutoBrightnessOffsetPolicy
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem
import kotlin.math.roundToInt

/** Searchable setting rows for this screen. */
internal object SystemUiMiscCatalog : ScreenCatalog(
    route = HiddenRoute.SYSTEM_UI_MISC,
    groupTitleRes = R.string.system_ui_app_name,
    groupSuffixRes = R.string.system_ui_common_misc,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val DISABLE_GUEST_USER = prefRow(
        pref = PreferenceKeys.GUEST_MODE_CONTROLLER,
        titleRes = R.string.system_ui_misc_disable_guest_user_enable_title,
        summaryRes = R.string.system_ui_misc_disable_guest_user_enable_summary
    )
    val BYPASS_FACE_AUTH_TIMEOUT = prefRow(
        pref = PreferenceKeys.BYPASS_FACE_AUTH_TIMEOUT,
        titleRes = R.string.system_ui_misc_bypass_face_auth_timeout_title,
        summaryRes = R.string.system_ui_misc_bypass_face_auth_timeout_summary
    )
    val AOSP_SCROLL_CAPTURE = prefRow(
        pref = PreferenceKeys.FORCE_LONG_SCREENSHOT_AOSP,
        titleRes = R.string.system_ui_misc_aosp_scroll_capture_title,
        summaryRes = R.string.system_ui_misc_aosp_scroll_capture_summary
    )
    val SHADE_REBOUND_FIX = prefRow(
        pref = PreferenceKeys.SHADE_REBOUND_FIX,
        titleRes = R.string.system_ui_misc_shade_rebound_fix_title,
        summaryRes = R.string.system_ui_misc_shade_rebound_fix_summary
    )
    val SCREENSHOT_REMOVE_MIN_CROP_SIZE = prefRow(
        pref = PreferenceKeys.SCREENSHOT_REMOVE_MIN_CROP_SIZE,
        titleRes = R.string.system_ui_misc_screenshot_remove_min_crop_size_title,
        keywords = listOf("截图", "截屏", "裁切", "裁剪", "最小", "尺寸", "screenshot", "crop", "min", "size")
    )
    val AOSP_SCREEN_RECORD = prefRow(
        pref = PreferenceKeys.AOSP_SCREEN_RECORD,
        titleRes = R.string.system_ui_misc_aosp_screen_record_title,
        keywords = listOf("录屏", "屏幕录制", "AOSP", "screen", "record", "recording")
    )
    val ZUI_SCREEN_RECORD_LIVE_CHIP = prefRow(
        pref = PreferenceKeys.ZUI_SCREEN_RECORD_LIVE_CHIP,
        titleRes = R.string.system_ui_misc_zui_screen_record_live_chip_title,
        keywords = listOf("录屏", "屏幕录制", "实况", "实况通知", "胶囊", "ZUXOS", "ZUI", "screen", "record", "recording", "live", "chip")
    )
    val ZUI_SCREEN_RECORD_ENHANCE = prefRow(
        pref = PreferenceKeys.ZUI_SCREEN_RECORD_ENHANCE,
        titleRes = R.string.system_ui_misc_zui_screen_record_enhance_title,
        summaryRes = R.string.system_ui_misc_zui_screen_record_enhance_summary,
        keywords = listOf("录屏", "屏幕录制", "分辨率", "屏幕分辨率", "原生", "帧率", "码率", "FPS", "Mbps", "ZUXOS", "screen", "record", "resolution", "fps", "bitrate")
    )
    val AOSP_POWER_MENU = prefRow(
        pref = PreferenceKeys.AOSP_POWER_MENU,
        titleRes = R.string.system_ui_misc_aosp_power_menu_title,
        keywords = listOf("关机", "重启", "电源", "菜单", "原生", "Material", "AOSP", "power", "menu", "shutdown", "reboot")
    )
    val AOSP_POWER_MENU_COMPLETE_ACTIONS = prefRow(
        pref = PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS,
        titleRes = R.string.system_ui_misc_aosp_power_menu_complete_actions_title,
        summaryRes = R.string.system_ui_misc_aosp_power_menu_complete_actions_summary,
        parent = AOSP_POWER_MENU,
        keywords = listOf("关机", "电源", "菜单", "紧急通话", "紧急呼叫", "锁定", "锁定设备", "emergency", "lockdown", "power", "menu")
    )
    val ZUI_PHONE_POWER_MENU = prefRow(
        pref = PreferenceKeys.ZUI_PHONE_POWER_MENU,
        titleRes = R.string.system_ui_misc_zui_phone_power_menu_title,
        keywords = listOf("关机", "重启", "电源", "界面", "菜单", "滑动", "手机", "ZUI", "power", "menu", "shutdown", "reboot", "swipe")
    )
    val AUTO_BRIGHTNESS_OFFSET = prefRow(
        pref = PreferenceKeys.AUTO_BRIGHTNESS_OFFSET,
        titleRes = R.string.system_ui_misc_auto_brightness_offset_title,
        summaryRes = R.string.system_ui_misc_auto_brightness_offset_summary,
        keywords = listOf("自动亮度", "亮度", "偏移", "偏移量", "曲线", "调亮", "调暗", "auto", "brightness", "offset", "adjustment")
    )
    val AUTO_BRIGHTNESS_OFFSET_VALUE = prefRow(
        pref = PreferenceKeys.AUTO_BRIGHTNESS_OFFSET_VALUE,
        titleRes = R.string.system_ui_misc_auto_brightness_offset_value_title,
        summaryRes = R.string.system_ui_misc_auto_brightness_offset_value_summary,
        parent = AUTO_BRIGHTNESS_OFFSET,
        keywords = listOf("自动亮度", "亮度", "偏移", "偏移量", "auto", "brightness", "offset")
    )
}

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
            onAutoBrightnessOffsetChanged = viewModel::setAutoBrightnessOffset,
            onAutoBrightnessOffsetValueChanged = viewModel::setAutoBrightnessOffsetValue,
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
    onAutoBrightnessOffsetChanged: (Boolean) -> Unit,
    onAutoBrightnessOffsetValueChanged: (Int) -> Unit,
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
                        onAutoBrightnessOffsetChanged = onAutoBrightnessOffsetChanged,
                        onAutoBrightnessOffsetValueChanged = onAutoBrightnessOffsetValueChanged,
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
    onAutoBrightnessOffsetChanged: (Boolean) -> Unit,
    onAutoBrightnessOffsetValueChanged: (Int) -> Unit,
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_common_misc),
            items = buildList {
                add(
                    SystemUiMiscCatalog.DISABLE_GUEST_USER.switchItem(
                        checked = state.guestModeController,
                        onCheckedChange = onGuestModeChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.BYPASS_FACE_AUTH_TIMEOUT.switchItem(
                        checked = state.bypassFaceAuthTimeout,
                        onCheckedChange = onBypassFaceAuthTimeoutChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = stringResource(R.string.system_ui_misc_bypass_face_auth_timeout_unsupported_hint)
                    )
                )
                add(
                    SystemUiMiscCatalog.AOSP_SCROLL_CAPTURE.switchItem(
                        checked = state.aospScrollCapture,
                        onCheckedChange = onAospScrollCaptureChanged,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA
                    )
                )
                add(
                    SystemUiMiscCatalog.SHADE_REBOUND_FIX.switchItem(
                        checked = state.shadeReboundFix,
                        onCheckedChange = onShadeReboundFixChanged,
                        minSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM,
                        maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                        unsupportedHint = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.BAKLAVA) {
                            stringResource(R.string.system_ui_misc_shade_rebound_fix_fixed_summary)
                        } else {
                            null
                        }
                    )
                )
                add(
                    SystemUiMiscCatalog.SCREENSHOT_REMOVE_MIN_CROP_SIZE.switchItem(
                        checked = state.screenshotRemoveMinCropSize,
                        onCheckedChange = onScreenshotRemoveMinCropSizeChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.AOSP_SCREEN_RECORD.switchItem(
                        checked = state.aospScreenRecord,
                        onCheckedChange = onAospScreenRecordChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.ZUI_SCREEN_RECORD_LIVE_CHIP.switchItem(
                        checked = state.zuiScreenRecordLiveChip,
                        onCheckedChange = onZuiScreenRecordLiveChipChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.ZUI_SCREEN_RECORD_ENHANCE.switchItem(
                        checked = state.zuiScreenRecordEnhance,
                        onCheckedChange = onZuiScreenRecordEnhanceChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.AOSP_POWER_MENU.switchItem(
                        checked = state.aospPowerMenu,
                        onCheckedChange = onAospPowerMenuChanged
                    )
                )
                if (state.aospPowerMenu) {
                    add(
                        SystemUiMiscCatalog.AOSP_POWER_MENU_COMPLETE_ACTIONS.switchItem(
                            checked = state.aospPowerMenuCompleteActions,
                            onCheckedChange = onAospPowerMenuCompleteActionsChanged
                        )
                    )
                }
                add(
                    SystemUiMiscCatalog.ZUI_PHONE_POWER_MENU.switchItem(
                        checked = state.zuiPhonePowerMenu,
                        onCheckedChange = onZuiPhonePowerMenuChanged
                    )
                )
                add(
                    SystemUiMiscCatalog.AUTO_BRIGHTNESS_OFFSET.switchItem(
                        checked = state.autoBrightnessOffset,
                        onCheckedChange = onAutoBrightnessOffsetChanged
                    )
                )
                if (state.autoBrightnessOffset) {
                    val formattedOffset = if (state.autoBrightnessOffsetValue > 0) {
                        "+${state.autoBrightnessOffsetValue}%"
                    } else {
                        "${state.autoBrightnessOffsetValue}%"
                    }
                    add(
                        SystemUiMiscCatalog.AUTO_BRIGHTNESS_OFFSET_VALUE.sliderItem(
                            value = state.autoBrightnessOffsetValue.toFloat(),
                            valueText = formattedOffset,
                            valueRange = AutoBrightnessOffsetPolicy.OFFSET_MIN_PERCENT.toFloat()..
                                AutoBrightnessOffsetPolicy.OFFSET_MAX_PERCENT.toFloat(),
                            steps = (AutoBrightnessOffsetPolicy.OFFSET_MAX_PERCENT -
                                AutoBrightnessOffsetPolicy.OFFSET_MIN_PERCENT) /
                                AutoBrightnessOffsetPolicy.OFFSET_STEP_PERCENT - 1,
                            onValueChange = {
                                onAutoBrightnessOffsetValueChanged(
                                    AutoBrightnessOffsetPolicy.normalizePercent(it.roundToInt())
                                )
                            }
                        )
                    )
                }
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
