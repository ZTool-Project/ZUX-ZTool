package com.qimian233.ztool.data.keys

/** Typed SharedPreferences key binding a key name to its default value. */
sealed interface PreferenceKey<out T : Any> {
    val name: String
    val default: T
}

data class BoolKey(override val name: String, override val default: Boolean) : PreferenceKey<Boolean>
data class IntKey(override val name: String, override val default: Int) : PreferenceKey<Int>
data class LongKey(override val name: String, override val default: Long) : PreferenceKey<Long>
data class FloatKey(override val name: String, override val default: Float) : PreferenceKey<Float>
data class StringKey(override val name: String, override val default: String) : PreferenceKey<String>
