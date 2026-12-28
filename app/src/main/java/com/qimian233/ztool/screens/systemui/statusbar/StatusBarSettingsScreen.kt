package com.qimian233.ztool.screens.systemui.statusbar

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.StatusBarSettingsRepository
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorOptions
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorPolicy
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorState
import com.qimian233.ztool.hook.modules.systemui.statusbar.BatteryIndicatorStyle
import com.qimian233.ztool.hook.modules.systemui.statusbar.SegmentedChargingStyle
import com.qimian233.ztool.hook.modules.systemui.statusbar.ZToolBatteryDrawable
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.components.QuickHelpExample
import com.qimian233.ztool.ui.components.QuickHelpItem
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolFormatStyleEditor
import com.qimian233.ztool.ui.components.ZToolFormatStyleToggle
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.components.ZToolQuickHelpDialog
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSliderRow
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.ZToolWheelPicker
import com.qimian233.ztool.ui.components.ZToolWheelPresetChips
import com.qimian233.ztool.ui.components.customFormatStyleDetailItems
import com.qimian233.ztool.viewmodel.BatteryColorSlot
import com.qimian233.ztool.viewmodel.StatusBarSettingsUiState
import com.qimian233.ztool.viewmodel.StatusBarSettingsViewModel
import java.util.Locale
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.dropdownItem
import com.qimian233.ztool.ui.components.splitSwitchItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object StatusBarCatalog : ScreenCatalog(
    route = HiddenRoute.SYSTEM_UI_STATUS_BAR,
    groupTitleRes = R.string.system_ui_app_name,
    groupSuffixRes = R.string.system_ui_status_bar_title_suffix,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val DISPLAY_SECONDS = prefRow(
        pref = PreferenceKeys.STATUSBAR_DISPLAY_SECONDS,
        titleRes = R.string.system_ui_status_bar_display_seconds_title
    )
    val DISPLAY_SECONDS_LONG_PRESS_TOGGLE = prefRow(
        pref = PreferenceKeys.STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE,
        titleRes = R.string.system_ui_status_bar_display_seconds_long_press_title,
        summaryRes = R.string.system_ui_status_bar_display_seconds_long_press_summary,
        parent = DISPLAY_SECONDS
    )
    val CLOCK_RED_ONE = prefRow(
        pref = PreferenceKeys.STATUSBAR_CLOCK_RED_ONE,
        titleRes = R.string.system_ui_status_bar_clock_red_one_title,
        summaryRes = R.string.system_ui_status_bar_clock_red_one_summary
    )
    val CUSTOM_CLOCK = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK,
        titleRes = R.string.system_ui_status_bar_custom_clock_title
    )
    val CLOCK_TEXT_SIZE = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED,
        titleRes = R.string.system_ui_status_bar_text_size_title,
        parent = CUSTOM_CLOCK
    )
    val CLOCK_LETTER_SPACING = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED,
        titleRes = R.string.system_ui_status_bar_letter_spacing_title,
        parent = CUSTOM_CLOCK
    )
    val CLOCK_TEXT_COLOR = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED,
        titleRes = R.string.system_ui_status_bar_text_color_title,
        parent = CUSTOM_CLOCK
    )
    val CLOCK_TEXT_BOLD = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD,
        titleRes = R.string.system_ui_status_bar_text_bold_title,
        parent = CUSTOM_CLOCK
    )
    val CLOCK_TEXT_ITALIC = prefRow(
        pref = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC,
        titleRes = R.string.system_ui_status_bar_text_italic_title,
        parent = CUSTOM_CLOCK
    )
    val NOTIFICATION_ICON_LIMIT = prefRow(
        pref = PreferenceKeys.NOTIFICATION_ICON_LIMIT,
        titleRes = R.string.system_ui_status_bar_notification_icon_limit_title
    )
    val NOTIFICATION_ICON_LIMIT_COUNT = prefRow(
        pref = PreferenceKeys.NOTIFY_NUM_SIZE,
        titleRes = R.string.system_ui_status_bar_notification_icon_limit_count_label,
        parent = NOTIFICATION_ICON_LIMIT
    )
    val NOTIFICATION_OVERFLOW_DOT = prefRow(
        pref = PreferenceKeys.HIDE_NOTIFICATION_OVERFLOW_DOT,
        titleRes = R.string.system_ui_status_bar_notification_overflow_dot_title,
        summaryRes = R.string.system_ui_status_bar_notification_overflow_dot_summary
    )
    val NOTIFICATION_ICON_NATIVE = prefRow(
        pref = PreferenceKeys.NATIVE_NOTIFICATION_ICON,
        titleRes = R.string.system_ui_status_bar_notification_icon_native_title,
        summaryRes = R.string.system_ui_status_bar_notification_icon_native_summary
    )
    val CHIPS_FILTER = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_FILTER,
        titleRes = R.string.system_ui_status_bar_chips_filter_title,
        summaryRes = R.string.system_ui_status_bar_chips_filter_summary,
        keywords = listOf("实况通知", "灵动岛", "胶囊", "活动胶囊", "悬浮卡片", "DynamicBar", "island", "chip", "L3")
    )
    val CHIPS_HIDE_NOTIFICATION = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_NOTIFICATION,
        titleRes = R.string.system_ui_status_bar_chips_hide_notification_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_notification_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("实况通知", "灵动岛", "胶囊", "DynamicBar", "L3")
    )
    val CHIPS_HIDE_MEDIA = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_MEDIA,
        titleRes = R.string.system_ui_status_bar_chips_hide_media_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_media_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("媒体", "音乐", "实况通知", "灵动岛", "胶囊", "Media", "L3")
    )
    val CHIPS_HIDE_CHARGING = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_CHARGING,
        titleRes = R.string.system_ui_status_bar_chips_hide_charging_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_charging_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("充电", "快充", "实况通知", "胶囊", "Charging")
    )
    val CHIPS_HIDE_FLASHLIGHT = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_FLASHLIGHT,
        titleRes = R.string.system_ui_status_bar_chips_hide_flashlight_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_flashlight_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("手电筒", "闪光灯", "实况通知", "胶囊", "Flashlight", "L3")
    )
    val CHIPS_HIDE_BLUETOOTH_HEADSET = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET,
        titleRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("蓝牙", "耳机", "实况通知", "胶囊", "Bluetooth", "Headset")
    )
    val CHIPS_HIDE_WELCOME_BACK = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_WELCOME_BACK,
        titleRes = R.string.system_ui_status_bar_chips_hide_welcome_back_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_welcome_back_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("欢迎回来", "实况通知", "胶囊", "Welcome")
    )
    val CHIPS_HIDE_CALL = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_CALL,
        titleRes = R.string.system_ui_status_bar_chips_hide_call_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_call_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("通话", "电话", "实况通知", "胶囊", "Call", "L3")
    )
    val CHIPS_HIDE_SCREEN_RECORD = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_SCREEN_RECORD,
        titleRes = R.string.system_ui_status_bar_chips_hide_screen_record_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_screen_record_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("录屏", "屏幕录制", "实况通知", "胶囊", "ScreenRecord")
    )
    val CHIPS_HIDE_SHARE_TO_APP = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_SHARE_TO_APP,
        titleRes = R.string.system_ui_status_bar_chips_hide_share_to_app_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_share_to_app_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("应用共享", "共享", "实况通知", "胶囊", "ShareToApp")
    )
    val CHIPS_HIDE_CAST_TO_OTHER_DEVICE = prefRow(
        pref = PreferenceKeys.STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE,
        titleRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_title,
        summaryRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_summary,
        parent = CHIPS_FILTER,
        keywords = listOf("投屏", "实况通知", "胶囊", "Cast")
    )
    val NETWORK_SIZE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_SIZE,
        titleRes = R.string.system_ui_status_bar_network_size_title,
        summaryRes = R.string.system_ui_status_bar_network_size_summary
    )
    val NETWORK_SIZE_DOUBLE_LAYER = prefRow(
        pref = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_DOUBLELAYER,
        titleRes = R.string.system_ui_status_bar_network_size_double_layer,
        summaryRes = R.string.system_ui_status_bar_network_size_double_layer_summary
    )
    val NETWORK_REFRESH = prefRow(
        pref = PreferenceKeys.CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL,
        titleRes = R.string.system_ui_status_bar_network_refresh_title,
        summaryRes = R.string.system_ui_status_bar_network_refresh_summary,
        keywords = listOf("刷新间隔", "网速刷新", "频率", "周期", "interval", "refresh")
    )
    val NETWORK_HIDE_SLOW = prefRow(
        pref = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_SLOW,
        titleRes = R.string.system_ui_status_bar_network_hide_slow_title
    )
    val NETWORK_HIDE_THRESHOLD = prefRow(
        pref = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD,
        titleRes = R.string.system_ui_status_bar_network_hide_threshold_title,
        parent = NETWORK_HIDE_SLOW
    )
    val NETWORK_HIDE_BOTH = prefRow(
        pref = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_BOTH,
        titleRes = R.string.system_ui_status_bar_network_hide_both_title,
        summaryRes = R.string.system_ui_status_bar_network_hide_both_summary,
        parent = NETWORK_HIDE_SLOW
    )
    val BATTERY_INDICATOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR,
        titleRes = R.string.system_ui_status_bar_battery_indicator_title
    )
    val BATTERY_STYLE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE,
        titleRes = R.string.system_ui_status_bar_battery_style_label,
        summaryRes = R.string.system_ui_status_bar_battery_style_summary,
        parent = BATTERY_INDICATOR,
        keywords = listOf(
            "立式电池", "圆环", "饼图", "经典分段", "数码相机", "复古相机", "斜切分段", "分段",
            "Vertical", "Ring", "Pie", "Segmented", "Camera", "Slanted"
        )
    )
    val BATTERY_SEGMENTED_CLASSIC_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_segmented_classic_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_segmented_classic_color_summary,
        parent = BATTERY_STYLE
    )
    val BATTERY_SEGMENTED_CHARGING_STYLE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE,
        titleRes = R.string.system_ui_status_bar_battery_segmented_charging_style_label,
        summaryRes = R.string.system_ui_status_bar_battery_segmented_charging_style_summary,
        parent = BATTERY_STYLE
    )
    val BATTERY_LOW_BLINK = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK,
        titleRes = R.string.system_ui_status_bar_battery_low_blink_title,
        summaryRes = R.string.system_ui_status_bar_battery_low_blink_summary,
        parent = BATTERY_STYLE
    )
    val BATTERY_LOW_BLINK_THRESHOLD = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD,
        titleRes = R.string.system_ui_status_bar_battery_low_blink_threshold_title,
        summaryRes = R.string.system_ui_status_bar_battery_low_blink_threshold_summary,
        parent = BATTERY_LOW_BLINK
    )
    val BATTERY_EXTERNAL = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE,
        titleRes = R.string.system_ui_status_bar_syatus_battery_external_title,
        summaryRes = R.string.system_ui_status_bar_syatus_battery_external_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_PERCENT_BOLD = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD,
        titleRes = R.string.system_ui_status_bar_battery_percent_bold_title,
        summaryRes = R.string.system_ui_status_bar_battery_percent_bold_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_CHARGING_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_charging_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_charging_color_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_NORMAL_CHARGING_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_normal_charging_color_label,
        parent = BATTERY_CHARGING_COLOR
    )
    val BATTERY_FAST_CHARGING_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_fast_charging_color_label,
        parent = BATTERY_CHARGING_COLOR
    )
    val BATTERY_PERFORMANCE_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_performance_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_performance_color_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_PERFORMANCE_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_performance_color_label,
        parent = BATTERY_PERFORMANCE_COLOR
    )
    val BATTERY_LOW_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_low_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_low_color_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_LOW_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_low_color_label,
        parent = BATTERY_LOW_COLOR
    )
    val BATTERY_POWER_SAVE_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_power_save_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_power_save_color_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_POWER_SAVE_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_power_save_color_label,
        parent = BATTERY_POWER_SAVE_COLOR
    )
    val BATTERY_HEALTH_FRAME_COLOR = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR,
        titleRes = R.string.system_ui_status_bar_battery_health_frame_color_title,
        summaryRes = R.string.system_ui_status_bar_battery_health_frame_color_summary,
        parent = BATTERY_INDICATOR
    )
    val BATTERY_HEALTH_FRAME_COLOR_VALUE = prefRow(
        pref = PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE,
        titleRes = R.string.system_ui_status_bar_battery_health_frame_color_label,
        parent = BATTERY_HEALTH_FRAME_COLOR
    )
}

