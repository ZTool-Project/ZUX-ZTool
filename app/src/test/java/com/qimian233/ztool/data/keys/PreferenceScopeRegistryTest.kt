package com.qimian233.ztool.data.keys

import com.qimian233.ztool.data.features.FeatureCatalog
import com.qimian233.ztool.ui.components.scopeRestartLabelRes
import com.qimian233.ztool.utils.DirtyScopeStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/** Contract and behavior tests for [PreferenceKeys], [PreferenceScopeRegistry], and [DirtyScopeStore]. */
class PreferenceScopeRegistryTest {

    @Before
    @After
    fun resetStore() {
        DirtyScopeStore.clearAll()
    }

    @Test
    fun `every PreferenceKeys constant is self-registered with a ScopeRule and no raw constructors`() {
        val prefKeysSource = File(
            locateAppDir(),
            "src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt"
        ).readText()
        val rawCtorHits = Regex("""\b(?:BoolKey|IntKey|LongKey|FloatKey|StringKey)\(""").findAll(prefKeysSource)
            .map { it.value }
            .toList()
        assertTrue(
            "PreferenceKeys.kt must register keys via KeyGroup helpers, not raw *Key(...) constructors: $rawCtorHits",
            rawCtorHits.isEmpty()
        )

        val reflectedKeys = reflectPreferenceKeys(PreferenceKeys)
        assertTrue("Expected non-empty reflected PreferenceKeys", reflectedKeys.isNotEmpty())
        assertEquals(
            "Every PreferenceKey property on PreferenceKeys must appear in PreferenceKeys.allKeyNames",
            reflectedKeys.values.map { it.name }.toSet(),
            PreferenceKeys.allKeyNames
        )
        assertEquals(
            "PreferenceKeys.allKeys must have no duplicate names",
            PreferenceKeys.allKeys.size,
            PreferenceKeys.allKeyNames.size
        )
        assertEquals(
            "PreferenceScopeRegistry.rules must cover every PreferenceKeys entry",
            PreferenceKeys.allKeyNames,
            PreferenceScopeRegistry.rules.keys
        )
        for (key in reflectedKeys.values) {
            assertSame(key, PreferenceKeys.findKey(key.name))
            assertSame(key.scopeRule, PreferenceScopeRegistry.ruleFor(key.name))
        }
    }

    @Test
    fun `every concrete hook module target package is covered by PreferenceScopeRegistry`() {
        val appDir = locateAppDir()
        val modulesDir = File(appDir, "src/main/java/com/qimian233/ztool/hook/modules")
        val scopeByConst = reflectScopes()
        val scopeByPkg = scopeByConst.values.associateBy { it.packageName }
        val keyByConst = reflectPreferenceKeys(PreferenceKeys).mapValues { it.value.name }

        val violations = mutableListOf<String>()
        modulesDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relative = file.relativeTo(modulesDir).path.replace('\\', '/')
                if (relative.startsWith("zuiui/")) return@forEach
                val source = file.readText()
                if (Regex("""\babstract\s+class\b""").containsMatchIn(source)) return@forEach

                val moduleName = extractModuleName(source, keyByConst) ?: return@forEach
                if (moduleName == PreferenceKeys.TEST_HOOK.name) return@forEach
                val targetScopes = extractTargetScopes(source, scopeByConst, scopeByPkg)
                if (targetScopes.isEmpty()) {
                    violations += "$relative: could not parse target scopes"
                    return@forEach
                }

                val rule = PreferenceScopeRegistry.ruleFor(moduleName)
                if (rule == null) {
                    violations += "$relative: module '$moduleName' missing from PreferenceScopeRegistry"
                    return@forEach
                }
                if (rule is ScopeRule.UserManaged) return@forEach

                val possible = rule.possibleScopes(36) + rule.possibleScopes(37)
                val missing = targetScopes - possible
                if (missing.isNotEmpty()) {
                    violations += "$relative ($moduleName): missing scopes ${missing.map { it.packageName }}"
                }
            }

        assertTrue(
            "Hook/registry scope mismatches:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `every ScopeKeys constant is self-registered with a valid restart dialog label`() {
        val reflectedScopes = reflectScopes().values.toSet()
        assertEquals(
            "Every Scope property on ScopeKeys must be registered in ScopeKeys.all",
            reflectedScopes,
            ScopeKeys.all.toSet()
        )
        assertEquals(
            "ScopeKeys.all must not contain duplicate packages",
            ScopeKeys.all.size,
            ScopeKeys.all.map { it.packageName }.toSet().size
        )

        for (scope in ScopeKeys.all) {
            assertTrue("Blank packageName on $scope", scope.packageName.isNotBlank())
            assertNotEquals("Missing labelRes on ${scope.packageName}", 0, scope.labelRes)
            assertEquals(scope.labelRes, scopeRestartLabelRes(scope))
            assertSame(scope, ScopeKeys.findByPackage(scope.packageName))
        }

        val registryScopes = PreferenceScopeRegistry.rules.values
            .flatMap { it.possibleScopes(36) + it.possibleScopes(37) }
            .toSet()
        val catalogScopes = FeatureCatalog.cards.flatMap { it.scopes() }.toSet()
        val missing = (registryScopes + catalogScopes) - ScopeKeys.all.toSet()
        assertTrue(
            "Scopes referenced outside ScopeKeys.all: ${missing.map { it.packageName }}",
            missing.isEmpty()
        )
    }

