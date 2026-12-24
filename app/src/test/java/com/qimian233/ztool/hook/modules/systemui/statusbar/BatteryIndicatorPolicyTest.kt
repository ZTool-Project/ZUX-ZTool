package com.qimian233.ztool.hook.modules.systemui.statusbar

import com.qimian233.ztool.data.keys.PreferenceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryIndicatorPolicyTest {

    @Test
    fun `master enabled flag controls renderer activation independently of sub-options`() {
        assertFalse(BatteryIndicatorOptions().enabled)
        assertTrue(BatteryIndicatorOptions(enabled = true).enabled)
        assertFalse(
            BatteryIndicatorOptions(
                enabled = false,
                externalPercent = true,
                chargingColor = true,
                percentBold = true,
                style = BatteryIndicatorStyle.IOS_STYLE
            ).enabled
        )
    }

    @Test
    fun `resolveMasterEnabled honors explicit flag and falls back to legacy sub-options`() {
        assertFalse(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = false,
                externalPercent = true,
                chargingColor = true,
                percentBold = true,
                style = BatteryIndicatorStyle.IOS_STYLE
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = true,
                externalPercent = false,
                chargingColor = false,
                percentBold = false,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED
            )
        )
        assertFalse(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = null,
                externalPercent = false,
                chargingColor = false,
                percentBold = false,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = null,
                externalPercent = true,
                chargingColor = false,
                percentBold = false,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = null,
                externalPercent = false,
                chargingColor = false,
                percentBold = false,
                style = BatteryIndicatorStyle.FRAMELESS
            )
        )
    }

    @Test
    fun `style fromPref parses valid values and degrades unknown values to default`() {
        assertEquals(BatteryIndicatorStyle.DEFAULT_FRAMED, BatteryIndicatorStyle.fromPref("default_framed"))
        assertEquals(BatteryIndicatorStyle.FRAMELESS, BatteryIndicatorStyle.fromPref("frameless"))
        assertEquals(BatteryIndicatorStyle.IOS_STYLE, BatteryIndicatorStyle.fromPref("ios_style"))
        assertEquals(BatteryIndicatorStyle.VERTICAL, BatteryIndicatorStyle.fromPref("vertical"))
        assertEquals(BatteryIndicatorStyle.RING, BatteryIndicatorStyle.fromPref("ring"))
        assertEquals(BatteryIndicatorStyle.PIE, BatteryIndicatorStyle.fromPref("pie"))
        assertEquals(BatteryIndicatorStyle.SEGMENTED, BatteryIndicatorStyle.fromPref("segmented"))
        assertEquals(BatteryIndicatorStyle.CAMERA_SEGMENTED, BatteryIndicatorStyle.fromPref("camera_segmented"))
        assertEquals(BatteryIndicatorStyle.DEFAULT_FRAMED, BatteryIndicatorStyle.fromPref("unknown"))
        assertEquals(BatteryIndicatorStyle.DEFAULT_FRAMED, BatteryIndicatorStyle.fromPref(null))
    }

    @Test
    fun `segmented charging style fromPref parses valid values and falls back to fill from empty`() {
        assertEquals(
            SegmentedChargingStyle.FILL_FROM_EMPTY,
            SegmentedChargingStyle.fromPref("fill_from_empty")
        )
        assertEquals(
            SegmentedChargingStyle.BLINK_CURRENT,
            SegmentedChargingStyle.fromPref("blink_current")
        )
        assertEquals(
            SegmentedChargingStyle.FILL_FROM_EMPTY,
            SegmentedChargingStyle.fromPref("unknown")
        )
        assertEquals(
            SegmentedChargingStyle.FILL_FROM_EMPTY,
            SegmentedChargingStyle.fromPref(null)
        )
    }

    @Test
    fun `normal charging uses green fill color`() {
        val state = BatteryIndicatorState(
            level = 65,
            isCharging = true,
            chargeRate = 1,
            systemShowPercent = false
        )
        val options = BatteryIndicatorOptions(chargingColor = true)
        val resolved = BatteryIndicatorPolicy.resolveColors(state, options)

        assertEquals(BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL, resolved.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, resolved.fillAlpha)
    }

    @Test
    fun `fast charging uses bright purple fill color`() {
        val state = BatteryIndicatorState(
            level = 65,
            isCharging = true,
            chargeRate = 3,
            systemShowPercent = false
        )
        val options = BatteryIndicatorOptions(chargingColor = true)
        val resolved = BatteryIndicatorPolicy.resolveColors(state, options)

        assertEquals(BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL, resolved.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, resolved.fillAlpha)
    }

    @Test
    fun `charging color reduces fill alpha only when inner percentage is shown`() {
        val stateWithInnerPercent = BatteryIndicatorState(
            level = 50,
            isCharging = true,
            chargeRate = 3,
            systemShowPercent = true
        )
        val innerResolved = BatteryIndicatorPolicy.resolveColors(
            stateWithInnerPercent,
            BatteryIndicatorOptions(externalPercent = false, chargingColor = true)
        )
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_CHARGING_INNER_PERCENT, innerResolved.fillAlpha)

        val externalResolved = BatteryIndicatorPolicy.resolveColors(
            stateWithInnerPercent,
            BatteryIndicatorOptions(externalPercent = true, chargingColor = true)
        )
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, externalResolved.fillAlpha)
    }

    @Test
    fun `non-charging states match stock power save, low battery, and theme alphas`() {
        val options = BatteryIndicatorOptions(externalPercent = true, chargingColor = true)

        val lowBattery = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 12, isCharging = false),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL, lowBattery.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, lowBattery.fillAlpha)

        val powerSave = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 50, isCharging = false, isPowerSave = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL, powerSave.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, powerSave.fillAlpha)

        val lightBarNormal = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 80, isCharging = false, isBlackTheme = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBarNormal.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FRAME_LIGHT_BAR, lightBarNormal.frameAlpha)
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBarNormal.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_LIGHT_BAR, lightBarNormal.fillAlpha)
    }

    @Test
    fun `health frame overrides frame color while preserving charging fill color`() {
        val state = BatteryIndicatorState(
            level = 80,
            isCharging = true,
            chargeRate = 2,
            isHealthFrameActive = true
        )
        val options = BatteryIndicatorOptions(chargingColor = true)
        val resolved = BatteryIndicatorPolicy.resolveColors(state, options)

        assertEquals(BatteryIndicatorPolicy.COLOR_HEALTH_FRAME, resolved.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, resolved.frameAlpha)
        assertEquals(BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL, resolved.fillColor)
    }

    @Test
    fun `filled container styles use translucent container on dark and light bars and ignore opaque health frame`() {
        for (style in listOf(
            BatteryIndicatorStyle.FRAMELESS,
            BatteryIndicatorStyle.IOS_STYLE,
            BatteryIndicatorStyle.VERTICAL,
            BatteryIndicatorStyle.PIE
        )) {
            val options = BatteryIndicatorOptions(style = style)

            val darkBar = BatteryIndicatorPolicy.resolveColors(
                BatteryIndicatorState(level = 75, isBlackTheme = false, isHealthFrameActive = true),
                options
            )
            assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, darkBar.frameColor)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_DARK_BAR, darkBar.frameAlpha)
            assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, darkBar.fillColor)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_DARK_BAR, darkBar.fillAlpha)

            val lightBar = BatteryIndicatorPolicy.resolveColors(
                BatteryIndicatorState(level = 75, isBlackTheme = true),
                options
            )
            assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBar.frameColor)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_LIGHT_BAR, lightBar.frameAlpha)
            assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBar.fillColor)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_LIGHT_BAR, lightBar.fillAlpha)
        }
    }

    @Test
    fun `filled container styles adjust container and fill for light inner percentage text`() {
        for (style in listOf(
            BatteryIndicatorStyle.FRAMELESS,
            BatteryIndicatorStyle.IOS_STYLE,
            BatteryIndicatorStyle.VERTICAL,
            BatteryIndicatorStyle.PIE
        )) {
            val darkBar = BatteryIndicatorPolicy.resolveColors(
                BatteryIndicatorState(level = 60, isBlackTheme = false, systemShowPercent = true),
                BatteryIndicatorOptions(externalPercent = false, style = style)
            )
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_INNER_PERCENT, darkBar.frameAlpha)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_FILL_INNER_PERCENT, darkBar.fillAlpha)

            val lightBar = BatteryIndicatorPolicy.resolveColors(
                BatteryIndicatorState(level = 60, isBlackTheme = true, systemShowPercent = true),
                BatteryIndicatorOptions(externalPercent = false, style = style)
            )
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_LIGHT_INNER_PERCENT, lightBar.frameAlpha)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_FILL_LIGHT_INNER_PERCENT, lightBar.fillAlpha)

            val lightBarCharging = BatteryIndicatorPolicy.resolveColors(
                BatteryIndicatorState(
                    level = 60,
                    isCharging = true,
                    chargeRate = 3,
                    isBlackTheme = true,
                    systemShowPercent = true
                ),
                BatteryIndicatorOptions(externalPercent = false, chargingColor = true, style = style)
            )
            assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, lightBarCharging.fillAlpha)
        }
    }

    @Test
    fun `ring style uses translucent track and keeps full arc brightness with inner percent`() {
        val options = BatteryIndicatorOptions(externalPercent = false, style = BatteryIndicatorStyle.RING)

        val darkBar = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 65, isBlackTheme = false, systemShowPercent = true, isHealthFrameActive = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, darkBar.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_DARK_BAR, darkBar.frameAlpha)
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, darkBar.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_DARK_BAR, darkBar.fillAlpha)

        val lightBar = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 65, isBlackTheme = true, systemShowPercent = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBar.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_LIGHT_BAR, lightBar.frameAlpha)
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, lightBar.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_LIGHT_BAR, lightBar.fillAlpha)

        val chargingWithInnerPercent = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 65, isCharging = true, chargeRate = 3, systemShowPercent = true),
            BatteryIndicatorOptions(externalPercent = false, chargingColor = true, style = BatteryIndicatorStyle.RING)
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL, chargingWithInnerPercent.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, chargingWithInnerPercent.fillAlpha)
    }

    @Test
    fun `inner percentage text uses light color only when enabled with internal filled container styles`() {
        assertNull(
            BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                BatteryIndicatorOptions(
                    enabled = false,
                    externalPercent = false,
                    style = BatteryIndicatorStyle.IOS_STYLE
                )
            )
        )
        assertNull(
            BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                BatteryIndicatorOptions(
                    enabled = true,
                    externalPercent = false,
                    style = BatteryIndicatorStyle.DEFAULT_FRAMED
                )
            )
        )
        assertNull(
            BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                BatteryIndicatorOptions(
                    enabled = true,
                    externalPercent = false,
                    style = BatteryIndicatorStyle.RING
                )
            )
        )
        assertNull(
            BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                BatteryIndicatorOptions(
                    enabled = true,
                    externalPercent = true,
                    style = BatteryIndicatorStyle.IOS_STYLE
                )
            )
        )
        for (style in listOf(
            BatteryIndicatorStyle.FRAMELESS,
            BatteryIndicatorStyle.IOS_STYLE,
            BatteryIndicatorStyle.VERTICAL,
            BatteryIndicatorStyle.PIE
        )) {
            assertEquals(
                BatteryIndicatorPolicy.COLOR_WHITE,
                BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                    BatteryIndicatorOptions(
                        enabled = true,
                        externalPercent = false,
                        style = style
                    )
                )
            )
        }
    }

    @Test
    fun `stock drawable fallback triggers on zero non-charging or unknown states`() {
        assertTrue(
            BatteryIndicatorPolicy.shouldUseStockDrawable(
                level = 0,
                isCharging = false,
                isStateUnknown = false,
                isVirtualBattery = false
            )
        )
        assertFalse(
            BatteryIndicatorPolicy.shouldUseStockDrawable(
                level = 0,
                isCharging = true,
                isStateUnknown = false,
                isVirtualBattery = false
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.shouldUseStockDrawable(
                level = 50,
                isCharging = true,
                isStateUnknown = true,
                isVirtualBattery = false
            )
        )
    }

    @Test
    fun `inner percent layout keeps stock spec when disabled external or horizontal`() {
        val stock = BatteryIndicatorPolicy.STOCK_INNER_PERCENT_LAYOUT
        assertEquals(
            stock,
            BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
                BatteryIndicatorOptions(enabled = false, style = BatteryIndicatorStyle.RING)
            )
        )
        assertEquals(
            stock,
            BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
                BatteryIndicatorOptions(
                    enabled = true,
                    externalPercent = true,
                    style = BatteryIndicatorStyle.VERTICAL
                )
            )
        )
        for (style in listOf(
            BatteryIndicatorStyle.DEFAULT_FRAMED,
            BatteryIndicatorStyle.FRAMELESS,
            BatteryIndicatorStyle.IOS_STYLE
        )) {
            assertEquals(
                stock,
                BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
                    BatteryIndicatorOptions(enabled = true, externalPercent = false, style = style)
                )
            )
        }
    }

    @Test
    fun `inner percent layout uses symmetric centering and bounded widths for vertical ring and pie`() {
        val vertical = BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
            BatteryIndicatorOptions(enabled = true, style = BatteryIndicatorStyle.VERTICAL)
        )
        assertTrue(vertical.symmetricPadding)
        assertFalse(vertical.includeFontPadding)
        assertTrue(vertical.baseSizeScale < 1f)
        assertTrue((vertical.maxWidthDp ?: 0f) in 7f..9f)
        assertTrue(vertical.centerOffsetYDp > 0f)

        val ring = BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
            BatteryIndicatorOptions(enabled = true, style = BatteryIndicatorStyle.RING)
        )
        assertTrue(ring.symmetricPadding)
        assertFalse(ring.includeFontPadding)
        assertTrue(ring.baseSizeScale < 1f)
        assertTrue((ring.maxWidthDp ?: 0f) in 7f..9f)
        assertEquals(0f, ring.centerOffsetYDp)

        val pie = BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(
            BatteryIndicatorOptions(enabled = true, style = BatteryIndicatorStyle.PIE)
        )
        assertTrue(pie.symmetricPadding)
        assertFalse(pie.includeFontPadding)
        assertTrue((pie.maxWidthDp ?: 0f) > (ring.maxWidthDp ?: 0f))
        assertEquals(0f, pie.centerOffsetYDp)
    }

    @Test
    fun `segmented style disallows inner percent and toggles classic green vs monochrome fill`() {
        assertFalse(BatteryIndicatorStyle.SEGMENTED.supportsInnerPercent)
        assertTrue(BatteryIndicatorStyle.DEFAULT_FRAMED.supportsInnerPercent)

        val classicDark = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 65, isBlackTheme = false, systemShowPercent = true),
            BatteryIndicatorOptions(
                enabled = true,
                externalPercent = false,
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = true
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, classicDark.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FRAME_DARK_BAR, classicDark.frameAlpha)
        assertEquals(BatteryIndicatorPolicy.COLOR_SEGMENTED_CLASSIC_FILL, classicDark.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, classicDark.fillAlpha)

        val monoLight = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 65, isBlackTheme = true, systemShowPercent = true),
            BatteryIndicatorOptions(
                enabled = true,
                externalPercent = false,
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = false
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, monoLight.frameColor)
        assertEquals(BatteryIndicatorPolicy.COLOR_BLACK, monoLight.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_LIGHT_BAR, monoLight.fillAlpha)

        val lowBattery = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 10, isCharging = false),
            BatteryIndicatorOptions(
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = true
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL, lowBattery.fillColor)

        val powerSave = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isCharging = false, isPowerSave = true),
            BatteryIndicatorOptions(
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = true
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL, powerSave.fillColor)

        val fastCharge = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isCharging = true, chargeRate = 3),
            BatteryIndicatorOptions(
                chargingColor = true,
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = true
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL, fastCharge.fillColor)

        assertNull(
            BatteryIndicatorPolicy.resolveInnerPercentTextColor(
                BatteryIndicatorOptions(
                    enabled = true,
                    externalPercent = false,
                    style = BatteryIndicatorStyle.SEGMENTED
                )
            )
        )
    }

    @Test
    fun `segmented level thresholds and charging animations resolve expected lit counts`() {
        assertEquals(0, BatteryIndicatorPolicy.resolveSegmentedTargetCount(0, isCharging = false))
        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(0, isCharging = true))
        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(1, isCharging = false))
        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(25, isCharging = false))
        assertEquals(2, BatteryIndicatorPolicy.resolveSegmentedTargetCount(26, isCharging = false))
        assertEquals(2, BatteryIndicatorPolicy.resolveSegmentedTargetCount(50, isCharging = false))
        assertEquals(3, BatteryIndicatorPolicy.resolveSegmentedTargetCount(51, isCharging = false))
        assertEquals(3, BatteryIndicatorPolicy.resolveSegmentedTargetCount(75, isCharging = false))
        assertEquals(4, BatteryIndicatorPolicy.resolveSegmentedTargetCount(76, isCharging = false))
        assertEquals(4, BatteryIndicatorPolicy.resolveSegmentedTargetCount(100, isCharging = false))

        assertEquals(
            listOf(0, 1, 2, 3, 0, 1),
            (0..5).map { step ->
                BatteryIndicatorPolicy.resolveSegmentedLitCount(
                    level = 60,
                    isCharging = true,
                    chargingStyle = SegmentedChargingStyle.FILL_FROM_EMPTY,
                    step = step
                )
            }
        )

        assertEquals(
            listOf(3, 2, 3, 2),
            (0..3).map { step ->
                BatteryIndicatorPolicy.resolveSegmentedLitCount(
                    level = 60,
                    isCharging = true,
                    chargingStyle = SegmentedChargingStyle.BLINK_CURRENT,
                    step = step
                )
            }
        )
        assertEquals(
            listOf(1, 0, 1, 0),
            (0..3).map { step ->
                BatteryIndicatorPolicy.resolveSegmentedLitCount(
                    level = 10,
                    isCharging = true,
                    chargingStyle = SegmentedChargingStyle.BLINK_CURRENT,
                    step = step
                )
            }
        )
    }

    @Test
    fun `isHighPerformanceGameMode matches rampage performance and super god modes`() {
        assertFalse(BatteryIndicatorPolicy.isHighPerformanceGameMode(-1))
        assertFalse(BatteryIndicatorPolicy.isHighPerformanceGameMode(0))
        assertFalse(BatteryIndicatorPolicy.isHighPerformanceGameMode(1))
        assertTrue(BatteryIndicatorPolicy.isHighPerformanceGameMode(BatteryIndicatorPolicy.GAME_MODE_RAMPAGE))
        assertFalse(BatteryIndicatorPolicy.isHighPerformanceGameMode(4))
        assertTrue(BatteryIndicatorPolicy.isHighPerformanceGameMode(BatteryIndicatorPolicy.GAME_MODE_PERFORMANCE))
        assertTrue(BatteryIndicatorPolicy.isHighPerformanceGameMode(BatteryIndicatorPolicy.GAME_MODE_SUPER_GOD))
        assertTrue(
            BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = null,
                externalPercent = false,
                chargingColor = false,
                percentBold = false,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED,
                performanceModeColor = true
            )
        )
    }

    @Test
    fun `high performance mode uses bright blue across styles when enabled`() {
        val state = BatteryIndicatorState(
            level = 70,
            isCharging = false,
            chargeRate = 0,
            isPowerSave = false,
            isBlackTheme = false,
            isHealthFrameActive = false,
            systemShowPercent = false,
            isHighPerformance = true
        )

        val defaultFramed = BatteryIndicatorPolicy.resolveColors(
            state = state,
            options = BatteryIndicatorOptions(
                enabled = true,
                performanceModeColor = true,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL, defaultFramed.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, defaultFramed.fillAlpha)

        val segmented = BatteryIndicatorPolicy.resolveColors(
            state = state,
            options = BatteryIndicatorOptions(
                enabled = true,
                performanceModeColor = true,
                style = BatteryIndicatorStyle.SEGMENTED,
                segmentedClassicColor = true
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL, segmented.fillColor)

        val ring = BatteryIndicatorPolicy.resolveColors(
            state = state,
            options = BatteryIndicatorOptions(
                enabled = true,
                performanceModeColor = true,
                style = BatteryIndicatorStyle.RING
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL, ring.fillColor)
    }

    @Test
    fun `high performance mode falls back to normal colors when switch is off`() {
        val colors = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 70,
                isCharging = false,
                chargeRate = 0,
                isPowerSave = false,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = false,
                isHighPerformance = true
            ),
            options = BatteryIndicatorOptions(
                enabled = true,
                performanceModeColor = false,
                style = BatteryIndicatorStyle.DEFAULT_FRAMED
            )
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, colors.fillColor)
    }

    @Test
    fun `color priority keeps high performance above charging power save and low battery`() {
        val options = BatteryIndicatorOptions(
            enabled = true,
            chargingColor = true,
            performanceModeColor = true,
            style = BatteryIndicatorStyle.DEFAULT_FRAMED
        )

        val highPerformance = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 10,
                isCharging = true,
                chargeRate = BatteryIndicatorPolicy.FAST_CHARGE_RATE_THRESHOLD,
                isPowerSave = true,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = false,
                isHighPerformance = true
            ),
            options = options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL, highPerformance.fillColor)

        val charging = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 10,
                isCharging = true,
                chargeRate = BatteryIndicatorPolicy.FAST_CHARGE_RATE_THRESHOLD,
                isPowerSave = true,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = false,
                isHighPerformance = false
            ),
            options = options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL, charging.fillColor)

        val powerSave = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 10,
                isCharging = false,
                chargeRate = 0,
                isPowerSave = true,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = false,
                isHighPerformance = false
            ),
            options = options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL, powerSave.fillColor)

        val lowBattery = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 10,
                isCharging = false,
                chargeRate = 0,
                isPowerSave = false,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = false,
                isHighPerformance = false
            ),
            options = options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL, lowBattery.fillColor)
    }

    @Test
    fun `high performance alpha uses inner percent contrast only when inner percent is shown`() {
        val options = BatteryIndicatorOptions(
            enabled = true,
            externalPercent = false,
            performanceModeColor = true,
            style = BatteryIndicatorStyle.DEFAULT_FRAMED
        )

        val withInnerPercent = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 70,
                isCharging = false,
                chargeRate = 0,
                isPowerSave = false,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = true,
                isHighPerformance = true
            ),
            options = options
        )
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_CHARGING_INNER_PERCENT, withInnerPercent.fillAlpha)

        val withExternalPercent = BatteryIndicatorPolicy.resolveColors(
            state = BatteryIndicatorState(
                level = 70,
                isCharging = false,
                chargeRate = 0,
                isPowerSave = false,
                isBlackTheme = false,
                isHealthFrameActive = false,
                systemShowPercent = true,
                isHighPerformance = true
            ),
            options = options.copy(externalPercent = true)
        )
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, withExternalPercent.fillAlpha)
    }

    @Test
    fun `custom colors override all six battery states when switches are enabled`() {
        val normalColor = 0xFF123456.toInt()
        val fastColor = 0xFF654321.toInt()
        val perfColor = 0xFF112233.toInt()
        val lowColor = 0xFF445566.toInt()
        val powerSaveColor = 0xFF778899.toInt()
        val healthColor = 0xFFABCDEF.toInt()

        val options = BatteryIndicatorOptions(
            enabled = true,
            externalPercent = true,
            chargingColor = true,
            performanceModeColor = true,
            normalChargingColorValue = normalColor,
            fastChargingColorValue = fastColor,
            performanceModeColorValue = perfColor,
            customLowBatteryColor = true,
            lowBatteryColorValue = lowColor,
            customPowerSaveColor = true,
            powerSaveColorValue = powerSaveColor,
            customHealthFrameColor = true,
            healthFrameColorValue = healthColor
        )

        val normalCharging = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isCharging = true, chargeRate = 1),
            options
        )
        assertEquals(normalColor, normalCharging.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, normalCharging.fillAlpha)

        val fastCharging = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(
                level = 60,
                isCharging = true,
                chargeRate = BatteryIndicatorPolicy.FAST_CHARGE_RATE_THRESHOLD
            ),
            options
        )
        assertEquals(fastColor, fastCharging.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, fastCharging.fillAlpha)

        val performance = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isHighPerformance = true),
            options
        )
        assertEquals(perfColor, performance.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, performance.fillAlpha)

        val lowBattery = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 10, isCharging = false),
            options
        )
        assertEquals(lowColor, lowBattery.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, lowBattery.fillAlpha)

        val powerSave = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isPowerSave = true),
            options
        )
        assertEquals(powerSaveColor, powerSave.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, powerSave.fillAlpha)

        val healthFrame = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 80, isHealthFrameActive = true),
            options
        )
        assertEquals(healthColor, healthFrame.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, healthFrame.frameAlpha)
    }

    @Test
    fun `low battery, power save, and health frame ignore custom values when switches are off`() {
        val options = BatteryIndicatorOptions(
            enabled = true,
            customLowBatteryColor = false,
            lowBatteryColorValue = 0xFF111111.toInt(),
            customPowerSaveColor = false,
            powerSaveColorValue = 0xFF222222.toInt(),
            customHealthFrameColor = false,
            healthFrameColorValue = 0xFF333333.toInt()
        )

        val lowBattery = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 12, isCharging = false),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL, lowBattery.fillColor)

        val powerSave = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 50, isPowerSave = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL, powerSave.fillColor)

        val healthFrame = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 80, isHealthFrameActive = true),
            options
        )
        assertEquals(BatteryIndicatorPolicy.COLOR_HEALTH_FRAME, healthFrame.frameColor)
    }

    @Test
    fun `filled container and ring styles still ignore health frame when customHealthFrameColor is enabled`() {
        val optionsBase = BatteryIndicatorOptions(
            enabled = true,
            customHealthFrameColor = true,
            healthFrameColorValue = 0xFFABCDEF.toInt()
        )
        val healthState = BatteryIndicatorState(
            level = 80,
            isBlackTheme = false,
            isHealthFrameActive = true
        )

        for (style in listOf(
            BatteryIndicatorStyle.FRAMELESS,
            BatteryIndicatorStyle.IOS_STYLE,
            BatteryIndicatorStyle.VERTICAL,
            BatteryIndicatorStyle.PIE,
            BatteryIndicatorStyle.RING
        )) {
            val resolved = BatteryIndicatorPolicy.resolveColors(
                healthState,
                optionsBase.copy(style = style)
            )
            assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, resolved.frameColor)
            assertEquals(BatteryIndicatorPolicy.ALPHA_FRAMELESS_CONTAINER_DARK_BAR, resolved.frameAlpha)
        }
    }

    @Test
    fun `translucent custom colors preserve opaque rgb and modulate alpha including inner percent scaling`() {
        val translucentFill = 0x80224466.toInt()
        val expectedOpaqueFill = 0xFF224466.toInt()
        val translucentFrame = 0x8018AD74.toInt()
        val expectedOpaqueFrame = 0xFF18AD74.toInt()

        val externalCharging = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isCharging = true, chargeRate = 1, systemShowPercent = true),
            BatteryIndicatorOptions(
                enabled = true,
                externalPercent = true,
                chargingColor = true,
                normalChargingColorValue = translucentFill
            )
        )
        assertEquals(expectedOpaqueFill, externalCharging.fillColor)
        assertEquals((255 * 0x80) / 255, externalCharging.fillAlpha)

        val innerCharging = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 60, isCharging = true, chargeRate = 1, systemShowPercent = true),
            BatteryIndicatorOptions(
                enabled = true,
                externalPercent = false,
                chargingColor = true,
                normalChargingColorValue = translucentFill
            )
        )
        assertEquals(expectedOpaqueFill, innerCharging.fillColor)
        assertEquals(
            (BatteryIndicatorPolicy.ALPHA_FILL_CHARGING_INNER_PERCENT * 0x80) / 255,
            innerCharging.fillAlpha
        )

        val healthFrame = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 80, isHealthFrameActive = true),
            BatteryIndicatorOptions(
                enabled = true,
                customHealthFrameColor = true,
                healthFrameColorValue = translucentFrame
            )
        )
        assertEquals(expectedOpaqueFrame, healthFrame.frameColor)
        assertEquals((255 * 0x80) / 255, healthFrame.frameAlpha)
    }

    @Test
    fun `preference key default color values match BatteryIndicatorPolicy constants`() {
        assertEquals(
            BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL,
            PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE.default
        )
        assertEquals(
            BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL,
            PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE.default
        )
        assertEquals(
            BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE.default
        )
        assertEquals(
            BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE.default
        )
        assertEquals(
            BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL,
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE.default
        )
        assertEquals(
            BatteryIndicatorPolicy.COLOR_HEALTH_FRAME,
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE.default
        )
        assertEquals(
            BatteryBlinkSpec.DEFAULT_THRESHOLD_PERCENT,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD.default
        )
    }

    @Test
    fun `external percentage placement and stock pure-icon gating ignore system percent toggle when externalPercent is enabled`() {
        val disabledOptions = BatteryIndicatorOptions(enabled = false, externalPercent = true)
        assertFalse(BatteryIndicatorPolicy.usesExternalPercentPlacement(disabledOptions))
        assertFalse(BatteryIndicatorPolicy.shouldForcePureStockIcon(disabledOptions))
        assertFalse(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = disabledOptions,
                systemShowPercent = true
            )
        )

        val externalOptions = BatteryIndicatorOptions(
            enabled = true,
            externalPercent = true,
            style = BatteryIndicatorStyle.VERTICAL
        )
        assertTrue(BatteryIndicatorPolicy.usesExternalPercentPlacement(externalOptions))
        assertTrue(BatteryIndicatorPolicy.shouldForcePureStockIcon(externalOptions))
        assertTrue(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = externalOptions,
                systemShowPercent = false
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = externalOptions,
                systemShowPercent = true
            )
        )
        assertFalse(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = externalOptions,
                systemShowPercent = true,
                isVirtualBattery = true
            )
        )

        val colorsWithoutSystemPercent = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 70, isCharging = false, systemShowPercent = false),
            externalOptions
        )
        val colorsWithSystemPercent = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 70, isCharging = false, systemShowPercent = true),
            externalOptions
        )
        assertEquals(colorsWithoutSystemPercent, colorsWithSystemPercent)
        assertEquals(BatteryIndicatorPolicy.ALPHA_FILL_PURE_DARK_BAR, colorsWithSystemPercent.fillAlpha)

        val segmentedOptions = BatteryIndicatorOptions(
            enabled = true,
            externalPercent = false,
            style = BatteryIndicatorStyle.SEGMENTED
        )
        assertTrue(BatteryIndicatorPolicy.usesExternalPercentPlacement(segmentedOptions))
        assertTrue(BatteryIndicatorPolicy.shouldForcePureStockIcon(segmentedOptions))
        assertFalse(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = segmentedOptions,
                systemShowPercent = false
            )
        )
        assertTrue(
            BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = segmentedOptions,
                systemShowPercent = true
            )
        )
    }

    @Test
    fun `built-in style specs declare expected container mode segmentation and blink capabilities`() {
        assertEquals(BatteryContainerKind.FRAMED, BatteryIndicatorStyle.DEFAULT_FRAMED.spec.containerKind)
        assertEquals(BatteryLevelMode.Continuous, BatteryIndicatorStyle.DEFAULT_FRAMED.spec.levelMode)
        assertFalse(BatteryIndicatorStyle.DEFAULT_FRAMED.spec.supportsBlink)

        assertEquals(BatteryContainerKind.HOLLOW_RING, BatteryIndicatorStyle.RING.spec.containerKind)
        assertEquals(InnerPercentLayoutSpec.RING, BatteryIndicatorStyle.RING.spec.innerPercentLayout)

        val segmented = BatteryIndicatorStyle.SEGMENTED.spec.segmentedMode
        assertEquals(listOf(1, 26, 51, 76), segmented?.segmentMinLevels)
        assertEquals(4, segmented?.segmentCount)
        assertTrue(BatteryIndicatorStyle.SEGMENTED.spec.supportsClassicSegmentedColor)
        assertTrue(BatteryIndicatorStyle.SEGMENTED.spec.supportsSegmentedChargingAnimation)
        assertFalse(BatteryIndicatorStyle.SEGMENTED.spec.supportsBlink)
    }

    @Test
    fun `segmented level mode infers count from lower bounds and treats equality as reached`() {
        val threeBarCamera = BatteryLevelMode.Segmented(
            segmentMinLevels = listOf(15, 45, 75),
            supportsClassicColor = false,
            supportsChargingAnimation = false
        )
        assertEquals(3, threeBarCamera.segmentCount)
        assertEquals(0, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 0, isCharging = false))
        assertEquals(0, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 14, isCharging = false))
        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 15, isCharging = false))
        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 44, isCharging = false))
        assertEquals(2, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 45, isCharging = false))
        assertEquals(2, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 74, isCharging = false))
        assertEquals(3, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 75, isCharging = false))
        assertEquals(3, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 100, isCharging = false))

        assertEquals(1, BatteryIndicatorPolicy.resolveSegmentedTargetCount(threeBarCamera, 10, isCharging = true))
        assertEquals(
            2,
            BatteryIndicatorPolicy.resolveSegmentedLitCount(
                segmented = threeBarCamera,
                level = 60,
                isCharging = true,
                chargingStyle = SegmentedChargingStyle.FILL_FROM_EMPTY,
                step = 0
            )
        )

        assertEquals(0, BatteryIndicatorPolicy.resolveSegmentedTargetCount(BatteryIndicatorStyle.DEFAULT_FRAMED, 80, isCharging = false))
        assertThrows(IllegalArgumentException::class.java) {
            BatteryLevelMode.Segmented(emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            BatteryLevelMode.Segmented(listOf(20, 20, 60))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BatteryLevelMode.Segmented(listOf(-1, 50))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BatteryLevelMode.Segmented(listOf(10, 101))
        }
    }

    @Test
    fun `blink spec resolves thresholds targets periods and layer visibility`() {
        val bothTargetsSpec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FRAMED,
            supportsInnerPercent = false,
            levelMode = BatteryLevelMode.Segmented(
                segmentMinLevels = listOf(15, 45, 75),
                supportsChargingAnimation = true
            ),
            blinkSpec = BatteryBlinkSpec(
                defaultThresholdPercent = 20,
                targets = setOf(BatteryBlinkTarget.FRAME, BatteryBlinkTarget.FILL),
                periodMs = 1200L,
                allowUserThresholdOverride = true
            )
        )
        assertEquals(600L, bothTargetsSpec.blinkSpec?.toggleIntervalMs)
        assertEquals(20, BatteryIndicatorPolicy.resolveEffectiveBlinkThreshold(bothTargetsSpec))
        assertEquals(30, BatteryIndicatorPolicy.resolveEffectiveBlinkThreshold(bothTargetsSpec, userThreshold = 30))
        assertEquals(0, BatteryIndicatorPolicy.resolveEffectiveBlinkThreshold(bothTargetsSpec, userThreshold = -5))
        assertEquals(100, BatteryIndicatorPolicy.resolveEffectiveBlinkThreshold(bothTargetsSpec, userThreshold = 150))

        assertTrue(BatteryIndicatorPolicy.shouldBlinkLowBattery(BatteryIndicatorState(level = 20, isCharging = false), bothTargetsSpec))
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(BatteryIndicatorState(level = 21, isCharging = false), bothTargetsSpec))
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(BatteryIndicatorState(level = 10, isCharging = true), bothTargetsSpec))
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(BatteryIndicatorState(level = 10, isCharging = false), bothTargetsSpec, userThreshold = 0))
        assertTrue(BatteryIndicatorPolicy.shouldBlinkLowBattery(BatteryIndicatorState(level = 25, isCharging = false), bothTargetsSpec, userThreshold = 25))

        val lowState = BatteryIndicatorState(level = 15, isCharging = false)
        assertEquals(
            BatteryBlinkVisibility(showFrame = true, showFill = true),
            BatteryIndicatorPolicy.resolveBlinkVisibility(lowState, bothTargetsSpec, animationStep = 0)
        )
        assertEquals(
            BatteryBlinkVisibility(showFrame = false, showFill = false),
            BatteryIndicatorPolicy.resolveBlinkVisibility(lowState, bothTargetsSpec, animationStep = 1)
        )

        val frameOnlySpec = bothTargetsSpec.copy(
            blinkSpec = BatteryBlinkSpec(
                defaultThresholdPercent = 15,
                targets = setOf(BatteryBlinkTarget.FRAME),
                periodMs = 800L,
                allowUserThresholdOverride = false
            )
        )
        assertEquals(15, BatteryIndicatorPolicy.resolveEffectiveBlinkThreshold(frameOnlySpec, userThreshold = 40))
        assertEquals(
            BatteryBlinkVisibility(showFrame = false, showFill = true),
            BatteryIndicatorPolicy.resolveBlinkVisibility(lowState, frameOnlySpec, animationStep = 1)
        )

        val fillOnlySpec = bothTargetsSpec.copy(
            blinkSpec = BatteryBlinkSpec(
                defaultThresholdPercent = 15,
                targets = setOf(BatteryBlinkTarget.FILL),
                periodMs = 800L
            )
        )
        val fillHidden = BatteryIndicatorPolicy.resolveBlinkVisibility(lowState, fillOnlySpec, animationStep = 1)
        assertEquals(BatteryBlinkVisibility(showFrame = true, showFill = false), fillHidden)
        val baseColors = BatteryIndicatorPolicy.resolveColors(lowState, BatteryIndicatorOptions(), fillOnlySpec)
        val maskedColors = BatteryIndicatorPolicy.applyBlinkVisibility(baseColors, fillHidden)
        assertEquals(baseColors.frameAlpha, maskedColors.frameAlpha)
        assertEquals(0, maskedColors.fillAlpha)

        assertThrows(IllegalArgumentException::class.java) {
            BatteryBlinkSpec(targets = emptySet())
        }
        assertThrows(IllegalArgumentException::class.java) {
            BatteryBlinkSpec(periodMs = 0L)
        }
    }

    @Test
    fun `resolveAnimationSpec prioritizes charging animation over low-battery blink`() {
        val spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FRAMED,
            supportsInnerPercent = false,
            levelMode = BatteryLevelMode.Segmented(
                segmentMinLevels = listOf(15, 45, 75),
                supportsChargingAnimation = true,
                chargingTickIntervalMs = 500L
            ),
            blinkSpec = BatteryBlinkSpec(
                defaultThresholdPercent = 20,
                targets = setOf(BatteryBlinkTarget.FRAME, BatteryBlinkTarget.FILL),
                periodMs = 1000L
            )
        )

        assertEquals(
            BatteryAnimationSpec(
                kind = BatteryAnimationKind.SEGMENTED_CHARGING,
                tickIntervalMs = 500L,
                stepModulus = 12
            ),
            BatteryIndicatorPolicy.resolveAnimationSpec(
                state = BatteryIndicatorState(level = 10, isCharging = true),
                spec = spec
            )
        )
        assertEquals(
            BatteryAnimationSpec(
                kind = BatteryAnimationKind.LOW_BATTERY_BLINK,
                tickIntervalMs = 500L,
                stepModulus = 2
            ),
            BatteryIndicatorPolicy.resolveAnimationSpec(
                state = BatteryIndicatorState(level = 20, isCharging = false),
                spec = spec
            )
        )
        assertNull(
            BatteryIndicatorPolicy.resolveAnimationSpec(
                state = BatteryIndicatorState(level = 50, isCharging = false),
                spec = spec
            )
        )
        assertEquals(
            BatteryAnimationSpec(
                kind = BatteryAnimationKind.SEGMENTED_CHARGING,
                tickIntervalMs = 500L,
                stepModulus = 60
            ),
            BatteryIndicatorPolicy.resolveAnimationSpec(
                state = BatteryIndicatorState(level = 50, isCharging = true),
                options = BatteryIndicatorOptions(style = BatteryIndicatorStyle.SEGMENTED)
            )
        )
    }

    @Test
    fun `camera segmented style couples low-battery threshold for blinking frame tint and fill color`() {
        val spec = BatteryIndicatorStyle.CAMERA_SEGMENTED.spec
        assertEquals(BatteryContainerKind.FRAMED, spec.containerKind)
        assertFalse(spec.supportsInnerPercent)
        assertTrue(spec.tintFrameOnLowBattery)
        assertEquals(4, spec.segmentedMode?.segmentCount)
        assertEquals(listOf(1, 26, 51, 76), spec.segmentedMode?.segmentMinLevels)
        assertTrue(spec.supportsClassicSegmentedColor)
        assertTrue(spec.supportsSegmentedChargingAnimation)
        assertEquals(15, spec.blinkSpec?.defaultThresholdPercent)
        assertEquals(setOf(BatteryBlinkTarget.FRAME, BatteryBlinkTarget.FILL), spec.blinkSpec?.targets)
        assertEquals(1000L, spec.blinkSpec?.periodMs)

        val customThresholdOptions = BatteryIndicatorOptions(
            enabled = true,
            style = BatteryIndicatorStyle.CAMERA_SEGMENTED,
            lowBatteryBlinkEnabled = true,
            lowBatteryBlinkThreshold = 25,
            customLowBatteryColor = true,
            lowBatteryColorValue = 0xFFFF3344.toInt()
        )
        val atThreshold = BatteryIndicatorState(level = 25, isCharging = false)
        assertTrue(BatteryIndicatorPolicy.shouldBlinkLowBattery(atThreshold, customThresholdOptions))
        assertEquals(
            BatteryAnimationSpec(
                kind = BatteryAnimationKind.LOW_BATTERY_BLINK,
                tickIntervalMs = 500L,
                stepModulus = 2
            ),
            BatteryIndicatorPolicy.resolveAnimationSpec(atThreshold, customThresholdOptions)
        )
        val visibleColors = BatteryIndicatorPolicy.resolveColors(atThreshold, customThresholdOptions, animationStep = 0)
        assertEquals(0xFFFF3344.toInt(), visibleColors.frameColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, visibleColors.frameAlpha)
        assertEquals(0xFFFF3344.toInt(), visibleColors.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, visibleColors.fillAlpha)

        val hiddenColors = BatteryIndicatorPolicy.resolveColors(atThreshold, customThresholdOptions, animationStep = 1)
        assertEquals(0, hiddenColors.frameAlpha)
        assertEquals(0, hiddenColors.fillAlpha)

        val aboveThreshold = BatteryIndicatorState(level = 26, isCharging = false)
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(aboveThreshold, customThresholdOptions))
        val normalColors = BatteryIndicatorPolicy.resolveColors(aboveThreshold, customThresholdOptions, animationStep = 1)
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, normalColors.frameColor)
        assertEquals(BatteryIndicatorPolicy.COLOR_SEGMENTED_CLASSIC_FILL, normalColors.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, normalColors.fillAlpha)

        val blinkOffOptions = customThresholdOptions.copy(lowBatteryBlinkEnabled = false)
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(atThreshold, blinkOffOptions))
        assertNull(BatteryIndicatorPolicy.resolveAnimationSpec(atThreshold, blinkOffOptions))
        val blinkOffAt25 = BatteryIndicatorPolicy.resolveColors(atThreshold, blinkOffOptions, animationStep = 1)
        assertEquals(BatteryIndicatorPolicy.COLOR_WHITE, blinkOffAt25.frameColor)
        assertEquals(BatteryIndicatorPolicy.COLOR_SEGMENTED_CLASSIC_FILL, blinkOffAt25.fillColor)
        val blinkOffAt15 = BatteryIndicatorPolicy.resolveColors(
            BatteryIndicatorState(level = 15, isCharging = false),
            blinkOffOptions,
            animationStep = 1
        )
        assertEquals(0xFFFF3344.toInt(), blinkOffAt15.frameColor)
        assertEquals(0xFFFF3344.toInt(), blinkOffAt15.fillColor)
        assertEquals(BatteryIndicatorPolicy.ALPHA_OPAQUE, blinkOffAt15.frameAlpha)
    }

    @Test
    fun `power save and high performance modes do not suppress low-battery blinking`() {
        val options = BatteryIndicatorOptions(
            enabled = true,
            style = BatteryIndicatorStyle.CAMERA_SEGMENTED,
            performanceModeColor = true,
            lowBatteryBlinkEnabled = true,
            lowBatteryBlinkThreshold = 20
        )

        val powerSaveLow = BatteryIndicatorState(level = 18, isCharging = false, isPowerSave = true)
        assertTrue(BatteryIndicatorPolicy.shouldBlinkLowBattery(powerSaveLow, options))
        assertEquals(
            BatteryAnimationKind.LOW_BATTERY_BLINK,
            BatteryIndicatorPolicy.resolveAnimationSpec(powerSaveLow, options)?.kind
        )
        val powerSaveHidden = BatteryIndicatorPolicy.resolveColors(powerSaveLow, options, animationStep = 1)
        assertEquals(0, powerSaveHidden.frameAlpha)
        assertEquals(0, powerSaveHidden.fillAlpha)

        val highPerfLow = BatteryIndicatorState(level = 18, isCharging = false, isHighPerformance = true)
        assertTrue(BatteryIndicatorPolicy.shouldBlinkLowBattery(highPerfLow, options))
        assertEquals(
            BatteryAnimationKind.LOW_BATTERY_BLINK,
            BatteryIndicatorPolicy.resolveAnimationSpec(highPerfLow, options)?.kind
        )
        val highPerfVisible = BatteryIndicatorPolicy.resolveColors(highPerfLow, options, animationStep = 0)
        assertEquals(BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL, highPerfVisible.frameColor)
        assertEquals(BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL, highPerfVisible.fillColor)

        val chargingLow = BatteryIndicatorState(level = 10, isCharging = true)
        assertFalse(BatteryIndicatorPolicy.shouldBlinkLowBattery(chargingLow, options))
        assertEquals(
            BatteryAnimationKind.SEGMENTED_CHARGING,
            BatteryIndicatorPolicy.resolveAnimationSpec(chargingLow, options)?.kind
        )
    }
}
