package com.qimian233.ztool.data.misc

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Base64
import android.util.Log
import android.util.Xml
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.R
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FileReader
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.ceil

data class OtaDeviceQueryContext(
    val gsn: String,
    val otaModel: String,
    val currentVersion: String,
    val countryCode: String,
    val pid: String,
    val ramGb: Int,
    val locale: String
)

data class OtaRemoteChangelog(
    val queriedFromVersion: String,
    val packageName: String,
    val updateToVersion: String,
    val displayVersionNumber: String,
    val isDev: Boolean,
    val size: Long,
    val changelog: String,
    val pictureUrl: String,
    val needMoreButton: Boolean,
    val currentDeviceVersion: String,
    val matchesCurrentVersion: Boolean
)

sealed interface OtaChangelogQueryResult {
    data class Found(val data: OtaRemoteChangelog) : OtaChangelogQueryResult
    data object NoUpdate : OtaChangelogQueryResult
    data class Failure(val message: String) : OtaChangelogQueryResult
}

sealed interface OtaChangelogImportResult {
    data object Success : OtaChangelogImportResult
    data class Failure(val message: String) : OtaChangelogImportResult
}

/**
 * Queries Lenovo UDS OTA changelogs and writes otaPackageLog.xml / pictures via root.
 */
class OtaChangelogRecoveryRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {

    fun loadDeviceContext(): OtaDeviceQueryContext {
        val gsn = loadGsn()
        val region = readRegion()
        var otaModel = readProp("ro.product.ota.model").ifEmpty { Build.MODEL.orEmpty() }
            .replace(" ", "")
        val channel = readProp("ro.config.lgsi.channel")
        if (channel == "commercial" && region.equals("prc", ignoreCase = true)) {
            val customModel = runCatching {
                Settings.System.getString(context.contentResolver, "customize_ota_model")
            }.getOrNull().orEmpty().trim()
            if (customModel.isNotEmpty()) {
                otaModel = customModel
            }
        }
        val currentVersion = resolveFirmwareVersion()
        val countryCode = readProp("ro.product.countrycode")
        val pid = loadPid()
        val ramGb = readTotalRamGb()
        val locale = (context.resources.configuration.locales[0] ?: Locale.getDefault()).language
            .ifEmpty { "zh" }
        return OtaDeviceQueryContext(
            gsn = gsn,
            otaModel = otaModel,
            currentVersion = currentVersion,
            countryCode = countryCode,
            pid = pid,
            ramGb = ramGb,
            locale = locale
        )
    }

    fun queryFromServer(
        oldVersion: String,
        device: OtaDeviceQueryContext
    ): OtaChangelogQueryResult {
        val trimmedOldVersion = oldVersion.trim()
        if (trimmedOldVersion.isEmpty()) {
            return OtaChangelogQueryResult.Failure(
                context.getString(R.string.page_settings_misc_ota_changelog_empty_old_version_error)
            )
        }
        if (device.gsn.isEmpty()) {
            return OtaChangelogQueryResult.Failure(
                context.getString(R.string.page_settings_misc_ota_changelog_missing_gsn_error)
            )
        }
        return try {
            val params = linkedMapOf(
                "action" to "querynewfirmwar",
                "devicemodel" to device.otaModel,
                "deviceid" to device.gsn,
                "curfirmwarever" to trimmedOldVersion,
                "locale" to device.locale,
                "ram" to device.ramGb.toString()
            )
            if (device.countryCode.isNotEmpty()) {
                params["nationcode"] = device.countryCode
            }
            params["manual"] = "1"
            params["pid"] = device.pid
            params["ChecksumType"] = "sha256"

            val queryString = params.entries.joinToString("&") { (k, v) ->
                "$k=${URLEncoder.encode(v, "UTF-8")}"
            }
            val xmlResponse = postJsonWithQuery(UPDATE_SERVLET_URL_QUERY + queryString, EMPTY_QUERY_BODY)
            parseQueryXml(xmlResponse, trimmedOldVersion, device.currentVersion)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to query OTA changelog from server", t)
            OtaChangelogQueryResult.Failure(
                context.getString(
                    R.string.page_settings_misc_ota_changelog_query_failed_error,
                    t.message ?: t.javaClass.simpleName
                )
            )
        }
    }

