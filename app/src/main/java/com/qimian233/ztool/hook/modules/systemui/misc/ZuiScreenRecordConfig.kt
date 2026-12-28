package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.content.res.Resources
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.provider.Settings
import android.view.Display
import com.qimian233.ztool.hook.base.ModuleResources
import kotlin.math.max
import kotlin.math.min

/**
 * Resolves cross-process string resources for ZUXOS screen recording enhancement.
 */
internal object ZuiScreenRecordStrings {

    const val STRING_ULTRA_LABEL = "ztool_screen_record_ultra_label"
    const val STRING_FPS_TITLE = "ztool_screen_record_fps_title"
    const val STRING_BITRATE_TITLE = "ztool_screen_record_bitrate_title"
    const val STRING_DEFAULT_LABEL = "ztool_screen_record_default_label"
    const val STRING_RECORDING_BUSY_MESSAGE = "ztool_screen_record_recording_busy_message"

    const val FALLBACK_ULTRA_LABEL = "屏幕分辨率"
    const val FALLBACK_FPS_TITLE = "帧率"
    const val FALLBACK_BITRATE_TITLE = "码率"
    const val FALLBACK_DEFAULT_LABEL = "默认"
    const val FALLBACK_RECORDING_BUSY_MESSAGE = "正在录屏，无法修改设置"

    fun get(context: Context, resourceName: String, fallback: String): String =
        ModuleResources.getString(context, resourceName, fallback)
}

internal data class TierResolutions(
    val ultra: Pair<Int, Int>,
    val high: Pair<Int, Int>,
    val medium: Pair<Int, Int>,
    val low: Pair<Int, Int>,
)

/**
 * Shared Settings.System persistence, resolution calculation, and codec helpers.
 */
@SuppressLint("DiscouragedApi", "PrivateApi")
internal object ZuiScreenRecordConfig {

    const val HOST_PACKAGE = "com.android.systemui"

    const val KEY_ULTRA_RES = "ztool_sr_ultra_res"
    const val KEY_FPS = "ztool_sr_fps"
    const val KEY_BITRATE_MBPS = "ztool_sr_bitrate"

    const val KEY_VIDEO_SIZE_TIPS = "video_size_tips"
    const val KEY_SCREEN_RECORDER_RESOLUTION = "SCREEN_RECORDER_RESOLUTION"
    const val KEY_RECORD_STATE = "screenrecordstate"
    const val KEY_IS_PC_PAD = "screenrecord_ispc_ispad"
    const val KEY_DISABLE_SCREENRECORD_CSDK = "zui_disable_screenrecord_csdk"

    const val ULTRA_NOTIFY_VALUE = 4
    private const val FAST_MAX_LONG_EDGE = 2560
    private const val LIMIT_TRIGGER_EDGE = 1920
    private const val DEFAULT_LIMIT_WIDTH = 1920
    private const val FPS_120 = 120
    private const val REFRESH_120_THRESHOLD = 119f
    private const val DISPLAY_TYPE_INTERNAL = 1
    private const val DISPLAY_TYPE_EXTERNAL = 2

    val BASE_FPS_OPTIONS = intArrayOf(0, 15, 24, 30, 48, 60, 90)
    val BITRATE_MBPS_OPTIONS = intArrayOf(0, 1, 4, 6, 8, 16, 24, 32, 50)

    fun isUltraResolutionEnabled(context: Context): Boolean =
        readSystemInt(context, KEY_ULTRA_RES, 0) == 1

    fun setUltraResolutionEnabled(context: Context, enabled: Boolean) {
        writeSystemInt(context, KEY_ULTRA_RES, if (enabled) 1 else 0)
    }

    fun getTargetFps(context: Context): Int =
        readSystemInt(context, KEY_FPS, 0).coerceAtLeast(0)

    fun setTargetFps(context: Context, fps: Int) {
        writeSystemInt(context, KEY_FPS, fps.coerceAtLeast(0))
    }

