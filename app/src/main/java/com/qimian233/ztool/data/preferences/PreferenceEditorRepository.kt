package com.qimian233.ztool.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.FloatKey
import com.qimian233.ztool.data.keys.IntKey
import com.qimian233.ztool.data.keys.LongKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.StringKey
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.utils.ModulePreferencesUtils

/**
 * Backing preference files the editor can address. The xposed module config is
 * stored locally and mirrored to LSPosed remote preferences through
 * [ModulePreferencesUtils]; the theme file is local-only SharedPreferences.
 */
enum class PreferenceEditorTarget(val prefsFileName: String) {
    XPOSED_MODULE_CONFIG("xposed_module_config"),
    UI_THEME_PREFERENCES(ThemePreferenceKeys.PREF_NAME)
}

enum class PreferenceEditorFailureReason { TYPE_ERROR, KEY_NOT_FOUND, OTHER }

/** Result of one editor operation, rendered verbatim by the result card. */
sealed interface PreferenceEditOutcome {
    /** Read: the raw stored value with its actual Java type. */
    data class Read(
        val key: String,
        val value: Any?,
        val typeName: String,
        val viaRemote: Boolean?
    ) : PreferenceEditOutcome

    data class Write(
        val key: String,
        val writtenTypeName: String,
        val viaRemote: Boolean?
    ) : PreferenceEditOutcome

    data class Delete(
        val key: String,
        val viaRemote: Boolean?
    ) : PreferenceEditOutcome

    data class ListAll(val entries: Map<String, Any>) : PreferenceEditOutcome

    data class Failure(
        val reason: PreferenceEditorFailureReason,
        val message: String?
    ) : PreferenceEditOutcome
}

