package com.qimian233.ztool.data.health

import android.os.Build
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.StringKey
import com.qimian233.ztool.utils.ModulePreferencesUtils

/** Aggregate Hook feature health counts displayed on the Home status card. */
data class HookHealthSummary(
    val totalCount: Int = 0,
    val enabledCount: Int = 0,
    val errorCount: Int = 0
)

/** One currently-enabled Hook feature carrying active current-version error records. */
data class AbnormalHookFeature(
    val featureId: String,
    val activeRowIds: List<String>,
    val records: List<HookErrorRecord>
)

/** Evaluated Hook health snapshot combining feature summary, abnormal items, and red-row errors. */
data class HookHealthState(
    val summary: HookHealthSummary = HookHealthSummary(),
    val abnormalFeatures: List<AbnormalHookFeature> = emptyList(),
    val uiRowErrors: Map<String, List<HookErrorRecord>> = emptyMap()
)

/** Pure-Kotlin preference snapshot adapter decoupled from Android `SharedPreferences`. */
class HookPrefSnapshot(private val raw: Map<String, Any?>) {
    fun contains(key: BoolKey): Boolean = raw.containsKey(key.name)

    fun bool(key: BoolKey): Boolean =
        ModulePreferencesUtils.coerceBooleanValue(raw[key.name]) ?: key.default

    fun string(key: StringKey): String =
        ModulePreferencesUtils.coerceStringValue(raw[key.name]) ?: key.default
}

/** Binds one user-facing Hook feature to its Hook `moduleKey`s, enabled predicate, and UI rows. */
internal class HookFeatureBinding(
    val featureId: String,
    val moduleKeys: Set<String>,
    val isFeatureEnabled: (HookPrefSnapshot, Int) -> Boolean,
    val matchingErrorRecords: (
        prefs: HookPrefSnapshot,
        sdkInt: Int,
        recordsByModuleKey: Map<String, List<HookErrorRecord>>
    ) -> List<HookErrorRecord>,
    val activeUiRowIds: (HookPrefSnapshot, Int) -> Set<String>
)

/**
 * Pure-Kotlin evaluator computing [HookHealthState] from local preferences and [HookErrorRecord]s.
 * Keeps zero `libxposed` imports so UI and JVM unit tests run when LSPosed is absent.
 */
object HookHealthEvaluator {

    /** Hook module keys intentionally excluded from user-facing feature counts (no UI toggle). */
    internal val IGNORED_NON_UI_MODULE_KEYS: Set<String> = setOf(
        PreferenceKeys.TEST_HOOK.name,
        PreferenceKeys.CLEAN_GLOBAL_SEARCH.name
    )

