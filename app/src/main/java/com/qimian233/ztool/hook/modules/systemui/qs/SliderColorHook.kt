package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.AttributeSet
import android.widget.SeekBar
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method

private const val TOGGLE_SLIDER_VIEW_CLASS = "com.android.systemui.settings.ToggleSliderView"

/** Overrides Control Center slider progress colors across legacy and LiquidGaussian paths. */
@SuppressLint("PrivateApi")
class SliderColorHook : AppHookModule(PreferenceKeys.SLIDER_COLOR, ScopeKeys.SYSTEM_UI) {

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        try {
            val toggleSliderViewClass = classLoader.loadClass(TOGGLE_SLIDER_VIEW_CLASS)
            val brightnessSliderField = findField(toggleSliderViewClass, "mBrightnessSlider")
            val mediaVolumeSliderField = findField(toggleSliderViewClass, "mMediaVolumeSlider")

            val liquidBgClasses = probeLiquidGaussianBackgroundClasses(classLoader)
            val roundedClipColorsField = liquidBgClasses?.roundedClipDrawableClass?.let {
                runCatching { findField(it, "mColors") }.getOrNull()
            }
            val seekBarProgressColorsField = if (liquidBgClasses != null) {
                runCatching { findField(toggleSliderViewClass, "SEEKBAR_PROGRESS_COLORS") }.getOrNull()
            } else {
                null
            }

            syncStaticProgressColors(seekBarProgressColorsField, readSliderColor())

            hookSetSeekProgressBg(
                toggleSliderViewClass = toggleSliderViewClass,
                roundedClipColorsField = roundedClipColorsField
            )
            hookSliderLifecycle(
                toggleSliderViewClass = toggleSliderViewClass,
                brightnessSliderField = brightnessSliderField,
                mediaVolumeSliderField = mediaVolumeSliderField,
                seekBarProgressColorsField = seekBarProgressColorsField,
                roundedClipColorsField = roundedClipColorsField
            )
            hookHighlightFallback(
                toggleSliderViewClass = toggleSliderViewClass,
                brightnessSliderField = brightnessSliderField,
                roundedClipColorsField = roundedClipColorsField
            )

            if (liquidBgClasses != null) {
                hookLiquidGaussianSliderColors(
                    toggleSliderViewClass = toggleSliderViewClass,
                    brightnessSliderField = brightnessSliderField,
                    mediaVolumeSliderField = mediaVolumeSliderField,
                    seekBarProgressColorsField = seekBarProgressColorsField,
                    roundedClipColorsField = roundedClipColorsField
                )
            }
        } catch (t: Throwable) {
            logger.error("Failed to install SliderColorHook", t)
        }
    }

    private fun hookSetSeekProgressBg(
        toggleSliderViewClass: Class<*>,
        roundedClipColorsField: Field?
    ) {
        val overloads = toggleSliderViewClass.declaredMethods.filter(::isSetSeekProgressBgMethod)
        if (overloads.isEmpty()) {
            logger.warn("ToggleSliderView.setSeekProgressBg not found; relying on lifecycle hooks")
            return
        }
        for (method in overloads) {
            hookWithId(method, "slider_color_set_seek_progress_bg_${method.parameterCount}") { chain ->
                val targetColor = readSliderColor()
                val seekBar = chain.args.getOrNull(0) as? SeekBar
                val forwardedArgs = rewriteSetSeekProgressBgArgs(chain.args, targetColor)
                val result = if (forwardedArgs != null) {
                    chain.proceed(forwardedArgs)
                } else {
                    chain.proceed()
                }
                applySliderColorToSeekBar(seekBar, targetColor, roundedClipColorsField)
                result
            }
        }
    }

    private fun hookSliderLifecycle(
        toggleSliderViewClass: Class<*>,
        brightnessSliderField: Field,
        mediaVolumeSliderField: Field,
        seekBarProgressColorsField: Field?,
        roundedClipColorsField: Field?
    ) {
        val ctor = toggleSliderViewClass.getDeclaredConstructor(
            Context::class.java,
            AttributeSet::class.java,
            Int::class.javaPrimitiveType
        )
        hookWithId(ctor, "slider_color_ctor") { chain ->
            val targetColor = readSliderColor()
            syncStaticProgressColors(seekBarProgressColorsField, targetColor)
            chain.proceed()
            val refreshedColor = readSliderColor()
            syncStaticProgressColors(seekBarProgressColorsField, refreshedColor)
            applyToToggleSliderView(
                sliderView = chain.thisObject,
                brightnessSliderField = brightnessSliderField,
                mediaVolumeSliderField = mediaVolumeSliderField,
                targetColor = refreshedColor,
                roundedClipColorsField = roundedClipColorsField
            )
            null
        }

        val updateBrightnessMethod = findUpdateBrightnessSliderMethod(toggleSliderViewClass)
        if (updateBrightnessMethod != null) {
            hookWithId(updateBrightnessMethod, "slider_color_update_brightness") { chain ->
                val targetColor = readSliderColor()
                syncStaticProgressColors(seekBarProgressColorsField, targetColor)
                val result = chain.proceed()
                val brightnessSlider = runCatching {
                    brightnessSliderField.get(chain.thisObject) as? SeekBar
                }.getOrNull()
                applySliderColorToSeekBar(brightnessSlider, targetColor, roundedClipColorsField)
                result
            }
        } else {
            logger.warn("ToggleSliderView.updateBrightnessSlider not found")
        }

        val updateVolumeMethod = runCatching {
            toggleSliderViewClass.getDeclaredMethod("updateVolumeSlider")
        }.getOrNull()
        if (updateVolumeMethod != null) {
            hookWithId(updateVolumeMethod, "slider_color_update_volume") { chain ->
                val targetColor = readSliderColor()
                syncStaticProgressColors(seekBarProgressColorsField, targetColor)
                val result = chain.proceed()
                val volumeSlider = runCatching {
                    mediaVolumeSliderField.get(chain.thisObject) as? SeekBar
                }.getOrNull()
                applySliderColorToSeekBar(volumeSlider, targetColor, roundedClipColorsField)
                result
            }
        } else {
            logger.warn("ToggleSliderView.updateVolumeSlider not found")
        }
    }

    private fun hookHighlightFallback(
        toggleSliderViewClass: Class<*>,
        brightnessSliderField: Field,
        roundedClipColorsField: Field?
    ) {
        val highlightMethod = runCatching {
            toggleSliderViewClass.getDeclaredMethod(
                "updateLatestColorForHighLight",
                Boolean::class.javaPrimitiveType
            )
        }.getOrNull() ?: return

        hookWithId(highlightMethod, "slider_color_update_highlight") { chain ->
            val result = chain.proceed()
            val brightnessSlider = runCatching {
                brightnessSliderField.get(chain.thisObject) as? SeekBar
            }.getOrNull()
            applySliderColorToSeekBar(brightnessSlider, readSliderColor(), roundedClipColorsField)
            result
        }
    }

    private fun hookLiquidGaussianSliderColors(
        toggleSliderViewClass: Class<*>,
        brightnessSliderField: Field,
        mediaVolumeSliderField: Field,
        seekBarProgressColorsField: Field?,
        roundedClipColorsField: Field?
    ) {
        try {
            val applyProgressColorsMethod = toggleSliderViewClass.getDeclaredMethod(
                "applyProgressColors",
                Context::class.java
            )
            hookWithId(applyProgressColorsMethod, "slider_color_liquid_apply_progress_colors") { chain ->
                val result = chain.proceed()
                val targetColor = readSliderColor()
                syncStaticProgressColors(seekBarProgressColorsField, targetColor)
                applyToToggleSliderView(
                    sliderView = chain.thisObject,
                    brightnessSliderField = brightnessSliderField,
                    mediaVolumeSliderField = mediaVolumeSliderField,
                    targetColor = targetColor,
                    roundedClipColorsField = roundedClipColorsField
                )
                result
            }
        } catch (t: Throwable) {
            logger.error("Cannot hook ToggleSliderView.applyProgressColors!", t)
        }

        try {
            val applyGlassStyleMethod = toggleSliderViewClass.getDeclaredMethod(
                "applyGlassStyleToSlider",
                SeekBar::class.java
            )
            hookWithId(applyGlassStyleMethod, "slider_color_liquid_apply_glass_style") { chain ->
                val result = chain.proceed()
                applySliderColorToSeekBar(
                    seekBar = chain.args[0] as? SeekBar,
                    targetColor = readSliderColor(),
                    roundedClipColorsField = roundedClipColorsField
                )
                result
            }
        } catch (t: Throwable) {
            logger.error("Cannot hook ToggleSliderView.applyGlassStyleToSlider!", t)
        }
    }

    private fun applyToToggleSliderView(
        sliderView: Any?,
        brightnessSliderField: Field,
        mediaVolumeSliderField: Field,
        targetColor: Int,
        roundedClipColorsField: Field?
    ) {
        if (sliderView == null) return
        val brightnessSlider = runCatching {
            brightnessSliderField.get(sliderView) as? SeekBar
        }.getOrNull()
        val volumeSlider = runCatching {
            mediaVolumeSliderField.get(sliderView) as? SeekBar
        }.getOrNull()
        applySliderColorToSeekBar(brightnessSlider, targetColor, roundedClipColorsField)
        applySliderColorToSeekBar(volumeSlider, targetColor, roundedClipColorsField)
    }

    private fun applySliderColorToSeekBar(
        seekBar: SeekBar?,
        targetColor: Int,
        roundedClipColorsField: Field?
    ) {
        if (seekBar == null) return
        val progressDrawable = seekBar.progressDrawable ?: return
        if (applySliderProgressColorToDrawable(progressDrawable, targetColor, roundedClipColorsField)) {
            seekBar.invalidate()
        }
    }

    private fun syncStaticProgressColors(field: Field?, targetColor: Int) {
        if (field == null) return
        val colors = runCatching { field.get(null) as? IntArray }.getOrNull() ?: return
        fillColorArray(colors, targetColor)
    }

    private fun readSliderColor(): Int = runCatching {
        remotePreferences.getInt(
            PreferenceKeys.SLIDER_COLOR_VALUE.name,
            PreferenceKeys.SLIDER_COLOR_VALUE.default
        )
    }.getOrDefault(PreferenceKeys.SLIDER_COLOR_VALUE.default)

    private fun findUpdateBrightnessSliderMethod(toggleSliderViewClass: Class<*>): Method? {
        return try {
            toggleSliderViewClass.getDeclaredMethod("updateBrightnessSlider")
        } catch (_: NoSuchMethodException) {
            try {
                toggleSliderViewClass.getDeclaredMethod(
                    "updateBrightnessSlider",
                    Boolean::class.javaPrimitiveType
                )
            } catch (_: NoSuchMethodException) {
                null
            }
        }
    }
}