/** Read/write/list/delete contract for preference editor targets. */
interface PreferenceEditorDataSource {
    fun isRegisteredKey(target: PreferenceEditorTarget, key: String): Boolean
    fun read(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome
    fun write(
        target: PreferenceEditorTarget,
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): PreferenceEditOutcome
    fun delete(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome
    fun listAll(target: PreferenceEditorTarget): PreferenceEditOutcome
}

/** Read/write/list/delete access to the editor target preference files. */
class PreferenceEditorRepository internal constructor(
    private val moduleUtilsProvider: () -> ModulePreferencesUtils?,
    private val themePrefsProvider: () -> SharedPreferences?
) : PreferenceEditorDataSource {

    constructor(context: Context) : this(
        moduleUtilsProvider = { ModulePreferencesUtils(context.applicationContext ?: context) },
        themePrefsProvider = {
            try {
                (context.applicationContext ?: context).getSharedPreferences(
                    PreferenceEditorTarget.UI_THEME_PREFERENCES.prefsFileName,
                    Context.MODE_PRIVATE
                )
            } catch (_: Exception) {
                null
            }
        }
    )

    private val moduleUtils: ModulePreferencesUtils? by lazy { moduleUtilsProvider() }

    /** True when LSPosed remote sync is currently reachable for xposed_module_config. */
    val xposedViaRemote: Boolean
        get() = moduleUtils?.isRemoteSyncAvailable == true

    override fun isRegisteredKey(target: PreferenceEditorTarget, key: String): Boolean = when (target) {
        PreferenceEditorTarget.XPOSED_MODULE_CONFIG -> PreferenceKeys.findKey(key) != null
        PreferenceEditorTarget.UI_THEME_PREFERENCES -> ThemePreferenceKeys.findKey(key) != null
    }

    override fun read(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome = when (target) {
        PreferenceEditorTarget.XPOSED_MODULE_CONFIG -> readXposed(key)
        PreferenceEditorTarget.UI_THEME_PREFERENCES -> readTheme(key)
    }

    /**
     * Write with type clamping. [allowUnregisteredAsString] must only be true
     * after the caller has confirmed the unregistered-key warning with the user.
     */
    override fun write(
        target: PreferenceEditorTarget,
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): PreferenceEditOutcome = when (target) {
        PreferenceEditorTarget.XPOSED_MODULE_CONFIG ->
            writeXposedOutcome(key, rawValue, allowUnregisteredAsString)
        PreferenceEditorTarget.UI_THEME_PREFERENCES ->
            writeThemeOutcome(key, rawValue, allowUnregisteredAsString)
    }

    override fun delete(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome = when (target) {
        PreferenceEditorTarget.XPOSED_MODULE_CONFIG -> deleteXposed(key)
        PreferenceEditorTarget.UI_THEME_PREFERENCES -> deleteTheme(key)
    }

    override fun listAll(target: PreferenceEditorTarget): PreferenceEditOutcome = when (target) {
        PreferenceEditorTarget.XPOSED_MODULE_CONFIG -> listAllXposed()
        PreferenceEditorTarget.UI_THEME_PREFERENCES -> listAllTheme()
    }

    // Xposed module config (local SSOT + remote sync via ModulePreferencesUtils)

    private fun readXposed(key: String): PreferenceEditOutcome {
        val utils = moduleUtils ?: return storageFailure(PreferenceEditorTarget.XPOSED_MODULE_CONFIG)
        return try {
            if (!utils.containsSetting(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "key \"$key\" does not exist"
                )
            } else {
                val value = utils.readRawSetting(key)
                PreferenceEditOutcome.Read(
                    key = key,
                    value = value,
                    typeName = value?.javaClass?.simpleName ?: "null",
                    viaRemote = utils.isRemoteSyncAvailable
                )
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun writeXposedOutcome(
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): PreferenceEditOutcome {
        val utils = moduleUtils ?: return storageFailure(PreferenceEditorTarget.XPOSED_MODULE_CONFIG)
        return try {
            val writtenType = writeXposed(utils, key, rawValue, allowUnregisteredAsString)
                ?: return PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.TYPE_ERROR,
                    "value \"$rawValue\" does not match the registered type of \"$key\""
                )
            if (!utils.containsSetting(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.OTHER,
                    "commit did not persist the key"
                )
            } else {
                PreferenceEditOutcome.Write(
                    key = key,
                    writtenTypeName = writtenType,
                    viaRemote = utils.isRemoteSyncAvailable
                )
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun deleteXposed(key: String): PreferenceEditOutcome {
        val utils = moduleUtils ?: return storageFailure(PreferenceEditorTarget.XPOSED_MODULE_CONFIG)
        return try {
            if (!utils.containsSetting(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "key \"$key\" does not exist"
                )
            } else if (utils.removeSetting(key)) {
                PreferenceEditOutcome.Delete(
                    key = key,
                    viaRemote = utils.isRemoteSyncAvailable
                )
            } else {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.OTHER,
                    "commit returned false"
                )
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun listAllXposed(): PreferenceEditOutcome {
        val utils = moduleUtils ?: return storageFailure(PreferenceEditorTarget.XPOSED_MODULE_CONFIG)
        return try {
            PreferenceEditOutcome.ListAll(java.util.TreeMap(utils.getAllSettings()))
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun writeXposed(
        utils: ModulePreferencesUtils,
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): String? = when (PreferenceKeys.findKey(key)) {
        is BoolKey -> {
            val coerced = ModulePreferencesUtils.coerceBooleanValue(rawValue) ?: return null
            utils.saveBooleanSetting(key, coerced)
            "Boolean"
        }
        is IntKey -> {
            val coerced = ModulePreferencesUtils.coerceIntegerValue(rawValue) ?: return null
            utils.saveIntegerSetting(key, coerced)
            "Int"
        }
        is LongKey -> null
        is FloatKey -> {
            val coerced = ModulePreferencesUtils.coerceFloatValue(rawValue) ?: return null
            utils.saveFloatSetting(key, coerced)
            "Float"
        }
        is StringKey -> {
            utils.saveStringSetting(key, rawValue)
            "String"
        }
        null -> if (allowUnregisteredAsString) {
            utils.saveStringSetting(key, rawValue)
            "String"
        } else {
            null
        }
    }

    // Theme local prefs (backed by ThemePreferenceKeys)

    private fun readTheme(key: String): PreferenceEditOutcome {
        val prefs = themePrefsProvider()
            ?: return storageFailure(PreferenceEditorTarget.UI_THEME_PREFERENCES)
        return try {
            if (!prefs.all.containsKey(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "key \"$key\" does not exist"
                )
            } else {
                val value = prefs.all[key]
                PreferenceEditOutcome.Read(
                    key = key,
                    value = value,
                    typeName = value?.javaClass?.simpleName ?: "null",
                    viaRemote = null
                )
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun writeThemeOutcome(
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): PreferenceEditOutcome {
        val prefs = themePrefsProvider()
            ?: return storageFailure(PreferenceEditorTarget.UI_THEME_PREFERENCES)
        return try {
            val writtenType = writeTheme(prefs, key, rawValue, allowUnregisteredAsString)
                ?: return PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.TYPE_ERROR,
                    "value \"$rawValue\" does not match the registered type of \"$key\""
                )
            if (!prefs.contains(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.OTHER,
                    "commit did not persist the key"
                )
            } else {
                PreferenceEditOutcome.Write(
                    key = key,
                    writtenTypeName = writtenType,
                    viaRemote = null
                )
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun deleteTheme(key: String): PreferenceEditOutcome {
        val prefs = themePrefsProvider()
            ?: return storageFailure(PreferenceEditorTarget.UI_THEME_PREFERENCES)
        return try {
            if (!prefs.all.containsKey(key)) {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "key \"$key\" does not exist"
                )
            } else {
                @Suppress("ApplySharedPref")
                val success = prefs.edit().remove(key).commit()
                if (success) {
                    PreferenceEditOutcome.Delete(key = key, viaRemote = null)
                } else {
                    PreferenceEditOutcome.Failure(
                        PreferenceEditorFailureReason.OTHER,
                        "commit returned false"
                    )
                }
            }
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun listAllTheme(): PreferenceEditOutcome {
        val prefs = themePrefsProvider()
            ?: return storageFailure(PreferenceEditorTarget.UI_THEME_PREFERENCES)
        return try {
            PreferenceEditOutcome.ListAll(java.util.TreeMap(prefs.all))
        } catch (e: Exception) {
            PreferenceEditOutcome.Failure(PreferenceEditorFailureReason.OTHER, e.message)
        }
    }

    private fun writeTheme(
        prefs: SharedPreferences,
        key: String,
        rawValue: String,
        allowUnregisteredAsString: Boolean
    ): String? = when (ThemePreferenceKeys.findKey(key)) {
        is BoolKey -> {
            val coerced = ModulePreferencesUtils.coerceBooleanValue(rawValue) ?: return null
            prefs.edit(commit = true) { putBoolean(key, coerced) }
            "Boolean"
        }
        is IntKey -> {
            val coerced = ModulePreferencesUtils.coerceIntegerValue(rawValue) ?: return null
            prefs.edit(commit = true) { putInt(key, coerced) }
            "Int"
        }
        is LongKey -> {
            val coerced = ModulePreferencesUtils.coerceLongValue(rawValue) ?: return null
            prefs.edit(commit = true) { putLong(key, coerced) }
            "Long"
        }
        is FloatKey -> {
            val coerced = ModulePreferencesUtils.coerceFloatValue(rawValue) ?: return null
            prefs.edit(commit = true) { putFloat(key, coerced) }
            "Float"
        }
        is StringKey -> {
            prefs.edit(commit = true) { putString(key, rawValue) }
            "String"
        }
        null -> if (allowUnregisteredAsString) {
            prefs.edit(commit = true) { putString(key, rawValue) }
            "String"
        } else {
            null
        }
    }

    private fun storageFailure(target: PreferenceEditorTarget): PreferenceEditOutcome =
        PreferenceEditOutcome.Failure(
            PreferenceEditorFailureReason.OTHER,
            "cannot open preference file \"${target.prefsFileName}\""
        )
}
