package com.qimian233.ztool.data.health

import com.qimian233.ztool.data.keys.PreferenceKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.search.SearchIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/** Contract and counting-rule tests for [HookHealthEvaluator]. */
class HookHealthEvaluatorTest {

    @Test
    fun `every registered HookManager module key is covered by HookHealthEvaluator`() {
        val appDir = locateAppDir()
        val hookManagerFile = File(appDir, "src/main/java/com/qimian233/ztool/hook/base/HookManager.kt")
        val hookManagerSource = hookManagerFile.readText(Charsets.UTF_8)
        val keyNameByConst = reflectPreferenceKeyNames()

        val importsByAlias = LinkedHashMap<String, String>()
        Regex("""^import\s+([\w.]+)(?:\s+as\s+(\w+))?""", RegexOption.MULTILINE)
            .findAll(hookManagerSource)
            .forEach { m ->
                val fqcn = m.groupValues[1]
                val alias = m.groupValues[2].ifBlank { fqcn.substringAfterLast('.') }
                importsByAlias[alias] = fqcn
            }

        val registeredClasses = Regex("""registerHookModule\((\w+)\(\)\)""")
            .findAll(hookManagerSource)
            .map { it.groupValues[1] }
            .toList()
        assertTrue("Expected HookManager to register modules", registeredClasses.size >= 180)

        val hookDir = File(appDir, "src/main/java/com/qimian233/ztool/hook")
        val sourceByFqcn = LinkedHashMap<String, String>()
        hookDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText(Charsets.UTF_8)
                val pkg = Regex("""^package\s+([\w.]+)""", RegexOption.MULTILINE)
                    .find(text)?.groupValues?.get(1) ?: return@forEach
                Regex("""\b(?:abstract\s+|open\s+)?class\s+(\w+)""").findAll(text).forEach { cm ->
                    sourceByFqcn["$pkg.${cm.groupValues[1]}"] = text
                }
            }

        val registeredModuleKeys = LinkedHashSet<String>()
        val hookClassesByModuleKey = LinkedHashMap<String, MutableList<String>>()
        for (alias in registeredClasses) {
            val fqcn = importsByAlias[alias]
                ?: error("Missing import for registered hook '$alias' in HookManager.kt")
            val source = sourceByFqcn[fqcn]
                ?: error("Missing Kotlin source for registered hook '$fqcn'")
            val simpleName = fqcn.substringAfterLast('.')
            val moduleKey = extractModuleName(simpleName, source, keyNameByConst)
                ?: error("Could not extract moduleKey from '$fqcn'")
            registeredModuleKeys.add(moduleKey)
            hookClassesByModuleKey.getOrPut(moduleKey) { ArrayList() }.add(simpleName)
        }

        val expectedUiKeys = registeredModuleKeys - HookHealthEvaluator.IGNORED_NON_UI_MODULE_KEYS
        val evaluatorKeys = HookHealthEvaluator.features.flatMap { it.moduleKeys }.toSet()

        val missingInEvaluator = (expectedUiKeys - evaluatorKeys).sorted()
        val missingInHookManager = (evaluatorKeys - registeredModuleKeys).sorted()
        val ignoredButInEvaluator = (
            evaluatorKeys intersect registeredModuleKeys intersect
                HookHealthEvaluator.IGNORED_NON_UI_MODULE_KEYS
            ).sorted()

