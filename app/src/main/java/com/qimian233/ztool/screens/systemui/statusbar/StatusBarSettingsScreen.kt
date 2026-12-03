package com.qimian233.ztool.screens.systemui.statusbar

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.remember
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
import kotlin.math.min
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.components.QuickHelpExample
import com.qimian233.ztool.ui.components.QuickHelpItem
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolQuickHelpDialog
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolSliderRow
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTextInputRow
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.viewmodel.BatteryColorSlot
import com.qimian233.ztool.viewmodel.StatusBarSettingsUiState
import com.qimian233.ztool.viewmodel.StatusBarSettingsViewModel
import java.util.Locale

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
            onNetworkSpeedRefreshIntervalChanged = viewModel::setNetworkSpeedRefreshInterval,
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
    onNetworkSpeedRefreshIntervalChanged: (Float) -> Unit,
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
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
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
                        onNetworkSpeedRefreshIntervalChanged = onNetworkSpeedRefreshIntervalChanged,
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
    onNetworkSpeedRefreshIntervalChanged: (Float) -> Unit,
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
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_display_seconds_title),
                        checked = state.displaySeconds,
                        onCheckedChange = onDisplaySecondsChanged,
                        key = "status_bar_display_seconds"
                    )
                )
                if (state.displaySeconds && !state.customClock) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_display_seconds_long_press_title),
                            summary = stringResource(R.string.system_ui_status_bar_display_seconds_long_press_summary),
                            checked = state.displaySecondsLongPressToggle,
                            onCheckedChange = onDisplaySecondsLongPressToggleChanged,
                            key = "status_bar_display_seconds_long_press_toggle"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_clock_red_one_title),
                        summary = stringResource(R.string.system_ui_status_bar_clock_red_one_summary),
                        checked = state.clockRedOneHour,
                        onCheckedChange = onClockRedOneHourChanged,
                        key = "status_bar_clock_red_one"
                    )
                )
                add(
                    SettingItem.Custom(
                        content = {
                            ZToolSwitchRow(
                                title = stringResource(R.string.system_ui_status_bar_custom_clock_title),
                                checked = state.customClock,
                                onCheckedChange = onCustomClockChanged
                            )
                            if (state.customClock) {
                                IconButton(
                                    onClick = onShowFormatHelp,
                                    modifier = Modifier.padding(start = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = ZToolIcons.Info,
                                        contentDescription = null,
                                        tint = LocalZToolColorScheme.current.onSurfaceVariant
                                    )
                                }
                                CustomClockConfig(
                                    clockFormat = state.clockFormat,
                                    clockPreview = state.clockPreview,
                                    onClockFormatChanged = onClockFormatChanged,
                                    onSaveClockFormat = onSaveClockFormat
                                )
                            }
                        },
                        key = "status_bar_custom_clock"
                    )
                )
                if (state.customClock) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_text_size_title),
                            checked = state.textSizeEnabled,
                            onCheckedChange = onTextSizeEnabledChanged,
                            key = "status_bar_clock_text_size"
                        )
                    )
                }
                if (state.textSizeEnabled) {
                    add(
                        SettingItem.Custom(
                            key = "dyn_status_bar_clock_text_size_slider",
                            content = {
                                ClockFormatSlider(
                                    value = state.textSize,
                                    valueText = stringResource(R.string.system_ui_common_sp_unit, state.textSize),
                                    valueRange = 10f..30f,
                                    steps = 39,
                                    onValueChanged = onTextSizeChanged
                                )
                            }
                        )
                    )
                }
                if (state.customClock) {
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_letter_spacing_title),
                            checked = state.letterSpacingEnabled,
                            onCheckedChange = onLetterSpacingEnabledChanged,
                            key = "status_bar_clock_letter_spacing"
                        )
                    )
                }
                if (state.letterSpacingEnabled) {
                    add(
                        SettingItem.Custom(
                            key = "dyn_status_bar_clock_letter_spacing_slider",
                            content = {
                                ClockFormatSlider(
                                    value = state.letterSpacing,
                                    valueText = "%.1f".format(state.letterSpacing),
                                    valueRange = 0f..2f,
                                    steps = 19,
                                    onValueChanged = onLetterSpacingChanged
                                )
                            }
                        )
                    )
                }
                if (state.customClock) {
                    add(
                        SettingItem.Custom(
                            key = "status_bar_clock_text_bold",
                            content = {
                                ZToolSwitchRow(
                                    title = stringResource(R.string.system_ui_status_bar_text_bold_title),
                                    summary = null,
                                    checked = state.textBold,
                                    onCheckedChange = onTextBoldChanged
                                )
                            }
                        )
                    )
                    add(
                        SettingItem.Custom(
                            key = "status_bar_clock_text_color",
                            content = {
                                ZToolSwitchRow(
                                    title = stringResource(R.string.system_ui_status_bar_text_color_title),
                                    summary = if (state.clockRedOneHour) {
                                        stringResource(R.string.system_ui_status_bar_text_color_disabled_by_red_one_summary)
                                    } else {
                                        "#%08X".format(state.textColor)
                                    },
                                    checked = state.textColorEnabled,
                                    onCheckedChange = onTextColorEnabledChanged,
                                    enabled = !state.clockRedOneHour
                                )
                                if (state.textColorEnabled) {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(R.string.system_ui_common_select_font_color_title),
                                        value = state.textColorText,
                                        onValueChange = onClockTextColorChanged,
                                        defaultText = "FFFFFFFF",
                                        summary = stringResource(R.string.system_ui_common_custom_qs_active_color_summary),
                                        errorText = stringResource(R.string.system_ui_common_argb_color_input_error),
                                        enabled = !state.clockRedOneHour,
                                        onEditingFinished = onClockTextColorEditingFinished
                                    )
                                }
                            }
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_notification_settings_title),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_notification_icon_limit_title),
                        checked = state.notificationIconLimitEnabled,
                        onCheckedChange = onNotificationIconLimitEnabledChanged,
                        key = "status_bar_notification_icon_limit"
                    )
                )
                if (state.notificationIconLimitEnabled) {
                    add(
                        SettingItem.Dropdown(
                            label = stringResource(R.string.system_ui_status_bar_notification_icon_limit_count_label),
                            value = stringResource(
                                R.string.system_ui_status_bar_notification_icon_number_to_show,
                                state.notificationIconLimitOption
                            ),
                            options = stringArrayResource(R.array.notify_num_size_options).toList(),
                            optionLabel = { it },
                            onOptionSelected = onNotificationIconLimitChanged,
                            key = "status_bar_notification_icon_limit_count"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_notification_overflow_dot_title),
                        summary = stringResource(R.string.system_ui_status_bar_notification_overflow_dot_summary),
                        checked = state.hideNotificationOverflowDot,
                        onCheckedChange = onNotificationOverflowDotChanged,
                        key = "status_bar_notification_overflow_dot"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_notification_icon_native_title),
                        summary = stringResource(R.string.system_ui_status_bar_notification_icon_native_summary),
                        checked = state.nativeNotificationIcon,
                        onCheckedChange = onNativeNotificationIconChanged,
                        maxSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM,
                        key = "status_bar_notification_icon_native"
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
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_network_size_title),
                        summary = stringResource(R.string.system_ui_status_bar_network_size_summary),
                        checked = state.networkSpeedSize,
                        onCheckedChange = onNetworkSpeedSizeChanged,
                        key = "status_bar_network_size"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_network_size_double_layer),
                        summary = stringResource(R.string.system_ui_status_bar_network_size_double_layer_summary),
                        checked = state.networkSpeedDoubleLayer,
                        onCheckedChange = onNetworkSpeedDoubleLayerChanged,
                        key = "status_bar_network_size_double_layer"
                    )
                )
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_network_refresh_title),
                        summary = stringResource(R.string.system_ui_status_bar_network_refresh_summary),
                        checked = state.networkSpeedRefreshEnabled,
                        onCheckedChange = onNetworkSpeedRefreshEnabledChanged,
                        key = "status_bar_network_refresh"
                    )
                )
                if (state.networkSpeedRefreshEnabled) {
                    add(
                        SettingItem.Custom(
                            content = {
                                ZToolSliderRow(
                                    title = stringResource(R.string.system_ui_status_bar_network_refresh_interval_title),
                                    value = state.networkSpeedRefreshInterval,
                                    onValueChange = onNetworkSpeedRefreshIntervalChanged,
                                    valueRange = 0.5f..10f,
                                    steps = 18,
                                    valueText = String.format(Locale.US, "%.1f s", state.networkSpeedRefreshInterval),
                                    horizontalPadding = 24.dp,
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            },
                            key = "status_bar_network_refresh_interval"
                        )
                    )
                }
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_network_hide_slow_title),
                        checked = state.networkSpeedHideSlow,
                        onCheckedChange = onNetworkSpeedHideSlowChanged,
                        key = "status_bar_network_hide_slow"
                    )
                )
                if (state.networkSpeedHideSlow) {
                    add(
                        SettingItem.Custom(
                            content = {
                                ZToolSliderRow(
                                    title = stringResource(R.string.system_ui_status_bar_network_hide_threshold_title),
                                    value = state.networkSpeedHideThreshold,
                                    onValueChange = onNetworkSpeedHideThresholdChanged,
                                    valueRange = 0f..100f,
                                    steps = 19,
                                    valueText = String.format(Locale.US, "%.0f KB/s", state.networkSpeedHideThreshold),
                                    horizontalPadding = 24.dp,
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            },
                            key = "status_bar_network_hide_threshold"
                        )
                    )
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_network_hide_both_title),
                            summary = stringResource(R.string.system_ui_status_bar_network_hide_both_summary),
                            checked = state.networkSpeedHideBoth,
                            onCheckedChange = onNetworkSpeedHideBothChanged,
                            key = "status_bar_network_hide_both"
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_status_bar_battery_title),
            items = buildList {
                add(
                    SettingItem.Switch(
                        title = stringResource(R.string.system_ui_status_bar_battery_indicator_title),
                        summary = stringResource(R.string.system_ui_status_bar_battery_indicator_summary),
                        checked = state.batteryIndicatorEnabled,
                        onCheckedChange = onBatteryIndicatorEnabledChanged,
                        key = "status_bar_battery_indicator"
                    )
                )
                if (state.batteryIndicatorEnabled) {
                    val styleLabels = BatteryIndicatorStyle.entries.associateWith {
                        batteryStyleLabel(it)
                    }
                    add(
                        SettingItem.Dropdown(
                            label = stringResource(R.string.system_ui_status_bar_battery_style_label),
                            summary = stringResource(R.string.system_ui_status_bar_battery_style_summary),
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
                            onOptionSelected = onBatteryStyleChanged,
                            key = "status_bar_battery_style"
                        )
                    )
                    if (state.batteryStyle == BatteryIndicatorStyle.SEGMENTED) {
                        add(
                            SettingItem.Switch(
                                title = stringResource(R.string.system_ui_status_bar_battery_segmented_classic_color_title),
                                summary = stringResource(R.string.system_ui_status_bar_battery_segmented_classic_color_summary),
                                checked = state.batterySegmentedClassicColor,
                                onCheckedChange = onBatterySegmentedClassicColorChanged,
                                key = "status_bar_battery_segmented_classic_color"
                            )
                        )
                        val chargingStyleLabels = SegmentedChargingStyle.entries.associateWith {
                            segmentedChargingStyleLabel(it)
                        }
                        add(
                            SettingItem.Dropdown(
                                label = stringResource(R.string.system_ui_status_bar_battery_segmented_charging_style_label),
                                summary = stringResource(R.string.system_ui_status_bar_battery_segmented_charging_style_summary),
                                value = chargingStyleLabels.getValue(state.batterySegmentedChargingStyle),
                                options = SegmentedChargingStyle.entries,
                                optionLabel = { chargingStyleLabels.getValue(it) },
                                onOptionSelected = onBatterySegmentedChargingStyleChanged,
                                key = "status_bar_battery_segmented_charging_style"
                            )
                        )
                    }
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_syatus_battery_external_title),
                            summary = stringResource(
                                if (state.batteryStyle == BatteryIndicatorStyle.SEGMENTED) {
                                    R.string.system_ui_status_bar_battery_external_segmented_summary
                                } else {
                                    R.string.system_ui_status_bar_syatus_battery_external_summary
                                }
                            ),
                            checked = state.batteryExternal,
                            onCheckedChange = onBatteryExternalChanged,
                            key = "status_bar_battery_external"
                        )
                    )
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_percent_bold_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_percent_bold_summary),
                            checked = state.batteryPercentBold,
                            onCheckedChange = onBatteryPercentBoldChanged,
                            key = "status_bar_battery_percent_bold"
                        )
                    )
                    add(
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_charging_color_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_charging_color_summary),
                            checked = state.batteryChargingColor,
                            onCheckedChange = onBatteryChargingColorChanged,
                            key = "status_bar_battery_charging_color"
                        )
                    )
                    if (state.batteryChargingColor) {
                        add(
                            SettingItem.Custom(
                                key = "status_bar_battery_normal_charging_color_value",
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
                            SettingItem.Custom(
                                key = "status_bar_battery_fast_charging_color_value",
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
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_performance_color_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_performance_color_summary),
                            checked = state.batteryPerformanceColor,
                            onCheckedChange = onBatteryPerformanceColorChanged,
                            key = "status_bar_battery_performance_color"
                        )
                    )
                    if (state.batteryPerformanceColor) {
                        add(
                            SettingItem.Custom(
                                key = "status_bar_battery_performance_color_value",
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
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_low_color_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_low_color_summary),
                            checked = state.batteryLowColorEnabled,
                            onCheckedChange = onBatteryLowColorEnabledChanged,
                            key = "status_bar_battery_low_color"
                        )
                    )
                    if (state.batteryLowColorEnabled) {
                        add(
                            SettingItem.Custom(
                                key = "status_bar_battery_low_color_value",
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
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_power_save_color_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_power_save_color_summary),
                            checked = state.batteryPowerSaveColorEnabled,
                            onCheckedChange = onBatteryPowerSaveColorEnabledChanged,
                            key = "status_bar_battery_power_save_color"
                        )
                    )
                    if (state.batteryPowerSaveColorEnabled) {
                        add(
                            SettingItem.Custom(
                                key = "status_bar_battery_power_save_color_value",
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
                        SettingItem.Switch(
                            title = stringResource(R.string.system_ui_status_bar_battery_health_frame_color_title),
                            summary = stringResource(R.string.system_ui_status_bar_battery_health_frame_color_summary),
                            checked = state.batteryHealthFrameColorEnabled,
                            onCheckedChange = onBatteryHealthFrameColorEnabledChanged,
                            key = "status_bar_battery_health_frame_color"
                        )
                    )
                    if (state.batteryHealthFrameColorEnabled) {
                        add(
                            SettingItem.Custom(
                                key = "status_bar_battery_health_frame_color_value",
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
            SettingItem.Switch(
                title = stringResource(R.string.system_ui_status_bar_chips_filter_title),
                summary = stringResource(R.string.system_ui_status_bar_chips_filter_summary),
                checked = state.chipsFilterEnabled,
                onCheckedChange = onChipsFilterEnabledChanged,
                key = "status_bar_chips_filter"
            )
        )
        if (state.chipsFilterEnabled) {
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_notification_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_notification_summary,
                    checked = state.chipsHideNotification,
                    onCheckedChange = onChipsHideNotificationChanged,
                    key = "status_bar_chips_hide_notification"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_media_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_media_summary,
                    checked = state.chipsHideMedia,
                    onCheckedChange = onChipsHideMediaChanged,
                    key = "status_bar_chips_hide_media"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_charging_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_charging_summary,
                    checked = state.chipsHideCharging,
                    onCheckedChange = onChipsHideChargingChanged,
                    key = "status_bar_chips_hide_charging"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_flashlight_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_flashlight_summary,
                    checked = state.chipsHideFlashlight,
                    onCheckedChange = onChipsHideFlashlightChanged,
                    key = "status_bar_chips_hide_flashlight"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_summary,
                    checked = state.chipsHideBluetoothHeadset,
                    onCheckedChange = onChipsHideBluetoothHeadsetChanged,
                    key = "status_bar_chips_hide_bluetooth_headset"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_welcome_back_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_welcome_back_summary,
                    checked = state.chipsHideWelcomeBack,
                    onCheckedChange = onChipsHideWelcomeBackChanged,
                    key = "status_bar_chips_hide_welcome_back"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_call_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_call_summary,
                    checked = state.chipsHideCall,
                    onCheckedChange = onChipsHideCallChanged,
                    key = "status_bar_chips_hide_call"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_screen_record_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_screen_record_summary,
                    checked = state.chipsHideScreenRecord,
                    onCheckedChange = onChipsHideScreenRecordChanged,
                    key = "status_bar_chips_hide_screen_record"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_share_to_app_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_share_to_app_summary,
                    checked = state.chipsHideShareToApp,
                    onCheckedChange = onChipsHideShareToAppChanged,
                    key = "status_bar_chips_hide_share_to_app"
                )
            )
            add(
                chipFilterSwitch(
                    titleRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_title,
                    summaryRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_summary,
                    checked = state.chipsHideCastToOtherDevice,
                    onCheckedChange = onChipsHideCastToOtherDeviceChanged,
                    key = "status_bar_chips_hide_cast_to_other_device"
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
private fun CustomClockConfig(
    clockFormat: String,
    clockPreview: String,
    onClockFormatChanged: (String) -> Unit,
    onSaveClockFormat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZToolTextInputRow(
                value = clockFormat,
                onValueChange = onClockFormatChanged,
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.system_ui_status_bar_clock_format_hint),
                singleLine = true,
                horizontalPadding = 0.dp
            )
            Spacer(modifier = Modifier.width(16.dp))
            ZToolButton(onClick = onSaveClockFormat) {
                Text(stringResource(R.string.system_ui_common_save))
            }
        }
        Text(
            text = clockPreview,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalZToolColorScheme.current.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
/**
 * Slider-only body for the clock format sub-rows; the enabling switch is a separate
 * SettingItem.Switch so the row heights stay under the shared funnel's control.
 */
private fun ClockFormatSlider(
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChanged: (Float) -> Unit
) {
    ZToolSliderRow(
        value = value,
        valueText = valueText,
        onValueChange = onValueChanged,
        valueRange = valueRange,
        steps = steps
    )
}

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

