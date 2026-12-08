package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.view.View
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Redirects SystemUI power menu entries to AOSP GlobalActionsDialogLite.
 */
@SuppressLint("PrivateApi")
class AospPowerMenuHook : AppHookModule() {

    companion object {
        private const val GLOBAL_ACTIONS_IMPL_CLASS =
            "com.android.systemui.globalactions.GlobalActionsImpl"
        private const val GLOBAL_ACTIONS_MANAGER_CLASS =
            $$"com.android.systemui.plugins.GlobalActions$GlobalActionsManager"
        private const val CUSTOM_FOOTER_BINDER_CLASS =
            "com.android.systemui.qs.footer.ui.binder.CustomFooterActionsViewBinder"
        private const val CUSTOM_ICON_HOLDER_CLASS =
            "com.android.systemui.qs.footer.ui.binder.CustomIconButtonViewHolder"
        private const val FOOTER_BUTTON_VM_CLASS =
            "com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel"
        private const val POWER_ACTION_VM_CLASS =
            $$"com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel$PowerActionViewModel"
        private const val EXPANDABLE_CLASS = "com.android.systemui.animation.Expandable"
        private const val EXPANDABLE_COMPANION_CLASS =
            $$"com.android.systemui.animation.Expandable$Companion"
        private const val FUNCTION1_CLASS = "kotlin.jvm.functions.Function1"
        private const val ID_SHOW_ZUI_GLOBAL_ACTIONS =
            "aosp_power_menu_show_zui_global_actions"
        private const val ID_FOOTER_BIND_BUTTON =
            "aosp_power_menu_footer_bind_button"
    }

    override fun getModuleName(): String = PreferenceKeys.AOSP_POWER_MENU.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean = super.isEnabled() && !isZuiPhonePowerMenuEnabled()

    private fun isZuiPhonePowerMenuEnabled(): Boolean = runCatching {
        remotePreferences.getBoolean(
            PreferenceKeys.ZUI_PHONE_POWER_MENU.name,
            PreferenceKeys.ZUI_PHONE_POWER_MENU.default
        )
    }.getOrDefault(false)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return

        val cl = param.defaultClassLoader

        try {
            val globalActionsImplClass = cl.loadClass(GLOBAL_ACTIONS_IMPL_CLASS)
            val managerClass = cl.loadClass(GLOBAL_ACTIONS_MANAGER_CLASS)
            val showZuiMethod =
                findMethod(globalActionsImplClass, "showZuiGlobalActions", managerClass)
            val redirectMethod = try {
                findMethod(globalActionsImplClass, "showOrHideGlobalActions", managerClass)
            } catch (_: NoSuchMethodException) {
                findMethod(globalActionsImplClass, "showGlobalActions", managerClass)
            }

            hookWithId(showZuiMethod, ID_SHOW_ZUI_GLOBAL_ACTIONS) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                try {
                    redirectMethod.invoke(chain.thisObject, chain.args[0])
                    logger.debug("AospPowerMenuHook: redirected showZuiGlobalActions to AOSP GlobalActionsDialogLite")
                    null
                } catch (t: Throwable) {
                    logger.error("AospPowerMenuHook: redirect showZuiGlobalActions failed", t)
                    chain.proceed()
                }
            }
            logger.info("AospPowerMenuHook installed for GlobalActionsImpl.showZuiGlobalActions")
        } catch (t: Throwable) {
            logger.error("AospPowerMenuHook: hook GlobalActionsImpl.showZuiGlobalActions failed", t)
        }

        try {
            val binderClass = cl.loadClass(CUSTOM_FOOTER_BINDER_CLASS)
            val holderClass = cl.loadClass(CUSTOM_ICON_HOLDER_CLASS)
            val buttonVmClass = cl.loadClass(FOOTER_BUTTON_VM_CLASS)
            val powerActionVmClass = cl.loadClass(POWER_ACTION_VM_CLASS)

            val bindButtonMethod =
                findMethod(binderClass, "bindButton", holderClass, buttonVmClass)
            val holderViewField = findField(holderClass, "view")
            val getOnClickMethod = findMethod(buttonVmClass, "getOnClick")
            val function1InvokeMethod =
                findMethod(cl.loadClass(FUNCTION1_CLASS), "invoke", Any::class.java)

            var fromViewMethod: Method? = null
            var fromViewReceiver: Any? = null
            try {
                val companionClass = cl.loadClass(EXPANDABLE_COMPANION_CLASS)
                val candidate = findMethod(companionClass, "fromView", View::class.java)
                if (Modifier.isStatic(candidate.modifiers)) {
                    fromViewMethod = candidate
                } else {
                    val expandableClass = cl.loadClass(EXPANDABLE_CLASS)
                    fromViewReceiver = findField(expandableClass, "Companion").get(null)
                    fromViewMethod = candidate
                }
            } catch (t: Throwable) {
                logger.warn(
                    "AospPowerMenuHook: Expandable.Companion.fromView unavailable: ${t.message}"
                )
            }

            hookWithId(bindButtonMethod, ID_FOOTER_BIND_BUTTON) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) {
                    return@hookWithId result
                }
                val holder = chain.args[0] ?: return@hookWithId result
                val viewModel = chain.args[1] ?: return@hookWithId result
                if (!powerActionVmClass.isInstance(viewModel)) {
                    return@hookWithId result
                }
                val buttonView = holderViewField.get(holder) as? View ?: return@hookWithId result
                val onClickFn = getOnClickMethod.invoke(viewModel) ?: return@hookWithId result

                buttonView.setOnClickListener { clickedView ->
                    val expandable = try {
                        fromViewMethod?.invoke(fromViewReceiver, clickedView)
                    } catch (t: Throwable) {
                        logger.warn(
                            "AospPowerMenuHook: Expandable.fromView failed: ${t.message}"
                        )
                        null
                    }
                    try {
                        function1InvokeMethod.invoke(onClickFn, expandable)
                    } catch (t: Throwable) {
                        logger.error(
                            "AospPowerMenuHook: footer power onClick invoke failed",
                            t
                        )
                    }
                }
                logger.debug("AospPowerMenuHook: rebound QS footer power button to AOSP GlobalActionsDialogLite")
                result
            }
            logger.info("AospPowerMenuHook installed for CustomFooterActionsViewBinder.bindButton")
        } catch (t: Throwable) {
            logger.error("AospPowerMenuHook: hook CustomFooterActionsViewBinder.bindButton failed", t)
        }
    }
}
