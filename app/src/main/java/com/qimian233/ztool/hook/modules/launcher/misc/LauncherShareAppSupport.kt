package com.qimian233.ztool.hook.modules.launcher.misc

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.UserHandle
import android.provider.OpenableColumns
import com.qimian233.ztool.hook.base.HookReflectionHelper
import com.qimian233.ztool.hook.base.ModuleLog
import io.github.libxposed.api.XposedInterface
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.lang.reflect.Executable
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal object LauncherShareConstants {
    const val FILE_PROVIDER_AUTHORITY = "com.zui.launcher.fileprovider"
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    const val APKS_MIME_TYPE = "application/octet-stream"
    const val VIRTUAL_PATH_PREFIX = "ztool_share"
    const val DEFAULT_BASE_STEM = "base"
    const val MAX_FILENAME_UTF8_BYTES = 255
    const val CACHE_SUBDIR = "ztool_share"
    const val MIN_FREE_SPACE_BYTES = 16L * 1024L * 1024L
}

internal data class LauncherShareRequest(
    val packageName: String,
    val user: UserHandle,
    val appInfo: ApplicationInfo,
    val baseApkFile: File
)

internal data class VirtualShareEntry(
    val file: File,
    val displayName: String,
    val mimeType: String
)

private val ILLEGAL_FILENAME_CHARS = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

/** Returns whether [raw] is safe and valid as part of an Android/FAT filename. */
internal fun isValidFileNameSegment(raw: String?): Boolean {
    if (raw.isNullOrBlank() || raw == "." || raw == ".." || raw.contains("..")) {
        return false
    }
    for (ch in raw) {
        if (ch.code < 0x20 || ch.code == 0x7F || ch in ILLEGAL_FILENAME_CHARS) {
            return false
        }
    }
    return true
}

/** Resolves `<appName>_<versionName>.<extension>` with strict fallback to `base.<extension>`. */
internal fun resolveShareFileName(
    rawAppName: String?,
    rawVersionName: String?,
    versionCode: Long?,
    extension: String
): String {
    val fallback = "${LauncherShareConstants.DEFAULT_BASE_STEM}.$extension"
    val appName = rawAppName?.trim(' ')
    if (!isValidFileNameSegment(appName)) {
        return fallback
    }
    val versionName = rawVersionName?.trim(' ')
    val versionPart = if (isValidFileNameSegment(versionName)) {
        versionName!!
    } else if (versionCode != null && versionCode >= 0L) {
        versionCode.toString()
    } else {
        return fallback
    }
    val candidate = "${appName}_${versionPart}.$extension"
    if (candidate.toByteArray(Charsets.UTF_8).size > LauncherShareConstants.MAX_FILENAME_UTF8_BYTES) {
        return fallback
    }
    return candidate
}

/** Packs [apkFiles] into [outputFile] using uncompressed STORED ZIP entries. */
internal fun packApksArchive(apkFiles: List<File>, outputFile: File) {
    require(apkFiles.isNotEmpty()) { "apkFiles must not be empty" }
    val buffer = ByteArray(64 * 1024)
    val usedNames = HashSet<String>(apkFiles.size)
    ZipOutputStream(BufferedOutputStream(FileOutputStream(outputFile), buffer.size)).use { zos ->
        for (apkFile in apkFiles) {
            val entryName = deduplicateZipEntryName(apkFile.name, usedNames)
            val crc32 = CRC32()
            var totalBytes = 0L
            FileInputStream(apkFile).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    crc32.update(buffer, 0, read)
                    totalBytes += read
                }
            }
            val entry = ZipEntry(entryName).apply {
                method = ZipEntry.STORED
                size = totalBytes
                compressedSize = totalBytes
                crc = crc32.value
            }
            zos.putNextEntry(entry)
            FileInputStream(apkFile).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    zos.write(buffer, 0, read)
                }
            }
            zos.closeEntry()
        }
    }
}

