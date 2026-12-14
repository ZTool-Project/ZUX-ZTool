package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Environment
import android.system.Os
import android.util.Base64
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.ota.LocalOtaSafContract
import com.qimian233.ztool.utils.OtaCertBuilder
import io.github.libxposed.api.XposedModuleInterface
import java.io.File
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Re-signs local `/sdcard/ota.zip` packages inside tbengine before install.
 * Injects `public_key` into `UpdateEngine.applyPayload` when enabled.
 */
@SuppressLint("PrivateApi")
class SignTbEngineLocalOta : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.TB_ENGINE.packageName)

    companion object {
        private const val PUBLIC_KEY_PROPERTY = "public_key"
        private const val PUBLIC_KEY_PEM_PATH = "/data/ota_package/ztool_ota_pub.pem"
        private const val SYSTEM_OTACERTS_PATH = "/system/etc/security/otacerts.zip"
        private const val ZTOOL_CERT_ENTRY_NAME = "ztool_ota.x509.pem"
        private const val OTA_PACKAGE_MANAGER_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageManager"
        private const val OTA_PACKAGE_INFO_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageInfo"
    }

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        // 1. Intercept the local install workflow: re-sign before the copy
        try {
            val swfAbInstallingClass = classLoader.loadClass(
                "com.lenovo.tbengine.core.services.SwfABInstalling"
            )
            val doMyPrimaryJob = findMethod(swfAbInstallingClass, "doMyPrimaryJob")
            hookWithId(doMyPrimaryJob, "tbengine_local_ota_sign") { chain ->
                if (isEnabled()) {
                    try {
                        val instance = chain.thisObject
                        val context = extractContext(instance)
                        if (context != null && instance != null) {
                            interceptLocalInstall(context, swfAbInstallingClass, instance, classLoader)
                        } else {
                            logger.warn("Unable to resolve Context from SwfABInstalling instance")
                        }
                    } catch (t: Throwable) {
                        // Never throw into the host: tbengine has a crash-based self-fuse
                        logger.error("Local OTA sign interception failed", t)
                    }
                }
                chain.proceed()
            }
            logger.info("SignTbEngineLocalOta workflow hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook SwfABInstalling.doMyPrimaryJob", t)
        }

        // 2. UpdateEngine.applyPayload: inject the public_key property
        try {
            val updateEngineClass = classLoader.loadClass("android.os.UpdateEngine")
            val applyPayload = findMethod(
                updateEngineClass, "applyPayload",
                String::class.java, Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType, Array<String>::class.java
            )
            hookWithId(applyPayload, "tbengine_apply_payload_pubkey") { chain ->
                if (isEnabled()) {
                    val args = chain.args.toMutableList()
                    @Suppress("UNCHECKED_CAST")
                    val props = (args[3] as? Array<String>)?.toMutableList() ?: mutableListOf()
                    if (props.none { it.startsWith("$PUBLIC_KEY_PROPERTY=") }) {
                        props.add("$PUBLIC_KEY_PROPERTY=$PUBLIC_KEY_PEM_PATH")
                        args[3] = props.toTypedArray()
                        logger.info("Injected $PUBLIC_KEY_PROPERTY into applyPayload")
                    }
                    chain.proceed(args.toTypedArray())
                } else {
                    chain.proceed()
                }
            }
            logger.info("SignTbEngineLocalOta applyPayload hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook UpdateEngine.applyPayload", t)
        }
    }

    private fun extractContext(thisObject: Any?): Context? {
        if (thisObject == null) return null
        return try {
            val serviceField = findField(thisObject.javaClass, "mService")
            serviceField.get(thisObject) as? Context
        } catch (t: Throwable) {
            logger.error("Failed to read mService field", t)
            null
        }
    }

    private fun interceptLocalInstall(
        context: Context,
        swfAbInstallingClass: Class<*>,
        instance: Any,
        classLoader: ClassLoader
    ) {
        val isActiveSession = try {
            val done = findField(swfAbInstallingClass, "mDone").getBoolean(instance)
            val engineState = findField(swfAbInstallingClass, "mUpdateEngineState").getInt(null)
            done || engineState != 0
        } catch (_: Throwable) {
            false
        }
        if (isActiveSession) {
            logger.debug("Active UpdateEngine session detected; skipping re-sign")
            return
        }

        val targetZip = resolveLocalInstallZip(context, classLoader) ?: return
        val isStagedPackage = targetZip.absolutePath == LocalOtaSafContract.STAGED_LOCAL_OTA_PATH
        logger.info("Local install flow detected: $targetZip")
        ensurePublicKeyPem()
        verifySystemOtacertsTrust()

        val privateKey = loadSigningKey() ?: run {
            logger.warn("Signing not performed; original package will be used as-is")
            return
        }
        val publicKey = loadPublicKey()
        val outcome = OtaPayloadSigner.signOtaZip(
            zipFile = targetZip,
            privateKey = privateKey,
            publicKey = publicKey,
            log = { level, msg, err ->
                when (level) {
                    OtaPayloadSigner.LOG_DEBUG -> logger.debug(msg)
                    OtaPayloadSigner.LOG_INFO -> logger.info(msg)
                    OtaPayloadSigner.LOG_WARN -> logger.warn(msg)
                    else -> if (err != null) logger.error(msg, err) else logger.error(msg)
                }
            }
        )
        when (outcome) {
            OtaPayloadSigner.SignOutcome.SIGNED -> {
                if (isStagedPackage) {
                    restoreStagedFilePermissions(targetZip)
                }
                logger.info("OTA package signed, original flow will continue with the signed package")
            }
            OtaPayloadSigner.SignOutcome.ALREADY_SIGNED ->
                logger.info("OTA package already signed by ZTool, skipping re-sign")
            OtaPayloadSigner.SignOutcome.FAILED ->
                logger.warn("Signing not performed; original package will be used as-is")
        }
    }

    private fun resolveLocalInstallZip(context: Context, classLoader: ClassLoader): File? {
        val localPath = try {
            val pkgMgrClass = classLoader.loadClass(OTA_PACKAGE_MANAGER_CLASS)
            val pkgInfoClass = classLoader.loadClass(OTA_PACKAGE_INFO_CLASS)
            val pkgInfo = findMethod(pkgMgrClass, "getLastSavedPackageInfo", Context::class.java)
                .invoke(null, context)
            pkgInfo?.let {
                findMethod(pkgInfoClass, "getmOtaPackageLocalFile").invoke(it) as? String
            }
        } catch (t: Throwable) {
            logger.warn("Unable to inspect OtaPackageInfo local path: ${t.message}")
            null
        }

        if (localPath == LocalOtaSafContract.STAGED_LOCAL_OTA_PATH) {
            val staged = File(localPath)
            if (staged.isFile) return staged
        }
        if (localPath.isNullOrEmpty() || !File(localPath).isFile) {
            return File(Environment.getExternalStorageDirectory(), "ota.zip")
                .takeIf { it.exists() }
                ?: run {
                    logger.debug("No /sdcard/ota.zip found; not a local install flow")
                    null
                }
        }
        logger.debug("Online OTA package detected ($localPath); skipping local re-sign")
        return null
    }

    @SuppressLint("SetWorldReadable", "SetWorldWritable")
    private fun restoreStagedFilePermissions(file: File) {
        try {
            Os.chmod(file.absolutePath, LocalOtaSafContract.STAGED_FILE_MODE)
        } catch (t: Throwable) {
            logger.warn("Failed to restore chmod on ${file.absolutePath}: ${t.message}")
            file.setReadable(true, false)
            file.setWritable(true, false)
        }
    }

    private fun loadSigningKey(): PrivateKey? {
        val b64 = remotePreferences.getString(
            PreferenceKeys.TB_ENGINE_OTA_PRIVATE_KEY.name, ""
        ) ?: ""
        if (b64.isBlank()) {
            logger.warn("ZTool OTA signing key not provisioned; open TB Engine page once to generate it")
            return null
        }
        return try {
            val kf = KeyFactory.getInstance("RSA")
            kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(b64, Base64.DEFAULT)))
        } catch (t: Throwable) {
            logger.error("Failed to decode OTA signing key", t)
            null
        }
    }

    private fun loadPublicKey(): PublicKey? {
        val b64 = remotePreferences.getString(
            PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY.name, ""
        ) ?: ""
        if (b64.isBlank()) return null
        return try {
            val kf = KeyFactory.getInstance("RSA")
            kf.generatePublic(X509EncodedKeySpec(Base64.decode(b64, Base64.DEFAULT)))
        } catch (t: Throwable) {
            logger.warn("Failed to decode OTA public key: ${t.message}")
            null
        }
    }

    private fun verifySystemOtacertsTrust() {
        try {
            val pubKeyDer = loadPublicKey()?.encoded ?: return
            val expectedFp = OtaCertBuilder.sha256Hex(pubKeyDer).take(16)
            val otacerts = File(SYSTEM_OTACERTS_PATH)
            if (OtaCertBuilder.otacertsZipContainsPublicKey(otacerts, pubKeyDer)) {
                logger.info("Verified ZTool key ($expectedFp...) is present in $SYSTEM_OTACERTS_PATH")
            } else {
                val installedPubKeyDer = OtaCertBuilder.readOtacertsEntryPublicKeyDer(
                    otacerts,
                    ZTOOL_CERT_ENTRY_NAME
                )
                val installedFp = installedPubKeyDer?.let { OtaCertBuilder.sha256Hex(it).take(16) }
                    ?: "absent"
                logger.warn(
                    "ZTool key ($expectedFp...) is NOT trusted by $SYSTEM_OTACERTS_PATH " +
                        "(mounted $ZTOOL_CERT_ENTRY_NAME=$installedFp); " +
                        "install/reinstall the certificate module and reboot"
                )
            }
        } catch (t: Throwable) {
            logger.warn("Failed to check $SYSTEM_OTACERTS_PATH: ${t.message}")
        }
    }

    @SuppressLint("SetWorldReadable")
    private fun ensurePublicKeyPem() {
        try {
            val b64 = remotePreferences.getString(
                PreferenceKeys.TB_ENGINE_OTA_PUBLIC_KEY.name, ""
            ) ?: ""
            if (b64.isBlank()) {
                logger.warn("ZTool OTA public key not provisioned")
                return
            }
            val pem = File(PUBLIC_KEY_PEM_PATH)
            pem.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val expected = buildPem(b64)
            if (pem.exists() && pem.readText() == expected) return
            pem.writeText(expected)
            pem.setReadable(true, false)
            pem.setWritable(false, false)
            logger.info("Public key PEM written to $PUBLIC_KEY_PEM_PATH")
        } catch (t: Throwable) {
            logger.error("Failed to write public key PEM", t)
        }
    }

    private fun buildPem(b64Key: String): String {
        val raw = b64Key.replace("\n", "").replace("\r", "")
        return buildString {
            append("-----BEGIN PUBLIC KEY-----\n")
            raw.chunked(64).forEach {
                append(it).append('\n')
            }
            append("-----END PUBLIC KEY-----\n")
        }
    }
}
