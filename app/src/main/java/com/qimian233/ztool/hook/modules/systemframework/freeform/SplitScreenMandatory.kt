package com.qimian233.ztool.hook.modules.systemframework.freeform

import android.annotation.SuppressLint
import android.os.Build
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import io.github.libxposed.api.XposedModuleInterface
import java.util.HashMap

/**
 * Legacy forced split-screen blacklist hook via `OneModeService.initLocalBlackList`.
 * Retired on Android 17+ (> API 36); `OneModeService` was already removed in ZUXOS 2.0+.
 */
@SuppressLint("PrivateApi")
class SplitScreenMandatory : SystemHookModule() {
    override fun getModuleName(): String = PreferenceKeys.SPLIT_SCREEN_MANDATORY.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.SYSTEM_SERVER.packageName)

    override fun handleSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) {
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.BAKLAVA) {
            logger.info("SplitScreenMandatory skipped on API ${Build.VERSION.SDK_INT} (> 36)")
            return
        }
        val classLoader = param.classLoader
        val oneModeServiceClass = LEGACY_ONE_MODE_SERVICES.firstNotNullOfOrNull { className ->
            runCatching { classLoader.loadClass(className) }.getOrNull()
        }
        if (oneModeServiceClass == null) {
            logger.error("OneModeService absent from system_server; split screen blacklist hook skipped")
            return
        }

        val initBlackList = runCatching {
            findMethod(oneModeServiceClass, "initLocalBlackList")
        }.getOrNull()
        val localMapField = runCatching {
            findField(oneModeServiceClass, "mLocalmap")
        }.getOrNull()
        if (initBlackList == null || localMapField == null) {
            logger.error("OneModeService has no initLocalBlackList/mLocalmap; split screen blacklist hook skipped")
            return
        }

        hookWithId(initBlackList, "hook_50") { chain ->
            if (!isEnabled()) {
                return@hookWithId chain.proceed()
            }
            val localMap = localMapField.get(chain.thisObject) as? HashMap<*, *>
            if (localMap != null) {
                localMap.clear()
                logger.debug("Successfully cleared split screen blacklist")
            }
            null
        }

        logger.info("Successfully hooked OneModeService.initLocalBlackList")
    }

    companion object {
        // ZUXOS 2.0 and older shipped OneModeService in system_server; ZUXOS 2.5 no longer does
        private val LEGACY_ONE_MODE_SERVICES = listOf("com.android.server.wm.OneModeService")
    }
}
