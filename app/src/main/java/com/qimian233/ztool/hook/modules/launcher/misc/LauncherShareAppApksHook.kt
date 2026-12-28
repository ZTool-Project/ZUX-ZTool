package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Packs split APKs into a temporary uncached .apks archive for launcher app sharing. */
@SuppressLint("PrivateApi")
class LauncherShareAppApksHook : AppHookModule() {

    private val isPacking = AtomicBoolean(false)
    private val packExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ZTool-ApksPacker").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_SHARE_APP_APKS.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun isEnabled(): Boolean {
        if (!super.isEnabled()) {
            return false
        }
        return try {
            remotePreferences.getBoolean(
                PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.name,
                PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.default
            )
        } catch (_: Throwable) {
            false
        }
    }

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        LauncherShareVirtualProvider.ensureInstalled(
            param.defaultClassLoader,
            ::hookWithId,
            logger
        )
        LauncherSharePipeline.apksHandler = handler@{ context, request ->
            if (!isEnabled()) {
                return@handler false
            }
            if (!isPacking.compareAndSet(false, true)) {
                logger.info("APKS packing already in progress for ${request.packageName}")
                return@handler true
            }
            try {
                val appContext = context.applicationContext ?: context
                clearCache(appContext)

                val splitPaths = request.appInfo.splitSourceDirs
                    ?: request.appInfo.splitPublicSourceDirs
                val splitFiles = splitPaths
                    ?.mapNotNull { path ->
                        path.takeIf { it.isNotEmpty() }?.let(::File)
                            ?.takeIf { it.isFile && it.canRead() }
                    }
                    .orEmpty()
                if (splitFiles.isEmpty()) {
                    isPacking.set(false)
                    return@handler false
                }

                val displayName = LauncherSharePipeline.resolveFileNameOrNull(
                    appContext,
                    request,
                    APKS_EXTENSION
                ) ?: "${LauncherShareConstants.DEFAULT_BASE_STEM}.$APKS_EXTENSION"
                val allApks = ArrayList<File>(1 + splitFiles.size).apply {
                    add(request.baseApkFile)
                    addAll(splitFiles)
                }

                packExecutor.execute {
                    var tempFile: File? = null
                    try {
                        val cacheDir = File(appContext.cacheDir, LauncherShareConstants.CACHE_SUBDIR)
                        if (!cacheDir.exists()) {
                            cacheDir.mkdirs()
                        }
                        val totalBytes = allApks.sumOf { it.length() }
                        if (cacheDir.usableSpace < totalBytes + LauncherShareConstants.MIN_FREE_SPACE_BYTES) {
                            logger.error("Insufficient cache space to pack APKS for ${request.packageName}")
                            return@execute
                        }
                        tempFile = File(cacheDir, "${System.nanoTime()}.tmp")
                        packApksArchive(allApks, tempFile)
                        val targetFile = File(cacheDir, displayName)
                        val finalFile = if (tempFile.renameTo(targetFile)) targetFile else tempFile
                        tempFile = null

                        val contentUri = LauncherShareVirtualProvider.register(
                            finalFile,
                            displayName,
                            LauncherShareConstants.APKS_MIME_TYPE
                        )
                        mainHandler.post {
                            runCatching {
                                LauncherSharePipeline.startShareChooser(
                                    appContext,
                                    contentUri,
                                    displayName,
                                    LauncherShareConstants.APKS_MIME_TYPE
                                )
                                logger.info("Shared APKS ${request.packageName} as $displayName")
                            }.onFailure { t ->
                                logger.error("Failed to open APKS share chooser for ${request.packageName}", t)
                            }
                        }
                    } catch (t: Throwable) {
                        logger.error("Failed to pack APKS for ${request.packageName}", t)
                        tempFile?.delete()
                    } finally {
                        isPacking.set(false)
                    }
                }
                true
            } catch (t: Throwable) {
                isPacking.set(false)
                logger.error("Failed to prepare APKS share for ${request.packageName}", t)
                false
            }
        }
        logger.info("LauncherShareAppApksHook installed")
    }

    private fun clearCache(context: Context) {
        val cacheDir = File(context.cacheDir, LauncherShareConstants.CACHE_SUBDIR)
        LauncherShareVirtualProvider.removeEntriesInDir(cacheDir)
        if (!cacheDir.exists()) {
            return
        }
        cacheDir.listFiles()?.forEach { child ->
            try { child.deleteRecursively() } catch (_: Throwable) {}
        }
    }

    private companion object {
        const val APKS_EXTENSION = "apks"
    }
}
