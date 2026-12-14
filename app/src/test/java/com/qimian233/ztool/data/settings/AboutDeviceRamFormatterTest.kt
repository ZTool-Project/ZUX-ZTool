package com.qimian233.ztool.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutDeviceRamFormatterTest {

    @Test
    fun `formatBytesToGb matches RecentTaskMemoryViewHook GiB formatting`() {
        val oneGiB = 1073741824L
        assertEquals("1.0 GB", AboutDeviceRamFormatter.formatBytesToGb(oneGiB))
        assertEquals("11.3 GB", AboutDeviceRamFormatter.formatBytesToGb((11.26 * oneGiB).toLong()))
        assertEquals("0.0 GB", AboutDeviceRamFormatter.formatBytesToGb(-100L))
    }

    @Test
    fun `readSystemExpansion handles active, disabled, empty list, zero, and custom unit`() {
        val active = AboutDeviceRamFormatter.readSystemExpansion("GB") { key, default ->
            when (key) {
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_LIST -> "4_6_8"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_ENABLED -> "true"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_SIZE -> "8G"
                else -> default
            }
        }
        assertTrue(active.active)
        assertEquals("8 GB", active.formattedValue)

        val rawGbSuffix = AboutDeviceRamFormatter.readSystemExpansion("Go") { key, default ->
            when (key) {
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_LIST -> "4_8"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_ENABLED -> "true"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_SIZE -> "4GB"
                else -> default
            }
        }
        assertTrue(rawGbSuffix.active)
        assertEquals("4 Go", rawGbSuffix.formattedValue)

        val disabled = AboutDeviceRamFormatter.readSystemExpansion("GB") { key, default ->
            when (key) {
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_LIST -> "4_6_8"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_ENABLED -> "false"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_SIZE -> "8G"
                else -> default
            }
        }
        assertFalse(disabled.active)
        assertEquals("0 GB", disabled.formattedValue)

        val emptyList = AboutDeviceRamFormatter.readSystemExpansion("GB") { key, default ->
            when (key) {
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_LIST -> ""
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_ENABLED -> "true"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_SIZE -> "8G"
                else -> default
            }
        }
        assertFalse(emptyList.active)
        assertEquals("0 GB", emptyList.formattedValue)

        val zeroSize = AboutDeviceRamFormatter.readSystemExpansion("GB") { key, default ->
            when (key) {
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_LIST -> "4_6_8"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_ENABLED -> "true"
                AboutDeviceRamFormatter.PROP_MEMORY_EXPANSION_SIZE -> "0G"
                else -> default
            }
        }
        assertFalse(zeroSize.active)
        assertEquals("0 GB", zeroSize.formattedValue)
    }

    @Test
    fun `format replaces live memory and expansion placeholders in free-form mode`() {
        val snapshot = AboutDeviceRamFormatter.RamSnapshot(
            available = "5.4 GB",
            used = "9.8 GB",
            total = "15.2 GB",
            expansion = AboutDeviceRamFormatter.RamExpansionInfo(active = true, formattedValue = "8 GB")
        )
        assertEquals(
            "已用 9.8 GB / 可用 5.4 GB / 总计 15.2 GB + 8 GB",
            AboutDeviceRamFormatter.format(
                template = $$"已用 ${used} / 可用 ${available} / 总计 ${total} + ${expansion}",
                expansionI18nEnabled = false,
                expansionAutoEnabled = false,
                customExpansion = "ignored",
                snapshot = snapshot,
                expansionSummaryTemplate = "%1\$s + %2\$s 内存扩展"
            )
        )
    }

    @Test
    fun `i18n mode with auto-read formats active expansion and omits inactive expansion`() {
        val activeSnapshot = AboutDeviceRamFormatter.RamSnapshot(
            available = "6.0 GB",
            used = "10.0 GB",
            total = "16.0 GB",
            expansion = AboutDeviceRamFormatter.RamExpansionInfo(active = true, formattedValue = "8 GB")
        )
        assertEquals(
            "16.0 GB + 8 GB 内存扩展",
            AboutDeviceRamFormatter.format(
                template = $$"${total}",
                expansionI18nEnabled = true,
                expansionAutoEnabled = true,
                customExpansion = "99 GB",
                snapshot = activeSnapshot,
                expansionSummaryTemplate = "%1\$s + %2\$s 内存扩展"
            )
        )

        val inactiveSnapshot = AboutDeviceRamFormatter.RamSnapshot(
            available = "6.0 GB",
            used = "10.0 GB",
            total = "16.0 GB",
            expansion = AboutDeviceRamFormatter.RamExpansionInfo(active = false, formattedValue = "0 GB")
        )
        assertEquals(
            "16.0 GB",
            AboutDeviceRamFormatter.format(
                template = $$"${total}",
                expansionI18nEnabled = true,
                expansionAutoEnabled = true,
                customExpansion = "99 GB",
                snapshot = inactiveSnapshot,
                expansionSummaryTemplate = "%1\$s + %2\$s 内存扩展"
            )
        )
    }

    @Test
    fun `i18n mode with manual expansion formats via summary template or omits when blank`() {
        val snapshot = AboutDeviceRamFormatter.RamSnapshot(total = "15.2 GB")
        assertEquals(
            "15.2 GB + 64 GB Memory Extension",
            AboutDeviceRamFormatter.format(
                template = $$"${total}",
                expansionI18nEnabled = true,
                expansionAutoEnabled = false,
                customExpansion = "64 GB",
                snapshot = snapshot,
                expansionSummaryTemplate = "%1\$s + %2\$s Memory Extension"
            )
        )

        assertEquals(
            "15.2 GB",
            AboutDeviceRamFormatter.format(
                template = $$"${total}",
                expansionI18nEnabled = true,
                expansionAutoEnabled = false,
                customExpansion = "   ",
                snapshot = snapshot,
                expansionSummaryTemplate = "%1\$s + %2\$s Memory Extension"
            )
        )

        assertEquals(
            "15.2 GB + 16 GB",
            AboutDeviceRamFormatter.format(
                template = $$"${total}",
                expansionI18nEnabled = true,
                expansionAutoEnabled = false,
                customExpansion = "16 GB",
                snapshot = snapshot,
                expansionSummaryTemplate = null
            )
        )
    }

    @Test
    fun `blank template and lazy callback invocation rules are respected`() {
        var metricsCalls = 0
        var expansionCalls = 0
        assertEquals(
            "   ",
            AboutDeviceRamFormatter.formatLazy(
                template = "   ",
                expansionI18nEnabled = true,
                expansionAutoEnabled = true,
                customExpansion = "",
                resolveMemoryMetrics = {
                    metricsCalls++
                    null
                },
                resolveExpansion = {
                    expansionCalls++
                    null
                },
                formatExpansionSummary = { base, ext -> "$base + $ext" }
            )
        )
        assertEquals(0, metricsCalls)
        assertEquals(0, expansionCalls)

        val plainResult = AboutDeviceRamFormatter.formatLazy(
            template = "32 GB",
            expansionI18nEnabled = false,
            expansionAutoEnabled = false,
            customExpansion = "",
            resolveMemoryMetrics = {
                metricsCalls++
                null
            },
            resolveExpansion = {
                expansionCalls++
                null
            },
            formatExpansionSummary = { base, ext -> "$base + $ext" }
        )
        assertEquals("32 GB", plainResult)
        assertEquals(0, metricsCalls)
        assertEquals(0, expansionCalls)
    }
}
