package com.qimian233.ztool.data.keys

import android.os.Build

/** Pure in-memory snapshot of a committed preference change; performs no I/O. */
data class PreferenceChange(
    val key: String,
    val before: Map<String, Any?>,
    val after: Map<String, Any?>,
    val sdkInt: Int
)

/** Declarative rule mapping one preference key to the scopes it dirties on change. */
sealed interface ScopeRule {
    /** Upper-bound scopes relevant under [sdkInt] (used for contract checks and pickers). */
    fun possibleScopes(sdkInt: Int): Set<Scope>

    /** Exact scopes dirtied by [change]; pure function over in-memory snapshots. */
    fun resolveDirty(change: PreferenceChange): Set<Scope>

    /** App-local or internal bookkeeping key that requires no scope restart. */
    data object None : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = emptySet()
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = emptySet()
    }

    /** Cross-app hook whose LSPosed scope is managed manually by the user. */
    data object UserManaged : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = emptySet()
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = emptySet()
    }

    /** Key that always affects a fixed set of scopes. */
    data class Fixed(val scopes: Set<Scope>) : ScopeRule {
        constructor(vararg scopes: Scope) : this(scopes.toSet())

        override fun possibleScopes(sdkInt: Int): Set<Scope> = scopes
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = scopes
    }

    /** Key whose target scopes depend only on the host Android SDK version. */
    data class BySdk(
        val allPossibleScopes: Set<Scope>,
        private val resolver: (sdkInt: Int) -> Set<Scope>
    ) : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = resolver(sdkInt)
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = resolver(change.sdkInt)
    }

    /** Key whose target scopes depend on before/after preference state in memory. */
    data class Conditional(
        val allPossibleScopes: Set<Scope>,
        private val resolver: (PreferenceChange) -> Set<Scope>
    ) : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = allPossibleScopes
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = resolver(change)
    }
}

/** Single source of truth mapping every [PreferenceKeys] entry to its restart [ScopeRule]. */
object PreferenceScopeRegistry {

    private fun wallpaperZoomRule(
        primaryScope: Scope,
        switchKey: BoolKey,
        modeKey: StringKey,
        normalizeMode: (String?) -> String
    ): ScopeRule = ScopeRule.Conditional(
        allPossibleScopes = setOf(primaryScope, ScopeKeys.SYSTEM_SERVER)
    ) { change ->
        fun isSystemServerActive(state: Map<String, Any?>): Boolean {
            val enabled = (state[switchKey.name] as? Boolean) ?: switchKey.default
            if (!enabled) return false
            return WallpaperZoomModes.isContinuous(normalizeMode(state[modeKey.name] as? String))
        }
        if (isSystemServerActive(change.before) || isSystemServerActive(change.after)) {
            setOf(primaryScope, ScopeKeys.SYSTEM_SERVER)
        } else {
            setOf(primaryScope)
        }
    }

    private fun MutableMap<String, ScopeRule>.register(rule: ScopeRule, vararg keys: BoolKey) {
        keys.forEach { put(it.name, rule) }
    }

    private fun MutableMap<String, ScopeRule>.register(rule: ScopeRule, vararg keys: IntKey) {
        keys.forEach { put(it.name, rule) }
    }

    private fun MutableMap<String, ScopeRule>.register(rule: ScopeRule, vararg keys: FloatKey) {
        keys.forEach { put(it.name, rule) }
    }

    private fun MutableMap<String, ScopeRule>.register(rule: ScopeRule, vararg keys: StringKey) {
        keys.forEach { put(it.name, rule) }
    }

    val rules: Map<String, ScopeRule> = buildMap {
        // ── Dynamic / Conditional ───────────────────────────────────
        register(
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
            },
            PreferenceKeys.WORK_MODE_PORTRAIT
        )

        val shadeWallpaperZoomRule = wallpaperZoomRule(
            primaryScope = ScopeKeys.SYSTEM_UI,
            switchKey = PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW,
            modeKey = PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE,
            normalizeMode = WallpaperZoomModes::normalize
        )
        register(shadeWallpaperZoomRule, PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW)
        register(shadeWallpaperZoomRule, PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE)

