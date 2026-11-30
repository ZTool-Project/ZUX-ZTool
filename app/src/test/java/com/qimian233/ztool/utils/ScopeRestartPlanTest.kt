package com.qimian233.ztool.utils

import com.qimian233.ztool.data.keys.ScopeKeys
import org.junit.Assert.assertEquals
import org.junit.Test

class ScopeRestartPlanTest {

    @Test
    fun singleNonRebootScopesReturnSingleAppPlan() {
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(listOf(ScopeKeys.SETTINGS)),
            ScopeUtils.planRestart(listOf(ScopeKeys.SETTINGS))
        )
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(listOf(ScopeKeys.SYSTEM_UI)),
            ScopeUtils.planRestart(listOf(ScopeKeys.SYSTEM_UI))
        )
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(listOf(ScopeKeys.LAUNCHER)),
            ScopeUtils.planRestart(listOf(ScopeKeys.LAUNCHER))
        )
    }

    @Test
    fun mixedNonRebootCombinationsOrderAmStopBeforeKillAll() {
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(listOf(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)),
            ScopeUtils.planRestart(listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER))
        )
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(
                listOf(ScopeKeys.SETTINGS, ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)
            ),
            ScopeUtils.planRestart(
                listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.SETTINGS, ScopeKeys.LAUNCHER)
            )
        )
    }

    @Test
    fun systemServerAloneOrWithOtherScopesPromotesToRebootSystem() {
        assertEquals(
            ScopeUtils.RestartPlan.RebootSystem,
            ScopeUtils.planRestart(listOf(ScopeKeys.SYSTEM_SERVER))
        )
        assertEquals(
            ScopeUtils.RestartPlan.RebootSystem,
            ScopeUtils.planRestart(listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.SYSTEM_SERVER))
        )
        assertEquals(
            ScopeUtils.RestartPlan.RebootSystem,
            ScopeUtils.planRestart(
                listOf(ScopeKeys.SETTINGS, ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_SERVER)
            )
        )
        assertEquals(
            ScopeUtils.RestartPlan.RebootSystem,
            ScopeUtils.planRestart(
                listOf(
                    ScopeKeys.SETTINGS,
                    ScopeKeys.SYSTEM_UI,
                    ScopeKeys.LAUNCHER,
                    ScopeKeys.SYSTEM_SERVER
                )
            )
        )
    }

    @Test
    fun deduplicatesScopesAndHandlesEmptyInput() {
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(emptyList()),
            ScopeUtils.planRestart(emptyList())
        )
        assertEquals(
            ScopeUtils.RestartPlan.RestartApps(listOf(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)),
            ScopeUtils.planRestart(
                listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_UI)
            )
        )
    }
}