    fun getTargetBitrateMbps(context: Context): Int =
        readSystemInt(context, KEY_BITRATE_MBPS, 0).coerceAtLeast(0)

    fun setTargetBitrateMbps(context: Context, mbps: Int) {
        writeSystemInt(context, KEY_BITRATE_MBPS, mbps.coerceAtLeast(0))
    }

    fun getVideoSizeTips(context: Context): Int =
        readSystemInt(context, KEY_VIDEO_SIZE_TIPS, 2)

    fun isRecording(context: Context): Boolean =
        readSystemInt(context, KEY_RECORD_STATE, -1) == 1

    fun isScreenRecordDisabledByCsdk(context: Context): Boolean =
        readSystemInt(context, KEY_DISABLE_SCREENRECORD_CSDK, 0) == 1

    fun notifyResolutionChanged(context: Context, value: Int) {
        writeSystemInt(context, KEY_SCREEN_RECORDER_RESOLUTION, value)
    }

    fun getFpsOptions(context: Context): IntArray {
        val current = getTargetFps(context)
        return if (current == FPS_120 || is120FpsSupported(context)) {
            BASE_FPS_OPTIONS + FPS_120
        } else {
            BASE_FPS_OPTIONS
        }
    }

    private fun is120FpsSupported(context: Context): Boolean {
        val display = resolveTargetDisplay(context)
        val displaySupports120 = runCatching {
            display?.supportedModes?.any { it.refreshRate >= REFRESH_120_THRESHOLD } == true
        }.getOrDefault(false)
        if (displaySupports120) return true

        val caps = resolvePrimaryVideoCapabilities(context) ?: return false
        return runCatching {
            caps.supportedFrameRates.upper >= FPS_120
        }.getOrDefault(false)
    }

    fun resolveTargetDisplay(context: Context): Display? {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return null
        if (readSystemInt(context, KEY_IS_PC_PAD, 0) == 1) {
            val external = dm.displays.firstOrNull { display ->
                if (display.displayId == Display.DEFAULT_DISPLAY) return@firstOrNull false
                val displayType = runCatching {
                    Display::class.java.getMethod("getType").invoke(display) as? Int
                }.getOrNull()
                displayType == DISPLAY_TYPE_INTERNAL || displayType == DISPLAY_TYPE_EXTERNAL
            }
            if (external != null) return external
        }
        return dm.getDisplay(Display.DEFAULT_DISPLAY)
    }

    @Suppress("DEPRECATION")
    fun getRealDisplaySize(context: Context): Pair<Int, Int> {
        val display = resolveTargetDisplay(context)
        if (display != null) {
            val point = Point()
            display.getRealSize(point)
            if (point.x > 0 && point.y > 0) {
                return point.x to point.y
            }
        }
        val metrics = context.resources.displayMetrics
        return metrics.widthPixels.coerceAtLeast(2) to metrics.heightPixels.coerceAtLeast(2)
    }

    fun resolvePrimaryVideoCapabilities(context: Context): MediaCodecInfo.VideoCapabilities? {
        val hevcEnabled = readHostBoolean(context, "screen_record_hevc_enable", false)
        val mime = if (hevcEnabled) "video/hevc" else "video/avc"
        return findVideoCapabilities(mime) ?: if (hevcEnabled) findVideoCapabilities("video/avc") else null
    }