        val quickstepWallpaperZoomRule = wallpaperZoomRule(
            primaryScope = ScopeKeys.LAUNCHER,
            switchKey = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM,
            modeKey = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE,
            normalizeMode = WallpaperZoomModes::normalizeQuickstep
        )
        register(quickstepWallpaperZoomRule, PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM)
        register(quickstepWallpaperZoomRule, PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE)

        // ── Multi-Scope Fixed ───────────────────────────────────────
        val launcherAndSystemUi = ScopeRule.Fixed(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)
        register(launcherAndSystemUi, PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS)
        register(launcherAndSystemUi, PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP)

        val systemServerAndSystemUi = ScopeRule.Fixed(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        register(
            systemServerAndSystemUi,
            PreferenceKeys.FREEFORM_EDGE_BUBBLE,
            PreferenceKeys.FINE_VOLUME_STEPS,
            PreferenceKeys.FORCE_IMMERSIVE_MODE
        )
        register(systemServerAndSystemUi, PreferenceKeys.FREEFORM_EDGE_BUBBLE_TRIGGER_PERCENT)

        register(
            ScopeRule.Fixed(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI),
            PreferenceKeys.ALLOW_DISPLAY_DOLBY
        )
        register(
            ScopeRule.Fixed(
                ScopeKeys.SETTINGS,
                ScopeKeys.PERMISSION_CONTROLLER,
                ScopeKeys.ZUI_SAFE_CENTER
            ),
            PreferenceKeys.PERMISSION_CONTROLLER_HOOK
        )
        register(
            ScopeRule.Fixed(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_SERVER),
            PreferenceKeys.SPLIT_SCREEN_MANDATORY
        )
        register(
            ScopeRule.Fixed(ScopeKeys.ZUI_SAFE_CENTER, ScopeKeys.LENOVO_SAFE_CENTER),
            PreferenceKeys.DISABLE_ALL_VIRUS_SCANS,
            PreferenceKeys.DEFAULT_ENABLE_AUTORUN
        )
        register(
            ScopeRule.Fixed(ScopeKeys.ZUI_RESOLVER, ScopeKeys.SYSTEM_SERVER),
            PreferenceKeys.RESOLVER_MENU_ENHANCE,
            PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT
        )
        register(
            ScopeRule.Fixed(ScopeKeys.OTA, ScopeKeys.TB_ENGINE),
            PreferenceKeys.OTA_LOCAL_INSTALL_SAF
        )

        // ── SYSTEM_SERVER ───────────────────────────────────────────
        val systemServer = ScopeRule.Fixed(ScopeKeys.SYSTEM_SERVER)
        register(
            systemServer,
            PreferenceKeys.DISABLE_FLAG_SECURE,
            PreferenceKeys.BYPASS_WEAK_BIOMETRIC_TIMEOUT,
            PreferenceKeys.ALLOW_GET_PACKAGES,
            PreferenceKeys.ALLOW_UNTRUSTED_TOUCH,
            PreferenceKeys.ALLOW_ALL_RESTRICTED_SETTINGS,
            PreferenceKeys.FORCE_SCREEN_ON_OFF_ANIMATION,
            PreferenceKeys.AI_INPUT_EXPAND,
            PreferenceKeys.KEEP_ROTATION,
            PreferenceKeys.ALLOW_RELATIVE_APP_LAUNCH,
            PreferenceKeys.FORCE_RELATIVE_APP_FREEFORM,
            PreferenceKeys.UNLOCK_OV_COMMON_APP_LIST,
            PreferenceKeys.DISABLE_HBM_THERMAL_LIMIT,
            PreferenceKeys.VOLUME_KEY_NONLINEAR,
            PreferenceKeys.PEN_HAPTIC_WAVEFORM_REDIRECT,
            PreferenceKeys.DISABLE_SAFE_VOLUME_WARNING,
            PreferenceKeys.DISABLE_ALERT_WINDOW_NOTIFICATION,
            PreferenceKeys.CLIPBOARD_ACCESS_TOAST_SUPPRESS,
            PreferenceKeys.PKG_MGR_ALLOW_DOWNGRADE,
            PreferenceKeys.PKG_MGR_BYPASS_VERIFICATION,
            PreferenceKeys.PKG_MGR_DISABLE_VERIFICATION_AGENT,
            PreferenceKeys.PKG_MGR_BYPASS_DIGEST,
            PreferenceKeys.PKG_MGR_USE_PREVIOUS_SIGNATURES,
            PreferenceKeys.PKG_MGR_BYPASS_EXACT_SIG_MATCH,
            PreferenceKeys.PKG_MGR_BYPASS_SHARED_USER,
            PreferenceKeys.PKG_MGR_ALLOW_HIDDEN_APIS_SYSTEM_APPS,
            PreferenceKeys.PKG_MGR_BYPASS_ARSC_RESTRICTION,
            PreferenceKeys.DISABLE_GAME_AUDIO,
            PreferenceKeys.HALF_WIDTH_PUNCT,
            PreferenceKeys.RESOLVER_OPEN_AUTO_LAUNCH_SINGLE
        )
        register(systemServer, PreferenceKeys.SCREEN_ON_OFF_ANIMATION_MS)
        register(
            systemServer,
            PreferenceKeys.CLIPBOARD_ACCESS_TOAST_PACKAGES,
            PreferenceKeys.AI_INPUT_EXPAND_SIGNS,
            PreferenceKeys.PEN_HAPTIC_WAVEFORM_REDIRECT_RULES,
            PreferenceKeys.HALF_WIDTH_PUNCT_SIGNS
        )

        // ── SYSTEM_UI ───────────────────────────────────────────────
        val systemUi = ScopeRule.Fixed(ScopeKeys.SYSTEM_UI)
        register(
            systemUi,
            PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD,
            PreferenceKeys.SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE,
            PreferenceKeys.SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD,
            PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE,
            PreferenceKeys.SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM,
            PreferenceKeys.VOLUME_SLIDER_FIDELITY,
            PreferenceKeys.STATUSBAR_DISPLAY_SECONDS,
            PreferenceKeys.STATUSBAR_DISPLAY_SECONDS_LONG_PRESS_TOGGLE,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK,
            PreferenceKeys.STATUSBAR_CLOCK_RED_ONE,
            PreferenceKeys.SYSTEMUI_CHARGE_WATTS,
            PreferenceKeys.SYSTEMUI_REAL_WATTS,
            PreferenceKeys.NOTIFICATION_ICON_LIMIT,
            PreferenceKeys.HIDE_NOTIFICATION_OVERFLOW_DOT,
            PreferenceKeys.STATUSBAR_CHIPS_FILTER,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_NOTIFICATION,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_MEDIA,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_CHARGING,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_FLASHLIGHT,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_BLUETOOTH_HEADSET,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_WELCOME_BACK,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_CALL,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_SCREEN_RECORD,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_SHARE_TO_APP,
            PreferenceKeys.STATUSBAR_CHIPS_HIDE_CAST_TO_OTHER_DEVICE,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE,
            PreferenceKeys.CONTROL_CENTER_NO_TILE_LABELS,
            PreferenceKeys.MEDIA_OUTPUT_DIALOG_CENTER,
            PreferenceKeys.MEDIA_OUTPUT_DIALOG_COLOR,
            PreferenceKeys.NO_CHARGE_ANIMATION,
            PreferenceKeys.NATIVE_NOTIFICATION_ICON,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_SIZE,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_DOUBLELAYER,
            PreferenceKeys.CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_SLOW,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_BOTH,
            PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE,
            PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD,
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR,
            PreferenceKeys.FORCE_LENOVO_AOD,
            PreferenceKeys.QS_ROUND_CORNER,
            PreferenceKeys.HEAD_UP_ROUND_CORNER,
            PreferenceKeys.TILE_ROUND_CORNER,
            PreferenceKeys.SLIDER_ROUND_CORNER,
            PreferenceKeys.BRIGHTNESS_SLIDER_PERCENTAGE,
            PreferenceKeys.VOLUME_SLIDER_PERCENTAGE,
            PreferenceKeys.CONTROL_CENTER_LONG_PRESS,
            PreferenceKeys.VOLUME_DETAIL_PANEL,
            PreferenceKeys.HIDE_DETAIL_INDICATOR,
            PreferenceKeys.QS_COLOR,
            PreferenceKeys.NOTIFICATION_CENTER_BLUR,
            PreferenceKeys.GUEST_MODE_CONTROLLER,
            PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS,
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE,
            PreferenceKeys.SWAP_SLIDERS_POSITION,
            PreferenceKeys.CUSTOM_CHARGE_ANIMATION,
            PreferenceKeys.CHARGE_ANIMATION_DURATION,
            PreferenceKeys.FORCE_NATIVE_AOD,
            PreferenceKeys.LOCK_SCREEN_CLOCK_COLOR_CUSTOM,
            PreferenceKeys.FORCE_LONG_SCREENSHOT_AOSP,
            PreferenceKeys.BYPASS_FACE_AUTH_TIMEOUT,
            PreferenceKeys.SHADE_REBOUND_FIX,
            PreferenceKeys.SCREENSHOT_REMOVE_MIN_CROP_SIZE,
            PreferenceKeys.AOSP_SCREEN_RECORD,
            PreferenceKeys.AOSP_POWER_MENU,
            PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS,
            PreferenceKeys.ZUI_PHONE_POWER_MENU,
            PreferenceKeys.ZUI_SCREEN_RECORD_LIVE_CHIP,
            PreferenceKeys.ZUI_SCREEN_RECORD_ENHANCE,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE_ENABLED,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING_ENABLED,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR_ENABLED,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_BOLD,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_ITALIC,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE_ENABLED,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING_ENABLED,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR_ENABLED,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_BOLD,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_ITALIC,
            PreferenceKeys.CUSTOM_QS_COLOR,
            PreferenceKeys.CUSTOM_LABEL_COLOR,
            PreferenceKeys.CUSTOM_SECOND_LABEL_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR,
            PreferenceKeys.CUSTOM_HEAD_UP_TILES,
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE,
            PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_VOLTAGE,
            PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_CURRENT,
            PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_POWER,
            PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_TEMPERATURE,
            PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_INDICATOR,
            PreferenceKeys.SYSTEMUI_REALWATTS_CUSTOM_FORMAT_ENABLED,
            PreferenceKeys.AUTO_OWNER_INFO,
            PreferenceKeys.OWNER_INFO_OVERRIDE_DEVICE,
            PreferenceKeys.DESKTOP_LIVE_WALLPAPER,
            PreferenceKeys.YIYAN
        )
        register(
            systemUi,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_COLOR,
            PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE,
            PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE,
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE,
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE,
            PreferenceKeys.NOTIFY_NUM_SIZE,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_COLOR,
            PreferenceKeys.TILE_ROUND_CORNER_RADIUS,
            PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS,
            PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS,
            PreferenceKeys.CUSTOM_QS_ACTIVE_COLOR_VAL,
            PreferenceKeys.CUSTOM_LABEL_ACTIVE_COLOR_VAL,
            PreferenceKeys.CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL,
            PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL,
            PreferenceKeys.NOTIFICATION_CENTER_BLUR_PERCENT,
            PreferenceKeys.QS_PANEL_WIDTH_PERCENT,
            PreferenceKeys.QS_TILE_COLUMNS,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS,
            PreferenceKeys.CHARGE_ANIMATION_DURATION_MS,
            PreferenceKeys.LOCK_SCREEN_CLOCK_COLOR_VALUE,
            PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_WIDTH_PERCENT,
            PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_HEIGHT_PERCENT
        )
        register(
            systemUi,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_TEXT_SIZE,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_LETTER_SPACING,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_REFRESH_INTERVAL,
            PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_THRESHOLD,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_TEXT_SIZE,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_LETTER_SPACING
        )
        register(
            systemUi,
            PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE_FORMAT,
            PreferenceKeys.API_URL,
            PreferenceKeys.REGULAR,
            PreferenceKeys.OWNER_INFO_SOURCE,
            PreferenceKeys.CUSTOM_STATUSBAR_CLOCK_FORMAT,
            PreferenceKeys.SYSTEMUI_REALWATTS_CUSTOM_FORMAT,
            PreferenceKeys.DESKTOP_LIVE_WALLPAPER_SCALE_MODE,
            PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE,
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE,
            PreferenceKeys.HEAD_UP_TILE_SLOT_1,
            PreferenceKeys.HEAD_UP_TILE_SLOT_2
        )

        // ── SETTINGS ────────────────────────────────────────────────
        val settings = ScopeRule.Fixed(ScopeKeys.SETTINGS)
        register(
            settings,
            PreferenceKeys.REMOVE_BLACKLIST,
            PreferenceKeys.APP_DETAILS,
            PreferenceKeys.SETTINGS_APP_ICON_UNMASK,
            PreferenceKeys.ZTOOL_SETTINGS_ENTRY,
            PreferenceKeys.HIDE_OTA_UPDATE_HINT,
            PreferenceKeys.ALLOW_ADD_LANGUAGE,
            PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO,
            PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED,
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME,
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME
        )
        register(
            settings,
            PreferenceKeys.ABOUT_DEVICE_INFO_MODEL,
            PreferenceKeys.ABOUT_DEVICE_INFO_CPU,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION,
            PreferenceKeys.ABOUT_DEVICE_INFO_ROM,
            PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE,
            PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION,
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE
        )

        // ── LAUNCHER ────────────────────────────────────────────────
        val launcher = ScopeRule.Fixed(ScopeKeys.LAUNCHER)
        register(
            launcher,
            PreferenceKeys.LAUNCHER_FORCE_FREEFORM_ENTRY,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TRIGGER,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_ROUNDED,
            PreferenceKeys.DISABLE_FORCE_STOP,
            PreferenceKeys.ZUI_LAUNCHER_HOTSEAT,
            PreferenceKeys.CUSTOM_GRID_SIZE,
            PreferenceKeys.CLEAN_GLOBAL_SEARCH,
            PreferenceKeys.DISABLE_DOCK_BAR,
            PreferenceKeys.DISABLE_DOCK_BACKGROUND,
            PreferenceKeys.LAUNCHER_RECENT_TASK_MEMORY_VIEW,
            PreferenceKeys.LAUNCHER_NO_LABEL_MODE,
            PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE,
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE,
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE,
            PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT,
            PreferenceKeys.DISMISS_CLOUD_FOLDER_CONFIRMATION,
            PreferenceKeys.DISABLE_RECENT_APPS_DISPLAY,
            PreferenceKeys.LAUNCHER_BATCH_UNINSTALL,
            PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT,
            PreferenceKeys.LAUNCHER_SHARE_APP_RENAME,
            PreferenceKeys.LAUNCHER_SHARE_APP_APKS,
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS,
            PreferenceKeys.LAUNCHER_LIQUID_GLASS,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_ALIGN,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_SQUARE_STYLE,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_STRIP_STYLE,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_WIDE_STYLE,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND,
            PreferenceKeys.LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND,
            PreferenceKeys.LAUNCHER_BIG_FOLDER_BLUR_GUARD,
            PreferenceKeys.LAUNCHER_APP_ICON_UNMASK,
            PreferenceKeys.LAUNCHER_APP_ICON_UNMASK_DYNAMIC,
            PreferenceKeys.LAUNCHER_WIDE_GRID,
            PreferenceKeys.LAUNCHER_WIDE_GRID_SQUARE,
            PreferenceKeys.LAUNCHER_ICON_SCALE_OVERRIDE,
            PreferenceKeys.LAUNCHER_ICON_PACK,
            PreferenceKeys.REMOVE_HOT_WORD_VIEW,
            PreferenceKeys.REMOVE_SEARCH_RECOMMEND,
            PreferenceKeys.BEAUTIFY_RAM_INFO,
            PreferenceKeys.FORCE_STOP_WHITE_LIST_ENABLE
        )
        register(
            launcher,
            PreferenceKeys.CUSTOM_LAUNCHER_ROW,
            PreferenceKeys.CUSTOM_LAUNCHER_COLUMN,
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT,
            PreferenceKeys.LAUNCHER_WIDE_GRID_SIDE_INSET,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT,
            PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP
        )
        register(
            launcher,
            PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE,
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE_VALUE,
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE
        )
        register(
            launcher,
            PreferenceKeys.LAUNCHER_ICON_PACK_PACKAGE,
            PreferenceKeys.FORCE_STOP_WHITE_LIST
        )

        // ── GAME_SERVICE ────────────────────────────────────────────
        val gameService = ScopeRule.Fixed(ScopeKeys.GAME_SERVICE)
        register(
            gameService,
            PreferenceKeys.AUTO_MISTAKE_TOUCH,
            PreferenceKeys.DISABLE_GAME_AUDIO_APP,
            PreferenceKeys.DISGUISE_TB322FC,
            PreferenceKeys.FIX_CPU_CLOCK,
            PreferenceKeys.FIX_SOC_TEMP,
            PreferenceKeys.MISTAKE_TOUCH_WHITE_LIST
        )
        register(
            gameService,
            PreferenceKeys.FIX_CPU_CLOCK_CORE,
            PreferenceKeys.FIX_SOC_TEMP_ZONE_INDEX_HINT
        )
        register(
            gameService,
            PreferenceKeys.DEVICE_DISGUISE_MODEL,
            PreferenceKeys.MISTAKE_TOUCH_WHITE_LIST_GAME,
            PreferenceKeys.FIX_CPU_CLOCK_NODE,
            PreferenceKeys.FIX_SOC_TEMP_ZONE_TYPE
        )

        // ── PACKAGE_INSTALLER ───────────────────────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.PACKAGE_INSTALLER),
            PreferenceKeys.DISABLE_SCAN_APK,
            PreferenceKeys.ALWAYS_ALLOW_PERMISSION,
            PreferenceKeys.SKIP_WARN_PAGE,
            PreferenceKeys.DISABLE_INSTALLER_AD,
            PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK,
            PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX,
            PreferenceKeys.PACKAGE_INSTALLER_DISABLE_DELETE,
            PreferenceKeys.PACKAGE_INSTALLER_LOCK_DELETE_CHECKBOX,
            PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS,
            PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE
        )

