package com.qimian233.ztool.utils

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.qimian233.ztool.XposedServiceBridge
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.ConfigBackupFilter
import com.qimian233.ztool.data.keys.FloatKey
import com.qimian233.ztool.data.keys.IntKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.StringKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.TreeMap

/**
 * Local-first SharedPreferences wrapper for `xposed_module_config`.
 *
 * Reads and writes the app-local file as the single source of truth, mirrors
 * mutations to LSPosed remote preferences when bound, and reconciles diffs
 * through [onServiceBind].
 */
class ModulePreferencesUtils(
    context: Context
) {
    private val appContext: Context = context.applicationContext ?: context
    private val engine: ModulePreferencesSyncEngine = getOrCreateEngine(appContext)

    /** True when the LSPosed remote preferences service is currently reachable. */
    val isRemoteSyncAvailable: Boolean
        get() = engine.isRemoteAvailable()

    /** True when [featureName] is present in local preferences. */
    fun containsSetting(featureName: String): Boolean = engine.containsSetting(featureName)

    /** Returns the raw stored value for [featureName], or null if absent. */
    fun readRawSetting(featureName: String): Any? = engine.readRawSetting(featureName)

    // Typed PreferenceKey overloads

    fun load(key: BoolKey): Boolean = loadBooleanSetting(key.name, key.default)
    fun save(key: BoolKey, value: Boolean): Boolean = saveBooleanSetting(key.name, value)

    fun load(key: IntKey): Int = loadIntegerSetting(key.name, key.default)
    fun save(key: IntKey, value: Int) {
        saveIntegerSetting(key.name, value)
    }

    fun load(key: FloatKey): Float = loadFloatSetting(key.name, key.default)
    fun save(key: FloatKey, value: Float) {
        saveFloatSetting(key.name, value)
    }

    fun load(key: StringKey): String = loadStringSetting(key.name, key.default)
    fun save(key: StringKey, value: String) {
        saveStringSetting(key.name, value)
    }

    // Boolean

    fun loadBooleanSetting(featureName: String, defaultValue: Boolean): Boolean =
        engine.loadBooleanSetting(featureName, defaultValue)

    fun saveBooleanSetting(featureName: String, value: Boolean): Boolean =
        engine.saveBooleanSetting(featureName, value)

    // String

    fun loadStringSetting(featureName: String, defaultValue: String): String =
        engine.loadStringSetting(featureName, defaultValue)

    fun saveStringSetting(featureName: String, value: String) {
        engine.saveStringSetting(featureName, value)
    }

    // Int

    fun saveIntegerSetting(featureName: String, value: Int) {
        engine.saveIntegerSetting(featureName, value)
    }

    fun loadIntegerSetting(featureName: String, defaultValue: Int): Int =
        engine.loadIntegerSetting(featureName, defaultValue)

    // Float

    fun saveFloatSetting(featureName: String, value: Float) {
        engine.saveFloatSetting(featureName, value)
    }

    fun loadFloatSetting(featureName: String, defaultValue: Float): Float =
        engine.loadFloatSetting(featureName, defaultValue)

    /** Removes [featureName] from local preferences and mirrors the deletion to remote. */
    fun removeSetting(featureName: String): Boolean = engine.removeSetting(featureName)

    // Batch operations

    fun clearAllSettings() {
        engine.clearAllSettings()
    }

    fun getAllSettings(): Map<String, Any> = engine.getAllSettings()

    // JSON serialization

    fun getAllSettingsAsJSON(excludedKeys: Set<String> = emptySet()): String? {
        return try {
            val filtered = ConfigBackupFilter.filterForExport(getAllSettings(), excludedKeys)
            val gson = GsonBuilder()
                .setPrettyPrinting()
                .create()
            gson.toJson(filtered)
        } catch (_: Exception) {
            null
        }
    }

    // Config restore

    fun writeJSONToSharedPrefs(jsonString: String, excludedKeys: Set<String> = emptySet()) {
        val mapToWrite = jsonToHashMap(jsonString)
        val filtered = ConfigBackupFilter.filterForImport(mapToWrite, excludedKeys)
        writeConfigToSharedPrefs(filtered)
    }

    /**
     * Writes [mapToWrite] into SharedPreferences in one local commit and one
     * remote commit, inferring types via [PreferenceKeys].
     */
    fun writeConfigToSharedPrefs(mapToWrite: Map<String, Any>) {
        engine.writeConfigToSharedPrefs(mapToWrite)
    }

    companion object {
        private const val PREFS_NAME = "xposed_module_config"
        private const val SYNC_META_PREFS_NAME = "ztool_prefs_sync_meta"
        private const val TAG = "ZToolXposedModulePrefsUtils"

        private val engineLock = Any()

        @Volatile
        private var sharedEngine: ModulePreferencesSyncEngine? = null

        private val _preferenceRevision = MutableStateFlow(0L)

        /** Monotonic counter bumped whenever `xposed_module_config` mutates or bootstraps. */
        val preferenceRevisionFlow: StateFlow<Long> = _preferenceRevision.asStateFlow()

        private fun getOrCreateEngine(appContext: Context): ModulePreferencesSyncEngine {
            return sharedEngine ?: synchronized(engineLock) {
                sharedEngine ?: createEngine(appContext).also { sharedEngine = it }
            }
        }

        private fun createEngine(appContext: Context): ModulePreferencesSyncEngine {
            val localPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val metaPrefs = appContext.getSharedPreferences(SYNC_META_PREFS_NAME, Context.MODE_PRIVATE)
            return ModulePreferencesSyncEngine(
                localPrefs = localPrefs,
                metaPrefs = metaPrefs,
                remotePrefsProvider = { XposedServiceBridge.currentService?.getRemotePreferences(PREFS_NAME) },
                log = { level, msg, err ->
                    when (level) {
                        ModulePreferencesSyncEngine.LOG_DEBUG ->
                            if (err != null) Log.d(TAG, msg, err) else Log.d(TAG, msg)
                        ModulePreferencesSyncEngine.LOG_INFO ->
                            if (err != null) Log.i(TAG, msg, err) else Log.i(TAG, msg)
                        ModulePreferencesSyncEngine.LOG_WARN ->
                            if (err != null) Log.w(TAG, msg, err) else Log.w(TAG, msg)
                        else ->
                            if (err != null) Log.e(TAG, msg, err) else Log.e(TAG, msg)
                    }
                },
                onCommitted = { changedKeys, before, after ->
                    DirtyScopeStore.onPreferencesCommitted(changedKeys, before, after)
                    _preferenceRevision.update { it + 1L }
                }
            )
        }

        /** Reconciles local SSOT and remote preferences when XposedService binds. */
        internal fun onServiceBind(context: Context): ModulePreferencesSyncEngine.SyncOutcome {
            val appContext = context.applicationContext ?: context
            return getOrCreateEngine(appContext).reconcileWithRemote().also { outcome ->
                if (outcome == ModulePreferencesSyncEngine.SyncOutcome.BOOTSTRAPPED_FROM_REMOTE) {
                    _preferenceRevision.update { it + 1L }
                }
            }
        }

        fun getAllSettingsAsJSON(
            context: Context,
            excludedKeys: Set<String> = emptySet()
        ): String? {
            return try {
                val utils = ModulePreferencesUtils(context)
                val result = utils.getAllSettingsAsJSON(excludedKeys)
                Log.d(TAG, "Successfully converted sharedprefs to json string")
                result
            } catch (e: Exception) {
                Log.e(TAG, "Failed to convert sharedprefs to json string$e")
                null
            }
        }

        fun restoreConfig(
            context: Context,
            jsonToRestore: String,
            excludedKeys: Set<String> = emptySet()
        ) {
            try {
                val utils = ModulePreferencesUtils(context)
                utils.writeJSONToSharedPrefs(jsonToRestore, excludedKeys)
                Log.d(TAG, "Successfully restored config from file.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restore config from file, $e")
            }
        }

        fun jsonToHashMap(jsonString: String): Map<String, Any> {
            return try {
                val gson = Gson()
                val type = object : TypeToken<Map<String, Any>>() {}.type
                val map: Map<String, Any> = gson.fromJson(jsonString, type)
                processMapValues(map)
            } catch (e: Exception) {
                Log.e("JsonToMapConverter", "JSON conversion failed", e)
                emptyMap()
            }
        }

        private fun processMapValues(map: Map<String, Any>): Map<String, Any> {
            val processedMap = TreeMap<String, Any>()
            for ((key, value) in map) {
                when (value) {
                    is Double -> {
                        processedMap[key] = if (value % 1 == 0.0) value.toInt() else value
                    }
                    is Number -> {
                        processedMap[key] = if (value.toDouble() % 1 == 0.0)
                            value.toInt() else value.toFloat()
                    }
                    else -> processedMap[key] = value
                }
            }
            return processedMap
        }

        fun coerceFloatValue(value: Any?): Float? {
            return when (value) {
                is Number -> value.toFloat()
                is Boolean -> if (value) 1.0f else 0.0f
                is String -> value.toFloatOrNull()
                else -> null
            }
        }

        fun coerceIntegerValue(value: Any?): Int? {
            return when (value) {
                is Number -> {
                    val doubleValue = value.toDouble()
                    if (doubleValue % 1 == 0.0) value.toInt() else null
                }
                is Boolean -> if (value) 1 else 0
                is String -> {
                    value.toIntOrNull()
                        ?: value.toFloatOrNull()?.let {
                            if (it % 1 == 0.0f) it.toInt() else null
                        }
                }
                else -> null
            }
        }

        fun coerceLongValue(value: Any?): Long? {
            return when (value) {
                is Long -> value
                is Int -> value.toLong()
                is Short -> value.toLong()
                is Byte -> value.toLong()
                is Number -> {
                    val doubleValue = value.toDouble()
                    if (
                        doubleValue.isFinite() &&
                        doubleValue % 1.0 == 0.0 &&
                        doubleValue >= Long.MIN_VALUE.toDouble() &&
                        doubleValue <= Long.MAX_VALUE.toDouble()
                    ) {
                        doubleValue.toLong()
                    } else {
                        null
                    }
                }
                is Boolean -> if (value) 1L else 0L
                is String -> {
                    val trimmed = value.trim()
                    trimmed.toLongOrNull()
                        ?: trimmed.toDoubleOrNull()?.let {
                            if (
                                it.isFinite() &&
                                it % 1.0 == 0.0 &&
                                it >= Long.MIN_VALUE.toDouble() &&
                                it <= Long.MAX_VALUE.toDouble()
                            ) {
                                it.toLong()
                            } else {
                                null
                            }
                        }
                }
                else -> null
            }
        }

        fun coerceBooleanValue(value: Any?): Boolean? {
            return when (value) {
                is Boolean -> value
                is Number -> {
                    val doubleValue = value.toDouble()
                    if (doubleValue == 0.0 || doubleValue == 1.0) doubleValue == 1.0 else null
                }
                is String -> {
                    val trimmed = value.trim()
                    when {
                        trimmed.equals("true", ignoreCase = true) || trimmed == "1" -> true
                        trimmed.equals("false", ignoreCase = true) || trimmed == "0" -> false
                        else -> null
                    }
                }
                else -> null
            }
        }

        fun coerceStringValue(value: Any?): String? = value?.toString()
    }
}