    fun importManualChangelog(
        versionNumber: String,
        content: String
    ): OtaChangelogImportResult {
        val trimmedVersion = versionNumber.trim()
        val isDev = if (trimmedVersion.isNotEmpty()) {
            trimmedVersion.contains("DEV")
        } else {
            Build.DISPLAY.orEmpty().contains("DEV") || Build.VERSION.INCREMENTAL.orEmpty().contains("DEV")
        }
        return writeOtaLogAndPictures(
            versionNumber = trimmedVersion,
            content = content,
            pictureUrl = "",
            updateToVersion = "",
            isDev = isDev,
            needMoreButton = false,
            size = 0L,
            stagedPictureDir = null
        )
    }

    fun importOnlineChangelog(data: OtaRemoteChangelog): OtaChangelogImportResult {
        var stagingDir: File? = null
        return try {
            if (data.pictureUrl.isNotEmpty()) {
                stagingDir = File(context.cacheDir, PICTURE_STAGING_DIR_NAME).apply {
                    if (exists()) deleteRecursively()
                    mkdirs()
                }
                try {
                    downloadAndUnzip(data.pictureUrl, stagingDir)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to download picture archive", t)
                    return OtaChangelogImportResult.Failure(
                        context.getString(
                            R.string.page_settings_misc_ota_changelog_picture_download_failed_error,
                            t.message ?: t.javaClass.simpleName
                        )
                    )
                }
            }
            writeOtaLogAndPictures(
                versionNumber = data.displayVersionNumber,
                content = data.changelog,
                pictureUrl = data.pictureUrl,
                updateToVersion = data.updateToVersion,
                isDev = data.isDev,
                needMoreButton = data.needMoreButton,
                size = data.size,
                stagedPictureDir = stagingDir
            )
        } finally {
            stagingDir?.deleteRecursively()
        }
    }

