package com.qimian233.ztool.screens.systemui.animation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.qimian233.ztool.data.systemui.AnimationWallpaperSettingsRepository
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.wallpaperZoomModeDropdown
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.data.systemui.AnimationWallpaperSettingsUiState
import com.qimian233.ztool.viewmodel.AnimationWallpaperSettingsViewModel
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.actionItem
import com.qimian233.ztool.ui.components.dropdownItem
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object AnimationWallpaperCatalog : ScreenCatalog(
    route = HiddenRoute.SYSTEM_UI_ANIMATION_WALLPAPER,
    groupTitleRes = R.string.system_ui_app_name,
    groupSuffixRes = R.string.system_ui_animation_wallpaper_title_suffix,
    requiresPackage = ScopeKeys.SYSTEM_UI.packageName
) {
    val NO_CHARGING_ANIMATION = prefRow(
        pref = PreferenceKeys.NO_CHARGE_ANIMATION,
        titleRes = R.string.system_ui_animation_no_charging_animation_enable_title
    )
    val CHARGE_ANIMATION_FIX = prefRow(
        pref = PreferenceKeys.CHARGE_ANIMATION_FIX,
        titleRes = R.string.system_ui_animation_charge_animation_fix
    )
    val CUSTOM_CHARGE_ANIMATION = prefRow(
        pref = PreferenceKeys.CUSTOM_CHARGE_ANIMATION,
        titleRes = R.string.system_ui_animation_custom_charge_animation_title
    )
    val CUSTOM_CHARGE_ANIMATION_PORTRAIT = row(
        id = "animation_custom_charge_animation_portrait",
        titleRes = R.string.system_ui_animation_custom_charge_animation_portrait_action_title,
        parent = CUSTOM_CHARGE_ANIMATION
    )
    val CUSTOM_CHARGE_ANIMATION_LAND = row(
        id = "animation_custom_charge_animation_land",
        titleRes = R.string.system_ui_animation_custom_charge_animation_land_action_title,
        parent = CUSTOM_CHARGE_ANIMATION
    )
    val CHARGE_ANIM_DURATION = prefRow(
        pref = PreferenceKeys.CHARGE_ANIMATION_DURATION,
        titleRes = R.string.system_ui_animation_charge_anim_duration_title
    )
    val CHARGE_ANIM_DURATION_SLIDER = prefRow(
        pref = PreferenceKeys.CHARGE_ANIMATION_DURATION_MS,
        titleRes = R.string.system_ui_animation_charge_anim_duration_slider_title,
        parent = CHARGE_ANIM_DURATION
    )
    val DESKTOP_LIVE_WALLPAPER = prefRow(
        pref = PreferenceKeys.DESKTOP_LIVE_WALLPAPER,
        titleRes = R.string.system_ui_animation_desktop_live_wallpaper_title
    )
    val DESKTOP_LIVE_WALLPAPER_SCALE_MODE = prefRow(
        pref = PreferenceKeys.DESKTOP_LIVE_WALLPAPER_SCALE_MODE,
        titleRes = R.string.system_ui_animation_desktop_live_wallpaper_scale_mode_title,
        parent = DESKTOP_LIVE_WALLPAPER
    )
    val DESKTOP_LIVE_WALLPAPER_PORTRAIT = row(
        id = "animation_desktop_live_wallpaper_portrait",
        titleRes = R.string.system_ui_animation_desktop_live_wallpaper_select_portrait,
        parent = DESKTOP_LIVE_WALLPAPER
    )
    val DESKTOP_LIVE_WALLPAPER_LAND = row(
        id = "animation_desktop_live_wallpaper_land",
        titleRes = R.string.system_ui_animation_desktop_live_wallpaper_select_land,
        parent = DESKTOP_LIVE_WALLPAPER
    )
    val SHADE_WALLPAPER_ZOOM = prefRow(
        pref = PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW,
        titleRes = R.string.system_ui_animation_shade_wallpaper_zoom_title,
        summaryRes = R.string.system_ui_animation_shade_wallpaper_zoom_summary
    )
    val SHADE_WALLPAPER_ZOOM_MODE = prefRow(
        pref = PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE,
        titleRes = R.string.common_wallpaper_zoom_mode_title,
        parent = SHADE_WALLPAPER_ZOOM
    )
    val WINDOW_CORNER_RADIUS = prefRow(
        pref = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS,
        titleRes = R.string.system_ui_animation_window_corner_radius_title,
        summaryRes = R.string.system_ui_animation_window_corner_radius_summary
    )
    val WINDOW_CORNER_RADIUS_SLIDER = prefRow(
        pref = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP,
        titleRes = R.string.system_ui_animation_window_corner_radius_slider_title,
        parent = WINDOW_CORNER_RADIUS
    )
}

