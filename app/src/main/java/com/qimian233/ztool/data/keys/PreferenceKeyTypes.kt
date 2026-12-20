package com.qimian233.ztool.data.keys

/** Typed SharedPreferences key binding a key name, default value, and restart [ScopeRule]. */
sealed interface PreferenceKey<out T : Any> {
    val name: String
    val default: T
    val scopeRule: ScopeRule
}

data class BoolKey(
    override val name: String,
    override val default: Boolean,
    override val scopeRule: ScopeRule = ScopeRule.None
) : PreferenceKey<Boolean>

data class IntKey(
    override val name: String,
    override val default: Int,
    override val scopeRule: ScopeRule = ScopeRule.None
) : PreferenceKey<Int>

data class LongKey(
    override val name: String,
    override val default: Long,
    override val scopeRule: ScopeRule = ScopeRule.None
) : PreferenceKey<Long>

data class FloatKey(
    override val name: String,
    override val default: Float,
    override val scopeRule: ScopeRule = ScopeRule.None
) : PreferenceKey<Float>

data class StringKey(
    override val name: String,
    override val default: String,
    override val scopeRule: ScopeRule = ScopeRule.None
) : PreferenceKey<String>

/** Self-registering container collecting typed [PreferenceKey] declarations in one place. */
abstract class PreferenceKeyRegistry {

    private val _booleanKeys = ArrayList<BoolKey>()
    private val _intKeys = ArrayList<IntKey>()
    private val _longKeys = ArrayList<LongKey>()
    private val _floatKeys = ArrayList<FloatKey>()
    private val _stringKeys = ArrayList<StringKey>()
    private val _allKeys = ArrayList<PreferenceKey<*>>()
    private val _keysByName = LinkedHashMap<String, PreferenceKey<*>>()

    val booleanKeys: List<BoolKey> get() = _booleanKeys
    val intKeys: List<IntKey> get() = _intKeys
    val longKeys: List<LongKey> get() = _longKeys
    val floatKeys: List<FloatKey> get() = _floatKeys
    val stringKeys: List<StringKey> get() = _stringKeys
    val allKeys: List<PreferenceKey<*>> get() = _allKeys

    /** Names of every typed key declared in this registry. */
    val allKeyNames: Set<String> get() = _keysByName.keys

    /** Returns the typed key matching [name], or null if [name] is unregistered. */
    fun findKey(name: String): PreferenceKey<*>? = _keysByName[name]

    /** Returns the typed default value for [name], or null if [name] is unregistered. */
    fun defaultValueOf(name: String): Any? = _keysByName[name]?.default

    fun isBooleanKey(name: String): Boolean = _keysByName[name] is BoolKey
    fun isIntKey(name: String): Boolean = _keysByName[name] is IntKey
    fun isLongKey(name: String): Boolean = _keysByName[name] is LongKey
    fun isFloatKey(name: String): Boolean = _keysByName[name] is FloatKey

    fun findBooleanKey(name: String): BoolKey? = _keysByName[name] as? BoolKey
    fun findIntKey(name: String): IntKey? = _keysByName[name] as? IntKey
    fun findLongKey(name: String): LongKey? = _keysByName[name] as? LongKey
    fun findFloatKey(name: String): FloatKey? = _keysByName[name] as? FloatKey
    fun findStringKey(name: String): StringKey? = _keysByName[name] as? StringKey

    private fun <K : PreferenceKey<*>> record(key: K, typedList: MutableList<K>): K {
        require(!_keysByName.containsKey(key.name)) {
            "Duplicate PreferenceKey name registered: ${key.name}"
        }
        typedList.add(key)
        _allKeys.add(key)
        _keysByName[key.name] = key
        return key
    }

    /** Builder binding a shared [ScopeRule] to every key registered through it. */
    protected inner class KeyGroup(val scopeRule: ScopeRule) {
        fun bool(name: String, default: Boolean): BoolKey =
            record(BoolKey(name, default, scopeRule), _booleanKeys)

        fun int(name: String, default: Int): IntKey =
            record(IntKey(name, default, scopeRule), _intKeys)

        fun long(name: String, default: Long): LongKey =
            record(LongKey(name, default, scopeRule), _longKeys)

        fun float(name: String, default: Float): FloatKey =
            record(FloatKey(name, default, scopeRule), _floatKeys)

        fun string(name: String, default: String): StringKey =
            record(StringKey(name, default, scopeRule), _stringKeys)
    }

    protected fun scopeGroup(rule: ScopeRule): KeyGroup = KeyGroup(rule)

    protected fun fixedScope(vararg scopes: Scope): KeyGroup =
        KeyGroup(ScopeRule.Fixed(*scopes))
}
