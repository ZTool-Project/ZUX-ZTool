package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Outline
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ProgressBar
import android.widget.SeekBar
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy

@SuppressLint("PrivateApi")
class SliderRoundCornerHook : AppHookModule() {
    private var sliderRoundCornerRadius = PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.default

    override fun getModuleName(): String = PreferenceKeys.SLIDER_ROUND_CORNER.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean = runCatching {
        val prefs = remotePreferences
        if (prefs.contains(PreferenceKeys.SLIDER_ROUND_CORNER.name)) {
            prefs.getBoolean(
                PreferenceKeys.SLIDER_ROUND_CORNER.name,
                PreferenceKeys.SLIDER_ROUND_CORNER.default
            )
        } else {
            prefs.getBoolean(
                PreferenceKeys.QS_ROUND_CORNER.name,
                PreferenceKeys.QS_ROUND_CORNER.default
            )
        }
    }.getOrDefault(PreferenceKeys.SLIDER_ROUND_CORNER.default)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        sliderRoundCornerRadius = readSliderRoundCornerRadius()

        try {
            val toggleSliderViewClass =
                classLoader.loadClass("com.android.systemui.settings.ToggleSliderView")

            val refreshSeekBarMethod: Method =
                toggleSliderViewClass.getDeclaredMethod("refreshSeekBar", ProgressBar::class.java)
            hookWithId(refreshSeekBarMethod, "slider_round_corner_refresh_seek_bar") { chain ->
                logger.debug("refreshSeekBar afterHookedMethod called!")
                val result = chain.proceed()
                applySeekBarRoundCorner(chain.args[0] as? ProgressBar)
                result
            }

            val updateBrightnessSliderMethod: Method =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
                    toggleSliderViewClass.getDeclaredMethod(
                        "updateBrightnessSlider",
                        Boolean::class.java
                    )
                } else {
                    toggleSliderViewClass.getDeclaredMethod("updateBrightnessSlider")
                }
            hookWithId(
                updateBrightnessSliderMethod,
                "slider_round_corner_update_brightness_slider"
            ) { chain ->
                val result = chain.proceed()
                logger.debug("updateBrightnessSlider afterHookedMethod called!")
                val cl = chain.thisObject.javaClass
                val brightnessSlider =
                    cl.getDeclaredField("mBrightnessSlider").get(chain.thisObject) as? ProgressBar
                if (brightnessSlider != null) {
                    cl.getDeclaredMethod("refreshSeekBar", ProgressBar::class.java)
                        .invoke(chain.thisObject, brightnessSlider)
                }
                result
            }

            val updateVolumeSliderMethod: Method =
                toggleSliderViewClass.getDeclaredMethod("updateVolumeSlider")
            hookWithId(updateVolumeSliderMethod, "slider_round_corner_update_volume_slider") { chain ->
                val result = chain.proceed()
                logger.debug("updateVolumeSlider afterHookedMethod called!")
                val cl = chain.thisObject.javaClass
                val mediaSlider =
                    cl.getDeclaredField("mMediaVolumeSlider").get(chain.thisObject) as? ProgressBar
                if (mediaSlider != null) {
                    cl.getDeclaredMethod("refreshSeekBar", ProgressBar::class.java)
                        .invoke(chain.thisObject, mediaSlider)
                }
                result
            }

            val toggleCtor: Constructor<*> = toggleSliderViewClass.getDeclaredConstructor(
                Context::class.java,
                AttributeSet::class.java,
                Int::class.javaPrimitiveType
            )
            hookWithId(toggleCtor, "slider_round_corner_toggle_ctor") { chain ->
                chain.proceed()
                val cl = chain.thisObject.javaClass
                val brightnessSlider =
                    cl.getDeclaredField("mBrightnessSlider").get(chain.thisObject) as? ProgressBar
                val mediaSlider =
                    cl.getDeclaredField("mMediaVolumeSlider").get(chain.thisObject) as? ProgressBar
                if (brightnessSlider != null) {
                    cl.getDeclaredMethod("refreshSeekBar", ProgressBar::class.java)
                        .invoke(chain.thisObject, brightnessSlider)
                }
                if (mediaSlider != null) {
                    cl.getDeclaredMethod("refreshSeekBar", ProgressBar::class.java)
                        .invoke(chain.thisObject, mediaSlider)
                }
                null
            }

