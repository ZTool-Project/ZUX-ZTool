package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Environment
import android.provider.Settings
import android.system.Os
import android.util.Base64
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.ota.LocalOtaSafContract
import com.qimian233.ztool.utils.LocalOtaOneshotToken
import com.qimian233.ztool.utils.OtaCertBuilder
import io.github.libxposed.api.XposedModuleInterface
import java.io.File
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Re-signs local OTA archives inside `tbengine` once per armed oneshot token
 * and injects `public_key` for that single `UpdateEngine.applyPayload` call.
 */
@SuppressLint("PrivateApi")
class SignTbEngineLocalOta : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.SIGN_TB_ENGINE_LOCAL_OTA.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.TB_ENGINE.packageName)

    /**
     * Always install the lightweight hooks in persistent `tbengine` so a live
     * oneshot token in `remotePreferences` takes effect without restarting `tbengine`.
     */
    override fun isEnabled(): Boolean = true

    private val consumedTokenCache = AtomicReference<String?>(null)
    private val pendingApplyPayloadPubKey = AtomicBoolean(false)

    companion object {
        private const val PUBLIC_KEY_PROPERTY = "public_key"
        private const val PUBLIC_KEY_PEM_PATH = "/data/ota_package/ztool_ota_pub.pem"
        private const val SYSTEM_OTACERTS_PATH = "/system/etc/security/otacerts.zip"
        private const val OTA_PACKAGE_MANAGER_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageManager"
        private const val OTA_PACKAGE_INFO_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageInfo"
        private const val PREF_SIGN_STATE = "ztool_local_ota_sign_state"
        private const val KEY_LAST_CONSUMED_TOKEN = "last_consumed_oneshot_token"
    }

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        // 1. Intercept the local install workflow: re-sign only when an armed oneshot token exists
        try {
            val swfAbInstallingClass = classLoader.loadClass(
                "com.lenovo.tbengine.core.services.SwfABInstalling"
            )
            val doMyPrimaryJob = findMethod(swfAbInstallingClass, "doMyPrimaryJob")
            hookWithId(doMyPrimaryJob, "tbengine_local_ota_sign") { chain ->
                try {
                    val instance = chain.thisObject
                    val context = extractContext(instance)
                    if (context != null && instance != null) {
                        val activeToken = readActiveOneshotToken(context)
                        if (activeToken != null) {
                            interceptLocalInstall(
                                context,
                                swfAbInstallingClass,
                                instance,
                                classLoader,
                                activeToken
                            )
                        }
                    }
                } catch (t: Throwable) {
                    // Never throw into the host: tbengine has a crash-based self-fuse
                    logger.error("Local OTA sign interception failed", t)
                }
                chain.proceed()
            }
            logger.info("SignTbEngineLocalOta workflow hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook SwfABInstalling.doMyPrimaryJob", t)
        }

        // 2. UpdateEngine.applyPayload: inject public_key only for the armed session
        try {
            val updateEngineClass = classLoader.loadClass("android.os.UpdateEngine")
            val applyPayload = findMethod(
                updateEngineClass, "applyPayload",
                String::class.java, Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType, Array<String>::class.java
            )
            hookWithId(applyPayload, "tbengine_apply_payload_pubkey") { chain ->
                if (pendingApplyPayloadPubKey.compareAndSet(true, false)) {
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

    private fun readActiveOneshotToken(context: Context): String? {
        val token = runCatching {
            remotePreferences.getString(PreferenceKeys.TB_ENGINE_OTA_SIGN_ONESHOT_TOKEN.name, "")
        }.getOrNull().orEmpty()
        if (token.isBlank()) return null

        val bootCount = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
        var lastConsumed = consumedTokenCache.get()
        if (lastConsumed == null) {
            lastConsumed = context.getSharedPreferences(PREF_SIGN_STATE, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CONSUMED_TOKEN, null)
            if (lastConsumed != null) {
                consumedTokenCache.compareAndSet(null, lastConsumed)
            }
        }
        return token.takeIf { LocalOtaOneshotToken.isArmedForBoot(it, bootCount, lastConsumed) }
    }

    private fun markTokenConsumed(context: Context, token: String) {
        consumedTokenCache.set(token)
        context.getSharedPreferences(PREF_SIGN_STATE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CONSUMED_TOKEN, token)
            .commit()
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
        classLoader: ClassLoader,
        activeToken: String
    ) {
        val isActiveSession = try {
            val done = findField(swfAbInstallingClass, "mDone").getBoolean(instance)
            val engineState = findField(swfAbInstallingClass, "mUpdateEngineState").getInt(null)
            done || engineState != 0
        } catch (_: Throwable) {
            false
        }
        if (isActiveSession) {
            logger.debug("Active UpdateEngine session detected; skipping re-sign without consuming token")
            return
        }

        val targetZip = resolveLocalInstallZip(context, classLoader) ?: return
        val isStagedPackage = targetZip.absolutePath == LocalOtaSafContract.STAGED_LOCAL_OTA_PATH
        logger.info("Local install flow detected (oneshot armed): $targetZip")
        ensurePublicKeyPem()
        logLocalOtacertsVisibility()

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
                markTokenConsumed(context, activeToken)
                pendingApplyPayloadPubKey.set(true)
                logger.info("OTA package signed and oneshot token consumed")
            }
            OtaPayloadSigner.SignOutcome.ALREADY_SIGNED -> {
                markTokenConsumed(context, activeToken)
                pendingApplyPayloadPubKey.set(true)
                logger.info("OTA package already signed by ZTool; oneshot token consumed")
            }
            OtaPayloadSigner.SignOutcome.FAILED -> {
                pendingApplyPayloadPubKey.set(false)
                logger.warn("Signing failed; oneshot token retained and original package left as-is")
            }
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

    private fun logLocalOtacertsVisibility() {
        try {
            val pubKeyDer = loadPublicKey()?.encoded ?: return
            val expectedFp = OtaCertBuilder.sha256Hex(pubKeyDer).take(16)
            val otacerts = File(SYSTEM_OTACERTS_PATH)
            if (OtaCertBuilder.otacertsZipContainsPublicKey(otacerts, pubKeyDer)) {
                logger.info("ZTool key ($expectedFp...) visible in $SYSTEM_OTACERTS_PATH")
            } else {
                logger.debug(
                    "ZTool key ($expectedFp...) is not in tbengine's $SYSTEM_OTACERTS_PATH view " +
                        "(isolated update_engine namespace mounts are not exposed to app processes)"
                )
            }
        } catch (t: Throwable) {
            logger.debug("Skipped $SYSTEM_OTACERTS_PATH check: ${t.message}")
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
