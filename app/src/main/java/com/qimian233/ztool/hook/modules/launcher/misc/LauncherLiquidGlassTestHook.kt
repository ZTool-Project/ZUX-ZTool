package com.qimian233.ztool.hook.modules.launcher.misc

import android.content.ContentResolver
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Test hook that forces ZUI Launcher Liquid Glass feature and material setting on. */
class LauncherLiquidGlassTestHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.TEST_HOOK.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookLgsiFeature(classLoader)
        hookMaterialSetting()
        clearMaterialCache(classLoader)
    }

    private fun hookLgsiFeature(classLoader: ClassLoader) {
        try {
            val lgsiFeaturesClass = classLoader.loadClass(LGSI_FEATURES_CLASS)
            val enabledMethod = findMethod(lgsiFeaturesClass, "enabled", String::class.java)
            hookWithId(enabledMethod, "launcher_liquid_glass_lgsi_feature") { chain ->
                if (chain.args.getOrNull(0) == FEATURE_ZUI_LIQUID_GLASS) {
                    logger.trace("Forced LGSI feature enabled: $FEATURE_ZUI_LIQUID_GLASS")
                    return@hookWithId true
                }
                chain.proceed()
            }
            logger.info("Hooked LgsiFeatures.enabled for $FEATURE_ZUI_LIQUID_GLASS")
        } catch (t: Throwable) {
            logger.error("Failed to hook $LGSI_FEATURES_CLASS.enabled", t)
        }
    }

    private fun hookMaterialSetting() {
        try {
            val overloads = listOf(
                "launcher_liquid_glass_settings_get_int_def" to arrayOf(
                    ContentResolver::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType
                ),
                "launcher_liquid_glass_settings_get_int" to arrayOf(
                    ContentResolver::class.java,
                    String::class.java
                )
            )
            for ((hookId, paramTypes) in overloads) {
                val method = findMethod(Settings.System::class.java, "getInt", *paramTypes)
                hookWithId(method, hookId) { chain ->
                    if (chain.args.getOrNull(1) == SETTING_ZUI_INTERFACE_MATERIAL) {
                        logger.trace("Forced $SETTING_ZUI_INTERFACE_MATERIAL = $MATERIAL_LIQUID_GLASS")
                        return@hookWithId MATERIAL_LIQUID_GLASS
                    }
                    chain.proceed()
                }
            }
            logger.info("Hooked Settings.System.getInt for $SETTING_ZUI_INTERFACE_MATERIAL")
        } catch (t: Throwable) {
            logger.error("Failed to hook Settings.System.getInt", t)
        }
    }

    private fun clearMaterialCache(classLoader: ClassLoader) {
        runCatching {
            val observerClass = classLoader.loadClass(LIQUID_GLASS_OBSERVER_CLASS)
            val cachedField = findField(observerClass, "sCachedValue")
            cachedField.set(null, null)
            logger.debug("Cleared $LIQUID_GLASS_OBSERVER_CLASS.sCachedValue")
        }
    }

    private companion object {
        const val LGSI_FEATURES_CLASS = "com.lgsi.config.LgsiFeatures"
        const val LIQUID_GLASS_OBSERVER_CLASS =
            "com.android.launcher3.ZuiLiquidGlassPropertyObserver"
        const val FEATURE_ZUI_LIQUID_GLASS = "ZuiLiquidGlass"
        const val SETTING_ZUI_INTERFACE_MATERIAL = "zui_interface_material"
        // 0 = Gaussian blur, 1 = Liquid Glass, 2 = default classic blur
        const val MATERIAL_LIQUID_GLASS = 1
    }
}
