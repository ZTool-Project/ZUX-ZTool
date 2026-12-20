package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewOutlineProvider
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy

@SuppressLint("PrivateApi")
class CustomQsRoundCorner : AppHookModule() {
    private var headUpTileRoundCornerRadius = PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default
    private var normalTileRoundCornerRadius = PreferenceKeys.TILE_ROUND_CORNER_RADIUS.default

    override fun getModuleName(): String = PreferenceKeys.QS_ROUND_CORNER.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean =
        readSwitch(PreferenceKeys.HEAD_UP_ROUND_CORNER) ||
            readSwitch(PreferenceKeys.TILE_ROUND_CORNER)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val headUpEnabled = readSwitch(PreferenceKeys.HEAD_UP_ROUND_CORNER)
        val normalTileEnabled = readSwitch(PreferenceKeys.TILE_ROUND_CORNER)
        updateRoundCornerPrefs()

        if (headUpEnabled) {
            hookHeadUpTileRoundCorner(classLoader)
        }
        if (normalTileEnabled) {
            hookNormalTileRoundCorner(classLoader)
        }

        val liquidClasses = probeLiquidGaussianTileClasses(classLoader)
        if (liquidClasses != null && (headUpEnabled || normalTileEnabled)) {
            hookLiquidGaussianRoundCorner(
                classLoader = classLoader,
                liquidClasses = liquidClasses,
                headUpEnabled = headUpEnabled,
                normalTileEnabled = normalTileEnabled
            )
        }
    }

    private fun hookHeadUpTileRoundCorner(classLoader: ClassLoader) {
        try {
            val changeCornerRadiusMethod: Method = classLoader
                .loadClass(QS_TILE_VIEW_CLASS)
                .getDeclaredMethod("changeCornerRadius", Float::class.javaPrimitiveType)
            hookWithId(changeCornerRadiusMethod, "change_corner_radius") { chain ->
                chain.proceed(arrayOf(headUpTileRoundCornerRadius.toFloat()))
            }
        } catch (e: Exception) {
            logger.error("Cannot set head-up tile round corner radius!", e)
        }
    }

    private fun hookNormalTileRoundCorner(classLoader: ClassLoader) {
        try {
            val updateRippleRadiusMethod: Method = classLoader
                .loadClass(CUSTOM_QS_TILE_VIEW_CLASS)
                .getDeclaredMethod("updateRippleRadius")
            hookWithId(updateRippleRadiusMethod, "update_ripple_radius") { chain ->
                val result = chain.proceed()
                try {
                    val cl = chain.thisObject.javaClass

                    val rippleDrawable =
                        findField(cl, "qsTileBackground").get(chain.thisObject) as? RippleDrawable

                    if (rippleDrawable != null) {
                        val mask = rippleDrawable.findDrawableByLayerId(android.R.id.mask)
                        if (mask is GradientDrawable) {
                            mask.cornerRadius = normalTileRoundCornerRadius.toFloat()
                        }
                    }

                    val backgroundDrawable =
                        findField(cl, "backgroundDrawable").get(chain.thisObject) as? LayerDrawable

                    if (backgroundDrawable != null) {
                        val count = backgroundDrawable.numberOfLayers
                        for (i in 0 until count) {
                            val layer = backgroundDrawable.getDrawable(i)
                            if (layer is GradientDrawable) {
                                layer.cornerRadius = normalTileRoundCornerRadius.toFloat()
                            }
                        }
                    }
                } catch (e: Exception) {
                    logger.error("Cannot set normal tile round corner radius!", e)
                }
                result
            }
        } catch (e: Exception) {
            logger.error("Cannot hook normal tile round corner radius!", e)
        }
    }

    private fun hookLiquidGaussianRoundCorner(
        classLoader: ClassLoader,
        liquidClasses: LiquidGaussianTileClasses,
        headUpEnabled: Boolean,
        normalTileEnabled: Boolean
    ) {
        val liquidBorderCornerField: Field? = liquidClasses.liquidBorderDrawableClass?.let {
            runCatching { findField(it, "cornerRadius") }.getOrNull()
        }

        try {
            val createTreeAlphaDrivenMethod = findMethod(
                liquidClasses.backgroundHelperClass,
                "createTreeAlphaDriven",
                View::class.java,
                liquidClasses.backgroundHostInterface
            )
            hookWithId(createTreeAlphaDrivenMethod, "liquid_qs_corner_create_helper") { chain ->
                val clientView = chain.args[0] as? View ?: return@hookWithId chain.proceed()
                val originalHost = chain.args[1] ?: return@hookWithId chain.proceed()
                val targetRadius = when {
                    headUpEnabled && liquidClasses.headUpTileClass.isInstance(clientView) ->
                        headUpTileRoundCornerRadius.toFloat().coerceAtLeast(0f)
                    normalTileEnabled && liquidClasses.customTileClass.isInstance(clientView) ->
                        normalTileRoundCornerRadius.toFloat().coerceAtLeast(0f)
                    else -> null
                } ?: return@hookWithId chain.proceed()

                val proxyHost = Proxy.newProxyInstance(
                    classLoader,
                    arrayOf(liquidClasses.backgroundHostInterface)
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
                        method.name == HOST_METHOD_GET_EXTRA_LAYERS -> {
                            val layers = invokeProxyTarget(method, originalHost, args)
                            if (layers is List<*>) {
                                layers.map { item ->
                                    if (item is Drawable) {
                                        applyCornerRadiusToDrawable(
                                            item,
                                            targetRadius,
                                            liquidBorderCornerField
                                        )
                                    } else {
                                        item
                                    }
                                }
                            } else {
                                layers
                            }
                        }
                        else -> invokeProxyTarget(method, originalHost, args)
                    }
                }
                chain.proceed(arrayOf(clientView, proxyHost))
            }
        } catch (e: Exception) {
            logger.error("Cannot hook LiquidGaussianBackgroundHelper corner radius!", e)
        }

        if (!headUpEnabled) return

        try {
            val qsTileStateClass = classLoader.loadClass(QS_TILE_STATE_CLASS)
            val pillShadowAlphaField = findField(liquidClasses.headUpTileClass, "mPillShadowAlpha")
            val handleStateChangedMethod = liquidClasses.headUpTileClass.getDeclaredMethod(
                "handleStateChanged",
                qsTileStateClass
            )
            hookWithId(handleStateChangedMethod, "liquid_qs_head_up_outline") { chain ->
                val result = chain.proceed()
                val view = chain.thisObject as? View ?: return@hookWithId result
                val radius = headUpTileRoundCornerRadius.toFloat().coerceAtLeast(0f)
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, radius)
                        val alpha = runCatching { pillShadowAlphaField.getFloat(v) }.getOrDefault(1.0f)
                        outline.alpha = alpha
                    }
                }
                view.clipToOutline = true
                view.invalidateOutline()
                result
            }
        } catch (e: Exception) {
            logger.error("Cannot hook LiquidGaussian head-up tile outline corner radius!", e)
        }

        try {
            val updateOverlayCornerMethod = liquidClasses.headUpTileClass
                .getDeclaredMethod("updateOverlayCornerRadius")
            hookWithId(updateOverlayCornerMethod, "liquid_qs_head_up_overlay") { chain ->
                val view = chain.thisObject as? View ?: return@hookWithId null
                val background = view.background as? LayerDrawable ?: return@hookWithId null
                if (background.numberOfLayers > 1) {
                    val overlay = background.getDrawable(1)
                    val updated = applyCornerRadiusToDrawable(
                        overlay,
                        headUpTileRoundCornerRadius.toFloat().coerceAtLeast(0f),
                        liquidBorderCornerField
                    )
                    if (updated != null && updated !== overlay) {
                        background.setDrawable(1, updated)
                    }
                }
                null
            }
        } catch (e: Exception) {
            logger.error("Cannot hook LiquidGaussian head-up tile overlay corner radius!", e)
        }
    }

    private fun readSwitch(key: BoolKey): Boolean = runCatching {
        val prefs = remotePreferences
        if (prefs.contains(key.name)) {
            prefs.getBoolean(key.name, key.default)
        } else {
            prefs.getBoolean(
                PreferenceKeys.QS_ROUND_CORNER.name,
                PreferenceKeys.QS_ROUND_CORNER.default
            )
        }
    }.getOrDefault(key.default)

    private fun updateRoundCornerPrefs() {
        headUpTileRoundCornerRadius = runCatching {
            remotePreferences.getInt(
                PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.name,
                PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default
            )
        }.getOrDefault(PreferenceKeys.HEAD_UP_ROUND_CORNER_RADIUS.default)
        normalTileRoundCornerRadius = runCatching {
            remotePreferences.getInt(
                PreferenceKeys.TILE_ROUND_CORNER_RADIUS.name,
                PreferenceKeys.TILE_ROUND_CORNER_RADIUS.default
            )
        }.getOrDefault(PreferenceKeys.TILE_ROUND_CORNER_RADIUS.default)
    }
}
