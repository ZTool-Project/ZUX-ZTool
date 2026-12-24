package com.qimian233.ztool.hook.modules.ota

import android.annotation.SuppressLint
import android.app.Dialog
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Dismisses `NightConfrimDialog` immediately to prevent silent night OTA auto-installation.
 * Intentional reboots via `InstallConfirmDialog` remain unaffected.
 */
// See docs/research/zui_ota_and_policy_hooks.md
@SuppressLint("PrivateApi")
class BlockOtaInstallDialog : AppHookModule() {

    override fun getModuleName(): String = "block_ota_install_dialog"

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.OTA.packageName)

    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val cl: ClassLoader = param.defaultClassLoader
        try {
            val nightDialogClass: Class<*> = cl.loadClass(
                "com.lenovo.row.ota.core.d.ui.NightConfrimDialog"
            )
            val showMethod = findMethod(nightDialogClass, "show")
            hookWithId(showMethod, "show") {  chain ->
                logger.debug("Blocked NightConfrimDialog to prevent night auto-install setup")
                val dialog = chain.thisObject as Dialog
                dialog.dismiss()
                // Do not proceed — dialog must not stay visible
            }
        } catch (e: Exception) {
            logger.error("Failed to hook NightConfrimDialog.show", e)
        }
    }
}
