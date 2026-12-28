package com.qimian233.ztool.data.preferences

import android.content.SharedPreferences
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.utils.ModulePreferencesUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [PreferenceEditorRepository] theme target and [ModulePreferencesUtils.coerceLongValue]. */
class PreferenceEditorRepositoryTest {

    @Test
    fun `isRegisteredKey isolates module and theme key registries`() {
        val repo = createThemeRepository()

        assertTrue(
            repo.isRegisteredKey(
                PreferenceEditorTarget.UI_THEME_PREFERENCES,
                ThemePreferenceKeys.MANUAL_SEED_COLOR.name
            )
        )
        assertFalse(
            repo.isRegisteredKey(
                PreferenceEditorTarget.XPOSED_MODULE_CONFIG,
                ThemePreferenceKeys.MANUAL_SEED_COLOR.name
            )
        )
        assertTrue(
            repo.isRegisteredKey(
                PreferenceEditorTarget.XPOSED_MODULE_CONFIG,
                PreferenceKeys.DISABLE_FLAG_SECURE.name
            )
        )
        assertFalse(
            repo.isRegisteredKey(
                PreferenceEditorTarget.UI_THEME_PREFERENCES,
                PreferenceKeys.DISABLE_FLAG_SECURE.name
            )
        )
    }

    @Test
    fun `write theme LongKey preserves unsigned ARGB values above Int MAX_VALUE`() {
        val prefs = FakeSharedPreferences()
        val repo = createThemeRepository(prefs)
        val argbLong = 0xFF1D5FA8L // 4280115112 > Int.MAX_VALUE

        val writeOutcome = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.MANUAL_SEED_COLOR.name,
            rawValue = argbLong.toString(),
            allowUnregisteredAsString = false
        )

        assertEquals(
            PreferenceEditOutcome.Write(
                key = ThemePreferenceKeys.MANUAL_SEED_COLOR.name,
                writtenTypeName = "Long",
                viaRemote = null
            ),
            writeOutcome
        )
        assertEquals(argbLong, prefs.getLong(ThemePreferenceKeys.MANUAL_SEED_COLOR.name, 0L))

        val readOutcome = repo.read(
            PreferenceEditorTarget.UI_THEME_PREFERENCES,
            ThemePreferenceKeys.MANUAL_SEED_COLOR.name
        )
        assertEquals(
            PreferenceEditOutcome.Read(
                key = ThemePreferenceKeys.MANUAL_SEED_COLOR.name,
                value = argbLong,
                typeName = "Long",
                viaRemote = null
            ),
            readOutcome
        )
    }

    @Test
    fun `write theme clamps Boolean and String keys and rejects invalid types`() {
        val prefs = FakeSharedPreferences()
        val repo = createThemeRepository(prefs)

        val boolWrite = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name,
            rawValue = "true",
            allowUnregisteredAsString = false
        )
        assertEquals(
            PreferenceEditOutcome.Write(ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name, "Boolean", null),
            boolWrite
        )
        assertTrue(prefs.getBoolean(ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name, false))

        val badBool = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.AMOLED_BLACK_ENABLED.name,
            rawValue = "not_a_bool",
            allowUnregisteredAsString = false
        )
        assertTrue(badBool is PreferenceEditOutcome.Failure)
        assertEquals(
            PreferenceEditorFailureReason.TYPE_ERROR,
            (badBool as PreferenceEditOutcome.Failure).reason
        )

        val badLong = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.MANUAL_SEED_COLOR.name,
            rawValue = "12.5",
            allowUnregisteredAsString = false
        )
        assertTrue(badLong is PreferenceEditOutcome.Failure)
        assertEquals(
            PreferenceEditorFailureReason.TYPE_ERROR,
            (badLong as PreferenceEditOutcome.Failure).reason
        )

        val stringWrite = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = ThemePreferenceKeys.FRONTEND_STYLE.name,
            rawValue = "Miuix",
            allowUnregisteredAsString = false
        )
        assertEquals(
            PreferenceEditOutcome.Write(ThemePreferenceKeys.FRONTEND_STYLE.name, "String", null),
            stringWrite
        )
        assertEquals("Miuix", prefs.getString(ThemePreferenceKeys.FRONTEND_STYLE.name, null))
    }

    @Test
    fun `unregistered theme key requires confirmation flag and delete removes key`() {
        val prefs = FakeSharedPreferences()
        val repo = createThemeRepository(prefs)

        val rejected = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = "custom_extra_key",
            rawValue = "hello",
            allowUnregisteredAsString = false
        )
        assertTrue(rejected is PreferenceEditOutcome.Failure)
        assertEquals(
            PreferenceEditorFailureReason.TYPE_ERROR,
            (rejected as PreferenceEditOutcome.Failure).reason
        )

        val accepted = repo.write(
            target = PreferenceEditorTarget.UI_THEME_PREFERENCES,
            key = "custom_extra_key",
            rawValue = "hello",
            allowUnregisteredAsString = true
        )
        assertEquals(
            PreferenceEditOutcome.Write("custom_extra_key", "String", null),
            accepted
        )
        assertEquals("hello", prefs.getString("custom_extra_key", null))

        val deleted = repo.delete(PreferenceEditorTarget.UI_THEME_PREFERENCES, "custom_extra_key")
        assertEquals(PreferenceEditOutcome.Delete("custom_extra_key", null), deleted)
        assertFalse(prefs.contains("custom_extra_key"))
    }

    @Test
    fun `coerceLongValue handles full Long range and rejects fractional or invalid inputs`() {
        assertEquals(0xFF1D5FA8L, ModulePreferencesUtils.coerceLongValue("4280115112"))
        assertEquals(0xFF1D5FA8L, ModulePreferencesUtils.coerceLongValue(" 4280115112 "))
        assertEquals(42L, ModulePreferencesUtils.coerceLongValue("42.0"))
        assertEquals(1L, ModulePreferencesUtils.coerceLongValue(true))
        assertEquals(0L, ModulePreferencesUtils.coerceLongValue(false))
        assertEquals(Long.MAX_VALUE, ModulePreferencesUtils.coerceLongValue(Long.MAX_VALUE.toString()))
        assertEquals(Long.MIN_VALUE, ModulePreferencesUtils.coerceLongValue(Long.MIN_VALUE.toString()))
        assertNull(ModulePreferencesUtils.coerceLongValue("42.5"))
        assertNull(ModulePreferencesUtils.coerceLongValue("NaN"))
        assertNull(ModulePreferencesUtils.coerceLongValue("not_a_number"))
    }

    private fun createThemeRepository(
        prefs: SharedPreferences = FakeSharedPreferences()
    ): PreferenceEditorRepository = PreferenceEditorRepository(
        moduleUtilsProvider = { null },
        themePrefsProvider = { prefs }
    )

    private class FakeSharedPreferences : SharedPreferences {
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
                    if (clearRequested) listener.onSharedPreferenceChanged(this@FakeSharedPreferences, null)
                    deleted.forEach { listener.onSharedPreferenceChanged(this@FakeSharedPreferences, it) }
                    updated.keys.forEach { listener.onSharedPreferenceChanged(this@FakeSharedPreferences, it) }
                }
                return true
            }

            override fun apply() {
                commit()
            }
        }
    }
}