internal fun isSetSeekProgressBgMethod(method: Method): Boolean {
    if (method.name != "setSeekProgressBg") return false
    val params = method.parameterTypes
    if (params.size != 3 && params.size != 4) return false
    if (!SeekBar::class.java.isAssignableFrom(params[0])) return false
    if (params[1] != Int::class.javaPrimitiveType || params[2] != Int::class.javaPrimitiveType) {
        return false
    }
    return params.size == 3 || params[3] == Boolean::class.javaPrimitiveType
}

/**
 * Rewrites `setSeekProgressBg` arguments so the track background stays intact while the progress
 * color uses [targetColor] and the 4-arg highlight ColorFilter override is cleared.
 */
internal fun rewriteSetSeekProgressBgArgs(args: List<Any?>, targetColor: Int): Array<Any?>? {
    return when (args.size) {
        3 -> arrayOf(args[0], args[1], targetColor)
        4 -> arrayOf(args[0], args[1], targetColor, false)
        else -> null
    }
}

internal fun fillColorArray(colors: IntArray, targetColor: Int): Boolean {
    var changed = false
    for (i in colors.indices) {
        if (colors[i] != targetColor) {
            colors[i] = targetColor
            changed = true
        }
    }
    return changed
}

internal fun isDisabledStateSet(stateSet: IntArray?): Boolean {
    if (stateSet == null) return false
    for (state in stateSet) {
        if (state == -android.R.attr.state_enabled) return true
    }
    return false
}

