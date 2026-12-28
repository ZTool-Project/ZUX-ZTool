package com.qimian233.ztool.data.systemui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Handler
import android.os.HandlerThread
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Descriptor of an available system or platform Quick Settings tile. */
data class HeadUpTileOption(
    val spec: String,
    val label: String,
    val isCustom: Boolean
)

/** Discovers installed system and platform Quick Settings tiles and defines IPC constants. */
object HeadUpTileCatalog {
    const val ACTION_QUERY_SYSTEM_TILES = "com.qimian233.ztool.action.QUERY_SYSTEM_QS_TILES"
    const val ACTION_QS_TILE = "android.service.quicksettings.action.QS_TILE"
    const val BIND_QS_TILE_PERMISSION = "android.permission.BIND_QUICK_SETTINGS_TILE"
    private const val QUERY_TIMEOUT_MS = 600L

    val EXCLUDED_PLATFORM_SPECS = setOf("internet")
    val EXCLUDED_CUSTOM_CLASS_NAMES = setOf(
        "com.motorola.readyfor.tile.FileUnionTile",
        "com.motorola.readyfor.tile.NearbyDisplaysTile"
    )
    const val AI_MEETING_TILE_CLASS = "com.lenovo.aimeeting.service.AIMeetingTileService"

    private val PLATFORM_LABEL_RES_NAMES = mapOf(
        "wifi" to listOf("quick_settings_wifi_label"),
        "bt" to listOf("quick_settings_bluetooth_label"),
        "cell" to listOf("mobile_data", "quick_settings_cellular_detail_title"),
        "dnd" to listOf("quick_settings_dnd_label"),
        "flashlight" to listOf("quick_settings_flashlight_label"),
        "rotation" to listOf("quick_settings_rotation_unlocked_label"),
        "mute" to listOf("widget_text_mute"),
        "vibrate" to listOf("widget_text_vibrate"),
        "airplane" to listOf("airplane_mode"),
        "location" to listOf("quick_settings_location_label"),
        "hotspot" to listOf("quick_settings_hotspot_label"),
        "dark" to listOf("quick_settings_ui_mode_night_label"),
        "autobright" to listOf("widget_text_autobrightness"),
        "night" to listOf("eye_protection_mode_title", "quick_settings_night_display_label"),
        "screenrecord" to listOf("widget_text_screen_record", "quick_settings_screen_record_label"),
        "androidscreenrecord" to listOf("quick_settings_screen_record_label"),
        "screenshot" to listOf("widget_text_screenshot"),
        "readingmode" to listOf("widget_text_readingmode"),
        "dolbyatmos" to listOf("doblyAtmos_title"),
        "deskmode" to listOf("widget_text_desk_mode"),
        "calculator" to listOf("widget_text_calculator"),
        "battery" to listOf("battery_detail_switch_title"),
        "cast" to listOf("quick_settings_cast_title_zui", "quick_settings_cast_title"),
        "nfc" to listOf("quick_settings_nfc_label"),
        "reduce_brightness" to listOf("ui_translation_accessibility_translated_text"),
        "color_correction" to listOf("quick_settings_color_correction_label"),
        "inversion" to listOf("quick_settings_inversion_label"),
        "saver" to listOf("battery_detail_switch_title"),
        "cameratoggle" to listOf("quick_settings_camera_label"),
        "mictoggle" to listOf("quick_settings_mic_label"),
        "font_scaling" to listOf("font_scaling_tile_title"),
        "qr_code_scanner" to listOf("qr_code_scanner_title"),
        "filestation" to listOf("widget_text_filestation"),
        "backsound" to listOf("widget_text_backsound"),
        "smartsound" to listOf("widget_text_smartsound"),
        "lightring" to listOf("widget_text_lightring"),
        "airgesture" to listOf("widget_text_airgesture"),
        "eyetracking" to listOf("widget_text_eyetracking"),
        "splitscreen" to listOf("widget_text_splitscreen"),
        "study" to listOf("widget_text_study"),
        "tjstudymode" to listOf("widget_text_study"),
        "lockscreen" to listOf("widget_text_lockscreen"),
        "reboot" to listOf("widget_text_reboot"),
        "poweroff" to listOf("widget_text_poweroff"),
        "camera" to listOf("widget_text_camera"),
        "qlevoice" to listOf("widget_text_levoice"),
        "controls" to listOf("quick_controls_title"),
        "work" to listOf("quick_settings_work_mode_label"),
        "workprofile" to listOf("quick_settings_work_mode_label"),
        "vpn" to listOf("quick_settings_vpn_label")
    )

