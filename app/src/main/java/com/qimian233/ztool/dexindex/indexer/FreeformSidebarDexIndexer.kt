package com.qimian233.ztool.dexindex.indexer

import android.content.Context
import android.util.Log
import com.google.gson.JsonObject
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.dexindex.base.DexIndexer
import org.luckypray.dexkit.DexKitBridge

/** Offline DexKit indexer for `com.zui.freeform.sidebar`. */
class FreeformSidebarDexIndexer : DexIndexer {

    override val scopePackage: String = ScopeKeys.FREEFORM_SIDEBAR.packageName

    override fun index(bridge: DexKitBridge, context: Context): JsonObject = JsonObject().apply {
        add(DexIndexConstants.ModuleKeys.SIDEBAR_DISABLE_AUTO_HIDE, indexDisableAutoHide(bridge))
    }

    private fun indexDisableAutoHide(bridge: DexKitBridge): JsonObject {
        val out = JsonObject()
        try {
            val candidates = bridge.findMethod {
                searchPackages(scopePackage)
                matcher {
                    name = "handleMessage"
                    paramTypes("android.os.Message")
                    returnType = "void"
                }
            }.mapNotNull { md ->
                val cls = md.declaredClass ?: return@mapNotNull null
                if (!cls.name.startsWith("$FLOAT_SERVICE_CLASS$")) return@mapNotNull null
                if (cls.superClass?.name != "android.os.Handler") return@mapNotNull null
                if (md.invokes.any { it.name == "setImageAlpha" }) return@mapNotNull null
                val hostVoidTargets = md.invokes.filter { invoked ->
                    invoked.declaredClassName == FLOAT_SERVICE_CLASS &&
                        invoked.returnTypeName == "void" &&
                        (invoked.paramTypeNames.isEmpty() ||
                            invoked.paramTypeNames == listOf(FLOAT_SERVICE_CLASS))
                }.map { it.name }.distinct()
                if (hostVoidTargets.size >= 2) cls else null
            }.distinctBy { it.name }

            val handlerClass = when (candidates.size) {
                1 -> candidates[0]
                in 2..Int.MAX_VALUE -> candidates.firstOrNull {
                    it.name == "$FLOAT_SERVICE_CLASS\$ShowPopupWindowHandler"
                }
                else -> null
            }
            if (handlerClass != null) {
                out.addProperty(
                    DexIndexConstants.Keys.SIDEBAR_POPUP_HANDLER_CLASS,
                    handlerClass.name
                )
                Log.i(TAG, "SidebarDisableAutoHideHook: handler class = ${handlerClass.name}")
            } else {
                Log.w(TAG, "SidebarDisableAutoHideHook: handler discovery matched ${candidates.size} candidates")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "SidebarDisableAutoHideHook: handler discovery failed", t)
        }
        return out
    }

    private companion object {
        const val TAG = "FreeformSidebarDexIndexer"
        const val FLOAT_SERVICE_CLASS = "com.zui.freeform.sidebar.FloatService"
    }
}