@Composable
fun StatusBarSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("StatusBarSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            StatusBarSettingsViewModelFactory(
                StatusBarSettingsRepository(context.applicationContext)
            )
        )[StatusBarSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val clockFormatExampleString = stringResource(R.string.system_ui_status_bar_clock_format_example)
    val clockFormatSampleString = stringResource(R.string.system_ui_status_bar_clock_format_sample)

    fun copyClockFormatExample() {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(
            clockFormatExampleString,
            clockFormatSampleString
        )
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, R.string.system_ui_common_example_copied_message, Toast.LENGTH_SHORT).show()
    }

    val uiState by viewModel.uiState.collectAsState()
    var showNetworkRefreshDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        StatusBarSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onDisplaySecondsChanged = viewModel::setDisplaySeconds,
            onDisplaySecondsLongPressToggleChanged = viewModel::setDisplaySecondsLongPressToggle,
            onClockRedOneHourChanged = viewModel::setClockRedOneHour,
            onCustomClockChanged = viewModel::setCustomClock,
            onClockFormatChanged = viewModel::setClockFormat,
            onSaveClockFormat = viewModel::saveClockFormat,
            onShowFormatHelp = viewModel::showFormatHelpDialog,
            onTextSizeEnabledChanged = viewModel::setTextSizeEnabled,
            onTextSizeChanged = viewModel::setTextSize,
            onLetterSpacingEnabledChanged = viewModel::setLetterSpacingEnabled,
            onLetterSpacingChanged = viewModel::setLetterSpacing,
            onTextColorEnabledChanged = viewModel::setTextColorEnabled,
            onClockTextColorChanged = viewModel::setTextColorText,
            onClockTextColorEditingFinished = viewModel::finishTextColorEditing,
            onTextBoldChanged = viewModel::setTextBold,
            onTextItalicChanged = viewModel::setTextItalic,
            onNotificationIconLimitEnabledChanged = viewModel::setNotificationIconLimitEnabled,
            onNotificationIconLimitChanged = { option ->
                if (!viewModel.setNotificationIconLimit(option)) {
                    Toast.makeText(context, R.string.system_ui_status_bar_save_failed_message, Toast.LENGTH_SHORT).show()
                }
            },
            onNativeNotificationIconChanged = viewModel::setNativeNotificationIcon,
            onNotificationOverflowDotChanged = viewModel::setHideNotificationOverflowDot,
            onChipsFilterEnabledChanged = viewModel::setChipsFilterEnabled,
            onChipsHideNotificationChanged = viewModel::setChipsHideNotification,
            onChipsHideMediaChanged = viewModel::setChipsHideMedia,
            onChipsHideChargingChanged = viewModel::setChipsHideCharging,
            onChipsHideFlashlightChanged = viewModel::setChipsHideFlashlight,
            onChipsHideBluetoothHeadsetChanged = viewModel::setChipsHideBluetoothHeadset,
            onChipsHideWelcomeBackChanged = viewModel::setChipsHideWelcomeBack,
            onChipsHideCallChanged = viewModel::setChipsHideCall,
            onChipsHideScreenRecordChanged = viewModel::setChipsHideScreenRecord,
            onChipsHideShareToAppChanged = viewModel::setChipsHideShareToApp,
            onChipsHideCastToOtherDeviceChanged = viewModel::setChipsHideCastToOtherDevice,
            onNetworkSpeedSizeChanged = viewModel::setNetworkSpeedSize,
            onNetworkSpeedDoubleLayerChanged = viewModel::setNetworkSpeedDoubleLayer,
            onNetworkSpeedRefreshEnabledChanged = viewModel::setNetworkSpeedRefreshEnabled,
            onOpenNetworkSpeedRefreshDialog = { showNetworkRefreshDialog = true },
            onNetworkSpeedHideSlowChanged = viewModel::setNetworkSpeedHideSlow,
            onNetworkSpeedHideThresholdChanged = viewModel::setNetworkSpeedHideThreshold,
            onNetworkSpeedHideBothChanged = viewModel::setNetworkSpeedHideBoth,
            onBatteryIndicatorEnabledChanged = viewModel::setBatteryIndicatorEnabled,
            onBatteryExternalChanged = viewModel::setBatteryExternal,
            onBatteryChargingColorChanged = viewModel::setBatteryChargingColor,
            onBatteryPerformanceColorChanged = viewModel::setBatteryPerformanceColor,
            onBatteryPercentBoldChanged = viewModel::setBatteryPercentBold,
            onBatteryStyleChanged = viewModel::setBatteryStyle,
            onBatterySegmentedClassicColorChanged = viewModel::setBatterySegmentedClassicColor,
            onBatterySegmentedChargingStyleChanged = viewModel::setBatterySegmentedChargingStyle,
            onBatteryLowBlinkEnabledChanged = viewModel::setBatteryLowBlinkEnabled,
            onBatteryLowBlinkThresholdChanged = viewModel::setBatteryLowBlinkThreshold,
            onBatteryLowColorEnabledChanged = viewModel::setBatteryLowColorEnabled,
            onBatteryPowerSaveColorEnabledChanged = viewModel::setBatteryPowerSaveColorEnabled,
            onBatteryHealthFrameColorEnabledChanged = viewModel::setBatteryHealthFrameColorEnabled,
            onBatteryColorTextChanged = viewModel::setBatteryColorText,
            onBatteryColorEditingFinished = viewModel::finishBatteryColorEditing,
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

    if (showNetworkRefreshDialog) {
        NetworkSpeedRefreshIntervalDialog(
            initialSeconds = uiState.networkSpeedRefreshInterval,
            onConfirm = { seconds ->
                showNetworkRefreshDialog = false
                viewModel.setNetworkSpeedRefreshInterval(seconds)
            },
            onDismiss = { showNetworkRefreshDialog = false }
        )
    }

    if (uiState.showFormatHelpDialog) {
        FormatHelpDialog(
            onDismiss = viewModel::dismissFormatHelpDialog,
            onCopyExample = {
                viewModel.dismissFormatHelpDialog()
                copyClockFormatExample()
            }
        )
    }

    if (uiState.showSaveSuccessDialog) {
        ZToolDialog(
            onDismissRequest = viewModel::dismissSaveSuccessDialog,
            title = { Text(stringResource(R.string.system_ui_common_save_success_title)) },
            text = { Text(stringResource(R.string.system_ui_status_bar_clock_format_saved_message)) },
            confirmButton = {
                ZToolTextButton(onClick = viewModel::dismissSaveSuccessDialog, text = stringResource(R.string.common_confirm))
            }
        )
    }
}

