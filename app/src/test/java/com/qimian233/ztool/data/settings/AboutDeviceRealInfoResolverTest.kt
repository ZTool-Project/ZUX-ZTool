package com.qimian233.ztool.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AboutDeviceRealInfoResolverTest {

    private fun createResolver(
        props: Map<String, String> = emptyMap(),
        secureSettings: Map<String, String> = emptyMap(),
        systemStringSettings: Map<String, String> = emptyMap(),
        systemIntSettings: Map<String, Int> = emptyMap(),
        boolResources: Map<String, Boolean> = emptyMap(),
        stringResources: Map<String, String> = emptyMap(),
        files: Map<String, List<String>> = emptyMap(),
        storageBytes: Pair<Long, Long>? = 50_000_000_000L to 200_000_000_000L,
        formatSize: (Long) -> String = { bytes -> "${bytes / 1_000_000_000L} GB" },
        resolveAvailableRomSpace: () -> String? = { null },
        resolveRamMetrics: () -> AboutDeviceRamFormatter.MemoryMetrics? = { null },
        buildModel: String = "TB321FU",
        androidVersion: String = "17",
        language: String = "zh",
        isRtl: Boolean = false
    ): AboutDeviceRealInfoResolver {
        return AboutDeviceRealInfoResolver(
            getProp = { key, default -> props[key] ?: default },
            getSecureSetting = { key -> secureSettings[key] },
            getSystemSettingString = { key -> systemStringSettings[key] },
            getSystemSettingInt = { key, default -> systemIntSettings[key] ?: default },
            getSettingsBoolean = { name -> boolResources[name] },
            getSettingsString = { name, args ->
                val template = stringResources[name] ?: return@AboutDeviceRealInfoResolver null
                if (args.isEmpty()) template else String.format(template, *args)
            },
            readFileLines = { path -> files[path] },
            getDataStorageBytes = { storageBytes },
            formatFileSize = formatSize,
            resolveAvailableRomSpace = resolveAvailableRomSpace,
            resolveRamMetrics = resolveRamMetrics,
            buildModel = buildModel,
            androidVersionDisplay = androidVersion,
            localeLanguage = language,
            isRtlLayout = isRtl
        )
    }

    @Test
    fun `headerTitle prioritizes csdk_rebrand_marketing_name over market props`() {
        val resolver = createResolver(
            props = mapOf(
                "ro.vendor.config.lgsi.market_name" to "Vendor Market",
                "ro.config.lgsi.market_name" to "Base Market"
            ),
            secureSettings = mapOf("csdk_rebrand_marketing_name" to "Custom Rebrand")
        )
        assertEquals("Custom Rebrand", resolver.resolve().headerTitle)
    }

    @Test
    fun `headerTitle selects market name by region and locale`() {
        val zhResolver = createResolver(
            props = mapOf(
                "ro.config.lgsi.region" to "PRC",
                "ro.vendor.config.lgsi.market_name" to "拯救者平板 Y700",
                "ro.vendor.config.lgsi.en.market_name" to "Legion Tab"
            ),
            language = "zh"
        )
        assertEquals("拯救者平板 Y700", zhResolver.resolve().headerTitle)

        val enPrcResolver = createResolver(
            props = mapOf(
                "ro.config.lgsi.region" to "PRC",
                "ro.vendor.config.lgsi.market_name" to "拯救者平板 Y700",
                "ro.config.lgsi.en.market_name" to "Legion Tab"
            ),
            language = "en"
        )
        assertEquals("Legion Tab", enPrcResolver.resolve().headerTitle)

        val rowResolver = createResolver(
            props = mapOf(
                "ro.config.lgsi.region" to "ROW",
                "ro.config.lgsi.market_name" to "Lenovo Legion Tab",
                "ro.config.lgsi.en.market_name" to "Unused EN"
            ),
            language = "en"
        )
        assertEquals("Lenovo Legion Tab", rowResolver.resolve().headerTitle)
    }

    @Test
    fun `deviceName resolves rebrand, major name, nick name, and pad brand`() {
        val rebrand = createResolver(
            secureSettings = mapOf("csdk_rebrand_marketing_name" to "Rebrand Tab"),
            systemStringSettings = mapOf("key_device_major_name" to "Major Name"),
            systemIntSettings = mapOf("has_nick_name" to 0)
        )
        assertEquals("Rebrand Tab", rebrand.resolve().deviceName)

        val major = createResolver(
            systemStringSettings = mapOf("key_device_major_name" to "My Y700"),
            systemIntSettings = mapOf("has_nick_name" to 0)
        )
        assertEquals("My Y700", major.resolve().deviceName)

        val nick = createResolver(
            props = mapOf(
                "ro.product.brand" to "Lenovo",
                "ro.config.lgsi.market_name" to "Lenovo Y700"
            ),
            systemStringSettings = mapOf("key_device_nick_name" to "Alice"),
            systemIntSettings = mapOf("has_nick_name" to 1),
            stringResources = mapOf(
                "lenovo_title" to "联想 ",
                "xui_device_nick_name" to "%1\$s的%2\$s"
            )
        )
        assertEquals("Alice的联想 Y700", nick.resolve().deviceName)

        val padFallback = createResolver(
            props = mapOf(
                "ro.product.brand" to "Lenovo",
                "ro.config.zui.devicetype" to "PAD",
                "ro.config.lgsi.market_name" to "Lenovo Pad Pro"
            ),
            stringResources = mapOf("lenovo_title" to "联想 ")
        )
        assertEquals("Lenovo Pad Pro", padFallback.resolve().deviceName)
    }

    @Test
    fun `model resolves rebrand and engineering msv suffix`() {
        val rebrand = createResolver(
            secureSettings = mapOf("csdk_rebrand_model_name" to "Custom Model"),
            files = mapOf("/sys/board_properties/soc/msv" to listOf("0"))
        )
        assertEquals("Custom Model", rebrand.resolve().model)

        val eng = createResolver(
            files = mapOf("/sys/board_properties/soc/msv" to listOf("00000000"))
        )
        assertEquals("TB321FU (ENGINEERING)", eng.resolve().model)

        val engHexZero = createResolver(
            files = mapOf("/sys/board_properties/soc/msv" to listOf("0"))
        )
        assertEquals("TB321FU (ENGINEERING)", engHexZero.resolve().model)

        val prod = createResolver(
            files = mapOf("/sys/board_properties/soc/msv" to listOf("1a"))
        )
        assertEquals("TB321FU", prod.resolve().model)
    }

    @Test
    fun `cpu follows config bool, mtk platform, and topaz resource`() {
        val fromPropConfig = createResolver(
            boolResources = mapOf("config_display_prop_cpu_info" to true),
            stringResources = mapOf("cpu_info_display" to "Snapdragon 8 Elite")
        )
        assertEquals("Snapdragon 8 Elite", fromPropConfig.resolve().cpu)

        val mtk = createResolver(
            props = mapOf(
                "ro.config.lgsi.code.base" to "mtk",
                "ro.config.zuk.cpuinfo" to "Dimensity 9400"
            ),
            boolResources = mapOf("config_display_prop_cpu_info" to false),
            stringResources = mapOf("device_info_processor_model_pad_topaz" to "Ignored")
        )
        assertEquals("Dimensity 9400", mtk.resolve().cpu)

        val qcomWithRes = createResolver(
            props = mapOf(
                "ro.config.lgsi.code.base" to "qcom",
                "ro.config.lgsi.cpuinfo" to "SM8750"
            ),
            boolResources = mapOf("config_display_prop_cpu_info" to false),
            stringResources = mapOf("device_info_processor_model_pad_topaz" to "Snapdragon 8 Gen 3")
        )
        assertEquals("Snapdragon 8 Gen 3", qcomWithRes.resolve().cpu)

        val qcomFallback = createResolver(
            props = mapOf(
                "ro.config.lgsi.code.base" to "qcom",
                "ro.config.lgsi.cpuinfo" to "SM8750"
            )
        )
        assertEquals("SM8750", qcomFallback.resolve().cpu)
    }

    @Test
    fun `ram rounds meminfo bucket, overrides tenet, and formats memory expansion`() {
        val standard = createResolver(
            files = mapOf("/proc/meminfo" to listOf("MemTotal:       15678912 kB")),
            stringResources = mapOf(
                "gigabyteShort" to "GB",
                "ram_info_summary_no_unit" to "%1\$s"
            )
        )
        assertEquals("16 GB", standard.resolve().ram)

        val expanded = createResolver(
            props = mapOf(
                "persist.sys.zram_wb_list" to "4_6_8",
                "persist.sys.zram_wb_enabled" to "true",
                "persist.sys.zram_wb_size" to "8G"
            ),
            files = mapOf("/proc/meminfo" to listOf("MemTotal:       11800000 kB")),
            stringResources = mapOf(
                "gigabyteShort" to "GB",
                "ram_info_summary_no_unit" to "%1\$s",
                "memory_expansion_ram_summary" to "%1\$s + %2\$s"
            )
        )
        assertEquals("12 GB + 8 GB", expanded.resolve().ram)

        val tenet = createResolver(
            props = mapOf(
                "ro.product.product.device" to "TB571FU",
                "ro.boot.hwboardid" to "EVT_12_REV"
            ),
            files = mapOf("/proc/meminfo" to listOf("MemTotal:       11800000 kB"))
        )
        assertEquals("12 GB", tenet.resolve().ram)
    }

    @Test
    fun `rom maps total bytes to bucket table with formatted available space`() {
        val rom256 = createResolver(
            storageBytes = 120_000_000_000L to 240_000_000_000L,
            stringResources = mapOf(
                "gigabyteShort" to "GB",
                "rom_info_avail_no_unit" to "可用 %1\$s"
            )
        )
        assertEquals("可用 120 GB/256 GB", rom256.resolve().rom)

        val rom1T = createResolver(
            storageBytes = 500_000_000_000L to 980_000_000_000L,
            stringResources = mapOf(
                "gigabyteShort" to "GB",
                "rom_info_avail_no_unit" to "%1\$s"
            )
        )
        assertEquals("500 GB/1T", rom1T.resolve().rom)
    }

    @Test
    fun `software and systemUpdate parse version conf for PRC and ROW`() {
        val versionConf = listOf(
            "build_status,ST",
            "operating,1.5.08.111_260101"
        )
        val prc = createResolver(
            props = mapOf("ro.config.lgsi.region" to "PRC"),
            files = mapOf("/etc/version.conf" to versionConf),
            stringResources = mapOf(
                "version_st" to "稳定版",
                "version_num" to "当前版本"
            )
        )
        val prcInfo = prc.resolve()
        assertEquals("ZUXOS 1.5.08.111_260101 稳定版", prcInfo.software)
        assertEquals("当前版本 1.5.08.111_260101", prcInfo.systemUpdate)

        val rowDev = createResolver(
            props = mapOf("ro.config.lgsi.region" to "ROW"),
            files = mapOf("/etc/version.conf" to listOf("status,DEV", "operating,17.0.10.020")),
            stringResources = mapOf(
                "version_dev" to "DEV",
                "version_num" to "Version"
            ),
            androidVersion = "17"
        )
        val rowInfo = rowDev.resolve()
        assertEquals("Lenovo ZUI 17.0.10.020 DEV", rowInfo.software)
        assertEquals("Version 17.0.10.020", rowInfo.systemUpdate)
        assertEquals("17", rowInfo.androidVersion)
    }

    @Test
    fun `missing version conf leaves software empty for UI fallback`() {
        val resolver = createResolver(files = emptyMap())
        val info = resolver.resolve()
        assertEquals("", info.software)
        assertEquals("", info.systemUpdate)
    }

    @Test
    fun `availableRomSpace preserves reflected value and normalizes blank to null`() {
        val withValue = createResolver(resolveAvailableRomSpace = { "120 GB" })
        assertEquals("120 GB", withValue.resolve().availableRomSpace)

        val withEmpty = createResolver(resolveAvailableRomSpace = { "" })
        assertNull(withEmpty.resolve().availableRomSpace)

        val withNull = createResolver(resolveAvailableRomSpace = { null })
        assertNull(withNull.resolve().availableRomSpace)
        assertNull(withNull.resolve().availableRomSpaceI18n)
    }

    @Test
    fun `availableRomSpaceI18n, ramSnapshot, and ramExpansionSummaryTemplate are resolved`() {
        val resolver = createResolver(
            props = mapOf(
                "persist.sys.zram_wb_list" to "4_6_8",
                "persist.sys.zram_wb_enabled" to "true",
                "persist.sys.zram_wb_size" to "8G"
            ),
            stringResources = mapOf(
                "gigabyteShort" to "GB",
                "rom_info_avail_no_unit" to "可用 %1\$s",
                "memory_expansion_ram_summary" to "%1\$s + %2\$s 内存扩展"
            ),
            resolveAvailableRomSpace = { "120 GB" },
            resolveRamMetrics = {
                AboutDeviceRamFormatter.MemoryMetrics(
                    available = "5.0 GB",
                    used = "10.2 GB",
                    total = "15.2 GB"
                )
            }
        )

        val info = resolver.resolve()
        assertEquals("120 GB", info.availableRomSpace)
        assertEquals("可用 120 GB", info.availableRomSpaceI18n)
        assertEquals("5.0 GB", info.ramSnapshot.available)
        assertEquals("10.2 GB", info.ramSnapshot.used)
        assertEquals("15.2 GB", info.ramSnapshot.total)
        assertEquals(true, info.ramSnapshot.expansion?.active)
        assertEquals("8 GB", info.ramSnapshot.expansion?.formattedValue)
        assertEquals("%1\$s + %2\$s 内存扩展", info.ramExpansionSummaryTemplate)
    }
}
