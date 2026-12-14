package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.system.Os
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.ota.LocalOtaSafContract
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicReference

/**
 * Receives SAF OTA URIs in tbengine, stages the archive into `/data/ota_package/`,
 * and points the A/B install workflow to the staged package.
 */
@SuppressLint("PrivateApi")
class LocalOtaSafInstallHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.OTA_LOCAL_INSTALL_SAF.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.TB_ENGINE.packageName)

    private val pendingUri = AtomicReference<String?>(null)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        try {
            val receiverClass = classLoader.loadClass(LocalOtaSafContract.TB_ENGINE_NOTIFICATION_RECEIVER)
            val onReceive = findMethod(
                receiverClass,
                "onReceive",
                Context::class.java,
                Intent::class.java
            )
            hookWithId(onReceive, "tbengine_local_ota_saf_receive") { chain ->
                try {
                    if (isEnabled()) {
                        val context = chain.args[0] as? Context
                        val intent = chain.args[1] as? Intent
                        if (context != null && intent?.action == LocalOtaSafContract.ACTION_AB_INSTALLING) {
                            val uriStr = intent.getStringExtra(LocalOtaSafContract.EXTRA_LOCAL_OTA_URI)
                            if (!uriStr.isNullOrBlank()) {
                                savePendingUri(context, uriStr)
                                logger.info("Queued SAF local OTA URI for staging: $uriStr")
                            } else {
                                clearPendingUri(context)
                            }
                        }
                    }
                } catch (t: Throwable) {
                    // Never throw into tbengine: persistent process has a crash self-fuse.
                    logger.error("Error handling SAF OTA broadcast in NotificationReceiver", t)
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook NotificationReceiver.onReceive", t)
        }

        try {
            val swfAbInstallingClass = classLoader.loadClass(SWF_AB_INSTALLING_CLASS)
            val doMyPrimaryJob = findMethod(swfAbInstallingClass, "doMyPrimaryJob")
            // Run before SignTbEngineLocalOta (PRIORITY_DEFAULT) so staging finishes first.
            hookWithId(
                doMyPrimaryJob,
                "tbengine_local_ota_saf_stage",
                XposedInterface.PRIORITY_DEFAULT + 10
            ) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val instance = chain.thisObject ?: return@hookWithId chain.proceed()
                val context = try {
                    findField(swfAbInstallingClass, "mService").get(instance) as? Context
                } catch (t: Throwable) {
                    logger.error("Failed to resolve mService from SwfABInstalling", t)
                    null
                } ?: return@hookWithId chain.proceed()

                val uriStr = peekPendingUri(context)
                if (uriStr.isNullOrBlank()) {
                    return@hookWithId chain.proceed()
                }

                val isActiveSession = try {
                    val done = findField(swfAbInstallingClass, "mDone").getBoolean(instance)
                    val engineState = findField(swfAbInstallingClass, "mUpdateEngineState").getInt(null)
                    done || engineState != 0
                } catch (t: Throwable) {
                    logger.warn("Unable to inspect UpdateEngine state: ${t.message}")
                    false
                }
                if (isActiveSession) {
                    logger.debug("Skipping SAF staging during active UpdateEngine session")
                    return@hookWithId chain.proceed()
                }

                clearPendingUri(context)
                val staged = try {
                    stageSafPackage(context, uriStr, classLoader)
                } catch (t: Throwable) {
                    logger.error("SAF OTA staging failed", t)
                    false
                }
                if (!staged) {
                    cleanupStagedFiles()
                    resetWorkflowToInit(swfAbInstallingClass, instance)
                    return@hookWithId null
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook SwfABInstalling.doMyPrimaryJob", t)
        }
    }

    private fun savePendingUri(context: Context, uriStr: String) {
        pendingUri.set(uriStr)
        context.getSharedPreferences(PREF_SAF_STATE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_URI, uriStr)
            .commit()
    }

    private fun peekPendingUri(context: Context): String? {
        val inMemory = pendingUri.get()
        if (!inMemory.isNullOrBlank()) return inMemory
        val persisted = context.getSharedPreferences(PREF_SAF_STATE, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_URI, null)
        if (!persisted.isNullOrBlank()) {
            pendingUri.set(persisted)
        }
        return persisted
    }

    private fun clearPendingUri(context: Context) {
        pendingUri.set(null)
        context.getSharedPreferences(PREF_SAF_STATE, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_URI)
            .commit()
    }

    private fun stageSafPackage(
        context: Context,
        uriStr: String,
        classLoader: ClassLoader
    ): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        )?.apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }

        val startMs = SystemClock.elapsedRealtime()
        val stagedFile = File(LocalOtaSafContract.STAGED_LOCAL_OTA_PATH)
        val tmpFile = File(LocalOtaSafContract.STAGED_LOCAL_OTA_TMP_PATH)
        try {
            val uri = Uri.parse(uriStr)
            val input = context.contentResolver.openInputStream(uri) ?: run {
                logger.error("ContentResolver returned null InputStream for $uriStr")
                return false
            }

            var totalBytes = 0L
            input.use { stream ->
                val magic = readExactly(stream, 4)
                if (magic == null || !isZipMagic(magic)) {
                    logger.error("Selected SAF document does not start with ZIP local header magic")
                    return false
                }

                stagedFile.parentFile?.let { dir ->
                    if (!dir.exists() && !dir.mkdirs()) {
                        logger.error("Failed to create OTA staging directory: ${dir.absolutePath}")
                        return false
                    }
                }
                if (tmpFile.exists()) tmpFile.delete()
                if (stagedFile.exists()) stagedFile.delete()

                FileOutputStream(tmpFile).use { out ->
                    out.write(magic)
                    totalBytes += magic.size
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        totalBytes += read
                    }
                    out.flush()
                }
            }

            moveStagedFile(tmpFile, stagedFile)
            applyStagedPermissions(stagedFile)
            recordStagedPackagePath(context, classLoader, stagedFile.absolutePath)

            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            logger.info(
                "Staged SAF OTA package ($totalBytes bytes) in ${elapsedMs}ms -> ${stagedFile.absolutePath}"
            )
            return true
        } finally {
            if (tmpFile.exists()) tmpFile.delete()
            if (wakeLock?.isHeld == true) {
                try {
                    wakeLock.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun readExactly(stream: InputStream, count: Int): ByteArray? {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = stream.read(buf, offset, count - offset)
            if (read <= 0) return null
            offset += read
        }
        return buf
    }

    private fun isZipMagic(header: ByteArray): Boolean =
        header.size == 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()

    private fun moveStagedFile(src: File, dst: File) {
        try {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (t: Throwable) {
            if (!src.renameTo(dst)) {
                throw IOException("Failed to move staged OTA package to ${dst.absolutePath}", t)
            }
        }
    }

    @SuppressLint("SetWorldReadable", "SetWorldWritable")
    private fun applyStagedPermissions(file: File) {
        try {
            Os.chmod(file.absolutePath, LocalOtaSafContract.STAGED_FILE_MODE)
        } catch (t: Throwable) {
            logger.warn("Os.chmod failed on ${file.absolutePath}, falling back to File API: ${t.message}")
            file.setReadable(true, false)
            file.setWritable(true, false)
        }
    }

    private fun recordStagedPackagePath(
        context: Context,
        classLoader: ClassLoader,
        stagedPath: String
    ) {
        val pkgMgrClass = classLoader.loadClass(OTA_PACKAGE_MANAGER_CLASS)
        val pkgInfoClass = classLoader.loadClass(OTA_PACKAGE_INFO_CLASS)
        val getLastSaved = findMethod(pkgMgrClass, "getLastSavedPackageInfo", Context::class.java)
        val pkgInfo = getLastSaved.invoke(null, context)
            ?: throw IllegalStateException("OtaPackageManager.getLastSavedPackageInfo returned null")
        findMethod(pkgInfoClass, "setmOtaPackageLocalFile", String::class.java)
            .invoke(pkgInfo, stagedPath)
        findMethod(pkgMgrClass, "commit", pkgInfoClass).invoke(null, pkgInfo)
    }

    private fun cleanupStagedFiles() {
        try {
            File(LocalOtaSafContract.STAGED_LOCAL_OTA_TMP_PATH).delete()
            File(LocalOtaSafContract.STAGED_LOCAL_OTA_PATH).delete()
        } catch (_: Throwable) {
        }
    }

    private fun resetWorkflowToInit(swfAbInstallingClass: Class<*>, instance: Any) {
        try {
            findMethod(swfAbInstallingClass, "resetToInit").invoke(instance)
        } catch (t: Throwable) {
            logger.error("Failed to invoke SwfABInstalling.resetToInit", t)
        }
    }

    companion object {
        private const val SWF_AB_INSTALLING_CLASS = "com.lenovo.tbengine.core.services.SwfABInstalling"
        private const val OTA_PACKAGE_MANAGER_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageManager"
        private const val OTA_PACKAGE_INFO_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageInfo"
        private const val PREF_SAF_STATE = "ztool_local_ota_saf"
        private const val KEY_PENDING_URI = "pending_uri"
        private const val WAKE_LOCK_TAG = "ztool:LocalOtaSafStaging"
        private const val WAKE_LOCK_TIMEOUT_MS = 15L * 60L * 1000L
        private const val COPY_BUFFER_BYTES = 256 * 1024
    }
}
