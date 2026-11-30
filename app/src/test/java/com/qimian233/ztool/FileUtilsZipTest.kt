package com.qimian233.ztool

import com.qimian233.ztool.utils.FileUtils
import com.qimian233.ztool.utils.LogExportOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile

/**
 * Covers the zip packaging used by the log export: the log directory keeps its
 * subdirectory structure and the generated system brief is appended at the archive root
 * without disturbing the directory content.
 */
class FileUtilsZipTest {

    @Test
    fun directoryContentAndExtraEntriesLandInOneZip() {
        val root = createTempDir()
        try {
            val sourceDir = File(root, "Log")
            File(sourceDir, "app").mkdirs()
            File(sourceDir, "lsposed").mkdirs()
            File(sourceDir, "app/example.log").writeText("app log", StandardCharsets.UTF_8)
            File(sourceDir, "lsposed/lspd.log").writeText("lsposed log", StandardCharsets.UTF_8)

            val outputZip = File(root, "logs.zip")
            val brief = "ZTool system brief"
            val success = FileUtils.createZipFromDirectory(
                sourceDir,
                outputZip,
                mapOf("system_brief.txt" to brief.toByteArray(StandardCharsets.UTF_8))
            )

            assertTrue("zip creation should succeed", success)
            ZipFile(outputZip).use { zip ->
                assertNotNull(zip.getEntry("app/example.log"))
                assertNotNull(zip.getEntry("lsposed/lspd.log"))
                val briefEntry = zip.getEntry("system_brief.txt")
                assertNotNull("system brief must be at the archive root", briefEntry)
                val content = zip.getInputStream(briefEntry).bufferedReader(StandardCharsets.UTF_8).readText()
                assertEquals(brief, content)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun missingSourceDirectoryFailsEvenWithExtraEntries() {
        val root = createTempDir()
        try {
            val outputZip = File(root, "logs.zip")
            val success = FileUtils.createZipFromDirectory(
                File(root, "does-not-exist"),
                outputZip,
                mapOf("system_brief.txt" to "brief".toByteArray(StandardCharsets.UTF_8))
            )

            assertTrue("a zip is only produced from an existing directory", !success)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun createZipFromEntriesPackagesOnlySelectedSubdirectoriesAndBrief() {
        val root = createTempDir()
        try {
            val appDir = File(root, "Log/app").apply { mkdirs() }
            val lsposedDir = File(root, "Log/lsposed").apply { mkdirs() }
            val logcatDir = File(root, "Log/logcat").apply { mkdirs() }
            File(appDir, "app.log").writeText("app log", StandardCharsets.UTF_8)
            File(lsposedDir, "lspd.log").writeText("lsposed log", StandardCharsets.UTF_8)
            File(logcatDir, "system_logcat.log").writeText("logcat dump", StandardCharsets.UTF_8)

            val outputZip = File(root, "selected.zip")
            val brief = "ZTool system brief"
            val success = FileUtils.createZipFromEntries(
                directories = mapOf("app" to appDir),
                outputZip = outputZip,
                extraEntries = mapOf("system_brief.txt" to brief.toByteArray(StandardCharsets.UTF_8))
            )

            assertTrue("selective zip creation should succeed", success)
            ZipFile(outputZip).use { zip ->
                assertNotNull(zip.getEntry("app/app.log"))
                assertNull("unselected lsposed dir must not be included", zip.getEntry("lsposed/lspd.log"))
                assertNull("unselected logcat dir must not be included", zip.getEntry("logcat/system_logcat.log"))
                val briefEntry = zip.getEntry("system_brief.txt")
                assertNotNull(briefEntry)
                val content = zip.getInputStream(briefEntry).bufferedReader(StandardCharsets.UTF_8).readText()
                assertEquals(brief, content)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun createZipFromEntriesSucceedsWithOnlyExtraEntries() {
        val root = createTempDir()
        try {
            val outputZip = File(root, "brief_only.zip")
            val brief = "brief only"
            val success = FileUtils.createZipFromEntries(
                directories = mapOf("app" to File(root, "missing_app")),
                outputZip = outputZip,
                extraEntries = mapOf("system_brief.txt" to brief.toByteArray(StandardCharsets.UTF_8))
            )

            assertTrue("zip with only system brief should succeed", success)
            ZipFile(outputZip).use { zip ->
                assertEquals(1, zip.size())
                val briefEntry = zip.getEntry("system_brief.txt")
                assertNotNull(briefEntry)
                assertEquals(
                    brief,
                    zip.getInputStream(briefEntry).bufferedReader(StandardCharsets.UTF_8).readText()
                )
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun createZipFromEntriesFailsAndDeletesZipWhenEmpty() {
        val root = createTempDir()
        try {
            val emptyDir = File(root, "Log/logcat").apply { mkdirs() }
            val outputZip = File(root, "empty.zip")
            val success = FileUtils.createZipFromEntries(
                directories = mapOf(
                    "logcat" to emptyDir,
                    "missing" to File(root, "missing")
                ),
                outputZip = outputZip,
                extraEntries = emptyMap()
            )

            assertFalse("zip with zero entries must fail", success)
            assertFalse("empty zip file must be deleted", outputZip.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun logExportOptionsDefaultsDisableLogcatOnly() {
        val defaults = LogExportOptions()
        assertTrue(defaults.includeAppLogs)
        assertTrue(defaults.includeLsposedLogs)
        assertTrue(defaults.includeSystemBrief)
        assertFalse(defaults.includeLogcat)
        assertTrue(defaults.hasAnySelected)

        val noneSelected = LogExportOptions(
            includeAppLogs = false,
            includeLsposedLogs = false,
            includeSystemBrief = false,
            includeLogcat = false
        )
        assertFalse(noneSelected.hasAnySelected)
    }

    private fun createTempDir(): File =
        File.createTempFile("ztool-zip-test", "").let { file ->
            file.delete()
            file.mkdirs()
            file
        }
}
