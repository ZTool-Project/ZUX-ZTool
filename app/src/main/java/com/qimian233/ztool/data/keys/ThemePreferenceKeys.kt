package com.qimian233.ztool.data.keys

import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.MaterialColorSpec
import com.qimian233.ztool.ui.theme.MaterialPalette
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolThemeSettings

/** Single source of truth for keys in the local-only UI theme preferences file. */
object ThemePreferenceKeys : PreferenceKeyRegistry() {

    const val PREF_NAME = "ztool_ui_theme_preferences"

    private val local = scopeGroup(ScopeRule.None)

    val FRONTEND_STYLE = local.string("frontend_style", FrontendStyle.Material3Expressive.name)
    val THEME_MODE = local.string("theme_mode", ThemeMode.FollowSystem.name)
    val MATERIAL_COLOR_SPEC = local.string("material_color_spec", MaterialColorSpec.Spec2025.name)
    val MATERIAL_PALETTE = local.string("material_palette", MaterialPalette.TonalSpot.name)
    // Legacy read-only migration key kept registered for observer and editor compatibility.
    val MATERIAL_PALETTE_MODE = local.string("material_palette_mode", "")

    val DYNAMIC_COLOR_ENABLED = local.bool("dynamic_color_enabled", false)
    val AMOLED_BLACK_ENABLED = local.bool("amoled_black_enabled", false)
    val USE_ALTERNATIVE_ICON = local.bool("use_alternative_icon", false)
    val PREDICTIVE_BACK_GESTURE_ENABLED = local.bool("predictive_back_gesture_enabled", true)
    val MANUAL_COLOR_ENABLED = local.bool("manual_color_enabled", false)
    val ENABLE_FLOATING_BOTTOM_BAR = local.bool("enable_floating_bottom_bar", false)
    val ENABLE_FLOATING_BOTTOM_BAR_BLUR = local.bool("enable_floating_bottom_bar_blur", false)

    val MANUAL_SEED_COLOR = local.long("manual_seed_color", ZToolThemeSettings.DEFAULT_MANUAL_SEED_COLOR)
    val UI_SCALE_PERCENT = local.int("ui_scale_percent", ZToolThemeSettings.DEFAULT_UI_SCALE_PERCENT)
}