        // ── OTA ─────────────────────────────────────────────────────
        val ota = ScopeRule.Fixed(ScopeKeys.OTA)
        register(
            ota,
            PreferenceKeys.DISABLE_OTA_CHECK,
            PreferenceKeys.NO_AUTO_OTA_INSTALL,
            PreferenceKeys.BLOCK_OTA_INSTALL_DIALOG,
            PreferenceKeys.HIDE_OTA_NOTIFICATIONS,
            PreferenceKeys.OTA_CHANGELOG_LINE_SPACING
        )
        register(ota, PreferenceKeys.OTA_CHANGELOG_LINE_SPACING_DP)

        // ── TB_ENGINE ───────────────────────────────────────────────
        val tbEngine = ScopeRule.Fixed(ScopeKeys.TB_ENGINE)
        register(
            tbEngine,
            PreferenceKeys.CUSTOM_OTA_PARAMETERS,
            PreferenceKeys.DISABLE_TB_ENGINE_AUTO_DOWNLOAD,
            PreferenceKeys.DISABLE_TB_ENGINE_AUTO_INSTALL,
            PreferenceKeys.DISABLE_TB_ENGINE_APP_UPDATE,
            PreferenceKeys.DISABLE_TB_ENGINE_PUSH,
            PreferenceKeys.DISABLE_TB_ENGINE_REPORTING,
            PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA
        )
        register(
            tbEngine,
            PreferenceKeys.CUSTOM_OTA_TARGET_VERSION_NAME,
            PreferenceKeys.CUSTOM_OTA_TARGET_DEVICE_ID,
            PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY,
            PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY,
            PreferenceKeys.TB_ENGINE_OTA_CERT
        )

