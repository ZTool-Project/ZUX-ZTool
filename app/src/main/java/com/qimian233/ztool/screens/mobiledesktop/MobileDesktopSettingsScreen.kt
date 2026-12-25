package com.qimian233.ztool.screens.mobiledesktop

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
import com.qimian233.ztool.viewmodel.MobileDesktopSettingsUiState
import com.qimian233.ztool.viewmodel.MobileDesktopSettingsViewModel
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem
import kotlin.math.roundToInt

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
        summaryRes = R.string.mobile_desktop_disable_nearby_share_auto_shutdown_summary
    )
    val NEARBY_SHARE_AUTO_OFF_MINUTES = prefRow(
        pref = PreferenceKeys.NEARBY_SHARE_AUTO_OFF_MINUTES,
        titleRes = R.string.mobile_desktop_nearby_share_auto_off_minutes_title,
        summaryRes = R.string.mobile_desktop_nearby_share_auto_off_minutes_summary,
        parent = DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN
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
            onNearbyShareAutoOffMinutesChanged = viewModel::setNearbyShareAutoOffMinutes,
            onNearbyShareAutoOffMinutesCommit = viewModel::commitNearbyShareAutoOffMinutes,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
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
    onNearbyShareAutoOffMinutesChanged: (Int) -> Unit,
    onNearbyShareAutoOffMinutesCommit: () -> Unit,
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
                                    MobileDesktopCatalog.DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN.switchItem(
                                        checked = state.disableNearbyShareAutoShutdown,
                                        onCheckedChange = onDisableNearbyShareAutoShutdownChanged
                                    )
                                )
                                if (state.disableNearbyShareAutoShutdown) {
                                    add(
                                        MobileDesktopCatalog.NEARBY_SHARE_AUTO_OFF_MINUTES.sliderItem(
                                            value = state.nearbyShareAutoOffMinutes.toFloat(),
                                            valueText = if (state.nearbyShareAutoOffMinutes == 0) {
                                                stringResource(
                                                    R.string.mobile_desktop_nearby_share_auto_off_never_label
                                                )
                                            } else {
                                                stringResource(
                                                    R.string.mobile_desktop_nearby_share_auto_off_minutes_label,
                                                    state.nearbyShareAutoOffMinutes
                                                )
                                            },
                                            valueRange = MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MIN.toFloat()..
                                                MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MAX.toFloat(),
                                            steps = (MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MAX -
                                                MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MIN) /
                                                MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_STEP - 1,
                                            onValueChange = {
                                                onNearbyShareAutoOffMinutesChanged(snapToAutoOffMinutes(it))
                                            },
                                            onValueChangeFinished = onNearbyShareAutoOffMinutesCommit
                                        )
                                    )
                                }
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

private fun snapToAutoOffMinutes(rawValue: Float): Int {
    val step = MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_STEP
    return ((rawValue / step).roundToInt() * step).coerceIn(
        MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MIN,
        MobileDesktopSettingsRepository.AUTO_OFF_MINUTES_MAX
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
