package com.qimian233.ztool.hook.modules.packageinstaller

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DialogFragment
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.modules.zuiui.DialogButtonSkinApplier
import com.qimian233.ztool.hook.modules.zuiui.DialogButtonSkinOptions
import com.qimian233.ztool.hook.modules.zuiui.DialogButtonSkinPolicy
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Applies ZUI dialog button pill styling to Lenovo OEM PackageInstaller surfaces.
 *
 * Covers the `*Extra` install activities, `mChoicePanel`, custom uninstall dialog,
 * recovery alert activity, and safe-center intro page using shared [DialogButtonSkinPolicy].
 */
@SuppressLint("PrivateApi", "DiscouragedApi")
class PackageInstallerButtonSkinHook : AppHookModule() {

    @Volatile
    private var installed = false

    override fun getModuleName(): String = PreferenceKeys.ZUI_DIALOG_SKIN.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.PACKAGE_INSTALLER.packageName)

    override fun isEnabled(): Boolean = readOptions().isActive

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (installed) return
        val options = readOptions()
        if (!options.isActive) return

        val loader = param.defaultClassLoader
        installActivityExtraHooks(loader, options)
        installInstallingHooks(loader, options)
        installSimpleInitViewHook(
            loader = loader,
            className = CLASS_INSTALL_SUCCESS_EXTRA,
            hookId = "pi_btn_skin_success_init",
            panelEntryName = "buttons_success_panel",
            options = options
        )
        installSimpleInitViewHook(
            loader = loader,
            className = CLASS_INSTALL_FAILED_EXTRA,
            hookId = "pi_btn_skin_failed_init",
            panelEntryName = "buttons_fail_panel",
            options = options
        )
        installUninstallDialogHook(loader, options)
        installRecoveryDialogHook(loader, options)
        installSafeCenterIntroHook(loader, options)
        if (currentInitHookCount == 0) {
            logger.error("No supported PackageInstaller button skin target found")
            return
        }
        installed = true
        logger.info("PackageInstaller button skin installed")
    }

    private fun readOptions(): DialogButtonSkinOptions = runCatching {
        DialogButtonSkinApplier.readOptions(xposed.getRemotePreferences(PREFS_NAME))
    }.getOrDefault(DialogButtonSkinOptions())

    private fun installActivityExtraHooks(loader: ClassLoader, options: DialogButtonSkinOptions) {
        runCatching {
            val cls = loader.loadClass(CLASS_ACTIVITY_EXTRA)
            val targets = listOf(
                findMethod(cls, "extraView", Intent::class.java) to "pi_btn_skin_extra_view",
                findMethod(cls, "loadNextView") to "pi_btn_skin_load_next",
                findMethod(cls, "loadCleanView") to "pi_btn_skin_load_clean",
                findMethod(cls, "showResultIfFinish") to "pi_btn_skin_show_result",
                findMethod(cls, "refreshSafeInstallView", ViewGroup::class.java) to
                    "pi_btn_skin_refresh_safe"
            )
            for ((method, id) in targets) {
                hookWithId(method, id) { chain ->
                    val result = chain.proceed()
                    val activity = chain.thisObject as? Activity
                    if (activity != null) {
                        runCatching { skinActivityExtra(activity, options) }
                            .onFailure { logger.warn("PackageInstallerExtra skin skipped: ${it.message}") }
                    }
                    result
                }
            }
        }.onFailure {
            logger.warn("PackageInstallerActivityExtra skin hooks unavailable: ${it.message}")
        }
    }

    private fun installInstallingHooks(loader: ClassLoader, options: DialogButtonSkinOptions) {
        runCatching {
            val cls = loader.loadClass(CLASS_INSTALL_INSTALLING_EXTRA)
            val targets = listOf(
                findMethod(cls, "initView") to "pi_btn_skin_installing_init",
                findMethod(cls, "onResume") to "pi_btn_skin_installing_resume"
            )
            for ((method, id) in targets) {
                hookWithId(method, id) { chain ->
                    val result = chain.proceed()
                    val activity = chain.thisObject as? Activity
                    if (activity != null) {
                        runCatching {
                            skinActivityButtonPanel(activity, "buttons_panel", options)
                        }.onFailure {
                            logger.warn("InstallInstallingExtra skin skipped: ${it.message}")
                        }
                    }
                    result
                }
            }
        }.onFailure {
            logger.warn("InstallInstallingExtra skin hooks unavailable: ${it.message}")
        }
    }

    private fun installSimpleInitViewHook(
        loader: ClassLoader,
        className: String,
        hookId: String,
        panelEntryName: String,
        options: DialogButtonSkinOptions
    ) {
        runCatching {
            val cls = loader.loadClass(className)
            val initView = findMethod(cls, "initView")
            hookWithId(initView, hookId) { chain ->
                val result = chain.proceed()
                val activity = chain.thisObject as? Activity
                if (activity != null) {
                    runCatching { skinActivityButtonPanel(activity, panelEntryName, options) }
                        .onFailure { logger.warn("$className skin skipped: ${it.message}") }
                }
                result
            }
        }.onFailure {
            logger.warn("$className skin hook unavailable: ${it.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun installUninstallDialogHook(loader: ClassLoader, options: DialogButtonSkinOptions) {
        runCatching {
            val cls = loader.loadClass(CLASS_UNINSTALL_DIALOG_FRAGMENT)
            val onStart = findMethod(cls, "onStart")
            hookWithId(onStart, "pi_btn_skin_uninstall_start") { chain ->
                val result = chain.proceed()
                val fragment = chain.thisObject as? DialogFragment
                val window = fragment?.dialog?.window
                if (window != null) {
                    runCatching {
                        val context = window.context
                        val buttonViewId = context.resources.getIdentifier(
                            "button_view",
                            "id",
                            context.packageName
                        )
                        if (buttonViewId != 0) {
                            val buttonView = window.findViewById<View>(buttonViewId) as? ViewGroup
                            if (buttonView != null) {
                                if (options.hideDivider) {
                                    DialogButtonSkinApplier.hidePrecedingSeparator(buttonView)
                                }
                                if (options.filledButtons) {
                                    applyPackageInstallerButtons(
                                        container = buttonView,
                                        options = options,
                                        spec = DialogButtonSkinPolicy.UNINSTALL_DIALOG_BAR_SPEC
                                    )
                                }
                            }
                        }
                    }.onFailure {
                        logger.warn("UninstallAlertDialogFragment skin skipped: ${it.message}")
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("UninstallAlertDialogFragment skin hook unavailable: ${it.message}")
        }
    }

    private fun installRecoveryDialogHook(loader: ClassLoader, options: DialogButtonSkinOptions) {
        runCatching {
            val cls = loader.loadClass(CLASS_RECOVERY_ALERT_ACTIVITY)
            val onCreate = findMethod(cls, "onCreate", Bundle::class.java)
            hookWithId(onCreate, "pi_btn_skin_recovery_create") { chain ->
                val result = chain.proceed()
                val activity = chain.thisObject as? Activity
                if (activity != null) {
                    runCatching {
                        DialogButtonSkinApplier.skinStandardDialogWindow(activity.window, options)
                    }.onFailure {
                        logger.warn("RecoveryAlertActivityDialog skin skipped: ${it.message}")
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("RecoveryAlertActivityDialog skin hook unavailable: ${it.message}")
        }
    }

    private fun installSafeCenterIntroHook(loader: ClassLoader, options: DialogButtonSkinOptions) {
        runCatching {
            val cls = loader.loadClass(CLASS_SAFE_CENTER_INTRO_ACTIVITY)
            val onCreate = findMethod(cls, "onCreate", Bundle::class.java)
            hookWithId(onCreate, "pi_btn_skin_safecenter_intro_create") { chain ->
                val result = chain.proceed()
                val activity = chain.thisObject as? Activity
                if (activity != null) {
                    runCatching { skinSafeCenterIntro(activity, options) }
                        .onFailure { logger.warn("SafeCenterIntroduceActivity skin skipped: ${it.message}") }
                }
                result
            }
        }.onFailure {
            logger.warn("SafeCenterIntroduceActivity skin hook unavailable: ${it.message}")
        }
    }

    private fun skinActivityExtra(activity: Activity, options: DialogButtonSkinOptions) {
        val resources = activity.resources
        val pkg = activity.packageName

        if (options.hideDivider) {
            val bottomLineId = resources.getIdentifier("bottom_line", "id", pkg)
            if (bottomLineId != 0) {
                activity.findViewById<View>(bottomLineId)?.visibility = View.GONE
            }
        }

        if (!options.filledButtons) return

        val bottomPanelId = resources.getIdentifier("bottom_panel", "id", pkg)
        if (bottomPanelId != 0) {
            val bottomPanel = activity.findViewById<View>(bottomPanelId) as? ViewGroup
            val buttonRow = bottomPanel?.let(::firstViewGroupChild)
            if (buttonRow != null) {
                applyPackageInstallerButtons(
                    container = buttonRow,
                    options = options,
                    spec = DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC,
                    outerHeightContainer = bottomPanel
                )
            }
        }

        val choicePanelId = resources.getIdentifier("custom_install_choice", "id", pkg)
        if (choicePanelId != 0) {
            val choicePanel = activity.findViewById<View>(choicePanelId) as? ViewGroup
            val choiceStack = choicePanel?.let(::firstViewGroupChild)
            if (choiceStack != null) {
                applyPackageInstallerButtons(
                    container = choiceStack,
                    options = options,
                    spec = DialogButtonSkinPolicy.CHOICE_STACK_SPEC
                )
            }
        }
    }

    private fun skinActivityButtonPanel(
        activity: Activity,
        panelEntryName: String,
        options: DialogButtonSkinOptions
    ) {
        val resources = activity.resources
        val pkg = activity.packageName
        val panelId = resources.getIdentifier(panelEntryName, "id", pkg)
        if (panelId == 0) return
        val panel = activity.findViewById<View>(panelId) as? ViewGroup ?: return

        if (options.hideDivider) {
            val statusBarId = resources.getIdentifier("status_bar", "id", pkg)
            DialogButtonSkinApplier.hideHorizontalDividerInParent(panel, statusBarId)
        }
        if (options.filledButtons) {
            applyPackageInstallerButtons(
                container = panel,
                options = options,
                spec = DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC
            )
        }
    }

    private fun skinSafeCenterIntro(activity: Activity, options: DialogButtonSkinOptions) {
        val resources = activity.resources
        val pkg = activity.packageName
        val gotItId = resources.getIdentifier("got_it", "id", pkg)
        if (gotItId == 0) return
        val gotIt = activity.findViewById<View>(gotItId) ?: return
        val panel = gotIt.parent as? ViewGroup ?: return

        if (options.hideDivider) {
            DialogButtonSkinApplier.hideHorizontalDividerInParent(panel)
        }
        if (options.filledButtons) {
            applyPackageInstallerButtons(
                container = panel,
                options = options,
                spec = DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC
            )
        }
    }

    private fun applyPackageInstallerButtons(
        container: ViewGroup,
        options: DialogButtonSkinOptions,
        spec: com.qimian233.ztool.hook.modules.zuiui.DialogButtonContainerSpec,
        outerHeightContainer: ViewGroup? = null
    ) {
        val resources = container.resources
        val safeInstallId = resources.getIdentifier("safe_install", "id", container.context.packageName)
        val hasVisibleSafeInstall = safeInstallId != 0 &&
            (container.findViewById<View>(safeInstallId)?.visibility == View.VISIBLE)

        DialogButtonSkinApplier.applyContainer(
            panel = container,
            options = options,
            spec = spec,
            outerHeightContainer = outerHeightContainer
        ) { button ->
            val id = button.id
            if (id == View.NO_ID) return@applyContainer null
            val entryName = runCatching { resources.getResourceEntryName(id) }.getOrNull()
                ?: return@applyContainer null
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole(
                entryName = entryName,
                hasVisibleSafeInstallSibling = hasVisibleSafeInstall
            )
        }
    }

    private fun firstViewGroupChild(parent: ViewGroup): ViewGroup? {
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child is ViewGroup) return child
        }
        return null
    }

    private companion object {
        const val CLASS_ACTIVITY_EXTRA = "com.android.packageinstaller.PackageInstallerActivityExtra"
        const val CLASS_INSTALL_INSTALLING_EXTRA = "com.android.packageinstaller.InstallInstallingExtra"
        const val CLASS_INSTALL_SUCCESS_EXTRA = "com.android.packageinstaller.InstallSuccessExtra"
        const val CLASS_INSTALL_FAILED_EXTRA = "com.android.packageinstaller.InstallFailedExtra"
        const val CLASS_UNINSTALL_DIALOG_FRAGMENT =
            "com.android.packageinstaller.handheld.UninstallAlertDialogFragment"
        const val CLASS_RECOVERY_ALERT_ACTIVITY =
            "com.android.packageinstaller.extra.RecoveryAlertActivityDialog"
        const val CLASS_SAFE_CENTER_INTRO_ACTIVITY =
            "com.android.packageinstaller.extra.SafeCenterIntroduceActivity"
    }
}