    private fun writeOtaLogAndPictures(
        versionNumber: String,
        content: String,
        pictureUrl: String,
        updateToVersion: String,
        isDev: Boolean,
        needMoreButton: Boolean,
        size: Long,
        stagedPictureDir: File?
    ): OtaChangelogImportResult {
        val tempXmlFile = File(context.cacheDir, TEMP_LOG_XML_NAME)
        return try {
            writeSharedPrefsXml(
                target = tempXmlFile,
                versionNumber = versionNumber,
                content = content,
                pictureUrl = pictureUrl,
                updateToVersion = updateToVersion,
                isDev = isDev,
                needMoreButton = needMoreButton,
                size = size
            )
            val script = buildRootImportScript(tempXmlFile, stagedPictureDir)
            val result = shellExecutor.executeRootCommand(script, ROOT_IMPORT_TIMEOUT_SECONDS)
            if (result.isSuccess) {
                OtaChangelogImportResult.Success
            } else {
                val detail = result.error.ifBlank { result.output }.ifBlank { "Exit ${result.exitCode}" }
                OtaChangelogImportResult.Failure(
                    context.getString(R.string.page_settings_misc_ota_changelog_import_failed_error, detail)
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to write otaPackageLog.xml", t)
            OtaChangelogImportResult.Failure(
                context.getString(
                    R.string.page_settings_misc_ota_changelog_import_failed_error,
                    t.message ?: t.javaClass.simpleName
                )
            )
        } finally {
            tempXmlFile.delete()
        }
    }

    private fun buildRootImportScript(tempXmlFile: File, stagedPictureDir: File?): String {
        val xmlPath = shellSingleQuote(tempXmlFile.absolutePath)
        val pictureCopyBlock = if (stagedPictureDir != null && stagedPictureDir.exists()) {
            val picSrc = shellSingleQuote(stagedPictureDir.absolutePath)
            """
            mkdir -p "${'$'}OTA_DIR/picture" &&
            cp -r $picSrc/. "${'$'}OTA_DIR/picture/" &&
            chown -R "${'$'}OWNER" "${'$'}OTA_DIR/picture" &&
            find "${'$'}OTA_DIR/picture" -type d -exec chmod 770 {} + &&
            find "${'$'}OTA_DIR/picture" -type f -exec chmod 660 {} + &&
            (restorecon -R "${'$'}OTA_DIR/picture" 2>/dev/null || true)
            """.trimIndent()
        } else {
            "true"
        }

        return """
            OTA_DIR=""
            if [ -d "/data/data/com.lenovo.ota" ]; then
                OTA_DIR="/data/data/com.lenovo.ota"
            elif [ -d "/data_mirror/data_ce/null/0/com.lenovo.ota" ]; then
                OTA_DIR="/data_mirror/data_ce/null/0/com.lenovo.ota"
            else
                echo "com.lenovo.ota data directory not found" >&2
                exit 1
            fi
            OWNER=$(stat -c '%u:%g' "${'$'}OTA_DIR")
            if [ -z "${'$'}OWNER" ]; then
                echo "failed to resolve directory owner" >&2
                exit 1
            fi
            am force-stop com.lenovo.ota
            rm -rf "${'$'}OTA_DIR/picture" &&
            mkdir -p "${'$'}OTA_DIR/shared_prefs" &&
            cp $xmlPath "${'$'}OTA_DIR/shared_prefs/otaPackageLog.xml" &&
            chown "${'$'}OWNER" "${'$'}OTA_DIR/shared_prefs" "${'$'}OTA_DIR/shared_prefs/otaPackageLog.xml" &&
            chmod 771 "${'$'}OTA_DIR/shared_prefs" &&
            chmod 660 "${'$'}OTA_DIR/shared_prefs/otaPackageLog.xml" &&
            (restorecon -R "${'$'}OTA_DIR/shared_prefs" 2>/dev/null || true) &&
            $pictureCopyBlock
        """.trimIndent()
    }

    private fun writeSharedPrefsXml(
        target: File,
        versionNumber: String,
        content: String,
        pictureUrl: String,
        updateToVersion: String,
        isDev: Boolean,
        needMoreButton: Boolean,
        size: Long
    ) {
        FileOutputStream(target).use { fos ->
            val serializer = Xml.newSerializer()
            serializer.setOutput(fos, "UTF-8")
            serializer.startDocument("utf-8", true)
            serializer.text("\n")
            serializer.startTag(null, "map")
            serializer.text("\n")

            writeStringTag(serializer, "NewVersionNumber", versionNumber)
            writeStringTag(serializer, "NewVersionContent", content)
            writeStringTag(serializer, "PictureUrl", pictureUrl)
            writeStringTag(serializer, "UpdateToVersion", updateToVersion)
            writeValueTag(serializer, "boolean", "isDev", isDev.toString())
            writeValueTag(serializer, "boolean", "needMoreButton", needMoreButton.toString())
            writeValueTag(serializer, "long", "size", size.toString())

            serializer.endTag(null, "map")
            serializer.text("\n")
            serializer.endDocument()
            serializer.flush()
        }
    }

    private fun writeStringTag(serializer: org.xmlpull.v1.XmlSerializer, name: String, value: String) {
        serializer.text("    ")
        serializer.startTag(null, "string")
        serializer.attribute(null, "name", name)
        serializer.text(value)
        serializer.endTag(null, "string")
        serializer.text("\n")
    }

    private fun writeValueTag(
        serializer: org.xmlpull.v1.XmlSerializer,
        tag: String,
        name: String,
        value: String
    ) {
        serializer.text("    ")
        serializer.startTag(null, tag)
        serializer.attribute(null, "name", name)
        serializer.attribute(null, "value", value)
        serializer.endTag(null, tag)
        serializer.text("\n")
    }

    private fun parseQueryXml(
        xmlContent: String,
        queriedFromVersion: String,
        currentDeviceVersion: String
    ): OtaChangelogQueryResult {
        if (xmlContent.isBlank()) {
            return OtaChangelogQueryResult.NoUpdate
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isCoalescing = true
        }
        val root = factory.newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8)))
            .documentElement
        val firmwareNodes = root.getElementsByTagName("firmware")
        if (firmwareNodes.length == 0) {
            return OtaChangelogQueryResult.NoUpdate
        }
        val firmwareElement = firmwareNodes.item(0) as? Element
            ?: return OtaChangelogQueryResult.NoUpdate

