package com.qimian233.ztool.data.home

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVersionUpgradeNoticeTest {

    @Test
    fun freshInstall_seedsHighestVersionWithoutPrompt() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 0,
            currentVersionCode = 2000,
            isFreshInstall = true
        )
        assertEquals(AppUpgradeNoticeDecision.SEED_WITHOUT_PROMPT, decision)
    }

    @Test
    fun upgradeFromPreTrackingVersion_updatesAndPrompts() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 0,
            currentVersionCode = 2000,
            isFreshInstall = false
        )
        assertEquals(AppUpgradeNoticeDecision.UPDATE_AND_PROMPT, decision)
    }

    @Test
    fun upgradeToHigherVersion_updatesAndPrompts() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 2000,
            currentVersionCode = 2001,
            isFreshInstall = false
        )
        assertEquals(AppUpgradeNoticeDecision.UPDATE_AND_PROMPT, decision)
    }

    @Test
    fun sameVersionRelaunch_makesNoChange() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 2000,
            currentVersionCode = 2000,
            isFreshInstall = false
        )
        assertEquals(AppUpgradeNoticeDecision.NO_CHANGE, decision)
    }

    @Test
    fun downgradeToLowerVersion_makesNoChange() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 2050,
            currentVersionCode = 2000,
            isFreshInstall = false
        )
        assertEquals(AppUpgradeNoticeDecision.NO_CHANGE, decision)
    }

    @Test
    fun nonPositiveCurrentVersion_makesNoChange() {
        val decision = HomeRepository.evaluateAppVersionUpgrade(
            storedHighestVersionCode = 0,
            currentVersionCode = 0,
            isFreshInstall = false
        )
        assertEquals(AppUpgradeNoticeDecision.NO_CHANGE, decision)
    }
}
