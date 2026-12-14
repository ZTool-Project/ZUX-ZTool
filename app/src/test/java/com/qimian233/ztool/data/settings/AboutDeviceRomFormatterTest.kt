package com.qimian233.ztool.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AboutDeviceRomFormatterTest {

    @Test
    fun `format replaces available variable without adding prefix`() {
        assertEquals(
            "120 GB/512 GB",
            AboutDeviceRomFormatter.format($$"${available}/512 GB", "120 GB")
        )
        assertEquals(
            "可用空间：120 GB/1 TB",
            AboutDeviceRomFormatter.format($$"可用空间：${available}/1 TB", "120 GB")
        )
    }

    @Test
    fun `format replaces multiple occurrences`() {
        assertEquals(
            "120 GB / 120 GB",
            AboutDeviceRomFormatter.format($$"${available} / ${available}", "120 GB")
        )
    }

    @Test
    fun `format leaves template unchanged when availableSpace is null or empty`() {
        val template = $$"${available}/512 GB"
        assertEquals(template, AboutDeviceRomFormatter.format(template, availableSpace = null))
        assertEquals(template, AboutDeviceRomFormatter.format(template, availableSpace = ""))
    }

    @Test
    fun `format replaces available_i18n independently and alongside available`() {
        assertEquals(
            "可用 120 GB/512 GB",
            AboutDeviceRomFormatter.format(
                template = $$"${available_i18n}/512 GB",
                availableSpace = "120 GB",
                availableSpaceI18n = "可用 120 GB"
            )
        )
        assertEquals(
            "可用 120 GB (120 GB)/512 GB",
            AboutDeviceRomFormatter.format(
                template = $$"${available_i18n} (${available})/512 GB",
                availableSpace = "120 GB",
                availableSpaceI18n = "可用 120 GB"
            )
        )
    }

    @Test
    fun `lazy format does not invoke resolver when placeholder is absent`() {
        var availCalls = 0
        var i18nCalls = 0
        val result = AboutDeviceRomFormatter.format(
            template = "256 GB/512 GB",
            resolveAvailableSpace = {
                availCalls++
                "120 GB"
            },
            resolveAvailableSpaceI18n = {
                i18nCalls++
                "可用 $it"
            }
        )
        assertEquals(0, availCalls)
        assertEquals(0, i18nCalls)
        assertEquals("256 GB/512 GB", result)
    }

    @Test
    fun `lazy format invokes base resolver once when both placeholders appear and skips i18n when only raw appears`() {
        var availCalls = 0
        var i18nCalls = 0
        val rawOnly = AboutDeviceRomFormatter.format(
            template = $$"${available}/512 GB",
            resolveAvailableSpace = {
                availCalls++
                "120 GB"
            },
            resolveAvailableSpaceI18n = {
                i18nCalls++
                "可用 $it"
            }
        )
        assertEquals("120 GB/512 GB", rawOnly)
        assertEquals(1, availCalls)
        assertEquals(0, i18nCalls)

        availCalls = 0
        i18nCalls = 0
        val both = AboutDeviceRomFormatter.format(
            template = $$"${available_i18n} (${available})/1 TB",
            resolveAvailableSpace = {
                availCalls++
                "120 GB"
            },
            resolveAvailableSpaceI18n = {
                i18nCalls++
                "可用 $it"
            }
        )
        assertEquals("可用 120 GB (120 GB)/1 TB", both)
        assertEquals(1, availCalls)
        assertEquals(1, i18nCalls)
    }
}