    /** Extracts package names referenced inside `custom(pkg/cls)` entries of [stockCsv]. */
    fun parseStockCustomPackages(stockCsv: String): Set<String> {
        if (stockCsv.isBlank()) return emptySet()
        val packages = LinkedHashSet<String>()
        for (raw in stockCsv.split(',')) {
            val spec = raw.trim()
            if (!spec.startsWith("custom(") || !spec.endsWith(")")) continue
            val flattened = spec.substring(7, spec.length - 1)
            ComponentName.unflattenFromString(flattened)?.packageName?.let { packages.add(it) }
        }
        return packages
    }

    /**
     * Returns true if [appInfo] is a system image app, updated system app, or a preinstalled
     * platform app explicitly listed in SystemUI's stock tile catalog.
     */
    fun isSystemOrPlatformTilePackage(
        appInfo: ApplicationInfo,
        stockCustomPackages: Set<String>
    ): Boolean {
        val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        return (appInfo.flags and systemFlags) != 0 || appInfo.packageName in stockCustomPackages
    }

    fun loadAvailableSystemTiles(context: Context): List<HeadUpTileOption> {
        queryLiveSystemUiTiles(context)?.takeIf { it.isNotEmpty() }?.let { return it }
        return queryFallbackTiles(context)
    }

    fun resolveDisplayLabel(
        context: Context,
        spec: String,
        options: List<HeadUpTileOption>
    ): String {
        if (spec.isBlank()) {
            return context.getString(R.string.system_ui_control_center_head_up_tile_default_label)
        }
        options.firstOrNull { it.spec == spec }?.let { return it.label }
        return resolveStaticLabel(context, spec) ?: spec
    }

    fun serializeOptions(options: List<HeadUpTileOption>): String {
        val array = JSONArray()
        for (option in options) {
            array.put(
                JSONObject().apply {
                    put("spec", option.spec)
                    put("label", option.label)
                    put("isCustom", option.isCustom)
                }
            )
        }
        return array.toString()
    }

