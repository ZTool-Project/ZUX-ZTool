package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method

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
    }

    private fun hookHeadUpTileRoundCorner(classLoader: ClassLoader) {
        try {
            val changeCornerRadiusMethod: Method = classLoader
                .loadClass("com.android.systemui.qs.tileimpl.QSTileViewImpl")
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
                .loadClass("com.android.systemui.qs.tileimpl.CustomQSTileViewImpl")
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
