package com.qimian233.ztool.data.keys

/** Pure in-memory snapshot of a committed preference change; performs no I/O. */
data class PreferenceChange(
    val key: String,
    val before: Map<String, Any?>,
    val after: Map<String, Any?>,
    val sdkInt: Int
)

/** Declarative rule mapping one preference key to the scopes it dirties on change. */
sealed interface ScopeRule {
    /** Upper-bound scopes relevant under [sdkInt] (used for contract checks and pickers). */
    fun possibleScopes(sdkInt: Int): Set<Scope>

    /** Exact scopes dirtied by [change]; pure function over in-memory snapshots. */
    fun resolveDirty(change: PreferenceChange): Set<Scope>

    /** App-local or internal bookkeeping key that requires no scope restart. */
    data object None : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = emptySet()
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = emptySet()
    }

    /** Cross-app hook whose LSPosed scope is managed manually by the user. */
    data object UserManaged : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = emptySet()
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = emptySet()
    }

    /** Key that always affects a fixed set of scopes. */
    data class Fixed(val scopes: Set<Scope>) : ScopeRule {
        constructor(vararg scopes: Scope) : this(scopes.toSet())

        override fun possibleScopes(sdkInt: Int): Set<Scope> = scopes
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = scopes
    }

    /** Key whose target scopes depend only on the host Android SDK version. */
    data class BySdk(
        val allPossibleScopes: Set<Scope>,
        private val resolver: (sdkInt: Int) -> Set<Scope>
    ) : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = resolver(sdkInt)
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = resolver(change.sdkInt)
    }

    /** Key whose target scopes depend on before/after preference state in memory. */
    data class Conditional(
        val allPossibleScopes: Set<Scope>,
        private val resolver: (PreferenceChange) -> Set<Scope>
    ) : ScopeRule {
        override fun possibleScopes(sdkInt: Int): Set<Scope> = allPossibleScopes
        override fun resolveDirty(change: PreferenceChange): Set<Scope> = resolver(change)
    }
}

/** Lookup facade resolving restart [ScopeRule]s bound directly on [PreferenceKeys] entries. */
object PreferenceScopeRegistry {

    val rules: Map<String, ScopeRule> by lazy {
        PreferenceKeys.allKeys.associate { it.name to it.scopeRule }
    }

    /** Returns the [ScopeRule] registered for [key], or null if [key] is unregistered. */
    fun ruleFor(key: String): ScopeRule? = PreferenceKeys.findKey(key)?.scopeRule

    /** Resolves all scopes dirtied by committing [changedKeys] from [before] to [after]. */
    fun resolveDirtyScopes(
        changedKeys: Set<String>,
        before: Map<String, Any?>,
        after: Map<String, Any?>,
        sdkInt: Int
    ): Set<Scope> {
        if (changedKeys.isEmpty()) return emptySet()
        return buildSet {
            for (key in changedKeys) {
                val rule = ruleFor(key) ?: continue
                addAll(rule.resolveDirty(PreferenceChange(key, before, after, sdkInt)))
            }
        }
    }

    /** Returns the possible scopes for [key] under [sdkInt], or empty set if unregistered. */
    fun possibleScopesFor(key: String, sdkInt: Int): Set<Scope> =
        ruleFor(key)?.possibleScopes(sdkInt).orEmpty()
}
