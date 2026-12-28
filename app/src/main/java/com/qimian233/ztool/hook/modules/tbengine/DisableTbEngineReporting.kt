package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.net.Uri
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Disables UE analytics, UPS push receipts, and push registration reporting in `com.lenovo.tbengine`.
 */
// See docs/research/tbengine_hook_audit_261029.md
@SuppressLint("PrivateApi")
class DisableTbEngineReporting : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.DISABLE_TB_ENGINE_REPORTING.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.TB_ENGINE.packageName)

    companion object {
        // Authorities of the two ContentProviders: UE big-data analytics + UPS push receipts
        private val BLOCKED_AUTHORITIES = setOf(
            "com.lenovo.ue.device.provider",
            "my.upsreport"
        )
    }

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        // 1. Choke-point intercept of ContentResolver.insert: swallow reporting authorities directly
        try {
            val insert = findMethod(
                ContentResolver::class.java, "insert",
                Uri::class.java, android.content.ContentValues::class.java
            )
            hookWithId(insert, "tbengine_reporting_insert") { chain ->
                val uri = chain.args[0] as? Uri
                if (uri != null && uri.authority in BLOCKED_AUTHORITIES) {
                    logger.debug("Blocked reporting insert: $uri")
                    return@hookWithId null
                }
                chain.proceed()
            }
            logger.info("Reporting ContentResolver.insert hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook ContentResolver.insert", t)
        }

        // 2. Push registration reporting: UpsApp.registToken uploads device info directly via OkHttp
        try {
            val upsAppClass = classLoader.loadClass(
                "com.lenovo.tbengine.core.ups.UpsApp"
            )
            val registToken = findMethod(upsAppClass, "registToken", String::class.java)
            hookWithId(registToken, "tbengine_reporting_register_token") { _ ->
                logger.debug("Blocked push registration reporting (UpsApp.registToken)")
                // no-op: do not upload device info
            }
            logger.info("Reporting UpsApp.registToken hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook UpsApp.registToken", t)
        }
    }
}
