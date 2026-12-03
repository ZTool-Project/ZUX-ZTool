package com.qimian233.ztool.viewmodel

import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.utils.ScopeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScopeRestartUiStateTest {

    @Test
    fun `markDirty accumulates scopes and openScopeDialog pre-selects them`() {
        val state = ScopeRestartUiState()
            .markDirty(ScopeKeys.SETTINGS)
            .markDirty(ScopeKeys.SYSTEM_UI, ScopeKeys.SETTINGS)
            .openScopeDialog()

        assertEquals(setOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI), state.dirtyScopes)
        assertEquals(setOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI), state.selectedRestartScopes)
        assertTrue(state.showRestartScopeDialog)
    }

    @Test
    fun `openScopeDialog is ignored while restarting`() {
        val initial = ScopeRestartUiState(
            dirtyScopes = setOf(ScopeKeys.LAUNCHER),
            isRestarting = true
        )

        val opened = initial.openScopeDialog()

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
    fun `finishAppRestart clears dirty scopes according to result`() {
        val dirty = ScopeRestartUiState(
            dirtyScopes = setOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER),
            showRestartScopeDialog = true
        ).beginAppRestart()

        assertFalse(dirty.showRestartScopeDialog)
        assertTrue(dirty.isRestarting)

        val partial = dirty.finishAppRestart(
            attempted = listOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI),
            result = ScopeUtils.RestartResult.PartialSuccess(listOf(ScopeKeys.SYSTEM_UI.packageName))
        )
        assertFalse(partial.isRestarting)
        assertEquals(setOf(ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER), partial.dirtyScopes)

        val failed = partial.beginAppRestart().finishAppRestart(
            attempted = listOf(ScopeKeys.SYSTEM_UI),
            result = ScopeUtils.RestartResult.Failure("boom")
        )
        assertEquals(setOf(ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER), failed.dirtyScopes)

        val succeeded = failed.beginAppRestart().finishAppRestart(
            attempted = listOf(ScopeKeys.SYSTEM_UI, ScopeKeys.LAUNCHER),
            result = ScopeUtils.RestartResult.Success
        )
        assertTrue(succeeded.dirtyScopes.isEmpty())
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
