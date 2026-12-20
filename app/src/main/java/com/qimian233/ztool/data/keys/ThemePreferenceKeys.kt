package com.qimian233.ztool.data.keys

import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.MaterialColorSpec
import com.qimian233.ztool.ui.theme.MaterialPalette
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolThemeSettings

/** Single source of truth for keys in the local-only UI theme preferences file. */
object ThemePreferenceKeys {

    const val PREF_NAME = "ztool_ui_theme_preferences"

    val FRONTEND_STYLE = StringKey("frontend_style", FrontendStyle.Material3Expressive.name)
    val THEME_MODE = StringKey("theme_mode", ThemeMode.FollowSystem.name)
    val MATERIAL_COLOR_SPEC = StringKey("material_color_spec", MaterialColorSpec.Spec2025.name)
    val MATERIAL_PALETTE = StringKey("material_palette", MaterialPalette.TonalSpot.name)
    // Legacy read-only migration key kept registered for observer and editor compatibility.
    val MATERIAL_PALETTE_MODE = StringKey("material_palette_mode", "")

    val DYNAMIC_COLOR_ENABLED = BoolKey("dynamic_color_enabled", false)
    val AMOLED_BLACK_ENABLED = BoolKey("amoled_black_enabled", false)
    val USE_ALTERNATIVE_ICON = BoolKey("use_alternative_icon", false)
    val PREDICTIVE_BACK_GESTURE_ENABLED = BoolKey("predictive_back_gesture_enabled", true)
    val MANUAL_COLOR_ENABLED = BoolKey("manual_color_enabled", false)
    val ENABLE_FLOATING_BOTTOM_BAR = BoolKey("enable_floating_bottom_bar", false)
    val ENABLE_FLOATING_BOTTOM_BAR_BLUR = BoolKey("enable_floating_bottom_bar_blur", false)

    val MANUAL_SEED_COLOR = LongKey("manual_seed_color", ZToolThemeSettings.DEFAULT_MANUAL_SEED_COLOR)
    val UI_SCALE_PERCENT = IntKey("ui_scale_percent", ZToolThemeSettings.DEFAULT_UI_SCALE_PERCENT)

    val booleanKeys: List<BoolKey> = listOf(
        DYNAMIC_COLOR_ENABLED,
        AMOLED_BLACK_ENABLED,
        USE_ALTERNATIVE_ICON,
        PREDICTIVE_BACK_GESTURE_ENABLED,
        MANUAL_COLOR_ENABLED,
        ENABLE_FLOATING_BOTTOM_BAR,
        ENABLE_FLOATING_BOTTOM_BAR_BLUR
    )

    val intKeys: List<IntKey> = listOf(
        UI_SCALE_PERCENT
    )

    val longKeys: List<LongKey> = listOf(
        MANUAL_SEED_COLOR
    )

    val stringKeys: List<StringKey> = listOf(
        FRONTEND_STYLE,
        THEME_MODE,
        MATERIAL_COLOR_SPEC,
        MATERIAL_PALETTE,
        MATERIAL_PALETTE_MODE
    )

    val allKeys: List<PreferenceKey<*>> = booleanKeys + intKeys + longKeys + stringKeys

    private val keysByName: Map<String, PreferenceKey<*>> by lazy {
        allKeys.associateBy { it.name }
    }

    /** Names of every typed key declared in [ThemePreferenceKeys]. */
    val allKeyNames: Set<String>
        get() = keysByName.keys

    /** Returns the typed key matching [name], or null if [name] is unregistered. */
    fun findKey(name: String): PreferenceKey<*>? = keysByName[name]

    /** Returns the typed default value for [name], or null if [name] is unregistered. */
    fun defaultValueOf(name: String): Any? = keysByName[name]?.default
}
