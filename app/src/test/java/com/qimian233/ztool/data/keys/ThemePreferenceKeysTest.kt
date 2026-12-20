package com.qimian233.ztool.data.keys

import com.qimian233.ztool.ui.theme.ZToolThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/** Contract tests for [ThemePreferenceKeys] and shared [PreferenceKey] lookups. */
class ThemePreferenceKeysTest {

    @Test
    fun `every ThemePreferenceKeys constant is self-registered without duplicates or raw constructors`() {
        val source = File(
            locateAppDir(),
            "src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt"
        ).readText()
        val rawCtorHits = Regex("""\b(?:BoolKey|IntKey|LongKey|FloatKey|StringKey)\(""").findAll(source)
            .map { it.value }
            .toList()
        assertTrue(
            "ThemePreferenceKeys.kt must register keys via KeyGroup helpers: $rawCtorHits",
            rawCtorHits.isEmpty()
        )

        val declaredKeys = buildList {
            for (field in ThemePreferenceKeys::class.java.declaredFields) {
                if (
                    PreferenceKey::class.java.isAssignableFrom(field.type) &&
                    Modifier.isStatic(field.modifiers)
                ) {
                    field.isAccessible = true
                    add(field.get(null) as PreferenceKey<*>)
                }
            }
        }

        assertEquals(
            "Every PreferenceKey property on ThemePreferenceKeys must appear in allKeyNames",
            declaredKeys.map { it.name }.toSet(),
            ThemePreferenceKeys.allKeyNames
        )
        assertEquals(
            "ThemePreferenceKeys.allKeys must not contain duplicate key names",
            ThemePreferenceKeys.allKeys.size,
            ThemePreferenceKeys.allKeyNames.size
        )
        for (key in ThemePreferenceKeys.allKeys) {
            assertSame(ScopeRule.None, key.scopeRule)
        }
    }

    @Test
    fun `ThemePreferenceKeys defaults stay in sync with ZToolThemeSettings defaults`() {
        val defaults = ZToolThemeSettings()
        assertEquals(defaults.frontendStyle.name, ThemePreferenceKeys.FRONTEND_STYLE.default)
        assertEquals(defaults.themeMode.name, ThemePreferenceKeys.THEME_MODE.default)
        assertEquals(defaults.materialColorSpec.name, ThemePreferenceKeys.MATERIAL_COLOR_SPEC.default)
        assertEquals(defaults.materialPalette.name, ThemePreferenceKeys.MATERIAL_PALETTE.default)
        assertEquals(defaults.dynamicColorEnabled, ThemePreferenceKeys.DYNAMIC_COLOR_ENABLED.default)
        assertEquals(defaults.amoledBlackEnabled, ThemePreferenceKeys.AMOLED_BLACK_ENABLED.default)
        assertEquals(defaults.useAlternativeIcon, ThemePreferenceKeys.USE_ALTERNATIVE_ICON.default)
        assertEquals(
            defaults.predictiveBackGestureEnabled,
            ThemePreferenceKeys.PREDICTIVE_BACK_GESTURE_ENABLED.default
        )
        assertEquals(defaults.manualColorEnabled, ThemePreferenceKeys.MANUAL_COLOR_ENABLED.default)
        assertEquals(defaults.manualSeedColor, ThemePreferenceKeys.MANUAL_SEED_COLOR.default)
        assertEquals(
            defaults.enableFloatingBottomBar,
            ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR.default
        )
        assertEquals(
            defaults.enableFloatingBottomBarBlur,
            ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR_BLUR.default
        )
        assertEquals(defaults.uiScalePercent, ThemePreferenceKeys.UI_SCALE_PERCENT.default)
    }

    @Test
    fun `findKey resolves exact typed keys and keeps module and theme registries disjoint`() {
        for (key in ThemePreferenceKeys.allKeys) {
            assertSame(key, ThemePreferenceKeys.findKey(key.name))
            assertEquals(key.default, ThemePreferenceKeys.defaultValueOf(key.name))
            assertNull(
                "Theme key ${key.name} must not leak into PreferenceKeys",
                PreferenceKeys.findKey(key.name)
            )
        }

        val overlap = PreferenceKeys.allKeyNames intersect ThemePreferenceKeys.allKeyNames
        assertTrue("PreferenceKeys and ThemePreferenceKeys must be disjoint: $overlap", overlap.isEmpty())

        assertSame(
            PreferenceKeys.DISABLE_FLAG_SECURE,
            PreferenceKeys.findKey(PreferenceKeys.DISABLE_FLAG_SECURE.name)
        )
        assertSame(
            PreferenceKeys.LOG_LEVEL,
            PreferenceKeys.findKey(PreferenceKeys.LOG_LEVEL.name)
        )
        assertSame(
            PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE,
            PreferenceKeys.findKey(PreferenceKeys.LAUNCHER_ICON_SCALE_VALUE.name)
        )
        assertSame(
            PreferenceKeys.DEVICE_DISGUISE_MODEL,
            PreferenceKeys.findKey(PreferenceKeys.DEVICE_DISGUISE_MODEL.name)
        )
        assertNull(PreferenceKeys.findKey("unregistered_key"))
        assertNull(ThemePreferenceKeys.findKey("unregistered_key"))
    }

    private fun locateAppDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            if (File(dir, "src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt").isFile) {
                return dir
            }
            val nested = File(dir, "app")
            if (File(nested, "src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt").isFile) {
                return nested
            }
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate the app module directory from ${System.getProperty("user.dir")}")
    }
}
