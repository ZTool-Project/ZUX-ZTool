package com.qimian233.ztool.hook.base

import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.Scope
import io.github.libxposed.api.XposedModuleInterface

/** Base class for app-scope Hook modules; subclasses implement [handleLoadPackage]. */
abstract class AppHookModule(
    moduleKey: BoolKey? = null,
    vararg targetScopes: Scope
) : BaseHookModule(moduleKey, *targetScopes) {

    @Throws(Throwable::class)
    abstract override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam)
}