        val packageName = getTagText(root, "name").orEmpty()
        val updateToVersion = getTagText(root, "object_to_name").orEmpty()
        val size = getTagText(root, "size")?.toLongOrNull() ?: 0L

        val descMap = LinkedHashMap<String, String>()
        val childNodes = firmwareElement.childNodes
        for (i in 0 until childNodes.length) {
            val node = childNodes.item(i)
            val nodeName = node.nodeName ?: continue
            if (nodeName.startsWith("desc_") && node.firstChild != null) {
                val text = readAllChildText(node)
                if (text.isNotEmpty()) {
                    descMap[nodeName.substring(5)] = text
                }
            }
        }

        val pictureUrl = descMap["zip_url"].orEmpty().trim()
        val needMoreButton = descMap["en"]?.contains("go to the Vantage app") == true
        val rawDesc = resolveDescOfCurrentLang(descMap)
        val cleanDesc = stripInstallWarning(rawDesc)
        val isDev = updateToVersion.contains("DEV") || packageName.contains("DEV")
        val displayNumberSource = updateToVersion.ifEmpty { packageName }
        val displayVersionNumber = extractDisplayVersionNumber(displayNumberSource)

        val matchesCurrentVersion = currentDeviceVersion.isNotEmpty() && (
            updateToVersion.equals(currentDeviceVersion, ignoreCase = true) ||
                packageName.endsWith("_to_$currentDeviceVersion", ignoreCase = true)
            )

