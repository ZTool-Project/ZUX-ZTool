package com.qimian233.ztool.hook.modules.lsfdevice

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Disables SDAC activation registration and its keep-alive alarm loop in `com.tblenovo.tabpushout`.
 */
// See docs/research/zui_ota_and_policy_hooks.md
@SuppressLint("PrivateApi")
class DisableTabPushoutSdacRegister : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.DISABLE_TAB_PUSHOUT_SDAC.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.TAB_PUSHOUT.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        try {
            val pushReceiverClass = classLoader.loadClass(
                "com.lenovo.lsf.push.receiver.PushReceiver"
            )
            val onReceive = findMethod(
                pushReceiverClass, "onReceive",
                android.content.Context::class.java, android.content.Intent::class.java
            )
            hookWithId(onReceive, "tab_pushout_push_receiver") { chain ->
                val action = (chain.args[1] as? android.content.Intent)?.action
                logger.debug("Blocked PushReceiver.onReceive, action=$action")
                // no-op: swallow keep-alive triggers
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook PushReceiver", t)
        }

        try {
            val upgradeReceiverClass = classLoader.loadClass(
                "com.lenovo.lsf.upgrade.UpgradeReceiver"
            )
            val onReceive = findMethod(
                upgradeReceiverClass, "onReceive",
                android.content.Context::class.java, android.content.Intent::class.java
            )
            hookWithId(onReceive, "tab_pushout_upgrade_receiver") { chain ->
                val action = (chain.args[1] as? android.content.Intent)?.action
                logger.debug("Blocked UpgradeReceiver.onReceive, action=$action")
                // no-op: swallow the 15-minute SDAC alarm
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook UpgradeReceiver", t)
        }
    }
}
