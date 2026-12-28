package com.qimian233.ztool.hook.modules.systemui.qs

import android.widget.SeekBar
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SliderColorHookTest {

    @Suppress("unused", "UNUSED_PARAMETER")
    private class FakeToggleSlider {
        fun setSeekProgressBg(seekBar: SeekBar, bgColor: Int, progressColor: Int) = Unit
        fun setSeekProgressBg(seekBar: SeekBar, bgColor: Int, progressColor: Int, applyFilter: Boolean) = Unit
        fun setSeekProgressBg(seekBar: SeekBar, bgColor: Int) = Unit
        fun otherMethod(seekBar: SeekBar, bgColor: Int, progressColor: Int) = Unit
    }

    @Test
    fun `isSetSeekProgressBgMethod matches 3-arg and 4-arg overloads only`() {
        val methods = FakeToggleSlider::class.java.declaredMethods
        val matched = methods.filter(::isSetSeekProgressBgMethod)
        assertEquals(2, matched.size)
        assertEquals(setOf(3, 4), matched.map { it.parameterCount }.toSet())
    }

    @Test
    fun `rewriteSetSeekProgressBgArgs preserves track background and unifies progress color`() {
        val target = 0xFFADD8E6.toInt()
        val trackBg = 0x66000000
        val seekBarSentinel = "seekbar"

        val legacyArgs = rewriteSetSeekProgressBgArgs(
            listOf(seekBarSentinel, trackBg, 0xFFFF8800.toInt()),
            target
        )
        assertNotNull(legacyArgs)
        assertArrayEquals(arrayOf<Any?>(seekBarSentinel, trackBg, target), legacyArgs)

        val liquidHighlightArgs = rewriteSetSeekProgressBgArgs(
            listOf(seekBarSentinel, trackBg, 0xB3FFEE88.toInt(), true),
            target
        )
        assertNotNull(liquidHighlightArgs)
        assertArrayEquals(arrayOf<Any?>(seekBarSentinel, trackBg, target, false), liquidHighlightArgs)

        assertNull(rewriteSetSeekProgressBgArgs(listOf(seekBarSentinel, trackBg), target))
    }

    @Test
    fun `fillColorArray updates gradient array idempotently`() {
        val target = 0xFFADD8E6.toInt()
        val colors = intArrayOf(-6773505, -2170625)

        assertTrue(fillColorArray(colors, target))
        assertArrayEquals(intArrayOf(target, target), colors)
        assertFalse(fillColorArray(colors, target))
    }

    @Test
    fun `isDisabledStateSet identifies negative state_enabled only`() {
        assertTrue(isDisabledStateSet(intArrayOf(-android.R.attr.state_enabled)))
        assertFalse(isDisabledStateSet(intArrayOf(android.R.attr.state_enabled)))
        assertFalse(isDisabledStateSet(intArrayOf()))
        assertFalse(isDisabledStateSet(null))
    }
}
