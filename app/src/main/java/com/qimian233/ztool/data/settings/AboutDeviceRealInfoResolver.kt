package com.qimian233.ztool.data.settings

import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.TextUtils
import android.text.format.Formatter
import android.view.View
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.utils.ZuiThemeServiceBridge
import java.io.File
import java.util.Locale

/** Real device values resolved from system properties, settings, and target app resources. */
data class AboutDeviceRealInfo(
    val headerTitle: String = "",
    val deviceName: String = "",
    val systemUpdate: String = "",
    val model: String = "",
    val cpu: String = "",
    val rom: String = "",
    val availableRomSpace: String? = null,
    val availableRomSpaceI18n: String? = null,
    val ram: String = "",
    val ramSnapshot: AboutDeviceRamFormatter.RamSnapshot = AboutDeviceRamFormatter.RamSnapshot(),
    val ramExpansionSummaryTemplate: String? = null,
    val software: String = "",
    val androidVersion: String = ""
)

/** Mirrors ZUI Settings About Tablet controllers to resolve real device display values. */
internal class AboutDeviceRealInfoResolver(
    private val getProp: (key: String, default: String) -> String =
        ZuiThemeServiceBridge::getSystemProperty,
    private val getSecureSetting: (key: String) -> String?,
    private val getSystemSettingString: (key: String) -> String?,
    private val getSystemSettingInt: (key: String, default: Int) -> Int,
    private val getSettingsBoolean: (resName: String) -> Boolean?,
    private val getSettingsString: (resName: String, args: Array<out Any>) -> String?,
    private val readFileLines: (path: String) -> List<String>?,
    private val getDataStorageBytes: () -> Pair<Long, Long>?,
    private val formatFileSize: (bytes: Long) -> String,
    private val resolveAvailableRomSpace: () -> String? = { null },
    private val resolveRamMetrics: () -> AboutDeviceRamFormatter.MemoryMetrics? = { null },
    private val buildModel: String = Build.MODEL,
    private val androidVersionDisplay: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY
    } else {
        Build.VERSION.RELEASE
    },
    private val localeLanguage: String = Locale.getDefault().language,
    private val isRtlLayout: Boolean =
        TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL
) {

    fun resolve(): AboutDeviceRealInfo {
        val software = resolveSoftwareVersion()
        val availSpace = resolveAvailableRomSpace()?.takeIf { it.isNotEmpty() }
        val availSpaceI18n = availSpace?.let {
            getSettingsString(RES_ROM_INFO_AVAIL_NO_UNIT, arrayOf(it)) ?: it
        }
        val ramMetrics = resolveRamMetrics()
        val ramExpansion = AboutDeviceRamFormatter.readSystemExpansion(getGbShort(), getProp)
        val ramExpansionSummaryTemplate =
            getSettingsString(RES_MEMORY_EXPANSION_RAM_SUMMARY, emptyArray())
                ?.takeIf { it.isNotBlank() }
        return AboutDeviceRealInfo(
            headerTitle = resolveHeaderTitle(),
            deviceName = resolveDeviceName(),
            systemUpdate = resolveSystemUpdate(software),
            model = resolveDeviceModel(),
            cpu = resolveCpuInfo(),
            rom = resolveRomInfo(),
            availableRomSpace = availSpace,
            availableRomSpaceI18n = availSpaceI18n,
            ram = resolveRamInfo(),
            ramSnapshot = AboutDeviceRamFormatter.RamSnapshot(
                available = ramMetrics?.available,
                used = ramMetrics?.used,
                total = ramMetrics?.total,
                expansion = ramExpansion
            ),
            ramExpansionSummaryTemplate = ramExpansionSummaryTemplate,
            software = software,
            androidVersion = androidVersionDisplay
        )
    }

    /** Returns optional `com.android.settings` drawable name and ordered file paths for default header art. */
    fun resolveDefaultHeaderImageCandidates(
        rootDirPath: String = Environment.getRootDirectory().path
    ): Pair<String?, List<String>> {
        if (isMojitoDevice() && isPrcVersion()) {
            val backColor = getProp("ro.vendor.lenovo.backcolor", "")
                .trim()
                .uppercase(Locale.ROOT)
            val drawableName = when {
                backColor.contains("AURORA") -> "mojito_purple"
                backColor.contains("WHITE") -> "mojito_white"
                backColor.contains("BLACK") -> "mojito_black"
                else -> null
            }
            if (drawableName != null) {
                return drawableName to emptyList()
            }
        } else if (isMojitoDevice() && isRowVersion()) {
            return "mojito_square" to emptyList()
        }

        if (isPadMoscato()) {
            val drawableName = if (isMoscatoMOTO()) {
                "device_image_moscato_moto"
            } else {
                "device_image_moscato"
            }
            return drawableName to emptyList()
        }

        val candidates = LinkedHashSet<String>()
        if (isPadCava()) {
            val colorChoice = getProp("ro.boot.colorchoice", "1")
            candidates.add("$rootDirPath/etc/deviceinfo/device_image_cava_$colorChoice.png")
        }

        val countryCode = getProp("ro.boot.countrycode", "")
        if ((isPadSycamore() && isRowVersion() || isTopaz()) && countryCode.length >= 3) {
            when (countryCode[2]) {
                'I' -> candidates.add("$rootDirPath/etc/deviceinfo/device_image_fifa.png")
                'O' -> candidates.add("$rootDirPath/etc/deviceinfo/device_image_cnox.png")
            }
        }

        val usage = getProp("ro.vendor.config.lgsi.customize.usage", "")
            .lowercase(Locale.ROOT)
        if (usage.isNotEmpty()) {
            candidates.add("$rootDirPath/etc/deviceinfo/device_image_$usage.png")
        }

        when (getProp("ro.vendor.lenovo.backcolor", "")) {
            "NEBULA" -> candidates.add("$rootDirPath/etc/deviceinfo/device_image_deeppurple.png")
            "GLACIER WHITE" -> candidates.add("$rootDirPath/etc/deviceinfo/device_image_white.png")
            "AURORA" -> candidates.add("$rootDirPath/etc/deviceinfo/device_image_lightpurple.png")
        }

        candidates.add("$rootDirPath/etc/deviceinfo/device_image.png")
        return null to candidates.toList()
    }

    private fun resolveHeaderTitle(): String {
        val rebrand = getSecureSetting(SETTING_REBRAND_MARKETING_NAME)
        if (!rebrand.isNullOrEmpty()) {
            return rebrand
        }
        return resolvePropName()
    }

    private fun resolveDeviceName(): String {
        val rebrand = getSecureSetting(SETTING_REBRAND_MARKETING_NAME)
        if (!rebrand.isNullOrEmpty()) {
            return rebrand
        }

        val majorName = getSystemSettingString(SETTING_KEY_DEVICE_MAJOR_NAME)
        val hasNick = getSystemSettingInt(SETTING_HAS_NICK_NAME, -1)
        if (!majorName.isNullOrEmpty() && hasNick == 0) {
            return majorName
        }

        val propName = resolvePropName().ifEmpty { buildModel }
        val nickName = getSystemSettingString(SETTING_KEY_DEVICE_NICK_NAME)

        if (nickName.isNullOrEmpty()) {
            return if (isLenovoPhone()) {
                val lenovoTitle = if (isPadDevice()) {
                    "Lenovo "
                } else {
                    getSettingsString(RES_LENOVO_TITLE, emptyArray()) ?: "Lenovo "
                }
                propName.replace("Lenovo ", lenovoTitle)
            } else {
                propName.trim()
            }
        }

        val lenovoTitle = getSettingsString(RES_LENOVO_TITLE, emptyArray()) ?: "Lenovo "
        val motoTitle = getSettingsString(RES_MOTO_TITLE, emptyArray()) ?: "moto"
        val brandTitle = if (isLenovoPhone()) lenovoTitle else motoTitle
        val shortName = if (isLenovoPhone()) {
            propName.replace("Lenovo ", lenovoTitle)
        } else if (propName.lowercase(Locale.ROOT).startsWith(brandTitle.lowercase(Locale.ROOT))) {
            propName
        } else {
            "$brandTitle $propName"
        }

        return getSettingsString(RES_XUI_DEVICE_NICK_NAME, arrayOf(nickName, shortName))
            ?: "$nickName $shortName"
    }

    private fun resolveDeviceModel(): String {
        val rebrand = getSecureSetting(SETTING_REBRAND_MODEL_NAME)
        if (!rebrand.isNullOrEmpty()) {
            return rebrand
        }
        return buildModel + resolveMsvSuffix()
    }

    private fun resolveMsvSuffix(): String {
        val firstLine = readFileLines(PATH_MSV)?.firstOrNull()?.trim() ?: return ""
        val parsed = firstLine.toLongOrNull(16) ?: return ""
        return if (parsed == 0L) " (ENGINEERING)" else ""
    }

    private fun resolveCpuInfo(): String {
        if (getSettingsBoolean(RES_CONFIG_DISPLAY_PROP_CPU_INFO) == true) {
            return getSettingsString(RES_CPU_INFO_DISPLAY, emptyArray()).orEmpty()
        }
        val prop = getProp(PROP_ZUK_CPUINFO, "")
            .ifEmpty { getProp(PROP_LGSI_CPUINFO, "") }
        if (prop.isEmpty()) {
            return ""
        }
        if (isMediaTekPlatform()) {
            return prop
        }
        return getSettingsString(RES_PROCESSOR_MODEL_PAD_TOPAZ, emptyArray())
            ?.takeIf { it.isNotBlank() }
            ?: prop
    }

    private fun resolveRamInfo(): String {
        val gbShort = getGbShort()
        val memTotalBytes = readMemTotalBytes()
        val bucketGb = if (memTotalBytes > 0L) {
            RAM_BUCKET_GB.firstOrNull { memTotalBytes <= it.toLong() * GIB_BYTES } ?: 0
        } else {
            0
        }

        var baseRam = if (bucketGb > 0) {
            val rawRam = "$bucketGb $gbShort"
            getSettingsString(RES_RAM_INFO_SUMMARY_NO_UNIT, arrayOf(rawRam)) ?: rawRam
        } else {
            ""
        }

        if (isTenet()) {
            val boardId = getProp(PROP_HW_BOARD_ID, "")
            val match = BOARD_ID_PATTERN.find(boardId)
            val extracted = match?.groupValues?.getOrNull(1)
            if (!extracted.isNullOrEmpty()) {
                baseRam = "$extracted $gbShort"
            }
        }

        if (baseRam.isEmpty()) {
            return ""
        }

        val expansionList = getProp(PROP_MEMORY_EXPANSION_LIST, "")
        val expansionEnabled = getProp(PROP_MEMORY_EXPANSION_ENABLED, "false") == "true"
        if (expansionList.isEmpty() || !expansionEnabled) {
            return baseRam
        }

        val rawSize = getProp(PROP_MEMORY_EXPANSION_SIZE, "0").replace("G", "")
        val expansionFormatted = "$rawSize $gbShort"
        return getSettingsString(
            RES_MEMORY_EXPANSION_RAM_SUMMARY,
            arrayOf(baseRam, expansionFormatted)
        ) ?: "$baseRam + $expansionFormatted"
    }

    private fun resolveRomInfo(): String {
        val (availBytes, totalBytes) = getDataStorageBytes() ?: return ""
        val availFormatted = formatFileSize(availBytes)
        val availStr = getSettingsString(RES_ROM_INFO_AVAIL_NO_UNIT, arrayOf(availFormatted))
            ?: availFormatted
        val gbShort = getGbShort()
        val totalStr = resolveTotalRomBucket(totalBytes, gbShort)
        return "$availStr/$totalStr"
    }

    private fun resolveTotalRomBucket(totalBytes: Long, gbShort: String): String {
        var index = 0
        while (index < ROM_SIZE_THRESHOLDS.size && totalBytes > ROM_SIZE_THRESHOLDS[index]) {
            index++
        }
        if (index == ROM_SIZE_THRESHOLDS.size) {
            index--
        }
        return if (index == ROM_SIZE_THRESHOLDS.lastIndex) {
            "1T"
        } else {
            "${ROM_BUCKET_GB_LABELS[index]} $gbShort"
        }
    }

    private fun resolveSoftwareVersion(): String {
        val versionNum = resolveVersionNum(isDisplayDev = true) ?: return ""
        val prefix = if (isRowVersion()) "Lenovo ZUI " else "ZUXOS "
        return prefix + versionNum
    }

    private fun resolveSystemUpdate(softwareFallback: String): String {
        val versionNum = resolveVersionNum(isDisplayDev = false) ?: return softwareFallback
        val versionLabel = getSettingsString(RES_VERSION_NUM, emptyArray())
            ?.takeIf { it.isNotBlank() }
            ?: return softwareFallback
        return "$versionLabel $versionNum"
    }

    private fun resolveVersionNum(isDisplayDev: Boolean): String? {
        val raw = getSoftwareVersion(KEY_OPERATING, isDisplayDev) ?: return null
        val parts = raw.split(".", limit = 3)
        if (parts.size != 3) {
            return raw
        }
        return "${parts[0]}.${parts[1]}.${parts[2]}"
    }

    private fun getSoftwareVersion(key: String, isDisplayDev: Boolean): String? {
        val lines = readFileLines(PATH_VERSION_CONF) ?: return null
        var versionTypeRes: String? = null
        for (line in lines) {
            if (line.contains(DEV_VERSION)) {
                versionTypeRes = RES_VERSION_DEV
            } else if (line.contains(ST_VERSION)) {
                versionTypeRes = RES_VERSION_ST
            } else if (line.contains(key)) {
                val commaIdx = line.indexOf(',')
                if (commaIdx < 0) return null
                val rawValue = line.substring(commaIdx + 1)
                val typeSuffix = if (versionTypeRes == null) {
                    ""
                } else {
                    val label = getSettingsString(versionTypeRes, emptyArray())
                        ?: defaultVersionTypeLabel(versionTypeRes)
                    " $label"
                }
                val displayedSuffix = if (isDisplayDev) typeSuffix else ""
                return if (isRtlLayout) {
                    "$displayedSuffix $rawValue"
                } else {
                    "$rawValue$displayedSuffix"
                }
            }
        }
        return null
    }

    private fun readMemTotalBytes(): Long {
        val lines = readFileLines(PATH_MEMINFO) ?: return 0L
        for (line in lines) {
            if (line.isEmpty()) break
            if (!line.contains(PREFIX_MEM_TOTAL)) continue
            val parts = line.split(":")
            if (parts.size != 2 || parts[1].isEmpty()) break
            var trimmed = parts[1].trim()
            val lastSpace = trimmed.lastIndexOf(' ')
            if (lastSpace > 0) {
                trimmed = trimmed.substring(0, lastSpace)
            }
            val kb = trimmed.toLongOrNull() ?: return 0L
            return kb * 1024L
        }
        return 0L
    }

    private fun getGbShort(): String {
        return getSettingsString(RES_GIGABYTE_SHORT, emptyArray())
            ?.takeIf { it.isNotBlank() }
            ?: "GB"
    }

    private fun resolvePropName(): String {
        val fallback = buildModel
        return if (isRowVersion() || localeLanguage.contains("zh")) {
            getProp(PROP_VENDOR_MARKET_NAME, "")
                .ifEmpty { getProp(PROP_MARKET_NAME, fallback) }
        } else {
            getProp(PROP_VENDOR_EN_MARKET_NAME, "")
                .ifEmpty { getProp(PROP_EN_MARKET_NAME, fallback) }
        }
    }

    private fun isRowVersion(): Boolean {
        val region = getProp(PROP_LGSI_REGION, "")
            .ifEmpty { getProp(PROP_ZUI_REGION, "") }
        return region.equals("ROW", ignoreCase = true)
    }

    private fun isPrcVersion(): Boolean {
        val region = getProp(PROP_LGSI_REGION, "")
            .ifEmpty { getProp(PROP_ZUI_REGION, "") }
        return region.equals("PRC", ignoreCase = true)
    }

    private fun isMediaTekPlatform(): Boolean {
        val base = getProp(PROP_LGSI_CODE_BASE, "")
        val hardware = if (base.isEmpty()) getProp(PROP_ZUI_HARDWARE, "") else base
        return hardware == "mtk"
    }

    private fun isTenet(): Boolean =
        getProp(PROP_PRODUCT_DEVICE, "").contains("TB571")

    private fun isTopaz(): Boolean =
        getProp(PROP_PRODUCT_DEVICE, "").contains("TB710FU")

    private fun isMojitoDevice(): Boolean =
        getProp(PROP_LGSI_PROJECT, "").contains("mojito")

    private fun isPadSycamore(): Boolean {
        val project = getProp(PROP_LGSI_PROJECT, "")
        return if (project.isEmpty()) {
            getProp(PROP_LGSI_SYS_PROJECT, "") == "sycamore"
        } else {
            project.contains("sycamore")
        }
    }

    private fun isPadCava(): Boolean =
        getProp(PROP_LGSI_PROJECT, "") == "cava"

    private fun isPadMoscato(): Boolean =
        getProp(PROP_LGSI_PROJECT, "").contains("moscato")

    private fun isMoscatoMOTO(): Boolean =
        getProp(PROP_PRODUCT_MODEL, "").contains("XT2675-1")

    private fun isLenovoPhone(): Boolean {
        val brand = getProp(PROP_PRODUCT_BRAND, "")
        val vendorBrand = getProp(PROP_PRODUCT_VENDOR_BRAND, "")
        return brand.equals("Lenovo", ignoreCase = true) ||
            brand.equals("ZUK", ignoreCase = true) ||
            brand.equals("qti", ignoreCase = true) ||
            vendorBrand.equals("Lenovo", ignoreCase = true)
    }

    private fun isPadDevice(): Boolean {
        val deviceType = getProp(PROP_ZUI_DEVICETYPE, "")
        return deviceType.isEmpty() || deviceType.startsWith("PAD")
    }

    private fun defaultVersionTypeLabel(resName: String): String = when (resName) {
        RES_VERSION_DEV -> "DEV"
        RES_VERSION_ST -> "ST"
        else -> ""
    }

    companion object {
        private const val GIB_BYTES = 1073741824L
        private const val PATH_MEMINFO = "/proc/meminfo"
        private const val PATH_VERSION_CONF = "/etc/version.conf"
        private const val PATH_MSV = "/sys/board_properties/soc/msv"
        private const val PREFIX_MEM_TOTAL = "MemTotal"
        private const val KEY_OPERATING = "operating"
        private const val DEV_VERSION = "DEV"
        private const val ST_VERSION = "ST"

        private const val SETTING_REBRAND_MARKETING_NAME = "csdk_rebrand_marketing_name"
        private const val SETTING_REBRAND_MODEL_NAME = "csdk_rebrand_model_name"
        private const val SETTING_KEY_DEVICE_MAJOR_NAME = "key_device_major_name"
        private const val SETTING_KEY_DEVICE_NICK_NAME = "key_device_nick_name"
        private const val SETTING_HAS_NICK_NAME = "has_nick_name"

        private const val PROP_LGSI_REGION = "ro.config.lgsi.region"
        private const val PROP_ZUI_REGION = "ro.config.zui.region"
        private const val PROP_LGSI_CODE_BASE = "ro.config.lgsi.code.base"
        private const val PROP_ZUI_HARDWARE = "ro.config.zui.hardware"
        private const val PROP_LGSI_PROJECT = "ro.config.lgsi.project"
        private const val PROP_LGSI_SYS_PROJECT = "ro.config.lgsi.sys.project"
        private const val PROP_PRODUCT_DEVICE = "ro.product.product.device"
        private const val PROP_PRODUCT_MODEL = "ro.product.model"
        private const val PROP_PRODUCT_BRAND = "ro.product.brand"
        private const val PROP_PRODUCT_VENDOR_BRAND = "ro.product.vendor.brand"
        private const val PROP_ZUI_DEVICETYPE = "ro.config.zui.devicetype"
        private const val PROP_VENDOR_MARKET_NAME = "ro.vendor.config.lgsi.market_name"
        private const val PROP_MARKET_NAME = "ro.config.lgsi.market_name"
        private const val PROP_VENDOR_EN_MARKET_NAME = "ro.vendor.config.lgsi.en.market_name"
        private const val PROP_EN_MARKET_NAME = "ro.config.lgsi.en.market_name"
        private const val PROP_ZUK_CPUINFO = "ro.config.zuk.cpuinfo"
        private const val PROP_LGSI_CPUINFO = "ro.config.lgsi.cpuinfo"
        private const val PROP_HW_BOARD_ID = "ro.boot.hwboardid"
        private const val PROP_MEMORY_EXPANSION_ENABLED = "persist.sys.zram_wb_enabled"
        private const val PROP_MEMORY_EXPANSION_LIST = "persist.sys.zram_wb_list"
        private const val PROP_MEMORY_EXPANSION_SIZE = "persist.sys.zram_wb_size"

        private const val RES_CONFIG_DISPLAY_PROP_CPU_INFO = "config_display_prop_cpu_info"
        private const val RES_CPU_INFO_DISPLAY = "cpu_info_display"
        private const val RES_PROCESSOR_MODEL_PAD_TOPAZ = "device_info_processor_model_pad_topaz"
        private const val RES_GIGABYTE_SHORT = "gigabyteShort"
        private const val RES_MEMORY_EXPANSION_RAM_SUMMARY = "memory_expansion_ram_summary"
        private const val RES_RAM_INFO_SUMMARY_NO_UNIT = "ram_info_summary_no_unit"
        private const val RES_ROM_INFO_AVAIL_NO_UNIT = "rom_info_avail_no_unit"
        private const val RES_VERSION_DEV = "version_dev"
        private const val RES_VERSION_ST = "version_st"
        private const val RES_VERSION_NUM = "version_num"
        private const val RES_LENOVO_TITLE = "lenovo_title"
        private const val RES_MOTO_TITLE = "Moto_title"
        private const val RES_XUI_DEVICE_NICK_NAME = "xui_device_nick_name"

        private val BOARD_ID_PATTERN = Regex("_(\\d{1,2})")

        // Matches com.lenovo.settings.deviceinfo.crr.Size buckets.
        private val RAM_BUCKET_GB = intArrayOf(
            0, 1, 2, 3, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 26, 28,
            30, 32, 34, 36, 38, 40, 42, 44, 46, 48, 50, 52, 54, 56, 58, 60, 62, 64, 128
        )

        // Matches RomSizePreferenceController.getTotalMemSizeInfo() thresholds (2 GiB .. 1 TiB).
        private val ROM_SIZE_THRESHOLDS = longArrayOf(
            2147483648L,
            4294967296L,
            8589934592L,
            17179869184L,
            34359738368L,
            68719476736L,
            137438953472L,
            274877906944L,
            549755813888L,
            644245094400L,
            1099511627776L
        )
        private val ROM_BUCKET_GB_LABELS = intArrayOf(2, 4, 8, 16, 32, 64, 128, 256, 512, 640)

        fun fromContext(
            context: Context,
            shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
        ): AboutDeviceRealInfoResolver {
            val settingsPkg = ScopeKeys.SETTINGS.packageName
            val settingsResources: Resources? = runCatching {
                context.packageManager.getResourcesForApplication(settingsPkg)
            }.getOrNull()

            return AboutDeviceRealInfoResolver(
                getSecureSetting = { key ->
                    runCatching { Settings.Secure.getString(context.contentResolver, key) }
                        .getOrNull()
                },
                getSystemSettingString = { key ->
                    runCatching { Settings.System.getString(context.contentResolver, key) }
                        .getOrNull()
                },
                getSystemSettingInt = { key, default ->
                    runCatching { Settings.System.getInt(context.contentResolver, key, default) }
                        .getOrDefault(default)
                },
                getSettingsBoolean = { resName ->
                    val res = settingsResources ?: return@AboutDeviceRealInfoResolver null
                    runCatching {
                        val id = res.getIdentifier(resName, "bool", settingsPkg)
                        if (id != 0) res.getBoolean(id) else null
                    }.getOrNull()
                },
                getSettingsString = { resName, args ->
                    val res = settingsResources ?: return@AboutDeviceRealInfoResolver null
                    runCatching {
                        val id = res.getIdentifier(resName, "string", settingsPkg)
                        if (id == 0) {
                            null
                        } else if (args.isEmpty()) {
                            res.getString(id)
                        } else {
                            res.getString(id, *args)
                        }
                    }.getOrNull()
                },
                readFileLines = { path ->
                    readLinesWithVersionFallback(path, shellExecutor)
                },
                getDataStorageBytes = {
                    runCatching {
                        val statFs = StatFs(Environment.getDataDirectory().path)
                        val blockSize = statFs.blockSizeLong
                        val avail = statFs.availableBlocksLong * blockSize
                        val total = statFs.blockCountLong * blockSize
                        avail to total
                    }.getOrNull()
                },
                formatFileSize = { bytes -> Formatter.formatFileSize(context, bytes) },
                resolveAvailableRomSpace = {
                    AboutDeviceRomFormatter.resolveAvailableSpaceFromSettings(context)
                },
                resolveRamMetrics = {
                    AboutDeviceRamFormatter.readMemoryMetrics(context)
                }
            )
        }

        private fun readLinesWithVersionFallback(
            path: String,
            shellExecutor: EnhancedShellExecutor
        ): List<String>? {
            val direct = runCatching {
                val file = File(path)
                if (file.isFile && file.canRead()) file.readLines() else null
            }.getOrNull()
            if (direct != null) {
                return direct
            }
            if (path == PATH_VERSION_CONF) {
                val shellResult = runCatching {
                    shellExecutor.executeRootCommand("cat \"$path\"", 5)
                }.getOrNull()
                if (shellResult != null && shellResult.isSuccess && shellResult.output.isNotEmpty()) {
                    return shellResult.output.lines()
                }
            }
            return null
        }
    }
}
