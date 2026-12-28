package com.qimian233.ztool.hook.modules.systemui.qs

import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

internal const val QS_TILE_VIEW_CLASS = "com.android.systemui.qs.tileimpl.QSTileViewImpl"
internal const val CUSTOM_QS_TILE_VIEW_CLASS = "com.android.systemui.qs.tileimpl.CustomQSTileViewImpl"
internal const val QS_TILE_STATE_CLASS = $$"com.android.systemui.plugins.qs.QSTile$State"

internal const val LIQUID_HEAD_UP_TILE_CLASS =
    "com.android.systemui.qs.tileimpl.LiquidGaussianQSTileViewImpl"
internal const val LIQUID_CUSTOM_TILE_CLASS =
    "com.android.systemui.qs.tileimpl.LiquidGaussianCustomQSTileViewImpl"
internal const val LIQUID_BG_HELPER_CLASS =
    "com.android.systemui.qs.LiquidGaussianBackgroundHelper"
internal const val LIQUID_BG_HOST_CLASS =
    $$"com.android.systemui.qs.LiquidGaussianBackgroundHelper$Host"
internal const val LIQUID_BORDER_DRAWABLE_CLASS =
    "com.android.systemui.liquid.view.LiquidBorderDrawable"
internal const val LIQUID_ROUNDED_CLIP_DRAWABLE_CLASS =
    "com.android.systemui.liquid.view.RoundedClipDrawable"

internal const val HOST_METHOD_GET_GLASS_CORNER_RADIUS = "getGlassCornerRadius"
internal const val HOST_METHOD_GET_EXTRA_LAYERS = "getExtraLayers"

// LiquidBorderDrawable.onBoundsChange resets cornerRadius to rect.height()/2 when it equals 0f.
internal const val MIN_LIQUID_BORDER_RADIUS = 0.01f

/** Resolved named classes for LiquidGaussianBackgroundHelper hosts. */
internal data class LiquidGaussianBackgroundClasses(
    val backgroundHelperClass: Class<*>,
    val backgroundHostInterface: Class<*>,
    val liquidBorderDrawableClass: Class<*>?,
    val roundedClipDrawableClass: Class<*>? = null
)

/** Resolved named classes for the ZUI LiquidGaussian Control Center tile path. */
internal data class LiquidGaussianTileClasses(
    val headUpTileClass: Class<*>,
    val customTileClass: Class<*>,
    val backgroundHelperClass: Class<*>,
    val backgroundHostInterface: Class<*>,
    val liquidBorderDrawableClass: Class<*>?
)

/** Probes for LiquidGaussianBackgroundHelper without initializing SystemUI singletons. */
internal fun probeLiquidGaussianBackgroundClasses(
    classLoader: ClassLoader
): LiquidGaussianBackgroundClasses? {
    val helperClass = loadOptionalClass(classLoader, LIQUID_BG_HELPER_CLASS) ?: return null
    val hostInterface = loadOptionalClass(classLoader, LIQUID_BG_HOST_CLASS) ?: return null
    val borderDrawableClass = loadOptionalClass(classLoader, LIQUID_BORDER_DRAWABLE_CLASS)
    val roundedClipDrawableClass = loadOptionalClass(classLoader, LIQUID_ROUNDED_CLIP_DRAWABLE_CLASS)
    return LiquidGaussianBackgroundClasses(
        backgroundHelperClass = helperClass,
        backgroundHostInterface = hostInterface,
        liquidBorderDrawableClass = borderDrawableClass,
        roundedClipDrawableClass = roundedClipDrawableClass
    )
}

/**
 * Probes for the LiquidGaussian tile classes without initializing SystemUIFeatures
 * or LiquidGaussianEffectManager singletons during package load.
 */
