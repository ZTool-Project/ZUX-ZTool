package com.qimian233.ztool.data.settings

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import com.qimian233.ztool.data.keys.ScopeKeys
import java.lang.reflect.Method
import java.util.Locale
import kotlin.math.max

/**
 * Formats About Device RAM templates with live memory metrics and ZUI memory expansion info.
 *
 * Supports `${available}`, `${used}`, `${total}`, `${expansion}`, and `memory_expansion_ram_summary`.
 */
// See docs/research/about_device_ram_reflection.md
@SuppressLint("PrivateApi")
object AboutDeviceRamFormatter {

    const val PLACEHOLDER_AVAILABLE_RAM = $$"${available}"
    const val PLACEHOLDER_USED_RAM = $$"${used}"
    const val PLACEHOLDER_TOTAL_RAM = $$"${total}"
    const val PLACEHOLDER_EXPANSION_RAM = $$"${expansion}"

    const val PROP_MEMORY_EXPANSION_LIST = "persist.sys.zram_wb_list"
    const val PROP_MEMORY_EXPANSION_ENABLED = "persist.sys.zram_wb_enabled"
    const val PROP_MEMORY_EXPANSION_SIZE = "persist.sys.zram_wb_size"

    const val RES_GIGABYTE_SHORT = "gigabyteShort"
    const val RES_MEMORY_EXPANSION_RAM_SUMMARY = "memory_expansion_ram_summary"

    private const val GIB_BYTES_DOUBLE = 1073741824.0
    private const val SYSTEM_PROPERTIES_CLASS = "android.os.SystemProperties"

    @Volatile
    private var systemPropertiesGetMethod: Method? = null

    /** Live available, used, and exact total RAM strings formatted as `%.1f GB`. */
    data class MemoryMetrics(
        val available: String,
        val used: String,
        val total: String
    )

    /** System memory expansion state and unit-formatted size (e.g. `8 GB`). */
    data class RamExpansionInfo(
        val active: Boolean,
        val formattedValue: String
    )

    /** Pre-resolved RAM metrics and system expansion values for UI preview formatting. */
    data class RamSnapshot(
        val available: String? = null,
        val used: String? = null,
        val total: String? = null,
        val expansion: RamExpansionInfo? = null
    )

    /** Returns true if [template] contains any supported RAM or expansion placeholder. */
    fun containsAnyPlaceholder(template: String): Boolean {
        return template.contains(PLACEHOLDER_AVAILABLE_RAM) ||
            template.contains(PLACEHOLDER_USED_RAM) ||
            template.contains(PLACEHOLDER_TOTAL_RAM) ||
            template.contains(PLACEHOLDER_EXPANSION_RAM)
    }

    /** Formats [bytes] to GiB using the exact 1073741824.0 divisor used by RecentTaskMemoryViewHook. */
    fun formatBytesToGb(bytes: Long): String {
        return String.format(Locale.US, "%.1f GB", max(0L, bytes) / GIB_BYTES_DOUBLE)
    }

    /** Reads live available, used, and exact total RAM via `ActivityManager.getMemoryInfo`. */
    fun readMemoryMetrics(context: Context): MemoryMetrics? {
        return runCatching {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            val totalBytes = max(0L, memoryInfo.totalMem)
            val availBytes = max(0L, memoryInfo.availMem)
            val usedBytes = max(0L, totalBytes - availBytes)
            MemoryMetrics(
                available = formatBytesToGb(availBytes),
                used = formatBytesToGb(usedBytes),
                total = formatBytesToGb(totalBytes)
            )
        }.getOrNull()
    }

    internal fun normalizeExpansionNumber(raw: String): String {
        val stripped = raw.trim()
            .replace("GB", "", ignoreCase = true)
            .replace("G", "", ignoreCase = true)
            .trim()
        return stripped.ifEmpty { "0" }
    }

    /** Resolves system memory expansion status and formatted value from system properties. */
    fun readSystemExpansion(
        gbShort: String = "GB",
        getProp: (String, String) -> String
    ): RamExpansionInfo {
        val list = getProp(PROP_MEMORY_EXPANSION_LIST, "")
        val enabled = getProp(PROP_MEMORY_EXPANSION_ENABLED, "false") == "true"
        val rawSize = getProp(PROP_MEMORY_EXPANSION_SIZE, "0")
        val numeric = normalizeExpansionNumber(rawSize)
        val isZero = numeric == "0" || (numeric.toDoubleOrNull()?.let { it <= 0.0 } ?: false)
        val active = list.isNotEmpty() && enabled && !isZero
        val effectiveNumeric = if (active) numeric else "0"
        val unit = gbShort.ifBlank { "GB" }
        return RamExpansionInfo(active = active, formattedValue = "$effectiveNumeric $unit")
    }

    /** Formats [baseRam] and [expansionRam] via [summaryTemplate], falling back to `base + expansion`. */
    fun formatExpansionSummary(
        summaryTemplate: String?,
        baseRam: String,
        expansionRam: String
    ): String {
        if (summaryTemplate.isNullOrBlank()) {
            return "$baseRam + $expansionRam"
        }
        return runCatching {
            String.format(Locale.getDefault(), summaryTemplate, baseRam, expansionRam)
        }.getOrElse {
            "$baseRam + $expansionRam"
        }
    }

