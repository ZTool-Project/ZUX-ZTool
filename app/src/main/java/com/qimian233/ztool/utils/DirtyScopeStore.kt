package com.qimian233.ztool.utils

import android.os.Build
import com.qimian233.ztool.data.keys.PreferenceScopeRegistry
import com.qimian233.ztool.data.keys.Scope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Process-wide store tracking which hook scopes have uncommitted preference or file changes. */
object DirtyScopeStore {

    private val _dirtyScopes = MutableStateFlow<Set<Scope>>(emptySet())
    val dirtyScopes: StateFlow<Set<Scope>> = _dirtyScopes.asStateFlow()

    fun markDirty(vararg scopes: Scope) {
        if (scopes.isEmpty()) return
        _dirtyScopes.update { it + scopes }
    }

    fun markDirty(scopes: Collection<Scope>) {
        if (scopes.isEmpty()) return
        _dirtyScopes.update { it + scopes }
    }

    fun clearScopes(scopes: Collection<Scope>) {
        if (scopes.isEmpty()) return
        _dirtyScopes.update { it - scopes.toSet() }
    }

    fun clearAll() {
        _dirtyScopes.value = emptySet()
    }

    fun dirtyScopesFor(availableScopes: Collection<Scope>): Set<Scope> {
        if (availableScopes.isEmpty()) return emptySet()
        return _dirtyScopes.value intersect availableScopes.toSet()
    }

    fun onPreferencesCommitted(
        changedKeys: Set<String>,
        before: Map<String, Any?>,
        after: Map<String, Any?>,
        sdkInt: Int = Build.VERSION.SDK_INT
    ) {
        val dirtied = PreferenceScopeRegistry.resolveDirtyScopes(changedKeys, before, after, sdkInt)
        if (dirtied.isNotEmpty()) {
            markDirty(dirtied)
        }
    }
}
