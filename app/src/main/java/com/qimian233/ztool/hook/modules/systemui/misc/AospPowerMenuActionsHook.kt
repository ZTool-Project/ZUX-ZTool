package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Adds emergency and lockdown entries to GlobalActionsDialogLite when enabled.
 */
@SuppressLint("PrivateApi")
class AospPowerMenuActionsHook : AppHookModule() {

    companion object {
        private const val GLOBAL_ACTIONS_DIALOG_LITE_CLASS =
            "com.android.systemui.globalactions.GlobalActionsDialogLite"
        private const val GLOBAL_ACTIONS_INTERACTOR_CLASS =
            "com.android.systemui.globalactions.domain.interactor.GlobalActionsInteractor"
        private const val GLOBAL_ACTIONS_REPO_CLASS =
            "com.android.systemui.globalactions.data.repository.impl.GlobalActionsRepositoryImpl"
        private const val GLOBAL_ACTION_TYPE_CLASS =
            "com.android.systemui.globalactions.shared.model.GlobalActionType"
        private const val ID_CREATE_ACTION_ITEMS =
            "aosp_power_menu_actions_create_action_items"
    }

    override fun getModuleName(): String = PreferenceKeys.AOSP_POWER_MENU_COMPLETE_ACTIONS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean {
        if (!super.isEnabled()) return false
        return try {
            remotePreferences.getBoolean(
                PreferenceKeys.AOSP_POWER_MENU.name,
                PreferenceKeys.AOSP_POWER_MENU.default
            ) && !remotePreferences.getBoolean(
                PreferenceKeys.ZUI_PHONE_POWER_MENU.name,
                PreferenceKeys.ZUI_PHONE_POWER_MENU.default
            )
        } catch (_: Throwable) {
            false
        }
    }

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return

        val cl = param.defaultClassLoader
        try {
            val dialogLiteClass = cl.loadClass(GLOBAL_ACTIONS_DIALOG_LITE_CLASS)
            val interactorClass = cl.loadClass(GLOBAL_ACTIONS_INTERACTOR_CLASS)
            val repoClass = cl.loadClass(GLOBAL_ACTIONS_REPO_CLASS)
            val actionTypeClass = cl.loadClass(GLOBAL_ACTION_TYPE_CLASS)

            val createActionItemsMethod = findMethod(dialogLiteClass, "createActionItems")
            val interactorField = findField(dialogLiteClass, "mInteractor")
            val repositoryField = findField(interactorClass, "repository")
            val possibleActionsField = findField(repoClass, "possibleGlobalActions")
            val keyMap = findField(actionTypeClass, "KEY_MAP").get(null) as? Map<*, *>
            val emergencyType = keyMap?.get("emergency")
            val lockdownType = keyMap?.get("lockdown")
            val hasTelephonyField =
                runCatching { findField(dialogLiteClass, "mHasTelephonyCalling") }.getOrNull()

            hookWithId(createActionItemsMethod, ID_CREATE_ACTION_ITEMS) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                try {
                    val dialog = chain.thisObject
                    val interactor = interactorField.get(dialog)
                    val repo = if (interactor != null) repositoryField.get(interactor) else null
                    val rawList = if (repo != null) possibleActionsField.get(repo) else null
                    @Suppress("UNCHECKED_CAST")
                    val possibleActions = rawList as? MutableList<Any?>
                    if (possibleActions != null) {
                        var addedEmergency = false
                        var addedLockdown = false
                        if (emergencyType != null && !possibleActions.contains(emergencyType)) {
                            possibleActions.add(0, emergencyType)
                            addedEmergency = true
                        }
                        if (lockdownType != null && !possibleActions.contains(lockdownType)) {
                            possibleActions.add(lockdownType)
                            addedLockdown = true
                        }
                        if (addedEmergency || addedLockdown) {
                            val hasTelephony = runCatching {
                                hasTelephonyField?.getBoolean(dialog)
                            }.getOrNull()
                            logger.debug(
                                "AospPowerMenuActionsHook: addedEmergency=$addedEmergency, " +
                                    "addedLockdown=$addedLockdown, hasTelephonyCalling=$hasTelephony, " +
                                    "totalActions=${possibleActions.size}"
                            )
                        }
                    }
                } catch (t: Throwable) {
                    logger.error("AospPowerMenuActionsHook: patch possibleGlobalActions failed", t)
                }
                chain.proceed()
            }
            logger.info("AospPowerMenuActionsHook installed for GlobalActionsDialogLite.createActionItems")
        } catch (t: Throwable) {
            logger.error("AospPowerMenuActionsHook: hook GlobalActionsDialogLite.createActionItems failed", t)
        }
    }
}
