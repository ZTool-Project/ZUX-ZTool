package com.qimian233.ztool.data.keys

import android.os.Build

/** Single source of truth for every key in `xposed_module_config` and its restart [ScopeRule]. */
object PreferenceKeys : PreferenceKeyRegistry() {

    private fun wallpaperZoomGroup(
        primaryScope: Scope,
        switchKey: () -> BoolKey,
        modeKey: () -> StringKey,
        normalizeMode: (String?) -> String
    ): KeyGroup = scopeGroup(
        ScopeRule.Conditional(
            allPossibleScopes = setOf(primaryScope, ScopeKeys.SYSTEM_SERVER)
        ) { change ->
            val sw = switchKey()
            val mk = modeKey()
            fun isSystemServerActive(state: Map<String, Any?>): Boolean {
                val enabled = (state[sw.name] as? Boolean) ?: sw.default
                if (!enabled) return false
                return WallpaperZoomModes.isContinuous(normalizeMode(state[mk.name] as? String))
            }
            if (isSystemServerActive(change.before) || isSystemServerActive(change.after)) {
                setOf(primaryScope, ScopeKeys.SYSTEM_SERVER)
            } else {
                setOf(primaryScope)
            }
        }
    )

    // Single-scope groups
    private val systemServer = fixedScope(ScopeKeys.SYSTEM_SERVER)
    private val systemUi = fixedScope(ScopeKeys.SYSTEM_UI)
    private val settings = fixedScope(ScopeKeys.SETTINGS)
    private val launcher = fixedScope(ScopeKeys.LAUNCHER)
    private val gameService = fixedScope(ScopeKeys.GAME_SERVICE)
    private val packageInstaller = fixedScope(ScopeKeys.PACKAGE_INSTALLER)
    private val ota = fixedScope(ScopeKeys.OTA)
    private val tbEngine = fixedScope(ScopeKeys.TB_ENGINE)
    private val lenovoDeviceService = fixedScope(ScopeKeys.LENOVO_DEVICE_SERVICE)
    private val tabPushout = fixedScope(ScopeKeys.TAB_PUSHOUT)
    private val zuiPerformance = fixedScope(ScopeKeys.ZUI_PERFORMANCE)
    private val wallpaperSettings = fixedScope(ScopeKeys.WALLPAPER_SETTINGS)
    private val documentsUi = fixedScope(ScopeKeys.DOCUMENTS_UI)
    private val mobileDesktop = fixedScope(ScopeKeys.MOBILE_DESKTOP)
    private val sogouIme = fixedScope(ScopeKeys.SOGOU_OEM_IME)
    private val freeformSidebar = fixedScope(ScopeKeys.FREEFORM_SIDEBAR)
    private val zuiResolver = fixedScope(ScopeKeys.ZUI_RESOLVER)

