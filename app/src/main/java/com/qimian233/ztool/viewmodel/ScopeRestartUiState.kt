package com.qimian233.ztool.viewmodel

import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ScopeUtils

/** Shared ViewModel state for multi-target scope restart tracking and dialogs. */
data class ScopeRestartUiState(
    val dirtyScopes: Set<Scope> = emptySet(),
    val selectedRestartScopes: Set<Scope> = emptySet(),
    val showRestartScopeDialog: Boolean = false,
    val showRestartSystemDialog: Boolean = false,
    val isRestarting: Boolean = false
) {
    fun markDirty(vararg scopes: Scope): ScopeRestartUiState {
        val updated = dirtyScopes + scopes
        return if (updated == dirtyScopes) this else copy(dirtyScopes = updated)
    }

    fun openScopeDialog(): ScopeRestartUiState {
        if (isRestarting) return this
        return copy(
            selectedRestartScopes = dirtyScopes,
            showRestartScopeDialog = true
        )
    }

    fun dismissScopeDialog(): ScopeRestartUiState =
        copy(showRestartScopeDialog = false)

    fun toggleScope(scope: Scope): ScopeRestartUiState {
        val updated = if (scope in selectedRestartScopes) {
            selectedRestartScopes - scope
        } else {
            selectedRestartScopes + scope
        }
        return copy(selectedRestartScopes = updated)
    }

    fun openSystemDialog(): ScopeRestartUiState =
        copy(showRestartScopeDialog = false, showRestartSystemDialog = true)

    fun dismissSystemDialog(): ScopeRestartUiState =
        copy(showRestartSystemDialog = false)

    fun beginAppRestart(): ScopeRestartUiState =
        copy(showRestartScopeDialog = false, isRestarting = true)

    fun finishAppRestart(
        attempted: List<Scope>,
        result: ScopeUtils.RestartResult
    ): ScopeRestartUiState {
        val succeeded = when (result) {
            ScopeUtils.RestartResult.Success -> attempted.toSet()
            is ScopeUtils.RestartResult.PartialSuccess ->
                attempted.filterNot { it.packageName in result.failed }.toSet()
            is ScopeUtils.RestartResult.Failure -> emptySet()
        }
        return copy(
            isRestarting = false,
            dirtyScopes = dirtyScopes - succeeded
        )
    }
}
