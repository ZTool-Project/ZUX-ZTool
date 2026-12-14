package com.qimian233.ztool.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class BiosSettingsTest {

    @Test
    fun snapSliderValue_clampsAndSnapsToDiscreteSteps() {
        assertEquals(0f, snapSliderValue(-10f, 0f..100f, steps = 9), 0.0001f)
        assertEquals(100f, snapSliderValue(150f, 0f..100f, steps = 9), 0.0001f)
        assertEquals(30f, snapSliderValue(28f, 0f..100f, steps = 9), 0.0001f)
        assertEquals(50f, snapSliderValue(54f, 0f..100f, steps = 9), 0.0001f)
    }

    @Test
    fun buildSliderBlocks_rendersQuantizedBlockBar() {
        assertEquals("░░░░░░░░░░", buildSliderBlocks(0f, 0f..100f, steps = 9, blockCount = 10))
        assertEquals("█████░░░░░", buildSliderBlocks(50f, 0f..100f, steps = 9, blockCount = 10))
        assertEquals("██████████", buildSliderBlocks(100f, 0f..100f, steps = 9, blockCount = 10))
    }

    @Test
    fun formatBiosColorHex_formatsUpperCaseArgb() {
        assertEquals("#FFAA0000", formatBiosColorHex(Color(0xFFAA0000)))
        assertEquals("#80FFFF55", formatBiosColorHex(Color(0x80FFFF55)))
    }
}
