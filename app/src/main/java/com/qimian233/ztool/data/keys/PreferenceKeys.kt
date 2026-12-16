package com.qimian233.ztool.data.keys

/** A boolean preference key and its default value. */
data class BoolKey(val name: String, val default: Boolean)
data class IntKey(val name: String, val default: Int)
data class FloatKey(val name: String, val default: Float)
data class StringKey(val name: String, val default: String)

object PreferenceKeys {

    // Boolean keys (hook enable switches + sub-feature switches + app settings)

    // for test hook only
    val TEST_HOOK = BoolKey("test_hook", false)

    // Cross-app ZUI dialog skin; which apps it reaches comes from the LSPosed scope.
    // Both switches are independent: filled button containers and the panel separator.
    val ZUI_DIALOG_SKIN = BoolKey("zui_dialog_skin", false)
    val ZUI_DIALOG_HIDE_DIVIDER = BoolKey("zui_dialog_hide_divider", false)
    // Pill appearance: colors come from the host theme unless this switch is turned off,
    // in which case the two ARGB values below are used verbatim.
    val ZUI_DIALOG_FOLLOW_SYSTEM_COLORS = BoolKey("zui_dialog_follow_system_colors", true)
    // Replaces the ProgressDialogX spinner. The switch gates the whole replacement; the
    // style string picks which animation the hook installs, so adding a style needs no new key.
    val ZUI_LOADING_INDICATOR = BoolKey("zui_loading_indicator", false)
    // Restyles `zui.widget.Switch` (and plain `android.widget.Switch`): the switch gates the
    // module, the two strings below pick the indicator/M3 look and which marks are drawn.
    val ZUI_SWITCH_STYLE = BoolKey("zui_switch_style", false)
    // M3 track accent: the stock ZUI/system track colour unless the user supplies an ARGB.
    val ZUI_SWITCH_FOLLOW_SYSTEM_COLORS = BoolKey("zui_switch_follow_system_colors", true)
    // Indicator colour: the host accent unless this switch is off, in which case the ARGB
    // value below is used. Styles with a built-in palette ignore it silently.
    val ZUI_LOADING_INDICATOR_FOLLOW_SYSTEM_COLORS =
        BoolKey("zui_loading_indicator_follow_system_colors", true)

