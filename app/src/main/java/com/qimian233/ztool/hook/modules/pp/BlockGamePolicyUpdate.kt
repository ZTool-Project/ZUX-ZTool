package com.qimian233.ztool.hook.modules.pp

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Blocks cloud-side game/performance policy updates in `com.zui.pp`, keeping built-in policies.
 */
// See docs/research/zui_ota_and_policy_hooks.md
@SuppressLint("PrivateApi")
class BlockGamePolicyUpdate : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.PP_BLOCK_GAME_POLICY_UPDATE.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.ZUI_PERFORMANCE.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        try {
            val receiverClass = classLoader.loadClass(
                "com.zui.performance.utils.WhatsNewBroadcastReceiver"
            )
            val onReceive = findMethod(
                receiverClass,
                "onReceive",
                android.content.Context::class.java,
                android.content.Intent::class.java
            )
            hookWithId(onReceive, "pp_game_policy_broadcast") { _ ->
                logger.debug("Blocked WhatsNewBroadcastReceiver.onReceive (game policy OTA).")
                // no-op: do not receive the cloud policy package
            }
            logger.info("Hooked WhatsNewBroadcastReceiver.onReceive")
        } catch (t: Throwable) {
            logger.error("Failed to hook WhatsNewBroadcastReceiver.onReceive", t)
        }
    }
}
