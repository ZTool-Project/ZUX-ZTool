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
    fun `lazy format does not invoke resolver when placeholder is absent`() {
        var invoked = false
        val result = AboutDeviceRomFormatter.format("256 GB/512 GB") {
            invoked = true
            "120 GB"
        }
        assertFalse(invoked)
        assertEquals("256 GB/512 GB", result)
    }
}
