package com.qimian233.ztool.hook.base

import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface

/** Base class for system-server Hook modules; defaults target scope to [ScopeKeys.SYSTEM_SERVER]. */
abstract class SystemHookModule(
    moduleKey: BoolKey? = null
) : BaseHookModule(moduleKey, ScopeKeys.SYSTEM_SERVER) {

    @Throws(Throwable::class)
    abstract override fun handleSystemServerStarting(
        param: XposedModuleInterface.SystemServerStartingParam
    )
}