    fun parseOptions(json: String?): List<HeadUpTileOption>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val array = JSONArray(json)
            val result = ArrayList<HeadUpTileOption>(array.length())
            val seen = HashSet<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val spec = obj.optString("spec").trim()
                if (spec.isEmpty() || !seen.add(spec)) continue
                val label = obj.optString("label").ifBlank { spec }
                val isCustom = obj.optBoolean("isCustom", spec.startsWith("custom("))
                result.add(HeadUpTileOption(spec = spec, label = label, isCustom = isCustom))
            }
            result
        }.getOrNull()
    }

    private fun queryLiveSystemUiTiles(context: Context): List<HeadUpTileOption>? {
        val latch = CountDownLatch(1)
        var rawJson: String? = null
        val thread = HandlerThread("ZTool-QueryQsTiles").apply { start() }
        try {
            val handler = Handler(thread.looper)
            val intent = Intent(ACTION_QUERY_SYSTEM_TILES).setPackage(ScopeKeys.SYSTEM_UI.packageName)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    rawJson = getResultData()
                    latch.countDown()
                }
            }
            context.sendOrderedBroadcast(
                intent,
                null,
                receiver,
                handler,
                Activity.RESULT_OK,
                null,
                null
            )
            latch.await(QUERY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            return null
        } finally {
            thread.quitSafely()
        }
        return parseOptions(rawJson)
    }

    private fun queryFallbackTiles(context: Context): List<HeadUpTileOption> {
        val sysUiResources = runCatching {
            context.createPackageContext(
                ScopeKeys.SYSTEM_UI.packageName,
                Context.CONTEXT_IGNORE_SECURITY
            ).resources
        }.getOrNull()
        val stockCsv = sysUiResources?.let { res ->
            readSystemUiString(res, "quick_settings_tiles_stock")
        }.orEmpty()
        val stockCustomPackages = parseStockCustomPackages(stockCsv)

        val pm = context.packageManager
        val options = ArrayList<HeadUpTileOption>()
        val seenSpecs = HashSet<String>()

        for (raw in stockCsv.split(',')) {
            val spec = raw.trim()
            if (spec.isEmpty() || spec.startsWith("custom(") || spec in EXCLUDED_PLATFORM_SPECS) {
                continue
            }
            if (!seenSpecs.add(spec)) continue
            if (!isLikelyAvailableLocally(pm, spec)) continue
            val label = resolvePlatformLabel(sysUiResources, spec) ?: spec
            options.add(HeadUpTileOption(spec = spec, label = label, isCustom = false))
        }

        val resolveInfos = runCatching {
            pm.queryIntentServices(Intent(ACTION_QS_TILE), 0)
        }.getOrDefault(emptyList())
        for (info in resolveInfos) {
            val serviceInfo = info.serviceInfo ?: continue
            if (serviceInfo.permission != BIND_QS_TILE_PERMISSION) continue
            if (serviceInfo.name in EXCLUDED_CUSTOM_CLASS_NAMES) continue
            if (serviceInfo.icon == 0 && serviceInfo.applicationInfo.icon == 0) continue
            if (!isSystemOrPlatformTilePackage(serviceInfo.applicationInfo, stockCustomPackages)) {
                continue
            }
            val component = ComponentName(serviceInfo.packageName, serviceInfo.name)
            val spec = "custom(${component.flattenToShortString()})"
            if (!seenSpecs.add(spec)) continue
            val label = serviceInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                ?: serviceInfo.applicationInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                ?: serviceInfo.name
            options.add(HeadUpTileOption(spec = spec, label = label, isCustom = true))
        }

        return options
    }

    private fun isLikelyAvailableLocally(pm: PackageManager, spec: String): Boolean = when (spec) {
        "cell" -> pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        "nfc" -> pm.hasSystemFeature(PackageManager.FEATURE_NFC)
        "flashlight" -> pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        "calculator" -> isPackageInstalled(pm, "com.zui.calculator")
        "qlevoice" -> isPackageInstalled(pm, "com.lenovo.menu_assistant") ||
            isPackageInstalled(pm, "com.lenovo.menu_assistant.hd")
        else -> true
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean =
        runCatching {
            pm.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)

    private fun resolveStaticLabel(context: Context, spec: String): String? {
        if (spec.startsWith("custom(") && spec.endsWith(")")) {
            val component = ComponentName.unflattenFromString(spec.substring(7, spec.length - 1))
                ?: return null
            return runCatching {
                val pm = context.packageManager
                pm.getServiceInfo(component, 0).loadLabel(pm).toString()
            }.getOrNull()
        }
        val sysUiResources = runCatching {
            context.createPackageContext(
                ScopeKeys.SYSTEM_UI.packageName,
                Context.CONTEXT_IGNORE_SECURITY
            ).resources
        }.getOrNull()
        return resolvePlatformLabel(sysUiResources, spec)
    }

    internal fun resolvePlatformLabel(resources: Resources?, spec: String): String? {
        if (resources == null) return null
        val candidates = PLATFORM_LABEL_RES_NAMES[spec] ?: return null
        for (resName in candidates) {
            val value = readSystemUiString(resources, resName)
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun readSystemUiString(resources: Resources, name: String): String? {
        val id = resources.getIdentifier(name, "string", ScopeKeys.SYSTEM_UI.packageName)
        if (id == 0) return null
        return runCatching { resources.getString(id) }.getOrNull()
    }
}
