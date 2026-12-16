package com.qimian233.ztool.data.keys

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBackupFilterTest {

    @Test
    fun nonTransferableKeys_areAllDeclaredInPreferenceKeys() {
        val missing = ConfigBackupFilter.NON_TRANSFERABLE_KEYS - PreferenceKeys.allKeyNames
        assertTrue("Unknown keys in NON_TRANSFERABLE_KEYS: $missing", missing.isEmpty())
    }

    @Test
    fun filterForExportAndImport_dropsDeviceBoundAndInternalKeys() {
        val input: Map<String, Any> = mapOf(
            PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY.name to "priv-b64",
            PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY.name to "pub-b64",
            PreferenceKeys.TB_ENGINE_OTA_CERT.name to "cert-b64",
            PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN.name to "42:nonce-1",
            PreferenceKeys.IS_CONFIG_UPGRADED.name to true,
            PreferenceKeys.FIX_SOC_TEMP_ZONE_INDEX_HINT.name to 12,
            "module_enabled_${PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY.name}" to "legacy-priv",
            PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name to true,
            PreferenceKeys.DISABLE_FLAG_SECURE.name to true,
            PreferenceKeys.CUSTOM_LAUNCHER_ROW.name to 5
        )

        val exported = ConfigBackupFilter.filterForExport(input)
        val imported = ConfigBackupFilter.filterForImport(input)

        val expected = mapOf<String, Any>(
            PreferenceKeys.CUSTOM_LAUNCHER_ROW.name to 5,
            PreferenceKeys.DISABLE_FLAG_SECURE.name to true,
            PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name to true
        )
        assertEquals(expected, exported)
        assertEquals(expected, imported)
        assertFalse(exported.containsKey(PreferenceKeys.TB_ENGINE_OTA_CERT.name))
        assertFalse(exported.containsKey(PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN.name))
    }

    @Test
    fun extraExcludedKeys_filtersCustomKeysOnExportAndImport() {
        val input: Map<String, Any> = mapOf(
            PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name to true,
            PreferenceKeys.DISABLE_FLAG_SECURE.name to true,
            PreferenceKeys.CUSTOM_LAUNCHER_ROW.name to 5
        )
        val extra = setOf(PreferenceKeys.DISABLE_FLAG_SECURE.name)

        val exported = ConfigBackupFilter.filterForExport(input, extra)
        val imported = ConfigBackupFilter.filterForImport(input, extra)

        val expected = mapOf<String, Any>(
            PreferenceKeys.CUSTOM_LAUNCHER_ROW.name to 5,
            PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name to true
        )
        assertEquals(expected, exported)
        assertEquals(expected, imported)
    }
}