private class StatusBarSettingsViewModelFactory(
    private val repository: StatusBarSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StatusBarSettingsViewModel::class.java)) {
            return StatusBarSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun StatusBarSettingsScreen(
    title: String,
    state: StatusBarSettingsUiState,
    onBack: () -> Unit,
    onDisplaySecondsChanged: (Boolean) -> Unit,
    onDisplaySecondsLongPressToggleChanged: (Boolean) -> Unit,
    onClockRedOneHourChanged: (Boolean) -> Unit,
    onCustomClockChanged: (Boolean) -> Unit,
    onClockFormatChanged: (String) -> Unit,
    onSaveClockFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit,
    onTextSizeChanged: (Float) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onLetterSpacingChanged: (Float) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onClockTextColorChanged: (String) -> Unit,
    onClockTextColorEditingFinished: () -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onTextItalicChanged: (Boolean) -> Unit,
    onNotificationIconLimitEnabledChanged: (Boolean) -> Unit,
    onNotificationIconLimitChanged: (String) -> Unit,
    onNativeNotificationIconChanged: (Boolean) -> Unit,
    onNotificationOverflowDotChanged: (Boolean) -> Unit,
    onChipsFilterEnabledChanged: (Boolean) -> Unit,
    onChipsHideNotificationChanged: (Boolean) -> Unit,
    onChipsHideMediaChanged: (Boolean) -> Unit,
    onChipsHideChargingChanged: (Boolean) -> Unit,
    onChipsHideFlashlightChanged: (Boolean) -> Unit,
    onChipsHideBluetoothHeadsetChanged: (Boolean) -> Unit,
    onChipsHideWelcomeBackChanged: (Boolean) -> Unit,
    onChipsHideCallChanged: (Boolean) -> Unit,
    onChipsHideScreenRecordChanged: (Boolean) -> Unit,
    onChipsHideShareToAppChanged: (Boolean) -> Unit,
    onChipsHideCastToOtherDeviceChanged: (Boolean) -> Unit,
    onNetworkSpeedSizeChanged: (Boolean) -> Unit,
    onNetworkSpeedDoubleLayerChanged: (Boolean) -> Unit,
    onNetworkSpeedRefreshEnabledChanged: (Boolean) -> Unit,
    onOpenNetworkSpeedRefreshDialog: () -> Unit,
    onNetworkSpeedHideSlowChanged: (Boolean) -> Unit,
    onNetworkSpeedHideThresholdChanged: (Float) -> Unit,
    onNetworkSpeedHideBothChanged: (Boolean) -> Unit,
    onBatteryIndicatorEnabledChanged: (Boolean) -> Unit,
    onBatteryExternalChanged: (Boolean) -> Unit,
    onBatteryChargingColorChanged: (Boolean) -> Unit,
    onBatteryPerformanceColorChanged: (Boolean) -> Unit,
    onBatteryPercentBoldChanged: (Boolean) -> Unit,
    onBatteryStyleChanged: (BatteryIndicatorStyle) -> Unit,
    onBatterySegmentedClassicColorChanged: (Boolean) -> Unit,
    onBatterySegmentedChargingStyleChanged: (SegmentedChargingStyle) -> Unit,
    onBatteryLowBlinkEnabledChanged: (Boolean) -> Unit,
    onBatteryLowBlinkThresholdChanged: (Int) -> Unit,
    onBatteryLowColorEnabledChanged: (Boolean) -> Unit,
    onBatteryPowerSaveColorEnabledChanged: (Boolean) -> Unit,
    onBatteryHealthFrameColorEnabledChanged: (Boolean) -> Unit,
    onBatteryColorTextChanged: (BatteryColorSlot, String) -> Unit,
    onBatteryColorEditingFinished: (BatteryColorSlot) -> Unit,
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
                    sections = statusBarSettingsSections(
                        state = state,
                        onDisplaySecondsChanged = onDisplaySecondsChanged,
                        onDisplaySecondsLongPressToggleChanged = onDisplaySecondsLongPressToggleChanged,
                        onClockRedOneHourChanged = onClockRedOneHourChanged,
                        onCustomClockChanged = onCustomClockChanged,
                        onClockFormatChanged = onClockFormatChanged,
                        onSaveClockFormat = onSaveClockFormat,
                        onShowFormatHelp = onShowFormatHelp,
                        onTextSizeEnabledChanged = onTextSizeEnabledChanged,
                        onTextSizeChanged = onTextSizeChanged,
                        onLetterSpacingEnabledChanged = onLetterSpacingEnabledChanged,
                        onLetterSpacingChanged = onLetterSpacingChanged,
                        onTextColorEnabledChanged = onTextColorEnabledChanged,
                        onClockTextColorChanged = onClockTextColorChanged,
                        onClockTextColorEditingFinished = onClockTextColorEditingFinished,
                        onTextBoldChanged = onTextBoldChanged,
                        onTextItalicChanged = onTextItalicChanged,
                        onNotificationIconLimitEnabledChanged = onNotificationIconLimitEnabledChanged,
                        onNotificationIconLimitChanged = onNotificationIconLimitChanged,
                        onNativeNotificationIconChanged = onNativeNotificationIconChanged,
                        onNotificationOverflowDotChanged = onNotificationOverflowDotChanged,
                        onChipsFilterEnabledChanged = onChipsFilterEnabledChanged,
                        onChipsHideNotificationChanged = onChipsHideNotificationChanged,
                        onChipsHideMediaChanged = onChipsHideMediaChanged,
                        onChipsHideChargingChanged = onChipsHideChargingChanged,
                        onChipsHideFlashlightChanged = onChipsHideFlashlightChanged,
                        onChipsHideBluetoothHeadsetChanged = onChipsHideBluetoothHeadsetChanged,
                        onChipsHideWelcomeBackChanged = onChipsHideWelcomeBackChanged,
                        onChipsHideCallChanged = onChipsHideCallChanged,
                        onChipsHideScreenRecordChanged = onChipsHideScreenRecordChanged,
                        onChipsHideShareToAppChanged = onChipsHideShareToAppChanged,
                        onChipsHideCastToOtherDeviceChanged = onChipsHideCastToOtherDeviceChanged,
                        onNetworkSpeedSizeChanged = onNetworkSpeedSizeChanged,
                        onNetworkSpeedDoubleLayerChanged = onNetworkSpeedDoubleLayerChanged,
                        onNetworkSpeedRefreshEnabledChanged = onNetworkSpeedRefreshEnabledChanged,
                        onOpenNetworkSpeedRefreshDialog = onOpenNetworkSpeedRefreshDialog,
                        onNetworkSpeedHideSlowChanged = onNetworkSpeedHideSlowChanged,
                        onNetworkSpeedHideThresholdChanged = onNetworkSpeedHideThresholdChanged,
                        onNetworkSpeedHideBothChanged = onNetworkSpeedHideBothChanged,
                        onBatteryIndicatorEnabledChanged = onBatteryIndicatorEnabledChanged,
                        onBatteryExternalChanged = onBatteryExternalChanged,
                        onBatteryChargingColorChanged = onBatteryChargingColorChanged,
                        onBatteryPerformanceColorChanged = onBatteryPerformanceColorChanged,
                        onBatteryPercentBoldChanged = onBatteryPercentBoldChanged,
                        onBatteryStyleChanged = onBatteryStyleChanged,
                        onBatterySegmentedClassicColorChanged = onBatterySegmentedClassicColorChanged,
                        onBatterySegmentedChargingStyleChanged = onBatterySegmentedChargingStyleChanged,
                        onBatteryLowBlinkEnabledChanged = onBatteryLowBlinkEnabledChanged,
                        onBatteryLowBlinkThresholdChanged = onBatteryLowBlinkThresholdChanged,
                        onBatteryLowColorEnabledChanged = onBatteryLowColorEnabledChanged,
                        onBatteryPowerSaveColorEnabledChanged = onBatteryPowerSaveColorEnabledChanged,
                        onBatteryHealthFrameColorEnabledChanged = onBatteryHealthFrameColorEnabledChanged,
                        onBatteryColorTextChanged = onBatteryColorTextChanged,
                        onBatteryColorEditingFinished = onBatteryColorEditingFinished
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun statusBarSettingsSections(
    state: StatusBarSettingsUiState,
    onDisplaySecondsChanged: (Boolean) -> Unit,
    onDisplaySecondsLongPressToggleChanged: (Boolean) -> Unit,
    onClockRedOneHourChanged: (Boolean) -> Unit,
    onCustomClockChanged: (Boolean) -> Unit,
    onClockFormatChanged: (String) -> Unit,
    onSaveClockFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    onTextSizeEnabledChanged: (Boolean) -> Unit,
    onTextSizeChanged: (Float) -> Unit,
    onLetterSpacingEnabledChanged: (Boolean) -> Unit,
    onLetterSpacingChanged: (Float) -> Unit,
    onTextColorEnabledChanged: (Boolean) -> Unit,
    onClockTextColorChanged: (String) -> Unit,
    onClockTextColorEditingFinished: () -> Unit,
    onTextBoldChanged: (Boolean) -> Unit,
    onTextItalicChanged: (Boolean) -> Unit,
    onNotificationIconLimitEnabledChanged: (Boolean) -> Unit,
    onNotificationIconLimitChanged: (String) -> Unit,
    onNativeNotificationIconChanged: (Boolean) -> Unit,
    onNotificationOverflowDotChanged: (Boolean) -> Unit,
    onChipsFilterEnabledChanged: (Boolean) -> Unit,
    onChipsHideNotificationChanged: (Boolean) -> Unit,
    onChipsHideMediaChanged: (Boolean) -> Unit,
    onChipsHideChargingChanged: (Boolean) -> Unit,
    onChipsHideFlashlightChanged: (Boolean) -> Unit,
    onChipsHideBluetoothHeadsetChanged: (Boolean) -> Unit,
    onChipsHideWelcomeBackChanged: (Boolean) -> Unit,
    onChipsHideCallChanged: (Boolean) -> Unit,
    onChipsHideScreenRecordChanged: (Boolean) -> Unit,
    onChipsHideShareToAppChanged: (Boolean) -> Unit,
    onChipsHideCastToOtherDeviceChanged: (Boolean) -> Unit,
    onNetworkSpeedSizeChanged: (Boolean) -> Unit,
    onNetworkSpeedDoubleLayerChanged: (Boolean) -> Unit,
    onNetworkSpeedRefreshEnabledChanged: (Boolean) -> Unit,
    onOpenNetworkSpeedRefreshDialog: () -> Unit,
    onNetworkSpeedHideSlowChanged: (Boolean) -> Unit,
    onNetworkSpeedHideThresholdChanged: (Float) -> Unit,
    onNetworkSpeedHideBothChanged: (Boolean) -> Unit,
    onBatteryIndicatorEnabledChanged: (Boolean) -> Unit,
    onBatteryExternalChanged: (Boolean) -> Unit,
    onBatteryChargingColorChanged: (Boolean) -> Unit,
    onBatteryPerformanceColorChanged: (Boolean) -> Unit,
    onBatteryPercentBoldChanged: (Boolean) -> Unit,
    onBatteryStyleChanged: (BatteryIndicatorStyle) -> Unit,
    onBatterySegmentedClassicColorChanged: (Boolean) -> Unit,
    onBatterySegmentedChargingStyleChanged: (SegmentedChargingStyle) -> Unit,
    onBatteryLowBlinkEnabledChanged: (Boolean) -> Unit,
    onBatteryLowBlinkThresholdChanged: (Int) -> Unit,
    onBatteryLowColorEnabledChanged: (Boolean) -> Unit,
    onBatteryPowerSaveColorEnabledChanged: (Boolean) -> Unit,
    onBatteryHealthFrameColorEnabledChanged: (Boolean) -> Unit,
    onBatteryColorTextChanged: (BatteryColorSlot, String) -> Unit,
    onBatteryColorEditingFinished: (BatteryColorSlot) -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_clock_settings_title),
            items = buildList {
                add(
                    StatusBarCatalog.DISPLAY_SECONDS.switchItem(
                        checked = state.displaySeconds,
                        onCheckedChange = onDisplaySecondsChanged
                    )
                )
                if (state.displaySeconds && !state.customClock) {
                    add(
                        StatusBarCatalog.DISPLAY_SECONDS_LONG_PRESS_TOGGLE.switchItem(
                            checked = state.displaySecondsLongPressToggle,
                            onCheckedChange = onDisplaySecondsLongPressToggleChanged
                        )
                    )
                }
                add(
                    StatusBarCatalog.CLOCK_RED_ONE.switchItem(
                        checked = state.clockRedOneHour,
                        onCheckedChange = onClockRedOneHourChanged
                    )
                )
                add(
                    StatusBarCatalog.CUSTOM_CLOCK.customItem(
                        content = {
                            ZToolSwitchRow(
                                title = stringResource(R.string.system_ui_status_bar_custom_clock_title),
                                checked = state.customClock,
                                onCheckedChange = onCustomClockChanged
                            )
                            if (state.customClock) {
                                ZToolFormatStyleEditor(
                                    format = state.clockFormat,
                                    onFormatChanged = onClockFormatChanged,
                                    formatLabel = stringResource(R.string.system_ui_status_bar_clock_format_hint),
                                    onSaveFormat = onSaveClockFormat,
                                    onShowFormatHelp = onShowFormatHelp,
                                    previewFallbackText = state.clockPreview,
                                    previewFormattedText = state.clockPreviewFormatted,
                                    bold = ZToolFormatStyleToggle(
                                        checked = state.textBold,
                                        onCheckedChange = onTextBoldChanged,
                                        contentDescription = stringResource(
                                            R.string.system_ui_status_bar_text_bold_title
                                        ),
                                        highlightKey = StatusBarCatalog.CLOCK_TEXT_BOLD.id
                                    ),
                                    italic = ZToolFormatStyleToggle(
                                        checked = state.textItalic,
                                        onCheckedChange = onTextItalicChanged,
                                        contentDescription = stringResource(
                                            R.string.system_ui_status_bar_text_italic_title
                                        ),
                                        highlightKey = StatusBarCatalog.CLOCK_TEXT_ITALIC.id
                                    ),
                                    letterSpacing = ZToolFormatStyleToggle(
                                        checked = state.letterSpacingEnabled,
                                        onCheckedChange = onLetterSpacingEnabledChanged,
                                        contentDescription = stringResource(
                                            R.string.system_ui_status_bar_letter_spacing_title
                                        ),
                                        highlightKey = StatusBarCatalog.CLOCK_LETTER_SPACING.id
                                    ),
                                    textColor = ZToolFormatStyleToggle(
                                        checked = state.textColorEnabled,
                                        onCheckedChange = onTextColorEnabledChanged,
                                        contentDescription = stringResource(
                                            R.string.system_ui_status_bar_text_color_title
                                        ),
                                        highlightKey = StatusBarCatalog.CLOCK_TEXT_COLOR.id,
                                        enabled = !state.clockRedOneHour
                                    ),
                                    textSize = ZToolFormatStyleToggle(
                                        checked = state.textSizeEnabled,
                                        onCheckedChange = onTextSizeEnabledChanged,
                                        contentDescription = stringResource(
                                            R.string.system_ui_status_bar_text_size_title
                                        ),
                                        highlightKey = StatusBarCatalog.CLOCK_TEXT_SIZE.id
                                    ),
                                    letterSpacingValue = state.letterSpacing,
                                    textColorValue = state.textColor,
                                    textColorText = state.textColorText,
                                    textSizeValue = state.textSize,
                                    styleNotice = if (state.clockRedOneHour) {
                                        stringResource(
                                            R.string.system_ui_status_bar_text_color_disabled_by_red_one_summary
                                        )
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    )
                )
                addAll(
                    customFormatStyleDetailItems(
                        enabled = state.customClock,
                        letterSpacingActive = state.letterSpacingEnabled,
                        letterSpacing = state.letterSpacing,
                        onLetterSpacingChanged = onLetterSpacingChanged,
                        letterSpacingSliderKey = "dyn_status_bar_clock_letter_spacing_slider",
                        textColorActive = state.textColorEnabled && !state.clockRedOneHour,
                        textColorText = state.textColorText,
                        onTextColorTextChanged = onClockTextColorChanged,
                        onTextColorEditingFinished = onClockTextColorEditingFinished,
                        textColorPickerKey = "dyn_status_bar_clock_text_color_picker",
                        textSizeActive = state.textSizeEnabled,
                        textSize = state.textSize,
                        onTextSizeChanged = onTextSizeChanged,
                        textSizeSliderKey = "dyn_status_bar_clock_text_size_slider"
                    )
                )
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_notification_settings_title),
            items = buildList {
                add(
                    StatusBarCatalog.NOTIFICATION_ICON_LIMIT.switchItem(
                        checked = state.notificationIconLimitEnabled,
                        onCheckedChange = onNotificationIconLimitEnabledChanged
                    )
                )
                if (state.notificationIconLimitEnabled) {
                    add(
                        StatusBarCatalog.NOTIFICATION_ICON_LIMIT_COUNT.dropdownItem(
                            value = stringResource(
                                R.string.system_ui_status_bar_notification_icon_number_to_show,
                                state.notificationIconLimitOption
                            ),
                            options = stringArrayResource(R.array.notify_num_size_options).toList(),
                            optionLabel = { it },
                            onOptionSelected = onNotificationIconLimitChanged
                        )
                    )
                }
                add(
                    StatusBarCatalog.NOTIFICATION_OVERFLOW_DOT.switchItem(
                        checked = state.hideNotificationOverflowDot,
                        onCheckedChange = onNotificationOverflowDotChanged
                    )
                )
                add(
                    StatusBarCatalog.NOTIFICATION_ICON_NATIVE.switchItem(
                        checked = state.nativeNotificationIcon,
                        onCheckedChange = onNativeNotificationIconChanged,
                        maxSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM
                    )
                )
            }
        ),
        chipsFilterSection(
            state = state,
            onChipsFilterEnabledChanged = onChipsFilterEnabledChanged,
            onChipsHideNotificationChanged = onChipsHideNotificationChanged,
            onChipsHideMediaChanged = onChipsHideMediaChanged,
            onChipsHideChargingChanged = onChipsHideChargingChanged,
            onChipsHideFlashlightChanged = onChipsHideFlashlightChanged,
            onChipsHideBluetoothHeadsetChanged = onChipsHideBluetoothHeadsetChanged,
            onChipsHideWelcomeBackChanged = onChipsHideWelcomeBackChanged,
            onChipsHideCallChanged = onChipsHideCallChanged,
            onChipsHideScreenRecordChanged = onChipsHideScreenRecordChanged,
            onChipsHideShareToAppChanged = onChipsHideShareToAppChanged,
            onChipsHideCastToOtherDeviceChanged = onChipsHideCastToOtherDeviceChanged
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_network_title),
            items = buildList {
                add(
                    StatusBarCatalog.NETWORK_SIZE.switchItem(
                        checked = state.networkSpeedSize,
                        onCheckedChange = onNetworkSpeedSizeChanged
                    )
                )
                add(
                    StatusBarCatalog.NETWORK_SIZE_DOUBLE_LAYER.switchItem(
                        checked = state.networkSpeedDoubleLayer,
                        onCheckedChange = onNetworkSpeedDoubleLayerChanged
                    )
                )
                add(
                    StatusBarCatalog.NETWORK_REFRESH.splitSwitchItem(
                        checked = state.networkSpeedRefreshEnabled,
                        onCheckedChange = onNetworkSpeedRefreshEnabledChanged,
                        onClick = onOpenNetworkSpeedRefreshDialog,
                        summary = if (state.networkSpeedRefreshEnabled) {
                            stringResource(
                                R.string.system_ui_status_bar_network_refresh_seconds_label,
                                formatRefreshIntervalNumber(state.networkSpeedRefreshInterval)
                            )
                        } else {
                            stringResource(R.string.system_ui_status_bar_network_refresh_summary)
                        }
                    )
                )
                add(
                    StatusBarCatalog.NETWORK_HIDE_SLOW.switchItem(
                        checked = state.networkSpeedHideSlow,
                        onCheckedChange = onNetworkSpeedHideSlowChanged
                    )
                )
                if (state.networkSpeedHideSlow) {
                    add(
                        StatusBarCatalog.NETWORK_HIDE_THRESHOLD.customItem(
                            content = {
                                ZToolSliderRow(
                                    title = stringResource(R.string.system_ui_status_bar_network_hide_threshold_title),
                                    value = state.networkSpeedHideThreshold,
                                    onValueChange = onNetworkSpeedHideThresholdChanged,
                                    valueRange = 0f..100f,
                                    steps = 19,
                                    valueText = String.format(Locale.US, "%.0f KB/s", state.networkSpeedHideThreshold),
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            }
                        )
                    )
                    add(
                        StatusBarCatalog.NETWORK_HIDE_BOTH.switchItem(
                            checked = state.networkSpeedHideBoth,
                            onCheckedChange = onNetworkSpeedHideBothChanged
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_battery_title),
            items = buildList {
                add(
                    StatusBarCatalog.BATTERY_INDICATOR.switchItem(
                        checked = state.batteryIndicatorEnabled,
                        onCheckedChange = onBatteryIndicatorEnabledChanged
                    )
                )
                if (state.batteryIndicatorEnabled) {
                    val styleLabels = BatteryIndicatorStyle.entries.associateWith {
                        batteryStyleLabel(it)
                    }
                    add(
                        StatusBarCatalog.BATTERY_STYLE.dropdownItem(
                            value = styleLabels.getValue(state.batteryStyle),
                            options = BatteryIndicatorStyle.entries,
                            optionLabel = { styleLabels.getValue(it) },
                            optionIcon = { style ->
                                {
                                    BatteryStylePreviewIcon(
                                        style = style,
                                        segmentedClassicColor = state.batterySegmentedClassicColor
                                    )
                                }
                            },
                            onOptionSelected = onBatteryStyleChanged
                        )
                    )
                    val styleSpec = state.batteryStyle.spec
                    if (styleSpec.supportsClassicSegmentedColor) {
                        add(
                            StatusBarCatalog.BATTERY_SEGMENTED_CLASSIC_COLOR.switchItem(
                                checked = state.batterySegmentedClassicColor,
                                onCheckedChange = onBatterySegmentedClassicColorChanged
                            )
                        )
                    }
                    if (styleSpec.supportsSegmentedChargingAnimation) {
                        val chargingStyleLabels = SegmentedChargingStyle.entries.associateWith {
                            segmentedChargingStyleLabel(it)
                        }
                        add(
                            StatusBarCatalog.BATTERY_SEGMENTED_CHARGING_STYLE.dropdownItem(
                                value = chargingStyleLabels.getValue(state.batterySegmentedChargingStyle),
                                options = SegmentedChargingStyle.entries,
                                optionLabel = { chargingStyleLabels.getValue(it) },
                                onOptionSelected = onBatterySegmentedChargingStyleChanged
                            )
                        )
                    }
                    if (styleSpec.supportsBlink) {
                        add(
                            StatusBarCatalog.BATTERY_LOW_BLINK.switchItem(
                                checked = state.batteryLowBlinkEnabled,
                                onCheckedChange = onBatteryLowBlinkEnabledChanged
                            )
                        )
                        if (state.batteryLowBlinkEnabled) {
                            add(
                                StatusBarCatalog.BATTERY_LOW_BLINK_THRESHOLD.customItem(
                                    content = {
                                        ZToolSliderRow(
                                            title = stringResource(
                                                R.string.system_ui_status_bar_battery_low_blink_threshold_title
                                            ),
                                            summary = stringResource(
                                                R.string.system_ui_status_bar_battery_low_blink_threshold_summary
                                            ),
                                            value = state.batteryLowBlinkThreshold.toFloat(),
                                            onValueChange = { onBatteryLowBlinkThresholdChanged(it.roundToInt()) },
                                            valueRange = BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MIN_THRESHOLD.toFloat()..
                                                BatteryIndicatorPolicy.LOW_BATTERY_BLINK_MAX_THRESHOLD.toFloat(),
                                            valueText = String.format(Locale.US, "%d%%", state.batteryLowBlinkThreshold),
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                )
                            )
                        }
                    }
                    add(
                        StatusBarCatalog.BATTERY_EXTERNAL.switchItem(
                            summary = stringResource(
                                if (!styleSpec.supportsInnerPercent) {
                                    R.string.system_ui_status_bar_battery_external_segmented_summary
                                } else {
                                    R.string.system_ui_status_bar_syatus_battery_external_summary
                                }
                            ),
                            checked = state.batteryExternal,
                            onCheckedChange = onBatteryExternalChanged
                        )
                    )
                    add(
                        StatusBarCatalog.BATTERY_PERCENT_BOLD.switchItem(
                            checked = state.batteryPercentBold,
                            onCheckedChange = onBatteryPercentBoldChanged
                        )
                    )
                    add(
                        StatusBarCatalog.BATTERY_CHARGING_COLOR.switchItem(
                            checked = state.batteryChargingColor,
                            onCheckedChange = onBatteryChargingColorChanged
                        )
                    )
                    if (state.batteryChargingColor) {
                        add(
                            StatusBarCatalog.BATTERY_NORMAL_CHARGING_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_normal_charging_color_label),
                                        value = state.batteryNormalChargingColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.NORMAL_CHARGING, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.NORMAL_CHARGING) }
                                    )
                                }
                            )
                        )
                        add(
                            StatusBarCatalog.BATTERY_FAST_CHARGING_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_fast_charging_color_label),
                                        value = state.batteryFastChargingColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.FAST_CHARGING, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.FAST_CHARGING) }
                                    )
                                }
                            )
                        )
                    }
                    add(
                        StatusBarCatalog.BATTERY_PERFORMANCE_COLOR.switchItem(
                            checked = state.batteryPerformanceColor,
                            onCheckedChange = onBatteryPerformanceColorChanged
                        )
                    )
                    if (state.batteryPerformanceColor) {
                        add(
                            StatusBarCatalog.BATTERY_PERFORMANCE_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_performance_color_label),
                                        value = state.batteryPerformanceColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.PERFORMANCE, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.PERFORMANCE) }
                                    )
                                }
                            )
                        )
                    }
                    add(
                        StatusBarCatalog.BATTERY_LOW_COLOR.switchItem(
                            checked = state.batteryLowColorEnabled,
                            onCheckedChange = onBatteryLowColorEnabledChanged
                        )
                    )
                    if (state.batteryLowColorEnabled) {
                        add(
                            StatusBarCatalog.BATTERY_LOW_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_low_color_label),
                                        value = state.batteryLowColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.LOW_BATTERY, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.LOW_BATTERY) }
                                    )
                                }
                            )
                        )
                    }
                    add(
                        StatusBarCatalog.BATTERY_POWER_SAVE_COLOR.switchItem(
                            checked = state.batteryPowerSaveColorEnabled,
                            onCheckedChange = onBatteryPowerSaveColorEnabledChanged
                        )
                    )
                    if (state.batteryPowerSaveColorEnabled) {
                        add(
                            StatusBarCatalog.BATTERY_POWER_SAVE_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_power_save_color_label),
                                        value = state.batteryPowerSaveColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.POWER_SAVE, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.POWER_SAVE) }
                                    )
                                }
                            )
                        )
                    }
                    add(
                        StatusBarCatalog.BATTERY_HEALTH_FRAME_COLOR.switchItem(
                            checked = state.batteryHealthFrameColorEnabled,
                            onCheckedChange = onBatteryHealthFrameColorEnabledChanged
                        )
                    )
                    if (state.batteryHealthFrameColorEnabled) {
                        add(
                            StatusBarCatalog.BATTERY_HEALTH_FRAME_COLOR_VALUE.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_status_bar_battery_health_frame_color_label),
                                        value = state.batteryHealthFrameColorText,
                                        onValueChange = { onBatteryColorTextChanged(BatteryColorSlot.HEALTH_FRAME, it) },
                                        defaultColor = Color(BatteryIndicatorPolicy.COLOR_HEALTH_FRAME),
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        onEditingFinished = { onBatteryColorEditingFinished(BatteryColorSlot.HEALTH_FRAME) }
                                    )
                                }
                            )
                        )
                    }
                }
            }
        )
    )
}

