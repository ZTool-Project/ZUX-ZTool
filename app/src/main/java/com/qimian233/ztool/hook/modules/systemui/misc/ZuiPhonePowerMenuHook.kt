package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.view.LayoutInflater
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Overrides Configuration.smallestScreenWidthDp during ZuiGlobalActionsDialog.handleShow
 * to inflate the phone swipe power menu on tablets. Mutually exclusive with AospPowerMenuHook.
 */
@SuppressLint("PrivateApi")
class ZuiPhonePowerMenuHook : AppHookModule() {

    companion object {
        private const val ZUI_GLOBAL_ACTIONS_DIALOG_CLASS =
            "com.android.systemui.globalactions.ZuiGlobalActionsDialog"
        private const val ID_HANDLE_SHOW = "zui_phone_power_menu_handle_show"
        private const val ID_LAYOUT_INFLATER_FROM = "zui_phone_power_menu_layout_inflater_from"
        private const val PAD_SW_THRESHOLD_DP = 480
        private const val PHONE_SMALLEST_SCREEN_WIDTH_DP = 360
    }

    private val inZuiHandleShow = ThreadLocal.withInitial { false }

    override fun getModuleName(): String = PreferenceKeys.ZUI_PHONE_POWER_MENU.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean = super.isEnabled() && !isAospPowerMenuEnabled()

    private fun isAospPowerMenuEnabled(): Boolean = runCatching {
        remotePreferences.getBoolean(
            PreferenceKeys.AOSP_POWER_MENU.name,
            PreferenceKeys.AOSP_POWER_MENU.default
        )
    }.getOrDefault(false)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return

        val cl = param.defaultClassLoader
        try {
            val dialogClass = cl.loadClass(ZUI_GLOBAL_ACTIONS_DIALOG_CLASS)
            val handleShowMethod = findMethod(dialogClass, "handleShow")
            val rootViewField = runCatching { findField(dialogClass, "mRootView") }.getOrNull()
            val layoutInflaterFromMethod =
                findMethod(LayoutInflater::class.java, "from", Context::class.java)

            hookWithId(handleShowMethod, ID_HANDLE_SHOW) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                inZuiHandleShow.set(true)
                val result = try {
                    chain.proceed()
                } finally {
                    inZuiHandleShow.set(false)
                }
                val rootViewClass = runCatching {
                    rootViewField?.get(chain.thisObject)?.javaClass?.name
                }.getOrNull()
                logger.debug("ZuiPhonePowerMenuHook: handleShow inflated mRootView=$rootViewClass")
                result
            }

            hookWithId(layoutInflaterFromMethod, ID_LAYOUT_INFLATER_FROM) { chain ->
                if (inZuiHandleShow.get() != true) {
                    return@hookWithId chain.proceed()
                }
                inZuiHandleShow.set(false)
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val baseContext = chain.args[0] as? Context ?: return@hookWithId chain.proceed()
                val origSw = baseContext.resources.configuration.smallestScreenWidthDp
                if (origSw < PAD_SW_THRESHOLD_DP) {
                    return@hookWithId chain.proceed()
                }
                try {
                    val phoneConfig = Configuration(baseContext.resources.configuration).apply {
                        smallestScreenWidthDp = PHONE_SMALLEST_SCREEN_WIDTH_DP
                    }
                    val phoneContext = baseContext.createConfigurationContext(phoneConfig)
                    logger.debug(
                        "ZuiPhonePowerMenuHook: overriding smallestScreenWidthDp $origSw -> $PHONE_SMALLEST_SCREEN_WIDTH_DP"
                    )
                    chain.proceed(arrayOf(phoneContext))
                } catch (t: Throwable) {
                    logger.error("ZuiPhonePowerMenuHook: createConfigurationContext failed", t)
                    chain.proceed()
                }
            }

            logger.info("ZuiPhonePowerMenuHook installed")
        } catch (t: Throwable) {
            logger.error("ZuiPhonePowerMenuHook: hook installation failed", t)
        }
    }
}
