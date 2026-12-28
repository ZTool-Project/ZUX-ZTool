package com.qimian233.ztool.ui.components

import androidx.compose.ui.input.key.Key
import com.qimian233.ztool.ui.theme.FrontendStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for cross-style keyboard navigation, focus policy, and two-stage text editing rules. */
class ZToolKeyboardNavigationTest {

    @Test
    fun focusHighlightPolicy_showsInKeyboardModeForAllStyles_andAlwaysWhenFocusedInBios() {
        assertFalse(
            shouldShowKeyboardFocusHighlight(
                hasFocus = false,
                isKeyboardMode = true,
                style = FrontendStyle.Bios
            )
        )
        assertTrue(
            shouldShowKeyboardFocusHighlight(
                hasFocus = true,
                isKeyboardMode = false,
                style = FrontendStyle.Bios
            )
        )
        assertFalse(
            shouldShowKeyboardFocusHighlight(
                hasFocus = true,
                isKeyboardMode = false,
                style = FrontendStyle.Material3Expressive
            )
        )
        assertFalse(
            shouldShowKeyboardFocusHighlight(
                hasFocus = true,
                isKeyboardMode = false,
                style = FrontendStyle.Miuix
            )
        )
        assertTrue(
            shouldShowModernFocusRing(
                hasFocus = true,
                isKeyboardMode = true,
                style = FrontendStyle.Material3Expressive
            )
        )
        assertTrue(
            shouldShowModernFocusRing(
                hasFocus = true,
                isKeyboardMode = true,
                style = FrontendStyle.Miuix
            )
        )
        assertFalse(
            shouldShowModernFocusRing(
                hasFocus = true,
                isKeyboardMode = true,
                style = FrontendStyle.Bios
            )
        )
    }

    @Test
    fun isKeyboardActivateKey_matchesEnterCenterAndSpace() {
        assertTrue(isKeyboardActivateKey(Key.Enter))
        assertTrue(isKeyboardActivateKey(Key.NumPadEnter))
        assertTrue(isKeyboardActivateKey(Key.DirectionCenter))
        assertTrue(isKeyboardActivateKey(Key.Spacebar))
        assertFalse(isKeyboardActivateKey(Key.DirectionDown))
        assertFalse(isKeyboardActivateKey(Key.Escape))
    }

    @Test
    fun resolveTextEditKeyDisposition_handlesSingleLineMultilineAndSearchDown() {
        assertEquals(
            TextEditKeyDisposition.ExitEditMode,
            resolveTextEditKeyDisposition(Key.Escape, singleLine = false, isCtrlPressed = false)
        )
        assertEquals(
            TextEditKeyDisposition.ExitEditMode,
            resolveTextEditKeyDisposition(Key.Enter, singleLine = true, isCtrlPressed = false)
        )
        assertEquals(
            TextEditKeyDisposition.PassThrough,
            resolveTextEditKeyDisposition(Key.Enter, singleLine = false, isCtrlPressed = false)
        )
        assertEquals(
            TextEditKeyDisposition.ExitEditMode,
            resolveTextEditKeyDisposition(Key.NumPadEnter, singleLine = false, isCtrlPressed = true)
        )
        assertEquals(
            TextEditKeyDisposition.MoveDownFromEdit,
            resolveTextEditKeyDisposition(
                Key.DirectionDown,
                singleLine = true,
                isCtrlPressed = false,
                moveDownExitsEdit = true
            )
        )
        assertEquals(
            TextEditKeyDisposition.PassThrough,
            resolveTextEditKeyDisposition(
                Key.DirectionDown,
                singleLine = true,
                isCtrlPressed = false,
                moveDownExitsEdit = false
            )
        )
    }

    @Test
    fun sliderStepping_handlesDiscreteAndContinuousRangesWithClamping() {
        assertEquals(-1, resolveSliderKeyStepDirection(Key.DirectionLeft))
        assertEquals(-1, resolveSliderKeyStepDirection(Key.Minus))
        assertEquals(1, resolveSliderKeyStepDirection(Key.DirectionRight))
        assertEquals(1, resolveSliderKeyStepDirection(Key.Plus))
        assertEquals(1, resolveSliderKeyStepDirection(Key.Equals))
        assertEquals(0, resolveSliderKeyStepDirection(Key.DirectionUp))

        // 0..10 with steps = 9 -> 10 intervals of 1.0f
        assertEquals(5f, computeSteppedSliderValue(4f, 0f..10f, steps = 9, direction = 1), 1e-4f)
        assertEquals(0f, computeSteppedSliderValue(0f, 0f..10f, steps = 9, direction = -1), 1e-4f)
        assertEquals(10f, computeSteppedSliderValue(10f, 0f..10f, steps = 9, direction = 1), 1e-4f)

        // Continuous 0..100 -> 5% (5.0f) per step
        assertEquals(55f, computeSteppedSliderValue(50f, 0f..100f, steps = 0, direction = 1), 1e-4f)
    }

    @Test
    fun cycleMenuHighlightIndex_wrapsAroundCleanly() {
        assertEquals(0, cycleMenuHighlightIndex(currentIndex = 0, itemCount = 0, delta = 1))
        assertEquals(2, cycleMenuHighlightIndex(currentIndex = 0, itemCount = 3, delta = -1))
        assertEquals(0, cycleMenuHighlightIndex(currentIndex = 2, itemCount = 3, delta = 1))
        assertEquals(1, cycleMenuHighlightIndex(currentIndex = 0, itemCount = 3, delta = 1))
        assertEquals(0, cycleMenuHighlightIndex(currentIndex = -1, itemCount = 3, delta = 1))
        assertEquals(2, cycleMenuHighlightIndex(currentIndex = -1, itemCount = 3, delta = -1))
    }
}
