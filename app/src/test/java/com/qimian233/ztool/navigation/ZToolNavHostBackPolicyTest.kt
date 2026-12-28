package com.qimian233.ztool.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers non-predictive back interception rules and target-suffixed root route parsing.
 */
class ZToolNavHostBackPolicyTest {

    @Test
    fun canPopNavigationBackStack_requiresCurrentAndPreviousEntries() {
        assertFalse(
            canPopNavigationBackStack(
                hasCurrentBackStackEntry = false,
                hasPreviousBackStackEntry = false
            )
        )
        assertFalse(
            canPopNavigationBackStack(
                hasCurrentBackStackEntry = true,
                hasPreviousBackStackEntry = false
            )
        )
        assertFalse(
            canPopNavigationBackStack(
                hasCurrentBackStackEntry = false,
                hasPreviousBackStackEntry = true
            )
        )
        assertTrue(
            canPopNavigationBackStack(
                hasCurrentBackStackEntry = true,
                hasPreviousBackStackEntry = true
            )
        )
    }

    @Test
    fun shouldInterceptNonPredictiveBack_onlyWhenDisabledAndPoppable() {
        assertFalse(
            shouldInterceptNonPredictiveBack(
                predictiveBackGestureEnabled = true,
                hasCurrentBackStackEntry = true,
                hasPreviousBackStackEntry = true
            )
        )
        assertFalse(
            shouldInterceptNonPredictiveBack(
                predictiveBackGestureEnabled = false,
                hasCurrentBackStackEntry = true,
                hasPreviousBackStackEntry = false
            )
        )
        assertFalse(
            shouldInterceptNonPredictiveBack(
                predictiveBackGestureEnabled = false,
                hasCurrentBackStackEntry = false,
                hasPreviousBackStackEntry = false
            )
        )
        assertTrue(
            shouldInterceptNonPredictiveBack(
                predictiveBackGestureEnabled = false,
                hasCurrentBackStackEntry = true,
                hasPreviousBackStackEntry = true
            )
        )
    }

    @Test
    fun resolveEffectivePredictiveBackEnabled_disabledInBiosMode() {
        assertFalse(resolveEffectivePredictiveBackEnabled(predictiveBackGestureEnabled = true, isBios = true))
        assertFalse(resolveEffectivePredictiveBackEnabled(predictiveBackGestureEnabled = false, isBios = true))
        assertTrue(resolveEffectivePredictiveBackEnabled(predictiveBackGestureEnabled = true, isBios = false))
        assertFalse(resolveEffectivePredictiveBackEnabled(predictiveBackGestureEnabled = false, isBios = false))
    }

    @Test
    fun mainRouteFromName_handlesTargetQueryAndNull() {
        assertEquals(MainRoute.Home, MainRoute.fromName("Home?target={target}"))
        assertNull(MainRoute.fromName(null))
    }
}
