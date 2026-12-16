package com.qimian233.ztool.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalOtaOneshotTokenTest {

    @Test
    fun create_bindsBootCountAndNonce() {
        val token = LocalOtaOneshotToken.create(bootCount = 12, nonce = "abc-123")
        assertTrue(token == "12:abc-123")
        assertTrue(LocalOtaOneshotToken.isArmedForBoot(token, currentBootCount = 12))
    }

    @Test
    fun isArmedForBoot_rejectsStaleBootCount() {
        val token = LocalOtaOneshotToken.create(bootCount = 12, nonce = "abc-123")
        assertFalse(LocalOtaOneshotToken.isArmedForBoot(token, currentBootCount = 13))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot(token, currentBootCount = 11))
    }

    @Test
    fun isArmedForBoot_rejectsConsumedTokenAndAllowsReArmWithNewNonce() {
        val firstToken = LocalOtaOneshotToken.create(bootCount = 12, nonce = "first")
        assertFalse(
            LocalOtaOneshotToken.isArmedForBoot(
                token = firstToken,
                currentBootCount = 12,
                lastConsumedToken = firstToken
            )
        )

        val secondToken = LocalOtaOneshotToken.create(bootCount = 12, nonce = "second")
        assertTrue(
            LocalOtaOneshotToken.isArmedForBoot(
                token = secondToken,
                currentBootCount = 12,
                lastConsumedToken = firstToken
            )
        )
    }

    @Test
    fun isArmedForBoot_rejectsMalformedTokensAndNegativeBootCount() {
        assertFalse(LocalOtaOneshotToken.isArmedForBoot(null, currentBootCount = 1))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot("", currentBootCount = 1))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot("1:", currentBootCount = 1))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot(":nonce", currentBootCount = 1))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot("abc:nonce", currentBootCount = 1))
        assertFalse(LocalOtaOneshotToken.isArmedForBoot("1:nonce", currentBootCount = -1))
    }
}