private fun deduplicateZipEntryName(rawName: String, usedNames: MutableSet<String>): String {
    if (usedNames.add(rawName)) {
        return rawName
    }
    val dotIndex = rawName.lastIndexOf('.')
    val stem = if (dotIndex > 0) rawName.substring(0, dotIndex) else rawName
    val ext = if (dotIndex > 0) rawName.substring(dotIndex) else ""
    var suffix = 1
    while (true) {
        val candidate = "${stem}_${suffix}$ext"
        if (usedNames.add(candidate)) {
            return candidate
        }
        suffix++
    }
}

internal object LauncherSharePipeline {
    @Volatile
    var nameResolver: ((Context, LauncherShareRequest, String) -> String?)? = null

    @Volatile
    var apksHandler: ((Context, LauncherShareRequest) -> Boolean)? = null

    fun resolveFileNameOrNull(
        context: Context,
        request: LauncherShareRequest,
        extension: String
    ): String? = nameResolver?.invoke(context, request, extension)

    fun startShareChooser(
        context: Context,
        contentUri: Uri,
        displayName: String,
        mimeType: String
    ) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri(displayName, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserIntent = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooserIntent)
    }
}

internal object LauncherShareVirtualProvider {
    private const val MAX_ENTRIES = 16
    private const val MIME_TYPE_COLUMN = "mime_type"

    private val installLock = Any()
    private var installedClassLoader: ClassLoader? = null

    private val entries = ConcurrentHashMap<String, VirtualShareEntry>()
    private val tokenOrder = ConcurrentLinkedDeque<String>()

    fun ensureInstalled(
        classLoader: ClassLoader,
        hookInstaller: (Executable, String, XposedInterface.Hooker) -> Unit,
        logger: ModuleLog
    ) {
        synchronized(installLock) {
            if (installedClassLoader === classLoader) {
                return
            }
            val providerClass = classLoader.loadClass("androidx.core.content.FileProvider")
            val queryMethod = HookReflectionHelper.findMethod(
                providerClass,
                "query",
                Uri::class.java,
                Array<String>::class.java,
                String::class.java,
                Array<String>::class.java,
                String::class.java
            )
            val getTypeMethod = HookReflectionHelper.findMethod(
                providerClass,
                "getType",
                Uri::class.java
            )
            val getTypeAnonymousMethod = runCatching {
                HookReflectionHelper.findMethod(providerClass, "getTypeAnonymous", Uri::class.java)
            }.getOrNull()
            val openFileMethod = HookReflectionHelper.findMethod(
                providerClass,
                "openFile",
                Uri::class.java,
                String::class.java
            )
            val deleteMethod = HookReflectionHelper.findMethod(
                providerClass,
                "delete",
                Uri::class.java,
                String::class.java,
                Array<String>::class.java
            )

            hookInstaller(queryMethod, "launcher_share_fp_query") { chain ->
                val uri = chain.args.getOrNull(0) as? Uri
                val token = extractVirtualToken(uri) ?: return@hookInstaller chain.proceed()
                val requestedName = uri?.pathSegments?.getOrNull(2)
                val entry = resolveValidEntry(token, requestedName)
                @Suppress("UNCHECKED_CAST")
                val projection = chain.args.getOrNull(1) as? Array<String>
                buildQueryCursor(projection, entry)
            }

            hookInstaller(getTypeMethod, "launcher_share_fp_get_type") { chain ->
                val uri = chain.args.getOrNull(0) as? Uri
                val token = extractVirtualToken(uri) ?: return@hookInstaller chain.proceed()
                val requestedName = uri?.pathSegments?.getOrNull(2)
                resolveValidEntry(token, requestedName)?.mimeType ?: inferMimeType(requestedName)
            }

            if (getTypeAnonymousMethod != null) {
                hookInstaller(getTypeAnonymousMethod, "launcher_share_fp_get_type_anon") { chain ->
                    val uri = chain.args.getOrNull(0) as? Uri
                    val token = extractVirtualToken(uri) ?: return@hookInstaller chain.proceed()
                    val requestedName = uri?.pathSegments?.getOrNull(2)
                    resolveValidEntry(token, requestedName)?.mimeType ?: inferMimeType(requestedName)
                }
            }

            hookInstaller(openFileMethod, "launcher_share_fp_open_file") { chain ->
                val uri = chain.args.getOrNull(0) as? Uri
                val token = extractVirtualToken(uri) ?: return@hookInstaller chain.proceed()
                val mode = chain.args.getOrNull(1) as? String
                if (mode != "r") {
                    logger.warn("Rejected non-readonly openFile mode '$mode' for virtual share URI")
                    return@hookInstaller null
                }
                val requestedName = uri?.pathSegments?.getOrNull(2)
                val entry = resolveValidEntry(token, requestedName)
                if (entry == null) {
                    logger.warn("Virtual share entry missing or unreadable for $uri")
                    return@hookInstaller null
                }
                ParcelFileDescriptor.open(entry.file, ParcelFileDescriptor.MODE_READ_ONLY)
            }

            hookInstaller(deleteMethod, "launcher_share_fp_delete") { chain ->
                val uri = chain.args.getOrNull(0) as? Uri
                if (extractVirtualToken(uri) == null) {
                    return@hookInstaller chain.proceed()
                }
                0
            }

            installedClassLoader = classLoader
            logger.info("Installed FileProvider virtual share hooks")
        }
    }

