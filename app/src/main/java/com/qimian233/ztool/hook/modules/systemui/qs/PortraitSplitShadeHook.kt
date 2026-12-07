package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.res.Resources
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/** Test hook forcing SystemUI's split-shade boolean resource to true. */
class PortraitSplitShadeHook : AppHookModule() {

    companion object {
        private const val RES_NAME_SPLIT_SHADE = "config_use_split_notification_shade"
        private const val OVERRIDE_VALUE = true
        private const val HOOK_ID = "portrait_split_shade_res_bool"
    }

    @Volatile
    private var cachedResId = 0

    override fun getModuleName(): String = PreferenceKeys.TEST_HOOK.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    @SuppressLint("DiscouragedApi")
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val getBooleanMethod = findMethod(
            Resources::class.java,
            "getBoolean",
            Int::class.javaPrimitiveType
        )

        hookWithId(getBooleanMethod, HOOK_ID) { chain ->
            val id = chain.args[0] as Int
            var targetId = cachedResId
            val res = chain.thisObject as? Resources
            if (targetId == 0 && (id ushr 24) != 0x01 && res != null) {
                val resolved = res.getIdentifier(
                    RES_NAME_SPLIT_SHADE,
                    "bool",
                    ScopeKeys.SYSTEM_UI.packageName
                )
                if (resolved != 0) {
                    cachedResId = resolved
                    targetId = resolved
                    logger.info("Resolved $RES_NAME_SPLIT_SHADE = 0x${resolved.toString(16)}")
                }
            }

            if (targetId != 0 && id == targetId && res != null) {
                val matchesPackage = runCatching {
                    res.getResourcePackageName(id) == ScopeKeys.SYSTEM_UI.packageName
                }.getOrDefault(false)
                if (matchesPackage) {
                    logger.trace("Overriding $RES_NAME_SPLIT_SHADE -> $OVERRIDE_VALUE")
                    return@hookWithId OVERRIDE_VALUE
                }
            }

            chain.proceed()
        }

        logger.info("PortraitSplitShadeHook installed")
    }
}