internal fun probeLiquidGaussianTileClasses(classLoader: ClassLoader): LiquidGaussianTileClasses? {
    val headUpTileClass = loadOptionalClass(classLoader, LIQUID_HEAD_UP_TILE_CLASS) ?: return null
    val customTileClass = loadOptionalClass(classLoader, LIQUID_CUSTOM_TILE_CLASS) ?: return null
    val bgClasses = probeLiquidGaussianBackgroundClasses(classLoader) ?: return null
    return LiquidGaussianTileClasses(
        headUpTileClass = headUpTileClass,
        customTileClass = customTileClass,
        backgroundHelperClass = bgClasses.backgroundHelperClass,
        backgroundHostInterface = bgClasses.backgroundHostInterface,
        liquidBorderDrawableClass = bgClasses.liquidBorderDrawableClass
    )
}

internal fun isHostResolveOverlayMethod(method: Method): Boolean =
    method.returnType == Drawable::class.java &&
        method.parameterTypes.size == 1 &&
        method.parameterTypes[0] == Int::class.javaPrimitiveType

internal fun isHeadUpTileClass(
    candidateClass: Class<*>,
    qsTileViewImplClass: Class<*>,
    liquidHeadUpTileClass: Class<*>?
): Boolean = candidateClass == qsTileViewImplClass ||
    (liquidHeadUpTileClass != null && liquidHeadUpTileClass.isAssignableFrom(candidateClass))

internal fun safeLiquidBorderRadius(radius: Float): Float =
    if (radius <= 0f) MIN_LIQUID_BORDER_RADIUS else radius

/**
 * Applies [radius] to a LiquidGaussian overlay or ripple drawable after mutating
 * shared XML state, handling GradientDrawable, LayerDrawable, RippleDrawable, and
 * LiquidBorderDrawable.
 */
internal fun applyCornerRadiusToDrawable(
    drawable: Drawable?,
    radius: Float,
    liquidBorderCornerField: Field?
): Drawable? {
    if (drawable == null) return null
    val clampedRadius = radius.coerceAtLeast(0f)
    val target = drawable.mutate()

    if (liquidBorderCornerField != null && liquidBorderCornerField.declaringClass.isInstance(target)) {
        try {
            liquidBorderCornerField.setFloat(target, safeLiquidBorderRadius(clampedRadius))
            target.invalidateSelf()
        } catch (_: Throwable) {}
        return target
    }

    when (target) {
        is RippleDrawable -> {
            val mask = target.findDrawableByLayerId(android.R.id.mask)
            if (mask != null) {
                applyCornerRadiusToDrawable(mask, clampedRadius, liquidBorderCornerField)
            }
            for (i in 0 until target.numberOfLayers) {
                val layer = target.getDrawable(i)
                if (layer != null && layer !== mask) {
                    applyCornerRadiusToDrawable(layer, clampedRadius, liquidBorderCornerField)
                }
            }
        }
        is LayerDrawable -> {
            for (i in 0 until target.numberOfLayers) {
                val child = target.getDrawable(i) ?: continue
                val updated = applyCornerRadiusToDrawable(child, clampedRadius, liquidBorderCornerField)
                if (updated != null && updated !== child) {
                    target.setDrawable(i, updated)
                }
            }
        }
        is ClipDrawable -> {
            val inner = target.drawable
            if (inner != null) {
                val updated = applyCornerRadiusToDrawable(inner, clampedRadius, liquidBorderCornerField)
                if (updated != null && updated !== inner) {
                    target.drawable = updated
                }
            }
        }
        is StateListDrawable -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                for (i in 0 until target.stateCount) {
                    applyCornerRadiusToDrawable(
                        target.getStateDrawable(i),
                        clampedRadius,
                        liquidBorderCornerField
                    )
                }
            }
        }
        is GradientDrawable -> {
            target.cornerRadius = clampedRadius
        }
    }
    return target
}

internal fun invokeProxyTarget(method: Method, target: Any, args: Array<out Any?>?): Any? {
    return try {
        if (args == null) {
            method.invoke(target)
        } else {
            method.invoke(target, *args)
        }
    } catch (e: InvocationTargetException) {
        throw e.targetException ?: e
    }
}

private fun loadOptionalClass(classLoader: ClassLoader, name: String): Class<*>? = try {
    classLoader.loadClass(name)
} catch (_: ClassNotFoundException) {
    null
}
