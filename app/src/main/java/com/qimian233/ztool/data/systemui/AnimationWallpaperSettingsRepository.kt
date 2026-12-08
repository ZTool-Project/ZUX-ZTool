package com.qimian233.ztool.data.systemui

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.utils.DirtyScopeStore
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ScopeRestartUiState

class AnimationWallpaperSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): AnimationWallpaperSettingsUiState {
        return AnimationWallpaperSettingsUiState(
            noChargeAnimation = prefsUtils.loadBooleanSetting(KEY_NO_CHARGE_ANIM, false),
            chargeAnimationFix = prefsUtils.loadBooleanSetting(KEY_CHARGE_ANIM_FIX, false),
            customChargeAnimation = prefsUtils.loadBooleanSetting(KEY_CUSTOM_CHARGE_ANIM, false),
            chargeAnimDurationEnabled = prefsUtils.loadBooleanSetting(KEY_CHARGE_ANIM_DURATION, false),
            chargeAnimDurationMs = prefsUtils.loadIntegerSetting(
                KEY_CHARGE_ANIM_DURATION_MS, DEFAULT_CHARGE_ANIM_DURATION_MS
            ),
            desktopLiveWallpaper = prefsUtils.loadBooleanSetting(KEY_DESKTOP_LIVE_WP, false),
            wallpaperScaleMode = prefsUtils.loadStringSetting(
                KEY_WP_SCALE_MODE, PreferenceKeys.DESKTOP_LIVE_WALLPAPER_SCALE_MODE.default
            ),
            shadeWallpaperZoomFollow = prefsUtils.loadBooleanSetting(KEY_SHADE_WALLPAPER_ZOOM_FOLLOW, false),
            shadeWallpaperZoomMode = WallpaperZoomModes.normalize(
                prefsUtils.loadStringSetting(
                    KEY_SHADE_WALLPAPER_ZOOM_MODE,
                    PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE.default
                )
            ),
            windowAnimCornerRadiusEnabled = prefsUtils.loadBooleanSetting(KEY_WINDOW_ANIM_CORNER_RADIUS, false),
            windowAnimCornerRadiusDp = prefsUtils.loadIntegerSetting(
                KEY_WINDOW_ANIM_CORNER_RADIUS_DP,
                PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP.default
            ).coerceIn(WINDOW_CORNER_RADIUS_MIN_DP, WINDOW_CORNER_RADIUS_MAX_DP),
        )
    }

    fun saveNoChargeAnimation(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_NO_CHARGE_ANIM, enabled)
    fun saveChargeAnimationFix(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_CHARGE_ANIM_FIX, enabled)
    fun saveCustomChargeAnimation(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_CUSTOM_CHARGE_ANIM, enabled)
    fun saveChargeAnimDurationEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_CHARGE_ANIM_DURATION, enabled)

    fun saveChargeAnimDurationMs(durationMs: Int) =
        prefsUtils.saveIntegerSetting(
            KEY_CHARGE_ANIM_DURATION_MS,
            durationMs.coerceIn(CHARGE_ANIM_DURATION_MIN_MS, CHARGE_ANIM_DURATION_MAX_MS)
        )
    fun saveDesktopLiveWallpaper(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_DESKTOP_LIVE_WP, enabled)
    fun saveWallpaperScaleMode(mode: String) = prefsUtils.saveStringSetting(KEY_WP_SCALE_MODE, mode)
    fun saveShadeWallpaperZoomFollow(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_SHADE_WALLPAPER_ZOOM_FOLLOW, enabled)
    fun saveShadeWallpaperZoomMode(mode: String) =
        prefsUtils.saveStringSetting(KEY_SHADE_WALLPAPER_ZOOM_MODE, WallpaperZoomModes.normalize(mode))

    fun saveWindowAnimCornerRadiusEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_WINDOW_ANIM_CORNER_RADIUS, enabled)

    fun saveWindowAnimCornerRadiusDp(radiusDp: Int) =
        prefsUtils.saveIntegerSetting(
            KEY_WINDOW_ANIM_CORNER_RADIUS_DP,
            radiusDp.coerceIn(WINDOW_CORNER_RADIUS_MIN_DP, WINDOW_CORNER_RADIUS_MAX_DP)
        )

    fun saveVideo(uri: Uri, fileName: String): Boolean {
        try {
            val targetPath = "$CUSTOM_VIDEO_DIR/$fileName"
            val shellExecutor = EnhancedShellExecutor.getInstance()
            shellExecutor.executeRootCommand("mkdir -p $CUSTOM_VIDEO_DIR", 5)

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false

            val process = Runtime.getRuntime()
                .exec(arrayOf("su", "-c", "cat > $targetPath && chmod 644 $targetPath"))
            process.outputStream.use { it.write(bytes) }
            val saved = process.waitFor() == 0
            if (saved) {
                DirtyScopeStore.markDirty(ScopeKeys.SYSTEM_UI)
            }
            return saved
        } catch (_: Exception) {
            return false
        }
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)

    companion object {
        private var CUSTOM_VIDEO_DIR = Environment.getExternalStorageDirectory().path + "/Download/ZTool"

        private val KEY_NO_CHARGE_ANIM = PreferenceKeys.NO_CHARGE_ANIMATION.name
        private val KEY_CHARGE_ANIM_FIX = PreferenceKeys.CHARGE_ANIMATION_FIX.name
        private val KEY_CUSTOM_CHARGE_ANIM = PreferenceKeys.CUSTOM_CHARGE_ANIMATION.name
        private val KEY_CHARGE_ANIM_DURATION = PreferenceKeys.CHARGE_ANIMATION_DURATION.name
        private val KEY_CHARGE_ANIM_DURATION_MS = PreferenceKeys.CHARGE_ANIMATION_DURATION_MS.name

        const val DEFAULT_CHARGE_ANIM_DURATION_MS = 3500
        const val CHARGE_ANIM_DURATION_MIN_MS = 1000
        const val CHARGE_ANIM_DURATION_MAX_MS = 15000
        private val KEY_DESKTOP_LIVE_WP = PreferenceKeys.DESKTOP_LIVE_WALLPAPER.name
        private val KEY_WP_SCALE_MODE = PreferenceKeys.DESKTOP_LIVE_WALLPAPER_SCALE_MODE.name
        private val KEY_SHADE_WALLPAPER_ZOOM_FOLLOW = PreferenceKeys.SHADE_WALLPAPER_ZOOM_FOLLOW.name
        private val KEY_SHADE_WALLPAPER_ZOOM_MODE = PreferenceKeys.SHADE_WALLPAPER_ZOOM_MODE.name
        private val KEY_WINDOW_ANIM_CORNER_RADIUS = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS.name
        private val KEY_WINDOW_ANIM_CORNER_RADIUS_DP = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP.name

        const val WINDOW_CORNER_RADIUS_MIN_DP = 1
        const val WINDOW_CORNER_RADIUS_MAX_DP = 48
    }
}

data class AnimationWallpaperSettingsUiState(
    val noChargeAnimation: Boolean = false,
    val chargeAnimationFix: Boolean = false,
    val customChargeAnimation: Boolean = false,
    val chargeAnimDurationEnabled: Boolean = false,
    val chargeAnimDurationMs: Int = 3500,
    val desktopLiveWallpaper: Boolean = false,
    val wallpaperScaleMode: String = "fit",
    val shadeWallpaperZoomFollow: Boolean = false,
    val shadeWallpaperZoomMode: String = WallpaperZoomModes.CONTINUOUS,
    val windowAnimCornerRadiusEnabled: Boolean = false,
    val windowAnimCornerRadiusDp: Int = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP.default,
    val restartState: ScopeRestartUiState = ScopeRestartUiState()
)