@Composable
private fun chipsFilterSection(
    state: StatusBarSettingsUiState,
    onChipsFilterEnabledChanged: (Boolean) -> Unit,
    onChipsHideNotificationChanged: (Boolean) -> Unit,
    onChipsHideMediaChanged: (Boolean) -> Unit,
    onChipsHideChargingChanged: (Boolean) -> Unit,
    onChipsHideFlashlightChanged: (Boolean) -> Unit,
    onChipsHideBluetoothHeadsetChanged: (Boolean) -> Unit,
    onChipsHideWelcomeBackChanged: (Boolean) -> Unit,
    onChipsHideCallChanged: (Boolean) -> Unit,
    onChipsHideScreenRecordChanged: (Boolean) -> Unit,
    onChipsHideShareToAppChanged: (Boolean) -> Unit,
    onChipsHideCastToOtherDeviceChanged: (Boolean) -> Unit
): SettingSection = SettingSection(
    title = stringResource(R.string.system_ui_status_bar_chips_title),
    items = buildList {
        add(
            StatusBarCatalog.CHIPS_FILTER.switchItem(
                checked = state.chipsFilterEnabled,
                onCheckedChange = onChipsFilterEnabledChanged
            )
        )
        if (state.chipsFilterEnabled) {
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_notification_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_notification_summary,
                    checked = state.chipsHideNotification,
                    onCheckedChange = onChipsHideNotificationChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_NOTIFICATION.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_media_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_media_summary,
                    checked = state.chipsHideMedia,
                    onCheckedChange = onChipsHideMediaChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_MEDIA.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_charging_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_charging_summary,
                    checked = state.chipsHideCharging,
                    onCheckedChange = onChipsHideChargingChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_CHARGING.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_flashlight_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_flashlight_summary,
                    checked = state.chipsHideFlashlight,
                    onCheckedChange = onChipsHideFlashlightChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_FLASHLIGHT.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_summary,
                    checked = state.chipsHideBluetoothHeadset,
                    onCheckedChange = onChipsHideBluetoothHeadsetChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_BLUETOOTH_HEADSET.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_welcome_back_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_welcome_back_summary,
                    checked = state.chipsHideWelcomeBack,
                    onCheckedChange = onChipsHideWelcomeBackChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_WELCOME_BACK.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_call_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_call_summary,
                    checked = state.chipsHideCall,
                    onCheckedChange = onChipsHideCallChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_CALL.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_screen_record_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_screen_record_summary,
                    checked = state.chipsHideScreenRecord,
                    onCheckedChange = onChipsHideScreenRecordChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_SCREEN_RECORD.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_share_to_app_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_share_to_app_summary,
                    checked = state.chipsHideShareToApp,
                    onCheckedChange = onChipsHideShareToAppChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_SHARE_TO_APP.id
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_summary,
                    checked = state.chipsHideCastToOtherDevice,
                    onCheckedChange = onChipsHideCastToOtherDeviceChanged,
                    key = StatusBarCatalog.CHIPS_HIDE_CAST_TO_OTHER_DEVICE.id
                )
            )
        }
    }
)

