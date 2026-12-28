package com.qimian233.ztool.screens.mobiledesktop

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.qimian233.ztool.data.mobiledesktop.MobileDesktopRestartResult
import com.qimian233.ztool.data.mobiledesktop.MobileDesktopSettingsRepository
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
import com.qimian233.ztool.ui.components.ZToolWheelPicker
import com.qimian233.ztool.ui.components.ZToolWheelPresetChips
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.MobileDesktopSettingsUiState
import com.qimian233.ztool.viewmodel.MobileDesktopSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.splitSwitchItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object MobileDesktopCatalog : ScreenCatalog(
    route = FeatureDestination.MobileDesktop.route,
    groupTitleRes = R.string.mobile_desktop_app_name,
    requiresPackage = ScopeKeys.MOBILE_DESKTOP.packageName
) {
    val SKIP_NEARBY_EXPOSURE_WARN = prefRow(
        pref = PreferenceKeys.BYPASS_SHARE_WARNING,
        titleRes = R.string.mobile_desktop_skip_nearby_exposure_warn,
        summaryRes = R.string.mobile_desktop_skip_nearby_exposure_warn_summary
    )
    val AUTO_ACCEPT_FILE_TRANSFER = prefRow(
        pref = PreferenceKeys.AUTO_ACCEPT_FILE_TRANSFER,
        titleRes = R.string.mobile_desktop_auto_accept_file_transfer,
        summaryRes = R.string.mobile_desktop_auto_accept_file_transfer_summary
    )
    val DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN = prefRow(
        pref = PreferenceKeys.DISABLE_NEARBY_SHARE_COUNTDOWN,
        titleRes = R.string.mobile_desktop_disable_nearby_share_auto_shutdown_title,
        summaryRes = R.string.mobile_desktop_disable_nearby_share_auto_shutdown_summary,
        keywords = listOf("自动关闭时间", "自动关闭", "超时", "时长", "倒计时", "auto-off", "timeout")
    )
}