        // ── LENOVO_DEVICE_SERVICE / TAB_PUSHOUT ─────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.LENOVO_DEVICE_SERVICE),
            PreferenceKeys.DISABLE_LSF_DEVICE_PUSH,
            PreferenceKeys.DISABLE_LSF_DEVICE_AUTO_INSTALL,
            PreferenceKeys.DISABLE_LSF_DEVICE_APP_LIST_REPORTING
        )
        register(
            ScopeRule.Fixed(ScopeKeys.TAB_PUSHOUT),
            PreferenceKeys.DISABLE_TAB_PUSHOUT_SDAC
        )

        // ── ZUI_PERFORMANCE ─────────────────────────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.ZUI_PERFORMANCE),
            PreferenceKeys.PP_BLOCK_POWER_POLICY_SYNC,
            PreferenceKeys.PP_BLOCK_GAME_POLICY_UPDATE
        )

        // ── WALLPAPER_SETTINGS ──────────────────────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.WALLPAPER_SETTINGS),
            PreferenceKeys.CHARGE_ANIMATION_FIX
        )

        // ── DOCUMENTS_UI ────────────────────────────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.DOCUMENTS_UI),
            PreferenceKeys.DOCUMENTS_UI_BYPASS
        )

        // ── MOBILE_DESKTOP ──────────────────────────────────────────
        register(
            ScopeRule.Fixed(ScopeKeys.MOBILE_DESKTOP),
            PreferenceKeys.AUTO_ACCEPT_FILE_TRANSFER,
            PreferenceKeys.BYPASS_SHARE_WARNING,
            PreferenceKeys.DISABLE_NEARBY_SHARE_COUNTDOWN
        )

        // ── SOGOU_OEM_IME ───────────────────────────────────────────
        val sogouIme = ScopeRule.Fixed(ScopeKeys.SOGOU_OEM_IME)
        register(sogouIme, PreferenceKeys.SOGOU_ENTER_KEY)
        register(sogouIme, PreferenceKeys.SOGOU_ENTER_KEY_MODE)

        // ── FREEFORM_SIDEBAR ────────────────────────────────────────
        val freeformSidebar = ScopeRule.Fixed(ScopeKeys.FREEFORM_SIDEBAR)
        register(
            freeformSidebar,
            PreferenceKeys.SIDEBAR_DRAWER_ENHANCE,
            PreferenceKeys.SIDEBAR_DRAWER_EDITABLE,
            PreferenceKeys.SIDEBAR_ALLAPPS_SECTIONS,
            PreferenceKeys.SIDEBAR_ALLAPPS_SEARCH,
            PreferenceKeys.SIDEBAR_DISABLE_AUTO_HIDE
        )
        register(
            freeformSidebar,
            PreferenceKeys.SIDEBAR_DRAWER_SLOTS,
            PreferenceKeys.SIDEBAR_DRAWER_RECENT_SLOTS
        )

        // ── ZUI_RESOLVER ────────────────────────────────────────────
        val zuiResolver = ScopeRule.Fixed(ScopeKeys.ZUI_RESOLVER)
        register(
            zuiResolver,
            PreferenceKeys.RESOLVER_DIRECT_SHARE_HIDE_ALL,
            PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER
        )
        register(
            zuiResolver,
            PreferenceKeys.RESOLVER_OPEN_BLOCKED,
            PreferenceKeys.RESOLVER_OPEN_PINNED,
            PreferenceKeys.RESOLVER_SHARE_BLOCKED,
            PreferenceKeys.RESOLVER_SHARE_PINNED,
            PreferenceKeys.RESOLVER_DIRECT_SHARE_BLOCKED,
            PreferenceKeys.RESOLVER_DIRECT_SHARE_PINNED
        )

        // ── User-Managed Cross-App UI Components ────────────────────
        register(
            ScopeRule.UserManaged,
            PreferenceKeys.ZUI_DIALOG_SKIN,
            PreferenceKeys.ZUI_DIALOG_HIDE_DIVIDER,
            PreferenceKeys.ZUI_DIALOG_FOLLOW_SYSTEM_COLORS,
            PreferenceKeys.ZUI_LOADING_INDICATOR,
            PreferenceKeys.ZUI_SWITCH_STYLE,
            PreferenceKeys.ZUI_SWITCH_FOLLOW_SYSTEM_COLORS,
            PreferenceKeys.ZUI_LOADING_INDICATOR_FOLLOW_SYSTEM_COLORS
        )
        register(
            ScopeRule.UserManaged,
            PreferenceKeys.ZUI_DIALOG_BUTTON_RADIUS,
            PreferenceKeys.ZUI_DIALOG_POSITIVE_COLOR,
            PreferenceKeys.ZUI_DIALOG_NEGATIVE_COLOR,
            PreferenceKeys.ZUI_LOADING_INDICATOR_COLOR,
            PreferenceKeys.ZUI_SWITCH_TRACK_COLOR
        )
        register(
            ScopeRule.UserManaged,
            PreferenceKeys.ZUI_LOADING_INDICATOR_STYLE,
            PreferenceKeys.ZUI_SWITCH_STYLE_KIND,
            PreferenceKeys.ZUI_SWITCH_MARK
        )

        // ── App-Local / Internal Bookkeeping (No Restart Needed) ────
        register(
            ScopeRule.None,
            PreferenceKeys.TEST_HOOK,
            PreferenceKeys.FIX_NIGHT_MODE_OVERRIDE,
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS,
            PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE,
            PreferenceKeys.ZTOOL_SETTINGS_SHOW_ALL_APPS,
            PreferenceKeys.ZUI_LAUNCHER_HOTSEAT_BACKUP,
            PreferenceKeys.DISABLE_DOCK_WARNING_CONFIRMED,
            PreferenceKeys.AUTO_CHECK_UPDATE,
            PreferenceKeys.USE_GH_PROXY_FOR_UPDATE,
            PreferenceKeys.HIDE_FROM_RECENTS,
            PreferenceKeys.IS_SYSTEMUI_PERMISSION_CONFIRMED,
            PreferenceKeys.IS_CONFIG_UPGRADED
        )
        register(ScopeRule.None, PreferenceKeys.LOG_LEVEL)
        register(
            ScopeRule.None,
            PreferenceKeys.CHARGE_WATTS_SELECTED_OPTION,
            PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN
        )
    }

    /** Returns the [ScopeRule] registered for [key], or null if [key] is unregistered. */
    fun ruleFor(key: String): ScopeRule? = rules[key]

    /** Resolves all scopes dirtied by committing [changedKeys] from [before] to [after]. */
    fun resolveDirtyScopes(
        changedKeys: Set<String>,
        before: Map<String, Any?>,
        after: Map<String, Any?>,
        sdkInt: Int
    ): Set<Scope> {
        if (changedKeys.isEmpty()) return emptySet()
        return buildSet {
            for (key in changedKeys) {
                val rule = rules[key] ?: continue
                addAll(rule.resolveDirty(PreferenceChange(key, before, after, sdkInt)))
            }
        }
    }

    /** Returns the possible scopes for [key] under [sdkInt], or empty set if unregistered. */
    fun possibleScopesFor(key: String, sdkInt: Int): Set<Scope> =
        rules[key]?.possibleScopes(sdkInt).orEmpty()
}