    @Test
    fun `workModePortrait resolves desktop launcher only below Android 17`() {
        val pre17 = PreferenceScopeRegistry.resolveDirtyScopes(
            changedKeys = setOf(PreferenceKeys.WORK_MODE_PORTRAIT.name),
            before = emptyMap(),
            after = mapOf(PreferenceKeys.WORK_MODE_PORTRAIT.name to true),
            sdkInt = 36
        )
        assertEquals(
            setOf(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI, ScopeKeys.DESKTOP_LAUNCHER),
            pre17
        )

        val api37 = PreferenceScopeRegistry.resolveDirtyScopes(
            changedKeys = setOf(PreferenceKeys.WORK_MODE_PORTRAIT.name),
            before = emptyMap(),
            after = mapOf(PreferenceKeys.WORK_MODE_PORTRAIT.name to true),
            sdkInt = 37
        )
        assertEquals(setOf(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI), api37)
    }

    @Test
    fun `shadeWallpaperZoom resolves system_server only when continuous is involved`() {
        val followKey = PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW.name
        val modeKey = PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE.name

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(followKey),
                before = emptyMap(),
                after = mapOf(followKey to true),
                sdkInt = 37
            )
        )

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(followKey),
                before = mapOf(modeKey to WallpaperZoomModes.GESTURE_START),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                sdkInt = 37
            )
        )

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(modeKey),
                before = mapOf(followKey to true, modeKey to WallpaperZoomModes.CONTINUOUS),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                sdkInt = 37
            )
        )

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(modeKey),
                before = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.DISABLE),
                sdkInt = 37
            )
        )

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(modeKey),
                before = mapOf(followKey to false, modeKey to WallpaperZoomModes.CONTINUOUS),
                after = mapOf(followKey to false, modeKey to WallpaperZoomModes.GESTURE_START),
                sdkInt = 37
            )
        )

        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(followKey, modeKey),
                before = emptyMap(),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                sdkInt = 37
            )
        )
    }

    @Test
    fun `quickstepWallpaperZoom resolves system_server only when continuous is involved`() {
        val followKey = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name
        val modeKey = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.name

        assertEquals(
            setOf(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_SERVER),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(followKey),
                before = emptyMap(),
                after = mapOf(followKey to true),
                sdkInt = 37
            )
        )
        assertEquals(
            setOf(ScopeKeys.LAUNCHER),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(followKey),
                before = mapOf(modeKey to WallpaperZoomModes.GESTURE_START),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                sdkInt = 37
            )
        )
        assertEquals(
            setOf(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_SERVER),
            PreferenceScopeRegistry.resolveDirtyScopes(
                changedKeys = setOf(modeKey),
                before = mapOf(followKey to true, modeKey to WallpaperZoomModes.GESTURE_START),
                after = mapOf(followKey to true, modeKey to WallpaperZoomModes.CONTINUOUS),
                sdkInt = 37
            )
        )
    }

    @Test
    fun `dirtyScopeStore accumulates, filters, and clears scopes cleanly`() {
        assertTrue(DirtyScopeStore.dirtyScopes.value.isEmpty())

        DirtyScopeStore.onPreferencesCommitted(
            changedKeys = setOf(
                PreferenceKeys.AUTO_CHECK_UPDATE.name,
                PreferenceKeys.ZUI_DIALOG_SKIN.name
            ),
            before = emptyMap(),
            after = mapOf(
                PreferenceKeys.AUTO_CHECK_UPDATE.name to false,
                PreferenceKeys.ZUI_DIALOG_SKIN.name to true
            ),
            sdkInt = 37
        )
        assertTrue(DirtyScopeStore.dirtyScopes.value.isEmpty())

        DirtyScopeStore.onPreferencesCommitted(
            changedKeys = setOf(PreferenceKeys.ALLOW_DISPLAY_DOLBY.name),
            before = emptyMap(),
            after = mapOf(PreferenceKeys.ALLOW_DISPLAY_DOLBY.name to true),
            sdkInt = 37
        )
        assertEquals(setOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI), DirtyScopeStore.dirtyScopes.value)
        assertEquals(
            setOf(ScopeKeys.SYSTEM_UI),
            DirtyScopeStore.dirtyScopesFor(listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER))
        )

        DirtyScopeStore.clearScopes(listOf(ScopeKeys.SYSTEM_UI))
        assertEquals(setOf(ScopeKeys.SETTINGS), DirtyScopeStore.dirtyScopes.value)
        assertFalse(ScopeKeys.SYSTEM_UI in DirtyScopeStore.dirtyScopes.value)
    }

    private fun extractModuleName(source: String, keyByConst: Map<String, String>): String? {
        val ctorRef = Regex(
            """:\s*(?:AppHookModule|SystemHookModule)\(\s*PreferenceKeys\.([A-Z0-9_]+)"""
        ).find(source)
        if (ctorRef != null) {
            val resolved = keyByConst[ctorRef.groupValues[1]]
            assertNotNull("Unknown PreferenceKeys constant in constructor: ${ctorRef.value}", resolved)
            return resolved
        }
        val match = Regex("""override\s+fun\s+getModuleName\(\)[^=\n]*=\s*(.+)""").find(source)
            ?: return null
        val expr = match.groupValues[1].trim()
        val keyRef = Regex("""PreferenceKeys\.([A-Z0-9_]+)\.name""").find(expr)
        if (keyRef != null) {
            val resolved = keyByConst[keyRef.groupValues[1]]
            assertNotNull("Unknown PreferenceKeys constant in $expr", resolved)
            return resolved
        }
        return Regex(""""([^"]+)"""").find(expr)?.groupValues[1]
    }

    private fun extractTargetScopes(
        source: String,
        scopeByConst: Map<String, Scope>,
        scopeByPkg: Map<String, Scope>
    ): Set<Scope> {
        val ctorApp = Regex(
            """:\s*AppHookModule\(\s*PreferenceKeys\.[A-Z0-9_]+\s*,([^)]+)\)"""
        ).find(source)
        if (ctorApp != null) {
            return Regex("""ScopeKeys\.([A-Z0-9_]+)""").findAll(ctorApp.groupValues[1])
                .mapNotNull { scopeByConst[it.groupValues[1]] }
                .toSet()
        }
        if (Regex(""":\s*SystemHookModule\(\s*PreferenceKeys\.[A-Z0-9_]+\s*\)""").containsMatchIn(source)) {
            return setOf(ScopeKeys.SYSTEM_SERVER)
        }

        val localConsts = mutableMapOf<String, Scope>()
        Regex("""val\s+([A-Z0-9_]+)\s*=\s*ScopeKeys\.([A-Z0-9_]+)\.packageName""")
            .findAll(source)
            .forEach { m ->
                scopeByConst[m.groupValues[2]]?.let { localConsts[m.groupValues[1]] = it }
            }
        Regex("""val\s+([A-Z0-9_]+)\s*=\s*"([^"]+)"""")
            .findAll(source)
            .forEach { m ->
                scopeByPkg[m.groupValues[2]]?.let { localConsts[m.groupValues[1]] = it }
            }

        val block = Regex(
            """override\s+fun\s+getTargetPackages\(\)[\s\S]*?(?=\n\s*(?:override|private|protected|fun|val|companion|\}|/\*\*))"""
        ).find(source)?.value ?: return emptySet()

        return buildSet {
            Regex("""ScopeKeys\.([A-Z0-9_]+)""").findAll(block)
                .mapNotNull { scopeByConst[it.groupValues[1]] }
                .forEach(::add)
            Regex(""""([^"]+)"""").findAll(block)
                .mapNotNull { scopeByPkg[it.groupValues[1]] }
                .forEach(::add)
            localConsts.forEach { (constName, scope) ->
                if (Regex("""\b$constName\b""").containsMatchIn(block)) {
                    add(scope)
                }
            }
        }
    }

    private fun reflectScopes(): Map<String, Scope> = buildMap {
        for (field in ScopeKeys::class.java.declaredFields) {
            if (Scope::class.java.isAssignableFrom(field.type) && Modifier.isStatic(field.modifiers)) {
                field.isAccessible = true
                put(field.name, field.get(null) as Scope)
            }
        }
    }

    private fun reflectPreferenceKeys(registry: PreferenceKeyRegistry): Map<String, PreferenceKey<*>> =
        buildMap {
            for (field in registry.javaClass.declaredFields) {
                if (
                    PreferenceKey::class.java.isAssignableFrom(field.type) &&
                    Modifier.isStatic(field.modifiers)
                ) {
                    field.isAccessible = true
                    put(field.name, field.get(null) as PreferenceKey<*>)
                }
            }
        }

    private fun locateAppDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            if (File(dir, "src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt").isFile) {
                return dir
            }
            val nested = File(dir, "app")
            if (File(nested, "src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt").isFile) {
                return nested
            }
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate the app module directory from ${System.getProperty("user.dir")}")
    }
}
