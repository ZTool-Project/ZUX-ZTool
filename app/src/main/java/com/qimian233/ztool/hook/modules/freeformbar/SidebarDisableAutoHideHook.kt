package com.qimian233.ztool.hook.modules.freeformbar

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Message
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Prevents the freeform sidebar drawer from auto-collapsing after 3 seconds of inactivity. */
@SuppressLint("PrivateApi")
class SidebarDisableAutoHideHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.SIDEBAR_DISABLE_AUTO_HIDE.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.FREEFORM_SIDEBAR.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val indexedClass = DexIndexStore.string(
            xposed,
            ScopeKeys.FREEFORM_SIDEBAR.packageName,
            DexIndexConstants.ModuleKeys.SIDEBAR_DISABLE_AUTO_HIDE,
            DexIndexConstants.Keys.SIDEBAR_POPUP_HANDLER_CLASS
        )
        val candidates = listOfNotNull(indexedClass) + FALLBACK_HANDLER_CLASSES
        val handlerClass = candidates.firstNotNullOfOrNull { name ->
            runCatching { classLoader.loadClass(name) }
                .getOrNull()
                ?.takeIf { Handler::class.java.isAssignableFrom(it) }
        }
        if (handlerClass == null) {
            logger.error("Failed to locate sidebar popup handler class; candidates=$candidates")
            return
        }

        try {
            val handleMessage = findMethod(handlerClass, "handleMessage", Message::class.java)
            hookWithId(handleMessage, HOOK_ID) { chain ->
                val msg = chain.args.getOrNull(0) as? Message
                if (msg?.what == MSG_DISMISS_DRAWER && isEnabled()) {
                    logger.debug("Blocked sidebar drawer auto-hide message (what=$MSG_DISMISS_DRAWER)")
                    return@hookWithId null
                }
                chain.proceed()
            }
            logger.info("SidebarDisableAutoHideHook installed on ${handlerClass.name}")
        } catch (t: Throwable) {
            logger.error("Failed to hook ${handlerClass.name}.handleMessage", t)
        }
    }

    private companion object {
        const val HOOK_ID = "sidebar_disable_auto_hide"
        const val MSG_DISMISS_DRAWER = 2
        val FALLBACK_HANDLER_CLASSES = listOf(
            $$"com.zui.freeform.sidebar.FloatService$ShowPopupWindowHandler",
            $$"com.zui.freeform.sidebar.FloatService$G"
        )
    }
}
