package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.os.Build
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Fixes delayed control-center rebound by forcing `QsReboundFeature.animEnable()` to `false`,
 * falling back to the AOSP shade fling animation.
 */
// See docs/research/portrait_split_shade_rebound_regression.md
@SuppressLint("PrivateApi")
class ShadeReboundFix : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.SHADE_REBOUND_FIX.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN
        ) {
            logger.info("Shade rebound fix is only needed on Android 15-16.")
            return
        }

        val cl = param.defaultClassLoader
        val featureClass = try {
            cl.loadClass("com.android.systemui.shade.util.QsReboundFeature")
        } catch (t: Throwable) {
            logger.error("ShadeReboundFix: QsReboundFeature class not found", t)
            return
        }

        try {
            val animEnable = featureClass.getDeclaredMethod("animEnable")
            hookWithId(animEnable, "shade_rebound_aosp_fallback") {
                logger.trace("QsReboundFeature.animEnable -> false (AOSP fallback)")
                false
            }
            logger.info("ShadeReboundFix installed (AOSP fling fallback)")
        } catch (t: Throwable) {
            logger.error("ShadeReboundFix: hook QsReboundFeature.animEnable failed", t)
        }
    }
}
