package com.qimian233.ztool.hook.modules.launcher.misc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class LauncherShareAppSupportTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `resolveShareFileName formats valid Chinese, English, spaced, and dotted names`() {
        assertEquals(
            "微信_8.0.50.apk",
            resolveShareFileName("微信", "8.0.50", 2680L, "apk")
        )
        assertEquals(
            "Clash.Meta_2.11.5 (arm64).apks",
            resolveShareFileName("Clash.Meta", "2.11.5 (arm64)", 21105L, "apks")
        )
        assertEquals(
            "My App_1.0-beta_2.apk",
            resolveShareFileName("  My App  ", " 1.0-beta_2 ", 10L, "apk")
        )
    }

    @Test
    fun `resolveShareFileName falls back to base when app name is missing or illegal`() {
        assertEquals("base.apk", resolveShareFileName(null, "1.0", 1L, "apk"))
        assertEquals("base.apk", resolveShareFileName("   ", "1.0", 1L, "apk"))
        assertEquals("base.apks", resolveShareFileName("", "1.0", 1L, "apks"))
        assertEquals("base.apk", resolveShareFileName(".", "1.0", 1L, "apk"))
        assertEquals("base.apk", resolveShareFileName("..", "1.0", 1L, "apk"))
        assertEquals("base.apk", resolveShareFileName("app..name", "1.0", 1L, "apk"))

        val illegalChars = listOf("/", "\\", ":", "*", "?", "\"", "<", ">", "|", "\n", "\r", "\t", "\u0000", "\u007F")
        for (illegal in illegalChars) {
            assertEquals(
                "Illegal appName token should fall back to base.apk",
                "base.apk",
                resolveShareFileName("App${illegal}Name", "1.0", 1L, "apk")
            )
        }
    }

    @Test
    fun `resolveShareFileName falls back to versionCode when versionName is missing or illegal`() {
        assertEquals("WeChat_2680.apk", resolveShareFileName("WeChat", null, 2680L, "apk"))
        assertEquals("WeChat_2680.apk", resolveShareFileName("WeChat", "   ", 2680L, "apk"))
        assertEquals("WeChat_2680.apks", resolveShareFileName("WeChat", "1.0/beta", 2680L, "apks"))
        assertEquals("WeChat_2680.apk", resolveShareFileName("WeChat", "1.0\nbuild", 2680L, "apk"))
        assertEquals("WeChat_2680.apk", resolveShareFileName("WeChat", "..", 2680L, "apk"))
    }

    @Test
    fun `resolveShareFileName falls back to base when both versionName and versionCode fail`() {
        assertEquals("base.apk", resolveShareFileName("WeChat", null, null, "apk"))
        assertEquals("base.apks", resolveShareFileName("WeChat", "1.0:bad", null, "apks"))
        assertEquals("base.apk", resolveShareFileName("WeChat", "", -1L, "apk"))
    }

    @Test
    fun `resolveShareFileName falls back to base when UTF-8 length exceeds 255 bytes`() {
        val longName = "测".repeat(90)
        assertEquals("base.apk", resolveShareFileName(longName, "1.0.0", 1L, "apk"))
    }

    @Test
    fun `packApksArchive writes STORED ZIP entries and deduplicates duplicate names`() {
        val dir1 = tempFolder.newFolder("apk1")
        val dir2 = tempFolder.newFolder("apk2")

        val baseApk = dir1.resolve("base.apk").apply { writeBytes("base-apk-bytes".encodeToByteArray()) }
        val splitArm = dir1.resolve("split_config.arm64_v8a.apk").apply {
            writeBytes(ByteArray(128) { idx -> (idx * 3).toByte() })
        }
        val dupBase = dir2.resolve("base.apk").apply { writeBytes("dup-base-bytes".encodeToByteArray()) }

        val output = tempFolder.newFile("app.apks")
        packApksArchive(listOf(baseApk, splitArm, dupBase), output)

        ZipFile(output).use { zip ->
            val entries = zip.entries().toList()
            assertEquals(
                listOf("base.apk", "split_config.arm64_v8a.apk", "base_1.apk"),
                entries.map { it.name }
            )
            for (entry in entries) {
                assertEquals(ZipEntry.STORED, entry.method)
                assertEquals(entry.size, entry.compressedSize)
            }
            assertArrayEquals(
                baseApk.readBytes(),
                zip.getInputStream(zip.getEntry("base.apk")).readBytes()
            )
            assertArrayEquals(
                splitArm.readBytes(),
                zip.getInputStream(zip.getEntry("split_config.arm64_v8a.apk")).readBytes()
            )
            assertArrayEquals(
                dupBase.readBytes(),
                zip.getInputStream(zip.getEntry("base_1.apk")).readBytes()
            )
        }
    }
}
