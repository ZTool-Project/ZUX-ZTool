package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Forces SystemUI's ScreenRecordTile onto the AOSP screen recording path via CTS/GTS gating.
 */
// See docs/research/systemui_screenrecord_and_screenshot_android17.md
@SuppressLint("PrivateApi")
class AospScreenRecordHook : AppHookModule() {

    companion object {
        private const val XSYSTEM_UTIL_CLASS = "com.android.systemui.utils.XSystemUtil"
        private const val SCREEN_RECORD_TILE_CLASS = "com.android.systemui.qs.tiles.ScreenRecordTile"
        private const val SCREEN_RECORD_TILE_INNER_PREFIX = $$"com.android.systemui.qs.tiles.ScreenRecordTile$"
        private const val ID_IS_CTS_GTS_TEST = "aosp_screen_record_is_cts_gts_test"
        private const val MAX_CALLER_SCAN_DEPTH = 16
    }

    override fun getModuleName(): String = PreferenceKeys.AOSP_SCREEN_RECORD.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return

        val cl = param.defaultClassLoader
        try {
            val xSystemUtilClass = cl.loadClass(XSYSTEM_UTIL_CLASS)
            val isCtsGtsMethod = findMethod(xSystemUtilClass, "isCTSGTSTest")
            hookWithId(isCtsGtsMethod, ID_IS_CTS_GTS_TEST) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val isFromScreenRecordTile = try {
                    val stackTrace = Throwable().stackTrace
                    val limit = minOf(stackTrace.size, MAX_CALLER_SCAN_DEPTH)
                    var matched = false
                    for (i in 0 until limit) {
                        val className = stackTrace[i].className
                        if (className == SCREEN_RECORD_TILE_CLASS ||
                            className.startsWith(SCREEN_RECORD_TILE_INNER_PREFIX)
                        ) {
                            matched = true
                            break
                        }
                    }
                    matched
                } catch (t: Throwable) {
                    logger.error("AospScreenRecordHook: stack inspection failed", t)
                    false
                }
                if (isFromScreenRecordTile) {
                    logger.debug("AospScreenRecordHook: returning true for ScreenRecordTile")
                    true
                } else {
                    chain.proceed()
                }
            }
            logger.info("AospScreenRecordHook installed for XSystemUtil.isCTSGTSTest")
        } catch (t: Throwable) {
            logger.error("AospScreenRecordHook: hook XSystemUtil.isCTSGTSTest failed", t)
        }
    }
}
