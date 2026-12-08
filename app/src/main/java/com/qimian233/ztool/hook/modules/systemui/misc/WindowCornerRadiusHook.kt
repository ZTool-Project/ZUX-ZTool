package com.qimian233.ztool.hook.modules.systemui.misc

import android.content.Context
import android.content.res.Resources
import android.view.Display
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Overrides window transition corner radius in SystemUI and Launcher via `ScreenDecorationsUtils`.
 */
class WindowCornerRadiusHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS.name

    override fun getTargetPackages(): Array<String> = arrayOf(
        ScopeKeys.SYSTEM_UI.packageName,
        ScopeKeys.LAUNCHER.packageName
    )

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        try {
            val utilsClass = classLoader.loadClass(SCREEN_DECORATIONS_UTILS_CLASS)
            val supportsRoundedMethod = findMethod(
                utilsClass,
                "supportsRoundedCornersOnWindows",
                Resources::class.java
            )
            val getWindowCornerRadiusMethod = findMethod(
                utilsClass,
                "getWindowCornerRadius",
                Context::class.java
            )
            val getDisplayNoVerifyMethod = runCatching {
                findMethod(Context::class.java, "getDisplayNoVerify")
            }.getOrNull()
            val getDisplayTypeMethod = runCatching {
                findMethod(Display::class.java, "getType")
            }.getOrNull()

            hookWithId(supportsRoundedMethod, "window_corner_supports_rounded") { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                true
            }

            hookWithId(getWindowCornerRadiusMethod, "window_corner_radius_px") { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                try {
                    val context = chain.args.getOrNull(0) as? Context
                        ?: return@hookWithId chain.proceed()
                    if (getDisplayNoVerifyMethod != null && getDisplayTypeMethod != null) {
                        val display = getDisplayNoVerifyMethod.invoke(context)
                        val type = if (display != null) {
                            getDisplayTypeMethod.invoke(display) as? Int
                        } else {
                            null
                        }
                        if (type != null && type != DISPLAY_TYPE_INTERNAL) {
                            return@hookWithId 0f
                        }
                    }
                    val radiusDp = remotePreferences.getInt(
                        PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP.name,
                        PreferenceKeys.WINDOW_ANIMATION_CORNER_RADIUS_DP.default
                    ).coerceIn(MIN_RADIUS_DP, MAX_RADIUS_DP)
                    radiusDp * context.resources.displayMetrics.density
                } catch (t: Throwable) {
                    logger.error("Failed to override window corner radius", t)
                    chain.proceed()
                }
            }

            logger.info("Installed WindowCornerRadiusHook for ${param.packageName}")
        } catch (t: Throwable) {
            logger.error("Failed to hook ScreenDecorationsUtils in ${param.packageName}", t)
        }
    }

    companion object {
        private const val SCREEN_DECORATIONS_UTILS_CLASS =
            "com.android.internal.policy.ScreenDecorationsUtils"
        private const val DISPLAY_TYPE_INTERNAL = 1

        // Minimum 1 dp avoids returning 0.0f and triggering Launcher's dimen fallback.
        private const val MIN_RADIUS_DP = 1
        private const val MAX_RADIUS_DP = 48
    }
}
