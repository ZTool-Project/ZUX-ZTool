package com.qimian233.ztool.search

import androidx.annotation.StringRes
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.navigation.MainRoute
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAboutRouteName
import com.qimian233.ztool.ui.components.SearchHighlightIndexBridge

/** The required state of a searchable row's parent switch. */
enum class SearchParentMode { REQUIRE_ON, REQUIRE_OFF }

/** A searchable destination with a stable id and an existing navigation route. */
data class SearchEntry(
    val id: String,
    val route: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val summaryRes: Int? = null,
    /** Extra literal match terms (both languages welcome), e.g. English aliases. */
    val keywords: List<String> = emptyList(),
    /** Hide the entry when this package is not installed. Null = always visible. */
    val requiresPackage: String? = null,
    /** Title of the switch this row depends on, for the "requires …" annotation. */
    @param:StringRes val parentTitleRes: Int? = null,
    /** SearchEntry id of that parent switch; drives the highlight fallback. */
    val parentKey: String? = null,
    val parentMode: SearchParentMode = SearchParentMode.REQUIRE_ON,
    /** Free-form visibility note (e.g. style-gated theme rows). */
    @param:StringRes val conditionNoteRes: Int? = null,
    /** True for the Features-route cards; they navigate via the Features tab. */
    val isFeatureCard: Boolean = false,
    val featureDestination: FeatureDestination? = null,
    @param:StringRes val groupTitleRes: Int,
    @param:StringRes val groupSuffixRes: Int? = null
)

/** The searchable settings and feature destinations. */
// See docs/hook/add_frontend_item.md for index and highlight contracts.
object SearchIndex {

    private class Screen(
        val route: String,
        @param:StringRes val groupTitleRes: Int,
        @param:StringRes val groupSuffixRes: Int? = null,
        val requiresPackage: String? = null
    ) {
        fun item(
            id: String,
            @StringRes titleRes: Int,
            @StringRes summaryRes: Int? = null,
            @StringRes parentTitleRes: Int? = null,
            parentKey: String? = null,
            parentMode: SearchParentMode = SearchParentMode.REQUIRE_ON,
            @StringRes conditionNoteRes: Int? = null,
            keywords: List<String> = emptyList()
        ) = SearchEntry(
            id = id,
            route = route,
            titleRes = titleRes,
            summaryRes = summaryRes,
            keywords = keywords,
            requiresPackage = requiresPackage,
            parentTitleRes = parentTitleRes,
            parentKey = parentKey,
            parentMode = parentMode,
            conditionNoteRes = conditionNoteRes,
            isFeatureCard = false,
            featureDestination = null,
            groupTitleRes = groupTitleRes,
            groupSuffixRes = groupSuffixRes
        )
    }

