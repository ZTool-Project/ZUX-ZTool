package com.qimian233.ztool.ui.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ZToolWindowLayoutTest {

    @Test
    fun `resolveWindowTier maps exact breakpoints`() {
        assertEquals(Tier.Narrow, resolveWindowTier(320.dp))
        assertEquals(Tier.Narrow, resolveWindowTier(360.dp))
        assertEquals(Tier.Narrow, resolveWindowTier(399.9.dp))

        assertEquals(Tier.Compact, resolveWindowTier(400.dp))
        assertEquals(Tier.Compact, resolveWindowTier(412.dp))
        assertEquals(Tier.Compact, resolveWindowTier(599.9.dp))

        assertEquals(Tier.Medium, resolveWindowTier(600.dp))
        assertEquals(Tier.Medium, resolveWindowTier(839.9.dp))

        assertEquals(Tier.Expanded, resolveWindowTier(840.dp))
        assertEquals(Tier.Expanded, resolveWindowTier(1280.dp))
    }

    @Test
    fun `resolveWindowTierWithHysteresis holds tier inside deadband`() {
        assertEquals(Tier.Narrow, resolveWindowTierWithHysteresis(404.dp, Tier.Narrow, 16.dp))
        assertEquals(Tier.Compact, resolveWindowTierWithHysteresis(408.dp, Tier.Narrow, 16.dp))

        assertEquals(Tier.Compact, resolveWindowTierWithHysteresis(394.dp, Tier.Compact, 16.dp))
        assertEquals(Tier.Narrow, resolveWindowTierWithHysteresis(391.dp, Tier.Compact, 16.dp))

        assertEquals(Tier.Compact, resolveWindowTierWithHysteresis(605.dp, Tier.Compact, 16.dp))
        assertEquals(Tier.Medium, resolveWindowTierWithHysteresis(608.dp, Tier.Compact, 16.dp))

        assertEquals(Tier.Medium, resolveWindowTierWithHysteresis(595.dp, Tier.Medium, 16.dp))
        assertEquals(Tier.Compact, resolveWindowTierWithHysteresis(591.dp, Tier.Medium, 16.dp))

        assertEquals(Tier.Medium, resolveWindowTierWithHysteresis(845.dp, Tier.Medium, 16.dp))
        assertEquals(Tier.Expanded, resolveWindowTierWithHysteresis(848.dp, Tier.Medium, 16.dp))

        assertEquals(Tier.Expanded, resolveWindowTierWithHysteresis(834.dp, Tier.Expanded, 16.dp))
        assertEquals(Tier.Medium, resolveWindowTierWithHysteresis(831.dp, Tier.Expanded, 16.dp))
    }

    @Test
    fun `layout specs match tier tokens and reuse singleton instances`() {
        val narrow = ZToolLayoutSpec.forTier(Tier.Narrow)
        assertEquals(12.dp, narrow.pageHorizontalPadding)
        assertEquals(16.dp, narrow.rowHorizontalPadding)
        assertFalse(narrow.showLeadingIcon)
        assertTrue(narrow.summaryFullWidth)
        assertTrue(narrow.popupFieldStacked)
        assertEquals(Dp.Unspecified, narrow.contentMaxWidth)
        assertSame(narrow, ZToolLayoutSpec.forTier(Tier.Narrow))

        val compact = ZToolLayoutSpec.forTier(Tier.Compact)
        assertEquals(16.dp, compact.pageHorizontalPadding)
        assertEquals(16.dp, compact.rowHorizontalPadding)
        assertTrue(compact.showLeadingIcon)
        assertFalse(compact.summaryFullWidth)
        assertTrue(compact.popupFieldStacked)
        assertEquals(Dp.Unspecified, compact.contentMaxWidth)
        assertSame(compact, ZToolLayoutSpec.forTier(Tier.Compact))

        val medium = ZToolLayoutSpec.forTier(Tier.Medium)
        assertEquals(24.dp, medium.pageHorizontalPadding)
        assertEquals(24.dp, medium.rowHorizontalPadding)
        assertTrue(medium.showLeadingIcon)
        assertFalse(medium.summaryFullWidth)
        assertFalse(medium.popupFieldStacked)
        assertEquals(Dp.Unspecified, medium.contentMaxWidth)
        assertSame(medium, ZToolLayoutSpec.forTier(Tier.Medium))

        val expanded = ZToolLayoutSpec.forTier(Tier.Expanded)
        assertEquals(32.dp, expanded.pageHorizontalPadding)
        assertEquals(24.dp, expanded.rowHorizontalPadding)
        assertTrue(expanded.showLeadingIcon)
        assertFalse(expanded.summaryFullWidth)
        assertFalse(expanded.popupFieldStacked)
        assertEquals(760.dp, expanded.contentMaxWidth)
        assertSame(expanded, ZToolLayoutSpec.forTier(Tier.Expanded))
    }
}
