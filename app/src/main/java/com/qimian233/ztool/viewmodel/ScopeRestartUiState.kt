package com.qimian233.ztool.viewmodel

import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.DirtyScopeStore

/** Shared ViewModel state for multi-target scope restart dialogs. */
data class ScopeRestartUiState(
    val selectedRestartScopes: Set<Scope> = emptySet(),
    val showRestartScopeDialog: Boolean = false,
    val showRestartSystemDialog: Boolean = false,
    val isRestarting: Boolean = false
) {
    fun openScopeDialog(
        availableScopes: Collection<Scope>,
        dirtyScopes: Set<Scope> = DirtyScopeStore.dirtyScopes.value
    ): ScopeRestartUiState {
        if (isRestarting) return this
        return copy(
            selectedRestartScopes = dirtyScopes intersect availableScopes.toSet(),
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

    fun finishAppRestart(): ScopeRestartUiState =
        copy(isRestarting = false)
}
