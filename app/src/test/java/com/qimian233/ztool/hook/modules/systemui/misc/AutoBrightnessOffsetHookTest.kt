package com.qimian233.ztool.hook.modules.systemui.misc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBrightnessOffsetHookTest {

    @Test
    fun normalizePercentSnapsToStepAndClamps() {
        assertEquals(0, AutoBrightnessOffsetPolicy.normalizePercent(0))
        assertEquals(20, AutoBrightnessOffsetPolicy.normalizePercent(18))
        assertEquals(-20, AutoBrightnessOffsetPolicy.normalizePercent(-18))
        assertEquals(100, AutoBrightnessOffsetPolicy.normalizePercent(150))
        assertEquals(-100, AutoBrightnessOffsetPolicy.normalizePercent(-150))
    }

    @Test
    fun percentToAdjustmentMapsLinearly() {
        assertEquals(0f, AutoBrightnessOffsetPolicy.percentToAdjustment(0), 1e-6f)
        assertEquals(0.25f, AutoBrightnessOffsetPolicy.percentToAdjustment(25), 1e-6f)
        assertEquals(-0.40f, AutoBrightnessOffsetPolicy.percentToAdjustment(-40), 1e-6f)
        assertEquals(1.0f, AutoBrightnessOffsetPolicy.percentToAdjustment(120), 1e-6f)
        assertEquals(-1.0f, AutoBrightnessOffsetPolicy.percentToAdjustment(-120), 1e-6f)
    }

    @Test
    fun computeWriteValueNudgesEqualPersistedValueWhenForcedDistinct() {
        val nudgedMid = AutoBrightnessOffsetPolicy.computeWriteValue(0.2f, 0.2f, forceDistinct = true)
        assertNotEquals(0.2f, nudgedMid)
        assertEquals(0.2f, nudgedMid, 1e-3f)

        val nudgedTop = AutoBrightnessOffsetPolicy.computeWriteValue(1.0f, 1.0f, forceDistinct = true)
        assertTrue(nudgedTop < 1.0f && nudgedTop >= 0.999f)

        val nudgedBottom = AutoBrightnessOffsetPolicy.computeWriteValue(-1.0f, -1.0f, forceDistinct = true)
        assertTrue(nudgedBottom > -1.0f && nudgedBottom <= -0.999f)
    }

    @Test
    fun adjSettingChangedRestoresAfterShortTermReset() {
        val action = AutoBrightnessOffsetPolicy.decideOnAdjSettingChanged(
            enabled = true,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = 0f,
            lastAppliedAdj = 0.25f,
            nowUptimeMs = 10_000L,
            lastSelfWriteUptimeMs = 1_000L,
            lastUserSliderTouchUptimeMs = 1_000L
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Apply(0.25f, managed = true), action)
    }

    @Test
    fun adjSettingChangedPreservesManualSliderOverride() {
        val action = AutoBrightnessOffsetPolicy.decideOnAdjSettingChanged(
            enabled = true,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = -0.35f,
            lastAppliedAdj = 0.25f,
            nowUptimeMs = 10_000L,
            lastSelfWriteUptimeMs = 1_000L,
            lastUserSliderTouchUptimeMs = 9_900L
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Ignore, action)
    }

    @Test
    fun adjSettingChangedRespectsRecentSliderTouchEvenAtZero() {
        val action = AutoBrightnessOffsetPolicy.decideOnAdjSettingChanged(
            enabled = true,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = 0f,
            lastAppliedAdj = 0.25f,
            nowUptimeMs = 10_000L,
            lastSelfWriteUptimeMs = 1_000L,
            lastUserSliderTouchUptimeMs = 9_500L
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Ignore, action)
    }

    @Test
    fun adjSettingChangedIgnoresSelfWriteEcho() {
        val action = AutoBrightnessOffsetPolicy.decideOnAdjSettingChanged(
            enabled = true,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = 0.2501f,
            lastAppliedAdj = 0.2501f,
            nowUptimeMs = 1_100L,
            lastSelfWriteUptimeMs = 1_000L,
            lastUserSliderTouchUptimeMs = 0L
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Ignore, action)
    }

    @Test
    fun preferenceDisabledResetsOnlyWhenHoldingHookManagedValue() {
        val resetAction = AutoBrightnessOffsetPolicy.decideOnPreferenceChanged(
            enabled = false,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = 0.25f,
            wasManaged = true,
            lastAppliedAdj = 0.25f
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Apply(0f, managed = false), resetAction)

        val preserveUserAction = AutoBrightnessOffsetPolicy.decideOnPreferenceChanged(
            enabled = false,
            targetAdj = 0.25f,
            autoBrightnessOn = true,
            currentAdj = -0.50f,
            wasManaged = true,
            lastAppliedAdj = 0.25f
        )
        assertEquals(AutoBrightnessOffsetPolicy.Action.Ignore, preserveUserAction)
    }
}