@Composable
fun MobileDesktopSettingsRoute(
    title: String,
    packageName: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("MobileDesktopSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            MobileDesktopSettingsViewModelFactory(
                MobileDesktopSettingsRepository(context.applicationContext)
            )
        )[MobileDesktopSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()
    var showAutoOffDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        MobileDesktopSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRestart = viewModel::showRestartConfirmDialog,
            onSkipExposeChanged = viewModel::setSkipExposeWarn,
            onAutoAcceptFileTransferChanged = viewModel::setAutoAcceptFileTransfer,
            onDisableNearbyShareAutoShutdownChanged = viewModel::setDisableNearbyShareAutoShutdown,
            onOpenAutoOffDialog = { showAutoOffDialog = true },
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    if (showAutoOffDialog) {
        NearbyShareAutoOffDialog(
            initialMinutes = uiState.nearbyShareAutoOffMinutes,
            onConfirm = { minutes ->
                showAutoOffDialog = false
                viewModel.saveNearbyShareAutoOffMinutes(minutes)
            },
            onDismiss = { showAutoOffDialog = false }
        )
    }

    if (uiState.showRestartConfirmDialog) {
        val restartWarnString = stringResource(R.string.common_restart_fail)
        RestartConfirmDialog(
            packageName = packageName,
            onConfirm = {
                viewModel.restartScope { result ->
                    when (result) {
                        MobileDesktopRestartResult.Success -> {
                            Toast.makeText(context, R.string.common_restart_success, Toast.LENGTH_SHORT).show()
                        }
                        is MobileDesktopRestartResult.Failure -> {
                            Toast.makeText(
                                context,
                                restartWarnString + result.error,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            onDismiss = viewModel::dismissRestartConfirmDialog
        )
    }
}

private class MobileDesktopSettingsViewModelFactory(
    private val repository: MobileDesktopSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MobileDesktopSettingsViewModel::class.java)) {
            return MobileDesktopSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun MobileDesktopSettingsScreen(
    title: String,
    state: MobileDesktopSettingsUiState,
    onSkipExposeChanged: (Boolean) -> Unit,
    onAutoAcceptFileTransferChanged: (Boolean) -> Unit,
    onDisableNearbyShareAutoShutdownChanged: (Boolean) -> Unit,
    onOpenAutoOffDialog: () -> Unit,
    onBack: () -> Unit,
    onRestart: () -> Unit,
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
                icon = { Icon(imageVector = ZToolIcons.Refresh, contentDescription = null) },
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
                    sections = listOf(
                        SettingSection(
                            title = stringResource(R.string.mobile_desktop_super_connect_scope_title),
                            items = buildList {
                                add(
                                    MobileDesktopCatalog.SKIP_NEARBY_EXPOSURE_WARN.switchItem(
                                        checked = state.skipExposeWarn,
                                        onCheckedChange = onSkipExposeChanged
                                    )
                                )
                                add(
                                    MobileDesktopCatalog.AUTO_ACCEPT_FILE_TRANSFER.switchItem(
                                        checked = state.autoAcceptFileTransfer,
                                        onCheckedChange = onAutoAcceptFileTransferChanged
                                    )
                                )
                                add(
                                    MobileDesktopCatalog.DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN.splitSwitchItem(
                                        checked = state.disableNearbyShareAutoShutdown,
                                        onCheckedChange = onDisableNearbyShareAutoShutdownChanged,
                                        onClick = onOpenAutoOffDialog,
                                        summary = if (state.disableNearbyShareAutoShutdown) {
                                            formatNearbyShareAutoOffDuration(state.nearbyShareAutoOffMinutes)
                                        } else {
                                            stringResource(
                                                R.string.mobile_desktop_disable_nearby_share_auto_shutdown_summary
                                            )
                                        }
                                    )
                                )
                            }
                        )
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun formatNearbyShareAutoOffDuration(totalMinutes: Int): String {
    if (totalMinutes <= 0) {
        return stringResource(R.string.mobile_desktop_nearby_share_auto_off_never_label)
    }
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(
            R.string.mobile_desktop_nearby_share_auto_off_hours_minutes_label,
            hours,
            minutes
        )
        hours > 0 -> stringResource(
            R.string.mobile_desktop_nearby_share_auto_off_hours_label,
            hours
        )
        else -> stringResource(
            R.string.mobile_desktop_nearby_share_auto_off_minutes_label,
            minutes
        )
    }
}

@Composable
private fun NearbyShareAutoOffDialog(
    initialMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val clampedInitial = initialMinutes.coerceIn(
        MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MIN,
        MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MAX
    )
    var selectedHours by remember(clampedInitial) { mutableIntStateOf(clampedInitial / 60) }
    var selectedMinutes by remember(clampedInitial) { mutableIntStateOf(clampedInitial % 60) }
    val totalMinutes = selectedHours * 60 + selectedMinutes
    val colorScheme = LocalZToolColorScheme.current
    val hourUnitLabel = stringResource(R.string.mobile_desktop_nearby_share_auto_off_hour_unit_label)
    val minuteUnitLabel = stringResource(R.string.mobile_desktop_nearby_share_auto_off_minute_unit_label)
    val hourItems = remember { (0..MobileDesktopSettingsRepository.AUTO_OFF_MAX_HOURS).map(Int::toString) }
    val minuteItems = remember { (0..59).map { it.toString().padStart(2, '0') } }
    val presets = listOf(
        0 to stringResource(R.string.mobile_desktop_nearby_share_auto_off_never_label),
        30 to stringResource(R.string.mobile_desktop_nearby_share_auto_off_minutes_label, 30),
        60 to stringResource(R.string.mobile_desktop_nearby_share_auto_off_hours_label, 1),
        240 to stringResource(R.string.mobile_desktop_nearby_share_auto_off_hours_label, 4),
        720 to stringResource(R.string.mobile_desktop_nearby_share_auto_off_hours_label, 12)
    )

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mobile_desktop_nearby_share_auto_off_minutes_title)) },
        confirmButton = {
            ZToolTextButton(
                onClick = { onConfirm(totalMinutes) },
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
                    text = stringResource(R.string.mobile_desktop_nearby_share_auto_off_minutes_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                ZToolWheelPresetChips(
                    presets = presets,
                    selectedValue = totalMinutes,
                    onSelect = { preset ->
                        selectedHours = preset / 60
                        selectedMinutes = preset % 60
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = hourUnitLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ZToolWheelPicker(
                            items = hourItems,
                            selectedIndex = selectedHours,
                            onSelectedIndexChange = { nextHours ->
                                selectedHours = nextHours
                                if (nextHours >= MobileDesktopSettingsRepository.AUTO_OFF_MAX_HOURS) {
                                    selectedMinutes = 0
                                }
                            },
                            contentDescription = hourUnitLabel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = minuteUnitLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ZToolWheelPicker(
                            items = minuteItems,
                            selectedIndex = selectedMinutes,
                            onSelectedIndexChange = { nextMinutes ->
                                selectedMinutes = nextMinutes
                            },
                            contentDescription = minuteUnitLabel,
                            enabled = selectedHours < MobileDesktopSettingsRepository.AUTO_OFF_MAX_HOURS,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun RestartConfirmDialog(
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
