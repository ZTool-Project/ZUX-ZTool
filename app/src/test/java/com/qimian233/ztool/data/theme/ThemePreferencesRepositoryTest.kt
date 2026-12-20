package com.qimian233.ztool.data.theme

import android.content.SharedPreferences
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.data.preferences.PreferenceEditorRepository
import com.qimian233.ztool.data.preferences.PreferenceEditorTarget
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.MaterialColorSpec
import com.qimian233.ztool.ui.theme.MaterialPalette
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferencesRepositoryTest {

    @Test
    fun parseEnumOrDefault_returnsMatchingEntryIncludingBios() {
        val result = parseEnumOrDefault(
            raw = "Bios",
            entries = FrontendStyle.entries,
            defaultValue = FrontendStyle.Material3Expressive
        )
        assertEquals(FrontendStyle.Bios, result)
    }

    @Test
    fun parseEnumOrDefault_fallsBackToDefaultOnUnknownOrNullName() {
        val entriesWithoutBios = listOf(FrontendStyle.Material3Expressive, FrontendStyle.Miuix)
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault("Bios", entriesWithoutBios, FrontendStyle.Material3Expressive)
        )
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault("LegacyUnknownStyle", FrontendStyle.entries, FrontendStyle.Material3Expressive)
        )
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault(null, FrontendStyle.entries, FrontendStyle.Material3Expressive)
        )
    }

    @Test
    fun loadSettings_emptyPrefsMatchesZToolThemeSettingsDefaults() {
        val repo = createRepository()
        assertEquals(ZToolThemeSettings(), repo.loadSettings())
    }

    @Test
    fun saveAndLoadSettings_roundTripsAllFieldsThroughThemePreferenceKeys() {
        val prefs = InMemoryPrefs()
        val repo = createRepository(prefs)
        val expected = ZToolThemeSettings(
            frontendStyle = FrontendStyle.Miuix,
            themeMode = ThemeMode.Dark,
            materialColorSpec = MaterialColorSpec.Spec2021,
            materialPalette = MaterialPalette.Expressive,
            dynamicColorEnabled = true,
            amoledBlackEnabled = true,
            useAlternativeIcon = true,
            predictiveBackGestureEnabled = false,
            manualColorEnabled = true,
            manualSeedColor = 0xFFAA5500L,
            enableFloatingBottomBar = true,
            enableFloatingBottomBarBlur = true,
            uiScalePercent = 85
        )

        repo.saveSettings(expected)

        assertEquals(expected, repo.loadSettings())
        assertEquals(0xFFAA5500L, prefs.getLong(ThemePreferenceKeys.MANUAL_SEED_COLOR.name, 0L))
        assertEquals(85, prefs.getInt(ThemePreferenceKeys.UI_SCALE_PERCENT.name, 0))
    }

    @Test
    fun uiScalePercent_clampsOutOfRangeValuesAndDefaultsMissingBackupField() {
        val prefs = InMemoryPrefs()
        val repo = createRepository(prefs)

        repo.saveUiScalePercent(50)
        assertEquals(ZToolThemeSettings.MIN_UI_SCALE_PERCENT, repo.loadSettings().uiScalePercent)

        repo.saveUiScalePercent(180)
        assertEquals(ZToolThemeSettings.MAX_UI_SCALE_PERCENT, repo.loadSettings().uiScalePercent)

        // Legacy backup without uiScalePercent deserializes primitive Int as 0 via Gson.
        val imported = repo.importSettingsJson("""{"frontendStyle":"Miuix"}""")
        assertEquals(true, imported)
        assertEquals(ZToolThemeSettings.DEFAULT_UI_SCALE_PERCENT, repo.loadSettings().uiScalePercent)
    }

    @Test
    fun observeSettings_receivesUpdatesWrittenViaPreferenceEditorRepository() {
        val prefs = InMemoryPrefs()
        val themeRepo = createRepository(prefs)
        val editorRepo = PreferenceEditorRepository(
            moduleUtilsProvider = { null },
            themePrefsProvider = { prefs }
        )
        val observed = mutableListOf<ZToolThemeSettings>()
        val unregister = themeRepo.observeSettings { observed += it }

        editorRepo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.MANUAL_SEED_COLOR.name,
            rawValue = 0xFF336699L.toString(),
            allowUnregisteredAsString = false
        )
        unregister()

        assertEquals(1, observed.size)
        assertEquals(0xFF336699L, observed.single().manualSeedColor)
    }

    private fun createRepository(
        prefs: SharedPreferences = InMemoryPrefs(),
        easterEggPrefs: SharedPreferences = InMemoryPrefs()
    ): ThemePreferencesRepository = ThemePreferencesRepository(
        prefs = prefs,
        easterEggPrefs = easterEggPrefs,
        deleteBackingFile = {}
    )

    private class InMemoryPrefs : SharedPreferences {
        private val data = LinkedHashMap<String, Any>()
        private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = key != null && data.containsKey(key)

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) {
            if (listener != null) listeners.add(listener)
        }

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) {
            if (listener != null) listeners.remove(listener)
        }

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val updated = LinkedHashMap<String, Any>()
            private val deleted = LinkedHashSet<String>()
            private var clearRequested = false

            override fun putString(key: String?, value: String?) = apply {
                if (key == null) return@apply
                if (value == null) remove(key) else {
                    deleted.remove(key)
                    updated[key] = value
                }
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                if (key == null) return@apply
                if (values == null) remove(key) else {
                    deleted.remove(key)
                    updated[key] = LinkedHashSet(values)
                }
            }

            override fun putInt(key: String?, value: Int) = apply {
                if (key == null) return@apply
                deleted.remove(key)
                updated[key] = value
            }

            override fun putLong(key: String?, value: Long) = apply {
                if (key == null) return@apply
                deleted.remove(key)
                updated[key] = value
            }

            override fun putFloat(key: String?, value: Float) = apply {
                if (key == null) return@apply
                deleted.remove(key)
                updated[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean) = apply {
                if (key == null) return@apply
                deleted.remove(key)
                updated[key] = value
            }

            override fun remove(key: String?) = apply {
                if (key == null) return@apply
                deleted.add(key)
                updated.remove(key)
            }

            override fun clear() = apply {
                clearRequested = true
                deleted.clear()
                updated.clear()
            }

            override fun commit(): Boolean {
                if (clearRequested) data.clear()
                deleted.forEach { data.remove(it) }
                data.putAll(updated)
                val snapshot = listeners.toList()
                for (listener in snapshot) {
                    if (clearRequested) listener.onSharedPreferenceChanged(this@InMemoryPrefs, null)
                    deleted.forEach { listener.onSharedPreferenceChanged(this@InMemoryPrefs, it) }
                    updated.keys.forEach { listener.onSharedPreferenceChanged(this@InMemoryPrefs, it) }
                }
                return true
            }

            override fun apply() {
                commit()
            }
        }
    }
}
