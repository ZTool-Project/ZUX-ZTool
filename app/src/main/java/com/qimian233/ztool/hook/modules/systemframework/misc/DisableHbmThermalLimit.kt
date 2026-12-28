package com.qimian233.ztool.hook.modules.systemframework.misc

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam

/**
 * Disables ZUI HBM thermal brightness reduction by pinning `ZuiDisplayService.pullTemperatureLocked()` to `0`.
 */
// See docs/research/fine_volume_steps_and_hbm.md
@SuppressLint("PrivateApi")
class DisableHbmThermalLimit : SystemHookModule() {

    override fun getModuleName(): String = PreferenceKeys.DISABLE_HBM_THERMAL_LIMIT.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_SERVER.packageName)

    @SuppressLint("PrivateApi")
    override fun handleSystemServerStarting(param: SystemServerStartingParam) {
        val classLoader = param.classLoader
        try {
            logger.info("Hooking ZuiDisplayService.pullTemperatureLocked")
            val method = findMethod(
                classLoader.loadClass("com.android.server.display.ZuiDisplayService"),
                "pullTemperatureLocked"
            )
            // Pin the return value to 0 (0.0°C) to bypass the quitTemperature check
            hookWithId(method, "disable_hbm_thermal_limit") { 0 }
            logger.info("Hooked ZuiDisplayService.pullTemperatureLocked [OK]")
        } catch (t: Throwable) {
            logger.error("Failed hooking ZuiDisplayService.pullTemperatureLocked", t)
        }
    }
}
