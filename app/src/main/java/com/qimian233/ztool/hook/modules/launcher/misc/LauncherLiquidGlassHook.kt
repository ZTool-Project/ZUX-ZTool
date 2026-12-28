package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Modifier

/** Forces ZUI Launcher Liquid Glass feature flag and material setting on. */
@SuppressLint("PrivateApi")
class LauncherLiquidGlassHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_LIQUID_GLASS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookLgsiFeature(classLoader)
        hookMaterialSetting()
        hookDeviceBlacklist(classLoader)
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

    private fun hookDeviceBlacklist(classLoader: ClassLoader) {
        val module = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
            ?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_LIQUID_GLASS)
        if (module == null) {
            logger.warn("DexIndex unavailable for Liquid Glass device blacklist bypass")
            return
        }
        val blacklistClass = module.get(DexIndexConstants.Keys.LIQUID_GLASS_BLACKLIST_CLASS)
            ?.takeIf { !it.isJsonNull }
            ?.asString
            ?.takeIf { it.isNotBlank() }
        val blacklistMethod = module.get(DexIndexConstants.Keys.LIQUID_GLASS_BLACKLIST_METHOD)
            ?.takeIf { !it.isJsonNull }
            ?.asString
            ?.takeIf { it.isNotBlank() }
        if (blacklistClass == null || blacklistMethod == null) {
            logger.debug("Liquid Glass device blacklist method absent in DexIndex, skipping bypass")
            return
        }
        try {
            val targetClass = classLoader.loadClass(blacklistClass)
            val method = findMethod(targetClass, blacklistMethod)
            if (!Modifier.isStatic(method.modifiers) ||
                method.returnType != Boolean::class.javaPrimitiveType
            ) {
                logger.warn(
                    "Unexpected signature on Liquid Glass device blacklist: " +
                        "$blacklistClass#$blacklistMethod"
                )
                return
            }
            hookWithId(method, "launcher_liquid_glass_device_blacklist") { false }
            logger.info("Hooked Liquid Glass device blacklist: $blacklistClass#$blacklistMethod")
        } catch (t: Throwable) {
            logger.error(
                "Failed to hook Liquid Glass device blacklist $blacklistClass#$blacklistMethod",
                t
            )
        }
    }

    private fun clearMaterialCache(classLoader: ClassLoader) {
        try {
            val observerClass = classLoader.loadClass(LIQUID_GLASS_OBSERVER_CLASS)
            val cachedField = findField(observerClass, "sCachedValue")
            cachedField.set(null, null)
            logger.debug("Cleared $LIQUID_GLASS_OBSERVER_CLASS.sCachedValue")
        } catch (_: Throwable) {}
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