    // Multi-scope & special groups
    private val userManaged = scopeGroup(ScopeRule.UserManaged)
    private val appLocal = scopeGroup(ScopeRule.None)
    private val launcherAndSystemUi = fixedScope(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)
    private val systemServerAndSystemUi = fixedScope(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
    private val systemServerAndPenService = fixedScope(ScopeKeys.SYSTEM_SERVER, ScopeKeys.PEN_SERVICE)
    private val settingsAndSystemUi = fixedScope(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI)
    private val permissionController = fixedScope(
        ScopeKeys.SETTINGS,
        ScopeKeys.PERMISSION_CONTROLLER,
        ScopeKeys.ZUI_SAFE_CENTER
    )
    private val settingsAndSystemServer = fixedScope(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_SERVER)
    private val safeCenter = fixedScope(ScopeKeys.ZUI_SAFE_CENTER, ScopeKeys.LENOVO_SAFE_CENTER)
    private val resolverAndSystemServer = fixedScope(ScopeKeys.ZUI_RESOLVER, ScopeKeys.SYSTEM_SERVER)
    private val otaAndTbEngine = fixedScope(ScopeKeys.OTA, ScopeKeys.TB_ENGINE)

    private val workModePortrait = scopeGroup(
        ScopeRule.BySdk(
            allPossibleScopes = setOf(
                ScopeKeys.SYSTEM_SERVER,
                ScopeKeys.SYSTEM_UI,
                ScopeKeys.DESKTOP_LAUNCHER
            )
        ) { sdkInt ->
            if (sdkInt < Build.VERSION_CODES.CINNAMON_BUN) {
                setOf(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI, ScopeKeys.DESKTOP_LAUNCHER)
            } else {
                setOf(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
            }
        }
    )
    private val shadeWallpaperZoom: KeyGroup = wallpaperZoomGroup(
        primaryScope = ScopeKeys.SYSTEM_UI,
        switchKey = { SHADE_WALLPAPER_ZOOM_FOLLOW },
        modeKey = { SHADE_WALLPAPER_ZOOM_MODE },
        normalizeMode = WallpaperZoomModes::normalize
    )
    private val quickstepWallpaperZoom: KeyGroup = wallpaperZoomGroup(
        primaryScope = ScopeKeys.LAUNCHER,
        switchKey = { LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM },
        modeKey = { LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE },
        normalizeMode = WallpaperZoomModes::normalizeQuickstep
    )


    // Boolean keys (hook enable switches + sub-feature switches + app settings)

    // for test hook only
    val TEST_HOOK = appLocal.bool("test_hook", false)

    // Cross-app ZUI dialog skin; which apps it reaches comes from the LSPosed scope.
    // Both switches are independent: filled button containers and the panel separator.
    val ZUI_DIALOG_SKIN = userManaged.bool("zui_dialog_skin", false)
    val ZUI_DIALOG_HIDE_DIVIDER = userManaged.bool("zui_dialog_hide_divider", false)
    // Pill appearance: colors come from the host theme unless this switch is turned off,
    // in which case the two ARGB values below are used verbatim.
    val ZUI_DIALOG_FOLLOW_SYSTEM_COLORS = userManaged.bool("zui_dialog_follow_system_colors", true)
    // Replaces the ProgressDialogX spinner. The switch gates the whole replacement; the
    // style string picks which animation the hook installs, so adding a style needs no new key.
    val ZUI_LOADING_INDICATOR = userManaged.bool("zui_loading_indicator", false)
    // Restyles `zui.widget.Switch` (and plain `android.widget.Switch`): the switch gates the
    // module, the two strings below pick the indicator/M3 look and which marks are drawn.
    val ZUI_SWITCH_STYLE = userManaged.bool("zui_switch_style", false)
    // M3 track accent: the stock ZUI/system track colour unless the user supplies an ARGB.
    val ZUI_SWITCH_FOLLOW_SYSTEM_COLORS = userManaged.bool("zui_switch_follow_system_colors", true)
    // Indicator colour: the host accent unless this switch is off, in which case the ARGB
    // value below is used. Styles with a built-in palette ignore it silently.
    val ZUI_LOADING_INDICATOR_FOLLOW_SYSTEM_COLORS =
        userManaged.bool("zui_loading_indicator_follow_system_colors", true)

    val DISABLE_FLAG_SECURE = systemServer.bool("disable_flag_secure", false)
    val BYPASS_WEAK_BIOMETRIC_TIMEOUT = systemServer.bool("bypass_weak_biometric_timeout", false)
    val ALLOW_GET_PACKAGES = systemServer.bool("allow_get_packages", false)
    val ALLOW_UNTRUSTED_TOUCH = systemServer.bool("allow_untrusted_touch", false)
    val ALLOW_ALL_RESTRICTED_SETTINGS = systemServer.bool("allow_all_restricted_settings", false)
    val FORCE_SCREEN_ON_OFF_ANIMATION = systemServer.bool("force_screen_on_off_animation", false)
    val AI_INPUT_EXPAND = systemServer.bool("ai_input_expand", false)
    val PREVENT_FREEWRITE_IME_HIJACK =
        systemServerAndPenService.bool("prevent_freewrite_ime_hijack", false)
    val DISABLE_SOFT_KEYBOARD_SUPPRESSION =
        systemServer.bool("disable_soft_keyboard_suppression", false)
    val KEEP_ROTATION = systemServer.bool("keep_rotation", false)
    // PC/work desktop follows the device orientation instead of being pinned to landscape
    val WORK_MODE_PORTRAIT = workModePortrait.bool("work_mode_portrait", false)
    val ALLOW_RELATIVE_APP_LAUNCH = systemServer.bool("allow_relative_app_launch", false)
    val FORCE_RELATIVE_APP_FREEFORM = systemServer.bool("force_relative_app_freeform", false)
    val LAUNCHER_FORCE_FREEFORM_ENTRY = launcher.bool("launcher_force_freeform_entry", false)
    // Custom QuickStep swipe-up floating-window trigger zone (top height & left/right margins)
    val LAUNCHER_FREEFORM_SWIPE_TRIGGER = launcher.bool("launcher_freeform_swipe_trigger", false)
    val LAUNCHER_FREEFORM_SWIPE_ROUNDED = launcher.bool("launcher_freeform_swipe_rounded", false)
    // Unlocks hidden and system apps in ZUI's native floating-window and split-screen lists
    val UNLOCK_OV_COMMON_APP_LIST = systemServer.bool("unlock_ov_common_app_list", false)
    val FREEFORM_EDGE_BUBBLE = systemServerAndSystemUi.bool("freeform_edge_bubble", false)
    // Launcher-side fullscreen trigger for the freeform corner resize; replaces the
    // host's screen-area/width/height rules with the user's percentages
    val LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD =
        systemUi.bool("launcher_freeform_fullscreen_threshold", false)
    // Bottom-edge freeform drag resizes proportionally instead of the quick-swipe gesture;
    // only meaningful while the fullscreen-threshold feature above is enabled
    val SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE =
        systemUi.bool("system_ui_freeform_bottom_edge_resize", false)
    val SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE =
        systemUi.bool("system_ui_corner_handle_auto_hide", true)
    // Freeform caption strip: drop the forced captionBar inset so the app fills the
    // window top and only the 50 dp handle stays touchable
    val SYSTEM_UI_FREEFORM_NO_FOREHEAD =
        systemUi.bool("system_ui_freeform_no_forehead", false)
    // Freeform forehead background: sample pixels from the app's top bar strip in tablet
    // freeform mode; mutually exclusive with SYSTEM_UI_FREEFORM_NO_FOREHEAD
    val SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE =
        systemUi.bool("system_ui_freeform_forehead_color_sample", false)
    // Nonlinear spring/easing scale animations for freeform open, close, edge-dock and bubble-restore
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM =
        systemUi.bool("system_ui_freeform_nonlinear_anim", false)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN =
        systemUi.bool("system_ui_freeform_nonlinear_anim_open", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE =
        systemUi.bool("system_ui_freeform_nonlinear_anim_close", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE =
        systemUi.bool("system_ui_freeform_nonlinear_anim_bounds_change", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK =
        systemUi.bool("system_ui_freeform_nonlinear_anim_edge_snap_back", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK =
        systemUi.bool("system_ui_freeform_nonlinear_anim_edge_dock", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE =
        systemUi.bool("system_ui_freeform_nonlinear_anim_bubble_restore", true)
    // Nonlinear expand/collapse transition for ZUX's freeform handle menu pill
    val SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM =
        systemUi.bool("system_ui_freeform_handle_menu_anim", false)
    // Sidebar (com.zui.freeform.sidebar) drawer: lifts the host's hard-coded 5-slot
    // limit and switches the drawer to a user-editable order. Module name of
    // SidebarDrawerHook.
    val SIDEBAR_DRAWER_ENHANCE = freeformSidebar.bool("sidebar_drawer_enhance", false)
    val SIDEBAR_DRAWER_EDITABLE = freeformSidebar.bool("sidebar_drawer_editable", true)
    // All-apps panel: group the grid by pinyin initial, and filter it from a search field
    val SIDEBAR_ALLAPPS_SECTIONS = freeformSidebar.bool("sidebar_allapps_sections", true)
    val SIDEBAR_ALLAPPS_SEARCH = freeformSidebar.bool("sidebar_allapps_search", true)
    // Keeps the expanded sidebar drawer open instead of auto-collapsing after 3 s of inactivity
    val SIDEBAR_DISABLE_AUTO_HIDE = freeformSidebar.bool("sidebar_disable_auto_hide", false)
    val DISABLE_HBM_THERMAL_LIMIT = systemServer.bool("disable_hbm_thermal_limit", false)
    // Raise media stream volume steps to 150 (Xiaomi fine volume alignment)
    val FINE_VOLUME_STEPS = systemServerAndSystemUi.bool("fine_volume_steps", false)
    // Non-linear volume key ramping: drop early key repeats, accelerating while held
    val VOLUME_KEY_NONLINEAR = systemServer.bool("volume_key_nonlinear", false)
    // Rewrite pen haptic waveform ids (continuous + impact) before they reach the pen
    val PEN_HAPTIC_WAVEFORM_REDIRECT = systemServer.bool("pen_haptic_waveform_redirect", false)
    // Remove system server safe volume limitation
    val DISABLE_SAFE_VOLUME_WARNING = systemServer.bool("disable_safe_volume_warning", false)
    // Suppress the system "displaying over other apps" notification
    val DISABLE_ALERT_WINDOW_NOTIFICATION = systemServer.bool("disable_alert_window_notification", false)
    // Keep the control-center volume slider showing the real stream level when a
    // volume write is rejected (see VolumeSliderFidelityHook)
    val VOLUME_SLIDER_FIDELITY = systemUi.bool("volume_slider_fidelity", false)
    // One-shot maintenance action marker: clears stale ZUI night-mode override
    // (ui_night_mode_override_on/off) via root; not read by any hook module
    val FIX_NIGHT_MODE_OVERRIDE = appLocal.bool("fix_night_mode_override", false)

    // System framework · clipboard: skip the "pasted from your clipboard" access
    // toast for the apps listed in CLIPBOARD_ACCESS_TOAST_PACKAGES
    val CLIPBOARD_ACCESS_TOAST_SUPPRESS = systemServer.bool("clipboard_access_toast_suppress", false)

    // System framework · package manager service (install restriction bypass group)
    val PKG_MGR_ALLOW_DOWNGRADE = systemServer.bool("pkg_mgr_allow_downgrade", false)
    val PKG_MGR_BYPASS_VERIFICATION = systemServer.bool("pkg_mgr_bypass_verification", false)
    val PKG_MGR_DISABLE_VERIFICATION_AGENT = systemServer.bool("pkg_mgr_disable_verification_agent", false)
    val PKG_MGR_BYPASS_DIGEST = systemServer.bool("pkg_mgr_bypass_digest", false)
    val PKG_MGR_USE_PREVIOUS_SIGNATURES = systemServer.bool("pkg_mgr_use_previous_signatures", false)
    val PKG_MGR_BYPASS_EXACT_SIG_MATCH = systemServer.bool("pkg_mgr_bypass_exact_sig_match", false)
    val PKG_MGR_BYPASS_SHARED_USER = systemServer.bool("pkg_mgr_bypass_shared_user", false)
    val PKG_MGR_ALLOW_HIDDEN_APIS_SYSTEM_APPS =
        systemServer.bool("pkg_mgr_allow_hidden_apis_for_system_apps", false)
    val PKG_MGR_BYPASS_ARSC_RESTRICTION = systemServer.bool("pkg_mgr_bypass_arsc_restrictions", false)

    val STATUSBAR_DISPLAY_SECONDS = systemUi.bool("StatusBarDisplay_Seconds", false)
    val STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE =
        systemUi.bool("statusbar_display_seconds_long_press_toggle", false)
    val CUSTOM_STATUSBAR_CLOCK = systemUi.bool("Custom_StatusBarClock", false)
    val STATUSBAR_CLOCK_RED_ONE = systemUi.bool("statusbar_clock_red_one", false)
    val SYSTEMUI_CHARGE_WATTS = systemUi.bool("systemui_charge_watts", false)
    val SYSTEMUI_REAL_WATTS = systemUi.bool("systemUI_RealWatts", false)
    val NOTIFICATION_ICON_LIMIT = systemUi.bool("notification_icon_limit", false)
    // Hides the dot placeholder drawn when the status bar runs out of notification-icon slots
    val HIDE_NOTIFICATION_OVERFLOW_DOT = systemUi.bool("hide_notification_overflow_dot", false)
    // Status bar ongoing activity chips (DynamicBar L2 & L3) fine-grained filter
    val STATUSBAR_CHIPS_FILTER = systemUi.bool("statusbar_chips_filter", false)
    val STATUSBAR_CHIPS_HIDE_NOTIFICATION = systemUi.bool("statusbar_chips_hide_notification", false)
    val STATUSBAR_CHIPS_HIDE_MEDIA = systemUi.bool("statusbar_chips_hide_media", false)
    val STATUSBAR_CHIPS_HIDE_CHARGING = systemUi.bool("statusbar_chips_hide_charging", false)
    val STATUSBAR_CHIPS_HIDE_FLASHLIGHT = systemUi.bool("statusbar_chips_hide_flashlight", false)
    val STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET =
        systemUi.bool("statusbar_chips_hide_bluetooth_headset", false)
    val STATUSBAR_CHIPS_HIDE_WELCOME_BACK = systemUi.bool("statusbar_chips_hide_welcome_back", false)
    val STATUSBAR_CHIPS_HIDE_CALL = systemUi.bool("statusbar_chips_hide_call", false)
    val STATUSBAR_CHIPS_HIDE_SCREEN_RECORD = systemUi.bool("statusbar_chips_hide_screen_record", false)
    val STATUSBAR_CHIPS_HIDE_SHARE_TO_APP = systemUi.bool("statusbar_chips_hide_share_to_app", false)
    val STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE =
        systemUi.bool("statusbar_chips_hide_cast_to_other_device", false)
    val CUSTOM_CONTROL_CENTER_DATE = systemUi.bool("Custom_ControlCenterDate", false)
    val CONTROL_CENTER_NO_TILE_LABELS = systemUi.bool("control_center_no_tile_labels", false)
    val MEDIA_OUTPUT_DIALOG_CENTER = systemUi.bool("media_output_dialog_center", false)
    // Default on: without it the tile dialog shows no media metadata and ignores album-art colors
    val MEDIA_OUTPUT_DIALOG_COLOR = systemUi.bool("media_output_dialog_color", true)
    val NO_CHARGE_ANIMATION = systemUi.bool("No_ChargeAnimation", false)
    val NATIVE_NOTIFICATION_ICON = systemUi.bool("NativeNotificationIcon", false)
    val SYSTEMUI_NETWORK_SPEED_SIZE = systemUi.bool("systemui_network_speed_size", false)
    val SYSTEMUI_NETWORK_SPEED_DOUBLELAYER = systemUi.bool("systemui_network_speed_doublelayer", false)
    val CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL = systemUi.bool("custom_network_speed_refresh_interval", false)
    val SYSTEMUI_NETWORK_SPEED_HIDE_SLOW = systemUi.bool("systemui_network_speed_hide_slow", false)
    val SYSTEMUI_NETWORK_SPEED_HIDE_BOTH = systemUi.bool("systemui_network_speed_hide_both", false)
    val SYSTEMUI_BATTERY_INDICATOR = systemUi.bool("systemui_battery_indicator", false)
    val SYSTEMUI_BATTERY_PERCENTAGE = systemUi.bool("systemui_battery_percentage", false)
    val SYSTEMUI_BATTERY_CHARGING_COLOR = systemUi.bool("systemui_battery_charging_color", false)
    val SYSTEMUI_BATTERY_PERFORMANCE_COLOR = systemUi.bool("systemui_battery_performance_color", false)
    val SYSTEMUI_BATTERY_PERCENT_BOLD = systemUi.bool("systemui_battery_percent_bold", false)
    val SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR =
        systemUi.bool("systemui_battery_segmented_classic_color", true)
    val SYSTEMUI_BATTERY_LOW_BLINK =
        systemUi.bool("systemui_battery_low_blink", true)
    val SYSTEMUI_BATTERY_LOW_COLOR = systemUi.bool("systemui_battery_low_color", false)
    val SYSTEMUI_BATTERY_POWER_SAVE_COLOR = systemUi.bool("systemui_battery_power_save_color", false)
    val SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR = systemUi.bool("systemui_battery_health_frame_color", false)
    val FORCE_IMMERSIVE_MODE = systemServerAndSystemUi.bool("force_immersive_mode", false)
    val FORCE_LENOVO_AOD = systemUi.bool("ForceLenovoAOD", false)
    val QS_ROUND_CORNER = systemUi.bool("qs_round_corner", false)
    val HEAD_UP_ROUND_CORNER = systemUi.bool("head_up_round_corner", false)
    val TILE_ROUND_CORNER = systemUi.bool("tile_round_corner", false)
    val SLIDER_ROUND_CORNER = systemUi.bool("slider_round_corner", false)
    val SLIDER_COLOR = systemUi.bool("slider_color", false)
    val BRIGHTNESS_SLIDER_PERCENTAGE = systemUi.bool("brightness_slider_percentage", false)
    val VOLUME_SLIDER_PERCENTAGE = systemUi.bool("volume_slider_percentage", false)
    val CONTROL_CENTER_LONG_PRESS = systemUi.bool("control_center_long_press", false)
    val VOLUME_DETAIL_PANEL = systemUi.bool("volume_detail_panel", false)
    val HIDE_DETAIL_INDICATOR = systemUi.bool("hide_detail_indicator", false)
    val HIDE_SMALL_TILE_DETAIL_INDICATOR = systemUi.bool("hide_small_tile_detail_indicator", false)
    val SMALL_TILE_LONG_PRESS_DETAIL = systemUi.bool("small_tile_long_press_detail", false)
    val QS_COLOR = systemUi.bool("qs_color", false)
    val NOTIFICATION_CENTER_BLUR = systemUi.bool("notification_center_blur", false)
    val GUEST_MODE_CONTROLLER = systemUi.bool("guest_mode_controller", false)
    val EXPAND_QS_PANEL_PORTRAIT = systemUi.bool("expand_qs_panel_portrait", false)
    val PORTRAIT_SPLIT_SHADE = systemUi.bool("portrait_split_shade", false)
    val PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS = systemUi.bool("portrait_split_shade_custom_columns", false)
    val CUSTOMIZE_SLIDER_STYLE = systemUi.bool("customize_slider_style", false)
    val SWAP_SLIDERS_POSITION = systemUi.bool("swap_sliders_position", false)
    val CUSTOM_CHARGE_ANIMATION = systemUi.bool("custom_charge_animation", false)
    val CHARGE_ANIMATION_DURATION = systemUi.bool("charge_animation_duration", false)
    val FORCE_NATIVE_AOD = systemUi.bool("ForceNativeAOD", false)
    val LOCK_SCREEN_CLOCK_COLOR_CUSTOM = systemUi.bool("lock_screen_clock_color_custom", false)
    val FORCE_LONG_SCREENSHOT_AOSP = systemUi.bool("force_long_screenshot_aosp", false)
    val BYPASS_FACE_AUTH_TIMEOUT = systemUi.bool("bypass_face_auth_timeout", false)
    val SHADE_REBOUND_FIX = systemUi.bool("shade_rebound_fix", false)
    val SCREENSHOT_REMOVE_MIN_CROP_SIZE = systemUi.bool("screenshot_remove_min_crop_size", false)
    val AOSP_SCREEN_RECORD = systemUi.bool("aosp_screen_record", false)
    val AOSP_POWER_MENU = systemUi.bool("aosp_power_menu", false)
    val AOSP_POWER_MENU_COMPLETE_ACTIONS = systemUi.bool("aosp_power_menu_complete_actions", false)
    val ZUI_PHONE_POWER_MENU = systemUi.bool("zui_phone_power_menu", false)
    val ZUI_SCREEN_RECORD_LIVE_CHIP = systemUi.bool("zui_screen_record_live_chip", false)
    val ZUI_SCREEN_RECORD_ENHANCE = systemUi.bool("zui_screen_record_enhance", false)
    val SHADE_WALLPAPER_ZOOM_FOLLOW = shadeWallpaperZoom.bool("shade_wallpaper_zoom_follow", false)
    val WINDOW_ANIMATION_CORNER_RADIUS = launcherAndSystemUi.bool("window_animation_corner_radius", false)

    // SystemUI sub-feature switches
    val CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED = systemUi.bool("Custom_StatusBarClockTextSizeEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED = systemUi.bool("Custom_StatusBarClockLetterSpacingEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED = systemUi.bool("Custom_StatusBarClockTextColorEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD = systemUi.bool("Custom_StatusBarClockTextBold", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC = systemUi.bool("Custom_StatusBarClockTextItalic", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED = systemUi.bool("Custom_ControlCenterDateTextSizeEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED = systemUi.bool("Custom_ControlCenterDateLetterSpacingEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED = systemUi.bool("Custom_ControlCenterDateTextColorEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD = systemUi.bool("Custom_ControlCenterDateTextBold", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_ITALIC = systemUi.bool("Custom_ControlCenterDateTextItalic", false)
    val CUSTOM_QS_COLOR = systemUi.bool("custom_qs_color", false)
    val CUSTOM_LABEL_COLOR = systemUi.bool("custom_label_color", false)
    val CUSTOM_SECOND_LABEL_COLOR = systemUi.bool("custom_second_label_color", false)
    val CUSTOM_HEAD_UP_TILE_1_COLOR = systemUi.bool("custom_head_up_tile_1_color", false)
    val CUSTOM_HEAD_UP_TILE_1_BG_COLOR = systemUi.bool("custom_head_up_tile_1_bg_color", false)
    val CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR = systemUi.bool("custom_head_up_tile_1_label_color", false)
    val CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR = systemUi.bool("custom_head_up_tile_1_second_label_color", false)
    val CUSTOM_HEAD_UP_TILE_2_COLOR = systemUi.bool("custom_head_up_tile_2_color", false)
    val CUSTOM_HEAD_UP_TILE_2_BG_COLOR = systemUi.bool("custom_head_up_tile_2_bg_color", false)
    val CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR = systemUi.bool("custom_head_up_tile_2_label_color", false)
    val CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR = systemUi.bool("custom_head_up_tile_2_second_label_color", false)
    val CUSTOM_HEAD_UP_TILES = systemUi.bool("custom_head_up_tiles", false)
    val CUSTOMIZE_SLIDER_STYLE_VALUE = systemUi.bool("customize_slider_style_value", false)

    // SystemUI internal backup keys
    val CUSTOMIZE_SLIDER_STYLE_PREVIOUS = appLocal.bool("customize_slider_style_previous", false)
    val CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE = appLocal.bool("customize_slider_style_previous_value", false)

    // SystemUI RealWatts sub-feature switches
    val SYSTEMUI_REALWATTS_SHOW_VOLTAGE = systemUi.bool("systemui_realwatts_show_voltage", false)
    val SYSTEMUI_REALWATTS_SHOW_CURRENT = systemUi.bool("systemui_realwatts_show_current", false)
    val SYSTEMUI_REALWATTS_SHOW_POWER = systemUi.bool("systemui_realwatts_show_power", true)
    val SYSTEMUI_REALWATTS_SHOW_TEMPERATURE = systemUi.bool("systemui_realwatts_show_temperature", false)
    val SYSTEMUI_REALWATTS_SHOW_INDICATOR = systemUi.bool("systemui_realwatts_show_indicator", true)
    val SYSTEMUI_REALWATTS_CUSTOM_FORMAT_ENABLED = systemUi.bool("systemui_realwatts_custom_format_enabled", false)

    val REMOVE_BLACKLIST = settings.bool("remove_blacklist", false)
    val ALLOW_DISPLAY_DOLBY = settingsAndSystemUi.bool("allow_display_dolby", false)
    val PERMISSION_CONTROLLER_HOOK = permissionController.bool("PermissionControllerHook", false)
    val AUTO_OWNER_INFO = systemUi.bool("auto_owner_info", false)
    val OWNER_INFO_OVERRIDE_DEVICE = systemUi.bool("owner_info_override_device", false)
    val SPLIT_SCREEN_MANDATORY = settingsAndSystemServer.bool("Split_Screen_mandatory", false)
    val APP_DETAILS = settings.bool("app_details", false)
    val SETTINGS_APP_ICON_UNMASK = settings.bool("settings_app_icon_unmask", false)
    val SETTINGS_KEYBOARD_REPEAT_KEYS = settings.bool("settings_keyboard_repeat_keys", false)
    val ZTOOL_SETTINGS_ENTRY = settings.bool("ztool_settings_entry", false)
    val ZTOOL_SETTINGS_SHOW_ALL_APPS = appLocal.bool("ztool_settings_show_all_apps", false)
    val HIDE_OTA_UPDATE_HINT = settings.bool("hide_ota_update_hint", false)
    val ALLOW_ADD_LANGUAGE = settings.bool("allow_add_language", false)

    // Settings sub-feature switches
    val ABOUT_DEVICE_INFO_MODEL_ENABLED = settings.bool("about_device_info_model_enabled", false)
    val ABOUT_DEVICE_INFO_CPU_ENABLED = settings.bool("about_device_info_cpu_enabled", false)
    val ABOUT_DEVICE_INFO_RAM_ENABLED = settings.bool("about_device_info_ram_enabled", false)
    val ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N =
        settings.bool("about_device_info_ram_expansion_i18n", false)
    val ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO =
        settings.bool("about_device_info_ram_expansion_auto", false)
    val ABOUT_DEVICE_INFO_ROM_ENABLED = settings.bool("about_device_info_rom_enabled", false)
    val ABOUT_DEVICE_INFO_SOFTWARE_ENABLED = settings.bool("about_device_info_software_enabled", false)
    val ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED =
        settings.bool("about_device_info_android_version_enabled", false)
    val ABOUT_DEVICE_INFO_HEADER_ENABLED = settings.bool("about_device_info_header_enabled", false)
    val ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME = settings.bool("about_device_info_header_auto_frame", false)
    val ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME =
        settings.bool("about_device_info_header_extract_device_frame", false)

    val DISABLE_SCAN_APK = packageInstaller.bool("disable_scanAPK", false)
    val ALWAYS_ALLOW_PERMISSION = packageInstaller.bool("Always_AllowPermission", false)
    val SKIP_WARN_PAGE = packageInstaller.bool("Skip_WarnPage", false)
    val DISABLE_INSTALLER_AD = packageInstaller.bool("disable_installerAD", false)
    val PACKAGE_INSTALLER_STYLE_HOOK = packageInstaller.bool("packageInstallerStyle_hook", false)
    val PACKAGE_INSTALLER_V2_DARK_COLOR_FIX = packageInstaller.bool("package_installer_v2_dark_color_fix", false)
    val PACKAGE_INSTALLER_DISABLE_DELETE = packageInstaller.bool("package_installer_disable_delete", false)
    val PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX = packageInstaller.bool("package_installer_lock_delete_checkbox", false)
    val PACKAGE_INSTALLER_SHOW_APP_DETAILS = packageInstaller.bool("package_installer_show_app_details", false)
    val PACKAGE_INSTALLER_OEM_DIALOG_STYLE = packageInstaller.bool("package_installer_oem_dialog_style", false)

    val DISABLE_FORCE_STOP = launcher.bool("disable_force_stop", false)
    val ZUI_LAUNCHER_HOTSEAT = launcher.bool("zui_launcher_hotseat", false)
    val CUSTOM_GRID_SIZE = launcher.bool("CustomGridSize", false)
    val CLEAN_GLOBAL_SEARCH = launcher.bool("clean_global_search", false)
    val DISABLE_DOCK_BAR = launcher.bool("disable_dock_bar", false)
    // Removes only the dock background (plate, border and split line), keeping the icons.
    // See docs/research/zui_launcher_dock_background.md.
    val DISABLE_DOCK_BACKGROUND = launcher.bool("disable_dock_background", false)
    val LAUNCHER_RECENT_TASK_MEMORY_VIEW = launcher.bool("launcher_recent_task_memory_view", false)
    val LAUNCHER_NO_LABEL_MODE = launcher.bool("launcher_no_label_mode", false)
    val LAUNCHER_DRAWER_NO_LABEL_MODE = launcher.bool("launcher_drawer_no_label_mode", false)
    val LAUNCHER_LABEL_TEXT_SCALE = launcher.bool("launcher_label_text_scale", false)
    val LAUNCHER_DRAWER_LABEL_TEXT_SCALE = launcher.bool("launcher_drawer_label_text_scale", false)
    val LAUNCHER_HIDE_BLUE_POINT = launcher.bool("launcher_hide_blue_point", false)
    val DISMISS_CLOUD_FOLDER_CONFIRMATION = launcher.bool("dismiss_cloud_folder_confirmation", false)
    val DISABLE_RECENT_APPS_DISPLAY = launcher.bool("disable_recent_apps_display", false)
    val LAUNCHER_BATCH_UNINSTALL = launcher.bool("launcher_batch_uninstall", false)
    val LAUNCHER_SHARE_APP_SHORTCUT = launcher.bool("launcher_share_app_shortcut", false)
    val LAUNCHER_SHARE_APP_RENAME = launcher.bool("launcher_share_app_rename", false)
    val LAUNCHER_SHARE_APP_APKS = launcher.bool("launcher_share_app_apks", false)
    val LAUNCHER_POPUP_SHORTCUT_COLUMNS = launcher.bool("launcher_popup_shortcut_columns", false)
    val LAUNCHER_LIQUID_GLASS = launcher.bool("launcher_liquid_glass", false)
    val LAUNCHER_INTERRUPT_SENSITIVITY = launcher.bool("launcher_interrupt_sensitivity", false)
    val LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM = quickstepWallpaperZoom.bool("launcher_quickstep_wallpaper_zoom", false)
    val LAUNCHER_BIG_FOLDER_ALIGN = launcher.bool("big_folder_align", false)
    val LAUNCHER_BIG_FOLDER_SQUARE_STYLE = launcher.bool("launcher_big_folder_square_style", false)
    val LAUNCHER_BIG_FOLDER_STRIP_STYLE = launcher.bool("launcher_big_folder_strip_style", false)
    val LAUNCHER_BIG_FOLDER_WIDE_STYLE = launcher.bool("launcher_big_folder_wide_style", false)
    val LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE = launcher.bool("launcher_big_folder_external_title", false)
    val LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND =
        launcher.bool("launcher_big_folder_disable_background", false)
    val LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND =
        launcher.bool("launcher_small_folder_disable_background", false)
    // Crash guard for the host's big-folder blur update; on by default because the host
    // dereferences a null drag object there (see docs/research/zui_vs_oplus_launcher_grid_and_big_folder.md).
    val LAUNCHER_BIG_FOLDER_BLUR_GUARD = launcher.bool("launcher_big_folder_blur_guard", true)
    val LAUNCHER_APP_ICON_UNMASK = launcher.bool("launcher_app_icon_unmask", false)
    val LAUNCHER_APP_ICON_UNMASK_DYNAMIC = launcher.bool("launcher_app_icon_unmask_dynamic", false)
    val LAUNCHER_WIDE_GRID = launcher.bool("launcher_wide_grid", false)
    val LAUNCHER_WIDE_GRID_SQUARE = launcher.bool("launcher_wide_grid_square", false)
    val LAUNCHER_ICON_SCALE_OVERRIDE = launcher.bool("launcher_icon_scale_override", false)
    // Third-party ADW / CandyBar icon pack; the package key is the selected pack, empty = none.
    val LAUNCHER_ICON_PACK = launcher.bool("launcher_icon_pack", false)
    val LAUNCHER_ICON_PACK_PACKAGE = launcher.string("launcher_icon_pack_package", "")

    // Launcher sub-feature switches + internal keys
    val REMOVE_HOT_WORD_VIEW = launcher.bool("remove_hot_word_view", false)
    val REMOVE_SEARCH_RECOMMEND = launcher.bool("remove_search_recommend", false)
    val BEAUTIFY_RAM_INFO = launcher.bool("beautify_ram_info", false)
    val FORCE_STOP_WHITE_LIST_ENABLE = launcher.bool("ForceStopWhiteListEnable", false)
    val ZUI_LAUNCHER_HOTSEAT_BACKUP = appLocal.bool("zui_launcher_hotseat_backup", false)
    val DISABLE_DOCK_WARNING_CONFIRMED = appLocal.bool("disable_dock_warning_confirmed", false)

    val AUTO_MISTAKE_TOUCH = gameService.bool("auto_mistake_touch", false)
    val DISABLE_GAME_AUDIO = systemServer.bool("disable_GameAudio", false)
    val DISABLE_GAME_AUDIO_APP = gameService.bool("disable_GameAudio_app", false)
    // Master switch of the game-tool model disguise; the target model lives in
    // DeviceModelCatalog and is picked through DEVICE_DISGUISE_MODEL below.
    val DISGUISE_TB322FC = gameService.bool("disguise_TB322FC", false)
    val FIX_CPU_CLOCK = gameService.bool("Fix_CpuClock", false)
    val FIX_SOC_TEMP = gameService.bool("Fix_SocTemp", false)
    val MISTAKE_TOUCH_WHITE_LIST = gameService.bool("MistakeTouchWhiteList", false)

    val DISABLE_OTA_CHECK = ota.bool("disable_OtaCheck", false)
    val OTA_LOCAL_INSTALL_SAF = otaAndTbEngine.bool("ota_local_install_saf", false)
    val CUSTOM_OTA_PARAMETERS = tbEngine.bool("custom_ota_parameters", false)
    val NO_AUTO_OTA_INSTALL = ota.bool("no_auto_ota_install", false)
    val BLOCK_OTA_INSTALL_DIALOG = ota.bool("block_ota_install_dialog", false)
    val HIDE_OTA_NOTIFICATIONS = ota.bool("hide_ota_notifications", false)
    val OTA_CHANGELOG_LINE_SPACING = ota.bool("ota_changelog_line_spacing", false)

    val DISABLE_TB_ENGINE_AUTO_DOWNLOAD = tbEngine.bool("disable_tbengine_auto_download", false)
    val DISABLE_TB_ENGINE_AUTO_INSTALL = tbEngine.bool("disable_tbengine_auto_install", false)
    val DISABLE_TB_ENGINE_APP_UPDATE = tbEngine.bool("disable_tbengine_app_update", false)
    val DISABLE_TB_ENGINE_PUSH = tbEngine.bool("disable_tbengine_push", false)
    val DISABLE_TB_ENGINE_REPORTING = tbEngine.bool("disable_tbengine_reporting", false)
    val SIGN_TB_ENGINE_LOCAL_OTA = tbEngine.bool("sign_tbengine_local_ota", false)

    // Lenovo device service (com.lenovo.lsf.device) choke switches
    val DISABLE_LSF_DEVICE_PUSH = lenovoDeviceService.bool("disable_lsf_device_push", false)
    val DISABLE_LSF_DEVICE_AUTO_INSTALL = lenovoDeviceService.bool("disable_lsf_device_auto_install", false)
    val DISABLE_LSF_DEVICE_APP_LIST_REPORTING =
        lenovoDeviceService.bool("disable_lsf_device_app_list_reporting", false)
    val DISABLE_TAB_PUSHOUT_SDAC = tabPushout.bool("disable_tab_pushout_sdac", false)

    val PP_BLOCK_POWER_POLICY_SYNC = zuiPerformance.bool("pp_block_power_policy_sync", false)
    val PP_BLOCK_GAME_POLICY_UPDATE = zuiPerformance.bool("pp_block_game_policy_update", false)

    val CHARGE_ANIMATION_FIX = wallpaperSettings.bool("charge_animation_fix", false)
    val DESKTOP_LIVE_WALLPAPER = systemUi.bool("desktop_live_wallpaper", false)
    // Auto-brightness curve offset maintained via Settings.System screen_auto_brightness_adj
    val AUTO_BRIGHTNESS_OFFSET = systemUi.bool("auto_brightness_offset", false)

    val DOCUMENTS_UI_BYPASS = documentsUi.bool("documents_ui_bypass", false)

    val DISABLE_ALL_VIRUS_SCANS = safeCenter.bool("disable_all_virus_scans", false)
    val DEFAULT_ENABLE_AUTORUN = safeCenter.bool("default_enable_autorun", false)

    val AUTO_ACCEPT_FILE_TRANSFER = mobileDesktop.bool("auto_accept_file_transfer", false)
    val BYPASS_SHARE_WARNING = mobileDesktop.bool("bypass_share_warning", false)
    val DISABLE_NEARBY_SHARE_COUNTDOWN = mobileDesktop.bool("disable_nearby_share_countdown", false)

    val HALF_WIDTH_PUNCT = systemServer.bool("half_width_punct", false)
    val SOGOU_ENTER_KEY = sogouIme.bool("sogou_enter_key", false)
    val RESOLVER_MENU_ENHANCE = resolverAndSystemServer.bool("resolver_menu_enhance", false)
    val RESOLVER_OPEN_AUTO_LAUNCH_SINGLE = systemServer.bool("resolver_open_auto_launch_single", false)
    val RESOLVER_DIRECT_SHARE_HIDE_ALL = zuiResolver.bool("resolver_direct_share_hide_all", false)
    val RESOLVER_SHARE_DELETE_SCREENSHOT = resolverAndSystemServer.bool("resolver_share_delete_screenshot", false)
    val RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER =
        zuiResolver.bool("resolver_share_delete_screenshot_remember", false)
    val AUTO_CHECK_UPDATE = appLocal.bool("auto_check_update", true)
    // App-local behavior: fetch the release feed through the ghproxy mirror first
    val USE_GH_PROXY_FOR_UPDATE = appLocal.bool("use_gh_proxy_for_update", false)
    // App-local behavior: exclude ZTool's own tasks from the recents overview
    val HIDE_FROM_RECENTS = appLocal.bool("hide_from_recents", false)
    val YIYAN = systemUi.bool("YiYan", false)
    val IS_SYSTEMUI_PERMISSION_CONFIRMED = appLocal.bool("isSystemUIPermissionConfirmed", false)
    val IS_CONFIG_UPGRADED = appLocal.bool("isConfigUpgraded", false)

    // ═══════════════════════════════════════════════════════════
    // Int keys
    // ═══════════════════════════════════════════════════════════

    // Persisted value is the Android log priority of a [LogLevel] entry
    val LOG_LEVEL = appLocal.int("log_level", LogLevel.DEFAULT.priority)
    val CUSTOM_LAUNCHER_ROW = launcher.int("CustomLauncherRow", 4)
    val CUSTOM_LAUNCHER_COLUMN = launcher.int("CustomLauncherColumn", 6)
    val LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT = launcher.int("launcher_popup_shortcut_columns_count", 7)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR = systemUi.int("Custom_StatusBarClockTextColor", 0xFFFFFFFF.toInt())
    val SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE = systemUi.int("systemui_battery_normal_charging_color_value", 0xFF34C759.toInt())
    val SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE = systemUi.int("systemui_battery_fast_charging_color_value", 0xFFBF5AF2.toInt())
    val SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE = systemUi.int("systemui_battery_performance_color_value", 0xFF0A84FF.toInt())
    val SYSTEMUI_BATTERY_LOW_COLOR_VALUE = systemUi.int("systemui_battery_low_color_value", 0xFFFF0000.toInt())
    val SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE = systemUi.int("systemui_battery_power_save_color_value", 0xFFCC8E47.toInt())
    val SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE = systemUi.int("systemui_battery_health_frame_color_value", 0xFF18AD74.toInt())
    val SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD = systemUi.int("systemui_battery_low_blink_threshold", 15)
    // ZUI dialog pills: corner radius in dp (0 = square, > half the button height = pill)
    // and the two fills used when ZUI_DIALOG_FOLLOW_SYSTEM_COLORS is off.
    val ZUI_DIALOG_BUTTON_RADIUS = userManaged.int("zui_dialog_button_radius_dp", 22)
    val ZUI_DIALOG_POSITIVE_COLOR = userManaged.int("zui_dialog_positive_color", 0xFF3482FF.toInt())
    val ZUI_DIALOG_NEGATIVE_COLOR = userManaged.int("zui_dialog_negative_color", 0xFF454545.toInt())
    // Single-colour loading animations; ignored by styles that ship their own palette.
    val ZUI_LOADING_INDICATOR_COLOR = userManaged.int("zui_loading_indicator_color", 0xFF3482FF.toInt())
    // M3 switch track accent used when ZUI_SWITCH_FOLLOW_SYSTEM_COLORS is off.
    val ZUI_SWITCH_TRACK_COLOR = userManaged.int("zui_switch_track_color", 0xFF3482FF.toInt())
    val NOTIFY_NUM_SIZE = systemUi.int("notify_num_size", 4)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR = systemUi.int("Custom_ControlCenterDateTextColor", 0xFFFFFFFF.toInt())
    val TILE_ROUND_CORNER_RADIUS = systemUi.int("tile_round_corner_radius", 96)
    val HEAD_UP_ROUND_CORNER_RADIUS = systemUi.int("head_up_round_corner_radius", 32)
    val SLIDER_ROUND_CORNER_RADIUS = systemUi.int("slider_round_corner_radius", 32)
    val SLIDER_COLOR_VALUE = systemUi.int("slider_color_value", 0xFFADD8E6.toInt())
    val CUSTOM_QS_ACTIVE_COLOR_VAL = systemUi.int("custom_qs_active_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_LABEL_ACTIVE_COLOR_VAL = systemUi.int("custom_label_active_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL = systemUi.int("custom_second_label_active_color_val", 0xbfffffff.toInt())
    val CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL = systemUi.int("custom_head_up_tile_1_bg_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL = systemUi.int("custom_head_up_tile_1_label_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL = systemUi.int("custom_head_up_tile_1_second_label_color_val", 0xbfffffff.toInt())
    val CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL = systemUi.int("custom_head_up_tile_2_bg_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL = systemUi.int("custom_head_up_tile_2_label_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL = systemUi.int("custom_head_up_tile_2_second_label_color_val", 0xbfffffff.toInt())
    val NOTIFICATION_CENTER_BLUR_PERCENT = systemUi.int("notification_center_blur_percent", 0)
    // Signed percentage in [-100, 100] mapped linearly to screen_auto_brightness_adj [-1.0, 1.0]
    val AUTO_BRIGHTNESS_OFFSET_VALUE = systemUi.int("auto_brightness_offset_value", 0)
    val SCREEN_ON_OFF_ANIMATION_MS = systemServer.int("screen_on_off_animation_ms", 400)
    val QS_PANEL_WIDTH_PERCENT = systemUi.int("qs_panel_width_percent", 80)
    val QS_TILE_COLUMNS = systemUi.int("qs_tile_columns", 7)
    val PORTRAIT_SPLIT_SHADE_TILE_COLUMNS = systemUi.int("portrait_split_shade_tile_columns", 4)
    val CHARGE_ANIMATION_DURATION_MS = systemUi.int("charge_animation_duration_ms", 3500)
    val WINDOW_ANIMATION_CORNER_RADIUS_DP = launcherAndSystemUi.int("window_animation_corner_radius_dp", 17)
    val LOCK_SCREEN_CLOCK_COLOR_VALUE = systemUi.int("lock_screen_clock_color_value", 0xFFFFFFFF.toInt())
    // Side inset (dp) kept between workspace grid and the left/right screen edges
    // when LAUNCHER_WIDE_GRID is on; 0 = flush to the edges. The hook converts dp to
    // px using the launcher process density. Bottom dock area and top search bar are
    // never touched. When LAUNCHER_WIDE_GRID_SQUARE is set, the inset is computed by
    // the hook to produce square cells and this value is ignored.
    val LAUNCHER_WIDE_GRID_SIDE_INSET = launcher.int("launcher_wide_grid_side_inset", 0)
    // Sidebar drawer capacity (the host hard-codes 5) and how many leading slots are
    // filled from recently used freeform apps; the remaining slots follow the order
    // the user arranges in the drawer's edit mode.
    val SIDEBAR_DRAWER_SLOTS = freeformSidebar.int("sidebar_drawer_slots", 8)
    val SIDEBAR_DRAWER_RECENT_SLOTS = freeformSidebar.int("sidebar_drawer_recent_slots", 2)
    // Percent of the current display width/height at which a resized freeform window
    // switches to fullscreen; whichever dimension is reached first wins
    val LAUNCHER_FREEFORM_FULLSCREEN_WIDTH_PERCENT =
        systemUi.int("launcher_freeform_fullscreen_width_percent", 85)
    val LAUNCHER_FREEFORM_FULLSCREEN_HEIGHT_PERCENT =
        systemUi.int("launcher_freeform_fullscreen_height_percent", 85)
    val LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT =
        launcher.int("launcher_freeform_swipe_top_percent", 20)
    val LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT =
        launcher.int("launcher_freeform_swipe_left_percent", 0)
    val LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT =
        launcher.int("launcher_freeform_swipe_right_percent", 0)
    val LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP =
        launcher.int("launcher_freeform_swipe_corner_radius_dp", 24)
    // Freeform edge bubble: percentage of the window width that must hang offscreen
    // before the window docks into a bubble; fully on-screen windows never dock
    val FREEFORM_EDGE_BUBBLE_TRIGGER_PERCENT =
        systemServerAndSystemUi.int("freeform_edge_bubble_trigger_percent", 50)

    // Selected CPU core index for CpuFrequencyFix (-1 = Auto / highest core)
    val FIX_CPU_CLOCK_CORE = gameService.int("fix_cpu_clock_core", -1)

    // Cached thermal_zoneN index matching FIX_SOC_TEMP_ZONE_TYPE for O(1) lookup (-1 = unset)
    val FIX_SOC_TEMP_ZONE_INDEX_HINT = gameService.int("fix_soc_temp_zone_index_hint", -1)
    val OTA_CHANGELOG_LINE_SPACING_DP = ota.int("ota_changelog_line_spacing_dp", 6)
    // Nearby share auto-off timeout in minutes when DISABLE_NEARBY_SHARE_COUNTDOWN is on; 0 = never
    val NEARBY_SHARE_AUTO_OFF_MINUTES = mobileDesktop.int("nearby_share_auto_off_minutes", 0)

    // ═══════════════════════════════════════════════════════════
    // Float keys
    // ═══════════════════════════════════════════════════════════

    val CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE = systemUi.float("Custom_StatusBarClockTextSize", 16.0f)
    val CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING = systemUi.float("Custom_StatusBarClockLetterSpacing", 0.1f)
    val SYSTEMUI_NETWORK_SPEED_REFRESH_INTERVAL = systemUi.float("systemui_network_speed_refresh_interval", 3.0f)
    val SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD = systemUi.float("systemui_network_speed_hide_threshold", 10f)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE = systemUi.float("Custom_ControlCenterDateTextSize", 16.0f)
    val CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING = systemUi.float("Custom_ControlCenterDateLetterSpacing", 0.1f)
    // Icon scale multiplier overriding Utilities#getCustomedIconScale in the launcher,
    // bypassing its 0.6~1.3 clamp. Only read when LAUNCHER_ICON_SCALE_OVERRIDE is on.
    val LAUNCHER_ICON_SCALE_VALUE = launcher.float("launcher_icon_scale_value", 1.0f)
    val LAUNCHER_LABEL_TEXT_SCALE_VALUE = launcher.float("launcher_label_text_scale_value", 1.0f)
    val LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE = launcher.float("launcher_drawer_label_text_scale_value", 1.0f)

    // ═══════════════════════════════════════════════════════════
    // String keys
    // ═══════════════════════════════════════════════════════════

    // Target model code for the game-tool disguise; must be one of the codes the
    // installed game service knows (DeviceModelCatalog), TB322FC is the shipped default.
    val DEVICE_DISGUISE_MODEL = gameService.string("device_disguise_model", "TB322FC")

    val MISTAKE_TOUCH_WHITE_LIST_GAME = gameService.string("MistakeTouchWhiteListGame", "")
    val FORCE_STOP_WHITE_LIST = launcher.string("ForceStopWhiteList", "")
    // Reading apps exempted from the clipboard access toast; comma-separated
    val CLIPBOARD_ACCESS_TOAST_PACKAGES = systemServer.string("clipboard_access_toast_packages", "")
    val CUSTOM_OTA_TARGET_VERSION_NAME = tbEngine.string("Custom_ota_target_versionName", "")
    val CUSTOM_OTA_TARGET_DEVICE_ID = tbEngine.string("Custom_ota_target_deviceID", "")
    val TB_ENGINE_OTA_PRIVATE_KEY = tbEngine.string("tbengine_ota_private_key", "")
    val TB_ENGINE_OTA_PUBLIC_KEY = tbEngine.string("tbengine_ota_public_key", "")
    val TB_ENGINE_OTA_CERT = tbEngine.string("tbengine_ota_cert", "")
    val TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN = appLocal.string("tbengine_ota_sign_oneshot_token", "")
    val ABOUT_DEVICE_INFO_MODEL = settings.string("about_device_info_model", "")
    val ABOUT_DEVICE_INFO_CPU = settings.string("about_device_info_cpu", "")
    val ABOUT_DEVICE_INFO_RAM = settings.string("about_device_info_ram", "")
    val ABOUT_DEVICE_INFO_RAM_EXPANSION = settings.string("about_device_info_ram_expansion", "")
    val ABOUT_DEVICE_INFO_ROM = settings.string("about_device_info_rom", "")
    val ABOUT_DEVICE_INFO_SOFTWARE = settings.string("about_device_info_software", "")
    val ABOUT_DEVICE_INFO_ANDROID_VERSION = settings.string("about_device_info_android_version", "")
    val ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE =
        settings.string("about_device_info_header_frame_fit_mode", "proportional")
    val AI_INPUT_EXPAND_SIGNS = systemServer.string("AI_INPUT_EXPAND_SIGNS", "")
    // Waveform rewrite rules as "source:target,source:target" (see PenHapticWaveformIds)
    val PEN_HAPTIC_WAVEFORM_REDIRECT_RULES =
        systemServer.string("pen_haptic_waveform_redirect_rules", "")
    // Forced half-width punctuation list; canonical ASCII forms, parsed with
    // fullwidth/halfwidth normalization and auto pairing on the hook side
    val HALF_WIDTH_PUNCT_SIGNS = systemServer.string("half_width_punct_signs", "#*-+=&%^")
    val SOGOU_ENTER_KEY_MODE = sogouIme.string("sogou_enter_key_mode", "enter_send")
    val CUSTOM_CONTROL_CENTER_DATE_FORMAT = systemUi.string("Custom_ControlCenterDateFormat", "yyyy年MM月dd日 EEEE")
    // Default lock-screen quote fetches the xygeng quote API; regex extracts the "content" field from the response
    val API_URL = systemUi.string("API_URL", "https://api.xygeng.cn/one")
    val REGULAR = systemUi.string("Regular", "\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    val OWNER_INFO_SOURCE = systemUi.string("owner_info_source", OwnerInfoQuoteSources.NETWORK_API)
    val CUSTOM_STATUSBAR_CLOCK_FORMAT = systemUi.string("Custom_StatusBarClockFormat", "")
    val CHARGE_WATTS_SELECTED_OPTION = appLocal.string("charge_watts_selected_option", "")
    val SYSTEMUI_REALWATTS_CUSTOM_FORMAT = systemUi.string("systemui_realwatts_custom_format", "")
    val DESKTOP_LIVE_WALLPAPER_SCALE_MODE = systemUi.string("desktop_live_wallpaper_scale_mode", "fit")
    val SHADE_WALLPAPER_ZOOM_MODE =
        shadeWallpaperZoom.string("shade_wallpaper_zoom_mode", WallpaperZoomModes.CONTINUOUS)
    val LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE =
        quickstepWallpaperZoom.string("launcher_quickstep_wallpaper_zoom_mode", WallpaperZoomModes.CONTINUOUS)
    // Enum name from LoadingIndicatorStyle; an unknown value falls back to the default style.
    val ZUI_LOADING_INDICATOR_STYLE = userManaged.string("zui_loading_indicator_style", "cube_grid")
    // Enum names from SwitchStyle / SwitchMark; unknown values fall back to the defaults.
    val ZUI_SWITCH_STYLE_KIND = userManaged.string("zui_switch_style_kind", "indicator")
    val ZUI_SWITCH_MARK = userManaged.string("zui_switch_mark", "check")
    // Enum prefValue from BatteryIndicatorStyle; unknown values fall back to default_framed.
    val SYSTEMUI_BATTERY_INDICATOR_STYLE =
        systemUi.string("systemui_battery_indicator_style", "default_framed")
    // Enum prefValue from SegmentedChargingStyle; unknown values fall back to fill_from_empty.
    val SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE =
        systemUi.string("systemui_battery_segmented_charging_style", "fill_from_empty")

    // Sysfs frequency filename read by CpuFrequencyFix
    val FIX_CPU_CLOCK_NODE = gameService.string("fix_cpu_clock_node", "scaling_cur_freq")

    // Thermal zone type name selected for SocTemperatureFix (empty = Auto)
    val FIX_SOC_TEMP_ZONE_TYPE = gameService.string("fix_soc_temp_zone_type", "")

    // ZuiIntentResolver customization rule lists (JSON arrays)
    val RESOLVER_OPEN_BLOCKED = zuiResolver.string("resolver_open_blocked", "")
    val RESOLVER_OPEN_PINNED = zuiResolver.string("resolver_open_pinned", "")
    val RESOLVER_SHARE_BLOCKED = zuiResolver.string("resolver_share_blocked", "")
    val RESOLVER_SHARE_PINNED = zuiResolver.string("resolver_share_pinned", "")
    val RESOLVER_DIRECT_SHARE_BLOCKED = zuiResolver.string("resolver_direct_share_blocked", "")
    val RESOLVER_DIRECT_SHARE_PINNED = zuiResolver.string("resolver_direct_share_pinned", "")

    // Control Center Head-Up tile slot replacements (empty = system default)
    val HEAD_UP_TILE_SLOT_1 = systemUi.string("head_up_tile_slot_1", "")
    val HEAD_UP_TILE_SLOT_2 = systemUi.string("head_up_tile_slot_2", "")
}