@Composable
private fun chipFilterSwitch(
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    key: String
): SettingItem.Switch = SettingItem.Switch(
    title = stringResource(titleRes),
    summary = stringResource(summaryRes),
    checked = checked,
    onCheckedChange = onCheckedChange,
    key = key
)

@Composable
private fun batteryStyleLabel(style: BatteryIndicatorStyle): String = when (style) {
    BatteryIndicatorStyle.DEFAULT_FRAMED ->
        stringResource(R.string.system_ui_status_bar_battery_style_default_framed_name)
    BatteryIndicatorStyle.FRAMELESS ->
        stringResource(R.string.system_ui_status_bar_battery_style_frameless_name)
    BatteryIndicatorStyle.IOS_STYLE ->
        stringResource(R.string.system_ui_status_bar_battery_style_ios_style_name)
    BatteryIndicatorStyle.VERTICAL ->
        stringResource(R.string.system_ui_status_bar_battery_style_vertical_name)
    BatteryIndicatorStyle.RING ->
        stringResource(R.string.system_ui_status_bar_battery_style_ring_name)
    BatteryIndicatorStyle.PIE ->
        stringResource(R.string.system_ui_status_bar_battery_style_pie_name)
    BatteryIndicatorStyle.SEGMENTED ->
        stringResource(R.string.system_ui_status_bar_battery_style_segmented_name)
    BatteryIndicatorStyle.CAMERA_SEGMENTED ->
        stringResource(R.string.system_ui_status_bar_battery_style_camera_segmented_name)
}