    private fun findVideoCapabilities(mime: String): MediaCodecInfo.VideoCapabilities? {
        val infos = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }.getOrNull()
            ?: return null
        var fallback: MediaCodecInfo.VideoCapabilities? = null
        for (info in infos) {
            if (!info.isEncoder) continue
            if (!info.supportedTypes.any { it.equals(mime, ignoreCase = true) }) continue
            val caps = runCatching { info.getCapabilitiesForType(mime)?.videoCapabilities }.getOrNull()
                ?: continue
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !info.isSoftwareOnly) {
                return caps
            }
            if (fallback == null) {
                fallback = caps
            }
        }
        return fallback
    }

    fun alignAndClampSize(
        width: Int,
        height: Int,
        caps: MediaCodecInfo.VideoCapabilities?,
    ): Pair<Int, Int> {
        var w = width.coerceAtLeast(2)
        var h = height.coerceAtLeast(2)
        if (caps != null) {
            val maxW = caps.supportedWidths.upper
            val maxH = caps.supportedHeights.upper
            val scale = min(
                1.0,
                min(maxW.toDouble() / w.toDouble(), maxH.toDouble() / h.toDouble())
            )
            if (scale > 0.0 && scale < 1.0) {
                w = (w * scale).toInt()
                h = (h * scale).toInt()
            }
            val wAlign = caps.widthAlignment.coerceAtLeast(2)
            val hAlign = caps.heightAlignment.coerceAtLeast(2)
            w -= w % wAlign
            h -= h % hAlign
            w = w.coerceAtLeast(wAlign)
            h = h.coerceAtLeast(hAlign)
        } else {
            w = (w and 1.inv()).coerceAtLeast(2)
            h = (h and 1.inv()).coerceAtLeast(2)
        }
        return w to h
    }

    fun computeTierResolutions(context: Context): TierResolutions {
        val (rawW, rawH) = getRealDisplaySize(context)
        val longEdge = max(rawW, rawH)
        val shortEdge = min(rawW, rawH)
        val caps = resolvePrimaryVideoCapabilities(context)
        val isFast = readHostBoolean(context, "screen_record_fast", true)
        val isLimitModel = isLimitCaptureScreenSize(context)
        val limitWidth = readHostInteger(context, "screen_record_config_limit_width", DEFAULT_LIMIT_WIDTH)

        val ultra = alignAndClampSize(longEdge, shortEdge, caps)
        val high = applyStockCapsAndAlign(longEdge, shortEdge, isFast, isLimitModel, limitWidth, caps)
        val low = applyStockCapsAndAlign(
            (longEdge / 2).coerceAtLeast(2),
            (shortEdge / 2).coerceAtLeast(2),
            isFast,
            isLimitModel,
            limitWidth,
            caps
        )
        return TierResolutions(ultra = ultra, high = high, medium = high, low = low)
    }

    private fun applyStockCapsAndAlign(
        longEdge: Int,
        shortEdge: Int,
        isFast: Boolean,
        isLimitModel: Boolean,
        limitWidth: Int,
        caps: MediaCodecInfo.VideoCapabilities?,
    ): Pair<Int, Int> {
        var w = longEdge
        var h = shortEdge
        if (isFast && max(w, h) >= FAST_MAX_LONG_EDGE) {
            h = ((h / (w + 1.0E-6f)) * FAST_MAX_LONG_EDGE).toInt()
            w = FAST_MAX_LONG_EDGE
        }
        if (isLimitModel && max(w, h) >= LIMIT_TRIGGER_EDGE) {
            h = ((h / (w + 1.0E-6f)) * limitWidth).toInt()
            w = limitWidth
        }
        return alignAndClampSize(w, h, caps)
    }

    fun computeNativeEncodeSize(
        context: Context,
        caps: MediaCodecInfo.VideoCapabilities?,
        origWidth: Int,
        origHeight: Int,
    ): Pair<Int, Int> {
        val (realW, realH) = getRealDisplaySize(context)
        val longEdge = max(realW, realH)
        val shortEdge = min(realW, realH)
        val wantLandscape = origWidth >= origHeight
        val targetW = if (wantLandscape) longEdge else shortEdge
        val targetH = if (wantLandscape) shortEdge else longEdge
        val (alignedW, alignedH) = alignAndClampSize(targetW, targetH, caps)
        if (caps != null && !runCatching { caps.isSizeSupported(alignedW, alignedH) }.getOrDefault(true)) {
            return origWidth to origHeight
        }
        return alignedW to alignedH
    }

    fun formatResolution(w: Int, h: Int): String = "${w}×${h}"

    fun formatFps(context: Context, fps: Int): String =
        if (fps <= 0) {
            ZuiScreenRecordStrings.get(
                context,
                ZuiScreenRecordStrings.STRING_DEFAULT_LABEL,
                ZuiScreenRecordStrings.FALLBACK_DEFAULT_LABEL
            )
        } else {
            "$fps FPS"
        }

    fun formatBitrate(context: Context, mbps: Int): String =
        if (mbps <= 0) {
            ZuiScreenRecordStrings.get(
                context,
                ZuiScreenRecordStrings.STRING_DEFAULT_LABEL,
                ZuiScreenRecordStrings.FALLBACK_DEFAULT_LABEL
            )
        } else {
            "$mbps Mbps"
        }

    fun readHostDimenPx(context: Context, resName: String, fallback: Int = -1): Int {
        val res = context.resources
        val id = res.getIdentifier(resName, "dimen", HOST_PACKAGE)
        return if (id != 0) runCatching { res.getDimensionPixelSize(id) }.getOrDefault(fallback) else fallback
    }

    fun readHostColor(context: Context, resName: String, fallback: Int): Int {
        val res = context.resources
        val id = res.getIdentifier(resName, "color", HOST_PACKAGE)
        return if (id != 0) runCatching { res.getColor(id, context.theme) }.getOrDefault(fallback) else fallback
    }

    fun readHostString(context: Context, resName: String, fallback: String): String {
        val res = context.resources
        val id = res.getIdentifier(resName, "string", HOST_PACKAGE)
        return if (id != 0) runCatching { res.getString(id) }.getOrDefault(fallback) else fallback
    }

    fun readHostBoolean(context: Context, resName: String, fallback: Boolean): Boolean {
        val res = context.resources
        val id = res.getIdentifier(resName, "bool", HOST_PACKAGE)
        return if (id != 0) runCatching { res.getBoolean(id) }.getOrDefault(fallback) else fallback
    }

    fun readHostInteger(context: Context, resName: String, fallback: Int): Int {
        val res = context.resources
        val id = res.getIdentifier(resName, "integer", HOST_PACKAGE)
        return if (id != 0) runCatching { res.getInteger(id) }.getOrDefault(fallback) else fallback
    }

    private fun isLimitCaptureScreenSize(context: Context): Boolean {
        val model = runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            cls.getMethod("get", String::class.java, String::class.java)
                .invoke(null, "ro.product.model", "null") as? String
        }.getOrNull() ?: Build.MODEL ?: return false
        val res: Resources = context.resources
        val id = res.getIdentifier("screen_record_limit_size", "array", HOST_PACKAGE)
        if (id == 0) return false
        val items = runCatching { res.getStringArray(id) }.getOrNull() ?: return false
        return items.any { it.isNotEmpty() && model.contains(it) }
    }

    fun getCurrentUserId(): Int = runCatching {
        ActivityManager::class.java.getMethod("getCurrentUser").invoke(null) as? Int
    }.getOrNull() ?: 0

    fun readSystemInt(context: Context, key: String, default: Int): Int {
        val resolver = context.contentResolver
        return runCatching {
            val method = Settings.System::class.java.getMethod(
                "getIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(null, resolver, key, default, getCurrentUserId()) as Int
        }.getOrElse {
            runCatching { Settings.System.getInt(resolver, key, default) }.getOrDefault(default)
        }
    }

    fun writeSystemInt(context: Context, key: String, value: Int) {
        val resolver = context.contentResolver
        val ok = runCatching {
            val method = Settings.System::class.java.getMethod(
                "putIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            method.invoke(null, resolver, key, value, getCurrentUserId())
        }.isSuccess
        if (!ok) {
            try { Settings.System.putInt(resolver, key, value) } catch (_: Throwable) {}
        }
    }
}