/**
 * Applies [targetColor] to the progress layer(s) of a slider's progressDrawable without altering
 * its unfilled track layer. Returns true when any drawable state was modified.
 */
internal fun applySliderProgressColorToDrawable(
    progressDrawable: Drawable,
    targetColor: Int,
    roundedClipColorsField: Field?
): Boolean {
    if (progressDrawable !is LayerDrawable) {
        return recolorStandaloneDrawable(progressDrawable, targetColor, roundedClipColorsField)
    }

    val count = progressDrawable.numberOfLayers
    if (count <= 0) return false

    if (roundedClipColorsField != null) {
        val roundedClipClass = roundedClipColorsField.declaringClass
        var topRoundedIndex = -1
        for (i in count - 1 downTo 0) {
            if (roundedClipClass.isInstance(progressDrawable.getDrawable(i))) {
                topRoundedIndex = i
                break
            }
        }
        if (topRoundedIndex >= 0) {
            var changed = false
            for (i in 0 until count) {
                val layer = progressDrawable.getDrawable(i) ?: continue
                if (!roundedClipClass.isInstance(layer)) continue
                val desiredColor = if (i == topRoundedIndex) targetColor else Color.TRANSPARENT
                if (applyRoundedClipColor(layer, desiredColor, roundedClipColorsField)) {
                    changed = true
                }
            }
            return changed
        }
    }

    val progressLayer = progressDrawable.findDrawableByLayerId(android.R.id.progress)
        ?: (if (count >= 2) progressDrawable.getDrawable(count - 1) else null)
        ?: return false

    return recolorLegacyProgressLayer(progressLayer, targetColor)
}

