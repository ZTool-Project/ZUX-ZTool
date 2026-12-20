package com.qimian233.ztool

import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.search.SearchIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contract checks keeping co-located [com.qimian233.ztool.search.ScreenCatalog] declarations,
 * [SearchIndex], and screen UI rendering synchronized without duplicate registries.
 */
class SearchIndexConsistencyTest {

    private val appDir: File = locateAppDir()

    private val uiFiles: List<Pair<File, String>> by lazy {
        val screensDir = File(appDir, "src/main/java/com/qimian233/ztool/screens")
        val uiDir = File(appDir, "src/main/java/com/qimian233/ztool/ui")
        (screensDir.walkTopDown() + uiDir.walkTopDown())
            .filter { it.isFile && it.extension == "kt" }
            .map { it to it.readText() }
            .toList()
    }

    @Test
    fun `SearchIndex aggregates unique entries, valid parents, feature cards, and registered prefKeys`() {
        val entries = SearchIndex.all
        assertTrue("Expected non-empty SearchIndex.all", entries.isNotEmpty())

        val ids = entries.map { it.id }
        val duplicates = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue("Duplicate SearchEntry ids in SearchIndex.all: $duplicates", duplicates.isEmpty())

        val cardDestinations = entries
            .filter { it.isFeatureCard }
            .mapNotNull { it.featureDestination }
            .toSet()
        assertEquals(
            "Every FeatureDestination must be projected into SearchIndex.all",
            FeatureDestination.entries.toSet(),
            cardDestinations
        )

        val seenPrefKeys = HashMap<String, String>()
        for (entry in entries) {
            assertSame(entry, SearchIndex.byId(entry.id))
            val parentKey = entry.parentKey
            if (parentKey != null) {
                val parent = SearchIndex.byId(parentKey)
                assertNotNull("Entry '${entry.id}' references missing parentKey '$parentKey'", parent)
                assertEquals(
                    "Entry '${entry.id}' and parent '$parentKey' must live on the same route",
                    entry.route,
                    parent!!.route
                )
                assertEquals(
                    "Entry '${entry.id}' parentTitleRes must match parent '$parentKey' titleRes",
                    parent.titleRes,
                    entry.parentTitleRes
                )
            }
            val pref = entry.prefKey
            if (pref != null) {
                val registered = PreferenceKeys.findKey(pref.name) ?: ThemePreferenceKeys.findKey(pref.name)
                assertSame("Unregistered prefKey '${pref.name}' on '${entry.id}'", pref, registered)
                val previous = seenPrefKeys.put(pref.name, entry.id)
                assertTrue(
                    "PreferenceKey '${pref.name}' bound to multiple SearchEntries: '$previous' and '${entry.id}'",
                    previous == null
                )
            }
        }
    }

    @Test
    fun `every ScreenCatalog object in UI sources is registered in SearchIndex and all its rows are rendered`() {
        val registeredNames = SearchIndex.catalogs.map { it.javaClass.simpleName }.toSet()
        val declaredCatalogs = mutableMapOf<String, List<String>>()

        for ((_, source) in uiFiles) {
            CATALOG_HEADER_REGEX.findAll(source).forEach { headerMatch ->
                val catalogName = headerMatch.groupValues[1]
                val bodyStart = source.indexOf('{', headerMatch.range.last)
                if (bodyStart < 0) return@forEach
                var depth = 1
                var p = bodyStart + 1
                while (p < source.length && depth > 0) {
                    if (source[p] == '{') depth++ else if (source[p] == '}') depth--
                    p++
                }
                val catalogBody = source.substring(bodyStart + 1, p - 1)
                val props = CATALOG_PROP_REGEX.findAll(catalogBody)
                    .map { it.groupValues[1] }
                    .toList()
                declaredCatalogs[catalogName] = props
            }
        }

        assertEquals(
            "Every declared ScreenCatalog object must be registered in SearchIndex.catalogs",
            declaredCatalogs.keys,
            registeredNames
        )

        val combinedUiText = uiFiles.joinToString("\n") { it.second }
        val unrendered = mutableListOf<String>()
        for ((catalogName, props) in declaredCatalogs) {
            for (prop in props) {
                if (!Regex("""\b${Regex.escape(catalogName)}\.${Regex.escape(prop)}\b""").containsMatchIn(combinedUiText)) {
                    unrendered += "$catalogName.$prop"
                }
            }
        }
        assertTrue(
            "ScreenCatalog entries declared but never rendered in UI: $unrendered",
            unrendered.isEmpty()
        )
    }

    @Test
    fun `every raw literal key in screens and shared UI is either exempt or indexed`() {
        val unindexed = uiFiles
            .flatMap { (file, text) ->
                RAW_KEY_REGEX.findAll(text).map { file.name to it.groupValues[2] }
            }
            .filterNot { (_, key) -> key.startsWith(EXEMPT_PREFIX) }
            .filterNot { (_, key) -> key.startsWith(HOME_PREFIX) }
            .filterNot { (_, key) -> key.startsWith(DYN_PREFIX) }
            .filterNot { (_, key) -> SUB_ROW_SUFFIXES.any { sfx -> key.endsWith(sfx) } }
            .filterNot { (_, key) -> SearchIndex.byId(key) != null }

        assertTrue(
            "Raw literal keys missing from SearchIndex (declare a ScreenCatalog entry or use the " +
                "$EXEMPT_PREFIX prefix for decorative rows): $unindexed",
            unindexed.isEmpty()
        )
    }

    private companion object {
        const val EXEMPT_PREFIX = "deco_"
        const val HOME_PREFIX = "home_"
        const val DYN_PREFIX = "dyn_"
        val SUB_ROW_SUFFIXES = listOf("_input", "_config", "_picker")
        val RAW_KEY_REGEX = Regex("""\b(key|highlightKey)\s*=\s*"([a-zA-Z0-9_]+)"""")
        val CATALOG_HEADER_REGEX = Regex("""\bobject\s+(\w+)\s*:\s*ScreenCatalog\s*\(""")
        val CATALOG_PROP_REGEX = Regex("""\bval\s+([A-Z0-9_]+)\s*=\s*(?:row|prefRow)\s*\(""")

        fun locateAppDir(): File {
            var dir = File(System.getProperty("user.dir") ?: ".")
            repeat(4) {
                if (File(dir, "src/main/java/com/qimian233/ztool/search/SearchIndex.kt").isFile) {
                    return dir
                }
                val nested = File(dir, "app")
                if (File(nested, "src/main/java/com/qimian233/ztool/search/SearchIndex.kt").isFile) {
                    return nested
                }
                dir = dir.parentFile ?: return@repeat
            }
            error("Could not locate the app module directory from ${System.getProperty("user.dir")}")
        }
    }
}