    private val STANDARD_BOOL_FEATURES: List<BoolKey> = listOf(
        PreferenceKeys.FORCE_IMMERSIVE_MODE,
        PreferenceKeys.DISABLE_FLAG_SECURE,
        PreferenceKeys.BYPASS_WEAK_BIOMETRIC_TIMEOUT,
        PreferenceKeys.ALLOW_GET_PACKAGES,
        PreferenceKeys.ALLOW_ALL_RESTRICTED_SETTINGS,
        PreferenceKeys.ALLOW_UNTRUSTED_TOUCH,
        PreferenceKeys.FORCE_SCREEN_ON_OFF_ANIMATION,
        PreferenceKeys.DISABLE_SAFE_VOLUME_WARNING,
        PreferenceKeys.DISABLE_ALERT_WINDOW_NOTIFICATION,
        PreferenceKeys.KEEP_ROTATION,
        PreferenceKeys.WORK_MODE_PORTRAIT,
        PreferenceKeys.ALLOW_RELATIVE_APP_LAUNCH,
        PreferenceKeys.FORCE_RELATIVE_APP_FREEFORM,
        PreferenceKeys.FREEFORM_EDGE_BUBBLE,
        PreferenceKeys.DISABLE_HBM_THERMAL_LIMIT,
        PreferenceKeys.CLIPBOARD_ACCESS_TOAST_SUPPRESS,
        PreferenceKeys.SPLIT_SCREEN_MANDATORY,
        PreferenceKeys.UNLOCK_OV_COMMON_APP_LIST,
        PreferenceKeys.FINE_VOLUME_STEPS,
        PreferenceKeys.VOLUME_KEY_NONLINEAR,
        PreferenceKeys.PEN_HAPTIC_WAVEFORM_REDIRECT,
        PreferenceKeys.HALF_WIDTH_PUNCT,
        PreferenceKeys.AI_INPUT_EXPAND,
        PreferenceKeys.RESOLVER_MENU_ENHANCE,
        PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT,
        PreferenceKeys.PKG_MGR_ALLOW_DOWNGRADE,
        PreferenceKeys.PKG_MGR_BYPASS_VERIFICATION,
        PreferenceKeys.PKG_MGR_DISABLE_VERIFICATION_AGENT,
        PreferenceKeys.PKG_MGR_BYPASS_DIGEST,
        PreferenceKeys.PKG_MGR_BYPASS_EXACT_SIG_MATCH,
        PreferenceKeys.PKG_MGR_BYPASS_SHARED_USER,
        PreferenceKeys.PKG_MGR_ALLOW_HIDDEN_APIS_SYSTEM_APPS,
        PreferenceKeys.PKG_MGR_BYPASS_ARSC_RESTRICTION,
        PreferenceKeys.ZUI_LOADING_INDICATOR,
        PreferenceKeys.ZUI_SWITCH_STYLE,
        PreferenceKeys.AUTO_OWNER_INFO,
        PreferenceKeys.NOTIFICATION_ICON_LIMIT,
        PreferenceKeys.HIDE_NOTIFICATION_OVERFLOW_DOT,
        PreferenceKeys.STATUSBAR_CHIPS_FILTER,
        PreferenceKeys.ZUI_SCREEN_RECORD_LIVE_CHIP,
        PreferenceKeys.CUSTOM_CONTROL_CENTER_DATE,
        PreferenceKeys.CONTROL_CENTER_NO_TILE_LABELS,
        PreferenceKeys.CUSTOM_HEAD_UP_TILES,
        PreferenceKeys.NO_CHARGE_ANIMATION,
        PreferenceKeys.NATIVE_NOTIFICATION_ICON,
        PreferenceKeys.FORCE_LONG_SCREENSHOT_AOSP,
        PreferenceKeys.SHADE_REBOUND_FIX,
        PreferenceKeys.SCREENSHOT_REMOVE_MIN_CROP_SIZE,
        PreferenceKeys.AOSP_SCREEN_RECORD,
        PreferenceKeys.ZUI_SCREEN_RECORD_ENHANCE,
        PreferenceKeys.CHARGE_ANIMATION_DURATION,
        PreferenceKeys.FORCE_LENOVO_AOD,
        PreferenceKeys.FORCE_NATIVE_AOD,
        PreferenceKeys.BYPASS_FACE_AUTH_TIMEOUT,
        PreferenceKeys.LOCK_SCREEN_CLOCK_COLOR_CUSTOM,
        PreferenceKeys.BRIGHTNESS_SLIDER_PERCENTAGE,
        PreferenceKeys.VOLUME_SLIDER_PERCENTAGE,
        PreferenceKeys.VOLUME_SLIDER_FIDELITY,
        PreferenceKeys.CONTROL_CENTER_LONG_PRESS,
        PreferenceKeys.VOLUME_DETAIL_PANEL,
        PreferenceKeys.HIDE_DETAIL_INDICATOR,
        PreferenceKeys.HIDE_SMALL_TILE_DETAIL_INDICATOR,
        PreferenceKeys.SMALL_TILE_LONG_PRESS_DETAIL,
        PreferenceKeys.NOTIFICATION_CENTER_BLUR,
        PreferenceKeys.GUEST_MODE_CONTROLLER,
        PreferenceKeys.PORTRAIT_SPLIT_SHADE,
        PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT,
        PreferenceKeys.CUSTOMIZE_SLIDER_STYLE,
        PreferenceKeys.SWAP_SLIDERS_POSITION,
        PreferenceKeys.CUSTOM_CHARGE_ANIMATION,
        PreferenceKeys.MEDIA_OUTPUT_DIALOG_CENTER,
        PreferenceKeys.MEDIA_OUTPUT_DIALOG_COLOR,
        PreferenceKeys.DESKTOP_LIVE_WALLPAPER,
        PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS,
        PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD,
        PreferenceKeys.SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE,
        PreferenceKeys.SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE,
        PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD,
        PreferenceKeys.SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM,
        PreferenceKeys.REMOVE_BLACKLIST,
        PreferenceKeys.ALLOW_DISPLAY_DOLBY,
        PreferenceKeys.APP_DETAILS,
        PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED,
        PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED,
        PreferenceKeys.ZTOOL_SETTINGS_ENTRY,
        PreferenceKeys.HIDE_OTA_UPDATE_HINT,
        PreferenceKeys.ALLOW_ADD_LANGUAGE,
        PreferenceKeys.SETTINGS_APP_ICON_UNMASK,
        PreferenceKeys.PERMISSION_CONTROLLER_HOOK,
        PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK,
        PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS,
        PreferenceKeys.DISABLE_FORCE_STOP,
        PreferenceKeys.ZUI_LAUNCHER_HOTSEAT,
        PreferenceKeys.LAUNCHER_FORCE_FREEFORM_ENTRY,
        PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TRIGGER,
        PreferenceKeys.LAUNCHER_APP_ICON_UNMASK,
        PreferenceKeys.LAUNCHER_ICON_PACK,
        PreferenceKeys.CUSTOM_GRID_SIZE,
        PreferenceKeys.DISABLE_DOCK_BAR,
        PreferenceKeys.DISABLE_DOCK_BACKGROUND,
        PreferenceKeys.LAUNCHER_RECENT_TASK_MEMORY_VIEW,
        PreferenceKeys.LAUNCHER_NO_LABEL_MODE,
        PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE,
        PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE,
        PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE,
        PreferenceKeys.LAUNCHER_HIDE_BLUE_POINT,
        PreferenceKeys.DISMISS_CLOUD_FOLDER_CONFIRMATION,
        PreferenceKeys.LAUNCHER_BIG_FOLDER_ALIGN,
        PreferenceKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE,
        PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND,
        PreferenceKeys.LAUNCHER_SMALL_FOLDER_DISABLE_BACKGROUND,
        PreferenceKeys.LAUNCHER_BIG_FOLDER_BLUR_GUARD,
        PreferenceKeys.DISABLE_RECENT_APPS_DISPLAY,
        PreferenceKeys.LAUNCHER_BATCH_UNINSTALL,
        PreferenceKeys.LAUNCHER_WIDE_GRID,
        PreferenceKeys.LAUNCHER_ICON_SCALE_OVERRIDE,
        PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT,
        PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS,
        PreferenceKeys.LAUNCHER_LIQUID_GLASS,
        PreferenceKeys.AUTO_MISTAKE_TOUCH,
        PreferenceKeys.DISGUISE_TB322FC,
        PreferenceKeys.FIX_CPU_CLOCK,
        PreferenceKeys.FIX_SOC_TEMP,
        PreferenceKeys.DISABLE_OTA_CHECK,
        PreferenceKeys.OTA_LOCAL_INSTALL_SAF,
        PreferenceKeys.NO_AUTO_OTA_INSTALL,
        PreferenceKeys.BLOCK_OTA_INSTALL_DIALOG,
        PreferenceKeys.HIDE_OTA_NOTIFICATIONS,
        PreferenceKeys.OTA_CHANGELOG_LINE_SPACING,
        PreferenceKeys.CHARGE_ANIMATION_FIX,
        PreferenceKeys.DOCUMENTS_UI_BYPASS,
        PreferenceKeys.SIDEBAR_DRAWER_ENHANCE,
        PreferenceKeys.SIDEBAR_DISABLE_AUTO_HIDE,
        PreferenceKeys.DISABLE_ALL_VIRUS_SCANS,
        PreferenceKeys.DEFAULT_ENABLE_AUTORUN,
        PreferenceKeys.AUTO_ACCEPT_FILE_TRANSFER,
        PreferenceKeys.BYPASS_SHARE_WARNING,
        PreferenceKeys.DISABLE_NEARBY_SHARE_COUNTDOWN,
        PreferenceKeys.DISABLE_TB_ENGINE_AUTO_DOWNLOAD,
        PreferenceKeys.DISABLE_TB_ENGINE_AUTO_INSTALL,
        PreferenceKeys.DISABLE_TB_ENGINE_APP_UPDATE,
        PreferenceKeys.DISABLE_TB_ENGINE_PUSH,
        PreferenceKeys.DISABLE_TB_ENGINE_REPORTING,
        PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA,
        PreferenceKeys.CUSTOM_OTA_PARAMETERS,
        PreferenceKeys.DISABLE_LSF_DEVICE_PUSH,
        PreferenceKeys.DISABLE_LSF_DEVICE_AUTO_INSTALL,
        PreferenceKeys.DISABLE_LSF_DEVICE_APP_LIST_REPORTING,
        PreferenceKeys.DISABLE_TAB_PUSHOUT_SDAC,
        PreferenceKeys.PP_BLOCK_POWER_POLICY_SYNC,
        PreferenceKeys.PP_BLOCK_GAME_POLICY_UPDATE,
        PreferenceKeys.SOGOU_ENTER_KEY,
        PreferenceKeys.AUTO_BRIGHTNESS_OFFSET,
        PreferenceKeys.DISABLE_SOFT_KEYBOARD_SUPPRESSION,
        PreferenceKeys.LAUNCHER_INTERRUPT_SENSITIVITY,
        PreferenceKeys.PREVENT_FREEWRITE_IME_HIJACK,
        PreferenceKeys.SETTINGS_KEYBOARD_REPEAT_KEYS,
        PreferenceKeys.SLIDER_COLOR
    )

