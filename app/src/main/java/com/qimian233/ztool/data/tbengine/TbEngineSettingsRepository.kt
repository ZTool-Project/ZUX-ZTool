package com.qimian233.ztool.data.tbengine

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.R
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.utils.LocalOtaOneshotToken
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.OtaCertBuilder
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.TbEngineRestartResult
import com.qimian233.ztool.viewmodel.TbEngineSettingsUiState
import java.io.File

class TbEngineSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun ensureCustomOtaParametersEnabled() {
        prefsUtils.saveBooleanSetting(KEY_CUSTOM_OTA_PARAMETERS, true)
    }

    /**
     * Generates the RSA-2048 key pair for local OTA re-signing when first needed.
     * Keys are stored Base64-encoded in `xposed_module_config` and never leave the device.
     */
    fun ensureOtaSigningKeys() {
        if (prefsUtils.loadStringSetting(KEY_OTA_PRIVATE_KEY, "").isNotEmpty() &&
            prefsUtils.loadStringSetting(KEY_OTA_PUBLIC_KEY, "").isNotEmpty()
        ) {
            ensureOtaCertificate()
            return
        }
        try {
            val keyPair = java.security.KeyPairGenerator.getInstance("RSA").run {
                initialize(2048)
                generateKeyPair()
            }
            prefsUtils.saveStringSetting(
                KEY_OTA_PRIVATE_KEY,
                android.util.Base64.encodeToString(
                    keyPair.private.encoded, android.util.Base64.NO_WRAP
                )
            )
            prefsUtils.saveStringSetting(
                KEY_OTA_PUBLIC_KEY,
                android.util.Base64.encodeToString(
                    keyPair.public.encoded, android.util.Base64.NO_WRAP
                )
            )
            ensureOtaCertificate()
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to generate OTA signing keys", e)
        }
    }

    /**
     * Generates a self-signed X.509 certificate from the existing key pair and
     * verifies DER parsing via `CertificateFactory` before persisting.
     */
    private fun ensureOtaCertificate() {
        val existingCertB64 = prefsUtils.loadStringSetting(KEY_OTA_CERT, "")
        val existingPubB64 = prefsUtils.loadStringSetting(KEY_OTA_PUBLIC_KEY, "")
        if (existingCertB64.isNotEmpty() && existingPubB64.isNotEmpty()) {
            val matches = try {
                val certDer = android.util.Base64.decode(existingCertB64, android.util.Base64.DEFAULT)
                val pubDer = android.util.Base64.decode(existingPubB64, android.util.Base64.DEFAULT)
                OtaCertBuilder.publicKeyFromCertificate(certDer).encoded.contentEquals(pubDer)
            } catch (_: Exception) {
                false
            }
            if (matches) return
            android.util.Log.w(TAG, "Stored OTA certificate does not match current public key; regenerating")
        }
        try {
            val kf = java.security.KeyFactory.getInstance("RSA")
            val private = kf.generatePrivate(
                java.security.spec.PKCS8EncodedKeySpec(
                    android.util.Base64.decode(
                        prefsUtils.loadStringSetting(KEY_OTA_PRIVATE_KEY, ""),
                        android.util.Base64.DEFAULT
                    )
                )
            )
            val public = kf.generatePublic(
                java.security.spec.X509EncodedKeySpec(
                    android.util.Base64.decode(
                        prefsUtils.loadStringSetting(KEY_OTA_PUBLIC_KEY, ""),
                        android.util.Base64.DEFAULT
                    )
                )
            )
            val cert = OtaCertBuilder.buildSelfSignedCertificate(private, public)
            OtaCertBuilder.toX509Certificate(cert)
            prefsUtils.saveStringSetting(
                KEY_OTA_CERT,
                android.util.Base64.encodeToString(cert, android.util.Base64.NO_WRAP)
            )
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to generate OTA certificate", e)
        }
    }

    /** Returns true when the current boot has an active oneshot token and matching live mount. */
    fun isLocalOtaSignArmed(): Boolean {
        val token = prefsUtils.loadStringSetting(KEY_OTA_SIGN_ONESHOT_TOKEN, "")
        if (token.isBlank()) return false

        if (!LocalOtaOneshotToken.isArmedForBoot(token, currentBootCount())) {
            prefsUtils.saveStringSetting(KEY_OTA_SIGN_ONESHOT_TOKEN, "")
            return false
        }

        val certDer = decodeStoredCertDer() ?: return false
        return isOtaCertMountedInUpdateEngine(certDer)
    }

    /**
     * Merges ZTool's OTA cert with the device's original `otacerts.zip`, bind-mounts it
     * inside `update_engine`'s mount namespace for the current boot, and arms a oneshot token.
     *
     * @return null on success, or a localized error message on failure.
     */
    fun armLocalOtaSigning(): String? {
        val certDer = decodeStoredCertDer()
            ?: return context.getString(R.string.tb_engine_cert_missing)

        val originalTmp = File.createTempFile("otacerts_orig", ".zip", context.cacheDir)
        val mergedTmp = File.createTempFile("otacerts_merged", ".zip", context.cacheDir)
        try {
            val pull = shellExecutor.executeRootScript(
                "cat \"$SYSTEM_OTACERTS_PATH\" > \"${originalTmp.absolutePath}\"",
                30
            )
            if (!pull.isSuccess) {
                return context.getString(
                    R.string.tb_engine_cert_mount_prepare_failed,
                    formatShellError(pull)
                )
            }

            try {
                mergeOtacerts(originalTmp, mergedTmp, certDer)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to prepare merged otacerts.zip", e)
                return context.getString(
                    R.string.tb_engine_cert_mount_prepare_failed,
                    e.message ?: e.javaClass.simpleName
                )
            }

            val mountScript = buildString {
                append(RESOLVE_UPDATE_ENGINE_AND_NSENTER)
                append("mkdir -p /data/ota_package || exit 1\n")
                append("cp -f \"${mergedTmp.absolutePath}\" \"$STAGED_OTACERTS_PATH\" || exit 1\n")
                append("chown 0:0 \"$STAGED_OTACERTS_PATH\" || exit 1\n")
                append("chmod 0644 \"$STAGED_OTACERTS_PATH\" || exit 1\n")
                append(
                    "(chcon --reference=\"$SYSTEM_OTACERTS_PATH\" \"$STAGED_OTACERTS_PATH\" 2>/dev/null || " +
                        "chcon u:object_r:system_file:s0 \"$STAGED_OTACERTS_PATH\") || exit 1\n"
                )
                append("if grep -q \" $SYSTEM_OTACERTS_PATH \" \"/proc/\$UE_PID/mountinfo\"; then\n")
                append("  \$NSENTER -t \"\$UE_PID\" -m -- umount \"$SYSTEM_OTACERTS_PATH\" || true\n")
                append("fi\n")
                append(
                    "\$NSENTER -t \"\$UE_PID\" -m -- mount -o bind " +
                        "\"$STAGED_OTACERTS_PATH\" \"$SYSTEM_OTACERTS_PATH\" || exit 1\n"
                )
                // Toybox remount,bind,ro hits EBUSY on /data dm-block; busybox handles MS_BIND|MS_RDONLY.
                append("set +e\n")
                append("for bb in $BUSYBOX_CANDIDATES; do\n")
                append("  if command -v \"\$bb\" >/dev/null 2>&1; then\n")
                append(
                    "    \$NSENTER -t \"\$UE_PID\" -m -- \"\$bb\" mount -o remount,ro,bind " +
                        "\"$SYSTEM_OTACERTS_PATH\" 2>/dev/null && break\n"
                )
                append("  fi\n")
                append("done\n")
                append("exit 0\n")
            }

            val mountResult = shellExecutor.executeRootScript(mountScript, 30)
            if (!mountResult.isSuccess || !isOtaCertMountedInUpdateEngine(certDer)) {
                return context.getString(
                    R.string.tb_engine_cert_mount_failed,
                    formatShellError(mountResult)
                )
            }

            val token = LocalOtaOneshotToken.create(currentBootCount())
            prefsUtils.saveStringSetting(KEY_OTA_SIGN_ONESHOT_TOKEN, token)
            return null
        } finally {
            originalTmp.delete()
            mergedTmp.delete()
        }
    }

    /**
     * Clears the oneshot arming token, unmounts `/system/etc/security/otacerts.zip` from
     * `update_engine` if mounted, and removes temporary staged files in `/data/ota_package`.
     *
     * @return null on success, or a localized error message on failure.
     */
    fun disarmLocalOtaSigning(): String? {
        prefsUtils.saveStringSetting(KEY_OTA_SIGN_ONESHOT_TOKEN, "")

        val unmountScript = buildString {
            append("set -- \$(pidof update_engine)\n")
            append("UE_PID=\"\$1\"\n")
            append("if [ -n \"\$UE_PID\" ] && grep -q \" $SYSTEM_OTACERTS_PATH \" \"/proc/\$UE_PID/mountinfo\"; then\n")
            append(RESOLVE_NSENTER_ONLY)
            append("  \$NSENTER -t \"\$UE_PID\" -m -- umount \"$SYSTEM_OTACERTS_PATH\" || exit 1\n")
            append("fi\n")
            append("rm -f \"$STAGED_OTACERTS_PATH\" \"$STAGED_PUBKEY_PEM_PATH\" || exit 1\n")
        }

        val result = shellExecutor.executeRootScript(unmountScript, 30)
        return if (result.isSuccess) {
            null
        } else {
            context.getString(R.string.tb_engine_cert_unmount_failed, formatShellError(result))
        }
    }

    private fun isOtaCertMountedInUpdateEngine(expectedCertDer: ByteArray): Boolean {
        val tmpOtacerts = File.createTempFile("otacerts_check", ".zip", context.cacheDir)
        return try {
            val verifyScript = buildString {
                append(RESOLVE_UPDATE_ENGINE_AND_NSENTER)
                append("grep -q \" $SYSTEM_OTACERTS_PATH \" \"/proc/\$UE_PID/mountinfo\" || exit 0\n")
                append(
                    "\$NSENTER -t \"\$UE_PID\" -m -- cat \"$SYSTEM_OTACERTS_PATH\" > " +
                        "\"${tmpOtacerts.absolutePath}\" && echo MOUNTED\n"
                )
            }
            val result = shellExecutor.executeRootScript(verifyScript, 15)
            result.isSuccess &&
                result.output.contains("MOUNTED") &&
                OtaCertBuilder.otacertsZipMatchesCertDer(
                    tmpOtacerts,
                    expectedCertDer,
                    ZTOOL_CERT_ENTRY_NAME
                )
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Failed to verify mounted otacerts.zip", e)
            false
        } finally {
            tmpOtacerts.delete()
        }
    }

    private fun decodeStoredCertDer(): ByteArray? {
        val certB64 = prefsUtils.loadStringSetting(KEY_OTA_CERT, "")
        if (certB64.isBlank()) return null
        return try {
            android.util.Base64.decode(certB64, android.util.Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun currentBootCount(): Int =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        }.getOrDefault(0).coerceAtLeast(0)

    private fun formatShellError(result: EnhancedShellExecutor.ShellResult): String {
        val combined = listOf(result.output, result.error)
            .filter { it.isNotBlank() }
            .joinToString(" | ")
            .trim()
        return if (combined.isNotEmpty()) {
            combined.take(400)
        } else {
            "exit=${result.exitCode}"
        }
    }

    /** Preserves all original entries and appends the ZTool certificate as a STORED PEM entry. */
    private fun mergeOtacerts(original: File, target: File, certDer: ByteArray) {
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(target)).use { zos ->
            val source = if (original.length() > 0) java.util.zip.ZipFile(original) else null
            try {
                if (source != null) {
                    for (entry in source.entries()) {
                        if (entry.name == ZTOOL_CERT_ENTRY_NAME) {
                            continue
                        }
                        val bytes = source.getInputStream(entry).readBytes()
                        val ne = java.util.zip.ZipEntry(entry.name).apply {
                            method = entry.method
                            if (method == java.util.zip.ZipEntry.STORED) {
                                size = bytes.size.toLong()
                                crc = java.util.zip.CRC32().apply { update(bytes) }.value
                            }
                            time = entry.time
                        }
                        zos.putNextEntry(ne)
                        zos.write(bytes)
                        zos.closeEntry()
                    }
                }
                val pem = buildString {
                    append("-----BEGIN CERTIFICATE-----\n")
                    android.util.Base64.encodeToString(certDer, android.util.Base64.NO_WRAP)
                        .chunked(64)
                        .forEach { append(it).append('\n') }
                    append("-----END CERTIFICATE-----\n")
                }.toByteArray(Charsets.UTF_8)
                val ne = java.util.zip.ZipEntry(ZTOOL_CERT_ENTRY_NAME).apply {
                    method = java.util.zip.ZipEntry.STORED
                    size = pem.size.toLong()
                    crc = java.util.zip.CRC32().apply { update(pem) }.value
                    time = System.currentTimeMillis()
                }
                zos.putNextEntry(ne)
                zos.write(pem)
                zos.closeEntry()
            } finally {
                source?.close()
            }
        }
    }

    fun loadState(): TbEngineSettingsUiState {
        return TbEngineSettingsUiState(
            disableAutoDownload = prefsUtils.loadBooleanSetting(KEY_DISABLE_AUTO_DOWNLOAD, false),
            disableAutoInstall = prefsUtils.loadBooleanSetting(KEY_DISABLE_AUTO_INSTALL, false),
            disableAppUpdate = prefsUtils.loadBooleanSetting(KEY_DISABLE_APP_UPDATE, false),
            disablePush = prefsUtils.loadBooleanSetting(KEY_DISABLE_PUSH, false),
            disableReporting = prefsUtils.loadBooleanSetting(KEY_DISABLE_REPORTING, false),
            signLocalOta = false,
            customVersion = prefsUtils.loadStringSetting(KEY_CUSTOM_OTA_TARGET_VERSION, ""),
            customDeviceId = prefsUtils.loadStringSetting(KEY_CUSTOM_OTA_TARGET_DEVICE_ID, ""),
            currentVersion = context.getString(R.string.system_update_loading_ellipsis),
            currentSn = context.getString(R.string.system_update_loading_ellipsis)
        )
    }

    fun saveDisableAutoDownload(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_AUTO_DOWNLOAD, enabled)
    }

    fun saveDisableAutoInstall(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_AUTO_INSTALL, enabled)
    }

    fun saveDisableAppUpdate(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_APP_UPDATE, enabled)
    }

    fun saveDisablePush(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_PUSH, enabled)
    }

    fun saveDisableReporting(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_DISABLE_REPORTING, enabled)
    }

    fun saveCustomVersion(value: String) {
        prefsUtils.saveStringSetting(KEY_CUSTOM_OTA_TARGET_VERSION, value)
    }

    fun saveCustomDeviceId(value: String) {
        prefsUtils.saveStringSetting(KEY_CUSTOM_OTA_TARGET_DEVICE_ID, value)
    }

    /**
     * Returns `Build.VERSION.INCREMENTAL` (`curfirmwarever` sent by tbengine),
     * falling back to `Build.DISPLAY`.
     */
    fun loadCurrentDeviceInfo(): TbEngineCurrentDeviceInfo {
        val version = Build.VERSION.INCREMENTAL?.takeIf { it.isNotEmpty() }
            ?: Build.DISPLAY?.takeIf { it.isNotEmpty() }
            ?: context.getString(R.string.common_unknown)
        val sn = getMachineSnByProps()?.takeIf { it.isNotEmpty() }
            ?: context.getString(R.string.common_unknown)
        return TbEngineCurrentDeviceInfo(version = version, sn = sn)
    }

    fun getMachineSn(): String? = getMachineSnByProps()

    fun restartScope(): TbEngineRestartResult {
        val scopes = ScopeUtils.getScopes(FeatureDestination.TbEngine)
        return when (val result = ScopeUtils.restartScope(scopes, shellExecutor)) {
            is ScopeUtils.RestartResult.Success -> TbEngineRestartResult.Success
            is ScopeUtils.RestartResult.PartialSuccess -> TbEngineRestartResult.Failure(
                "Partial failure: ${result.failed.joinToString()}"
            )
            is ScopeUtils.RestartResult.Failure -> TbEngineRestartResult.Failure(result.message)
        }
    }

    private fun getMachineSnByProps(): String? {
        val keys = listOf("ro.odm.lenovo.gsn", "ro.serialno", "ro.boot.serialno")
        for (key in keys) {
            val result = shellExecutor.executeRootCommand("getprop $key", 3)
            if (result.isSuccess && result.output.trim().isNotEmpty()) {
                return result.output.trim()
            }
        }
        return null
    }

    companion object {
        private const val TAG = "TbEngineSettings"
        private const val ZTOOL_CERT_ENTRY_NAME = "ztool_ota.x509.pem"
        private const val SYSTEM_OTACERTS_PATH = "/system/etc/security/otacerts.zip"
        private const val STAGED_OTACERTS_PATH = "/data/ota_package/ztool_otacerts.zip"
        private const val STAGED_PUBKEY_PEM_PATH = "/data/ota_package/ztool_ota_pub.pem"
        private const val BUSYBOX_CANDIDATES =
            "/data/adb/ksu/bin/busybox /data/adb/magisk/busybox /data/adb/ap/bin/busybox busybox"
        private const val RESOLVE_NSENTER_ONLY =
            "NSENTER=\$(command -v nsenter 2>/dev/null)\n" +
                "if [ -z \"\$NSENTER\" ]; then\n" +
                "  for bb in $BUSYBOX_CANDIDATES; do\n" +
                "    if command -v \"\$bb\" >/dev/null 2>&1; then NSENTER=\"\$bb nsenter\"; break; fi\n" +
                "  done\n" +
                "fi\n" +
                "[ -n \"\$NSENTER\" ] || { echo NO_NSENTER; exit 1; }\n"
        private const val RESOLVE_UPDATE_ENGINE_AND_NSENTER =
            "set -- \$(pidof update_engine)\n" +
                "UE_PID=\"\$1\"\n" +
                "[ -n \"\$UE_PID\" ] || { echo NO_UPDATE_ENGINE; exit 1; }\n" +
                RESOLVE_NSENTER_ONLY
        private val KEY_CUSTOM_OTA_PARAMETERS = PreferenceKeys.CUSTOM_OTA_PARAMETERS.name
        private val KEY_OTA_PRIVATE_KEY = PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY.name
        private val KEY_OTA_PUBLIC_KEY = PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY.name
        private val KEY_OTA_CERT = PreferenceKeys.TB_ENGINE_OTA_CERT.name
        private val KEY_OTA_SIGN_ONESHOT_TOKEN = PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN.name
        private val KEY_DISABLE_AUTO_DOWNLOAD = PreferenceKeys.DISABLE_TB_ENGINE_AUTO_DOWNLOAD.name
        private val KEY_DISABLE_AUTO_INSTALL = PreferenceKeys.DISABLE_TB_ENGINE_AUTO_INSTALL.name
        private val KEY_DISABLE_APP_UPDATE = PreferenceKeys.DISABLE_TB_ENGINE_APP_UPDATE.name
        private val KEY_DISABLE_PUSH = PreferenceKeys.DISABLE_TB_ENGINE_PUSH.name
        private val KEY_DISABLE_REPORTING = PreferenceKeys.DISABLE_TB_ENGINE_REPORTING.name
        private val KEY_CUSTOM_OTA_TARGET_VERSION = PreferenceKeys.CUSTOM_OTA_TARGET_VERSION_NAME.name
        private val KEY_CUSTOM_OTA_TARGET_DEVICE_ID = PreferenceKeys.CUSTOM_OTA_TARGET_DEVICE_ID.name
    }
}

data class TbEngineCurrentDeviceInfo(
    val version: String,
    val sn: String
)