    fun register(file: File, displayName: String, mimeType: String): Uri {
        val token = UUID.randomUUID().toString()
        entries[token] = VirtualShareEntry(file, displayName, mimeType)
        tokenOrder.addLast(token)
        while (tokenOrder.size > MAX_ENTRIES) {
            val evicted = tokenOrder.pollFirst() ?: break
            entries.remove(evicted)
        }
        return Uri.Builder()
            .scheme("content")
            .authority(LauncherShareConstants.FILE_PROVIDER_AUTHORITY)
            .appendPath(LauncherShareConstants.VIRTUAL_PATH_PREFIX)
            .appendPath(token)
            .appendPath(displayName)
            .build()
    }

    fun removeEntriesInDir(dir: File) {
        val targetDirPath = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val (token, entry) = iterator.next()
            val parent = entry.file.parentFile
            val parentPath = parent?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
            if (parentPath == targetDirPath) {
                iterator.remove()
                tokenOrder.remove(token)
            }
        }
    }

    private fun extractVirtualToken(uri: Uri?): String? {
        if (uri == null || uri.authority != LauncherShareConstants.FILE_PROVIDER_AUTHORITY) {
            return null
        }
        val segments = uri.pathSegments ?: return null
        if (segments.size != 3 || segments[0] != LauncherShareConstants.VIRTUAL_PATH_PREFIX) {
            return null
        }
        return segments[1].takeIf { it.isNotEmpty() }
    }

    private fun resolveValidEntry(token: String, requestedName: String?): VirtualShareEntry? {
        val entry = entries[token] ?: return null
        if (requestedName != null && entry.displayName != requestedName) {
            return null
        }
        if (!entry.file.isFile || !entry.file.canRead()) {
            return null
        }
        return entry
    }

    private fun buildQueryCursor(projection: Array<String>?, entry: VirtualShareEntry?): MatrixCursor {
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val validCols = ArrayList<String>(cols.size)
        val values = ArrayList<Any?>(cols.size)
        for (col in cols) {
            when (col) {
                OpenableColumns.DISPLAY_NAME -> {
                    validCols.add(OpenableColumns.DISPLAY_NAME)
                    values.add(entry?.displayName)
                }
                OpenableColumns.SIZE -> {
                    validCols.add(OpenableColumns.SIZE)
                    values.add(entry?.file?.length())
                }
                MIME_TYPE_COLUMN -> {
                    validCols.add(MIME_TYPE_COLUMN)
                    values.add(entry?.mimeType)
                }
            }
        }
        val cursor = MatrixCursor(validCols.toTypedArray(), 1)
        if (entry != null && validCols.isNotEmpty()) {
            cursor.addRow(values.toTypedArray())
        }
        return cursor
    }

    private fun inferMimeType(displayName: String?): String {
        return if (displayName?.endsWith(".apk", ignoreCase = true) == true) {
            LauncherShareConstants.APK_MIME_TYPE
        } else {
            LauncherShareConstants.APKS_MIME_TYPE
        }
    }
}