    internal val features: List<HookFeatureBinding> by lazy {
        buildList {
            for (key in STANDARD_BOOL_FEATURES) {
                add(standardBoolBinding(key))
            }
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.ZUI_DIALOG_SKIN,
                    switches = listOf(
                        PreferenceKeys.ZUI_DIALOG_SKIN,
                        PreferenceKeys.ZUI_DIALOG_HIDE_DIVIDER
                    )
                )
            )
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK,
                    switches = listOf(
                        PreferenceKeys.STATUSBAR_DISPLAY_SECONDS,
                        PreferenceKeys.STATUSBAR_CLOCK_RED_ONE,
                        PreferenceKeys.CUSTOM_STATUSBAR_CLOCK
                    )
                )
            )
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.SYSTEMUI_NETWORK_SPEED_DOUBLELAYER,
                    switches = listOf(
                        PreferenceKeys.SYSTEMUI_NETWORK_SPEED_SIZE,
                        PreferenceKeys.SYSTEMUI_NETWORK_SPEED_DOUBLELAYER,
                        PreferenceKeys.CUSTOM_NETWORK_SPEED_REFRESH_INTERVAL,
                        PreferenceKeys.SYSTEMUI_NETWORK_SPEED_HIDE_SLOW
                    )
                )
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name,
                    uiRowId = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name
                ) { prefs, _ ->
                    if (prefs.contains(PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR)) {
                        prefs.bool(PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR)
                    } else {
                        prefs.bool(PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE) ||
                            prefs.bool(PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR) ||
                            prefs.bool(PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD) ||
                            prefs.bool(PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR) ||
                            prefs.string(PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE) !=
                            PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE.default
                    }
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.AOSP_POWER_MENU.name,
                    uiRowId = PreferenceKeys.AOSP_POWER_MENU.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.AOSP_POWER_MENU) &&
                        !prefs.bool(PreferenceKeys.ZUI_PHONE_POWER_MENU)
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS.name,
                    uiRowId = PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS) &&
                        prefs.bool(PreferenceKeys.AOSP_POWER_MENU) &&
                        !prefs.bool(PreferenceKeys.ZUI_PHONE_POWER_MENU)
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.ZUI_PHONE_POWER_MENU.name,
                    uiRowId = PreferenceKeys.ZUI_PHONE_POWER_MENU.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.ZUI_PHONE_POWER_MENU) &&
                        !prefs.bool(PreferenceKeys.AOSP_POWER_MENU)
                }
            )
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.QS_ROUND_CORNER,
                    switches = listOf(
                        PreferenceKeys.HEAD_UP_ROUND_CORNER,
                        PreferenceKeys.TILE_ROUND_CORNER
                    )
                )
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.SLIDER_ROUND_CORNER.name,
                    uiRowId = PreferenceKeys.SLIDER_ROUND_CORNER.name
                ) { prefs, _ ->
                    if (prefs.contains(PreferenceKeys.SLIDER_ROUND_CORNER)) {
                        prefs.bool(PreferenceKeys.SLIDER_ROUND_CORNER)
                    } else {
                        prefs.bool(PreferenceKeys.QS_ROUND_CORNER)
                    }
                }
            )
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.QS_COLOR,
                    switches = listOf(
                        PreferenceKeys.QS_COLOR,
                        PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_COLOR,
                        PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_COLOR
                    )
                )
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE.name,
                    uiRowId = PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE) &&
                        !prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD)
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM.name,
                    uiRowId = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM) && (
                        prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN) ||
                            prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE) ||
                            prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE) ||
                            prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK) ||
                            prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK) ||
                            prefs.bool(PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE)
                        )
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX.name,
                    uiRowId = PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX.name
                ) { prefs, sdkInt ->
                    sdkInt >= 35 &&
                        prefs.bool(PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK) &&
                        prefs.bool(PreferenceKeys.PACKAGE_INSTALLER_V2_DARK_COLOR_FIX)
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.name,
                    uiRowId = PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.name
                ) { prefs, _ ->
                    !prefs.bool(PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK) &&
                        prefs.bool(PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE)
                }
            )
            add(
                multiSwitchUmbrellaBinding(
                    moduleKey = PreferenceKeys.DISABLE_SCAN_APK,
                    switches = listOf(
                        PreferenceKeys.DISABLE_INSTALLER_AD,
                        PreferenceKeys.PACKAGE_INSTALLER_DISABLE_DELETE,
                        PreferenceKeys.DISABLE_SCAN_APK,
                        PreferenceKeys.ALWAYS_ALLOW_PERMISSION,
                        PreferenceKeys.SKIP_WARN_PAGE
                    ),
                    extraGate = { prefs, _ -> !prefs.bool(PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK) }
                )
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.name,
                    uiRowId = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT) &&
                        prefs.bool(PreferenceKeys.LAUNCHER_SHARE_APP_RENAME)
                }
            )
            add(
                singleModuleBinding(
                    moduleKey = PreferenceKeys.LAUNCHER_SHARE_APP_APKS.name,
                    uiRowId = PreferenceKeys.LAUNCHER_SHARE_APP_APKS.name
                ) { prefs, _ ->
                    prefs.bool(PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT) &&
                        prefs.bool(PreferenceKeys.LAUNCHER_SHARE_APP_APKS)
                }
            )
            // Shade wallpaper zoom: SystemUI + system_server share SHADE_WALLPAPER_ZOOM_FOLLOW.
            add(standardBoolBinding(PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW))
            // Quickstep wallpaper zoom also relies on ShadeWallpaperZoomSystemHook in system_server.
            add(
                HookFeatureBinding(
                    featureId = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name,
                    moduleKeys = setOf(PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name),
                    isFeatureEnabled = { prefs, _ ->
                        prefs.bool(PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM)
                    },
                    matchingErrorRecords = { prefs, _, byKey ->
                        if (!prefs.bool(PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM)) {
                            emptyList()
                        } else {
                            val own = byKey[PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name].orEmpty()
                            val sharedSystem = byKey[PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW.name]
                                .orEmpty()
                                .filter { it.shortHookClass == "ShadeWallpaperZoomSystemHook" }
                            own + sharedSystem
                        }
                    },
                    activeUiRowIds = { prefs, _ ->
                        if (prefs.bool(PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM)) {
                            setOf(PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name)
                        } else {
                            emptySet()
                        }
                    }
                )
            )
            // Game Audio: 1 UI switch controlling DISABLE_GAME_AUDIO + DISABLE_GAME_AUDIO_APP.
            add(
                HookFeatureBinding(
                    featureId = PreferenceKeys.DISABLE_GAME_AUDIO.name,
                    moduleKeys = setOf(
                        PreferenceKeys.DISABLE_GAME_AUDIO.name,
                        PreferenceKeys.DISABLE_GAME_AUDIO_APP.name
                    ),
                    isFeatureEnabled = { prefs, _ ->
                        prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO) ||
                            prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO_APP)
                    },
                    matchingErrorRecords = { prefs, _, byKey ->
                        buildList {
                            if (prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO)) {
                                addAll(byKey[PreferenceKeys.DISABLE_GAME_AUDIO.name].orEmpty())
                            }
                            if (prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO_APP)) {
                                addAll(byKey[PreferenceKeys.DISABLE_GAME_AUDIO_APP.name].orEmpty())
                            }
                        }
                    },
                    activeUiRowIds = { prefs, _ ->
                        if (prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO) ||
                            prefs.bool(PreferenceKeys.DISABLE_GAME_AUDIO_APP)
                        ) {
                            setOf(PreferenceKeys.DISABLE_GAME_AUDIO.name)
                        } else {
                            emptySet()
                        }
                    }
                )
            )
            // Lockscreen Charge Watts: 1 UI dropdown controlling 2 mutually-exclusive BoolKeys.
            add(
                HookFeatureBinding(
                    featureId = PreferenceKeys.CHARGE_WATTS_SELECTED_OPTION.name,
                    moduleKeys = setOf(
                        PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name,
                        PreferenceKeys.SYSTEMUI_REAL_WATTS.name
                    ),
                    isFeatureEnabled = { prefs, _ ->
                        prefs.bool(PreferenceKeys.SYSTEMUI_CHARGE_WATTS) ||
                            prefs.bool(PreferenceKeys.SYSTEMUI_REAL_WATTS)
                    },
                    matchingErrorRecords = { prefs, _, byKey ->
                        buildList {
                            if (prefs.bool(PreferenceKeys.SYSTEMUI_CHARGE_WATTS)) {
                                addAll(byKey[PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name].orEmpty())
                            }
                            if (prefs.bool(PreferenceKeys.SYSTEMUI_REAL_WATTS)) {
                                addAll(byKey[PreferenceKeys.SYSTEMUI_REAL_WATTS.name].orEmpty())
                            }
                        }
                    },
                    activeUiRowIds = { prefs, _ ->
                        if (prefs.bool(PreferenceKeys.SYSTEMUI_CHARGE_WATTS) ||
                            prefs.bool(PreferenceKeys.SYSTEMUI_REAL_WATTS)
                        ) {
                            setOf(PreferenceKeys.CHARGE_WATTS_SELECTED_OPTION.name)
                        } else {
                            emptySet()
                        }
                    }
                )
            )
        }
    }

    /** Evaluates [rawPreferences] and current-version [records] into [HookHealthState]. */
    fun evaluate(
        rawPreferences: Map<String, Any?>,
        records: List<HookErrorRecord>,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): HookHealthState {
        val prefs = HookPrefSnapshot(rawPreferences)
        val recordsByModuleKey = records.groupBy { it.moduleKey }

        var enabledCount = 0
        var errorCount = 0
        val abnormalFeaturesBuilder = ArrayList<AbnormalHookFeature>()
        val rowErrorsBuilder = LinkedHashMap<String, MutableList<HookErrorRecord>>()

        for (feature in features) {
            val enabled = feature.isFeatureEnabled(prefs, sdkInt)
            if (!enabled) continue
            enabledCount++

            val activeErrors = feature.matchingErrorRecords(prefs, sdkInt, recordsByModuleKey)
            if (activeErrors.isNotEmpty()) {
                errorCount++
                val rowIds = feature.activeUiRowIds(prefs, sdkInt)
                val sortedFeatureRecords = activeErrors
                    .distinctBy { it.key }
                    .sortedByDescending { it.timestamp }
                abnormalFeaturesBuilder.add(
                    AbnormalHookFeature(
                        featureId = feature.featureId,
                        activeRowIds = rowIds.toList(),
                        records = sortedFeatureRecords
                    )
                )
                for (rowId in rowIds) {
                    val bucket = rowErrorsBuilder.getOrPut(rowId) { ArrayList() }
                    for (rec in sortedFeatureRecords) {
                        if (bucket.none { it.key == rec.key }) {
                            bucket.add(rec)
                        }
                    }
                }
            }
        }

        val sortedAbnormalFeatures = abnormalFeaturesBuilder.sortedWith(
            compareByDescending<AbnormalHookFeature> { item ->
                item.records.maxOfOrNull { it.timestamp } ?: 0L
            }.thenBy { it.featureId }
        )

        val sortedRowErrors = rowErrorsBuilder.mapValues { (_, list) ->
            list.sortedByDescending { it.timestamp }
        }

        return HookHealthState(
            summary = HookHealthSummary(
                totalCount = features.size,
                enabledCount = enabledCount,
                errorCount = errorCount
            ),
            abnormalFeatures = sortedAbnormalFeatures,
            uiRowErrors = sortedRowErrors
        )
    }

    private fun standardBoolBinding(key: BoolKey): HookFeatureBinding =
        singleModuleBinding(
            moduleKey = key.name,
            uiRowId = key.name
        ) { prefs, _ -> prefs.bool(key) }

    private fun singleModuleBinding(
        moduleKey: String,
        uiRowId: String,
        predicate: (HookPrefSnapshot, Int) -> Boolean
    ): HookFeatureBinding = HookFeatureBinding(
        featureId = moduleKey,
        moduleKeys = setOf(moduleKey),
        isFeatureEnabled = predicate,
        matchingErrorRecords = { prefs, sdkInt, byKey ->
            if (predicate(prefs, sdkInt)) byKey[moduleKey].orEmpty() else emptyList()
        },
        activeUiRowIds = { prefs, sdkInt ->
            if (predicate(prefs, sdkInt)) setOf(uiRowId) else emptySet()
        }
    )

    private fun multiSwitchUmbrellaBinding(
        moduleKey: BoolKey,
        switches: List<BoolKey>,
        extraGate: (HookPrefSnapshot, Int) -> Boolean = { _, _ -> true }
    ): HookFeatureBinding {
        val activeSwitches: (HookPrefSnapshot, Int) -> Set<String> = { prefs, sdkInt ->
            if (!extraGate(prefs, sdkInt)) {
                emptySet()
            } else {
                switches.filter { prefs.bool(it) }.mapTo(LinkedHashSet()) { it.name }
            }
        }
        return HookFeatureBinding(
            featureId = moduleKey.name,
            moduleKeys = setOf(moduleKey.name),
            isFeatureEnabled = { prefs, sdkInt -> activeSwitches(prefs, sdkInt).isNotEmpty() },
            matchingErrorRecords = { prefs, sdkInt, byKey ->
                if (activeSwitches(prefs, sdkInt).isNotEmpty()) {
                    byKey[moduleKey.name].orEmpty()
                } else {
                    emptyList()
                }
            },
            activeUiRowIds = activeSwitches
        )
    }
}