@Composable
private fun segmentedChargingStyleLabel(style: SegmentedChargingStyle): String = when (style) {
    SegmentedChargingStyle.FILL_FROM_EMPTY ->
        stringResource(R.string.system_ui_status_bar_battery_segmented_charging_fill_from_empty_name)
    SegmentedChargingStyle.BLINK_CURRENT ->
        stringResource(R.string.system_ui_status_bar_battery_segmented_charging_blink_current_name)
}

@Composable
private fun BatteryStylePreviewIcon(
    style: BatteryIndicatorStyle,
    segmentedClassicColor: Boolean = true
) {
    val density = LocalDensity.current.density
    val useDarkGlyph = LocalContentColor.current.luminance() < 0.5f
    val drawable = remember(density, style, useDarkGlyph, segmentedClassicColor) {
        ZToolBatteryDrawable(
            density = density,
            state = BatteryIndicatorState(
                level = BATTERY_STYLE_PREVIEW_LEVEL,
                isBlackTheme = useDarkGlyph,
                systemShowPercent = false
            ),
            options = BatteryIndicatorOptions(
                enabled = true,
                externalPercent = true,
                chargingColor = false,
                style = style,
                segmentedClassicColor = segmentedClassicColor
            )
        )
    }
    Canvas(
        modifier = Modifier
            .size(width = 34.dp, height = 22.dp)
            .clipToBounds()
    ) {
        val targetGlyphHeight = size.height * PREVIEW_GLYPH_HEIGHT_FILL
        val scaleByHeight =
            targetGlyphHeight / (drawable.viewportHeight * drawable.previewGlyphHeightFraction)
        val scaleByWidth = size.width / drawable.viewportWidth
        val scale = min(scaleByHeight, scaleByWidth)
        val virtualWidth = (drawable.viewportWidth * scale).roundToInt()
        val virtualHeight = (drawable.viewportHeight * scale).roundToInt()
        val left = ((size.width - virtualWidth) / 2f).roundToInt()
        val top = ((size.height - virtualHeight) / 2f).roundToInt()
        drawable.setBounds(left, top, left + virtualWidth, top + virtualHeight)
        drawIntoCanvas { canvas ->
            drawable.draw(canvas.nativeCanvas)
        }
    }
}

