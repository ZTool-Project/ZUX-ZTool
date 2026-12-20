package com.qimian233.ztool.navigation

import com.qimian233.ztool.R

internal enum class MainRoute(
    val labelRes: Int,
    val iconRes: Int
) {
    Home(R.string.nav_home, R.drawable.ic_home),
    Features(R.string.nav_features, R.drawable.ic_features),
    Settings(R.string.nav_settings, R.drawable.ic_settings);

    companion object {
        val entriesInOrder = listOf(Home, Features, Settings)

        fun fromName(name: String?): MainRoute? {
            return entriesInOrder.firstOrNull { it.name == name?.substringBefore('?') }
        }
    }
}

internal object HiddenRoute {
    const val HOME_MODULE_STATUS = "HomeModuleStatus"
    const val SETTINGS_THEME = "SettingsTheme"
    const val SETTINGS_ABOUT = "SettingsAbout"
    const val SETTINGS_ACKNOWLEDGEMENTS = "SettingsAcknowledgements"
    const val SETTINGS_CHANGELOG = "SettingsChangelog"
    const val SETTINGS_ADVANCED = "SettingsAdvanced"
    const val SETTINGS_MISC = "SettingsMisc"
    const val SETTINGS_ENGINEERING_CODES = "SettingsEngineeringCodes"
    const val SETTINGS_PREFERENCE_EDITOR = "SettingsPreferenceEditor"
    /** Dev-build-only home-card visual preview (Settings → Advanced). */
    const val SETTINGS_HOME_CARD_PREVIEW = "SettingsHomeCardPreview"
    const val SYSTEM_UI_STATUS_BAR = "feature/system-ui/status-bar"
    const val SYSTEM_UI_LOCK_SCREEN = "feature/system-ui/lock-screen"
    const val SYSTEM_UI_CONTROL_CENTER = "feature/system-ui/control-center"
    const val SYSTEM_UI_CONTROL_CENTER_TILES = "feature/system-ui/control-center/tiles"
    const val SYSTEM_UI_CONTROL_CENTER_PORTRAIT = "feature/system-ui/control-center/portrait"
    const val SYSTEM_UI_ANIMATION_WALLPAPER = "feature/system-ui/animation-wallpaper"
    const val SYSTEM_UI_MISC = "feature/system-ui/misc"
    const val LAUNCHER_GRID = "feature/launcher/grid"
    const val LAUNCHER_ICON = "feature/launcher/icon"
    const val LAUNCHER_BIG_FOLDER = "feature/launcher/big-folder"
    const val LAUNCHER_DOCK = "feature/launcher/dock"
    const val LAUNCHER_RECENTS = "feature/launcher/recents"
    const val LAUNCHER_SHORTCUTS = "feature/launcher/shortcuts"
    const val LAUNCHER_MISC = "feature/launcher/misc"
    const val SETTINGS_DETAIL_MAGIC_WINDOW_SEARCH = "feature/settings-detail/magic-window-search"
    const val SETTINGS_DETAIL_FONT_MANAGER = "feature/settings-detail/font-manager"
    const val SETTINGS_DETAIL_ABOUT_DEVICE_INFO = "feature/settings-detail/about-device-info"
}
