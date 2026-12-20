package com.qimian233.ztool.screens.zuiui

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.zuiui.LoadingIndicatorStyle
import com.qimian233.ztool.data.zuiui.SwitchMark
import com.qimian233.ztool.data.zuiui.SwitchStyle
import com.qimian233.ztool.data.zuiui.PendingScopeApp
import com.qimian233.ztool.data.zuiui.ScopeRequestOutcome
import com.qimian233.ztool.data.zuiui.ZuiComponentScanRepository
import com.qimian233.ztool.data.zuiui.ZuiUiComponentsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolCircularProgressIndicator
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.viewmodel.ZuiComponentScanUiState
import com.qimian233.ztool.viewmodel.ZuiUiComponentsUiState
import com.qimian233.ztool.viewmodel.ZuiUiComponentsViewModel
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.actionItem
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.dropdownItem
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object ZuiUiComponentsCatalog : ScreenCatalog(
    route = FeatureDestination.UiComponents.route,
    groupTitleRes = R.string.ui_components_app_name
) {
    val DIALOG_SKIN = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_SKIN,
        titleRes = R.string.ui_components_dialog_skin_title,
        summaryRes = R.string.ui_components_dialog_skin_summary
    )
    val DIALOG_HIDE_DIVIDER = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_HIDE_DIVIDER,
        titleRes = R.string.ui_components_dialog_hide_divider_title,
        summaryRes = R.string.ui_components_dialog_hide_divider_summary
    )
    val DIALOG_FOLLOW_SYSTEM = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_FOLLOW_SYSTEM_COLORS,
        titleRes = R.string.ui_components_dialog_follow_system_title,
        summaryRes = R.string.ui_components_dialog_follow_system_summary
    )
    val DIALOG_RADIUS = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_BUTTON_RADIUS,
        titleRes = R.string.ui_components_dialog_radius_title,
        summaryRes = R.string.ui_components_dialog_radius_summary
    )
    val DIALOG_POSITIVE_COLOR = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_POSITIVE_COLOR,
        titleRes = R.string.ui_components_dialog_positive_color_label,
        summaryRes = R.string.ui_components_dialog_positive_color_summary
    )
    val DIALOG_NEGATIVE_COLOR = prefRow(
        pref = PreferenceKeys.ZUI_DIALOG_NEGATIVE_COLOR,
        titleRes = R.string.ui_components_dialog_negative_color_label,
        summaryRes = R.string.ui_components_dialog_negative_color_summary
    )
    val LOADING_INDICATOR = prefRow(
        pref = PreferenceKeys.ZUI_LOADING_INDICATOR,
        titleRes = R.string.ui_components_loading_indicator_title,
        summaryRes = R.string.ui_components_loading_indicator_summary
    )
    val LOADING_INDICATOR_STYLE = prefRow(
        pref = PreferenceKeys.ZUI_LOADING_INDICATOR_STYLE,
        titleRes = R.string.ui_components_loading_indicator_style_label,
        summaryRes = R.string.ui_components_loading_indicator_style_summary,
        parent = LOADING_INDICATOR
    )
    val LOADING_INDICATOR_FOLLOW_SYSTEM = prefRow(
        pref = PreferenceKeys.ZUI_LOADING_INDICATOR_FOLLOW_SYSTEM_COLORS,
        titleRes = R.string.ui_components_loading_indicator_follow_system_title,
        summaryRes = R.string.ui_components_loading_indicator_follow_system_summary,
        parent = LOADING_INDICATOR
    )
    val LOADING_INDICATOR_COLOR = prefRow(
        pref = PreferenceKeys.ZUI_LOADING_INDICATOR_COLOR,
        titleRes = R.string.ui_components_loading_indicator_color_label,
        summaryRes = R.string.ui_components_loading_indicator_color_summary,
        parent = LOADING_INDICATOR
    )
    val SWITCH_STYLE = prefRow(
        pref = PreferenceKeys.ZUI_SWITCH_STYLE,
        titleRes = R.string.ui_components_switch_title,
        summaryRes = R.string.ui_components_switch_summary
    )
    val SWITCH_STYLE_KIND = prefRow(
        pref = PreferenceKeys.ZUI_SWITCH_STYLE_KIND,
        titleRes = R.string.ui_components_switch_style_label,
        summaryRes = R.string.ui_components_switch_style_summary,
        parent = SWITCH_STYLE
    )
    val SWITCH_MARK = prefRow(
        pref = PreferenceKeys.ZUI_SWITCH_MARK,
        titleRes = R.string.ui_components_switch_mark_label,
        summaryRes = R.string.ui_components_switch_mark_summary,
        parent = SWITCH_STYLE
    )
    val SWITCH_FOLLOW_SYSTEM = prefRow(
        pref = PreferenceKeys.ZUI_SWITCH_FOLLOW_SYSTEM_COLORS,
        titleRes = R.string.ui_components_switch_follow_system_title,
        summaryRes = R.string.ui_components_switch_follow_system_summary,
        parent = SWITCH_STYLE
    )
    val SWITCH_TRACK_COLOR = prefRow(
        pref = PreferenceKeys.ZUI_SWITCH_TRACK_COLOR,
        titleRes = R.string.ui_components_switch_color_label,
        summaryRes = R.string.ui_components_switch_color_summary,
        parent = SWITCH_STYLE
    )
    val SCAN = row(
        id = "ui_components_scan",
        titleRes = R.string.ui_components_scan_title,
        summaryRes = R.string.ui_components_scan_summary_idle
    )
    val SCOPE_PENDING = row(
        id = "ui_components_scope_pending",
        titleRes = R.string.ui_components_scope_pending_title,
        summaryRes = R.string.ui_components_scope_pending_summary
    )
    val SCAN_CANCEL = row(
        id = "ui_components_scan_cancel",
        titleRes = R.string.ui_components_scan_cancel_title,
        summaryRes = R.string.ui_components_scan_cancel_summary
    )
}

