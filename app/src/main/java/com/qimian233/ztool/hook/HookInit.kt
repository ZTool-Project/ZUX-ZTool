package com.qimian233.ztool.hook

import android.os.Build
import com.qimian233.ztool.hook.base.HookHealthReporter
import com.qimian233.ztool.hook.base.HookManager
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * ZTool libxposed module entry point dispatching lifecycle callbacks through [HookManager].
 */
class HookInit : XposedModule() {

    companion object {
        private const val TAG = "ZToolXposedModuleInit"

        @Volatile
        private var instance: HookInit? = null

        fun getInstance(): HookInit? = instance

        fun getXposedInterface(): XposedInterface? = instance
    }

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        instance = this

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                HiddenApiBypass.addHiddenApiExemptions("")
            } catch (t: Throwable) {
                log(6, TAG, "HiddenApiBypass initialization failed", t)
            }
        }

        HookManager.initialize(this, param.processName)
        log(4, TAG, "ZTool Hook module loaded, process: " + param.processName)
    }

    override fun onPackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        HookManager.handlePackageLoaded(param)
    }

    override fun onSystemServerStarting(
        param: XposedModuleInterface.SystemServerStartingParam
    ) {
        log(4, TAG, "System server starting, dispatching system-scope hooks")
        HookManager.handleSystemServerStarting(param)
    }

    override fun onHotReloading(param: XposedModuleInterface.HotReloadingParam): Boolean {
        // Shut down the old generation's background reporter so its thread cannot pin this classloader.
        HookHealthReporter.shutdown()
        // Framework-created lifecycle params are classloader-neutral and bridge across generations.
        param.setSavedInstanceState(
            arrayOf(
                HookManager.getSavedPackageParams(),
                HookManager.getSavedSystemServerParam(),
                HookManager.getProcessName()
            )
        )
        log(
            4,
            TAG,
            "Hot reload requested, saved lifecycle params: " +
                HookManager.getSavedPackageParams().size +
                " packages, reload accepted"
        )
        return true
    }

    @Suppress("UNCHECKED_CAST")
    override fun onHotReloaded(param: XposedModuleInterface.HotReloadedParam) {
        instance = this
        val saved = param.savedInstanceState
        if (saved is Array<*>) {
            val packages = saved.getOrNull(0)
                as? List<XposedModuleInterface.PackageLoadedParam>
            val systemServer = saved.getOrNull(1)
                as? XposedModuleInterface.SystemServerStartingParam
            val processName = saved.getOrNull(2) as? String
            HookManager.restoreLifecycleParams(packages, systemServer, processName)
        }
        log(4, TAG, "Hot reload complete, re-registering modules and replaying hook installation")
        HookManager.reinitializeForHotReload(this)
        HookManager.replayAllHooks()
        param.oldHookHandles.forEach(XposedInterface.HookHandle::unhook)
        log(4, TAG, "Hot reload cleanup complete, unhooked old hooks: " + param.oldHookHandles.size)
    }
}
