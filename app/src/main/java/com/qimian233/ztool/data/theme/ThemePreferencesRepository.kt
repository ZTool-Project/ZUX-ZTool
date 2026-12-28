package com.qimian233.ztool.data.theme

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.google.gson.Gson
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.IntKey
import com.qimian233.ztool.data.keys.LongKey
import com.qimian233.ztool.data.keys.StringKey
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.MaterialColorSpec
import com.qimian233.ztool.ui.theme.MaterialPalette
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolThemeSettings
import java.io.File
import kotlin.enums.enumEntries

/** Persistence repository for app-local UI theme settings (`ztool_ui_theme_preferences`). */
class ThemePreferencesRepository internal constructor(
    private val prefs: SharedPreferences,
    private val easterEggPrefs: SharedPreferences,
    private val deleteBackingFile: () -> Unit
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(
            ThemePreferenceKeys.PREF_NAME,
            Context.MODE_PRIVATE
        ),
        easterEggPrefs = context.applicationContext.getSharedPreferences(
            PREF_EASTER_EGG_NAME,
            Context.MODE_PRIVATE
        ),
        deleteBackingFile = {
            val appContext = context.applicationContext
            val prefsFile = File(
                appContext.filesDir.parentFile,
                "shared_prefs/${ThemePreferenceKeys.PREF_NAME}.xml"
            )
            if (prefsFile.exists()) {
                Log.d(TAG, "Deleted theme prefs file: ${prefsFile.delete()}")
            }
        }
    )

    fun loadSettings(): ZToolThemeSettings {
        val legacyPaletteMode = runCatching {
            prefs.getString(ThemePreferenceKeys.MATERIAL_PALETTE_MODE.name, null)
        }.getOrNull()
        return ZToolThemeSettings(
            frontendStyle = prefs.getEnum(
                ThemePreferenceKeys.FRONTEND_STYLE,
                FrontendStyle.Material3Expressive
            ),
            themeMode = prefs.getEnum(
                ThemePreferenceKeys.THEME_MODE,
                ThemeMode.FollowSystem
            ),
            materialColorSpec = prefs.getEnum(
                ThemePreferenceKeys.MATERIAL_COLOR_SPEC,
                legacyColorSpec(legacyPaletteMode)
            ),
            materialPalette = prefs.getEnum(
                ThemePreferenceKeys.MATERIAL_PALETTE,
                legacyPalette(legacyPaletteMode)
            ),
            dynamicColorEnabled = prefs.get(ThemePreferenceKeys.DYNAMIC_COLOR_ENABLED),
            amoledBlackEnabled = prefs.get(ThemePreferenceKeys.AMOLED_BLACK_ENABLED),
            useAlternativeIcon = prefs.get(ThemePreferenceKeys.USE_ALTERNATIVE_ICON),
            predictiveBackGestureEnabled = prefs.get(ThemePreferenceKeys.PREDICTIVE_BACK_GESTURE_ENABLED),
            manualColorEnabled = prefs.get(ThemePreferenceKeys.MANUAL_COLOR_ENABLED),
            manualSeedColor = prefs.get(ThemePreferenceKeys.MANUAL_SEED_COLOR),
            enableFloatingBottomBar = prefs.get(ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR),
            enableFloatingBottomBarBlur = prefs.get(ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR_BLUR),
            uiScalePercent = ZToolThemeSettings.clampUiScalePercent(
                prefs.get(ThemePreferenceKeys.UI_SCALE_PERCENT)
            )
        )
    }

    @Suppress("unused")
    fun saveSettings(settings: ZToolThemeSettings) {
        prefs.edit {
            putString(ThemePreferenceKeys.FRONTEND_STYLE.name, settings.frontendStyle.name)
                .putString(ThemePreferenceKeys.THEME_MODE.name, settings.themeMode.name)
                .putString(ThemePreferenceKeys.MATERIAL_COLOR_SPEC.name, settings.materialColorSpec.name)
                .putString(ThemePreferenceKeys.MATERIAL_PALETTE.name, settings.materialPalette.name)
                .putBoolean(ThemePreferenceKeys.DYNAMIC_COLOR_ENABLED.name, settings.dynamicColorEnabled)
                .putBoolean(ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name, settings.amoledBlackEnabled)
                .putBoolean(ThemePreferenceKeys.USE_ALTERNATIVE_ICON.name, settings.useAlternativeIcon)
                .putBoolean(
                    ThemePreferenceKeys.PREDICTIVE_BACK_GESTURE_ENABLED.name,
                    settings.predictiveBackGestureEnabled
                )
                .putBoolean(ThemePreferenceKeys.MANUAL_COLOR_ENABLED.name, settings.manualColorEnabled)
                .putLong(ThemePreferenceKeys.MANUAL_SEED_COLOR.name, settings.manualSeedColor)
                .putBoolean(
                    ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR.name,
                    settings.enableFloatingBottomBar
                )
                .putBoolean(
                    ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR_BLUR.name,
                    settings.enableFloatingBottomBarBlur
                )
                .putInt(
                    ThemePreferenceKeys.UI_SCALE_PERCENT.name,
                    ZToolThemeSettings.clampUiScalePercent(settings.uiScalePercent)
                )
        }
    }

    fun saveFrontendStyle(style: FrontendStyle) {
        prefs.edit { putString(ThemePreferenceKeys.FRONTEND_STYLE.name, style.name) }
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit { putString(ThemePreferenceKeys.THEME_MODE.name, mode.name) }
    }

    fun saveMaterialColorSpec(spec: MaterialColorSpec) {
        prefs.edit { putString(ThemePreferenceKeys.MATERIAL_COLOR_SPEC.name, spec.name) }
    }

    fun saveMaterialPalette(palette: MaterialPalette) {
        prefs.edit { putString(ThemePreferenceKeys.MATERIAL_PALETTE.name, palette.name) }
    }

    fun saveDynamicColorEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.DYNAMIC_COLOR_ENABLED.name, enabled) }
    }

    fun saveAmoledBlackEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name, enabled) }
    }

    fun saveUseAlternativeIcon(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.USE_ALTERNATIVE_ICON.name, enabled) }
    }

    fun savePredictiveBackGestureEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.PREDICTIVE_BACK_GESTURE_ENABLED.name, enabled) }
    }

    fun saveManualColorEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.MANUAL_COLOR_ENABLED.name, enabled) }
    }

    fun saveManualSeedColor(color: Long) {
        prefs.edit { putLong(ThemePreferenceKeys.MANUAL_SEED_COLOR.name, color) }
    }

    fun saveEnableFloatingBottomBar(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR.name, enabled) }
    }

    fun saveEnableFloatingBottomBarBlur(enabled: Boolean) {
        prefs.edit { putBoolean(ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR_BLUR.name, enabled) }
    }

    fun saveUiScalePercent(percent: Int) {
        prefs.edit {
            putInt(
                ThemePreferenceKeys.UI_SCALE_PERCENT.name,
                ZToolThemeSettings.clampUiScalePercent(percent)
            )
        }
    }

    fun isBiosStyleUnlocked(): Boolean {
        return easterEggPrefs.getBoolean(KEY_BIOS_STYLE_UNLOCKED, false)
    }

    fun setBiosStyleUnlocked(unlocked: Boolean) {
        easterEggPrefs.edit { putBoolean(KEY_BIOS_STYLE_UNLOCKED, unlocked) }
    }

    fun observeSettings(onChanged: (ZToolThemeSettings) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in ThemePreferenceKeys.allKeyNames) {
                onChanged(loadSettings())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    /** Serializes current theme settings for the in-app config backup. */
    fun exportSettingsJson(): String {
        return Gson().toJson(loadSettings())
    }

    /**
     * Applies theme settings from a backup, falling back to defaults for
     * missing or unknown fields.
     */
    fun importSettingsJson(json: String): Boolean {
        return try {
            val defaults = ZToolThemeSettings()
            val parsed = Gson().fromJson(json, ZToolThemeSettings::class.java) ?: return false
            saveSettings(
                // Gson bypasses constructors, so non-null Kotlin fields may still be null at runtime.
                defaults.copy(
                    frontendStyle = (parsed.frontendStyle as FrontendStyle?) ?: defaults.frontendStyle,
                    themeMode = (parsed.themeMode as ThemeMode?) ?: defaults.themeMode,
                    materialColorSpec = (parsed.materialColorSpec as MaterialColorSpec?)
                        ?: defaults.materialColorSpec,
                    materialPalette = (parsed.materialPalette as MaterialPalette?)
                        ?: defaults.materialPalette,
                    dynamicColorEnabled = (parsed.dynamicColorEnabled as Boolean?)
                        ?: defaults.dynamicColorEnabled,
                    amoledBlackEnabled = (parsed.amoledBlackEnabled as Boolean?)
                        ?: defaults.amoledBlackEnabled,
                    useAlternativeIcon = (parsed.useAlternativeIcon as Boolean?)
                        ?: defaults.useAlternativeIcon,
                    predictiveBackGestureEnabled = (parsed.predictiveBackGestureEnabled as Boolean?)
                        ?: defaults.predictiveBackGestureEnabled,
                    manualColorEnabled = (parsed.manualColorEnabled as Boolean?)
                        ?: defaults.manualColorEnabled,
                    manualSeedColor = (parsed.manualSeedColor as Long?) ?: defaults.manualSeedColor,
                    enableFloatingBottomBar = (parsed.enableFloatingBottomBar as Boolean?)
                        ?: defaults.enableFloatingBottomBar,
                    enableFloatingBottomBarBlur = (parsed.enableFloatingBottomBarBlur as Boolean?)
                        ?: defaults.enableFloatingBottomBarBlur,
                    // Gson leaves missing primitive Int fields as 0; fall back to default.
                    uiScalePercent = if (parsed.uiScalePercent == 0) {
                        defaults.uiScalePercent
                    } else {
                        ZToolThemeSettings.clampUiScalePercent(parsed.uiScalePercent)
                    }
                )
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to import theme settings from backup", e)
            false
        }
    }

    /** Clears all theme preferences and removes the backing file. */
    fun deleteAll() {
        val cleared = prefs.edit().clear().commit()
        if (cleared) {
            deleteBackingFile()
        }
        Log.d(TAG, "Cleared theme preferences, success: $cleared")
    }

    private fun SharedPreferences.get(key: BoolKey): Boolean =
        runCatching { getBoolean(key.name, key.default) }.getOrDefault(key.default)

    private fun SharedPreferences.get(key: IntKey): Int =
        runCatching { getInt(key.name, key.default) }.getOrDefault(key.default)

    private fun SharedPreferences.get(key: LongKey): Long =
        runCatching { getLong(key.name, key.default) }.getOrDefault(key.default)

    private inline fun <reified T : Enum<T>> SharedPreferences.getEnum(
        key: StringKey,
        defaultValue: T
    ): T {
        val value = runCatching { getString(key.name, null) }.getOrNull()
        return parseEnumOrDefault(value, enumEntries<T>(), defaultValue)
    }

    private fun legacyColorSpec(value: String?): MaterialColorSpec {
        return when (value) {
            "MaterialYou2021" -> MaterialColorSpec.Spec2021
            "Expressive2025" -> MaterialColorSpec.Spec2025
            else -> MaterialColorSpec.Spec2025
        }
    }

    private fun legacyPalette(value: String?): MaterialPalette {
        return enumEntries<MaterialPalette>().firstOrNull { it.name == value } ?: MaterialPalette.TonalSpot
    }

    companion object {
        private const val TAG = "ThemePreferencesRepository"
        private const val PREF_EASTER_EGG_NAME = "ztool_easter_egg_preferences"
        private const val KEY_BIOS_STYLE_UNLOCKED = "bios_style_unlocked"
    }
}

internal fun <T : Enum<T>> parseEnumOrDefault(
    raw: String?,
    entries: List<T>,
    defaultValue: T
): T {
    if (raw == null) return defaultValue
    return entries.firstOrNull { it.name == raw } ?: defaultValue
}
