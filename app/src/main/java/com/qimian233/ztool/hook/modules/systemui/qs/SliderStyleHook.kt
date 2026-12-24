package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.res.TypedArray
import android.graphics.Rect
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Overrides control-center slider orientation by forcing `ToggleSliderView.mFromType`
 * (`2` = horizontal, `3` = vertical) and spoofing `WindowMetrics.getBounds` during construction.
 */
// See docs/research/qs_detail_indicator_style.md
@SuppressLint("PrivateApi")
class SliderStyleHook: AppHookModule() {

    companion object {
        private const val VERTICAL_TYPE = 3
        private const val HORIZONTAL_TYPE = 2
        private const val LARGE_SCREEN_RECT_VAL = 10000
        private const val SMALL_SCREEN_RECT_VAL = 50
    }

    override fun getModuleName(): String = "customize_slider_style"

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    private fun isFromBrightnessController(): Boolean =
        Throwable().stackTrace.any { it.className.contains("BrightnessDetailDialogController") }

    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {

        val prefs = xposed.getRemotePreferences("xposed_module_config")
        val fieldValue: Int = if (prefs.getBoolean(PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE.name, false)) VERTICAL_TYPE else HORIZONTAL_TYPE
        val rectValue: Int = if (prefs.getBoolean(PreferenceKeys.CUSTOMIZE_SLIDER_STYLE_VALUE.name, false)) SMALL_SCREEN_RECT_VAL else LARGE_SCREEN_RECT_VAL

        val toggleSliderClassName = "com.android.systemui.settings.ToggleSliderView"
        val getIntegerMethod = TypedArray::class.java.getDeclaredMethod(
            "getInteger",
            Int::class.javaPrimitiveType!!,
            Int::class.javaPrimitiveType!!
        )
        hookWithId(getIntegerMethod, "force_horizontal_slider") { chain ->
            if (isFromBrightnessController()) return@hookWithId chain.proceed()
            val index = chain.args[0] as Int
            val original = chain.proceed() as Int
            var result = original
            if (index == 0) {
                val caller = Throwable().stackTrace
                    .firstOrNull { it.className == toggleSliderClassName && it.methodName == "<init>" }
                if (caller != null) {
                    result = fieldValue
                }
            }
            result
        }

        logger.info("QsPanelWidthHook: hooked TypedArray.getInteger for horizontal slider")

        val windowMetricsClass = Class.forName("android.view.WindowMetrics")
        val getBoundsMethod = windowMetricsClass.getDeclaredMethod("getBounds")
        hookWithId(getBoundsMethod, "force_large_screen_bounds") { chain ->
            if (isFromBrightnessController()) return@hookWithId chain.proceed()
            val original = chain.proceed() as Rect
            val caller = Throwable().stackTrace
                .firstOrNull { it.className == toggleSliderClassName && it.methodName == "<init>" }
            if (caller != null) {
                original.set(0, 0, rectValue, rectValue)
            }
            original
        }

        logger.info("QsPanelWidthHook: hooked WindowMetrics.getBounds for large-screen bypass")
    }

}