@Composable
fun ZuiUiComponentsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("ZuiUiComponentsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            ZuiUiComponentsViewModelFactory(
                ZuiUiComponentsRepository(context.applicationContext),
                ZuiComponentScanRepository(context.applicationContext)
            )
        )[ZuiUiComponentsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
        viewModel.onEnterPage()
    }

    val uiState by viewModel.uiState.collectAsState()
    val scanState by viewModel.scanState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }
    val reloadStartingMessage = stringResource(R.string.ui_components_reload_starting_message)

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        ZuiUiComponentsScreen(
            title = title,
            state = uiState,
            scanState = scanState,
            onBack = onBack,
            onDialogSkinChanged = viewModel::setDialogSkinEnabled,
            onHideDividerChanged = viewModel::setHideDividerEnabled,
            onFollowSystemColorsChanged = viewModel::setFollowSystemColors,
            onButtonRadiusChanged = viewModel::setButtonRadius,
            onButtonRadiusCommit = viewModel::commitButtonRadius,
            onPositiveColorTextChanged = viewModel::setPositiveColorText,
            onPositiveColorCommit = viewModel::commitPositiveColor,
            onNegativeColorTextChanged = viewModel::setNegativeColorText,
            onNegativeColorCommit = viewModel::commitNegativeColor,
            onLoadingIndicatorChanged = viewModel::setLoadingIndicatorEnabled,
            onLoadingIndicatorStyleChanged = viewModel::setLoadingIndicatorStyle,
            onLoadingIndicatorFollowSystemChanged = viewModel::setLoadingIndicatorFollowSystemColors,
            onLoadingIndicatorColorTextChanged = viewModel::setLoadingIndicatorColorText,
            onLoadingIndicatorColorCommit = viewModel::commitLoadingIndicatorColor,
            onSwitchStyleEnabledChanged = viewModel::setSwitchStyleEnabled,
            onSwitchStyleChanged = viewModel::setSwitchStyle,
            onSwitchMarkChanged = viewModel::setSwitchMark,
            onSwitchFollowSystemChanged = viewModel::setSwitchFollowSystemColors,
            onSwitchTrackColorTextChanged = viewModel::setSwitchTrackColorText,
            onSwitchTrackColorCommit = viewModel::commitSwitchTrackColor,
            onScan = viewModel::startScan,
            onCancelScan = viewModel::cancelScan,
            onOpenRecommendations = viewModel::openRecommendations,
            onApply = {
                viewModel.applyChanges(
                    onStart = {
                        Toast.makeText(
                            context,
                            reloadStartingMessage,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onUnsupported = {
                        Toast.makeText(
                            context,
                            R.string.ui_components_reload_unsupported_message,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onResult = { outcome ->
                        Toast.makeText(
                            context,
                            resources.getString(
                                R.string.ui_components_reload_result_message,
                                outcome.succeeded,
                                outcome.failed
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            },
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )

        if (scanState.showRecommendationDialog) {
            RecommendationDialog(
                pending = scanState.pending,
                onDismiss = viewModel::dismissRecommendations,
                onConfirm = {
                    viewModel.dismissRecommendations()
                    viewModel.applyRecommendedScope { outcome ->
                        val message = when (outcome) {
                            is ScopeRequestOutcome.Approved ->
                                resources.getString(R.string.ui_components_recommend_approved)

                            is ScopeRequestOutcome.Failed -> resources.getString(
                                R.string.ui_components_recommend_failed,
                                outcome.reason
                            )

                            ScopeRequestOutcome.Unavailable ->
                                resources.getString(R.string.ui_components_recommend_unavailable)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

private class ZuiUiComponentsViewModelFactory(
    private val repository: ZuiUiComponentsRepository,
    private val scanRepository: ZuiComponentScanRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ZuiUiComponentsViewModel::class.java)) {
            return ZuiUiComponentsViewModel(repository, scanRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun ZuiUiComponentsScreen(
    title: String,
    state: ZuiUiComponentsUiState,
    scanState: ZuiComponentScanUiState,
    onBack: () -> Unit,
    onDialogSkinChanged: (Boolean) -> Unit,
    onHideDividerChanged: (Boolean) -> Unit,
    onFollowSystemColorsChanged: (Boolean) -> Unit,
    onButtonRadiusChanged: (Int) -> Unit,
    onButtonRadiusCommit: () -> Unit,
    onPositiveColorTextChanged: (String) -> Unit,
    onPositiveColorCommit: () -> Unit,
    onNegativeColorTextChanged: (String) -> Unit,
    onNegativeColorCommit: () -> Unit,
    onLoadingIndicatorChanged: (Boolean) -> Unit,
    onLoadingIndicatorStyleChanged: (LoadingIndicatorStyle) -> Unit,
    onLoadingIndicatorFollowSystemChanged: (Boolean) -> Unit,
    onLoadingIndicatorColorTextChanged: (String) -> Unit,
    onLoadingIndicatorColorCommit: () -> Unit,
    onSwitchStyleEnabledChanged: (Boolean) -> Unit,
    onSwitchStyleChanged: (SwitchStyle) -> Unit,
    onSwitchMarkChanged: (SwitchMark) -> Unit,
    onSwitchFollowSystemChanged: (Boolean) -> Unit,
    onSwitchTrackColorTextChanged: (String) -> Unit,
    onSwitchTrackColorCommit: () -> Unit,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenRecommendations: () -> Unit,
    onApply: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(ZToolIcons.ArrowBack, contentDescription = null)
                    }
                }
            )
        },
        floatingActionButton = {
            ZToolExtendedFloatingActionButton(
                onClick = onApply,
                icon = { Icon(ZToolIcons.Refresh, contentDescription = null) },
                text = { Text(stringResource(R.string.ui_components_reload_button)) }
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
                    sections = zuiUiComponentsSections(
                        state = state,
                        scanState = scanState,
                        onDialogSkinChanged = onDialogSkinChanged,
                        onHideDividerChanged = onHideDividerChanged,
                        onFollowSystemColorsChanged = onFollowSystemColorsChanged,
                        onButtonRadiusChanged = onButtonRadiusChanged,
                        onButtonRadiusCommit = onButtonRadiusCommit,
                        onPositiveColorTextChanged = onPositiveColorTextChanged,
                        onPositiveColorCommit = onPositiveColorCommit,
                        onNegativeColorTextChanged = onNegativeColorTextChanged,
                        onNegativeColorCommit = onNegativeColorCommit,
                        onLoadingIndicatorChanged = onLoadingIndicatorChanged,
                        onLoadingIndicatorStyleChanged = onLoadingIndicatorStyleChanged,
                        onLoadingIndicatorFollowSystemChanged = onLoadingIndicatorFollowSystemChanged,
                        onLoadingIndicatorColorTextChanged = onLoadingIndicatorColorTextChanged,
                        onLoadingIndicatorColorCommit = onLoadingIndicatorColorCommit,
                        onSwitchStyleEnabledChanged = onSwitchStyleEnabledChanged,
                        onSwitchStyleChanged = onSwitchStyleChanged,
                        onSwitchMarkChanged = onSwitchMarkChanged,
                        onSwitchFollowSystemChanged = onSwitchFollowSystemChanged,
                        onSwitchTrackColorTextChanged = onSwitchTrackColorTextChanged,
                        onSwitchTrackColorCommit = onSwitchTrackColorCommit,
                        onScan = onScan,
                        onCancelScan = onCancelScan,
                        onOpenRecommendations = onOpenRecommendations
                    ),
                    bottomPadding = 88.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun zuiUiComponentsSections(
    state: ZuiUiComponentsUiState,
    scanState: ZuiComponentScanUiState,
    onDialogSkinChanged: (Boolean) -> Unit,
    onHideDividerChanged: (Boolean) -> Unit,
    onFollowSystemColorsChanged: (Boolean) -> Unit,
    onButtonRadiusChanged: (Int) -> Unit,
    onButtonRadiusCommit: () -> Unit,
    onPositiveColorTextChanged: (String) -> Unit,
    onPositiveColorCommit: () -> Unit,
    onNegativeColorTextChanged: (String) -> Unit,
    onNegativeColorCommit: () -> Unit,
    onLoadingIndicatorChanged: (Boolean) -> Unit,
    onLoadingIndicatorStyleChanged: (LoadingIndicatorStyle) -> Unit,
    onLoadingIndicatorFollowSystemChanged: (Boolean) -> Unit,
    onLoadingIndicatorColorTextChanged: (String) -> Unit,
    onLoadingIndicatorColorCommit: () -> Unit,
    onSwitchStyleEnabledChanged: (Boolean) -> Unit,
    onSwitchStyleChanged: (SwitchStyle) -> Unit,
    onSwitchMarkChanged: (SwitchMark) -> Unit,
    onSwitchFollowSystemChanged: (Boolean) -> Unit,
    onSwitchTrackColorTextChanged: (String) -> Unit,
    onSwitchTrackColorCommit: () -> Unit,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenRecommendations: () -> Unit
): List<SettingSection> {
    return listOf(
        SettingSection(
            items = listOf(
                SettingItem.Custom(
                    key = "deco_ui_components_scope_hint",
                    content = { UiComponentsScopeHint() }
                )
            )
        ),
        SettingSection(
            title = stringResource(R.string.ui_components_dialog_section_title),
            items = buildList {
                add(
                    ZuiUiComponentsCatalog.DIALOG_SKIN.switchItem(
                        checked = state.dialogSkinEnabled,
                        onCheckedChange = onDialogSkinChanged
                    )
                )
                add(
                    ZuiUiComponentsCatalog.DIALOG_HIDE_DIVIDER.switchItem(
                        checked = state.hideDividerEnabled,
                        onCheckedChange = onHideDividerChanged
                    )
                )
                if (state.dialogSkinEnabled) {
                    add(
                        ZuiUiComponentsCatalog.DIALOG_FOLLOW_SYSTEM.switchItem(
                            checked = state.followSystemColors,
                            onCheckedChange = onFollowSystemColorsChanged
                        )
                    )
                    if (!state.followSystemColors) {
                        add(
                            ZuiUiComponentsCatalog.DIALOG_POSITIVE_COLOR.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(
                                            R.string.ui_components_dialog_positive_color_label
                                        ),
                                        value = state.positiveColorText,
                                        onValueChange = onPositiveColorTextChanged,
                                        summary = stringResource(
                                            R.string.ui_components_dialog_positive_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onPositiveColorCommit
                                    )
                                }
                            )
                        )
                        add(
                            ZuiUiComponentsCatalog.DIALOG_NEGATIVE_COLOR.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(
                                            R.string.ui_components_dialog_negative_color_label
                                        ),
                                        value = state.negativeColorText,
                                        onValueChange = onNegativeColorTextChanged,
                                        summary = stringResource(
                                            R.string.ui_components_dialog_negative_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onNegativeColorCommit
                                    )
                                }
                            )
                        )
                    }
                    add(
                        ZuiUiComponentsCatalog.DIALOG_RADIUS.sliderItem(
                            value = state.buttonRadiusDp.toFloat(),
                            valueText = stringResource(
                                R.string.ui_components_dialog_radius_value,
                                state.buttonRadiusDp
                            ),
                            valueRange = ZuiUiComponentsRepository.RADIUS_MIN.toFloat()..
                                ZuiUiComponentsRepository.RADIUS_MAX.toFloat(),
                            steps = ZuiUiComponentsRepository.RADIUS_MAX -
                                ZuiUiComponentsRepository.RADIUS_MIN - 1,
                            onValueChange = { onButtonRadiusChanged(it.toInt()) },
                            onValueChangeFinished = onButtonRadiusCommit
                        )
                    )
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.ui_components_loading_dialog_section_title),
            items = buildList {
                add(
                    ZuiUiComponentsCatalog.LOADING_INDICATOR.switchItem(
                        checked = state.loadingIndicatorEnabled,
                        onCheckedChange = onLoadingIndicatorChanged
                    )
                )
                if (state.loadingIndicatorEnabled) {
                    val styleLabels = LoadingIndicatorStyle.entries.associateWith {
                        stringResource(it.labelRes)
                    }
                    add(
                        ZuiUiComponentsCatalog.LOADING_INDICATOR_STYLE.dropdownItem(
                            value = styleLabels.getValue(state.loadingIndicatorStyle),
                            options = LoadingIndicatorStyle.entries,
                            optionLabel = { styleLabels.getValue(it) },
                            onOptionSelected = onLoadingIndicatorStyleChanged
                        )
                    )
                    add(
                        ZuiUiComponentsCatalog.LOADING_INDICATOR_FOLLOW_SYSTEM.switchItem(
                            checked = state.loadingIndicatorFollowSystemColors,
                            onCheckedChange = onLoadingIndicatorFollowSystemChanged
                        )
                    )
                    if (!state.loadingIndicatorFollowSystemColors) {
                        add(
                            ZuiUiComponentsCatalog.LOADING_INDICATOR_COLOR.customItem(
                                content = {
                                    ZToolArgbColorTextFieldRow(
                                        label = stringResource(
                                            R.string.ui_components_loading_indicator_color_label
                                        ),
                                        value = state.loadingIndicatorColorText,
                                        onValueChange = onLoadingIndicatorColorTextChanged,
                                        summary = stringResource(
                                            R.string.ui_components_loading_indicator_color_summary
                                        ),
                                        errorText = stringResource(
                                            R.string.system_ui_common_argb_color_input_error
                                        ),
                                        onEditingFinished = onLoadingIndicatorColorCommit
                                    )
                                }
                            )
                        )
                    }
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.ui_components_switch_section_title),
            items = buildList {
                add(
                    ZuiUiComponentsCatalog.SWITCH_STYLE.switchItem(
                        checked = state.switchStyleEnabled,
                        onCheckedChange = onSwitchStyleEnabledChanged
                    )
                )
                if (state.switchStyleEnabled) {
                    val styleLabels = SwitchStyle.entries.associateWith {
                        stringResource(it.labelRes)
                    }
                    val markLabels = SwitchMark.entries.associateWith {
                        stringResource(it.labelRes)
                    }
                    add(
                        ZuiUiComponentsCatalog.SWITCH_STYLE_KIND.dropdownItem(
                            value = styleLabels.getValue(state.switchStyle),
                            options = SwitchStyle.entries,
                            optionLabel = { styleLabels.getValue(it) },
                            onOptionSelected = onSwitchStyleChanged
                        )
                    )
                    add(
                        ZuiUiComponentsCatalog.SWITCH_MARK.dropdownItem(
                            value = markLabels.getValue(state.switchMark),
                            options = SwitchMark.entries,
                            optionLabel = { markLabels.getValue(it) },
                            onOptionSelected = onSwitchMarkChanged
                        )
                    )
                    if (state.switchStyle == SwitchStyle.M3) {
                        add(
                            ZuiUiComponentsCatalog.SWITCH_FOLLOW_SYSTEM.switchItem(
                                checked = state.switchFollowSystemColors,
                                onCheckedChange = onSwitchFollowSystemChanged
                            )
                        )
                        if (!state.switchFollowSystemColors) {
                            add(
                                ZuiUiComponentsCatalog.SWITCH_TRACK_COLOR.customItem(
                                    content = {
                                        ZToolArgbColorTextFieldRow(
                                            label = stringResource(
                                                R.string.ui_components_switch_color_label
                                            ),
                                            value = state.switchTrackColorText,
                                            onValueChange = onSwitchTrackColorTextChanged,
                                            summary = stringResource(
                                                R.string.ui_components_switch_color_summary
                                            ),
                                            errorText = stringResource(
                                                R.string.system_ui_common_argb_color_input_error
                                            ),
                                            onEditingFinished = onSwitchTrackColorCommit
                                        )
                                    }
                                )
                            )
                        }
                    }
                }
            }
        ),
        SettingSection(
            title = stringResource(R.string.ui_components_scope_section_title),
            items = buildList {
                add(
                    ZuiUiComponentsCatalog.SCAN.actionItem(
                        summary = scanSummary(scanState),
                        onClick = onScan,
                        enabled = !scanState.running,
                        icon = if (scanState.running) null else ZToolIcons.Search,
                        trailingContent = if (scanState.running) {
                            {
                                ZToolCircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else null
                    )
                )
                if (scanState.running) {
                    add(
                        ZuiUiComponentsCatalog.SCAN_CANCEL.actionItem(
                            onClick = onCancelScan
                        )
                    )
                } else if (scanState.pending.isNotEmpty()) {
                    add(
                        ZuiUiComponentsCatalog.SCOPE_PENDING.actionItem(
                            summary = stringResource(
                                R.string.ui_components_scope_pending_summary,
                                scanState.pending.size
                            ),
                            onClick = onOpenRecommendations
                        )
                    )
                }
            }
        )
    )
}

@Composable
private fun scanSummary(scanState: ZuiComponentScanUiState): String = when {
    scanState.running -> stringResource(
        R.string.ui_components_scan_summary_running,
        scanState.scanned,
        scanState.total
    )

    !scanState.hasScannedOnce -> stringResource(R.string.ui_components_scan_summary_idle)

    else -> stringResource(
        R.string.ui_components_scan_summary_done,
        scanState.scannedApps,
        scanState.zuiApps
    )
}

@Composable
private fun RecommendationDialog(
    pending: List<PendingScopeApp>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_components_recommend_title)) },
        text = {
            if (pending.isEmpty()) {
                Text(stringResource(R.string.ui_components_recommend_empty))
            } else {
                Column {
                    Text(
                        stringResource(
                            R.string.ui_components_recommend_message,
                            pending.size
                        )
                    )
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp)
                    ) {
                        pending.forEach { app ->
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (pending.isEmpty()) {
                ZToolTextButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.common_confirm)
                )
            } else {
                ZToolTextButton(
                    onClick = onConfirm,
                    text = stringResource(R.string.common_confirm)
                )
            }
        },
        dismissButton = if (pending.isEmpty()) {
            null
        } else {
            {
                ZToolTextButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.common_cancel),
                    isPrimary = false
                )
            }
        }
    )
}

@Composable
private fun UiComponentsScopeHint() {
    Text(
        text = stringResource(R.string.ui_components_scope_hint),
        style = MaterialTheme.typography.bodySmall,
        color = LocalZToolColorScheme.current.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
            vertical = 8.dp
        )
    )
}
