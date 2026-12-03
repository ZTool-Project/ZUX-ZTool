package com.qimian233.ztool.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZToolArgbColorTextFieldRowTest {

    @Test
    fun `resolveArgbColorFallbackText and ResetText prefer defaultColor when provided`() {
        assertEquals(
            "FF34C759",
            resolveArgbColorFallbackText(Color(0xFF34C759), "AABBCCDD")
        )
        assertEquals(
            "80112233",
            resolveArgbColorFallbackText(Color(0x80112233), null)
        )
        assertEquals(
            "00000000",
            resolveArgbColorFallbackText(Color.Transparent, "FFFFFFFF")
        )
        assertEquals(
            "FF34C759",
            resolveArgbColorResetText(Color(0xFF34C759), "AABBCCDD")
        )
        assertEquals(
            "00000000",
            resolveArgbColorResetText(Color.Transparent, "FFFFFFFF")
        )
    }

    @Test
    fun `resolveArgbColorFallbackText and ResetText normalize defaultText when defaultColor is null`() {
        assertEquals(
            "FF34C759",
            resolveArgbColorFallbackText(null, "34c759")
        )
        assertEquals(
            "BFADD8E6",
            resolveArgbColorFallbackText(null, "#bfadd8e6")
        )
        assertEquals(
            "FF34C759",
            resolveArgbColorResetText(null, "34c759")
        )
        assertEquals(
            "BFADD8E6",
            resolveArgbColorResetText(null, "#bfadd8e6")
        )
    }

    @Test
    fun `resolveArgbColorResetText falls back to 00000000 when both defaults are absent or invalid`() {
        assertNull(resolveArgbColorFallbackText(null, null))
        assertNull(resolveArgbColorFallbackText(null, "12345"))
        assertNull(resolveArgbColorFallbackText(null, ""))
        assertEquals("00000000", resolveArgbColorResetText(null, null))
        assertEquals("00000000", resolveArgbColorResetText(null, "12345"))
        assertEquals("00000000", resolveArgbColorResetText(null, ""))
    }
}