private const val BATTERY_STYLE_PREVIEW_LEVEL = 72
private const val PREVIEW_GLYPH_HEIGHT_FILL = 0.90f

@Composable
private fun FormatHelpDialog(
    onDismiss: () -> Unit,
    onCopyExample: () -> Unit
) {
    ZToolQuickHelpDialog(
        title = stringResource(R.string.system_ui_status_bar_clock_format_help_title),
        summary = stringResource(R.string.system_ui_status_bar_clock_format_quick_help_summary),
        quickLabel = stringResource(R.string.common_quick_help_lookup_title),
        examplesLabel = stringResource(R.string.common_quick_help_examples_title),
        items = listOf(
            QuickHelpItem("HH", stringResource(R.string.system_ui_status_bar_format_help_hour_24)),
            QuickHelpItem("mm", stringResource(R.string.system_ui_status_bar_format_help_minute)),
            QuickHelpItem("ss", stringResource(R.string.system_ui_status_bar_format_help_second)),
            QuickHelpItem("E", stringResource(R.string.system_ui_common_format_help_weekday)),
            QuickHelpItem("N", stringResource(R.string.system_ui_common_format_help_lunar_date)),
            QuickHelpItem("T", stringResource(R.string.system_ui_status_bar_format_help_period))
        ),
        examples = listOf(
            QuickHelpExample(
                stringResource(R.string.system_ui_status_bar_format_help_clock_pattern_short),
                stringResource(R.string.system_ui_status_bar_format_help_clock_example_short)
            ),
            QuickHelpExample(
                stringResource(R.string.system_ui_status_bar_format_help_clock_pattern_seconds),
                stringResource(R.string.system_ui_status_bar_format_help_clock_example_seconds)
            ),
            QuickHelpExample(
                stringResource(R.string.system_ui_status_bar_format_help_clock_pattern_lunar),
                stringResource(R.string.system_ui_status_bar_format_help_clock_example_lunar)
            )
        ),
        note = stringResource(R.string.system_ui_status_bar_clock_format_quick_help_note),
        onDismiss = onDismiss,
        onCopyExample = onCopyExample,
        copyButtonText = stringResource(R.string.system_ui_common_copy_example_button),
        confirmButtonText = stringResource(R.string.common_confirm)
    )
}