private fun recolorStandaloneDrawable(
    drawable: Drawable,
    targetColor: Int,
    roundedClipColorsField: Field?
): Boolean {
    if (roundedClipColorsField != null && roundedClipColorsField.declaringClass.isInstance(drawable)) {
        return applyRoundedClipColor(drawable, targetColor, roundedClipColorsField)
    }
    return recolorLegacyProgressLayer(drawable, targetColor)
}

private fun applyRoundedClipColor(
    drawable: Drawable,
    targetColor: Int,
    roundedClipColorsField: Field
): Boolean {
    var changed = false
    if (drawable.colorFilter != null) {
        drawable.clearColorFilter()
        changed = true
    }
    val colors = runCatching { roundedClipColorsField.get(drawable) as? IntArray }.getOrNull()
    if (colors != null && fillColorArray(colors, targetColor)) {
        drawable.invalidateSelf()
        changed = true
    }
    return changed
}

private fun recolorLegacyProgressLayer(progressLayer: Drawable, targetColor: Int): Boolean {
    // Capture before descending: DrawableContainer.getColorFilter delegates to its current child.
    val hadTopFilter = progressLayer.colorFilter != null
    val result = recolorEnabledShapes(progressLayer, targetColor)
    var changed = result.changed

    if (result.handled) {
        if (hadTopFilter || progressLayer.colorFilter != null) {
            progressLayer.clearColorFilter()
            changed = true
        }
    } else {
        @Suppress("DEPRECATION")
        progressLayer.setColorFilter(targetColor, PorterDuff.Mode.SRC)
        changed = true
    }
    return changed
}

private data class RecolorResult(val handled: Boolean, val changed: Boolean)

private fun recolorEnabledShapes(drawable: Drawable?, targetColor: Int): RecolorResult {
    if (drawable == null) return RecolorResult(handled = false, changed = false)

    return when (drawable) {
        is StateListDrawable -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return RecolorResult(handled = false, changed = false)
            }
            var handled = false
            var changed = false
            for (i in 0 until drawable.stateCount) {
                if (isDisabledStateSet(drawable.getStateSet(i))) continue
                val child = recolorEnabledShapes(drawable.getStateDrawable(i), targetColor)
                handled = handled || child.handled
                changed = changed || child.changed
            }
            RecolorResult(handled = handled, changed = changed)
        }
        is ClipDrawable -> recolorEnabledShapes(drawable.drawable, targetColor)
        is LayerDrawable -> {
            var handled = false
            var changed = false
            for (i in 0 until drawable.numberOfLayers) {
                val child = recolorEnabledShapes(drawable.getDrawable(i), targetColor)
                handled = handled || child.handled
                changed = changed || child.changed
            }
            RecolorResult(handled = handled, changed = changed)
        }
        is GradientDrawable -> {
            var changed = false
            if (drawable.colorFilter != null) {
                drawable.clearColorFilter()
                changed = true
            }
            val needsColorUpdate = drawable.colors != null || drawable.color?.defaultColor != targetColor
            if (needsColorUpdate) {
                val mutated = drawable.mutate() as GradientDrawable
                mutated.setColor(targetColor)
                changed = true
            }
            RecolorResult(handled = true, changed = changed)
        }
        else -> RecolorResult(handled = false, changed = false)
    }
}