@Composable
fun AnimationWallpaperSettingsRoute(
    title: String,
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("AnimationWallpaperSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            AnimationWallpaperSettingsViewModelFactory(
                AnimationWallpaperSettingsRepository(context.applicationContext)
            )
        )[AnimationWallpaperSettingsViewModel::class.java]
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    val uiState by viewModel.uiState.collectAsState()

    val videoSavedText = stringResource(R.string.system_ui_animation_custom_charge_animation_video_saved)
    val videoSaveFailedText = stringResource(R.string.system_ui_animation_custom_charge_animation_video_save_failed)

    val wpPortraitVideoSavedText =
        stringResource(R.string.system_ui_animation_desktop_live_wallpaper_portrait_video_saved)
    val wpPortraitVideoSaveFailedText =
        stringResource(R.string.system_ui_animation_desktop_live_wallpaper_portrait_video_save_failed)
    val wpLandVideoSavedText = stringResource(R.string.system_ui_animation_desktop_live_wallpaper_land_video_saved)
    val wpLandVideoSaveFailedText =
        stringResource(R.string.system_ui_animation_desktop_live_wallpaper_land_video_save_failed)

    val portraitVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val saved = viewModel.saveCustomChargeVideo(
                uri, "charging_animation_portrait.mp4"
            )
            Toast.makeText(
                context,
                if (saved) videoSavedText else videoSaveFailedText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val landVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val saved = viewModel.saveCustomChargeVideo(
                uri, "charging_animation_land.mp4"
            )
            Toast.makeText(
                context,
                if (saved) videoSavedText else videoSaveFailedText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val wpPortraitLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val saved = viewModel.saveWallpaperVideo(
                uri, "wallpaper_portrait.mp4"
            )
            Toast.makeText(
                context,
                if (saved) wpPortraitVideoSavedText else wpPortraitVideoSaveFailedText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val wpLandLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val saved = viewModel.saveWallpaperVideo(
                uri, "wallpaper_land.mp4"
            )
            Toast.makeText(
                context,
                if (saved) wpLandVideoSavedText else wpLandVideoSaveFailedText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    val restartScopes = remember {
        listOf(
            ScopeKeys.SYSTEM_UI,
            ScopeKeys.LAUNCHER,
            ScopeKeys.WALLPAPER_SETTINGS,
            ScopeKeys.SYSTEM_SERVER
        )
    }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        AnimationWallpaperSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onNoChargeAnimationChanged = viewModel::setNoChargeAnimation,
            onChargeAnimationFixChanged = viewModel::setChargeAnimationFix,
            onCustomChargeAnimationChanged = viewModel::setCustomChargeAnimation,
            onChargeAnimDurationEnabledChanged = viewModel::setChargeAnimDurationEnabled,
            onChargeAnimDurationMsChanged = viewModel::setChargeAnimDurationMs,
            onDesktopLiveWallpaperChanged = viewModel::setDesktopLiveWallpaper,
            onWallpaperScaleModeChanged = viewModel::setWallpaperScaleMode,
            onShadeWallpaperZoomFollowChanged = viewModel::setShadeWallpaperZoomFollow,
            onShadeWallpaperZoomModeChanged = viewModel::setShadeWallpaperZoomMode,
            onWindowAnimCornerRadiusEnabledChanged = viewModel::setWindowAnimCornerRadiusEnabled,
            onWindowAnimCornerRadiusDpChanged = viewModel::setWindowAnimCornerRadiusDp,
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
            onSelectPortraitVideo = { portraitVideoLauncher.launch(arrayOf("video/*")) },
            onSelectLandVideo = { landVideoLauncher.launch(arrayOf("video/*")) },
            onSelectWpPortraitVideo = { wpPortraitLauncher.launch(arrayOf("video/*")) },
            onSelectWpLandVideo = { wpLandLauncher.launch(arrayOf("video/*")) },
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog,
        onConfirmSystemReboot = viewModel::restartSystem,
        onDismissSystemDialog = viewModel::dismissRestartSystemDialog
    )
}

private class AnimationWallpaperSettingsViewModelFactory(
    private val repository: AnimationWallpaperSettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AnimationWallpaperSettingsViewModel::class.java)) {
            return AnimationWallpaperSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun AnimationWallpaperSettingsScreen(
    title: String,
    state: AnimationWallpaperSettingsUiState,
    onBack: () -> Unit,
    onNoChargeAnimationChanged: (Boolean) -> Unit,
    onChargeAnimationFixChanged: (Boolean) -> Unit,
    onCustomChargeAnimationChanged: (Boolean) -> Unit,
    onChargeAnimDurationEnabledChanged: (Boolean) -> Unit,
    onChargeAnimDurationMsChanged: (Int) -> Unit,
    onDesktopLiveWallpaperChanged: (Boolean) -> Unit,
    onWallpaperScaleModeChanged: (String) -> Unit,
    onShadeWallpaperZoomFollowChanged: (Boolean) -> Unit,
    onShadeWallpaperZoomModeChanged: (String) -> Unit,
    onWindowAnimCornerRadiusEnabledChanged: (Boolean) -> Unit,
    onWindowAnimCornerRadiusDpChanged: (Int) -> Unit,
    onRestartScope: () -> Unit,
    onSelectPortraitVideo: () -> Unit,
    onSelectLandVideo: () -> Unit,
    onSelectWpPortraitVideo: () -> Unit,
    onSelectWpLandVideo: () -> Unit,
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
                    sections = animationWallpaperSettingsSections(
                        state = state,
                        onNoChargeAnimationChanged = onNoChargeAnimationChanged,
                        onChargeAnimationFixChanged = onChargeAnimationFixChanged,
                        onCustomChargeAnimationChanged = onCustomChargeAnimationChanged,
                        onChargeAnimDurationEnabledChanged = onChargeAnimDurationEnabledChanged,
                        onChargeAnimDurationMsChanged = onChargeAnimDurationMsChanged,
                        onDesktopLiveWallpaperChanged = onDesktopLiveWallpaperChanged,
                        onWallpaperScaleModeChanged = onWallpaperScaleModeChanged,
                        onShadeWallpaperZoomFollowChanged = onShadeWallpaperZoomFollowChanged,
                        onShadeWallpaperZoomModeChanged = onShadeWallpaperZoomModeChanged,
                        onWindowAnimCornerRadiusEnabledChanged = onWindowAnimCornerRadiusEnabledChanged,
                        onWindowAnimCornerRadiusDpChanged = onWindowAnimCornerRadiusDpChanged,
                        onSelectPortraitVideo = onSelectPortraitVideo,
                        onSelectLandVideo = onSelectLandVideo,
                        onSelectWpPortraitVideo = onSelectWpPortraitVideo,
                        onSelectWpLandVideo = onSelectWpLandVideo,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun animationWallpaperSettingsSections(
    state: AnimationWallpaperSettingsUiState,
    onNoChargeAnimationChanged: (Boolean) -> Unit,
    onChargeAnimationFixChanged: (Boolean) -> Unit,
    onCustomChargeAnimationChanged: (Boolean) -> Unit,
    onChargeAnimDurationEnabledChanged: (Boolean) -> Unit,
    onChargeAnimDurationMsChanged: (Int) -> Unit,
    onDesktopLiveWallpaperChanged: (Boolean) -> Unit,
    onWallpaperScaleModeChanged: (String) -> Unit,
    onShadeWallpaperZoomFollowChanged: (Boolean) -> Unit,
    onShadeWallpaperZoomModeChanged: (String) -> Unit,
    onWindowAnimCornerRadiusEnabledChanged: (Boolean) -> Unit,
    onWindowAnimCornerRadiusDpChanged: (Int) -> Unit,
    onSelectPortraitVideo: () -> Unit,
    onSelectLandVideo: () -> Unit,
    onSelectWpPortraitVideo: () -> Unit,
    onSelectWpLandVideo: () -> Unit,
): List<SettingSection> {
    val chargeAnimItems = buildList {
        add(
            AnimationWallpaperCatalog.NO_CHARGING_ANIMATION.switchItem(
                checked = state.noChargeAnimation,
                onCheckedChange = onNoChargeAnimationChanged
            )
        )
        add(
            AnimationWallpaperCatalog.CHARGE_ANIMATION_FIX.switchItem(
                checked = state.chargeAnimationFix,
                onCheckedChange = onChargeAnimationFixChanged
            )
        )
        add(
            AnimationWallpaperCatalog.CUSTOM_CHARGE_ANIMATION.switchItem(
                checked = state.customChargeAnimation,
                onCheckedChange = onCustomChargeAnimationChanged
            )
        )
        if (state.customChargeAnimation) {
            add(
                AnimationWallpaperCatalog.CUSTOM_CHARGE_ANIMATION_PORTRAIT.actionItem(
                    onClick = onSelectPortraitVideo,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
            add(
                AnimationWallpaperCatalog.CUSTOM_CHARGE_ANIMATION_LAND.actionItem(
                    onClick = onSelectLandVideo,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        }
        add(
            AnimationWallpaperCatalog.CHARGE_ANIM_DURATION.switchItem(
                checked = state.chargeAnimDurationEnabled,
                onCheckedChange = onChargeAnimDurationEnabledChanged
            )
        )
        if (state.chargeAnimDurationEnabled) {
            add(
                AnimationWallpaperCatalog.CHARGE_ANIM_DURATION_SLIDER.sliderItem(
                    value = state.chargeAnimDurationMs.toFloat(),
                    valueText = stringResource(
                        R.string.system_ui_animation_charge_anim_duration_value,
                        state.chargeAnimDurationMs / 1000f
                    ),
                    valueRange = 1000f..15000f,
                    steps = 27,
                    onValueChange = { onChargeAnimDurationMsChanged((it / 500).toInt() * 500) }
                )
            )
        }
    }

    val desktopWallpaperItems = buildList {
        add(
            AnimationWallpaperCatalog.DESKTOP_LIVE_WALLPAPER.switchItem(
                summary = stringResource(R.string.system_ui_animation_desktop_live_wallpaper_rotation_warning),
                checked = state.desktopLiveWallpaper,
                onCheckedChange = onDesktopLiveWallpaperChanged
            )
        )
        if (state.desktopLiveWallpaper) {
            val scaleFitLabel = stringResource(R.string.system_ui_animation_desktop_live_wallpaper_scale_mode_fit)
            val scaleCoverLabel = stringResource(R.string.system_ui_animation_desktop_live_wallpaper_scale_mode_cover)
            add(
                AnimationWallpaperCatalog.DESKTOP_LIVE_WALLPAPER_SCALE_MODE.dropdownItem(
                    value = if (state.wallpaperScaleMode == "cover") {
                        scaleCoverLabel
                    } else {
                        scaleFitLabel
                    },
                    options = listOf(scaleFitLabel, scaleCoverLabel),
                    optionLabel = { it },
                    onOptionSelected = { selected ->
                        onWallpaperScaleModeChanged(
                            if (selected == scaleCoverLabel) "cover" else "fit"
                        )
                    }
                )
            )
            add(
                AnimationWallpaperCatalog.DESKTOP_LIVE_WALLPAPER_PORTRAIT.actionItem(
                    onClick = onSelectWpPortraitVideo,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
            add(
                AnimationWallpaperCatalog.DESKTOP_LIVE_WALLPAPER_LAND.actionItem(
                    onClick = onSelectWpLandVideo,
                    trailingContent = {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                )
            )
        }
    }

    val wallpaperZoomItems = buildList {
        add(
            AnimationWallpaperCatalog.SHADE_WALLPAPER_ZOOM.switchItem(
                checked = state.shadeWallpaperZoomFollow,
                onCheckedChange = onShadeWallpaperZoomFollowChanged
            )
        )
        if (state.shadeWallpaperZoomFollow) {
            add(
                wallpaperZoomModeDropdown(
                    selectedMode = state.shadeWallpaperZoomMode,
                    onModeSelected = onShadeWallpaperZoomModeChanged,
                    key = AnimationWallpaperCatalog.SHADE_WALLPAPER_ZOOM_MODE.id
                )
            )
        }
    }

    val windowCornerItems = buildList {
        add(
            AnimationWallpaperCatalog.WINDOW_CORNER_RADIUS.switchItem(
                checked = state.windowAnimCornerRadiusEnabled,
                onCheckedChange = onWindowAnimCornerRadiusEnabledChanged
            )
        )
        if (state.windowAnimCornerRadiusEnabled) {
            add(
                AnimationWallpaperCatalog.WINDOW_CORNER_RADIUS_SLIDER.sliderItem(
                    value = state.windowAnimCornerRadiusDp.toFloat(),
                    valueText = stringResource(
                        R.string.system_ui_animation_window_corner_radius_label,
                        state.windowAnimCornerRadiusDp
                    ),
                    valueRange = AnimationWallpaperSettingsRepository.WINDOW_CORNER_RADIUS_MIN_DP.toFloat()..
                        AnimationWallpaperSettingsRepository.WINDOW_CORNER_RADIUS_MAX_DP.toFloat(),
                    steps = AnimationWallpaperSettingsRepository.WINDOW_CORNER_RADIUS_MAX_DP -
                        AnimationWallpaperSettingsRepository.WINDOW_CORNER_RADIUS_MIN_DP - 1,
                    onValueChange = { onWindowAnimCornerRadiusDpChanged(it.roundToInt()) }
                )
            )
        }
    }

    return listOf(
        SettingSection(
            title = stringResource(R.string.system_ui_animation_no_charging_animation_title),
            items = chargeAnimItems
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_animation_desktop_live_wallpaper_title),
            items = desktopWallpaperItems
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_animation_wallpaper_zoom_title),
            items = wallpaperZoomItems
        ),
        SettingSection(
            title = stringResource(R.string.system_ui_animation_window_corner_section_title),
            items = windowCornerItems
        )
    )
}
