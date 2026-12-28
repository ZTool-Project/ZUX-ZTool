package com.qimian233.ztool.viewmodel

import com.qimian233.ztool.data.keys.ScopeKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScopeRestartUiStateTest {

    @Test
    fun `openScopeDialog intersects dirty scopes with availableScopes`() {
        val state = ScopeRestartUiState().openScopeDialog(
            availableScopes = listOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI),
            dirtyScopes = setOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_SERVER, ScopeKeys.LAUNCHER)
        )

        assertEquals(setOf(ScopeKeys.SETTINGS), state.selectedRestartScopes)
        assertTrue(state.showRestartScopeDialog)
    }

    @Test
    fun `openScopeDialog is ignored while restarting`() {
        val initial = ScopeRestartUiState(isRestarting = true)

        val opened = initial.openScopeDialog(
            availableScopes = listOf(ScopeKeys.LAUNCHER),
            dirtyScopes = setOf(ScopeKeys.LAUNCHER)
        )

        assertEquals(initial, opened)
        assertFalse(opened.showRestartScopeDialog)
    }

    @Test
    fun `toggleScope adds and removes selected scopes`() {
        val state = ScopeRestartUiState()
            .toggleScope(ScopeKeys.OTA)
            .toggleScope(ScopeKeys.SETTINGS)
            .toggleScope(ScopeKeys.OTA)

        assertEquals(setOf(ScopeKeys.SETTINGS), state.selectedRestartScopes)
    }

    @Test
    fun `beginAppRestart and finishAppRestart manage restarting flag`() {
        val restarting = ScopeRestartUiState(showRestartScopeDialog = true).beginAppRestart()
        assertFalse(restarting.showRestartScopeDialog)
        assertTrue(restarting.isRestarting)

        val finished = restarting.finishAppRestart()
        assertFalse(finished.isRestarting)
    }

    @Test
    fun `openSystemDialog and dismissSystemDialog manage system reboot dialog visibility`() {
        val opened = ScopeRestartUiState(showRestartScopeDialog = true).openSystemDialog()
        assertFalse(opened.showRestartScopeDialog)
        assertTrue(opened.showRestartSystemDialog)

        val dismissed = opened.dismissSystemDialog()
        assertFalse(dismissed.showRestartSystemDialog)
    }
}