    /** Formats [template] eagerly against a pre-resolved [snapshot] and [expansionSummaryTemplate]. */
    fun format(
        template: String,
        expansionI18nEnabled: Boolean,
        expansionAutoEnabled: Boolean,
        customExpansion: String,
        snapshot: RamSnapshot,
        expansionSummaryTemplate: String?
    ): String {
        val metrics = if (
            snapshot.available != null ||
            snapshot.used != null ||
            snapshot.total != null
        ) {
            MemoryMetrics(
                available = snapshot.available.orEmpty(),
                used = snapshot.used.orEmpty(),
                total = snapshot.total.orEmpty()
            )
        } else {
            null
        }
        return formatLazy(
            template = template,
            expansionI18nEnabled = expansionI18nEnabled,
            expansionAutoEnabled = expansionAutoEnabled,
            customExpansion = customExpansion,
            resolveMemoryMetrics = { metrics },
            resolveExpansion = { snapshot.expansion },
            formatExpansionSummary = { baseRam, expansionRam ->
                formatExpansionSummary(expansionSummaryTemplate, baseRam, expansionRam)
            }
        )
    }

    /** Lazily resolves RAM metrics and expansion state only when needed by [template] or i18n mode. */
    fun formatLazy(
        template: String,
        expansionI18nEnabled: Boolean,
        expansionAutoEnabled: Boolean,
        customExpansion: String,
        resolveMemoryMetrics: () -> MemoryMetrics?,
        resolveExpansion: () -> RamExpansionInfo?,
        formatExpansionSummary: (baseRam: String, expansionRam: String) -> String
    ): String {
        if (template.isBlank()) {
            return template
        }
        val needsAvailable = template.contains(PLACEHOLDER_AVAILABLE_RAM)
        val needsUsed = template.contains(PLACEHOLDER_USED_RAM)
        val needsTotal = template.contains(PLACEHOLDER_TOTAL_RAM)
        val needsExpansionVar = template.contains(PLACEHOLDER_EXPANSION_RAM)
        val needsExpansion = needsExpansionVar || (expansionI18nEnabled && expansionAutoEnabled)

        val metrics = if (needsAvailable || needsUsed || needsTotal) resolveMemoryMetrics() else null
        val expansion = if (needsExpansion) resolveExpansion() else null

        var resolvedBase = template
        if (metrics != null) {
            if (needsAvailable && metrics.available.isNotEmpty()) {
                resolvedBase = resolvedBase.replace(PLACEHOLDER_AVAILABLE_RAM, metrics.available)
            }
            if (needsUsed && metrics.used.isNotEmpty()) {
                resolvedBase = resolvedBase.replace(PLACEHOLDER_USED_RAM, metrics.used)
            }
            if (needsTotal && metrics.total.isNotEmpty()) {
                resolvedBase = resolvedBase.replace(PLACEHOLDER_TOTAL_RAM, metrics.total)
            }
        }
        if (needsExpansionVar && expansion != null && expansion.formattedValue.isNotEmpty()) {
            resolvedBase = resolvedBase.replace(PLACEHOLDER_EXPANSION_RAM, expansion.formattedValue)
        }

        if (!expansionI18nEnabled) {
            return resolvedBase
        }
        if (expansionAutoEnabled) {
            if (expansion == null || !expansion.active || expansion.formattedValue.isBlank()) {
                return resolvedBase
            }
            return formatExpansionSummary(resolvedBase, expansion.formattedValue)
        }
        val trimmedCustom = customExpansion.trim()
        if (trimmedCustom.isEmpty()) {
            return resolvedBase
        }
        return formatExpansionSummary(resolvedBase, trimmedCustom)
    }

    /** Reads a system property via `android.os.SystemProperties.get` without app-side hidden-API helpers. */
    fun getSystemPropertyViaReflection(key: String, defaultValue: String = ""): String {
        val method = getOrResolveSystemPropertiesGet() ?: return defaultValue
        return runCatching {
            method.invoke(null, key, defaultValue) as? String ?: defaultValue
        }.getOrDefault(defaultValue)
    }

    /** Resolves `gigabyteShort` from Settings resources on [context], falling back to `"GB"`. */
    fun resolveGigabyteShort(context: Context): String {
        val resId = runCatching {
            context.resources.getIdentifier(
                RES_GIGABYTE_SHORT,
                "string",
                ScopeKeys.SETTINGS.packageName
            )
        }.getOrDefault(0)
        if (resId == 0) {
            return "GB"
        }
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "GB"
    }

    /** Formats [baseRam] and [expansionRam] via Settings' `memory_expansion_ram_summary` resource. */
    fun formatExpansionSummaryWithContext(
        context: Context,
        baseRam: String,
        expansionRam: String
    ): String {
        val resId = runCatching {
            context.resources.getIdentifier(
                RES_MEMORY_EXPANSION_RAM_SUMMARY,
                "string",
                ScopeKeys.SETTINGS.packageName
            )
        }.getOrDefault(0)
        if (resId == 0) {
            return "$baseRam + $expansionRam"
        }
        return runCatching { context.getString(resId, baseRam, expansionRam) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "$baseRam + $expansionRam"
    }

    private fun getOrResolveSystemPropertiesGet(): Method? {
        val cached = systemPropertiesGetMethod
        if (cached != null) {
            return cached
        }
        synchronized(this) {
            val existing = systemPropertiesGetMethod
            if (existing != null) {
                return existing
            }
            return runCatching {
                val clazz = Class.forName(SYSTEM_PROPERTIES_CLASS)
                clazz.getMethod("get", String::class.java, String::class.java).apply {
                    isAccessible = true
                    systemPropertiesGetMethod = this
                }
            }.getOrNull()
        }
    }
}
