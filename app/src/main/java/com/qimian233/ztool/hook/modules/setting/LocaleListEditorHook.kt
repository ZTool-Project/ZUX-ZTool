package com.qimian233.ztool.hook.modules.setting

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Test hook: forces `LenovoUtils.isRowVersion` = `true` and `isPrcVersion` = `false`
 * only when called from `com.android.settings.localepicker.LocaleListEditor`.
 */
@SuppressLint("PrivateApi")
class LocaleListEditorHook : AppHookModule() {


    override fun getModuleName(): String = PreferenceKeys.ALLOW_ADD_LANGUAGE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    private fun isFromLocaleListEditor(): Boolean =
        Throwable().stackTrace.any { it.className == "com.android.settings.localepicker.LocaleListEditor" }

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val cl = param.defaultClassLoader
        try {
            val lenovoUtils = cl.loadClass("com.lenovo.common.utils.LenovoUtils")

            val isRowMethod = lenovoUtils.getDeclaredMethod("isRowVersion")
            hookWithId(isRowMethod, "locale_row_version") { chain ->
                if (isFromLocaleListEditor()) true else chain.proceed()
            }

            val isPrcMethod = lenovoUtils.getDeclaredMethod("isPrcVersion")
            hookWithId(isPrcMethod, "locale_prc_version") { chain ->
                if (isFromLocaleListEditor()) false else chain.proceed()
            }

            logger.info("LocaleListEditorHook installed: isRowVersion→true, isPrcVersion→false (LocaleListEditor only)")
        } catch (t: Throwable) {
            logger.error("LocaleListEditorHook failed", t)
        }
    }
}