    private val featureCards: List<SearchEntry> = listOf(
        SearchEntry(
            id = "feature_card_settings_detail",
            route = FeatureDestination.SettingsDetail.route,
            titleRes = R.string.settings_app_name,
            summaryRes = R.string.settings_app_description,
            requiresPackage = ScopeKeys.SETTINGS.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.SettingsDetail,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_game_tool",
            route = FeatureDestination.GameTool.route,
            titleRes = R.string.game_tool_app_name,
            summaryRes = R.string.game_tool_app_description,
            requiresPackage = ScopeKeys.GAME_SERVICE.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.GameTool,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_ota",
            route = FeatureDestination.Ota.route,
            titleRes = R.string.system_update_app_name,
            summaryRes = R.string.system_update_app_description,
            requiresPackage = ScopeKeys.OTA.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.Ota,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_package_installer",
            route = FeatureDestination.PackageInstaller.route,
            titleRes = R.string.package_installer_app_name,
            summaryRes = R.string.package_installer_app_description,
            requiresPackage = ScopeKeys.PACKAGE_INSTALLER.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.PackageInstaller,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_system_ui",
            route = FeatureDestination.SystemUi.route,
            titleRes = R.string.system_ui_app_name,
            summaryRes = R.string.system_ui_app_description,
            requiresPackage = ScopeKeys.SYSTEM_UI.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.SystemUi,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_launcher",
            route = FeatureDestination.Launcher.route,
            titleRes = R.string.launcher_app_name,
            summaryRes = R.string.launcher_app_description,
            requiresPackage = ScopeKeys.LAUNCHER.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.Launcher,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_mobile_desktop",
            route = FeatureDestination.MobileDesktop.route,
            titleRes = R.string.mobile_desktop_app_name,
            summaryRes = R.string.mobile_desktop_app_description,
            requiresPackage = ScopeKeys.MOBILE_DESKTOP.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.MobileDesktop,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_framework",
            route = FeatureDestination.Framework.route,
            titleRes = R.string.system_framework_app_name,
            summaryRes = R.string.system_framework_app_description,
            // The framework card is always visible on the Features tab (system-server scope).
            isFeatureCard = true,
            featureDestination = FeatureDestination.Framework,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_safe_center",
            route = FeatureDestination.SafeCenter.route,
            titleRes = R.string.safe_center_app_name,
            summaryRes = R.string.safe_center_app_description,
            requiresPackage = ScopeKeys.ZUI_SAFE_CENTER.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.SafeCenter,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_tb_engine",
            route = FeatureDestination.TbEngine.route,
            titleRes = R.string.tb_engine_app_name,
            summaryRes = R.string.tb_engine_app_description,
            requiresPackage = ScopeKeys.TB_ENGINE.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.TbEngine,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_zui_performance",
            route = FeatureDestination.ZuiPerformance.route,
            titleRes = R.string.zui_pp_app_name,
            summaryRes = R.string.zui_pp_app_description,
            requiresPackage = ScopeKeys.ZUI_PERFORMANCE.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.ZuiPerformance,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_sogou_ime",
            route = FeatureDestination.SogouIme.route,
            titleRes = R.string.sogou_ime_app_name,
            summaryRes = R.string.sogou_ime_app_description,
            requiresPackage = ScopeKeys.SOGOU_OEM_IME.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.SogouIme,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_device_service",
            route = FeatureDestination.DeviceService.route,
            titleRes = R.string.device_service_app_name,
            summaryRes = R.string.device_service_app_description,
            requiresPackage = ScopeKeys.LENOVO_DEVICE_SERVICE.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.DeviceService,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_freeform_bar",
            route = FeatureDestination.FreeformBar.route,
            titleRes = R.string.freeform_sidebar_app_name,
            summaryRes = R.string.freeform_sidebar_app_description,
            requiresPackage = ScopeKeys.FREEFORM_SIDEBAR.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.FreeformBar,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        // No requiresPackage: the card is not tied to any single installed app.
        SearchEntry(
            id = "feature_card_ui_components",
            route = FeatureDestination.UiComponents.route,
            titleRes = R.string.ui_components_app_name,
            summaryRes = R.string.ui_components_app_description,
            isFeatureCard = true,
            featureDestination = FeatureDestination.UiComponents,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        // Cross-app small-window hub; spans settings, SystemUI, launcher and framework.
        SearchEntry(
            id = "feature_card_freeform_hub",
            route = FeatureDestination.FreeformHub.route,
            titleRes = R.string.freeform_hub_app_name,
            summaryRes = R.string.freeform_hub_app_description,
            isFeatureCard = true,
            featureDestination = FeatureDestination.FreeformHub,
            groupTitleRes = R.string.search_group_feature_cards
        ),
        SearchEntry(
            id = "feature_card_resolver_menu",
            route = FeatureDestination.ResolverMenu.route,
            titleRes = R.string.resolver_app_name,
            summaryRes = R.string.resolver_app_description,
            requiresPackage = ScopeKeys.ZUI_RESOLVER.packageName,
            isFeatureCard = true,
            featureDestination = FeatureDestination.ResolverMenu,
            groupTitleRes = R.string.search_group_feature_cards
        )
    )

    private val systemUiHub = Screen(
        route = FeatureDestination.SystemUi.route,
        groupTitleRes = R.string.system_ui_app_name,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiStatusBar = Screen(
        route = HiddenRoute.SYSTEM_UI_STATUS_BAR,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_status_bar_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiLockScreen = Screen(
        route = HiddenRoute.SYSTEM_UI_LOCK_SCREEN,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_lock_screen_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiControlCenter = Screen(
        route = HiddenRoute.SYSTEM_UI_CONTROL_CENTER,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_control_center_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiControlCenterTiles = Screen(
        route = HiddenRoute.SYSTEM_UI_CONTROL_CENTER_TILES,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_control_center_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiControlCenterPortrait = Screen(
        route = HiddenRoute.SYSTEM_UI_CONTROL_CENTER_PORTRAIT,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_control_center_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiAnimationWallpaper = Screen(
        route = HiddenRoute.SYSTEM_UI_ANIMATION_WALLPAPER,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_animation_wallpaper_title_suffix,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val systemUiMisc = Screen(
        route = HiddenRoute.SYSTEM_UI_MISC,
        groupTitleRes = R.string.system_ui_app_name,
        groupSuffixRes = R.string.system_ui_common_misc,
        requiresPackage = ScopeKeys.SYSTEM_UI.packageName
    )

    private val framework = Screen(
        route = FeatureDestination.Framework.route,
        groupTitleRes = R.string.system_framework_app_name
    )

    private val settingsDetail = Screen(
        route = FeatureDestination.SettingsDetail.route,
        groupTitleRes = R.string.settings_app_name,
        requiresPackage = ScopeKeys.SETTINGS.packageName
    )

    private val settingsFontManager = Screen(
        route = HiddenRoute.SETTINGS_DETAIL_FONT_MANAGER,
        groupTitleRes = R.string.settings_app_name,
        groupSuffixRes = R.string.settings_font_manager_title_suffix,
        requiresPackage = ScopeKeys.SETTINGS.packageName
    )

    private val settingsAboutDeviceInfo = Screen(
        route = HiddenRoute.SETTINGS_DETAIL_ABOUT_DEVICE_INFO,
        groupTitleRes = R.string.settings_app_name,
        groupSuffixRes = R.string.settings_about_device_info_title_suffix,
        requiresPackage = ScopeKeys.SETTINGS.packageName
    )

    private val gameTool = Screen(
        route = FeatureDestination.GameTool.route,
        groupTitleRes = R.string.game_tool_app_name,
        requiresPackage = ScopeKeys.GAME_SERVICE.packageName
    )

    private val ota = Screen(
        route = FeatureDestination.Ota.route,
        groupTitleRes = R.string.system_update_app_name,
        requiresPackage = ScopeKeys.OTA.packageName
    )

    private val tbEngine = Screen(
        route = FeatureDestination.TbEngine.route,
        groupTitleRes = R.string.tb_engine_app_name,
        requiresPackage = ScopeKeys.TB_ENGINE.packageName
    )

    private val packageInstaller = Screen(
        route = FeatureDestination.PackageInstaller.route,
        groupTitleRes = R.string.package_installer_app_name,
        requiresPackage = ScopeKeys.PACKAGE_INSTALLER.packageName
    )

    private val launcherHub = Screen(
        route = FeatureDestination.Launcher.route,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherGrid = Screen(
        route = HiddenRoute.LAUNCHER_GRID,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherIcon = Screen(
        route = HiddenRoute.LAUNCHER_ICON,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherBigFolder = Screen(
        route = HiddenRoute.LAUNCHER_BIG_FOLDER,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherDock = Screen(
        route = HiddenRoute.LAUNCHER_DOCK,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherRecents = Screen(
        route = HiddenRoute.LAUNCHER_RECENTS,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherShortcuts = Screen(
        route = HiddenRoute.LAUNCHER_SHORTCUTS,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val launcherMisc = Screen(
        route = HiddenRoute.LAUNCHER_MISC,
        groupTitleRes = R.string.launcher_app_name,
        requiresPackage = ScopeKeys.LAUNCHER.packageName
    )

    private val mobileDesktop = Screen(
        route = FeatureDestination.MobileDesktop.route,
        groupTitleRes = R.string.mobile_desktop_app_name,
        requiresPackage = ScopeKeys.MOBILE_DESKTOP.packageName
    )

    private val safeCenter = Screen(
        route = FeatureDestination.SafeCenter.route,
        groupTitleRes = R.string.safe_center_app_name,
        requiresPackage = ScopeKeys.ZUI_SAFE_CENTER.packageName
    )

    private val zuiPerformance = Screen(
        route = FeatureDestination.ZuiPerformance.route,
        groupTitleRes = R.string.zui_pp_app_name,
        requiresPackage = ScopeKeys.ZUI_PERFORMANCE.packageName
    )

    private val sogouIme = Screen(
        route = FeatureDestination.SogouIme.route,
        groupTitleRes = R.string.sogou_ime_app_name,
        requiresPackage = ScopeKeys.SOGOU_OEM_IME.packageName
    )

    private val deviceService = Screen(
        route = FeatureDestination.DeviceService.route,
        groupTitleRes = R.string.device_service_app_name,
        requiresPackage = ScopeKeys.LENOVO_DEVICE_SERVICE.packageName
    )

    private val freeformBar = Screen(
        route = FeatureDestination.FreeformBar.route,
        groupTitleRes = R.string.freeform_sidebar_app_name,
        requiresPackage = ScopeKeys.FREEFORM_SIDEBAR.packageName
    )

    private val uiComponents = Screen(
        route = FeatureDestination.UiComponents.route,
        groupTitleRes = R.string.ui_components_app_name
    )

    private val freeformHub = Screen(
        route = FeatureDestination.FreeformHub.route,
        groupTitleRes = R.string.freeform_hub_app_name
    )

    private val resolverMenu = Screen(
        route = FeatureDestination.ResolverMenu.route,
        groupTitleRes = R.string.resolver_app_name,
        requiresPackage = ScopeKeys.ZUI_RESOLVER.packageName
    )

    private val appSettings = Screen(
        route = MainRoute.Settings.name,
        groupTitleRes = R.string.page_settings_title
    )

    private val themeSettings = Screen(
        route = HiddenRoute.SETTINGS_THEME,
        groupTitleRes = R.string.page_settings_app_ui_theme_settings
    )

    private val advancedSettings = Screen(
        route = HiddenRoute.SETTINGS_ADVANCED,
        groupTitleRes = R.string.page_settings_advanced_title
    )

    private val miscSettings = Screen(
        route = HiddenRoute.SETTINGS_MISC,
        groupTitleRes = R.string.page_settings_misc_title
    )

    private val aboutScreen = Screen(
        route = SettingsAboutRouteName,
        groupTitleRes = R.string.page_settings_about_ztool_title
    )

    private val acknowledgementsScreen = Screen(
        route = HiddenRoute.SETTINGS_ACKNOWLEDGEMENTS,
        groupTitleRes = R.string.page_settings_about_acknowledgements_title
    )

    val all: List<SearchEntry> = featureCards + listOf(
        systemUiHub.item(
            id = "system_ui_hub_status_bar",
            titleRes = R.string.system_ui_status_bar_page_title
        ),
        systemUiHub.item(
            id = "system_ui_hub_lock_screen",
            titleRes = R.string.system_ui_lock_screen_page_title
        ),
        systemUiHub.item(
            id = "system_ui_hub_control_center",
            titleRes = R.string.system_ui_control_center_page_title
        ),
        systemUiHub.item(
            id = "system_ui_hub_animation_wallpaper",
            titleRes = R.string.system_ui_animation_wallpaper_setting_title
        ),
        systemUiHub.item(
            id = "system_ui_hub_misc",
            titleRes = R.string.system_ui_common_misc
        ),

        systemUiStatusBar.item(
            id = "status_bar_display_seconds",
            titleRes = R.string.system_ui_status_bar_display_seconds_title,
        ),
        systemUiStatusBar.item(
            id = "status_bar_display_seconds_long_press_toggle",
            titleRes = R.string.system_ui_status_bar_display_seconds_long_press_title,
            summaryRes = R.string.system_ui_status_bar_display_seconds_long_press_summary,
            parentTitleRes = R.string.system_ui_status_bar_display_seconds_title,
            parentKey = "status_bar_display_seconds"
        ),
        systemUiStatusBar.item(
            id = "status_bar_clock_red_one",
            titleRes = R.string.system_ui_status_bar_clock_red_one_title,
            summaryRes = R.string.system_ui_status_bar_clock_red_one_summary,
        ),
        systemUiStatusBar.item(
            id = "status_bar_custom_clock",
            titleRes = R.string.system_ui_status_bar_custom_clock_title,
        ),
        systemUiStatusBar.item(
            id = "status_bar_clock_text_size",
            titleRes = R.string.system_ui_status_bar_text_size_title,
            parentTitleRes = R.string.system_ui_status_bar_custom_clock_title,
            parentKey = "status_bar_custom_clock"
        ),
        systemUiStatusBar.item(
            id = "status_bar_clock_letter_spacing",
            titleRes = R.string.system_ui_status_bar_letter_spacing_title,
            parentTitleRes = R.string.system_ui_status_bar_custom_clock_title,
            parentKey = "status_bar_custom_clock"
        ),
        systemUiStatusBar.item(
            id = "status_bar_clock_text_color",
            titleRes = R.string.system_ui_status_bar_text_color_title,
            parentTitleRes = R.string.system_ui_status_bar_custom_clock_title,
            parentKey = "status_bar_custom_clock"
        ),
        systemUiStatusBar.item(
            id = "status_bar_clock_text_bold",
            titleRes = R.string.system_ui_status_bar_text_bold_title,
            parentTitleRes = R.string.system_ui_status_bar_custom_clock_title,
            parentKey = "status_bar_custom_clock"
        ),
        systemUiStatusBar.item(
            id = "status_bar_notification_icon_limit",
            titleRes = R.string.system_ui_status_bar_notification_icon_limit_title
        ),
        systemUiStatusBar.item(
            id = "status_bar_notification_icon_limit_count",
            titleRes = R.string.system_ui_status_bar_notification_icon_limit_count_label,
            parentTitleRes = R.string.system_ui_status_bar_notification_icon_limit_title,
            parentKey = "status_bar_notification_icon_limit"
        ),
        systemUiStatusBar.item(
            id = "status_bar_notification_overflow_dot",
            titleRes = R.string.system_ui_status_bar_notification_overflow_dot_title,
            summaryRes = R.string.system_ui_status_bar_notification_overflow_dot_summary
        ),
        systemUiStatusBar.item(
            id = "status_bar_notification_icon_native",
            titleRes = R.string.system_ui_status_bar_notification_icon_native_title,
            summaryRes = R.string.system_ui_status_bar_notification_icon_native_summary
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_filter",
            titleRes = R.string.system_ui_status_bar_chips_filter_title,
            summaryRes = R.string.system_ui_status_bar_chips_filter_summary,
            keywords = listOf("实况通知", "灵动岛", "胶囊", "活动胶囊", "悬浮卡片", "DynamicBar", "island", "chip", "L3")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_notification",
            titleRes = R.string.system_ui_status_bar_chips_hide_notification_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_notification_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("实况通知", "灵动岛", "胶囊", "DynamicBar", "L3")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_media",
            titleRes = R.string.system_ui_status_bar_chips_hide_media_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_media_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("媒体", "音乐", "实况通知", "灵动岛", "胶囊", "Media", "L3")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_charging",
            titleRes = R.string.system_ui_status_bar_chips_hide_charging_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_charging_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("充电", "快充", "实况通知", "胶囊", "Charging")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_flashlight",
            titleRes = R.string.system_ui_status_bar_chips_hide_flashlight_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_flashlight_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("手电筒", "闪光灯", "实况通知", "胶囊", "Flashlight", "L3")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_bluetooth_headset",
            titleRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_bluetooth_headset_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("蓝牙", "耳机", "实况通知", "胶囊", "Bluetooth", "Headset")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_welcome_back",
            titleRes = R.string.system_ui_status_bar_chips_hide_welcome_back_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_welcome_back_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("欢迎回来", "实况通知", "胶囊", "Welcome")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_call",
            titleRes = R.string.system_ui_status_bar_chips_hide_call_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_call_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("通话", "电话", "实况通知", "胶囊", "Call", "L3")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_screen_record",
            titleRes = R.string.system_ui_status_bar_chips_hide_screen_record_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_screen_record_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("录屏", "屏幕录制", "实况通知", "胶囊", "ScreenRecord")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_share_to_app",
            titleRes = R.string.system_ui_status_bar_chips_hide_share_to_app_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_share_to_app_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("应用共享", "共享", "实况通知", "胶囊", "ShareToApp")
        ),
        systemUiStatusBar.item(
            id = "status_bar_chips_hide_cast_to_other_device",
            titleRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_title,
            summaryRes = R.string.system_ui_status_bar_chips_hide_cast_to_other_device_summary,
            parentTitleRes = R.string.system_ui_status_bar_chips_filter_title,
            parentKey = "status_bar_chips_filter",
            keywords = listOf("投屏", "实况通知", "胶囊", "Cast")
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_size",
            titleRes = R.string.system_ui_status_bar_network_size_title,
            summaryRes = R.string.system_ui_status_bar_network_size_summary
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_size_double_layer",
            titleRes = R.string.system_ui_status_bar_network_size_double_layer,
            summaryRes = R.string.system_ui_status_bar_network_size_double_layer_summary
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_refresh",
            titleRes = R.string.system_ui_status_bar_network_refresh_title,
            summaryRes = R.string.system_ui_status_bar_network_refresh_summary
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_refresh_interval",
            titleRes = R.string.system_ui_status_bar_network_refresh_interval_title,
            parentTitleRes = R.string.system_ui_status_bar_network_refresh_title,
            parentKey = "status_bar_network_refresh"
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_hide_slow",
            titleRes = R.string.system_ui_status_bar_network_hide_slow_title,
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_hide_threshold",
            titleRes = R.string.system_ui_status_bar_network_hide_threshold_title,
            parentTitleRes = R.string.system_ui_status_bar_network_hide_slow_title,
            parentKey = "status_bar_network_hide_slow"
        ),
        systemUiStatusBar.item(
            id = "status_bar_network_hide_both",
            titleRes = R.string.system_ui_status_bar_network_hide_both_title,
            summaryRes = R.string.system_ui_status_bar_network_hide_both_summary,
            parentTitleRes = R.string.system_ui_status_bar_network_hide_slow_title,
            parentKey = "status_bar_network_hide_slow"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_indicator",
            titleRes = R.string.system_ui_status_bar_battery_indicator_title
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_style",
            titleRes = R.string.system_ui_status_bar_battery_style_label,
            summaryRes = R.string.system_ui_status_bar_battery_style_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator",
            keywords = listOf("立式电池", "圆环", "饼图", "经典分段", "分段", "Vertical", "Ring", "Pie", "Segmented")
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_segmented_classic_color",
            titleRes = R.string.system_ui_status_bar_battery_segmented_classic_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_segmented_classic_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_style_label,
            parentKey = "status_bar_battery_style"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_segmented_charging_style",
            titleRes = R.string.system_ui_status_bar_battery_segmented_charging_style_label,
            summaryRes = R.string.system_ui_status_bar_battery_segmented_charging_style_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_style_label,
            parentKey = "status_bar_battery_style"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_external",
            titleRes = R.string.system_ui_status_bar_syatus_battery_external_title,
            summaryRes = R.string.system_ui_status_bar_syatus_battery_external_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_percent_bold",
            titleRes = R.string.system_ui_status_bar_battery_percent_bold_title,
            summaryRes = R.string.system_ui_status_bar_battery_percent_bold_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_charging_color",
            titleRes = R.string.system_ui_status_bar_battery_charging_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_charging_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_normal_charging_color_value",
            titleRes = R.string.system_ui_status_bar_battery_normal_charging_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_charging_color_title,
            parentKey = "status_bar_battery_charging_color"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_fast_charging_color_value",
            titleRes = R.string.system_ui_status_bar_battery_fast_charging_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_charging_color_title,
            parentKey = "status_bar_battery_charging_color"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_performance_color",
            titleRes = R.string.system_ui_status_bar_battery_performance_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_performance_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_performance_color_value",
            titleRes = R.string.system_ui_status_bar_battery_performance_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_performance_color_title,
            parentKey = "status_bar_battery_performance_color"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_low_color",
            titleRes = R.string.system_ui_status_bar_battery_low_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_low_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_low_color_value",
            titleRes = R.string.system_ui_status_bar_battery_low_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_low_color_title,
            parentKey = "status_bar_battery_low_color"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_power_save_color",
            titleRes = R.string.system_ui_status_bar_battery_power_save_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_power_save_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_power_save_color_value",
            titleRes = R.string.system_ui_status_bar_battery_power_save_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_power_save_color_title,
            parentKey = "status_bar_battery_power_save_color"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_health_frame_color",
            titleRes = R.string.system_ui_status_bar_battery_health_frame_color_title,
            summaryRes = R.string.system_ui_status_bar_battery_health_frame_color_summary,
            parentTitleRes = R.string.system_ui_status_bar_battery_indicator_title,
            parentKey = "status_bar_battery_indicator"
        ),
        systemUiStatusBar.item(
            id = "status_bar_battery_health_frame_color_value",
            titleRes = R.string.system_ui_status_bar_battery_health_frame_color_label,
            parentTitleRes = R.string.system_ui_status_bar_battery_health_frame_color_title,
            parentKey = "status_bar_battery_health_frame_color"
        ),

        systemUiLockScreen.item(
            id = "lock_screen_yi_yan",
            titleRes = R.string.system_ui_lock_screen_yi_yan_switch_title
        ),
        systemUiLockScreen.item(
            id = "lock_screen_owner_info_source",
            titleRes = R.string.system_ui_lock_screen_owner_info_source_title,
            parentTitleRes = R.string.system_ui_lock_screen_yi_yan_switch_title,
            parentKey = "lock_screen_yi_yan"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_owner_info_import",
            titleRes = R.string.system_ui_lock_screen_owner_info_import_title,
            summaryRes = R.string.system_ui_lock_screen_owner_info_import_summary,
            parentTitleRes = R.string.system_ui_lock_screen_yi_yan_switch_title,
            parentKey = "lock_screen_yi_yan"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_override_device_owner",
            titleRes = R.string.system_ui_lock_screen_override_device_owner_title,
            summaryRes = R.string.system_ui_lock_screen_override_device_owner_summary,
            parentTitleRes = R.string.system_ui_lock_screen_yi_yan_switch_title,
            parentKey = "lock_screen_yi_yan"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_clock_color",
            titleRes = R.string.system_ui_lock_screen_clock_color_title
        ),
        systemUiLockScreen.item(
            id = "lock_screen_aod_native",
            titleRes = R.string.system_ui_lock_screen_aod_native_enable_title,
        ),
        systemUiLockScreen.item(
            id = "lock_screen_aod_lenovo",
            titleRes = R.string.system_ui_lock_screen_aod_lenovo_enable_title,
        ),
        systemUiLockScreen.item(
            id = "lock_screen_aod_lenovo_activity",
            titleRes = R.string.system_ui_lock_screen_aod_lenovo_activity_title,
            summaryRes = R.string.system_ui_lock_screen_aod_lenovo_activity_summary,
            parentTitleRes = R.string.system_ui_lock_screen_aod_lenovo_enable_title,
            parentKey = "lock_screen_aod_lenovo"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_charge_watts",
            titleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            summaryRes = R.string.system_ui_lock_screen_charge_watts_summary
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_show_power",
            titleRes = R.string.system_ui_lock_screen_realwatts_show_power,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_show_voltage",
            titleRes = R.string.system_ui_lock_screen_realwatts_show_voltage,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_show_current",
            titleRes = R.string.system_ui_lock_screen_realwatts_show_current,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_show_temperature",
            titleRes = R.string.system_ui_lock_screen_realwatts_show_temperature,
            summaryRes = R.string.system_ui_lock_screen_realwatts_show_temperature_summary,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_show_indicator",
            titleRes = R.string.system_ui_lock_screen_realwatts_show_indicator,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),
        systemUiLockScreen.item(
            id = "lock_screen_realwatts_custom_format",
            titleRes = R.string.system_ui_lock_screen_realwatts_custom_format_enabled,
            parentTitleRes = R.string.system_ui_lock_screen_charge_watts_enable_title,
            parentKey = "lock_screen_charge_watts"
        ),

        systemUiControlCenter.item(
            id = "control_center_notification_blur",
            titleRes = R.string.system_ui_control_center_notification_center_blur_title,
        ),
        systemUiControlCenter.item(
            id = "control_center_notification_blur_strength",
            titleRes = R.string.system_ui_control_center_notification_center_blur_strength_title,
            parentTitleRes = R.string.system_ui_control_center_notification_center_blur_title,
            parentKey = "control_center_notification_blur"
        ),
        systemUiControlCenter.item(
            id = "control_center_hub_tiles",
            titleRes = R.string.system_ui_control_center_tiles,
            summaryRes = R.string.system_ui_control_center_tiles_entry_summary
        ),
        systemUiControlCenter.item(
            id = "control_center_hub_portrait",
            titleRes = R.string.system_ui_control_center_portrait_page_title,
            summaryRes = R.string.system_ui_control_center_portrait_entry_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_radius",
            titleRes = R.string.system_ui_control_center_custom_head_up_radius_title,
            summaryRes = R.string.system_ui_control_center_custom_control_center_tile_radius_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_head_up_corner_radius",
            titleRes = R.string.system_ui_control_center_head_up_corner_radius,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_radius_title,
            parentKey = "control_center_custom_head_up_radius"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_normal_tile_radius",
            titleRes = R.string.system_ui_control_center_custom_normal_tile_radius_title,
            summaryRes = R.string.system_ui_control_center_custom_control_center_tile_radius_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_normal_tile_corner_radius",
            titleRes = R.string.system_ui_control_center_normal_tile_corner_radius,
            parentTitleRes = R.string.system_ui_control_center_custom_normal_tile_radius_title,
            parentKey = "control_center_custom_normal_tile_radius"
        ),
        systemUiControlCenter.item(
            id = "control_center_brightness_slider_percentage",
            titleRes = R.string.system_ui_control_center_show_brightness_slider_percentage
        ),
        systemUiControlCenter.item(
            id = "control_center_volume_slider_percentage",
            titleRes = R.string.system_ui_control_center_show_volume_slider_percentage
        ),
        systemUiControlCenter.item(
            id = "volume_slider_fidelity",
            titleRes = R.string.system_ui_volume_slider_fidelity_title,
            summaryRes = R.string.system_ui_volume_slider_fidelity_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_long_press",
            titleRes = R.string.system_ui_control_center_long_press_title
        ),
        systemUiControlCenter.item(
            id = "volume_detail_panel",
            titleRes = R.string.system_ui_volume_detail_panel_title
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_hide_detail_indicator",
            titleRes = R.string.system_ui_control_center_hide_detail_indicator_title
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_tiles",
            titleRes = R.string.system_ui_control_center_custom_head_up_tiles_title,
            summaryRes = R.string.system_ui_control_center_custom_head_up_tiles_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_head_up_tile_slot_1",
            titleRes = R.string.system_ui_control_center_head_up_tile_slot_1_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_tiles_title,
            parentKey = "control_center_custom_head_up_tiles"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_head_up_tile_slot_2",
            titleRes = R.string.system_ui_control_center_head_up_tile_slot_2_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_tiles_title,
            parentKey = "control_center_custom_head_up_tiles"
        ),
        systemUiControlCenter.item(
            id = "control_center_customize_slider_style",
            titleRes = R.string.system_ui_control_center_customize_slider_style_title,
        ),
        systemUiControlCenter.item(
            id = "control_center_slider_style_direction",
            titleRes = R.string.system_ui_control_center_slider_style_direction_title,
            parentTitleRes = R.string.system_ui_control_center_customize_slider_style_title,
            parentKey = "control_center_customize_slider_style"
        ),
        systemUiControlCenter.item(
            id = "control_center_swap_sliders",
            titleRes = R.string.system_ui_control_center_swap_sliders_title,
            summaryRes = R.string.system_ui_control_center_swap_sliders_summary
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_slider_radius",
            titleRes = R.string.system_ui_control_center_custom_slider_radius_title,
            summaryRes = R.string.system_ui_control_center_custom_control_center_tile_radius_summary
        ),
        systemUiControlCenter.item(
            id = "control_center_slider_corner_radius",
            titleRes = R.string.system_ui_control_center_slider_corner_radius_title,
            parentTitleRes = R.string.system_ui_control_center_custom_slider_radius_title,
            parentKey = "control_center_custom_slider_radius"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_qs_color_general",
            titleRes = R.string.system_ui_control_center_custom_qs_color_general_switch
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_qs_color",
            titleRes = R.string.system_ui_control_center_custom_qs_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_qs_color_general_switch,
            parentKey = "control_center_custom_qs_color_general"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_qs_active_color",
            titleRes = R.string.system_ui_control_center_custom_qs_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_qs_color_title,
            parentKey = "control_center_custom_qs_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_label_color",
            titleRes = R.string.system_ui_control_center_custom_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_qs_color_general_switch,
            parentKey = "control_center_custom_qs_color_general"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_label_color_title,
            parentKey = "control_center_custom_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_second_label_color",
            titleRes = R.string.system_ui_control_center_custom_second_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_qs_color_general_switch,
            parentKey = "control_center_custom_qs_color_general"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_second_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_second_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_second_label_color_title,
            parentKey = "control_center_custom_second_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_color_title,
            summaryRes = R.string.system_ui_control_center_custom_head_up_1_color_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_bg_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_bg_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_color_title,
            parentKey = "control_center_custom_head_up_1_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_bg_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_bg_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_bg_color_title,
            parentKey = "control_center_custom_head_up_1_bg_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_label_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_color_title,
            parentKey = "control_center_custom_head_up_1_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_label_color_title,
            parentKey = "control_center_custom_head_up_1_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_second_label_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_second_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_color_title,
            parentKey = "control_center_custom_head_up_1_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_1_second_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_1_second_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_1_second_label_color_title,
            parentKey = "control_center_custom_head_up_1_second_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_color_title,
            summaryRes = R.string.system_ui_control_center_custom_head_up_2_color_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_bg_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_bg_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_color_title,
            parentKey = "control_center_custom_head_up_2_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_bg_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_bg_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_bg_color_title,
            parentKey = "control_center_custom_head_up_2_bg_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_label_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_color_title,
            parentKey = "control_center_custom_head_up_2_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_label_color_title,
            parentKey = "control_center_custom_head_up_2_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_second_label_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_second_label_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_color_title,
            parentKey = "control_center_custom_head_up_2_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_custom_head_up_2_second_label_active_color",
            titleRes = R.string.system_ui_control_center_custom_head_up_2_second_label_active_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_head_up_2_second_label_color_title,
            parentKey = "control_center_custom_head_up_2_second_label_color"
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_no_tile_labels",
            titleRes = R.string.system_ui_control_center_no_tile_labels_title
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_media_output_dialog_center",
            titleRes = R.string.system_ui_media_output_dialog_center_title,
            summaryRes = R.string.system_ui_media_output_dialog_center_summary
        ),
        systemUiControlCenterTiles.item(
            id = "control_center_media_output_dialog_color",
            titleRes = R.string.system_ui_media_output_dialog_color_title,
            summaryRes = R.string.system_ui_media_output_dialog_color_summary
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_date_setting",
            titleRes = R.string.system_ui_control_center_custom_date_setting_title,
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_clock_text_size",
            titleRes = R.string.system_ui_control_center_custom_clock_text_size_title,
            parentTitleRes = R.string.system_ui_control_center_custom_date_setting_title,
            parentKey = "control_center_custom_date_setting"
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_clock_letter_spacing",
            titleRes = R.string.system_ui_control_center_custom_clock_letter_spacing_title,
            parentTitleRes = R.string.system_ui_control_center_custom_date_setting_title,
            parentKey = "control_center_custom_date_setting"
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_clock_text_color",
            titleRes = R.string.system_ui_control_center_custom_clock_text_color_title,
            parentTitleRes = R.string.system_ui_control_center_custom_date_setting_title,
            parentKey = "control_center_custom_date_setting"
        ),
        systemUiControlCenter.item(
            id = "control_center_custom_clock_text_bold",
            titleRes = R.string.system_ui_control_center_custom_clock_text_bold_title,
            parentTitleRes = R.string.system_ui_control_center_custom_date_setting_title,
            parentKey = "control_center_custom_date_setting"
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_expand_qs_panel_portrait",
            titleRes = R.string.system_ui_control_center_expand_qs_panel_portrait_title,
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_panel_width_percent",
            titleRes = R.string.system_ui_control_center_panel_width_percent_title,
            parentTitleRes = R.string.system_ui_control_center_expand_qs_panel_portrait_title,
            parentKey = "control_center_expand_qs_panel_portrait"
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_tile_columns",
            titleRes = R.string.system_ui_control_center_tile_columns_title,
            parentTitleRes = R.string.system_ui_control_center_expand_qs_panel_portrait_title,
            parentKey = "control_center_expand_qs_panel_portrait"
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_portrait_split_shade",
            titleRes = R.string.system_ui_control_center_portrait_split_shade_title,
            summaryRes = R.string.system_ui_control_center_portrait_split_shade_summary,
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_portrait_split_shade_custom_columns",
            titleRes = R.string.system_ui_control_center_portrait_split_shade_custom_columns_title,
            summaryRes = R.string.system_ui_control_center_portrait_split_shade_custom_columns_summary,
            parentTitleRes = R.string.system_ui_control_center_portrait_split_shade_title,
            parentKey = "control_center_portrait_split_shade"
        ),
        systemUiControlCenterPortrait.item(
            id = "control_center_portrait_split_shade_tile_columns",
            titleRes = R.string.system_ui_control_center_portrait_split_shade_tile_columns_title,
            parentTitleRes = R.string.system_ui_control_center_portrait_split_shade_custom_columns_title,
            parentKey = "control_center_portrait_split_shade_custom_columns"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_no_charging_animation",
            titleRes = R.string.system_ui_animation_no_charging_animation_enable_title,
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_charge_animation_fix",
            titleRes = R.string.system_ui_animation_charge_animation_fix,
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_custom_charge_animation",
            titleRes = R.string.system_ui_animation_custom_charge_animation_title
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_custom_charge_animation_portrait",
            titleRes = R.string.system_ui_animation_custom_charge_animation_portrait_action_title,
            parentTitleRes = R.string.system_ui_animation_custom_charge_animation_title,
            parentKey = "animation_custom_charge_animation"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_custom_charge_animation_land",
            titleRes = R.string.system_ui_animation_custom_charge_animation_land_action_title,
            parentTitleRes = R.string.system_ui_animation_custom_charge_animation_title,
            parentKey = "animation_custom_charge_animation"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_charge_anim_duration",
            titleRes = R.string.system_ui_animation_charge_anim_duration_title,
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_charge_anim_duration_slider",
            titleRes = R.string.system_ui_animation_charge_anim_duration_slider_title,
            parentTitleRes = R.string.system_ui_animation_charge_anim_duration_title,
            parentKey = "animation_charge_anim_duration"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_desktop_live_wallpaper",
            titleRes = R.string.system_ui_animation_desktop_live_wallpaper_title
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_desktop_live_wallpaper_scale_mode",
            titleRes = R.string.system_ui_animation_desktop_live_wallpaper_scale_mode_title,
            parentTitleRes = R.string.system_ui_animation_desktop_live_wallpaper_title,
            parentKey = "animation_desktop_live_wallpaper"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_desktop_live_wallpaper_portrait",
            titleRes = R.string.system_ui_animation_desktop_live_wallpaper_select_portrait,
            parentTitleRes = R.string.system_ui_animation_desktop_live_wallpaper_title,
            parentKey = "animation_desktop_live_wallpaper"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_desktop_live_wallpaper_land",
            titleRes = R.string.system_ui_animation_desktop_live_wallpaper_select_land,
            parentTitleRes = R.string.system_ui_animation_desktop_live_wallpaper_title,
            parentKey = "animation_desktop_live_wallpaper"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_shade_wallpaper_zoom",
            titleRes = R.string.system_ui_animation_shade_wallpaper_zoom_title,
            summaryRes = R.string.system_ui_animation_shade_wallpaper_zoom_summary
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_shade_wallpaper_zoom_mode",
            titleRes = R.string.common_wallpaper_zoom_mode_title,
            parentTitleRes = R.string.system_ui_animation_shade_wallpaper_zoom_title,
            parentKey = "animation_shade_wallpaper_zoom"
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_window_corner_radius",
            titleRes = R.string.system_ui_animation_window_corner_radius_title,
            summaryRes = R.string.system_ui_animation_window_corner_radius_summary
        ),
        systemUiAnimationWallpaper.item(
            id = "animation_window_corner_radius_slider",
            titleRes = R.string.system_ui_animation_window_corner_radius_slider_title,
            parentTitleRes = R.string.system_ui_animation_window_corner_radius_title,
            parentKey = "animation_window_corner_radius"
        ),

        systemUiMisc.item(
            id = "system_ui_misc_disable_guest_user",
            titleRes = R.string.system_ui_misc_disable_guest_user_enable_title,
            summaryRes = R.string.system_ui_misc_disable_guest_user_enable_summary
        ),
        systemUiMisc.item(
            id = "system_ui_misc_bypass_face_auth_timeout",
            titleRes = R.string.system_ui_misc_bypass_face_auth_timeout_title,
            summaryRes = R.string.system_ui_misc_bypass_face_auth_timeout_summary
        ),
        systemUiMisc.item(
            id = "system_ui_misc_aosp_scroll_capture",
            titleRes = R.string.system_ui_misc_aosp_scroll_capture_title,
            summaryRes = R.string.system_ui_misc_aosp_scroll_capture_summary
        ),
        systemUiMisc.item(
            id = "system_ui_misc_shade_rebound_fix",
            titleRes = R.string.system_ui_misc_shade_rebound_fix_title,
            summaryRes = R.string.system_ui_misc_shade_rebound_fix_summary
        ),
        systemUiMisc.item(
            id = "system_ui_misc_screenshot_remove_min_crop_size",
            titleRes = R.string.system_ui_misc_screenshot_remove_min_crop_size_title,
            keywords = listOf("截图", "截屏", "裁切", "裁剪", "最小", "尺寸", "screenshot", "crop", "min", "size")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_aosp_screen_record",
            titleRes = R.string.system_ui_misc_aosp_screen_record_title,
            keywords = listOf("录屏", "屏幕录制", "AOSP", "screen", "record", "recording")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_zui_screen_record_live_chip",
            titleRes = R.string.system_ui_misc_zui_screen_record_live_chip_title,
            keywords = listOf("录屏", "屏幕录制", "实况", "实况通知", "胶囊", "ZUXOS", "ZUI", "screen", "record", "recording", "live", "chip")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_zui_screen_record_enhance",
            titleRes = R.string.system_ui_misc_zui_screen_record_enhance_title,
            summaryRes = R.string.system_ui_misc_zui_screen_record_enhance_summary,
            keywords = listOf("录屏", "屏幕录制", "分辨率", "屏幕分辨率", "原生", "帧率", "码率", "FPS", "Mbps", "ZUXOS", "screen", "record", "resolution", "fps", "bitrate")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_aosp_power_menu",
            titleRes = R.string.system_ui_misc_aosp_power_menu_title,
            keywords = listOf("关机", "重启", "电源", "菜单", "原生", "Material", "AOSP", "power", "menu", "shutdown", "reboot")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_aosp_power_menu_complete_actions",
            titleRes = R.string.system_ui_misc_aosp_power_menu_complete_actions_title,
            summaryRes = R.string.system_ui_misc_aosp_power_menu_complete_actions_summary,
            parentTitleRes = R.string.system_ui_misc_aosp_power_menu_title,
            parentKey = "system_ui_misc_aosp_power_menu",
            keywords = listOf("关机", "电源", "菜单", "紧急通话", "紧急呼叫", "锁定", "锁定设备", "emergency", "lockdown", "power", "menu")
        ),
        systemUiMisc.item(
            id = "system_ui_misc_zui_phone_power_menu",
            titleRes = R.string.system_ui_misc_zui_phone_power_menu_title,
            keywords = listOf("关机", "重启", "电源", "界面", "菜单", "滑动", "手机", "ZUI", "power", "menu", "shutdown", "reboot", "swipe")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_fullscreen_threshold",
            titleRes = R.string.system_ui_misc_freeform_fullscreen_threshold_title,
            summaryRes = R.string.system_ui_misc_freeform_fullscreen_threshold_summary
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_bottom_edge_resize",
            titleRes = R.string.system_ui_misc_freeform_bottom_edge_resize_title,
            summaryRes = R.string.system_ui_misc_freeform_bottom_edge_resize_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_fullscreen_threshold_title,
            parentKey = "system_ui_misc_freeform_fullscreen_threshold"
        ),
        freeformHub.item(
            id = "system_ui_misc_corner_handle_auto_hide",
            titleRes = R.string.system_ui_misc_corner_handle_auto_hide_title,
            summaryRes = R.string.system_ui_misc_corner_handle_auto_hide_summary
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_no_forehead",
            titleRes = R.string.system_ui_misc_freeform_no_forehead_title,
            summaryRes = R.string.system_ui_misc_freeform_no_forehead_summary
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_forehead_color_sample",
            titleRes = R.string.system_ui_misc_freeform_forehead_color_sample_title,
            summaryRes = R.string.system_ui_misc_freeform_forehead_color_sample_summary,
            keywords = listOf("小窗", "额头", "顶栏", "取色", "采样", "背景色", "freeform", "forehead", "color", "sample")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_summary,
            keywords = listOf("非线性动画", "物理动画", "弹簧", "贴边", "气泡", "nonlinear", "spring", "animation", "bubble")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_open",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_open_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_open_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("打开", "开启", "小窗", "非线性动画", "弹簧", "open", "launch", "spring", "freeform", "animation")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_close",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_close_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_close_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("关闭", "消失", "退出", "小窗", "非线性动画", "close", "vanish", "dismiss", "freeform", "animation")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_bounds_change",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_bounds_change_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_bounds_change_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("大小", "尺寸", "位置", "缩放", "变化", "小窗", "bounds", "resize", "change", "scale", "animation")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_edge_snap_back",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_snap_back_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_snap_back_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("回弹", "贴边", "边缘", "阈值", "气泡", "snap back", "bounce", "edge", "bubble", "freeform")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_edge_dock",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_dock_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_dock_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("贴边", "收起", "停靠", "气泡", "形变", "edge dock", "dock", "minimize", "bubble", "morph")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_nonlinear_anim_bubble_restore",
            titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_bubble_restore_title,
            summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_bubble_restore_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
            parentKey = "system_ui_misc_freeform_nonlinear_anim",
            keywords = listOf("气泡", "恢复", "展开", "还原", "弹簧", "bubble restore", "expand", "bubble", "spring", "morph")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_handle_menu_anim",
            titleRes = R.string.system_ui_misc_freeform_handle_menu_anim_title,
            keywords = listOf("控制胶囊", "胶囊", "非线性动画", "控制器", "小窗菜单", "handle menu", "control pill", "nonlinear", "animation")
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_fullscreen_width",
            titleRes = R.string.system_ui_misc_freeform_fullscreen_width_title,
            summaryRes = R.string.system_ui_misc_freeform_fullscreen_width_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_fullscreen_threshold_title,
            parentKey = "system_ui_misc_freeform_fullscreen_threshold"
        ),
        freeformHub.item(
            id = "system_ui_misc_freeform_fullscreen_height",
            titleRes = R.string.system_ui_misc_freeform_fullscreen_height_title,
            summaryRes = R.string.system_ui_misc_freeform_fullscreen_height_summary,
            parentTitleRes = R.string.system_ui_misc_freeform_fullscreen_threshold_title,
            parentKey = "system_ui_misc_freeform_fullscreen_threshold"
        ),

        framework.item(
            id = "framework_force_immersive_mode",
            titleRes = R.string.system_framework_force_immersive_mode_title,
            summaryRes = R.string.system_framework_force_immersive_mode_summary
        ),
        framework.item(
            id = "framework_keep_rotation",
            titleRes = R.string.system_framework_keep_rotation_enable_title,
            summaryRes = R.string.system_framework_keep_rotation_enable_summary
        ),
        framework.item(
            id = "framework_work_mode_portrait",
            titleRes = R.string.system_framework_work_mode_portrait_title,
            summaryRes = R.string.system_framework_work_mode_portrait_summary
        ),
        framework.item(
            id = "framework_disable_hbm_thermal_limit",
            titleRes = R.string.system_framework_disable_hbm_thermal_limit_title
        ),
        framework.item(
            id = "framework_force_on_off_animation",
            titleRes = R.string.system_framework_force_on_off_animation,
            summaryRes = R.string.system_framework_force_on_off_animation_summary
        ),
        framework.item(
            id = "framework_screen_on_off_animation_duration",
            titleRes = R.string.system_framework_screen_on_off_animation_duration,
            parentTitleRes = R.string.system_framework_force_on_off_animation,
            parentKey = "framework_force_on_off_animation"
        ),
        framework.item(
            id = "framework_disable_zui_applist",
            titleRes = R.string.system_framework_disable_zui_applist_enable_title,
            summaryRes = R.string.system_framework_disable_zui_applist_enable_summary
        ),
        framework.item(
            id = "framework_allow_relative_app_launch",
            titleRes = R.string.system_framework_allow_relative_app_launch_title
        ),
        framework.item(
            id = "framework_allow_untrusted_touch",
            titleRes = R.string.system_framework_allow_untrusted_touch
        ),
        framework.item(
            id = "framework_allow_all_restricted_settings",
            titleRes = R.string.system_framework_allow_all_restricted_settings_title,
            summaryRes = R.string.system_framework_allow_all_restricted_settings_summary
        ),
        framework.item(
            id = "framework_disable_volume_warn",
            titleRes = R.string.system_framework_disable_volume_warn_title
        ),
        framework.item(
            id = "framework_disable_alert_window_notification",
            titleRes = R.string.system_framework_disable_alert_window_notification_title
        ),
        framework.item(
            id = "framework_volume_key_nonlinear",
            titleRes = R.string.system_framework_volume_key_nonlinear_title,
            summaryRes = R.string.system_framework_volume_key_nonlinear_summary
        ),
        framework.item(
            id = "framework_fine_volume_steps",
            titleRes = R.string.system_framework_fine_volume_steps_title,
            summaryRes = R.string.system_framework_fine_volume_steps_summary
        ),
        framework.item(
            id = "framework_pen_haptic_redirect",
            titleRes = R.string.system_framework_pen_haptic_redirect_title,
            summaryRes = R.string.system_framework_pen_haptic_redirect_summary
        ),
        framework.item(
            id = "framework_pen_haptic_redirect_rules",
            titleRes = R.string.system_framework_pen_haptic_rules_title,
            summaryRes = R.string.system_framework_pen_haptic_rules_summary,
            parentTitleRes = R.string.system_framework_pen_haptic_redirect_title,
            parentKey = "framework_pen_haptic_redirect"
        ),
        framework.item(
            id = "framework_pkgmgr_allow_downgrade",
            titleRes = R.string.system_framework_pkgmgr_allow_downgrade_title,
            summaryRes = R.string.system_framework_pkgmgr_allow_downgrade_summary
        ),
        framework.item(
            id = "framework_pkgmgr_bypass_verification",
            titleRes = R.string.system_framework_pkgmgr_bypass_verification_title,
            summaryRes = R.string.system_framework_pkgmgr_bypass_verification_summary
        ),
        framework.item(
            id = "framework_pkgmgr_disable_verification_agent",
            titleRes = R.string.system_framework_pkgmgr_disable_verification_agent_title,
            summaryRes = R.string.system_framework_pkgmgr_disable_verification_agent_summary
        ),
        framework.item(
            id = "framework_pkgmgr_bypass_digest",
            titleRes = R.string.system_framework_pkgmgr_bypass_digest_title,
            summaryRes = R.string.system_framework_pkgmgr_bypass_digest_summary
        ),
        framework.item(
            id = "framework_pkgmgr_use_previous_signatures",
            titleRes = R.string.system_framework_pkgmgr_use_previous_signatures_title,
            summaryRes = R.string.system_framework_pkgmgr_use_previous_signatures_summary,
            parentTitleRes = R.string.system_framework_pkgmgr_bypass_digest_title,
            parentKey = "framework_pkgmgr_bypass_digest"
        ),
        framework.item(
            id = "framework_pkgmgr_bypass_exact_sig_match",
            titleRes = R.string.system_framework_pkgmgr_bypass_exact_sig_match_title,
            summaryRes = R.string.system_framework_pkgmgr_bypass_exact_sig_match_summary
        ),
        framework.item(
            id = "framework_pkgmgr_bypass_shared_user",
            titleRes = R.string.system_framework_pkgmgr_bypass_shared_user_title,
            summaryRes = R.string.system_framework_pkgmgr_bypass_shared_user_summary
        ),
        framework.item(
            id = "framework_pkgmgr_allow_hidden_apis",
            titleRes = R.string.system_framework_pkgmgr_allow_hidden_apis_title,
            summaryRes = R.string.system_framework_pkgmgr_allow_hidden_apis_summary
        ),
        framework.item(
            id = "framework_pkgmgr_bypass_arsc",
            titleRes = R.string.system_framework_pkgmgr_bypass_arsc_title,
            summaryRes = R.string.system_framework_pkgmgr_bypass_arsc_summary
        ),
        freeformHub.item(
            id = "framework_force_relative_app_freeform",
            titleRes = R.string.system_framework_force_relative_app_freeform_title
        ),
        framework.item(
            id = "framework_disable_flag_secure",
            titleRes = R.string.system_framework_disable_flag_secure_title,
            summaryRes = R.string.system_framework_disable_flag_secure_summary
        ),
        framework.item(
            id = "framework_bypass_weak_biometric_timeout",
            titleRes = R.string.system_framework_bypass_weak_biometric_timeout_title,
            summaryRes = R.string.system_framework_bypass_weak_biometric_timeout_summary
        ),
        framework.item(
            id = "framework_clipboard_access_toast",
            titleRes = R.string.system_framework_clipboard_toast_suppress_title,
            summaryRes = R.string.system_framework_clipboard_toast_suppress_summary
        ),
        framework.item(
            id = "framework_clipboard_access_toast_apps",
            titleRes = R.string.system_framework_clipboard_toast_apps_picker_title,
            parentTitleRes = R.string.system_framework_clipboard_toast_suppress_title,
            parentKey = "framework_clipboard_access_toast"
        ),
        framework.item(
            id = "framework_ai_input_expand",
            titleRes = R.string.system_framework_ai_input_expand_title,
            summaryRes = R.string.system_framework_ai_input_expand_summary
        ),
        framework.item(
            id = "framework_half_width_punct",
            titleRes = R.string.system_framework_half_width_punct_title,
            summaryRes = R.string.system_framework_half_width_punct_summary
        ),
        framework.item(
            id = "framework_half_width_punct_signs",
            titleRes = R.string.system_framework_half_width_punct_hint,
            summaryRes = R.string.system_framework_half_width_punct_supporting,
            parentTitleRes = R.string.system_framework_half_width_punct_title,
            parentKey = "framework_half_width_punct",
            parentMode = SearchParentMode.REQUIRE_ON
        ),

        freeformHub.item(
            id = "settings_detail_remove_blacklist",
            titleRes = R.string.settings_embedding_setting_remove_blacklist,
            summaryRes = R.string.settings_embedding_setting_remove_blacklist_summary
        ),
        freeformHub.item(
            id = "settings_detail_role_module",
            titleRes = R.string.settings_role_module_title,
            summaryRes = R.string.settings_role_module_summary
        ),
        freeformHub.item(
            id = "settings_detail_custom_landscape_view",
            titleRes = R.string.settings_custom_landscape_view,
            summaryRes = R.string.settings_custom_landscape_view_summary
        ),
        freeformHub.item(
            id = "settings_detail_custom_landscape_result",
            titleRes = R.string.settings_custom_landscape_result_title,
            summaryRes = R.string.settings_custom_landscape_result_summary
        ),
        freeformHub.item(
            id = "settings_detail_yi_shi_jie_rules",
            titleRes = R.string.settings_yi_shi_jie_rules,
            summaryRes = R.string.settings_yi_shi_jie_rules_summary
        ),
        freeformHub.item(
            id = "settings_detail_zui_force_split",
            titleRes = R.string.settings_zui_force_split_title,
            summaryRes = R.string.settings_zui_force_split_summary
        ),
        freeformHub.item(
            id = "settings_detail_zui_force_freeform",
            titleRes = R.string.settings_zui_force_freeform_title,
            summaryRes = R.string.settings_zui_force_freeform_summary
        ),
        freeformHub.item(
            id = "settings_detail_edge_bubble",
            titleRes = R.string.settings_edge_bubble_title,
            summaryRes = R.string.settings_edge_bubble_summary
        ),
        freeformHub.item(
            id = "settings_detail_edge_bubble_percent",
            titleRes = R.string.settings_edge_bubble_trigger_percent_title,
            summaryRes = R.string.settings_edge_bubble_trigger_percent_summary
        ),
        freeformHub.item(
            id = "settings_detail_zui_force_fixed",
            titleRes = R.string.settings_zui_force_fixed_title,
            summaryRes = R.string.settings_zui_force_fixed_summary
        ),
        freeformHub.item(
            id = "settings_detail_unlock_ov_common_app_list",
            titleRes = R.string.settings_unlock_ov_common_app_list_title,
            summaryRes = R.string.settings_unlock_ov_common_app_list_summary
        ),
        freeformHub.item(
            id = "settings_detail_float_app_mandatory",
            titleRes = R.string.settings_float_app_mandatory,
            summaryRes = R.string.settings_float_app_mandatory_summary
        ),
        freeformHub.item(
            id = "settings_detail_split_screen_mandatory",
            titleRes = R.string.settings_split_screen_mandatory_title,
            summaryRes = R.string.settings_split_screen_mandatory_summary
        ),
        settingsDetail.item(
            id = "settings_detail_font_manager",
            titleRes = R.string.settings_font_manager_title,
            summaryRes = R.string.settings_font_manager_summary,
            keywords = listOf("font", "ttf", "otf", "字体", "导入字体")
        ),
        settingsFontManager.item(
            id = "settings_font_manager_import",
            titleRes = R.string.settings_import_font_title,
            summaryRes = R.string.settings_import_font_summary,
            keywords = listOf("font", "ttf", "otf", "导入")
        ),
        settingsFontManager.item(
            id = "settings_font_manager_restore_default",
            titleRes = R.string.settings_font_manager_restore_default_title,
            summaryRes = R.string.settings_font_manager_restore_default_summary,
            keywords = listOf("default", "restore", "font", "默认字体", "还原")
        ),
        settingsDetail.item(
            id = "settings_detail_about_device_info",
            titleRes = R.string.settings_about_device_info_title,
            summaryRes = R.string.settings_about_device_info_master_summary,
            keywords = listOf("关于本机", "关于平板", "设备信息", "about device", "device info")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_master",
            titleRes = R.string.settings_about_device_info_master,
            summaryRes = R.string.settings_about_device_info_master_summary
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_model",
            titleRes = R.string.settings_about_device_info_model_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("型号和硬件", "设备型号", "model", "hardware")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_cpu",
            titleRes = R.string.settings_about_device_info_cpu_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("处理器", "CPU", "processor")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_ram",
            titleRes = R.string.settings_about_device_info_ram_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("运行内存", "内存", "RAM", "memory")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_rom",
            titleRes = R.string.settings_about_device_info_rom_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("机身存储", "存储", "ROM", "storage")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_software",
            titleRes = R.string.settings_about_device_info_software_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("系统更新", "软件版本", "software", "update")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_android_version",
            titleRes = R.string.settings_about_device_info_android_version_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf("Android 版本", "安卓版本", "系统版本", "android version", "firmware")
        ),
        settingsAboutDeviceInfo.item(
            id = "settings_detail_about_device_info_header",
            titleRes = R.string.settings_about_device_info_header_title,
            parentTitleRes = R.string.settings_about_device_info_master,
            parentKey = "settings_detail_about_device_info_master",
            keywords = listOf(
                "头图",
                "选择图片",
                "自动加框",
                "加框选项",
                "提取设备头图边框",
                "边框",
                "header",
                "auto frame",
                "bezel"
            )
        ),
        settingsDetail.item(
            id = "settings_detail_native_permission_controller",
            titleRes = R.string.settings_native_permission_controller_enable_title,
            summaryRes = R.string.settings_native_permission_controller_enable_summary
        ),
        settingsDetail.item(
            id = "settings_detail_allow_adding_language",
            titleRes = R.string.settings_allow_adding_language
        ),
        settingsDetail.item(
            id = "settings_detail_allow_disable_dolby",
            titleRes = R.string.settings_allow_disable_dolby,
            summaryRes = R.string.settings_allow_disable_dolby_summary
        ),
        settingsDetail.item(
            id = "settings_detail_app_details_completion",
            titleRes = R.string.settings_app_details_completion,
            summaryRes = R.string.settings_app_details_completion_summary
        ),
        settingsDetail.item(
            id = "settings_detail_app_icon_unmask",
            titleRes = R.string.settings_app_icon_unmask_title,
            summaryRes = R.string.settings_app_icon_unmask_summary
        ),

        gameTool.item(
            id = "game_tool_game_audio",
            titleRes = R.string.game_tool_game_audio_title,
            summaryRes = R.string.game_tool_game_audio_summary
        ),
        gameTool.item(
            id = "game_tool_device_model_disguise",
            titleRes = R.string.game_tool_device_model_disguise,
            summaryRes = R.string.game_tool_device_model_disguise_summary
        ),
        gameTool.item(
            id = "game_tool_device_model_disguise_model",
            titleRes = R.string.game_tool_device_model_disguise_model_label,
            summaryRes = R.string.game_tool_device_model_disguise_model_summary,
            parentTitleRes = R.string.game_tool_device_model_disguise,
            parentKey = "game_tool_device_model_disguise"
        ),
        gameTool.item(
            id = "game_tool_fix_cpu_frequency",
            titleRes = R.string.game_tool_f_ix_cpu_frequency,
            summaryRes = R.string.game_tool_f_ix_cpu_frequency_summary
        ),
        gameTool.item(
            id = "game_tool_fix_cpu_frequency_core",
            titleRes = R.string.game_tool_cpu_freq_core_title,
            summaryRes = R.string.game_tool_cpu_freq_core_summary,
            parentTitleRes = R.string.game_tool_f_ix_cpu_frequency,
            parentKey = "game_tool_fix_cpu_frequency"
        ),
        gameTool.item(
            id = "game_tool_fix_cpu_frequency_node",
            titleRes = R.string.game_tool_cpu_freq_node_title,
            summaryRes = R.string.game_tool_cpu_freq_node_summary,
            parentTitleRes = R.string.game_tool_f_ix_cpu_frequency,
            parentKey = "game_tool_fix_cpu_frequency"
        ),
        gameTool.item(
            id = "game_tool_fix_soc_temp",
            titleRes = R.string.game_tool_fix_soc_temp,
            summaryRes = R.string.game_tool_fix_soc_temp_summary
        ),
        gameTool.item(
            id = "game_tool_fix_soc_temp_zone",
            titleRes = R.string.game_tool_soc_temp_zone_title,
            parentTitleRes = R.string.game_tool_fix_soc_temp,
            parentKey = "game_tool_fix_soc_temp"
        ),
        gameTool.item(
            id = "game_tool_auto_open_prevent_touch",
            titleRes = R.string.game_tool_auto_open_prevent_touch_title,
            summaryRes = R.string.game_tool_auto_open_prevent_touch_summary
        ),
        gameTool.item(
            id = "game_tool_whitelist_config",
            titleRes = R.string.game_tool_whitelist_config_title,
            parentTitleRes = R.string.game_tool_auto_open_prevent_touch_title,
            parentKey = "game_tool_auto_open_prevent_touch"
        ),

        ota.item(
            id = "ota_disable_update",
            titleRes = R.string.system_update_ota_disable_title,
            summaryRes = R.string.system_update_ota_disable_summary
        ),
        ota.item(
            id = "ota_disable_auto_install",
            titleRes = R.string.system_update_disable_ota_auto_install_title
        ),
        ota.item(
            id = "ota_block_install_dialog",
            titleRes = R.string.system_update_block_ota_install_dialog_title
        ),
        ota.item(
            id = "ota_hide_update_hint",
            titleRes = R.string.system_update_hide_ota_update_hint
        ),
        ota.item(
            id = "ota_disable_notification_and_red_dot",
            titleRes = R.string.system_update_disable_ota_notification_and_red_dot_title,
            summaryRes = R.string.system_update_disable_ota_notification_and_red_dot_summary
        ),
        ota.item(
            id = "ota_changelog_line_spacing",
            titleRes = R.string.system_update_changelog_line_spacing_title,
            summaryRes = R.string.system_update_changelog_line_spacing_summary
        ),
        ota.item(
            id = "ota_changelog_line_spacing_dp",
            titleRes = R.string.system_update_changelog_line_spacing_dp_title,
            summaryRes = R.string.system_update_changelog_line_spacing_dp_summary,
            parentTitleRes = R.string.system_update_changelog_line_spacing_title,
            parentKey = "ota_changelog_line_spacing"
        ),
        ota.item(
            id = "ota_info_fetch",
            titleRes = R.string.system_update_ota_info_fetch_title
        ),

        tbEngine.item(
            id = "tb_engine_disable_auto_download",
            titleRes = R.string.tb_engine_disable_auto_download_title,
            summaryRes = R.string.tb_engine_disable_auto_download_summary
        ),
        tbEngine.item(
            id = "tb_engine_disable_auto_install",
            titleRes = R.string.tb_engine_disable_auto_install_title,
            summaryRes = R.string.tb_engine_disable_auto_install_summary
        ),
        tbEngine.item(
            id = "tb_engine_disable_app_update",
            titleRes = R.string.tb_engine_disable_app_update_title,
            summaryRes = R.string.tb_engine_disable_app_update_summary
        ),
        tbEngine.item(
            id = "tb_engine_disable_push",
            titleRes = R.string.tb_engine_disable_push_title,
            summaryRes = R.string.tb_engine_disable_push_summary
        ),
        tbEngine.item(
            id = "tb_engine_disable_reporting",
            titleRes = R.string.tb_engine_disable_reporting_title,
            summaryRes = R.string.tb_engine_disable_reporting_summary
        ),
        tbEngine.item(
            id = "tb_engine_sign_local_ota",
            titleRes = R.string.tb_engine_sign_local_ota_title,
            summaryRes = R.string.tb_engine_sign_local_ota_summary
        ),
        tbEngine.item(
            id = "tb_engine_custom_params",
            titleRes = R.string.system_update_custom_params_title
        ),

        deviceService.item(
            id = "device_service_disable_push",
            titleRes = R.string.device_service_disable_push_title,
            summaryRes = R.string.device_service_disable_push_summary
        ),
        deviceService.item(
            id = "device_service_disable_auto_install",
            titleRes = R.string.device_service_disable_auto_install_title,
            summaryRes = R.string.device_service_disable_auto_install_summary
        ),
        deviceService.item(
            id = "device_service_disable_app_list_reporting",
            titleRes = R.string.device_service_disable_app_list_reporting_title,
            summaryRes = R.string.device_service_disable_app_list_reporting_summary
        ),
        deviceService.item(
            id = "device_service_disable_tab_pushout_sdac",
            titleRes = R.string.device_service_disable_tab_pushout_sdac_title,
            summaryRes = R.string.device_service_disable_tab_pushout_sdac_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_skin",
            titleRes = R.string.ui_components_dialog_skin_title,
            summaryRes = R.string.ui_components_dialog_skin_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_hide_divider",
            titleRes = R.string.ui_components_dialog_hide_divider_title,
            summaryRes = R.string.ui_components_dialog_hide_divider_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_follow_system",
            titleRes = R.string.ui_components_dialog_follow_system_title,
            summaryRes = R.string.ui_components_dialog_follow_system_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_radius",
            titleRes = R.string.ui_components_dialog_radius_title,
            summaryRes = R.string.ui_components_dialog_radius_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_positive_color",
            titleRes = R.string.ui_components_dialog_positive_color_label,
            summaryRes = R.string.ui_components_dialog_positive_color_summary
        ),

        uiComponents.item(
            id = "ui_components_dialog_negative_color",
            titleRes = R.string.ui_components_dialog_negative_color_label,
            summaryRes = R.string.ui_components_dialog_negative_color_summary
        ),

        uiComponents.item(
            id = "ui_components_loading_indicator",
            titleRes = R.string.ui_components_loading_indicator_title,
            summaryRes = R.string.ui_components_loading_indicator_summary
        ),

        uiComponents.item(
            id = "ui_components_loading_indicator_style",
            titleRes = R.string.ui_components_loading_indicator_style_label,
            summaryRes = R.string.ui_components_loading_indicator_style_summary,
            parentTitleRes = R.string.ui_components_loading_indicator_title,
            parentKey = "ui_components_loading_indicator"
        ),

        uiComponents.item(
            id = "ui_components_loading_indicator_follow_system",
            titleRes = R.string.ui_components_loading_indicator_follow_system_title,
            summaryRes = R.string.ui_components_loading_indicator_follow_system_summary,
            parentTitleRes = R.string.ui_components_loading_indicator_title,
            parentKey = "ui_components_loading_indicator"
        ),

        uiComponents.item(
            id = "ui_components_loading_indicator_color",
            titleRes = R.string.ui_components_loading_indicator_color_label,
            summaryRes = R.string.ui_components_loading_indicator_color_summary,
            parentTitleRes = R.string.ui_components_loading_indicator_title,
            parentKey = "ui_components_loading_indicator"
        ),

        uiComponents.item(
            id = "ui_components_switch_style",
            titleRes = R.string.ui_components_switch_title,
            summaryRes = R.string.ui_components_switch_summary
        ),

        uiComponents.item(
            id = "ui_components_switch_style_kind",
            titleRes = R.string.ui_components_switch_style_label,
            summaryRes = R.string.ui_components_switch_style_summary,
            parentTitleRes = R.string.ui_components_switch_title,
            parentKey = "ui_components_switch_style"
        ),

        uiComponents.item(
            id = "ui_components_switch_mark",
            titleRes = R.string.ui_components_switch_mark_label,
            summaryRes = R.string.ui_components_switch_mark_summary,
            parentTitleRes = R.string.ui_components_switch_title,
            parentKey = "ui_components_switch_style"
        ),

        uiComponents.item(
            id = "ui_components_switch_follow_system",
            titleRes = R.string.ui_components_switch_follow_system_title,
            summaryRes = R.string.ui_components_switch_follow_system_summary,
            parentTitleRes = R.string.ui_components_switch_title,
            parentKey = "ui_components_switch_style"
        ),

        uiComponents.item(
            id = "ui_components_switch_track_color",
            titleRes = R.string.ui_components_switch_color_label,
            summaryRes = R.string.ui_components_switch_color_summary,
            parentTitleRes = R.string.ui_components_switch_title,
            parentKey = "ui_components_switch_style"
        ),

        uiComponents.item(
            id = "ui_components_scan",
            titleRes = R.string.ui_components_scan_title,
            summaryRes = R.string.ui_components_scan_summary_idle
        ),

        uiComponents.item(
            id = "ui_components_scope_pending",
            titleRes = R.string.ui_components_scope_pending_title,
            summaryRes = R.string.ui_components_scope_pending_summary
        ),

        uiComponents.item(
            id = "ui_components_scan_cancel",
            titleRes = R.string.ui_components_scan_cancel_title,
            summaryRes = R.string.ui_components_scan_cancel_summary
        ),

        packageInstaller.item(
            id = "package_installer_enable_row_style",
            titleRes = R.string.package_installer_enable_row_style_title,
            summaryRes = R.string.package_installer_enable_row_style_summary
        ),
        packageInstaller.item(
            id = "package_installer_v2_dark_color_fix",
            titleRes = R.string.package_installer_v2_dark_color_fix_title,
            summaryRes = R.string.package_installer_v2_dark_color_fix_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_ON
        ),
        packageInstaller.item(
            id = "package_installer_disable_installer_ad",
            titleRes = R.string.package_installer_disable_installer_ad_title,
            summaryRes = R.string.package_installer_disable_installer_ad_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),
        packageInstaller.item(
            id = "package_installer_disable_delete_package",
            titleRes = R.string.package_installer_disable_delete_package_title,
            summaryRes = R.string.package_installer_disable_delete_package_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),
        packageInstaller.item(
            id = "package_installer_lock_delete_checkbox",
            titleRes = R.string.package_installer_lock_delete_checkbox_title,
            summaryRes = R.string.package_installer_lock_delete_checkbox_summary,
            parentTitleRes = R.string.package_installer_disable_delete_package_title,
            parentKey = "package_installer_disable_delete_package",
            parentMode = SearchParentMode.REQUIRE_ON
        ),
        packageInstaller.item(
            id = "package_installer_disable_scan_apk",
            titleRes = R.string.package_installer_disable_scan_apk_title,
            summaryRes = R.string.package_installer_disable_scan_apk_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),
        packageInstaller.item(
            id = "package_installer_only_allow",
            titleRes = R.string.package_installer_only_allow_title,
            summaryRes = R.string.package_installer_only_allow_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),
        packageInstaller.item(
            id = "package_installer_skip_warn_page",
            titleRes = R.string.package_installer_skip_warn_page_title,
            summaryRes = R.string.package_installer_skip_warn_page_summary,
            parentTitleRes = R.string.package_installer_enable_row_style_title,
            parentKey = "package_installer_enable_row_style",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),

        launcherHub.item(
            id = "launcher_hub_grid",
            titleRes = R.string.launcher_grid_title
        ),
        launcherHub.item(
            id = "launcher_hub_icon",
            titleRes = R.string.launcher_icon_title
        ),
        launcherHub.item(
            id = "launcher_hub_big_folder",
            titleRes = R.string.launcher_big_folder_title
        ),
        launcherHub.item(
            id = "launcher_hub_dock",
            titleRes = R.string.launcher_dock_title
        ),
        launcherHub.item(
            id = "launcher_hub_recents",
            titleRes = R.string.launcher_recents_title
        ),
        launcherHub.item(
            id = "launcher_hub_shortcuts",
            titleRes = R.string.launcher_shortcuts_title
        ),
        launcherHub.item(
            id = "launcher_hub_misc",
            titleRes = R.string.launcher_misc_title
        ),

        launcherGrid.item(
            id = "launcher_custom_grid",
            titleRes = R.string.launcher_custom_grid_title,
            summaryRes = R.string.launcher_custom_grid_summary
        ),
        launcherGrid.item(
            id = "launcher_custom_grid_row",
            titleRes = R.string.launcher_input_row_number_here,
            parentTitleRes = R.string.launcher_custom_grid_title,
            parentKey = "launcher_custom_grid"
        ),
        launcherGrid.item(
            id = "launcher_custom_grid_column",
            titleRes = R.string.launcher_input_column_number_here,
            parentTitleRes = R.string.launcher_custom_grid_title,
            parentKey = "launcher_custom_grid"
        ),
        launcherGrid.item(
            id = "launcher_wide_grid",
            titleRes = R.string.launcher_wide_grid_title,
            summaryRes = R.string.launcher_wide_grid_summary
        ),
        launcherGrid.item(
            id = "launcher_wide_grid_square",
            titleRes = R.string.launcher_wide_grid_square_title,
            summaryRes = R.string.launcher_wide_grid_square_summary,
            parentTitleRes = R.string.launcher_wide_grid_title,
            parentKey = "launcher_wide_grid"
        ),
        launcherGrid.item(
            id = "launcher_wide_grid_side_inset",
            titleRes = R.string.launcher_wide_grid_side_inset_title,
            summaryRes = R.string.launcher_wide_grid_side_inset_summary,
            parentTitleRes = R.string.launcher_wide_grid_title,
            parentKey = "launcher_wide_grid"
        ),
        launcherGrid.item(
            id = "launcher_wide_grid_parity_preset",
            titleRes = R.string.launcher_wide_grid_parity_preset_title,
            summaryRes = R.string.launcher_wide_grid_parity_preset_summary,
            parentTitleRes = R.string.launcher_wide_grid_title,
            parentKey = "launcher_wide_grid"
        ),

        launcherIcon.item(
            id = "launcher_no_label_mode",
            titleRes = R.string.launcher_launcher_no_label_mode_title
        ),
        launcherIcon.item(
            id = "launcher_label_text_scale",
            titleRes = R.string.launcher_label_text_scale_title,
            summaryRes = R.string.launcher_label_text_scale_summary
        ),
        launcherIcon.item(
            id = "launcher_label_text_scale_value",
            titleRes = R.string.launcher_label_text_scale_value_title,
            parentTitleRes = R.string.launcher_label_text_scale_title,
            parentKey = "launcher_label_text_scale"
        ),
        launcherIcon.item(
            id = "launcher_drawer_no_label_mode",
            titleRes = R.string.launcher_launcher_drawer_no_label_mode_title
        ),
        launcherIcon.item(
            id = "launcher_drawer_label_text_scale",
            titleRes = R.string.launcher_drawer_label_text_scale_title,
            summaryRes = R.string.launcher_drawer_label_text_scale_summary
        ),
        launcherIcon.item(
            id = "launcher_drawer_label_text_scale_value",
            titleRes = R.string.launcher_drawer_label_text_scale_value_title,
            parentTitleRes = R.string.launcher_drawer_label_text_scale_title,
            parentKey = "launcher_drawer_label_text_scale"
        ),
        launcherIcon.item(
            id = "launcher_hide_blue_point",
            titleRes = R.string.launcher_launcher_hide_blue_point_title
        ),
        launcherIcon.item(
            id = "launcher_icon_scale_override",
            titleRes = R.string.launcher_icon_scale_override_title,
            summaryRes = R.string.launcher_icon_scale_override_summary
        ),
        launcherIcon.item(
            id = "launcher_icon_scale_value",
            titleRes = R.string.launcher_icon_scale_value_title,
            parentTitleRes = R.string.launcher_icon_scale_override_title,
            parentKey = "launcher_icon_scale_override"
        ),
        launcherIcon.item(
            id = "launcher_app_icon_unmask",
            titleRes = R.string.launcher_app_icon_unmask_title,
            summaryRes = R.string.launcher_app_icon_unmask_summary
        ),
        launcherIcon.item(
            id = "launcher_app_icon_unmask_dynamic",
            titleRes = R.string.launcher_app_icon_unmask_dynamic_title,
            summaryRes = R.string.launcher_app_icon_unmask_dynamic_summary,
            parentTitleRes = R.string.launcher_app_icon_unmask_title,
            parentKey = "launcher_app_icon_unmask"
        ),
        launcherIcon.item(
            id = "launcher_icon_pack",
            titleRes = R.string.launcher_icon_pack_title,
            summaryRes = R.string.launcher_icon_pack_summary,
            keywords = listOf("图标包", "icon pack", "ADW", "CandyBar")
        ),
        launcherIcon.item(
            id = "launcher_icon_pack_package",
            titleRes = R.string.launcher_icon_pack_package_title,
            summaryRes = R.string.launcher_icon_pack_package_summary,
            parentTitleRes = R.string.launcher_icon_pack_title,
            parentKey = "launcher_icon_pack"
        ),

        launcherBigFolder.item(
            id = "launcher_big_folder_align",
            titleRes = R.string.launcher_big_folder_align_title,
            summaryRes = R.string.launcher_big_folder_align_summary
        ),
        launcherBigFolder.item(
            id = "launcher_big_folder_square_style",
            titleRes = R.string.launcher_big_folder_square_style_title,
            summaryRes = R.string.launcher_big_folder_square_style_summary,
            parentTitleRes = R.string.launcher_big_folder_align_title,
            parentKey = "launcher_big_folder_align"
        ),
        launcherBigFolder.item(
            id = "launcher_big_folder_strip_style",
            titleRes = R.string.launcher_big_folder_strip_style_title,
            summaryRes = R.string.launcher_big_folder_strip_style_summary,
            parentTitleRes = R.string.launcher_big_folder_align_title,
            parentKey = "launcher_big_folder_align"
        ),
        launcherBigFolder.item(
            id = "launcher_big_folder_wide_style",
            titleRes = R.string.launcher_big_folder_wide_style_title,
            summaryRes = R.string.launcher_big_folder_wide_style_summary,
            parentTitleRes = R.string.launcher_big_folder_align_title,
            parentKey = "launcher_big_folder_align"
        ),
        launcherBigFolder.item(
            id = "launcher_big_folder_external_title",
            titleRes = R.string.launcher_big_folder_external_title_title,
            summaryRes = R.string.launcher_big_folder_external_title_summary
        ),
        launcherBigFolder.item(
            id = "launcher_big_folder_blur_guard",
            titleRes = R.string.launcher_big_folder_blur_guard_title,
            summaryRes = R.string.launcher_big_folder_blur_guard_summary
        ),

        launcherDock.item(
            id = "launcher_disable_recent_app_display",
            titleRes = R.string.launcher_disable_recent_app_display
        ),
        freeformHub.item(
            id = "launcher_force_freeform_entry",
            titleRes = R.string.launcher_force_freeform_entry_title
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_trigger",
            titleRes = R.string.launcher_freeform_swipe_trigger_title,
            summaryRes = R.string.launcher_freeform_swipe_trigger_summary,
            keywords = listOf("浮窗", "小窗", "松手进入浮窗", "上滑小窗", "触发区域", "QuickStep", "freeform", "swipe", "trigger")
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_top_percent",
            titleRes = R.string.launcher_freeform_swipe_top_percent_title,
            summaryRes = R.string.launcher_freeform_swipe_top_percent_summary,
            parentTitleRes = R.string.launcher_freeform_swipe_trigger_title,
            parentKey = "launcher_freeform_swipe_trigger"
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_left_percent",
            titleRes = R.string.launcher_freeform_swipe_left_percent_title,
            summaryRes = R.string.launcher_freeform_swipe_left_percent_summary,
            parentTitleRes = R.string.launcher_freeform_swipe_trigger_title,
            parentKey = "launcher_freeform_swipe_trigger"
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_right_percent",
            titleRes = R.string.launcher_freeform_swipe_right_percent_title,
            summaryRes = R.string.launcher_freeform_swipe_right_percent_summary,
            parentTitleRes = R.string.launcher_freeform_swipe_trigger_title,
            parentKey = "launcher_freeform_swipe_trigger"
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_rounded",
            titleRes = R.string.launcher_freeform_swipe_rounded_title,
            summaryRes = R.string.launcher_freeform_swipe_rounded_summary,
            parentTitleRes = R.string.launcher_freeform_swipe_trigger_title,
            parentKey = "launcher_freeform_swipe_trigger",
            keywords = listOf("圆角", "圆角矩形", "浮窗", "小窗", "rounded", "corner")
        ),
        freeformHub.item(
            id = "launcher_freeform_swipe_corner_radius",
            titleRes = R.string.launcher_freeform_swipe_corner_radius_title,
            summaryRes = R.string.launcher_freeform_swipe_corner_radius_summary,
            parentTitleRes = R.string.launcher_freeform_swipe_rounded_title,
            parentKey = "launcher_freeform_swipe_rounded",
            keywords = listOf("圆角", "半径", "radius", "corner")
        ),
        launcherDock.item(
            id = "launcher_larger_dock",
            titleRes = R.string.launcher_larger_dock_title,
            parentTitleRes = R.string.launcher_disable_dock_bar_title,
            parentKey = "launcher_disable_dock_bar",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),
        launcherDock.item(
            id = "launcher_disable_dock_bar",
            titleRes = R.string.launcher_disable_dock_bar_title,
            summaryRes = R.string.launcher_disable_dock_bar_summary
        ),
        launcherDock.item(
            id = "launcher_disable_dock_background",
            titleRes = R.string.launcher_disable_dock_background_title,
            summaryRes = R.string.launcher_disable_dock_background_summary,
            parentTitleRes = R.string.launcher_disable_dock_bar_title,
            parentKey = "launcher_disable_dock_bar",
            parentMode = SearchParentMode.REQUIRE_OFF
        ),

        launcherRecents.item(
            id = "launcher_show_ram_info",
            titleRes = R.string.launcher_show_ram_info,
            summaryRes = R.string.launcher_show_ram_info_summary
        ),
        launcherRecents.item(
            id = "launcher_beautify_ram_info",
            titleRes = R.string.launcher_beautify_ram_info,
            summaryRes = R.string.launcher_beautify_ram_info_summary,
            parentTitleRes = R.string.launcher_show_ram_info,
            parentKey = "launcher_show_ram_info"
        ),
        launcherRecents.item(
            id = "launcher_quickstep_wallpaper_zoom",
            titleRes = R.string.launcher_quickstep_wallpaper_zoom_title,
            summaryRes = R.string.launcher_quickstep_wallpaper_zoom_summary
        ),
        launcherRecents.item(
            id = "launcher_quickstep_wallpaper_zoom_mode",
            titleRes = R.string.common_wallpaper_zoom_mode_title,
            parentTitleRes = R.string.launcher_quickstep_wallpaper_zoom_title,
            parentKey = "launcher_quickstep_wallpaper_zoom"
        ),

        launcherShortcuts.item(
            id = "launcher_share_app_shortcut",
            titleRes = R.string.launcher_share_app_shortcut_title
        ),
        launcherShortcuts.item(
            id = "launcher_share_app_rename",
            titleRes = R.string.launcher_share_app_rename_title,
            parentTitleRes = R.string.launcher_share_app_shortcut_title,
            parentKey = "launcher_share_app_shortcut"
        ),
        launcherShortcuts.item(
            id = "launcher_share_app_apks",
            titleRes = R.string.launcher_share_app_apks_title,
            parentTitleRes = R.string.launcher_share_app_shortcut_title,
            parentKey = "launcher_share_app_shortcut"
        ),
        launcherShortcuts.item(
            id = "launcher_popup_shortcut_columns",
            titleRes = R.string.launcher_popup_shortcut_columns_title,
            summaryRes = R.string.launcher_popup_shortcut_columns_summary
        ),
        launcherShortcuts.item(
            id = "launcher_popup_shortcut_columns_count",
            titleRes = R.string.launcher_popup_shortcut_columns_count_title,
            parentTitleRes = R.string.launcher_popup_shortcut_columns_title,
            parentKey = "launcher_popup_shortcut_columns"
        ),

        launcherMisc.item(
            id = "launcher_force_stop_mode",
            titleRes = R.string.launcher_disable_force_stop_enable_title,
            summaryRes = R.string.launcher_disable_force_stop_enable_summary
        ),
        launcherMisc.item(
            id = "launcher_force_stop_whitelist",
            titleRes = R.string.launcher_disable_force_stop_enable_title,
            summaryRes = R.string.launcher_protected_apps_summary,
            parentTitleRes = R.string.launcher_disable_force_stop_enable_title,
            parentKey = "launcher_force_stop_mode"
        ),
        launcherMisc.item(
            id = "launcher_clean_search",
            titleRes = R.string.launcher_clean_search
        ),
        launcherMisc.item(
            id = "launcher_remove_search_recommend",
            titleRes = R.string.launcher_remove_search_recommend,
            parentTitleRes = R.string.launcher_clean_search,
            parentKey = "launcher_clean_search"
        ),
        launcherMisc.item(
            id = "launcher_remove_hot_word_view",
            titleRes = R.string.launcher_remove_hot_word_view,
            parentTitleRes = R.string.launcher_clean_search,
            parentKey = "launcher_clean_search"
        ),
        launcherMisc.item(
            id = "launcher_cloud_folder_auto_dismiss",
            titleRes = R.string.launcher_cloud_folder_auto_dismiss_title
        ),
        launcherMisc.item(
            id = "launcher_batch_uninstall",
            titleRes = R.string.launcher_launcher_batch_uninstall
        ),
        launcherMisc.item(
            id = "launcher_liquid_glass",
            titleRes = R.string.launcher_liquid_glass_title,
            summaryRes = R.string.launcher_liquid_glass_summary
        ),

        mobileDesktop.item(
            id = "mobile_desktop_skip_nearby_exposure_warn",
            titleRes = R.string.mobile_desktop_skip_nearby_exposure_warn,
            summaryRes = R.string.mobile_desktop_skip_nearby_exposure_warn_summary
        ),
        mobileDesktop.item(
            id = "mobile_desktop_auto_accept_file_transfer",
            titleRes = R.string.mobile_desktop_auto_accept_file_transfer,
            summaryRes = R.string.mobile_desktop_auto_accept_file_transfer_summary
        ),
        mobileDesktop.item(
            id = "mobile_desktop_disable_nearby_share_auto_shutdown",
            titleRes = R.string.mobile_desktop_disable_nearby_share_auto_shutdown_title
        ),

        safeCenter.item(
            id = "safe_center_default_allow_autorun",
            titleRes = R.string.safe_center_default_allow_autorun_enable_title,
            summaryRes = R.string.safe_center_default_allow_autorun_enable_summary
        ),
        safeCenter.item(
            id = "safe_center_disable_all_virus_scan",
            titleRes = R.string.safe_center_disable_all_virus_scan,
            summaryRes = R.string.safe_center_disable_all_virus_scan_summary
        ),
        safeCenter.item(
            id = "safe_center_bypass_documents_ui",
            titleRes = R.string.safe_center_bypass_docements_ui,
            summaryRes = R.string.safe_center_bypass_docements_ui_summary
        ),

        zuiPerformance.item(
            id = "zui_pp_block_power_policy",
            titleRes = R.string.zui_pp_block_power_policy_title,
            summaryRes = R.string.zui_pp_block_power_policy_summary
        ),
        zuiPerformance.item(
            id = "zui_pp_block_game_policy",
            titleRes = R.string.zui_pp_block_game_policy_title,
            summaryRes = R.string.zui_pp_block_game_policy_summary
        ),

        sogouIme.item(
            id = "sogou_ime_enter_key",
            titleRes = R.string.sogou_ime_enter_key_title,
            summaryRes = R.string.sogou_ime_enter_key_summary
        ),
        sogouIme.item(
            id = "sogou_ime_enter_key_mode",
            titleRes = R.string.sogou_ime_enter_key_mode_title,
            summaryRes = R.string.sogou_ime_enter_key_mode_summary,
            parentTitleRes = R.string.sogou_ime_enter_key_title,
            parentKey = "sogou_ime_enter_key",
            parentMode = SearchParentMode.REQUIRE_ON
        ),

        freeformBar.item(
            id = "sidebar_drawer_enhance",
            titleRes = R.string.freeform_sidebar_drawer_enhance_title,
            summaryRes = R.string.freeform_sidebar_drawer_enhance_summary
        ),
        freeformBar.item(
            id = "sidebar_drawer_editable",
            titleRes = R.string.freeform_sidebar_drawer_editable_title,
            summaryRes = R.string.freeform_sidebar_drawer_editable_summary,
            parentTitleRes = R.string.freeform_sidebar_drawer_enhance_title,
            parentKey = "sidebar_drawer_enhance",
            parentMode = SearchParentMode.REQUIRE_ON
        ),
        freeformBar.item(
            id = "sidebar_drawer_slots",
            titleRes = R.string.freeform_sidebar_drawer_slots_title,
            summaryRes = R.string.freeform_sidebar_drawer_slots_summary,
            parentTitleRes = R.string.freeform_sidebar_drawer_enhance_title,
            parentKey = "sidebar_drawer_enhance"
        ),
        freeformBar.item(
            id = "sidebar_drawer_recent_slots",
            titleRes = R.string.freeform_sidebar_drawer_recent_slots_title,
            summaryRes = R.string.freeform_sidebar_drawer_recent_slots_summary,
            parentTitleRes = R.string.freeform_sidebar_drawer_enhance_title,
            parentKey = "sidebar_drawer_enhance"
        ),
        freeformBar.item(
            id = "sidebar_allapps_sections",
            titleRes = R.string.freeform_sidebar_allapps_sections_title,
            summaryRes = R.string.freeform_sidebar_allapps_sections_summary,
            parentTitleRes = R.string.freeform_sidebar_drawer_enhance_title,
            parentKey = "sidebar_drawer_enhance",
            parentMode = SearchParentMode.REQUIRE_ON
        ),
        freeformBar.item(
            id = "sidebar_allapps_search",
            titleRes = R.string.freeform_sidebar_allapps_search_title,
            summaryRes = R.string.freeform_sidebar_allapps_search_summary,
            parentTitleRes = R.string.freeform_sidebar_drawer_enhance_title,
            parentKey = "sidebar_drawer_enhance",
            parentMode = SearchParentMode.REQUIRE_ON
        ),
        freeformBar.item(
            id = "sidebar_disable_auto_hide",
            titleRes = R.string.freeform_sidebar_disable_auto_hide_title,
            summaryRes = R.string.freeform_sidebar_disable_auto_hide_summary
        ),

        appSettings.item(
            id = "app_settings_backup_config",
            titleRes = R.string.page_settings_backup_config_to_file
        ),
        appSettings.item(
            id = "app_settings_restore_config",
            titleRes = R.string.page_settings_restore_config_from_file
        ),
        appSettings.item(
            id = "app_settings_restore_default",
            titleRes = R.string.page_settings_restore_default_config
        ),
        appSettings.item(
            id = "app_settings_display_entry_in_settings",
            titleRes = R.string.page_settings_display_entry_in_settings,
            summaryRes = R.string.page_settings_display_entry_in_settings_summary
        ),
        appSettings.item(
            id = "app_settings_show_all_apps",
            titleRes = R.string.page_settings_show_all_apps,
            summaryRes = R.string.page_settings_show_all_apps_summary
        ),
        appSettings.item(
            id = "app_settings_hide_from_recents",
            titleRes = R.string.page_settings_hide_from_recents
        ),
        appSettings.item(
            id = "app_settings_hide_launcher_icon",
            titleRes = R.string.page_settings_hide_launcher_icon,
            summaryRes = R.string.page_settings_hide_launcher_icon_summary
        ),
        appSettings.item(
            id = "app_settings_auto_check_update",
            titleRes = R.string.page_settings_auto_check_update_title
        ),
        appSettings.item(
            id = "app_settings_use_gh_proxy_update",
            titleRes = R.string.page_settings_use_gh_proxy_update_title
        ),
        appSettings.item(
            id = "app_settings_log_level",
            titleRes = R.string.page_settings_log_level,
            summaryRes = R.string.page_settings_log_level_summary
        ),
        appSettings.item(
            id = "app_settings_export_logs",
            titleRes = R.string.page_settings_export_logs
        ),
        appSettings.item(
            id = "app_settings_delete_all_logs",
            titleRes = R.string.page_settings_delete_all_logs,
            summaryRes = R.string.page_settings_delete_all_logs_summary
        ),
        appSettings.item(
            id = "app_settings_ui_theme",
            titleRes = R.string.page_settings_app_ui_theme_settings
        ),
        appSettings.item(
            id = "app_settings_language",
            titleRes = R.string.page_settings_app_language_settings
        ),
        appSettings.item(
            id = "app_settings_advanced",
            titleRes = R.string.page_settings_advanced_title
        ),
        appSettings.item(
            id = "app_settings_misc",
            titleRes = R.string.page_settings_misc_title,
            summaryRes = R.string.page_settings_misc_summary
        ),
        appSettings.item(
            id = "app_settings_about",
            titleRes = R.string.page_settings_show_about_page
        ),

        themeSettings.item(
            id = "theme_frontend_style",
            titleRes = R.string.page_settings_frontend_style_title
        ),
        themeSettings.item(
            id = "theme_theme_mode",
            titleRes = R.string.page_settings_theme_mode_title
        ),
        themeSettings.item(
            id = "theme_material_color_spec",
            titleRes = R.string.page_settings_material_color_spec_title
        ),
        themeSettings.item(
            id = "theme_material_palette_mode",
            titleRes = R.string.page_settings_material_palette_mode_title
        ),
        themeSettings.item(
            id = "theme_use_alternative_icon",
            titleRes = R.string.page_settings_use_alternative_icon_title
        ),
        themeSettings.item(
            id = "theme_predictive_back_gesture",
            titleRes = R.string.page_settings_predictive_back_gesture_title,
            summaryRes = R.string.page_settings_predictive_back_gesture_summary
        ),
        themeSettings.item(
            id = "theme_amoled_black",
            titleRes = R.string.page_settings_amoled_black_title,
            summaryRes = R.string.page_settings_amoled_black_summary,
            conditionNoteRes = R.string.search_condition_m3_expressive_only
        ),
        themeSettings.item(
            id = "theme_dynamic_color",
            titleRes = R.string.page_settings_dynamic_color_title,
            summaryRes = R.string.page_settings_dynamic_color_summary
        ),
        themeSettings.item(
            id = "theme_manual_color",
            titleRes = R.string.page_settings_manual_color_title,
            summaryRes = R.string.page_settings_manual_color_summary
        ),
        themeSettings.item(
            id = "theme_manual_seed_color",
            titleRes = R.string.page_settings_manual_seed_color_title,
            summaryRes = R.string.page_settings_manual_seed_color_summary,
            parentTitleRes = R.string.page_settings_manual_color_title,
            parentKey = "theme_manual_color"
        ),
        themeSettings.item(
            id = "theme_enable_floating_bottom_bar",
            titleRes = R.string.page_settings_enable_floating_bottom_bar_title,
            summaryRes = R.string.page_settings_enable_floating_bottom_bar_summary,
            conditionNoteRes = R.string.search_condition_miuix_only
        ),
        themeSettings.item(
            id = "theme_floating_bottom_bar_blur",
            titleRes = R.string.page_settings_enable_floating_bottom_bar_blur_title,
            summaryRes = R.string.page_settings_enable_floating_bottom_bar_blur_summary,
            parentTitleRes = R.string.page_settings_enable_floating_bottom_bar_title,
            parentKey = "theme_enable_floating_bottom_bar"
        ),

        advancedSettings.item(
            id = "advanced_preference_editor",
            titleRes = R.string.preference_editor_title,
            summaryRes = R.string.preference_editor_summary
        ),
        advancedSettings.item(
            id = "advanced_import_xsharedprefs",
            titleRes = R.string.page_settings_advanced_import_title,
            summaryRes = R.string.page_settings_advanced_import_summary
        ),
        advancedSettings.item(
            id = "advanced_refresh_dex_index",
            titleRes = R.string.page_settings_refresh_dex_index
        ),
        advancedSettings.item(
            id = "advanced_reset_persistent_values",
            titleRes = R.string.page_settings_advanced_reset_title
        ),
        advancedSettings.item(
            id = "advanced_hot_reload",
            titleRes = R.string.page_settings_advanced_hot_reload_title
        ),
        advancedSettings.item(
            id = "advanced_open_firstrun",
            titleRes = R.string.page_settings_advanced_open_firstrun_title,
            summaryRes = R.string.page_settings_advanced_open_firstrun_summary
        ),
        advancedSettings.item(
            id = "advanced_home_card_preview",
            titleRes = R.string.page_settings_advanced_home_card_preview_title,
            summaryRes = R.string.page_settings_advanced_home_card_preview_summary,
            conditionNoteRes = R.string.search_condition_dev_build_only
        ),

        miscSettings.item(
            id = "misc_delete_ota_package",
            titleRes = R.string.page_settings_advanced_delete_ota_package_title,
            summaryRes = R.string.page_settings_advanced_delete_ota_package_summary
        ),
        miscSettings.item(
            id = "misc_fix_night_mode_override",
            titleRes = R.string.system_framework_fix_night_mode_title,
            summaryRes = R.string.system_framework_fix_night_mode_summary
        ),
        miscSettings.item(
            id = "misc_engineering_codes",
            titleRes = R.string.engineering_codes_title,
            summaryRes = R.string.engineering_codes_summary
        ),
        miscSettings.item(
            id = "misc_open_reduce_bright_colors",
            titleRes = R.string.page_settings_misc_open_reduce_bright_colors_title,
            summaryRes = R.string.page_settings_misc_open_reduce_bright_colors_summary
        ),
        miscSettings.item(
            id = "misc_open_app_battery_usage",
            titleRes = R.string.page_settings_misc_open_app_battery_usage_title,
            summaryRes = R.string.page_settings_misc_open_app_battery_usage_summary
        ),
        miscSettings.item(
            id = "misc_api_version",
            titleRes = R.string.page_settings_advanced_api_version
        ),
        miscSettings.item(
            id = "misc_pc_flash_firmware_fetch",
            titleRes = R.string.system_update_pc_flash_firmware_fetch_title,
            summaryRes = R.string.system_update_pc_flash_firmware_fetch_summary
        ),
        miscSettings.item(
            id = "misc_ota_changelog_online_fetch",
            titleRes = R.string.page_settings_misc_ota_changelog_online_fetch_title,
            summaryRes = R.string.page_settings_misc_ota_changelog_online_fetch_summary
        ),
        miscSettings.item(
            id = "misc_ota_changelog_manual_import",
            titleRes = R.string.page_settings_misc_ota_changelog_manual_import_title,
            summaryRes = R.string.page_settings_misc_ota_changelog_manual_import_summary
        ),

        aboutScreen.item(
            id = "about_dev_qimian233",
            titleRes = R.string.about_dev_qimian233,
            summaryRes = R.string.page_settings_about_qimian233_summary
        ),
        aboutScreen.item(
            id = "about_dev_wasd_destroy",
            titleRes = R.string.about_dev_wasd_destroy,
            summaryRes = R.string.page_settings_about_wasd_destroy_summary
        ),
        aboutScreen.item(
            id = "about_dev_lingji2233",
            titleRes = R.string.about_dev_lingji2233,
            summaryRes = R.string.page_settings_about_lingji2233_summary
        ),
        aboutScreen.item(
            id = "about_dev_uuuddddl",
            titleRes = R.string.about_dev_uuuddddl,
            summaryRes = R.string.page_settings_about_uuuddddl_summary
        ),
        aboutScreen.item(
            id = "about_acknowledgements",
            titleRes = R.string.page_settings_about_acknowledgements_title,
            summaryRes = R.string.page_settings_about_acknowledgements_entry_summary
        ),
        aboutScreen.item(
            id = "about_view_source",
            titleRes = R.string.page_settings_about_view_source_title
        ),
        aboutScreen.item(
            id = "about_view_issues",
            titleRes = R.string.page_settings_about_view_issues_title,
            summaryRes = R.string.page_settings_about_view_issues_summary
        ),
        aboutScreen.item(
            id = "about_user_agreement",
            titleRes = R.string.page_settings_about_user_agreement_title,
            summaryRes = R.string.page_settings_about_user_agreement_summary
        ),
        aboutScreen.item(
            id = "about_privacy_policy",
            titleRes = R.string.page_settings_about_privacy_policy_title,
            summaryRes = R.string.page_settings_about_privacy_policy_summary
        ),
        aboutScreen.item(
            id = "about_prerelease_update",
            titleRes = R.string.page_settings_about_prerelease_update_title,
            summaryRes = R.string.page_settings_about_prerelease_update_summary
        ),
        aboutScreen.item(
            id = "about_check_update",
            titleRes = R.string.page_settings_about_app_update_title,
            summaryRes = R.string.page_settings_about_app_update_placeholder_summary
        ),
        aboutScreen.item(
            id = "about_changelog",
            titleRes = R.string.page_settings_about_changelog_title,
            summaryRes = R.string.page_settings_about_changelog_summary
        ),

        acknowledgementsScreen.item(
            id = "about_credit_unfuck_zui",
            titleRes = R.string.page_settings_credits_unfuck_zui,
            summaryRes = R.string.page_settings_about_unfuckzui_summary
        ),
        acknowledgementsScreen.item(
            id = "about_credit_zuxos_plus",
            titleRes = R.string.page_settings_credits_zuxos_plus,
            summaryRes = R.string.page_settings_about_zuxos_plus_summary
        ),
        acknowledgementsScreen.item(
            id = "about_credit_zuomengshu",
            titleRes = R.string.page_settings_credits_zuomengshu,
            summaryRes = R.string.page_settings_about_zuomengshu_summary
        ),

        resolverMenu.item(
            id = "resolver_menu_enhance",
            titleRes = R.string.resolver_menu_enhance_title,
            summaryRes = R.string.resolver_menu_enhance_summary,
            keywords = listOf("share", "open with", "resolver", "chooser", "分享", "打开方式")
        ),
        resolverMenu.item(
            id = "resolver_open_auto_launch_single",
            titleRes = R.string.resolver_open_auto_launch_single_title,
            summaryRes = R.string.resolver_open_auto_launch_single_summary,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_open_pinned",
            titleRes = R.string.resolver_open_pinned_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_open_blocked",
            titleRes = R.string.resolver_open_blocked_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_share_pinned",
            titleRes = R.string.resolver_share_pinned_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_share_blocked",
            titleRes = R.string.resolver_share_blocked_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_direct_share_hide_all",
            titleRes = R.string.resolver_direct_share_hide_all_title,
            summaryRes = R.string.resolver_direct_share_hide_all_summary,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_direct_share_pinned",
            titleRes = R.string.resolver_direct_share_pinned_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_direct_share_blocked",
            titleRes = R.string.resolver_direct_share_blocked_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_rescan_targets",
            titleRes = R.string.resolver_rescan_targets_title,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_clear_observed",
            titleRes = R.string.resolver_clear_observed_title,
            summaryRes = R.string.resolver_clear_observed_summary,
            parentTitleRes = R.string.resolver_menu_enhance_title,
            parentKey = "resolver_menu_enhance"
        ),
        resolverMenu.item(
            id = "resolver_share_delete_screenshot",
            titleRes = R.string.resolver_share_delete_screenshot_title,
            summaryRes = R.string.resolver_share_delete_screenshot_summary,
            keywords = listOf("screenshot", "delete", "trash", "share", "截图", "截屏", "删除", "回收站", "分享")
        ),
        resolverMenu.item(
            id = "resolver_share_delete_screenshot_remember",
            titleRes = R.string.resolver_share_delete_screenshot_remember_title,
            summaryRes = R.string.resolver_share_delete_screenshot_remember_summary,
            parentTitleRes = R.string.resolver_share_delete_screenshot_title,
            parentKey = "resolver_share_delete_screenshot",
            keywords = listOf("remember", "persist", "screenshot", "记住", "记忆", "截图")
        )
    )

    private val byIdMap: Map<String, SearchEntry> by lazy { all.associateBy { it.id } }

    fun byId(id: String): SearchEntry? = byIdMap[id]

    /** Returns the destination route with a highlight target for setting rows. */
    fun targetRoute(entry: SearchEntry): String {
        if (entry.isFeatureCard) return entry.route
        return "${entry.route}?target=${java.net.URLEncoder.encode(entry.id, "UTF-8")}"
    }

    init {
        SearchHighlightIndexBridge.parentKeyOf = { id -> byId(id)?.parentKey }
        SearchHighlightIndexBridge.routeOfId = { id -> byId(id)?.route }
    }
}