        if (missingInEvaluator.isNotEmpty() ||
            missingInHookManager.isNotEmpty() ||
            ignoredButInEvaluator.isNotEmpty()
        ) {
            val report = buildString {
                appendLine("HookHealthEvaluator and HookManager moduleKey sets are out of sync:")
                if (missingInEvaluator.isNotEmpty()) {
                    appendLine(
                        "  Missing in HookHealthEvaluator (${missingInEvaluator.size}) — " +
                            "registered in HookManager.kt but not covered by HookHealthEvaluator.features " +
                            "or IGNORED_NON_UI_MODULE_KEYS:"
                    )
                    missingInEvaluator.forEach { key ->
                        val classes = hookClassesByModuleKey[key].orEmpty().distinct().joinToString(", ")
                        appendLine(if (classes.isNotEmpty()) "    - $key ($classes)" else "    - $key")
                    }
                }
                if (missingInHookManager.isNotEmpty()) {
                    appendLine(
                        "  Missing in HookManager (${missingInHookManager.size}) — " +
                            "present in HookHealthEvaluator.features but not registered in HookManager.kt:"
                    )
                    missingInHookManager.forEach { key ->
                        appendLine("    - $key")
                    }
                }
                if (ignoredButInEvaluator.isNotEmpty()) {
                    appendLine(
                        "  In both IGNORED_NON_UI_MODULE_KEYS and HookHealthEvaluator.features " +
                            "(${ignoredButInEvaluator.size}):"
                    )
                    ignoredButInEvaluator.forEach { key ->
                        val classes = hookClassesByModuleKey[key].orEmpty().distinct().joinToString(", ")
                        appendLine(if (classes.isNotEmpty()) "    - $key ($classes)" else "    - $key")
                    }
                }
            }
            fail(report.trimEnd())
        }
    }

    @Test
    fun `every UI row emitted by HookHealthEvaluator exists in SearchIndex`() {
        val allTruePrefs = LinkedHashMap<String, Any?>()
        PreferenceKeys.booleanKeys.forEach { allTruePrefs[it.name] = true }

        val allFalseStylePrefs = LinkedHashMap<String, Any?>(allTruePrefs).apply {
            put(PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK.name, false)
            put(PreferenceKeys.ZUI_PHONE_POWER_MENU.name, false)
            put(PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD.name, false)
        }
        val phonePowerPrefs = LinkedHashMap<String, Any?>(allTruePrefs).apply {
            put(PreferenceKeys.AOSP_POWER_MENU.name, false)
            put(PreferenceKeys.ZUI_PHONE_POWER_MENU.name, true)
        }

        val emittedRowIds = LinkedHashSet<String>()
        for (raw in listOf(allTruePrefs, allFalseStylePrefs, phonePowerPrefs)) {
            val snapshot = HookPrefSnapshot(raw)
            for (feature in HookHealthEvaluator.features) {
                emittedRowIds.addAll(feature.activeUiRowIds(snapshot, 37))
            }
        }

        assertTrue("Expected non-empty emitted UI row IDs", emittedRowIds.isNotEmpty())
        val missingFromSearchIndex = emittedRowIds.filter { SearchIndex.byId(it) == null }.sorted()
        if (missingFromSearchIndex.isNotEmpty()) {
            fail(
                buildString {
                    appendLine(
                        "UI row IDs emitted by HookHealthEvaluator but missing from SearchIndex " +
                            "(${missingFromSearchIndex.size}):"
                    )
                    missingFromSearchIndex.forEach { rowId ->
                        appendLine("  - $rowId")
                    }
                }.trimEnd()
            )
        }
    }

    @Test
    fun `disabled feature errors are ignored and turning switch off clears errorCount`() {
        val record = makeError(
            moduleKey = PreferenceKeys.KEEP_ROTATION.name,
            hookClass = "com.qimian233.ztool.hook.modules.systemframework.KeepRotation",
            processName = "system_server"
        )

        val enabledState = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(PreferenceKeys.KEEP_ROTATION.name to true),
            records = listOf(record),
            sdkInt = 37
        )
        assertEquals(1, enabledState.summary.errorCount)
        assertEquals(1, enabledState.abnormalFeatures.size)
        assertEquals(PreferenceKeys.KEEP_ROTATION.name, enabledState.abnormalFeatures.single().featureId)
        assertTrue(PreferenceKeys.KEEP_ROTATION.name in enabledState.uiRowErrors)

        val disabledState = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(PreferenceKeys.KEEP_ROTATION.name to false),
            records = listOf(record),
            sdkInt = 37
        )
        assertEquals(0, disabledState.summary.errorCount)
        assertTrue(disabledState.abnormalFeatures.isEmpty())
        assertFalse(PreferenceKeys.KEEP_ROTATION.name in disabledState.uiRowErrors)
    }

    @Test
    fun `multi-process failure for same feature counts once in summary and lists all records`() {
        val records = listOf(
            makeError(
                moduleKey = PreferenceKeys.WORK_MODE_PORTRAIT.name,
                hookClass = "com.qimian233.ztool.hook.modules.systemframework.WorkModePortrait",
                processName = "system_server"
            ),
            makeError(
                moduleKey = PreferenceKeys.WORK_MODE_PORTRAIT.name,
                hookClass = "com.qimian233.ztool.hook.modules.systemui.PcTaskbarCompactControls",
                processName = "com.android.systemui"
            ),
            makeError(
                moduleKey = PreferenceKeys.WORK_MODE_PORTRAIT.name,
                hookClass = "com.qimian233.ztool.hook.modules.desktoplauncher.WorkDesktopPortrait",
                processName = "com.zui.desktoplauncher"
            )
        )
        val state = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(PreferenceKeys.WORK_MODE_PORTRAIT.name to true),
            records = records,
            sdkInt = 37
        )
        assertEquals(1, state.summary.errorCount)
        assertEquals(1, state.abnormalFeatures.size)
        assertEquals(3, state.abnormalFeatures.single().records.size)
        assertEquals(3, state.uiRowErrors[PreferenceKeys.WORK_MODE_PORTRAIT.name]?.size)
    }

    @Test
    fun `umbrella hook highlights only the active member switch rows`() {
        val clockError = makeError(
            moduleKey = PreferenceKeys.CUSTOM_STATUSBAR_CLOCK.name,
            hookClass = "com.qimian233.ztool.hook.modules.systemui.statusbar.SystemUIClockHook",
            processName = "com.android.systemui"
        )
        val state = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(
                PreferenceKeys.STATUSBAR_DISPLAY_SECONDS.name to true,
                PreferenceKeys.CUSTOM_STATUSBAR_CLOCK.name to false
            ),
            records = listOf(clockError),
            sdkInt = 37
        )
        assertEquals(1, state.summary.errorCount)
        assertEquals(
            listOf(PreferenceKeys.STATUSBAR_DISPLAY_SECONDS.name),
            state.abnormalFeatures.single().activeRowIds
        )
        assertTrue(PreferenceKeys.STATUSBAR_DISPLAY_SECONDS.name in state.uiRowErrors)
        assertFalse(PreferenceKeys.CUSTOM_STATUSBAR_CLOCK.name in state.uiRowErrors)
    }

    @Test
    fun `charge watts dropdown maps active watt hook to single dropdown row`() {
        val handshakeErr = makeError(
            moduleKey = PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name,
            hookClass = "com.qimian233.ztool.hook.modules.systemui.keyguard.SystemUIChargeWattsHook",
            processName = "com.android.systemui"
        )
        val realWattsState = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(
                PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name to false,
                PreferenceKeys.SYSTEMUI_REAL_WATTS.name to true
            ),
            records = listOf(handshakeErr),
            sdkInt = 37
        )
        assertEquals(0, realWattsState.summary.errorCount)

        val handshakeState = HookHealthEvaluator.evaluate(
            rawPreferences = mapOf(
                PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name to true,
                PreferenceKeys.SYSTEMUI_REAL_WATTS.name to false
            ),
            records = listOf(handshakeErr),
            sdkInt = 37
        )
        assertEquals(1, handshakeState.summary.errorCount)
        assertTrue(PreferenceKeys.CHARGE_WATTS_SELECTED_OPTION.name in handshakeState.uiRowErrors)
    }

    private fun makeError(
        moduleKey: String,
        hookClass: String,
        processName: String
    ): HookErrorRecord = HookErrorRecord(
        moduleKey = moduleKey,
        hookClass = hookClass,
        processName = processName,
        packageName = processName,
        stage = HookErrorRecord.STAGE_INIT,
        timestamp = 1_700_000_000_000L,
        exceptionClass = "HookInitError",
        message = "Target missing",
        stackTrace = "at $hookClass.init(Test.kt:1)",
        installedHooks = 0,
        errorCount = 1,
        moduleVersionCode = 1
    )

    private fun locateAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main").isDirectory) cwd else File(cwd, "app")
    }

    private fun reflectPreferenceKeyNames(): Map<String, String> = buildMap {
        for (field in PreferenceKeys::class.java.declaredFields) {
            if (PreferenceKey::class.java.isAssignableFrom(field.type) &&
                Modifier.isStatic(field.modifiers)
            ) {
                field.isAccessible = true
                val key = field.get(null) as PreferenceKey<*>
                put(field.name, key.name)
            }
        }
    }

    private fun extractModuleName(
        simpleName: String,
        source: String,
        keyNameByConst: Map<String, String>
    ): String? {
        Regex(
            """class\s+$simpleName\b[^{]*:\s*\w+\(\s*(?:moduleKey\s*=\s*)?PreferenceKeys\.([A-Z0-9_]+)"""
        ).find(source)?.groupValues?.get(1)?.let { constName ->
            return keyNameByConst[constName]
        }
        Regex(
            """override\s+fun\s+getModuleName\(\)[^{=]*(?:=|\{\s*return)\s*PreferenceKeys\.([A-Z0-9_]+)\.name"""
        ).find(source)?.groupValues?.get(1)?.let { constName ->
            return keyNameByConst[constName]
        }
        Regex(
            """override\s+fun\s+getModuleName\(\)[^{=]*(?:=|\{\s*return)\s*"([^"]+)""""
        ).find(source)?.groupValues?.get(1)?.let { literal ->
            return literal
        }
        return null
    }
}