            val liquidBgClasses = probeLiquidGaussianBackgroundClasses(classLoader)
            if (liquidBgClasses != null) {
                hookLiquidGaussianSliderRoundCorner(
                    classLoader = classLoader,
                    toggleSliderViewClass = toggleSliderViewClass,
                    liquidBgClasses = liquidBgClasses
                )
            }
        } catch (t: Throwable) {
            logger.error("Cannot set slider round corner radius!", t)
        }
    }

    private fun hookLiquidGaussianSliderRoundCorner(
        classLoader: ClassLoader,
        toggleSliderViewClass: Class<*>,
        liquidBgClasses: LiquidGaussianBackgroundClasses
    ) {
        val targetRadius = sliderRoundCornerRadius.toFloat().coerceAtLeast(0f)
        val liquidBorderCornerField: Field? = liquidBgClasses.liquidBorderDrawableClass?.let {
            runCatching { findField(it, "cornerRadius") }.getOrNull()
        }

        try {
            val getCornerRadiusMethod = toggleSliderViewClass.getDeclaredMethod("getCornerRadius")
            hookWithId(getCornerRadiusMethod, "slider_round_corner_get_corner_radius") {
                targetRadius
            }
        } catch (t: Throwable) {
            logger.error("Cannot hook ToggleSliderView.getCornerRadius!", t)
        }

        try {
            val createTreeAlphaDrivenMethod = findMethod(
                liquidBgClasses.backgroundHelperClass,
                "createTreeAlphaDriven",
                View::class.java,
                liquidBgClasses.backgroundHostInterface
            )
            hookWithId(createTreeAlphaDrivenMethod, "slider_round_corner_liquid_create_helper") { chain ->
                val clientView = chain.args[0] as? View ?: return@hookWithId chain.proceed()
                val originalHost = chain.args[1] ?: return@hookWithId chain.proceed()
                if (!toggleSliderViewClass.isInstance(clientView)) {
                    return@hookWithId chain.proceed()
                }

                val proxyHost = Proxy.newProxyInstance(
                    classLoader,
                    arrayOf(liquidBgClasses.backgroundHostInterface)
                ) { proxy, method, args ->
                    if (method.name == "equals" && args?.size == 1 && args[0] === proxy) {
                        return@newProxyInstance true
                    }
                    when {
                        method.name == HOST_METHOD_GET_GLASS_CORNER_RADIUS -> targetRadius
                        isHostResolveOverlayMethod(method) -> {
                            val overlay = invokeProxyTarget(method, originalHost, args) as? Drawable
                            applyCornerRadiusToDrawable(overlay, targetRadius, liquidBorderCornerField)
                        }
                        else -> invokeProxyTarget(method, originalHost, args)
                    }
                }
                chain.proceed(arrayOf(clientView, proxyHost))
            }
        } catch (t: Throwable) {
            logger.error("Cannot hook LiquidGaussianBackgroundHelper for slider corners!", t)
        }

        val rootFields = listOfNotNull(
            runCatching { findField(toggleSliderViewClass, "mVolumeSliderRoot") }.getOrNull(),
            runCatching { findField(toggleSliderViewClass, "mBrightnessSliderRoot") }.getOrNull(),
            runCatching { findField(toggleSliderViewClass, "mAllSliderRoot") }.getOrNull()
        )
        if (rootFields.isNotEmpty()) {
            try {
                val onAttachedMethod = toggleSliderViewClass.getDeclaredMethod("onAttachedToWindow")
                hookWithId(onAttachedMethod, "slider_round_corner_liquid_attached_outline") { chain ->
                    val result = chain.proceed()
                    applySliderRootOutlines(chain.thisObject, rootFields, targetRadius)
                    result
                }
            } catch (t: Throwable) {
                logger.error("Cannot hook ToggleSliderView.onAttachedToWindow!", t)
            }

            try {
                val onConfigChangedMethod = toggleSliderViewClass.getDeclaredMethod(
                    "onConfigurationChanged",
                    Configuration::class.java
                )
                hookWithId(onConfigChangedMethod, "slider_round_corner_liquid_config_outline") { chain ->
                    val result = chain.proceed()
                    applySliderRootOutlines(chain.thisObject, rootFields, targetRadius)
                    result
                }
            } catch (t: Throwable) {
                logger.error("Cannot hook ToggleSliderView.onConfigurationChanged!", t)
            }

            try {
                val syncCornersMethod =
                    toggleSliderViewClass.getDeclaredMethod("syncSliderCornersAfterLayout")
                hookWithId(syncCornersMethod, "slider_round_corner_liquid_sync_outline") { chain ->
                    val result = chain.proceed()
                    applySliderRootOutlines(chain.thisObject, rootFields, targetRadius)
                    result
                }
            } catch (t: Throwable) {
                logger.error("Cannot hook ToggleSliderView.syncSliderCornersAfterLayout!", t)
            }
        }

        try {
            val applyGlassStyleMethod = toggleSliderViewClass.getDeclaredMethod(
                "applyGlassStyleToSlider",
                SeekBar::class.java
            )
            hookWithId(applyGlassStyleMethod, "slider_round_corner_liquid_glass_style") { chain ->
                val result = chain.proceed()
                val seekBar = chain.args[0] as? SeekBar ?: return@hookWithId result
                val progressDrawable = seekBar.progressDrawable as? LayerDrawable
                    ?: return@hookWithId result
                updateLayerCornerRadius(
                    progressDrawable,
                    android.R.id.background,
                    targetRadius,
                    liquidBorderCornerField
                )
                updateLayerCornerRadius(
                    progressDrawable,
                    android.R.id.progress,
                    targetRadius,
                    liquidBorderCornerField
                )
                seekBar.invalidate()
                result
            }
        } catch (t: Throwable) {
            logger.error("Cannot hook ToggleSliderView.applyGlassStyleToSlider!", t)
        }
    }

    private fun applySliderRootOutlines(target: Any?, rootFields: List<Field>, radius: Float) {
        if (target == null) return
        for (field in rootFields) {
            val rootView = runCatching { field.get(target) as? View }.getOrNull() ?: continue
            if (!rootView.clipToOutline) continue
            rootView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, radius)
                }
            }
            rootView.invalidateOutline()
        }
    }

    private fun updateLayerCornerRadius(
        layerDrawable: LayerDrawable,
        layerId: Int,
        radius: Float,
        liquidBorderCornerField: Field?
    ) {
        val original = layerDrawable.findDrawableByLayerId(layerId) ?: return
        val updated = applyCornerRadiusToDrawable(original, radius, liquidBorderCornerField)
        if (updated != null && updated !== original) {
            layerDrawable.setDrawableByLayerId(layerId, updated)
        }
    }

    private fun applySeekBarRoundCorner(progressBar: ProgressBar?) {
        if (progressBar == null) {
            logger.debug("applySeekBarRoundCorner skipped from refreshSeekBar: progressBar is null")
            return
        }

        val progressDrawable = progressBar.progressDrawable
        if (progressDrawable !is LayerDrawable) {
            logger.debug(
                "applySeekBarRoundCorner skipped from refreshSeekBar: progress drawable is " +
                    describeDrawable(progressDrawable)
            )
            return
        }

        try {
            val backgroundDrawable = progressDrawable.findDrawableByLayerId(android.R.id.background)
            if (backgroundDrawable is GradientDrawable) {
                backgroundDrawable.cornerRadius = sliderRoundCornerRadius.toFloat()
            } else {
                logger.debug(
                    "Background layer is " + describeDrawable(backgroundDrawable) + " from refreshSeekBar"
                )
            }

            val progressLayer = progressDrawable.findDrawableByLayerId(android.R.id.progress)
            if (progressLayer is StateListDrawable) {
                for (i in 0 until progressLayer.stateCount) {
                    val stateDrawable = progressLayer.getStateDrawable(i)
                    if (stateDrawable is ClipDrawable) {
                        val innerDrawable = stateDrawable.drawable
                        if (innerDrawable is GradientDrawable) {
                            innerDrawable.cornerRadius = sliderRoundCornerRadius.toFloat()
                        }
                    }
                }
            } else {
                logger.debug(
                    "Progress layer is " + describeDrawable(progressLayer) + " from refreshSeekBar"
                )
            }
        } catch (t: Throwable) {
            logger.error("applySeekBarRoundCorner failed from refreshSeekBar", t)
        }
    }

    private fun describeDrawable(drawable: Drawable?): String {
        return drawable?.javaClass?.name ?: "null"
    }

    private fun readSliderRoundCornerRadius(): Int = runCatching {
        val prefs = remotePreferences
        when {
            prefs.contains(PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.name) ->
                prefs.getInt(
                    PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.name,
                    PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.default
                )
            prefs.getBoolean(
                PreferenceKeys.QS_ROUND_CORNER.name,
                PreferenceKeys.QS_ROUND_CORNER.default
            ) ->
                prefs.getInt(
                    PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.name,
                    PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default
                )
            else -> PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.default
        }
    }.getOrDefault(PreferenceKeys.SLIDER_ROUND_CORNER_RADIUS.default)
}
