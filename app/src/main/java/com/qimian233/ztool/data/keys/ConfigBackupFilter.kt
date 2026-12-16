package com.qimian233.ztool.data.keys

import java.util.TreeMap

/**
 * Filters device-bound keys (OTA signing keys/certs, migration flags, and local
 * backups/hints) out of config export and import payloads.
 */
object ConfigBackupFilter {

    private const val LEGACY_MODULE_PREFIX = "module_enabled_"

    val NON_TRANSFERABLE_KEYS: Set<String> = setOf(
        PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY.name,
        PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY.name,
        PreferenceKeys.TB_ENGINE_OTA_CERT.name,
        PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN.name,
        PreferenceKeys.IS_CONFIG_UPGRADED.name,
        PreferenceKeys.IS_SYSTEMUI_PERMISSION_CONFIRMED.name,
        PreferenceKeys.FIX_NIGHT_MODE_OVERRIDE.name,
        PreferenceKeys.FIX_SOC_TEMP_ZONE_INDEX_HINT.name,
        PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS.name,
        PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_PREVIOUS_VALUE.name,
        PreferenceKeys.ZUI_LAUNCHER_HOTSEAT_BACKUP.name,
        PreferenceKeys.TEST_HOOK.name
    )

    fun normalizeKey(key: String): String = key.replace(LEGACY_MODULE_PREFIX, "")

    fun isExcluded(key: String, extraExcludedKeys: Set<String> = emptySet()): Boolean {
        val normalized = normalizeKey(key)
        return normalized in NON_TRANSFERABLE_KEYS ||
            key in extraExcludedKeys ||
            normalized in extraExcludedKeys
    }

    fun filterForExport(
        settings: Map<String, Any>,
        extraExcludedKeys: Set<String> = emptySet()
    ): Map<String, Any> = filter(settings, extraExcludedKeys)

    fun filterForImport(
        settings: Map<String, Any>,
        extraExcludedKeys: Set<String> = emptySet()
    ): Map<String, Any> = filter(settings, extraExcludedKeys)

    private fun filter(
        settings: Map<String, Any>,
        extraExcludedKeys: Set<String>
    ): Map<String, Any> {
        val out = TreeMap<String, Any>()
        for ((key, value) in settings) {
            if (!isExcluded(key, extraExcludedKeys)) {
                out[key] = value
            }
        }
        return out
    }
}
