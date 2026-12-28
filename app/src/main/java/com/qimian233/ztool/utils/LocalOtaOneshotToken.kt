package com.qimian233.ztool.utils

import java.util.UUID

/**
 * Per-boot oneshot arming token shared between ZTool and the `tbengine` hook.
 * Format: `"<bootCount>:<nonce>"`.
 */
object LocalOtaOneshotToken {

    /** Creates an arming token bound to [bootCount] with a unique [nonce]. */
    fun create(bootCount: Int, nonce: String = UUID.randomUUID().toString()): String {
        require(bootCount >= 0) { "bootCount must be non-negative: $bootCount" }
        require(nonce.isNotBlank() && ':' !in nonce) { "nonce must be non-blank and free of ':'" }
        return "$bootCount:$nonce"
    }

    /**
     * Returns true when [token] is bound to [currentBootCount] and has not yet been
     * recorded as [lastConsumedToken].
     */
    fun isArmedForBoot(
        token: String?,
        currentBootCount: Int,
        lastConsumedToken: String? = null
    ): Boolean {
        if (token.isNullOrBlank() || currentBootCount < 0) return false
        if (token == lastConsumedToken) return false
        val colonIndex = token.indexOf(':')
        if (colonIndex <= 0 || colonIndex == token.lastIndex) return false
        val tokenBootCount = token.substring(0, colonIndex).toIntOrNull() ?: return false
        val nonce = token.substring(colonIndex + 1)
        return tokenBootCount == currentBootCount && nonce.isNotBlank()
    }
}