private fun formatRefreshIntervalNumber(seconds: Float): String {
    val rounded = (seconds * 10f).roundToInt() / 10f
    return if (rounded % 1f == 0f) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

@Composable
private fun NetworkSpeedRefreshIntervalDialog(
    initialSeconds: Float,
    onConfirm: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val options = StatusBarSettingsRepository.REFRESH_INTERVAL_OPTIONS
    val initialIndex = remember(initialSeconds) {
        options.indices.minByOrNull { abs(options[it] - initialSeconds) } ?: 0
    }
    var selectedIndex by remember(initialIndex) { mutableIntStateOf(initialIndex) }
    val selectedSeconds = options[selectedIndex]
    val colorScheme = LocalZToolColorScheme.current
    val wheelLabels = options.map { seconds ->
        stringResource(
            R.string.system_ui_status_bar_network_refresh_seconds_label,
            formatRefreshIntervalNumber(seconds)
        )
    }
    val presets = listOf(0.5f, 1.0f, 3.0f, 10.0f, 60.0f).map { seconds ->
        seconds to stringResource(
            R.string.system_ui_status_bar_network_refresh_seconds_label,
            formatRefreshIntervalNumber(seconds)
        )
    }

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.system_ui_status_bar_network_refresh_interval_title)) },
        confirmButton = {
            ZToolTextButton(
                onClick = { onConfirm(selectedSeconds) },
                text = stringResource(R.string.common_confirm)
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_cancel),
                isPrimary = false
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.system_ui_status_bar_network_refresh_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                ZToolWheelPresetChips(
                    presets = presets,
                    selectedValue = selectedSeconds,
                    onSelect = { preset ->
                        val nextIdx = options.indexOfFirst { abs(it - preset) < 0.01f }
                        if (nextIdx >= 0) selectedIndex = nextIdx
                    }
                )
                ZToolWheelPicker(
                    items = wheelLabels,
                    selectedIndex = selectedIndex,
                    onSelectedIndexChange = { selectedIndex = it },
                    contentDescription = stringResource(R.string.system_ui_status_bar_network_refresh_interval_title),
                    modifier = Modifier.fillMaxWidth()
                )
            }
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