    val DISABLE_FLAG_SECURE = BoolKey("disable_flag_secure", false)
    val BYPASS_WEAK_BIOMETRIC_TIMEOUT = BoolKey("bypass_weak_biometric_timeout", false)
    val ALLOW_GET_PACKAGES = BoolKey("allow_get_packages", false)
    val ALLOW_UNTRUSTED_TOUCH = BoolKey("allow_untrusted_touch", false)
    val ALLOW_ALL_RESTRICTED_SETTINGS = BoolKey("allow_all_restricted_settings", false)
    val FORCE_SCREEN_ON_OFF_ANIMATION = BoolKey("force_screen_on_off_animation", false)
    val AI_INPUT_EXPAND = BoolKey("ai_input_expand", false)
    val KEEP_ROTATION = BoolKey("keep_rotation", false)
    // PC/work desktop follows the device orientation instead of being pinned to landscape
    val WORK_MODE_PORTRAIT = BoolKey("work_mode_portrait", false)
    val ALLOW_RELATIVE_APP_LAUNCH = BoolKey("allow_relative_app_launch", false)
    val FORCE_RELATIVE_APP_FREEFORM = BoolKey("force_relative_app_freeform", false)
    val LAUNCHER_FORCE_FREEFORM_ENTRY = BoolKey("launcher_force_freeform_entry", false)
    // Custom QuickStep swipe-up floating-window trigger zone (top height & left/right margins)
    val LAUNCHER_FREEFORM_SWIPE_TRIGGER = BoolKey("launcher_freeform_swipe_trigger", false)
    val LAUNCHER_FREEFORM_SWIPE_ROUNDED = BoolKey("launcher_freeform_swipe_rounded", false)
    // Unlocks hidden and system apps in ZUI's native floating-window and split-screen lists
    val UNLOCK_OV_COMMON_APP_LIST = BoolKey("unlock_ov_common_app_list", false)
    val FREEFORM_EDGE_BUBBLE = BoolKey("freeform_edge_bubble", false)
    // Launcher-side fullscreen trigger for the freeform corner resize; replaces the
    // host's screen-area/width/height rules with the user's percentages
    val LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD =
        BoolKey("launcher_freeform_fullscreen_threshold", false)
    // Bottom-edge freeform drag resizes proportionally instead of the quick-swipe gesture;
    // only meaningful while the fullscreen-threshold feature above is enabled
    val SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE =
        BoolKey("system_ui_freeform_bottom_edge_resize", false)
    val SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE =
        BoolKey("system_ui_corner_handle_auto_hide", true)
    // Freeform caption strip: drop the forced captionBar inset so the app fills the
    // window top and only the 50 dp handle stays touchable
    val SYSTEM_UI_FREEFORM_NO_FOREHEAD =
        BoolKey("system_ui_freeform_no_forehead", false)
    // Freeform forehead background: sample pixels from the app's top bar strip in tablet
    // freeform mode; mutually exclusive with SYSTEM_UI_FREEFORM_NO_FOREHEAD
    val SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE =
        BoolKey("system_ui_freeform_forehead_color_sample", false)
    // Nonlinear spring/easing scale animations for freeform open, close, edge-dock and bubble-restore
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM =
        BoolKey("system_ui_freeform_nonlinear_anim", false)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN =
        BoolKey("system_ui_freeform_nonlinear_anim_open", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE =
        BoolKey("system_ui_freeform_nonlinear_anim_close", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE =
        BoolKey("system_ui_freeform_nonlinear_anim_bounds_change", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK =
        BoolKey("system_ui_freeform_nonlinear_anim_edge_snap_back", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK =
        BoolKey("system_ui_freeform_nonlinear_anim_edge_dock", true)
    val SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE =
        BoolKey("system_ui_freeform_nonlinear_anim_bubble_restore", true)
    // Nonlinear expand/collapse transition for ZUX's freeform handle menu pill
    val SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM =
        BoolKey("system_ui_freeform_handle_menu_anim", false)
    // Sidebar (com.zui.freeform.sidebar) drawer: lifts the host's hard-coded 5-slot
    // limit and switches the drawer to a user-editable order. Module name of
    // SidebarDrawerHook.
    val SIDEBAR_DRAWER_ENHANCE = BoolKey("sidebar_drawer_enhance", false)
    val SIDEBAR_DRAWER_EDITABLE = BoolKey("sidebar_drawer_editable", true)
    // All-apps panel: group the grid by pinyin initial, and filter it from a search field
    val SIDEBAR_ALLAPPS_SECTIONS = BoolKey("sidebar_allapps_sections", true)
    val SIDEBAR_ALLAPPS_SEARCH = BoolKey("sidebar_allapps_search", true)
    // Keeps the expanded sidebar drawer open instead of auto-collapsing after 3 s of inactivity
    val SIDEBAR_DISABLE_AUTO_HIDE = BoolKey("sidebar_disable_auto_hide", false)
    val DISABLE_HBM_THERMAL_LIMIT = BoolKey("disable_hbm_thermal_limit", false)
    // Raise media stream volume steps to 150 (Xiaomi fine volume alignment)
    val FINE_VOLUME_STEPS = BoolKey("fine_volume_steps", false)
    // Non-linear volume key ramping: drop early key repeats, accelerating while held
    val VOLUME_KEY_NONLINEAR = BoolKey("volume_key_nonlinear", false)
    // Rewrite pen haptic waveform ids (continuous + impact) before they reach the pen
    val PEN_HAPTIC_WAVEFORM_REDIRECT = BoolKey("pen_haptic_waveform_redirect", false)
    // Remove system server safe volume limitation
    val DISABLE_SAFE_VOLUME_WARNING = BoolKey("disable_safe_volume_warning", false)
    // Suppress the system "displaying over other apps" notification
    val DISABLE_ALERT_WINDOW_NOTIFICATION = BoolKey("disable_alert_window_notification", false)
    // Keep the control-center volume slider showing the real stream level when a
    // volume write is rejected (see VolumeSliderFidelityHook)
    val VOLUME_SLIDER_FIDELITY = BoolKey("volume_slider_fidelity", false)
    // One-shot maintenance action marker: clears stale ZUI night-mode override
    // (ui_night_mode_override_on/off) via root; not read by any hook module
    val FIX_NIGHT_MODE_OVERRIDE = BoolKey("fix_night_mode_override", false)

    // System framework · clipboard: skip the "pasted from your clipboard" access
    // toast for the apps listed in CLIPBOARD_ACCESS_TOAST_PACKAGES
    val CLIPBOARD_ACCESS_TOAST_SUPPRESS = BoolKey("clipboard_access_toast_suppress", false)

    // System framework · package manager service (install restriction bypass group)
    val PKG_MGR_ALLOW_DOWNGRADE = BoolKey("pkg_mgr_allow_downgrade", false)
    val PKG_MGR_BYPASS_VERIFICATION = BoolKey("pkg_mgr_bypass_verification", false)
    val PKG_MGR_DISABLE_VERIFICATION_AGENT = BoolKey("pkg_mgr_disable_verification_agent", false)
    val PKG_MGR_BYPASS_DIGEST = BoolKey("pkg_mgr_bypass_digest", false)
    val PKG_MGR_USE_PREVIOUS_SIGNATURES = BoolKey("pkg_mgr_use_previous_signatures", false)
    val PKG_MGR_BYPASS_EXACT_SIG_MATCH = BoolKey("pkg_mgr_bypass_exact_sig_match", false)
    val PKG_MGR_BYPASS_SHARED_USER = BoolKey("pkg_mgr_bypass_shared_user", false)
    val PKG_MGR_ALLOW_HIDDEN_APIS_SYSTEM_APPS =
        BoolKey("pkg_mgr_allow_hidden_apis_for_system_apps", false)
    val PKG_MGR_BYPASS_ARSC_RESTRICTION = BoolKey("pkg_mgr_bypass_arsc_restrictions", false)

    val STATUSBAR_DISPLAY_SECONDS = BoolKey("StatusBarDisplay_Seconds", false)
    val STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE =
        BoolKey("statusbar_display_seconds_long_press_toggle", false)
    val CUSTOM_STATUSBAR_CLOCK = BoolKey("Custom_StatusBarClock", false)
    val STATUSBAR_CLOCK_RED_ONE = BoolKey("statusbar_clock_red_one", false)
    val SYSTEMUI_CHARGE_WATTS = BoolKey("systemui_charge_watts", false)
    val SYSTEMUI_REAL_WATTS = BoolKey("systemUI_RealWatts", false)
    val NOTIFICATION_ICON_LIMIT = BoolKey("notification_icon_limit", false)
    // Hides the dot placeholder drawn when the status bar runs out of notification-icon slots
    val HIDE_NOTIFICATION_OVERFLOW_DOT = BoolKey("hide_notification_overflow_dot", false)
    // Status bar ongoing activity chips (DynamicBar L2 & L3) fine-grained filter
    val STATUSBAR_CHIPS_FILTER = BoolKey("statusbar_chips_filter", false)
    val STATUSBAR_CHIPS_HIDE_NOTIFICATION = BoolKey("statusbar_chips_hide_notification", false)
    val STATUSBAR_CHIPS_HIDE_MEDIA = BoolKey("statusbar_chips_hide_media", false)
    val STATUSBAR_CHIPS_HIDE_CHARGING = BoolKey("statusbar_chips_hide_charging", false)
    val STATUSBAR_CHIPS_HIDE_FLASHLIGHT = BoolKey("statusbar_chips_hide_flashlight", false)
    val STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET =
        BoolKey("statusbar_chips_hide_bluetooth_headset", false)
    val STATUSBAR_CHIPS_HIDE_WELCOME_BACK = BoolKey("statusbar_chips_hide_welcome_back", false)
    val STATUSBAR_CHIPS_HIDE_CALL = BoolKey("statusbar_chips_hide_call", false)
    val STATUSBAR_CHIPS_HIDE_SCREEN_RECORD = BoolKey("statusbar_chips_hide_screen_record", false)
    val STATUSBAR_CHIPS_HIDE_SHARE_TO_APP = BoolKey("statusbar_chips_hide_share_to_app", false)
    val STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE =
        BoolKey("statusbar_chips_hide_cast_to_other_device", false)
    val CUSTOM_CONTROL_CENTER_DATE = BoolKey("Custom_ControlCenterDate", false)
    val CONTROL_CENTER_NO_TILE_LABELS = BoolKey("control_center_no_tile_labels", false)
    val MEDIA_OUTPUT_DIALOG_CENTER = BoolKey("media_output_dialog_center", false)
    // Default on: without it the tile dialog shows no media metadata and ignores album-art colors
    val MEDIA_OUTPUT_DIALOG_COLOR = BoolKey("media_output_dialog_color", true)
    val NO_CHARGE_ANIMATION = BoolKey("No_ChargeAnimation", false)
    val NATIVE_NOTIFICATION_ICON = BoolKey("NativeNotificationIcon", false)
    val SYSTEMUI_NETWORK_SPEED_SIZE = BoolKey("systemui_network_speed_size", false)
    val SYSTEMUI_NETWORK_SPEED_DOUBLELAYER = BoolKey("systemui_network_speed_doublelayer", false)
    val CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL = BoolKey("custom_network_speed_refresh_interval", false)
    val SYSTEMUI_NETWORK_SPEED_HIDE_SLOW = BoolKey("systemui_network_speed_hide_slow", false)
    val SYSTEMUI_NETWORK_SPEED_HIDE_BOTH = BoolKey("systemui_network_speed_hide_both", false)
    val SYSTEMUI_BATTERY_INDICATOR = BoolKey("systemui_battery_indicator", false)
    val SYSTEMUI_BATTERY_PERCENTAGE = BoolKey("systemui_battery_percentage", false)
    val SYSTEMUI_BATTERY_CHARGING_COLOR = BoolKey("systemui_battery_charging_color", false)
    val SYSTEMUI_BATTERY_PERFORMANCE_COLOR = BoolKey("systemui_battery_performance_color", false)
    val SYSTEMUI_BATTERY_PERCENT_BOLD = BoolKey("systemui_battery_percent_bold", false)
    val SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR =
        BoolKey("systemui_battery_segmented_classic_color", true)
    val SYSTEMUI_BATTERY_LOW_COLOR = BoolKey("systemui_battery_low_color", false)
    val SYSTEMUI_BATTERY_POWER_SAVE_COLOR = BoolKey("systemui_battery_power_save_color", false)
    val SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR = BoolKey("systemui_battery_health_frame_color", false)
    val FORCE_IMMERSIVE_MODE = BoolKey("force_immersive_mode", false)
    val FORCE_LENOVO_AOD = BoolKey("ForceLenovoAOD", false)
    val QS_ROUND_CORNER = BoolKey("qs_round_corner", false)
    val HEAD_UP_ROUND_CORNER = BoolKey("head_up_round_corner", false)
    val TILE_ROUND_CORNER = BoolKey("tile_round_corner", false)
    val SLIDER_ROUND_CORNER = BoolKey("slider_round_corner", false)
    val BRIGHTNESS_SLIDER_PERCENTAGE = BoolKey("brightness_slider_percentage", false)
    val VOLUME_SLIDER_PERCENTAGE = BoolKey("volume_slider_percentage", false)
    val CONTROL_CENTER_LONG_PRESS = BoolKey("control_center_long_press", false)
    val VOLUME_DETAIL_PANEL = BoolKey("volume_detail_panel", false)
    val HIDE_DETAIL_INDICATOR = BoolKey("hide_detail_indicator", false)
    val QS_COLOR = BoolKey("qs_color", false)
    val NOTIFICATION_CENTER_BLUR = BoolKey("notification_center_blur", false)
    val GUEST_MODE_CONTROLLER = BoolKey("guest_mode_controller", false)
    val EXPAND_QS_PANEL_PORTRAIT = BoolKey("expand_qs_panel_portrait", false)
    val PORTRAIT_SPLIT_SHADE = BoolKey("portrait_split_shade", false)
    val PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS = BoolKey("portrait_split_shade_custom_columns", false)
    val CUSTOMIZE_SLIDER_STYLE = BoolKey("customize_slider_style", false)
    val SWAP_SLIDERS_POSITION = BoolKey("swap_sliders_position", false)
    val CUSTOM_CHARGE_ANIMATION = BoolKey("custom_charge_animation", false)
    val CHARGE_ANIMATION_DURATION = BoolKey("charge_animation_duration", false)
    val FORCE_NATIVE_AOD = BoolKey("ForceNativeAOD", false)
    val LOCK_SCREEN_CLOCK_COLOR_CUSTOM = BoolKey("lock_screen_clock_color_custom", false)
    val FORCE_LONG_SCREENSHOT_AOSP = BoolKey("force_long_screenshot_aosp", false)
    val BYPASS_FACE_AUTH_TIMEOUT = BoolKey("bypass_face_auth_timeout", false)
    val SHADE_REBOUND_FIX = BoolKey("shade_rebound_fix", false)
    val SCREENSHOT_REMOVE_MIN_CROP_SIZE = BoolKey("screenshot_remove_min_crop_size", false)
    val AOSP_SCREEN_RECORD = BoolKey("aosp_screen_record", false)
    val AOSP_POWER_MENU = BoolKey("aosp_power_menu", false)
    val AOSP_POWER_MENU_COMPLETE_ACTIONS = BoolKey("aosp_power_menu_complete_actions", false)
    val ZUI_PHONE_POWER_MENU = BoolKey("zui_phone_power_menu", false)
    val ZUI_SCREEN_RECORD_LIVE_CHIP = BoolKey("zui_screen_record_live_chip", false)
    val ZUI_SCREEN_RECORD_ENHANCE = BoolKey("zui_screen_record_enhance", false)
    val SHADE_WALLPAPER_ZOOM_FOLLOW = BoolKey("shade_wallpaper_zoom_follow", false)
    val WINDOW_ANIMATION_CORNER_RADIUS = BoolKey("window_animation_corner_radius", false)

    // SystemUI sub-feature switches
    val CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED = BoolKey("Custom_StatusBarClockTextSizeEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED = BoolKey("Custom_StatusBarClockLetterSpacingEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED = BoolKey("Custom_StatusBarClockTextColorEnabled", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD = BoolKey("Custom_StatusBarClockTextBold", false)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC = BoolKey("Custom_StatusBarClockTextItalic", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED = BoolKey("Custom_ControlCenterDateTextSizeEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED = BoolKey("Custom_ControlCenterDateLetterSpacingEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED = BoolKey("Custom_ControlCenterDateTextColorEnabled", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD = BoolKey("Custom_ControlCenterDateTextBold", false)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_ITALIC = BoolKey("Custom_ControlCenterDateTextItalic", false)
    val CUSTOM_QS_COLOR = BoolKey("custom_qs_color", false)
    val CUSTOM_LABEL_COLOR = BoolKey("custom_label_color", false)
    val CUSTOM_SECOND_LABEL_COLOR = BoolKey("custom_second_label_color", false)
    val CUSTOM_HEAD_UP_TILE_1_COLOR = BoolKey("custom_head_up_tile_1_color", false)
    val CUSTOM_HEAD_UP_TILE_1_BG_COLOR = BoolKey("custom_head_up_tile_1_bg_color", false)
    val CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR = BoolKey("custom_head_up_tile_1_label_color", false)
    val CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR = BoolKey("custom_head_up_tile_1_second_label_color", false)
    val CUSTOM_HEAD_UP_TILE_2_COLOR = BoolKey("custom_head_up_tile_2_color", false)
    val CUSTOM_HEAD_UP_TILE_2_BG_COLOR = BoolKey("custom_head_up_tile_2_bg_color", false)
    val CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR = BoolKey("custom_head_up_tile_2_label_color", false)
    val CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR = BoolKey("custom_head_up_tile_2_second_label_color", false)
    val CUSTOM_HEAD_UP_TILES = BoolKey("custom_head_up_tiles", false)
    val CUSTOMIZE_SLIDER_STYLE_VALUE = BoolKey("customize_slider_style_value", false)

    // SystemUI internal backup keys
    val CUSTOMIZE_SLIDER_STYLE_PREVIOUS = BoolKey("customize_slider_style_previous", false)
    val CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE = BoolKey("customize_slider_style_previous_value", false)

    // SystemUI RealWatts sub-feature switches
    val SYSTEMUI_REALWATTS_SHOW_VOLTAGE = BoolKey("systemui_realwatts_show_voltage", false)
    val SYSTEMUI_REALWATTS_SHOW_CURRENT = BoolKey("systemui_realwatts_show_current", false)
    val SYSTEMUI_REALWATTS_SHOW_POWER = BoolKey("systemui_realwatts_show_power", true)
    val SYSTEMUI_REALWATTS_SHOW_TEMPERATURE = BoolKey("systemui_realwatts_show_temperature", false)
    val SYSTEMUI_REALWATTS_SHOW_INDICATOR = BoolKey("systemui_realwatts_show_indicator", true)
    val SYSTEMUI_REALWATTS_CUSTOM_FORMAT_ENABLED = BoolKey("systemui_realwatts_custom_format_enabled", false)

    val REMOVE_BLACKLIST = BoolKey("remove_blacklist", false)
    val ALLOW_DISPLAY_DOLBY = BoolKey("allow_display_dolby", false)
    val PERMISSION_CONTROLLER_HOOK = BoolKey("PermissionControllerHook", false)
    val AUTO_OWNER_INFO = BoolKey("auto_owner_info", false)
    val OWNER_INFO_OVERRIDE_DEVICE = BoolKey("owner_info_override_device", false)
    val SPLIT_SCREEN_MANDATORY = BoolKey("Split_Screen_mandatory", false)
    val APP_DETAILS = BoolKey("app_details", false)
    val SETTINGS_APP_ICON_UNMASK = BoolKey("settings_app_icon_unmask", false)
    val ZTOOL_SETTINGS_ENTRY = BoolKey("ztool_settings_entry", false)
    val ZTOOL_SETTINGS_SHOW_ALL_APPS = BoolKey("ztool_settings_show_all_apps", false)
    val HIDE_OTA_UPDATE_HINT = BoolKey("hide_ota_update_hint", false)
    val ALLOW_ADD_LANGUAGE = BoolKey("allow_add_language", false)

    // Settings sub-feature switches
    val ABOUT_DEVICE_INFO_MODEL_ENABLED = BoolKey("about_device_info_model_enabled", false)
    val ABOUT_DEVICE_INFO_CPU_ENABLED = BoolKey("about_device_info_cpu_enabled", false)
    val ABOUT_DEVICE_INFO_RAM_ENABLED = BoolKey("about_device_info_ram_enabled", false)
    val ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N =
        BoolKey("about_device_info_ram_expansion_i18n", false)
    val ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO =
        BoolKey("about_device_info_ram_expansion_auto", false)
    val ABOUT_DEVICE_INFO_ROM_ENABLED = BoolKey("about_device_info_rom_enabled", false)
    val ABOUT_DEVICE_INFO_SOFTWARE_ENABLED = BoolKey("about_device_info_software_enabled", false)
    val ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED =
        BoolKey("about_device_info_android_version_enabled", false)
    val ABOUT_DEVICE_INFO_HEADER_ENABLED = BoolKey("about_device_info_header_enabled", false)
    val ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME = BoolKey("about_device_info_header_auto_frame", false)
    val ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME =
        BoolKey("about_device_info_header_extract_device_frame", false)

    val DISABLE_SCAN_APK = BoolKey("disable_scanAPK", false)
    val ALWAYS_ALLOW_PERMISSION = BoolKey("Always_AllowPermission", false)
    val SKIP_WARN_PAGE = BoolKey("Skip_WarnPage", false)
    val DISABLE_INSTALLER_AD = BoolKey("disable_installerAD", false)
    val PACKAGE_INSTALLER_STYLE_HOOK = BoolKey("packageInstallerStyle_hook", false)
    val PACKAGE_INSTALLER_V2_DARK_COLOR_FIX = BoolKey("package_installer_v2_dark_color_fix", false)
    val PACKAGE_INSTALLER_DISABLE_DELETE = BoolKey("package_installer_disable_delete", false)
    val PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX = BoolKey("package_installer_lock_delete_checkbox", false)
    val PACKAGE_INSTALLER_SHOW_APP_DETAILS = BoolKey("package_installer_show_app_details", false)
    val PACKAGE_INSTALLER_OEM_DIALOG_STYLE = BoolKey("package_installer_oem_dialog_style", false)

    val DISABLE_FORCE_STOP = BoolKey("disable_force_stop", false)
    val ZUI_LAUNCHER_HOTSEAT = BoolKey("zui_launcher_hotseat", false)
    val CUSTOM_GRID_SIZE = BoolKey("CustomGridSize", false)
    val CLEAN_GLOBAL_SEARCH = BoolKey("clean_global_search", false)
    val DISABLE_DOCK_BAR = BoolKey("disable_dock_bar", false)
    // Removes only the dock background (plate, border and split line), keeping the icons.
    // See docs/research/zui_launcher_dock_background.md.
    val DISABLE_DOCK_BACKGROUND = BoolKey("disable_dock_background", false)
    val LAUNCHER_RECENT_TASK_MEMORY_VIEW = BoolKey("launcher_recent_task_memory_view", false)
    val LAUNCHER_NO_LABEL_MODE = BoolKey("launcher_no_label_mode", false)
    val LAUNCHER_DRAWER_NO_LABEL_MODE = BoolKey("launcher_drawer_no_label_mode", false)
    val LAUNCHER_LABEL_TEXT_SCALE = BoolKey("launcher_label_text_scale", false)
    val LAUNCHER_DRAWER_LABEL_TEXT_SCALE = BoolKey("launcher_drawer_label_text_scale", false)
    val LAUNCHER_HIDE_BLUE_POINT = BoolKey("launcher_hide_blue_point", false)
    val DISMISS_CLOUD_FOLDER_CONFIRMATION = BoolKey("dismiss_cloud_folder_confirmation", false)
    val DISABLE_RECENT_APPS_DISPLAY = BoolKey("disable_recent_apps_display", false)
    val LAUNCHER_BATCH_UNINSTALL = BoolKey("launcher_batch_uninstall", false)
    val LAUNCHER_SHARE_APP_SHORTCUT = BoolKey("launcher_share_app_shortcut", false)
    val LAUNCHER_SHARE_APP_RENAME = BoolKey("launcher_share_app_rename", false)
    val LAUNCHER_SHARE_APP_APKS = BoolKey("launcher_share_app_apks", false)
    val LAUNCHER_POPUP_SHORTCUT_COLUMNS = BoolKey("launcher_popup_shortcut_columns", false)
    val LAUNCHER_LIQUID_GLASS = BoolKey("launcher_liquid_glass", false)
    val LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM = BoolKey("launcher_quickstep_wallpaper_zoom", false)
    val LAUNCHER_BIG_FOLDER_ALIGN = BoolKey("big_folder_align", false)
    val LAUNCHER_BIG_FOLDER_SQUARE_STYLE = BoolKey("launcher_big_folder_square_style", false)
    val LAUNCHER_BIG_FOLDER_STRIP_STYLE = BoolKey("launcher_big_folder_strip_style", false)
    val LAUNCHER_BIG_FOLDER_WIDE_STYLE = BoolKey("launcher_big_folder_wide_style", false)
    val LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE = BoolKey("launcher_big_folder_external_title", false)
    val LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND =
        BoolKey("launcher_big_folder_disable_background", false)
    val LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND =
        BoolKey("launcher_small_folder_disable_background", false)
    // Crash guard for the host's big-folder blur update; on by default because the host
    // dereferences a null drag object there (see docs/research/zui_vs_oplus_launcher_grid_and_big_folder.md).
    val LAUNCHER_BIG_FOLDER_BLUR_GUARD = BoolKey("launcher_big_folder_blur_guard", true)
    val LAUNCHER_APP_ICON_UNMASK = BoolKey("launcher_app_icon_unmask", false)
    val LAUNCHER_APP_ICON_UNMASK_DYNAMIC = BoolKey("launcher_app_icon_unmask_dynamic", false)
    val LAUNCHER_WIDE_GRID = BoolKey("launcher_wide_grid", false)
    val LAUNCHER_WIDE_GRID_SQUARE = BoolKey("launcher_wide_grid_square", false)
    val LAUNCHER_ICON_SCALE_OVERRIDE = BoolKey("launcher_icon_scale_override", false)
    // Third-party ADW / CandyBar icon pack; the package key is the selected pack, empty = none.
    val LAUNCHER_ICON_PACK = BoolKey("launcher_icon_pack", false)
    val LAUNCHER_ICON_PACK_PACKAGE = StringKey("launcher_icon_pack_package", "")

    // Launcher sub-feature switches + internal keys
    val REMOVE_HOT_WORD_VIEW = BoolKey("remove_hot_word_view", false)
    val REMOVE_SEARCH_RECOMMEND = BoolKey("remove_search_recommend", false)
    val BEAUTIFY_RAM_INFO = BoolKey("beautify_ram_info", false)
    val FORCE_STOP_WHITE_LIST_ENABLE = BoolKey("ForceStopWhiteListEnable", false)
    val ZUI_LAUNCHER_HOTSEAT_BACKUP = BoolKey("zui_launcher_hotseat_backup", false)
    val DISABLE_DOCK_WARNING_CONFIRMED = BoolKey("disable_dock_warning_confirmed", false)

    val AUTO_MISTAKE_TOUCH = BoolKey("auto_mistake_touch", false)
    val DISABLE_GAME_AUDIO = BoolKey("disable_GameAudio", false)
    val DISABLE_GAME_AUDIO_APP = BoolKey("disable_GameAudio_app", false)
    // Master switch of the game-tool model disguise; the target model lives in
    // DeviceModelCatalog and is picked through DEVICE_DISGUISE_MODEL below.
    val DISGUISE_TB322FC = BoolKey("disguise_TB322FC", false)
    val FIX_CPU_CLOCK = BoolKey("Fix_CpuClock", false)
    val FIX_SOC_TEMP = BoolKey("Fix_SocTemp", false)
    val MISTAKE_TOUCH_WHITE_LIST = BoolKey("MistakeTouchWhiteList", false)

    val DISABLE_OTA_CHECK = BoolKey("disable_OtaCheck", false)
    val OTA_LOCAL_INSTALL_SAF = BoolKey("ota_local_install_saf", false)
    val CUSTOM_OTA_PARAMETERS = BoolKey("custom_ota_parameters", false)
    val NO_AUTO_OTA_INSTALL = BoolKey("no_auto_ota_install", false)
    val BLOCK_OTA_INSTALL_DIALOG = BoolKey("block_ota_install_dialog", false)
    val HIDE_OTA_NOTIFICATIONS = BoolKey("hide_ota_notifications", false)
    val OTA_CHANGELOG_LINE_SPACING = BoolKey("ota_changelog_line_spacing", false)

    val DISABLE_TB_ENGINE_AUTO_DOWNLOAD = BoolKey("disable_tbengine_auto_download", false)
    val DISABLE_TB_ENGINE_AUTO_INSTALL = BoolKey("disable_tbengine_auto_install", false)
    val DISABLE_TB_ENGINE_APP_UPDATE = BoolKey("disable_tbengine_app_update", false)
    val DISABLE_TB_ENGINE_PUSH = BoolKey("disable_tbengine_push", false)
    val DISABLE_TB_ENGINE_REPORTING = BoolKey("disable_tbengine_reporting", false)
    val SIGN_TB_ENGINE_LOCAL_OTA = BoolKey("sign_tbengine_local_ota", false)

    // Lenovo device service (com.lenovo.lsf.device) choke switches
    val DISABLE_LSF_DEVICE_PUSH = BoolKey("disable_lsf_device_push", false)
    val DISABLE_LSF_DEVICE_AUTO_INSTALL = BoolKey("disable_lsf_device_auto_install", false)
    val DISABLE_LSF_DEVICE_APP_LIST_REPORTING =
        BoolKey("disable_lsf_device_app_list_reporting", false)
    val DISABLE_TAB_PUSHOUT_SDAC = BoolKey("disable_tab_pushout_sdac", false)

    val PP_BLOCK_POWER_POLICY_SYNC = BoolKey("pp_block_power_policy_sync", false)
    val PP_BLOCK_GAME_POLICY_UPDATE = BoolKey("pp_block_game_policy_update", false)

    val CHARGE_ANIMATION_FIX = BoolKey("charge_animation_fix", false)
    val DESKTOP_LIVE_WALLPAPER = BoolKey("desktop_live_wallpaper", false)

    val DOCUMENTS_UI_BYPASS = BoolKey("documents_ui_bypass", false)

    val DISABLE_ALL_VIRUS_SCANS = BoolKey("disable_all_virus_scans", false)
    val DEFAULT_ENABLE_AUTORUN = BoolKey("default_enable_autorun", false)

    val AUTO_ACCEPT_FILE_TRANSFER = BoolKey("auto_accept_file_transfer", false)
    val BYPASS_SHARE_WARNING = BoolKey("bypass_share_warning", false)
    val DISABLE_NEARBY_SHARE_COUNTDOWN = BoolKey("disable_nearby_share_countdown", false)

    val HALF_WIDTH_PUNCT = BoolKey("half_width_punct", false)
    val SOGOU_ENTER_KEY = BoolKey("sogou_enter_key", false)
    val RESOLVER_MENU_ENHANCE = BoolKey("resolver_menu_enhance", false)
    val RESOLVER_OPEN_AUTO_LAUNCH_SINGLE = BoolKey("resolver_open_auto_launch_single", false)
    val RESOLVER_DIRECT_SHARE_HIDE_ALL = BoolKey("resolver_direct_share_hide_all", false)
    val RESOLVER_SHARE_DELETE_SCREENSHOT = BoolKey("resolver_share_delete_screenshot", false)
    val RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER =
        BoolKey("resolver_share_delete_screenshot_remember", false)
    val AUTO_CHECK_UPDATE = BoolKey("auto_check_update", true)
    // App-local behavior: fetch the release feed through the ghproxy mirror first
    val USE_GH_PROXY_FOR_UPDATE = BoolKey("use_gh_proxy_for_update", false)
    // App-local behavior: exclude ZTool's own tasks from the recents overview
    val HIDE_FROM_RECENTS = BoolKey("hide_from_recents", false)
    val YIYAN = BoolKey("YiYan", false)
    val IS_SYSTEMUI_PERMISSION_CONFIRMED = BoolKey("isSystemUIPermissionConfirmed", false)
    val IS_CONFIG_UPGRADED = BoolKey("isConfigUpgraded", false)

    // ═══════════════════════════════════════════════════════════
    // Int keys
    // ═══════════════════════════════════════════════════════════

    // Persisted value is the Android log priority of a [LogLevel] entry
    val LOG_LEVEL = IntKey("log_level", LogLevel.DEFAULT.priority)
    val CUSTOM_LAUNCHER_ROW = IntKey("CustomLauncherRow", 4)
    val CUSTOM_LAUNCHER_COLUMN = IntKey("CustomLauncherColumn", 6)
    val LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT = IntKey("launcher_popup_shortcut_columns_count", 7)
    val CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR = IntKey("Custom_StatusBarClockTextColor", 0xFFFFFFFF.toInt())
    val SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE = IntKey("systemui_battery_normal_charging_color_value", 0xFF34C759.toInt())
    val SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE = IntKey("systemui_battery_fast_charging_color_value", 0xFFBF5AF2.toInt())
    val SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE = IntKey("systemui_battery_performance_color_value", 0xFF0A84FF.toInt())
    val SYSTEMUI_BATTERY_LOW_COLOR_VALUE = IntKey("systemui_battery_low_color_value", 0xFFFF0000.toInt())
    val SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE = IntKey("systemui_battery_power_save_color_value", 0xFFCC8E47.toInt())
    val SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE = IntKey("systemui_battery_health_frame_color_value", 0xFF18AD74.toInt())
    // ZUI dialog pills: corner radius in dp (0 = square, > half the button height = pill)
    // and the two fills used when ZUI_DIALOG_FOLLOW_SYSTEM_COLORS is off.
    val ZUI_DIALOG_BUTTON_RADIUS = IntKey("zui_dialog_button_radius_dp", 22)
    val ZUI_DIALOG_POSITIVE_COLOR = IntKey("zui_dialog_positive_color", 0xFF3482FF.toInt())
    val ZUI_DIALOG_NEGATIVE_COLOR = IntKey("zui_dialog_negative_color", 0xFF454545.toInt())
    // Single-colour loading animations; ignored by styles that ship their own palette.
    val ZUI_LOADING_INDICATOR_COLOR = IntKey("zui_loading_indicator_color", 0xFF3482FF.toInt())
    // M3 switch track accent used when ZUI_SWITCH_FOLLOW_SYSTEM_COLORS is off.
    val ZUI_SWITCH_TRACK_COLOR = IntKey("zui_switch_track_color", 0xFF3482FF.toInt())
    val NOTIFY_NUM_SIZE = IntKey("notify_num_size", 4)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR = IntKey("Custom_ControlCenterDateTextColor", 0xFFFFFFFF.toInt())
    val TILE_ROUND_CORNER_RADIUS = IntKey("tile_round_corner_radius", 96)
    val HEAD_UP_ROUND_CORNER_RADIUS = IntKey("head_up_round_corner_radius", 32)
    val SLIDER_ROUND_CORNER_RADIUS = IntKey("slider_round_corner_radius", 32)
    val CUSTOM_QS_ACTIVE_COLOR_VAL = IntKey("custom_qs_active_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_LABEL_ACTIVE_COLOR_VAL = IntKey("custom_label_active_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL = IntKey("custom_second_label_active_color_val", 0xbfffffff.toInt())
    val CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL = IntKey("custom_head_up_tile_1_bg_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL = IntKey("custom_head_up_tile_1_label_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL = IntKey("custom_head_up_tile_1_second_label_color_val", 0xbfffffff.toInt())
    val CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL = IntKey("custom_head_up_tile_2_bg_color_val", 0xbfadd8e6.toInt())
    val CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL = IntKey("custom_head_up_tile_2_label_color_val", 0xFFFFFFFF.toInt())
    val CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL = IntKey("custom_head_up_tile_2_second_label_color_val", 0xbfffffff.toInt())
    val NOTIFICATION_CENTER_BLUR_PERCENT = IntKey("notification_center_blur_percent", 0)
    val SCREEN_ON_OFF_ANIMATION_MS = IntKey("screen_on_off_animation_ms", 400)
    val QS_PANEL_WIDTH_PERCENT = IntKey("qs_panel_width_percent", 80)
    val QS_TILE_COLUMNS = IntKey("qs_tile_columns", 7)
    val PORTRAIT_SPLIT_SHADE_TILE_COLUMNS = IntKey("portrait_split_shade_tile_columns", 4)
    val CHARGE_ANIMATION_DURATION_MS = IntKey("charge_animation_duration_ms", 3500)
    val WINDOW_ANIMATION_CORNER_RADIUS_DP = IntKey("window_animation_corner_radius_dp", 17)
    val LOCK_SCREEN_CLOCK_COLOR_VALUE = IntKey("lock_screen_clock_color_value", 0xFFFFFFFF.toInt())
    // Side inset (dp) kept between workspace grid and the left/right screen edges
    // when LAUNCHER_WIDE_GRID is on; 0 = flush to the edges. The hook converts dp to
    // px using the launcher process density. Bottom dock area and top search bar are
    // never touched. When LAUNCHER_WIDE_GRID_SQUARE is set, the inset is computed by
    // the hook to produce square cells and this value is ignored.
    val LAUNCHER_WIDE_GRID_SIDE_INSET = IntKey("launcher_wide_grid_side_inset", 0)
    // Sidebar drawer capacity (the host hard-codes 5) and how many leading slots are
    // filled from recently used freeform apps; the remaining slots follow the order
    // the user arranges in the drawer's edit mode.
    val SIDEBAR_DRAWER_SLOTS = IntKey("sidebar_drawer_slots", 8)
    val SIDEBAR_DRAWER_RECENT_SLOTS = IntKey("sidebar_drawer_recent_slots", 2)
    // Percent of the current display width/height at which a resized freeform window
    // switches to fullscreen; whichever dimension is reached first wins
    val LAUNCHER_FREEFORM_FULLSCREEN_WIDTH_PERCENT =
        IntKey("launcher_freeform_fullscreen_width_percent", 85)
    val LAUNCHER_FREEFORM_FULLSCREEN_HEIGHT_PERCENT =
        IntKey("launcher_freeform_fullscreen_height_percent", 85)
    val LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT =
        IntKey("launcher_freeform_swipe_top_percent", 20)
    val LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT =
        IntKey("launcher_freeform_swipe_left_percent", 0)
    val LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT =
        IntKey("launcher_freeform_swipe_right_percent", 0)
    val LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP =
        IntKey("launcher_freeform_swipe_corner_radius_dp", 24)
    // Freeform edge bubble: percentage of the window width that must hang offscreen
    // before the window docks into a bubble; fully on-screen windows never dock
    val FREEFORM_EDGE_BUBBLE_TRIGGER_PERCENT =
        IntKey("freeform_edge_bubble_trigger_percent", 50)

    // Selected CPU core index for CpuFrequencyFix (-1 = Auto / highest core)
    val FIX_CPU_CLOCK_CORE = IntKey("fix_cpu_clock_core", -1)

    // Cached thermal_zoneN index matching FIX_SOC_TEMP_ZONE_TYPE for O(1) lookup (-1 = unset)
    val FIX_SOC_TEMP_ZONE_INDEX_HINT = IntKey("fix_soc_temp_zone_index_hint", -1)
    val OTA_CHANGELOG_LINE_SPACING_DP = IntKey("ota_changelog_line_spacing_dp", 6)

    // ═══════════════════════════════════════════════════════════
    // Float keys
    // ═══════════════════════════════════════════════════════════

    val CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE = FloatKey("Custom_StatusBarClockTextSize", 16.0f)
    val CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING = FloatKey("Custom_StatusBarClockLetterSpacing", 0.1f)
    val SYSTEMUI_NETWORK_SPEED_REFRESH_INTERVAL = FloatKey("systemui_network_speed_refresh_interval", 3.0f)
    val SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD = FloatKey("systemui_network_speed_hide_threshold", 10f)
    val CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE = FloatKey("Custom_ControlCenterDateTextSize", 16.0f)
    val CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING = FloatKey("Custom_ControlCenterDateLetterSpacing", 0.1f)
    // Icon scale multiplier overriding Utilities#getCustomedIconScale in the launcher,
    // bypassing its 0.6~1.3 clamp. Only read when LAUNCHER_ICON_SCALE_OVERRIDE is on.
    val LAUNCHER_ICON_SCALE_VALUE = FloatKey("launcher_icon_scale_value", 1.0f)
    val LAUNCHER_LABEL_TEXT_SCALE_VALUE = FloatKey("launcher_label_text_scale_value", 1.0f)
    val LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE = FloatKey("launcher_drawer_label_text_scale_value", 1.0f)

    // ═══════════════════════════════════════════════════════════
    // String keys
    // ═══════════════════════════════════════════════════════════

    // Target model code for the game-tool disguise; must be one of the codes the
    // installed game service knows (DeviceModelCatalog), TB322FC is the shipped default.
    val DEVICE_DISGUISE_MODEL = StringKey("device_disguise_model", "TB322FC")

    val MISTAKE_TOUCH_WHITE_LIST_GAME = StringKey("MistakeTouchWhiteListGame", "")
    val FORCE_STOP_WHITE_LIST = StringKey("ForceStopWhiteList", "")
    // Reading apps exempted from the clipboard access toast; comma-separated
    val CLIPBOARD_ACCESS_TOAST_PACKAGES = StringKey("clipboard_access_toast_packages", "")
    val CUSTOM_OTA_TARGET_VERSION_NAME = StringKey("Custom_ota_target_versionName", "")
    val CUSTOM_OTA_TARGET_DEVICE_ID = StringKey("Custom_ota_target_deviceID", "")
    val TB_ENGINE_OTA_PRIVATE_KEY = StringKey("tbengine_ota_private_key", "")
    val TB_ENGINE_OTA_PUBLIC_KEY = StringKey("tbengine_ota_public_key", "")
    val TB_ENGINE_OTA_CERT = StringKey("tbengine_ota_cert", "")
    val TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN = StringKey("tbengine_ota_sign_oneshot_token", "")
    val ABOUT_DEVICE_INFO_MODEL = StringKey("about_device_info_model", "")
    val ABOUT_DEVICE_INFO_CPU = StringKey("about_device_info_cpu", "")
    val ABOUT_DEVICE_INFO_RAM = StringKey("about_device_info_ram", "")
    val ABOUT_DEVICE_INFO_RAM_EXPANSION = StringKey("about_device_info_ram_expansion", "")
    val ABOUT_DEVICE_INFO_ROM = StringKey("about_device_info_rom", "")
    val ABOUT_DEVICE_INFO_SOFTWARE = StringKey("about_device_info_software", "")
    val ABOUT_DEVICE_INFO_ANDROID_VERSION = StringKey("about_device_info_android_version", "")
    val ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE =
        StringKey("about_device_info_header_frame_fit_mode", "proportional")
    val AI_INPUT_EXPAND_SIGNS = StringKey("AI_INPUT_EXPAND_SIGNS", "")
    // Waveform rewrite rules as "source:target,source:target" (see PenHapticWaveformIds)
    val PEN_HAPTIC_WAVEFORM_REDIRECT_RULES =
        StringKey("pen_haptic_waveform_redirect_rules", "")
    // Forced half-width punctuation list; canonical ASCII forms, parsed with
    // fullwidth/halfwidth normalization and auto pairing on the hook side
    val HALF_WIDTH_PUNCT_SIGNS = StringKey("half_width_punct_signs", "#*-+=&%^")
    val SOGOU_ENTER_KEY_MODE = StringKey("sogou_enter_key_mode", "enter_send")
    val CUSTOM_CONTROL_CENTER_DATE_FORMAT = StringKey("Custom_ControlCenterDateFormat", "yyyy年MM月dd日 EEEE")
    // Default lock-screen quote fetches the xygeng quote API; regex extracts the "content" field from the response
    val API_URL = StringKey("API_URL", "https://api.xygeng.cn/one")
    val REGULAR = StringKey("Regular", "\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    val OWNER_INFO_SOURCE = StringKey("owner_info_source", OwnerInfoQuoteSources.NETWORK_API)
    val CUSTOM_STATUSBAR_CLOCK_FORMAT = StringKey("Custom_StatusBarClockFormat", "")
    val CHARGE_WATTS_SELECTED_OPTION = StringKey("charge_watts_selected_option", "")
    val SYSTEMUI_REALWATTS_CUSTOM_FORMAT = StringKey("systemui_realwatts_custom_format", "")
    val DESKTOP_LIVE_WALLPAPER_SCALE_MODE = StringKey("desktop_live_wallpaper_scale_mode", "fit")
    val SHADE_WALLPAPER_ZOOM_MODE =
        StringKey("shade_wallpaper_zoom_mode", WallpaperZoomModes.CONTINUOUS)
    val LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE =
        StringKey("launcher_quickstep_wallpaper_zoom_mode", WallpaperZoomModes.CONTINUOUS)
    // Enum name from LoadingIndicatorStyle; an unknown value falls back to the default style.
    val ZUI_LOADING_INDICATOR_STYLE = StringKey("zui_loading_indicator_style", "cube_grid")
    // Enum names from SwitchStyle / SwitchMark; unknown values fall back to the defaults.
    val ZUI_SWITCH_STYLE_KIND = StringKey("zui_switch_style_kind", "indicator")
    val ZUI_SWITCH_MARK = StringKey("zui_switch_mark", "check")
    // Enum prefValue from BatteryIndicatorStyle; unknown values fall back to default_framed.
    val SYSTEMUI_BATTERY_INDICATOR_STYLE =
        StringKey("systemui_battery_indicator_style", "default_framed")
    // Enum prefValue from SegmentedChargingStyle; unknown values fall back to fill_from_empty.
    val SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE =
        StringKey("systemui_battery_segmented_charging_style", "fill_from_empty")

    // Sysfs frequency filename read by CpuFrequencyFix
    val FIX_CPU_CLOCK_NODE = StringKey("fix_cpu_clock_node", "scaling_cur_freq")

    // Thermal zone type name selected for SocTemperatureFix (empty = Auto)
    val FIX_SOC_TEMP_ZONE_TYPE = StringKey("fix_soc_temp_zone_type", "")

    // ZuiIntentResolver customization rule lists (JSON arrays)
    val RESOLVER_OPEN_BLOCKED = StringKey("resolver_open_blocked", "")
    val RESOLVER_OPEN_PINNED = StringKey("resolver_open_pinned", "")
    val RESOLVER_SHARE_BLOCKED = StringKey("resolver_share_blocked", "")
    val RESOLVER_SHARE_PINNED = StringKey("resolver_share_pinned", "")
    val RESOLVER_DIRECT_SHARE_BLOCKED = StringKey("resolver_direct_share_blocked", "")
    val RESOLVER_DIRECT_SHARE_PINNED = StringKey("resolver_direct_share_pinned", "")

    // Control Center Head-Up tile slot replacements (empty = system default)
    val HEAD_UP_TILE_SLOT_1 = StringKey("head_up_tile_slot_1", "")
    val HEAD_UP_TILE_SLOT_2 = StringKey("head_up_tile_slot_2", "")

    // Lists grouped by type — used by ModulePreferencesUtils backup/restore
    // and by hook-side loop matching

    val booleanKeys: List<BoolKey> = listOf(
        DISABLE_FLAG_SECURE, BYPASS_WEAK_BIOMETRIC_TIMEOUT, ALLOW_GET_PACKAGES,
        ALLOW_UNTRUSTED_TOUCH, ALLOW_ALL_RESTRICTED_SETTINGS,
        FORCE_SCREEN_ON_OFF_ANIMATION, AI_INPUT_EXPAND,
        KEEP_ROTATION, WORK_MODE_PORTRAIT, ALLOW_RELATIVE_APP_LAUNCH, FORCE_RELATIVE_APP_FREEFORM,
        LAUNCHER_FORCE_FREEFORM_ENTRY, LAUNCHER_FREEFORM_SWIPE_TRIGGER,
        LAUNCHER_FREEFORM_SWIPE_ROUNDED,
        UNLOCK_OV_COMMON_APP_LIST, FREEFORM_EDGE_BUBBLE,
        LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD,
        SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE,
        SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE,
        SYSTEM_UI_FREEFORM_NO_FOREHEAD,
        SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK,
        SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE,
        SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM,
        SIDEBAR_DRAWER_ENHANCE,
        SIDEBAR_DRAWER_EDITABLE,
        SIDEBAR_ALLAPPS_SECTIONS,
        SIDEBAR_ALLAPPS_SEARCH,
        SIDEBAR_DISABLE_AUTO_HIDE,
        ZUI_DIALOG_SKIN, ZUI_DIALOG_HIDE_DIVIDER, ZUI_DIALOG_FOLLOW_SYSTEM_COLORS,
        ZUI_LOADING_INDICATOR, ZUI_LOADING_INDICATOR_FOLLOW_SYSTEM_COLORS,
        ZUI_SWITCH_STYLE, ZUI_SWITCH_FOLLOW_SYSTEM_COLORS,
        DISABLE_HBM_THERMAL_LIMIT, FINE_VOLUME_STEPS, FIX_NIGHT_MODE_OVERRIDE,
        VOLUME_KEY_NONLINEAR, DISABLE_SAFE_VOLUME_WARNING, DISABLE_ALERT_WINDOW_NOTIFICATION, VOLUME_SLIDER_FIDELITY,
        PEN_HAPTIC_WAVEFORM_REDIRECT,
        PKG_MGR_ALLOW_DOWNGRADE, PKG_MGR_BYPASS_VERIFICATION,
        PKG_MGR_DISABLE_VERIFICATION_AGENT, PKG_MGR_BYPASS_DIGEST,
        PKG_MGR_USE_PREVIOUS_SIGNATURES, PKG_MGR_BYPASS_EXACT_SIG_MATCH,
        PKG_MGR_BYPASS_SHARED_USER, PKG_MGR_ALLOW_HIDDEN_APIS_SYSTEM_APPS,
        PKG_MGR_BYPASS_ARSC_RESTRICTION,
        CLIPBOARD_ACCESS_TOAST_SUPPRESS,
        STATUSBAR_DISPLAY_SECONDS, STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE,
        CUSTOM_STATUSBAR_CLOCK, STATUSBAR_CLOCK_RED_ONE,
        SYSTEMUI_CHARGE_WATTS,
        SYSTEMUI_REAL_WATTS, NOTIFICATION_ICON_LIMIT, HIDE_NOTIFICATION_OVERFLOW_DOT,
        STATUSBAR_CHIPS_FILTER, STATUSBAR_CHIPS_HIDE_NOTIFICATION, STATUSBAR_CHIPS_HIDE_MEDIA,
        STATUSBAR_CHIPS_HIDE_CHARGING, STATUSBAR_CHIPS_HIDE_FLASHLIGHT,
        STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET, STATUSBAR_CHIPS_HIDE_WELCOME_BACK,
        STATUSBAR_CHIPS_HIDE_CALL, STATUSBAR_CHIPS_HIDE_SCREEN_RECORD,
        STATUSBAR_CHIPS_HIDE_SHARE_TO_APP, STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE,
        CUSTOM_CONTROL_CENTER_DATE,
        CONTROL_CENTER_NO_TILE_LABELS, NO_CHARGE_ANIMATION, NATIVE_NOTIFICATION_ICON,
        MEDIA_OUTPUT_DIALOG_CENTER,
        MEDIA_OUTPUT_DIALOG_COLOR,
        SYSTEMUI_NETWORK_SPEED_SIZE, SYSTEMUI_NETWORK_SPEED_DOUBLELAYER,
        CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL, SYSTEMUI_NETWORK_SPEED_HIDE_SLOW,
        SYSTEMUI_NETWORK_SPEED_HIDE_BOTH, SYSTEMUI_BATTERY_INDICATOR, SYSTEMUI_BATTERY_PERCENTAGE,
        SYSTEMUI_BATTERY_CHARGING_COLOR, SYSTEMUI_BATTERY_PERFORMANCE_COLOR,
        SYSTEMUI_BATTERY_PERCENT_BOLD, SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR,
        SYSTEMUI_BATTERY_LOW_COLOR, SYSTEMUI_BATTERY_POWER_SAVE_COLOR,
        SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR,
        FORCE_IMMERSIVE_MODE, FORCE_LENOVO_AOD, QS_ROUND_CORNER,
        HEAD_UP_ROUND_CORNER, TILE_ROUND_CORNER, SLIDER_ROUND_CORNER,
        BRIGHTNESS_SLIDER_PERCENTAGE, VOLUME_SLIDER_PERCENTAGE,
        CONTROL_CENTER_LONG_PRESS, VOLUME_DETAIL_PANEL, HIDE_DETAIL_INDICATOR, QS_COLOR,
        NOTIFICATION_CENTER_BLUR, GUEST_MODE_CONTROLLER, EXPAND_QS_PANEL_PORTRAIT,
        PORTRAIT_SPLIT_SHADE, PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS,
        CUSTOMIZE_SLIDER_STYLE, SWAP_SLIDERS_POSITION, CUSTOM_CHARGE_ANIMATION, CHARGE_ANIMATION_DURATION,
        FORCE_NATIVE_AOD, LOCK_SCREEN_CLOCK_COLOR_CUSTOM,
        BYPASS_FACE_AUTH_TIMEOUT,
        FORCE_LONG_SCREENSHOT_AOSP, SHADE_REBOUND_FIX, SCREENSHOT_REMOVE_MIN_CROP_SIZE, AOSP_SCREEN_RECORD, AOSP_POWER_MENU, AOSP_POWER_MENU_COMPLETE_ACTIONS, ZUI_PHONE_POWER_MENU, ZUI_SCREEN_RECORD_LIVE_CHIP, ZUI_SCREEN_RECORD_ENHANCE, SHADE_WALLPAPER_ZOOM_FOLLOW,
        WINDOW_ANIMATION_CORNER_RADIUS,
        CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED, CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED,
        CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED, CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD,
        CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC,
        CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED, CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED,
        CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED, CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD,
        CUSTOM_CONTROL_CENTER_DATE_TEXT_ITALIC,
        CUSTOM_QS_COLOR, CUSTOM_LABEL_COLOR, CUSTOM_SECOND_LABEL_COLOR,
        CUSTOM_HEAD_UP_TILE_1_COLOR, CUSTOM_HEAD_UP_TILE_1_BG_COLOR,
        CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR, CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR,
        CUSTOM_HEAD_UP_TILE_2_COLOR, CUSTOM_HEAD_UP_TILE_2_BG_COLOR,
        CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR, CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR,
        CUSTOM_HEAD_UP_TILES,
        CUSTOMIZE_SLIDER_STYLE_VALUE, CUSTOMIZE_SLIDER_STYLE_PREVIOUS,
        CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE,
        REMOVE_BLACKLIST, ALLOW_DISPLAY_DOLBY, PERMISSION_CONTROLLER_HOOK,
        AUTO_OWNER_INFO, OWNER_INFO_OVERRIDE_DEVICE, SPLIT_SCREEN_MANDATORY, APP_DETAILS,
        ZTOOL_SETTINGS_ENTRY, ZTOOL_SETTINGS_SHOW_ALL_APPS, HIDE_OTA_UPDATE_HINT, ALLOW_ADD_LANGUAGE,
        SETTINGS_APP_ICON_UNMASK,
        ABOUT_DEVICE_INFO_MODEL_ENABLED, ABOUT_DEVICE_INFO_CPU_ENABLED,
        ABOUT_DEVICE_INFO_RAM_ENABLED,
        ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N, ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO,
        ABOUT_DEVICE_INFO_ROM_ENABLED,
        ABOUT_DEVICE_INFO_SOFTWARE_ENABLED, ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED,
        ABOUT_DEVICE_INFO_HEADER_ENABLED,
        ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME, ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME,
        DISABLE_SCAN_APK, ALWAYS_ALLOW_PERMISSION, SKIP_WARN_PAGE,
        DISABLE_INSTALLER_AD, PACKAGE_INSTALLER_STYLE_HOOK,
        PACKAGE_INSTALLER_V2_DARK_COLOR_FIX, PACKAGE_INSTALLER_DISABLE_DELETE,
        PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX, PACKAGE_INSTALLER_SHOW_APP_DETAILS,
        PACKAGE_INSTALLER_OEM_DIALOG_STYLE,
        DISABLE_FORCE_STOP, ZUI_LAUNCHER_HOTSEAT, CUSTOM_GRID_SIZE,
        CLEAN_GLOBAL_SEARCH, DISABLE_DOCK_BAR, DISABLE_DOCK_BACKGROUND,
        LAUNCHER_RECENT_TASK_MEMORY_VIEW, LAUNCHER_NO_LABEL_MODE,
        LAUNCHER_DRAWER_NO_LABEL_MODE, LAUNCHER_LABEL_TEXT_SCALE,
        LAUNCHER_DRAWER_LABEL_TEXT_SCALE, LAUNCHER_BIG_FOLDER_ALIGN,
        LAUNCHER_BIG_FOLDER_SQUARE_STYLE, LAUNCHER_BIG_FOLDER_STRIP_STYLE,
        LAUNCHER_BIG_FOLDER_WIDE_STYLE,
        LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE,
        LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND,
        LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND,
        LAUNCHER_HIDE_BLUE_POINT, DISMISS_CLOUD_FOLDER_CONFIRMATION,
        DISABLE_RECENT_APPS_DISPLAY, LAUNCHER_BATCH_UNINSTALL,
        LAUNCHER_SHARE_APP_SHORTCUT,
        LAUNCHER_SHARE_APP_RENAME,
        LAUNCHER_SHARE_APP_APKS,
        LAUNCHER_POPUP_SHORTCUT_COLUMNS,
        LAUNCHER_LIQUID_GLASS,
        LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM,
        LAUNCHER_WIDE_GRID, LAUNCHER_WIDE_GRID_SQUARE, LAUNCHER_ICON_SCALE_OVERRIDE,
        LAUNCHER_APP_ICON_UNMASK, LAUNCHER_APP_ICON_UNMASK_DYNAMIC, LAUNCHER_ICON_PACK,
        LAUNCHER_BIG_FOLDER_BLUR_GUARD,
        REMOVE_HOT_WORD_VIEW, REMOVE_SEARCH_RECOMMEND, BEAUTIFY_RAM_INFO,
        FORCE_STOP_WHITE_LIST_ENABLE, ZUI_LAUNCHER_HOTSEAT_BACKUP,
        DISABLE_DOCK_WARNING_CONFIRMED,
        AUTO_MISTAKE_TOUCH, DISABLE_GAME_AUDIO, DISABLE_GAME_AUDIO_APP,
        DISGUISE_TB322FC, FIX_CPU_CLOCK, FIX_SOC_TEMP,
        MISTAKE_TOUCH_WHITE_LIST,
        DISABLE_OTA_CHECK, OTA_LOCAL_INSTALL_SAF, CUSTOM_OTA_PARAMETERS, NO_AUTO_OTA_INSTALL,
        BLOCK_OTA_INSTALL_DIALOG, HIDE_OTA_NOTIFICATIONS, OTA_CHANGELOG_LINE_SPACING,
        DISABLE_TB_ENGINE_AUTO_DOWNLOAD, DISABLE_TB_ENGINE_AUTO_INSTALL,
        DISABLE_TB_ENGINE_APP_UPDATE, DISABLE_TB_ENGINE_PUSH,
        DISABLE_TB_ENGINE_REPORTING, SIGN_TB_ENGINE_LOCAL_OTA,
        DISABLE_LSF_DEVICE_PUSH, DISABLE_LSF_DEVICE_AUTO_INSTALL,
        DISABLE_LSF_DEVICE_APP_LIST_REPORTING, DISABLE_TAB_PUSHOUT_SDAC,
        PP_BLOCK_POWER_POLICY_SYNC, PP_BLOCK_GAME_POLICY_UPDATE,
        CHARGE_ANIMATION_FIX, DOCUMENTS_UI_BYPASS,
        DESKTOP_LIVE_WALLPAPER,
        DISABLE_ALL_VIRUS_SCANS, DEFAULT_ENABLE_AUTORUN,
        AUTO_ACCEPT_FILE_TRANSFER, BYPASS_SHARE_WARNING,
        DISABLE_NEARBY_SHARE_COUNTDOWN,
        AUTO_CHECK_UPDATE, USE_GH_PROXY_FOR_UPDATE, HIDE_FROM_RECENTS,
        YIYAN, IS_SYSTEMUI_PERMISSION_CONFIRMED, IS_CONFIG_UPGRADED,
        HALF_WIDTH_PUNCT, SOGOU_ENTER_KEY,
        RESOLVER_MENU_ENHANCE, RESOLVER_OPEN_AUTO_LAUNCH_SINGLE, RESOLVER_DIRECT_SHARE_HIDE_ALL,
        RESOLVER_SHARE_DELETE_SCREENSHOT, RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER,
        SYSTEMUI_REALWATTS_SHOW_VOLTAGE, SYSTEMUI_REALWATTS_SHOW_CURRENT,
        SYSTEMUI_REALWATTS_SHOW_POWER, SYSTEMUI_REALWATTS_SHOW_TEMPERATURE,
        SYSTEMUI_REALWATTS_SHOW_INDICATOR, SYSTEMUI_REALWATTS_CUSTOM_FORMAT_ENABLED,
        TEST_HOOK
    )

    val intKeys: List<IntKey> = listOf(
        LOG_LEVEL, CUSTOM_LAUNCHER_ROW, CUSTOM_LAUNCHER_COLUMN,
        LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT,
        CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR,
        SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE, SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE,
        SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE, SYSTEMUI_BATTERY_LOW_COLOR_VALUE,
        SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE, SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE,
        NOTIFY_NUM_SIZE,
        ZUI_DIALOG_BUTTON_RADIUS, ZUI_DIALOG_POSITIVE_COLOR, ZUI_DIALOG_NEGATIVE_COLOR,
        ZUI_LOADING_INDICATOR_COLOR,
        ZUI_SWITCH_TRACK_COLOR,
        CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR,
        TILE_ROUND_CORNER_RADIUS, HEAD_UP_ROUND_CORNER_RADIUS, SLIDER_ROUND_CORNER_RADIUS,
        CUSTOM_QS_ACTIVE_COLOR_VAL, CUSTOM_LABEL_ACTIVE_COLOR_VAL,
        CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL,
        CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL, CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL,
        CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL,
        CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL, CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL,
        CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL,
        NOTIFICATION_CENTER_BLUR_PERCENT,
        SCREEN_ON_OFF_ANIMATION_MS,
        QS_PANEL_WIDTH_PERCENT, QS_TILE_COLUMNS, PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
        CHARGE_ANIMATION_DURATION_MS, LOCK_SCREEN_CLOCK_COLOR_VALUE,
        WINDOW_ANIMATION_CORNER_RADIUS_DP,
        LAUNCHER_WIDE_GRID_SIDE_INSET,
        SIDEBAR_DRAWER_SLOTS, SIDEBAR_DRAWER_RECENT_SLOTS,
        LAUNCHER_FREEFORM_FULLSCREEN_WIDTH_PERCENT, LAUNCHER_FREEFORM_FULLSCREEN_HEIGHT_PERCENT,
        LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT, LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT,
        LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT, LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
        FREEFORM_EDGE_BUBBLE_TRIGGER_PERCENT,
        FIX_CPU_CLOCK_CORE,
        FIX_SOC_TEMP_ZONE_INDEX_HINT,
        OTA_CHANGELOG_LINE_SPACING_DP
    )

    val floatKeys: List<FloatKey> = listOf(
        CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE, CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING,
        SYSTEMUI_NETWORK_SPEED_REFRESH_INTERVAL, SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD,
        CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE, CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING,
        LAUNCHER_ICON_SCALE_VALUE, LAUNCHER_LABEL_TEXT_SCALE_VALUE,
        LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE
    )

    val stringKeys: List<StringKey> = listOf(
        DEVICE_DISGUISE_MODEL,
        MISTAKE_TOUCH_WHITE_LIST_GAME, FORCE_STOP_WHITE_LIST,
        CLIPBOARD_ACCESS_TOAST_PACKAGES,
        CUSTOM_OTA_TARGET_VERSION_NAME, CUSTOM_OTA_TARGET_DEVICE_ID,
        TB_ENGINE_OTA_PRIVATE_KEY, TB_ENGINE_OTA_PUBLIC_KEY, TB_ENGINE_OTA_CERT,
        TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN,
        ABOUT_DEVICE_INFO_MODEL, ABOUT_DEVICE_INFO_CPU,
        ABOUT_DEVICE_INFO_RAM, ABOUT_DEVICE_INFO_RAM_EXPANSION, ABOUT_DEVICE_INFO_ROM,
        ABOUT_DEVICE_INFO_SOFTWARE, ABOUT_DEVICE_INFO_ANDROID_VERSION,
        ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE,
        AI_INPUT_EXPAND_SIGNS,
        PEN_HAPTIC_WAVEFORM_REDIRECT_RULES,
        HALF_WIDTH_PUNCT_SIGNS, SOGOU_ENTER_KEY_MODE,
        ZUI_LOADING_INDICATOR_STYLE,
        ZUI_SWITCH_STYLE_KIND, ZUI_SWITCH_MARK,
        CUSTOM_CONTROL_CENTER_DATE_FORMAT,
        API_URL, REGULAR, OWNER_INFO_SOURCE,
        CUSTOM_STATUSBAR_CLOCK_FORMAT,
        CHARGE_WATTS_SELECTED_OPTION,
        SYSTEMUI_REALWATTS_CUSTOM_FORMAT,
        SYSTEMUI_BATTERY_INDICATOR_STYLE,
        SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE,
        DESKTOP_LIVE_WALLPAPER_SCALE_MODE,
        SHADE_WALLPAPER_ZOOM_MODE,
        LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE,
        FIX_CPU_CLOCK_NODE,
        FIX_SOC_TEMP_ZONE_TYPE,
        RESOLVER_OPEN_BLOCKED,
        RESOLVER_OPEN_PINNED,
        RESOLVER_SHARE_BLOCKED,
        RESOLVER_SHARE_PINNED,
        RESOLVER_DIRECT_SHARE_BLOCKED,
        RESOLVER_DIRECT_SHARE_PINNED,
        LAUNCHER_ICON_PACK_PACKAGE,
        HEAD_UP_TILE_SLOT_1,
        HEAD_UP_TILE_SLOT_2
    )

    private val defaultValuesByName: Map<String, Any> by lazy {
        buildMap(booleanKeys.size + intKeys.size + floatKeys.size + stringKeys.size) {
            booleanKeys.forEach { put(it.name, it.default) }
            intKeys.forEach { put(it.name, it.default) }
            floatKeys.forEach { put(it.name, it.default) }
            stringKeys.forEach { put(it.name, it.default) }
        }
    }

    /** Names of every typed key declared in [PreferenceKeys]. */
    val allKeyNames: Set<String>
        get() = defaultValuesByName.keys

    /** Returns the typed default value for [name], or null if [name] is unregistered. */
    fun defaultValueOf(name: String): Any? = defaultValuesByName[name]

    // Lookup helpers

    fun isBooleanKey(name: String): Boolean = booleanKeys.any { it.name == name }
    fun isIntKey(name: String): Boolean = intKeys.any { it.name == name }
    fun isFloatKey(name: String): Boolean = floatKeys.any { it.name == name }

    /**
     * Find the typed key object matching the given key name.
     * Returns null if not found.
     */
    @Suppress("unused")
    fun findBooleanKey(name: String): BoolKey? = booleanKeys.find { it.name == name }

    @Suppress("unused")
    fun findIntKey(name: String): IntKey? = intKeys.find { it.name == name }

    @Suppress("unused")
    fun findFloatKey(name: String): FloatKey? = floatKeys.find { it.name == name }

    @Suppress("unused")
    fun findStringKey(name: String): StringKey? = stringKeys.find { it.name == name }
}
