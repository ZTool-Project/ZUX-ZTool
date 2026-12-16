package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.SystemClock
import android.provider.DocumentsContract
import android.system.Os
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.ota.LocalOtaSafContract
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.io.FileInputStream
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

        installReceiverHook(classLoader)
        installStagingHook(classLoader)
        installPipelineObservers(classLoader)

        logger.info("LocalOtaSafInstallHook installed (enabled=${isEnabled()})")
    }

    private fun installReceiverHook(classLoader: ClassLoader) {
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
                    val context = chain.args[0] as? Context
                    val intent = chain.args[1] as? Intent
                    if (intent?.action == LocalOtaSafContract.ACTION_AB_INSTALLING) {
                        val uriStr = intent.getStringExtra(LocalOtaSafContract.EXTRA_LOCAL_OTA_URI)
                        logger.info(
                            "NotificationReceiver ACTION_AB_INSTALLING: enabled=${isEnabled()}, " +
                                "hasUriExtra=${intent.hasExtra(LocalOtaSafContract.EXTRA_LOCAL_OTA_URI)}, " +
                                "uri=$uriStr"
                        )
                        if (isEnabled() && context != null) {
                            if (!uriStr.isNullOrBlank()) {
                                savePendingUri(context, uriStr)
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
    }

    private fun installStagingHook(classLoader: ClassLoader) {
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
                val (done, engineState) = readEngineSessionState(swfAbInstallingClass, instance)
                val currentLocalFile = getRecordedLocalFilePath(context, classLoader)
                logger.info(
                    "SwfABInstalling.doMyPrimaryJob: pendingUri=$uriStr, mDone=$done, " +
                        "engineState=$engineState, currentLocalFile=$currentLocalFile"
                )
                if (uriStr.isNullOrBlank()) {
                    return@hookWithId chain.proceed()
                }

                if (done || engineState != 0) {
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
                    logger.error("Aborting local install and calling resetToInit after staging failure")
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

    private fun installPipelineObservers(classLoader: ClassLoader) {
        try {
            val payloadSpecsClass = classLoader.loadClass(PAYLOAD_SPECS_CLASS)
            val forNonStreaming = findMethod(payloadSpecsClass, "forNonStreaming", File::class.java)
            hookWithId(forNonStreaming, "tbengine_local_ota_saf_payload_spec") { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val file = chain.args[0] as? File
                logger.info(
                    "PayloadSpecs.forNonStreaming: file=${file?.absolutePath}, " +
                        "exists=${file?.exists()}, size=${file?.length()}"
                )
                try {
                    chain.proceed()
                } catch (t: Throwable) {
                    logger.error(
                        "PayloadSpecs.forNonStreaming threw: ${t.javaClass.simpleName}: ${t.message}",
                        t
                    )
                    throw t
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook PayloadSpecs.forNonStreaming", t)
        }

        try {
            val updateEngineClass = classLoader.loadClass("android.os.UpdateEngine")
            val applyPayload = findMethod(
                updateEngineClass,
                "applyPayload",
                String::class.java,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Array<String>::class.java
            )
            hookWithId(applyPayload, "tbengine_local_ota_saf_apply_payload") { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val url = chain.args[0] as? String
                val offset = chain.args[1]
                val size = chain.args[2]
                @Suppress("UNCHECKED_CAST")
                val props = chain.args[3] as? Array<String>
                logger.info(
                    "UpdateEngine.applyPayload: url=$url, offset=$offset, size=$size, " +
                        "propsCount=${props?.size}"
                )
                try {
                    chain.proceed()
                } catch (t: Throwable) {
                    logger.error(
                        "UpdateEngine.applyPayload threw: ${t.javaClass.simpleName}: ${t.message}",
                        t
                    )
                    throw t
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook UpdateEngine.applyPayload", t)
        }

        try {
            val swfAbInstallingClass = classLoader.loadClass(SWF_AB_INSTALLING_CLASS)
            val resetToInit = findMethod(swfAbInstallingClass, "resetToInit")
            hookWithId(resetToInit, "tbengine_local_ota_saf_reset_trace") { chain ->
                if (isEnabled()) {
                    val trace = formatCallerStackTrace()
                    logger.warn("SwfABInstalling.resetToInit called: $trace")
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook SwfABInstalling.resetToInit", t)
        }
    }

    private fun readEngineSessionState(
        swfAbInstallingClass: Class<*>,
        instance: Any
    ): Pair<Boolean, Int> {
        return try {
            val done = findField(swfAbInstallingClass, "mDone").getBoolean(instance)
            val engineState = findField(swfAbInstallingClass, "mUpdateEngineState").getInt(null)
            done to engineState
        } catch (t: Throwable) {
            logger.warn("Unable to inspect UpdateEngine state: ${t.message}")
            false to 0
        }
    }

    private fun formatCallerStackTrace(): String {
        val frames = Throwable().stackTrace
            .asSequence()
            .filterNot { frame ->
                val cls = frame.className
                cls.startsWith(LocalOtaSafInstallHook::class.java.name) ||
                    cls.startsWith("io.github.libxposed.") ||
                    cls.startsWith("LSPHooker") ||
                    cls.startsWith("java.lang.reflect.") ||
                    cls.startsWith("dalvik.system.")
            }
            .take(6)
            .map { frame ->
                val simpleClass = frame.className.substringAfterLast('.')
                "$simpleClass.${frame.methodName}:${frame.lineNumber}"
            }
            .toList()
        return if (frames.isEmpty()) "<no frames>" else frames.joinToString(" <- ")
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
            val input = openSourceStream(context, uri) ?: return false

            var totalBytes = 0L
            input.use { stream ->
                val magic = readExactly(stream, 4)
                if (magic == null || !isZipMagic(magic)) {
                    val hex = magic?.joinToString(" ") { "%02X".format(it) } ?: "EOF"
                    logger.error("Selected SAF document does not start with ZIP local header magic (bytes=$hex)")
                    return false
                }

                val stagingDir = stagedFile.parentFile
                if (stagingDir != null && !stagingDir.exists() && !stagingDir.mkdirs()) {
                    logger.error("Failed to create OTA staging directory: ${stagingDir.absolutePath}")
                    return false
                }
                logger.info(
                    "Staging dir ready: path=${stagingDir?.absolutePath}, " +
                        "exists=${stagingDir?.exists()}, canWrite=${stagingDir?.canWrite()}"
                )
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

            val recordedPath = getRecordedLocalFilePath(context, classLoader)
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            logger.info(
                "Staged SAF OTA package ($totalBytes bytes) in ${elapsedMs}ms -> " +
                    "${stagedFile.absolutePath}; verified exists=${stagedFile.exists()}, " +
                    "size=${stagedFile.length()}, recordedPath=$recordedPath"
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

    private fun openSourceStream(context: Context, uri: Uri): InputStream? {
        try {
            val stream = context.contentResolver.openInputStream(uri)
            if (stream != null) {
                logger.info("Opened SAF URI via ContentResolver: $uri")
                return stream
            }
            logger.warn("ContentResolver.openInputStream returned null for $uri")
        } catch (t: Throwable) {
            logger.warn(
                "ContentResolver.openInputStream failed for $uri: ${t.javaClass.simpleName}: ${t.message}"
            )
        }

        if (uri.authority != EXTERNAL_STORAGE_DOCUMENTS_AUTHORITY) {
            logger.error("Direct storage fallback skipped: unsupported authority=${uri.authority}")
            return null
        }

        val resolvedFile = resolveExternalStorageFile(context, uri)
        if (resolvedFile != null && resolvedFile.exists() && resolvedFile.isFile && resolvedFile.canRead()) {
            logger.info(
                "Opened SAF URI via direct storage fallback: ${resolvedFile.absolutePath} " +
                    "(${resolvedFile.length()} bytes)"
            )
            return FileInputStream(resolvedFile)
        }

        logger.error(
            "Direct storage fallback unavailable for $uri (resolved=${resolvedFile?.absolutePath}, " +
                "exists=${resolvedFile?.exists()}, canRead=${resolvedFile?.canRead()})"
        )
        return null
    }

    private fun resolveExternalStorageFile(context: Context, uri: Uri): File? {
        if (!DocumentsContract.isDocumentUri(context, uri)) {
            return null
        }
        val docId = try {
            DocumentsContract.getDocumentId(uri)
        } catch (t: Throwable) {
            logger.warn("DocumentsContract.getDocumentId failed for $uri: ${t.message}")
            return null
        }
        val colon = docId.indexOf(':')
        if (colon <= 0) return null

        val volume = docId.substring(0, colon)
        val relativePath = docId.substring(colon + 1)
        if ('/' in volume || relativePath.split('/').any { it == ".." }) {
            return null
        }

        val root = when {
            volume.equals("primary", ignoreCase = true) -> Environment.getExternalStorageDirectory()
            volume.isNotBlank() -> File("/storage/$volume")
            else -> return null
        }
        val target = if (relativePath.isEmpty()) root else File(root, relativePath)
        return try {
            val canonicalRoot = root.canonicalFile
            val canonicalTarget = target.canonicalFile
            if (canonicalTarget == canonicalRoot || canonicalTarget.toPath().startsWith(canonicalRoot.toPath())) {
                canonicalTarget
            } else {
                null
            }
        } catch (_: IOException) {
            null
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

    private fun getRecordedLocalFilePath(context: Context, classLoader: ClassLoader): String? {
        return try {
            val pkgMgrClass = classLoader.loadClass(OTA_PACKAGE_MANAGER_CLASS)
            val pkgInfoClass = classLoader.loadClass(OTA_PACKAGE_INFO_CLASS)
            val pkgInfo = findMethod(pkgMgrClass, "getLastSavedPackageInfo", Context::class.java)
                .invoke(null, context) ?: return null
            findMethod(pkgInfoClass, "getmOtaPackageLocalFile").invoke(pkgInfo) as? String
        } catch (_: Throwable) {
            null
        }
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
        private const val PAYLOAD_SPECS_CLASS = "com.lenovo.tbengine.abupdate.PayloadSpecs"
        private const val OTA_PACKAGE_MANAGER_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageManager"
        private const val OTA_PACKAGE_INFO_CLASS = "com.lenovo.tbengine.core.otapackage.OtaPackageInfo"
        private const val EXTERNAL_STORAGE_DOCUMENTS_AUTHORITY = "com.android.externalstorage.documents"
        private const val PREF_SAF_STATE = "ztool_local_ota_saf"
        private const val KEY_PENDING_URI = "pending_uri"
        private const val WAKE_LOCK_TAG = "ztool:LocalOtaSafStaging"
        private const val WAKE_LOCK_TIMEOUT_MS = 15L * 60L * 1000L
        private const val COPY_BUFFER_BYTES = 256 * 1024
    }
}
