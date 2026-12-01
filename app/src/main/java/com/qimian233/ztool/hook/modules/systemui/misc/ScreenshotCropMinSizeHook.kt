package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.graphics.RectF
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Lowers the minimum crop size bounds in SystemUI's screenshot editors to 1 px.
 */
// See docs/research/systemui_screenrecord_and_screenshot_android17.md
@SuppressLint("PrivateApi")
class ScreenshotCropMinSizeHook : AppHookModule() {

    companion object {
        // Keep >= 1 px so DrawClipWindow.mFrame stays non-empty and fitCenter/onHoming avoid 0/0.
        private const val MIN_CROP_SIZE_PX = 1.0f
        private const val MIN_AREA_CLIP_SIZE_PX = 1
        private const val ID_EDIT_MIN_CROP_SIZE = "screenshot_edit_min_crop_size"
        private const val ID_AREA_CLIP_MIN_CROP_SIZE = "screenshot_areaclip_min_crop_size"
    }

    override fun getModuleName(): String = PreferenceKeys.SCREENSHOT_REMOVE_MIN_CROP_SIZE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return

        val cl = param.defaultClassLoader

        // Primary: immediate post-screenshot editor (AreaScreenshotView / EditImageView)
        try {
            val anchorClass = cl.loadClass($$"com.android.systemui.screenshot.edit.DrawClip$Anchor")
            val cohesionMethod = findMethod(
                anchorClass,
                "cohesion",
                RectF::class.java,
                Float::class.javaPrimitiveType
            )
            hookWithId(cohesionMethod, ID_EDIT_MIN_CROP_SIZE) { chain ->
                val modifiedArgs = try {
                    val offset = chain.args.getOrNull(1) as? Float
                    if (offset != null && offset > MIN_CROP_SIZE_PX) {
                        val args = chain.args.toMutableList()
                        args[1] = MIN_CROP_SIZE_PX
                        logger.debug("Clamped DrawClip\$Anchor.cohesion offset from $offset to $MIN_CROP_SIZE_PX")
                        args.toTypedArray()
                    } else {
                        null
                    }
                } catch (t: Throwable) {
                    logger.error("ScreenshotCropMinSizeHook: DrawClip\$Anchor.cohesion hook failed", t)
                    null
                }
                if (modifiedArgs != null) {
                    try {
                        chain.proceed(modifiedArgs)
                    } catch (t: Throwable) {
                        logger.error("ScreenshotCropMinSizeHook: proceed with clamped args failed", t)
                        chain.proceed()
                    }
                } else {
                    chain.proceed()
                }
            }
            logger.info("ScreenshotCropMinSizeHook installed for DrawClip\$Anchor.cohesion")
        } catch (t: Throwable) {
            logger.error("ScreenshotCropMinSizeHook: hook DrawClip\$Anchor.cohesion failed", t)
        }

        // Secondary: pre-capture area screenshot (AreaClip / XIMGEditView)
        try {
            val ximgEditViewClass =
                cl.loadClass("com.android.systemui.screenshot.areaclip.XIMGEditView")
            val minSizeField = findField(ximgEditViewClass, "minSize")
            val reCalcMethod = findMethod(ximgEditViewClass, "reCalculationClipSize")
            hookWithId(reCalcMethod, ID_AREA_CLIP_MIN_CROP_SIZE) { chain ->
                try {
                    val self = chain.thisObject
                    if (self != null) {
                        val currentMinSize = minSizeField.getInt(self)
                        if (currentMinSize > MIN_AREA_CLIP_SIZE_PX) {
                            minSizeField.setInt(self, MIN_AREA_CLIP_SIZE_PX)
                            logger.debug("Clamped XIMGEditView.minSize from $currentMinSize to $MIN_AREA_CLIP_SIZE_PX")
                        }
                    }
                } catch (t: Throwable) {
                    logger.error("ScreenshotCropMinSizeHook: XIMGEditView.reCalculationClipSize hook failed", t)
                }
                chain.proceed()
            }
            logger.info("ScreenshotCropMinSizeHook installed for XIMGEditView.reCalculationClipSize")
        } catch (t: Throwable) {
            logger.warn("ScreenshotCropMinSizeHook: XIMGEditView hook skipped (${t.message})")
        }
    }
}
