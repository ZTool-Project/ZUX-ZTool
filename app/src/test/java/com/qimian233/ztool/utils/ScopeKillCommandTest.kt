package com.qimian233.ztool.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScopeKillCommandTest {

    @Test
    fun buildKillProcessPatternEscapesDotsAndAnchorsToPackageOrSubprocess() {
        assertEquals(
            """^com\.android\.systemui(:|$)""",
            ScopeUtils.buildKillProcessPattern("com.android.systemui")
        )
        assertEquals(
            """^com\.zui\.pp(:|$)""",
            ScopeUtils.buildKillProcessPattern("com.zui.pp")
        )
    }

    @Test
    fun buildKillProcessCommandQuotesPatternForPkill() {
        assertEquals(
            """pkill -f '^com\.android\.systemui(:|$)'""",
            ScopeUtils.buildKillProcessCommand("com.android.systemui")
        )
    }

    @Test
    fun buildKillProcessCommandSafelyEscapesSingleQuotes() {
        assertEquals(
            """pkill -f '^com\.example\.a'"'"'b(:|$)'""",
            ScopeUtils.buildKillProcessCommand("com.example.a'b")
        )
    }

    @Test
    fun patternMatchesMainProcessAndColonSubprocesses() {
        val systemUiRegex = Regex(ScopeUtils.buildKillProcessPattern("com.android.systemui"))
        assertTrue(systemUiRegex.containsMatchIn("com.android.systemui"))
        assertTrue(systemUiRegex.containsMatchIn("com.android.systemui:screenshot"))
        assertTrue(systemUiRegex.containsMatchIn("com.android.systemui:appclips.screenshot"))
        assertTrue(systemUiRegex.containsMatchIn("com.android.systemui:settings"))

        val sogouRegex = Regex(ScopeUtils.buildKillProcessPattern("com.sohu.inputmethod.sogou.oem"))
        assertTrue(sogouRegex.containsMatchIn("com.sohu.inputmethod.sogou.oem"))
        assertTrue(sogouRegex.containsMatchIn("com.sohu.inputmethod.sogou.oem:push"))
    }

    @Test
    fun patternRejectsSiblingPackagesNonLiteralDotsAndWrapperShells() {
        val zuiPpRegex = Regex(ScopeUtils.buildKillProcessPattern("com.zui.pp"))
        assertTrue(zuiPpRegex.containsMatchIn("com.zui.pp"))
        assertTrue(zuiPpRegex.containsMatchIn("com.zui.pp:remote"))
        assertFalse(zuiPpRegex.containsMatchIn("com.zui.pp.other"))
        assertFalse(zuiPpRegex.containsMatchIn("comXzuiXpp"))

        val systemUiRegex = Regex(ScopeUtils.buildKillProcessPattern("com.android.systemui"))
        assertFalse(systemUiRegex.containsMatchIn("com.android.systemui.extra"))
        assertFalse(systemUiRegex.containsMatchIn("comXandroidXsystemui"))
        assertFalse(systemUiRegex.containsMatchIn("su -c pkill -f '^com\\.android\\.systemui(:|$)'"))
        assertFalse(systemUiRegex.containsMatchIn("sh -c pkill -f '^com\\.android\\.systemui(:|$)'"))
        assertFalse(systemUiRegex.containsMatchIn("pkill -f ^com\\.android\\.systemui(:|$)"))
    }
}