        return OtaChangelogQueryResult.Found(
            OtaRemoteChangelog(
                queriedFromVersion = queriedFromVersion,
                packageName = packageName,
                updateToVersion = updateToVersion,
                displayVersionNumber = displayVersionNumber,
                isDev = isDev,
                size = size,
                changelog = cleanDesc,
                pictureUrl = pictureUrl,
                needMoreButton = needMoreButton,
                currentDeviceVersion = currentDeviceVersion,
                matchesCurrentVersion = matchesCurrentVersion
            )
        )
    }

    private fun getTagText(root: Element, tagName: String): String? {
        val nodes = root.getElementsByTagName(tagName)
        if (nodes.length == 0) return null
        return readAllChildText(nodes.item(0))
    }

    private fun readAllChildText(node: Node): String {
        val first = node.firstChild ?: return ""
        return first.nodeValue ?: node.textContent.orEmpty()
    }

    private fun resolveDescOfCurrentLang(descMap: Map<String, String>): String {
        val currentLocale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val country = currentLocale.country.uppercase(Locale.US)
        val language = currentLocale.language.lowercase(Locale.US)
        val combined = "${language}_$country"

        val regionSpecific = when {
            "zh_CN".equals(combined, ignoreCase = true) -> descMap["cn"]
            "zh_TW".equals(combined, ignoreCase = true) -> descMap["tw"]
            else -> null
        }
        if (regionSpecific != null) return regionSpecific

        descMap[combined]?.let { return it }
        descMap[language]?.let { return it }

        if ("fil".equals(language, ignoreCase = true)) {
            descMap["tl_$country"]?.let { return it }
            descMap["tl"]?.let { return it }
        }
        if ("he".equals(language, ignoreCase = true)) {
            descMap["iw_$country"]?.let { return it }
            descMap["iw"]?.let { return it }
        }
        if ("id".equals(language, ignoreCase = true)) {
            descMap["in_$country"]?.let { return it }
            descMap["in"]?.let { return it }
        }
        descMap["en"]?.let { return it }
        return descMap.entries.firstOrNull { it.key != "zip_url" }?.value.orEmpty()
    }

    private fun stripInstallWarning(raw: String): String {
        val startTag = "<installWarning>"
        val endTag = "</installWarning>"
        if (!raw.contains(startTag) || !raw.contains(endTag)) return raw
        val startIdx = raw.indexOf(startTag)
        val endIdx = raw.indexOf(endTag)
        if (endIdx < startIdx) return raw
        val block = raw.substring(startIdx, endIdx + endTag.length)
        return raw.replace(block, "").trim()
    }

    private fun extractDisplayVersionNumber(raw: String): String {
        if (raw.isEmpty()) return ""
        var version = if (raw.contains("_to_")) raw.substringAfter("_to_") else raw
        val prefixes = listOf("ZUI_", "ZUX_", "ZUXOS_", "DF_", "OFFICE_", "BETA_")
        for (prefix in prefixes) {
            if (version.contains(prefix)) {
                version = version.substringAfter(prefix).substringBefore("_")
                break
            }
        }
        if (readRegion().equals("prc", ignoreCase = true)) {
            version = calibratePrcVersionNumber(version)
        }
        return version
    }

    private fun calibratePrcVersionNumber(version: String): String {
        val internal = resolveInternalVersion()
        if (internal.length < 5 || version.length <= 4) return version
        val prefix = version.substring(0, 4)
        if (prefix.equals(internal.substring(0, 4), ignoreCase = true)) return version
        val mapped = when {
            prefix.equals("17.0", ignoreCase = true) -> "1.1"
            prefix.equals("17.5", ignoreCase = true) -> "1.5"
            prefix.equals("18.0", ignoreCase = true) -> "2.0"
            prefix.equals("18.5", ignoreCase = true) -> "2.5"
            prefix.equals("19.0", ignoreCase = true) -> "3.0"
            else -> return version
        }
        return mapped + version.substring(4)
    }

    private fun resolveInternalVersion(): String {
        val sources = listOf(Build.DISPLAY.orEmpty(), Build.VERSION.INCREMENTAL.orEmpty())
        val prefixes = listOf("ZUI_", "ZUX_", "ZUXOS_", "DF_", "OFFICE_", "BETA_")
        for (source in sources) {
            for (prefix in prefixes) {
                if (source.contains(prefix)) {
                    return source.substringAfter(prefix).substringBefore("_")
                }
            }
        }
        return Build.VERSION.INCREMENTAL.orEmpty()
    }

    private fun postJsonWithQuery(urlStr: String, body: String, redirectsLeft: Int = 3): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            useCaches = false
            requestMethod = "POST"
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        return try {
            conn.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            if (code == 307 && redirectsLeft > 0) {
                val location = conn.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    conn.disconnect()
                    return postJsonWithQuery(location, body, redirectsLeft - 1)
                }
            }
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP $code")
            }
            readStreamUtf8(conn.inputStream)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadAndUnzip(urlStr: String, targetDir: File, redirectsLeft: Int = 3) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = PICTURE_TIMEOUT_MS
            readTimeout = PICTURE_TIMEOUT_MS
            requestMethod = "GET"
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if ((code == 301 || code == 302 || code == 307 || code == 308) && redirectsLeft > 0) {
                val location = conn.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    conn.disconnect()
                    downloadAndUnzip(location, targetDir, redirectsLeft - 1)
                    return
                }
            }
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP $code")
            }
            val rootCanonical = targetDir.canonicalPath
            ZipInputStream(BufferedInputStream(conn.inputStream)).use { zis ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val outFile = File(targetDir, entry.name)
                    val outCanonical = outFile.canonicalPath
                    if (!outCanonical.startsWith(rootCanonical + File.separator) && outCanonical != rootCanonical) {
                        throw SecurityException("Invalid zip entry path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                        FileOutputStream(outFile).use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read == -1) break
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun readStreamUtf8(input: InputStream?): String {
        if (input == null) return ""
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        input.use { stream ->
            while (true) {
                val read = stream.read(buf)
                if (read == -1) break
                baos.write(buf, 0, read)
            }
        }
        return baos.toString("UTF-8")
    }

    private fun loadGsn(): String {
        val keys = listOf("ro.odm.lenovo.gsn", "ro.lenovosn2", "ro.serialno", "ro.boot.serialno")
        for (key in keys) {
            val value = readProp(key)
            if (value.isNotEmpty() && !value.equals("unknown", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun readRegion(): String {
        val keys = listOf(
            "ro.config.zui.region",
            "ro.odm.lenovo.region",
            "ro.boot.target.region",
            "ro.lenovo.region"
        )
        for (key in keys) {
            val value = readProp(key)
            if (value.isNotEmpty()) return value
        }
        return "row"
    }

    private fun resolveFirmwareVersion(): String {
        val inc = Build.VERSION.INCREMENTAL.orEmpty().trim()
        if (inc.length >= 30) return inc
        val fallback = runCatching {
            BufferedReader(FileReader("/system/etc/version.conf"), 1024).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val current = line ?: continue
                    if (current.contains("framework") && current.contains(",")) {
                        return@use current.substringAfter(",").replace(" ", "")
                    }
                }
                ""
            }
        }.getOrDefault("")
        return fallback.ifEmpty { inc.replace(" ", "") }
    }

    private fun loadPid(): String {
        return runCatching {
            val raw = Settings.System.getString(context.contentResolver, "cm_lnv_lsf_pid_share")
            if (raw.isNullOrEmpty()) return@runCatching ""
            val decoded = String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8)
            decoded.substringBefore(":")
        }.getOrDefault("")
    }

    private fun readTotalRamGb(): Int {
        val kb = runCatching {
            BufferedReader(FileReader("/proc/meminfo"), 2048).use { reader ->
                val line = reader.readLine().orEmpty()
                line.substringAfter("MemTotal:", "").replace(Regex("\\D+"), "").toLongOrNull() ?: 0L
            }
        }.getOrDefault(0L)
        if (kb <= 0L) return 1
        val bytes = kb * 1024.0
        return ceil(bytes / (1024.0 * 1024.0 * 1024.0)).toInt().coerceAtLeast(1)
    }

    private fun readProp(key: String): String {
        val result = shellExecutor.executeRootCommand("getprop $key", PROP_TIMEOUT_SECONDS)
        return if (result.isSuccess) result.output.trim() else ""
    }

    private fun shellSingleQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    companion object {
        private const val TAG = "OtaChangelogRecovery"
        private const val UPDATE_SERVLET_URL_QUERY = "https://ota.lenovo.com/engine/upgrade?"
        private const val EMPTY_QUERY_BODY = "{\"update_packages\":[],\"update_packages_data\":[]}"
        private const val TEMP_LOG_XML_NAME = "ota_package_log_import.xml"
        private const val PICTURE_STAGING_DIR_NAME = "ota_picture_staging"
        private const val HTTP_TIMEOUT_MS = 30_000
        private const val PICTURE_TIMEOUT_MS = 15_000
        private const val PROP_TIMEOUT_SECONDS = 3
        private const val ROOT_IMPORT_TIMEOUT_SECONDS = 30
    }
}
