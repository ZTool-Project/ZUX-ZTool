package com.qimian233.ztool.hook.modules.zuiui

import android.annotation.SuppressLint
import android.app.Dialog
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Restyles the button row of ZUI dialogs in every scoped app.
 *
 * Hooks `android.app.Dialog.show()` and recognises ZUI dialogs by their
 * `zui.app.*` class hierarchy. See `docs/research/zui_dialog_button_style.md`.
 */
@SuppressLint("PrivateApi")
class ZuiDialogSkinHook : AppHookModule() {

    @Volatile
    private var installed = false

    override fun getModuleName(): String = PreferenceKeys.ZUI_DIALOG_SKIN.name

    /** Seed list for readers only; see [supportsPackage]. */
    override fun getTargetPackages(): Array<String> = arrayOf(
        ScopeKeys.SETTINGS.packageName,
        ScopeKeys.SYSTEM_UI.packageName,
        ScopeKeys.LAUNCHER.packageName,
        ScopeKeys.ZUI_SAFE_CENTER.packageName,
        ScopeKeys.PACKAGE_INSTALLER.packageName
    )

    /** Membership means "the user scoped this app"; the real gate is the ZUI dialog class. */
    override fun supportsPackage(packageName: String?): Boolean = true

    /** Either visual change keeps the module alive; each one has its own switch. */
    override fun isEnabled(): Boolean = readOptions().isActive

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        // One process reports several loaded packages; the skin is a per-process concern.
        if (installed) return
        val options = readOptions()
        if (!options.isActive) return

        val show = runCatching { Dialog::class.java.getDeclaredMethod("show") }
            .onFailure { logger.error("Dialog.show() not found", it) }
            .getOrNull() ?: return
        hookWithId(show, "zui_dialog_skin") { chain ->
            val result = chain.proceed()
            val dialog = chain.thisObject as? Dialog
            if (dialog != null && isZuiDialog(dialog)) {
                runCatching { skin(dialog, options) }
                    .onFailure { logger.warn("ZUI dialog skin skipped: " + it.message) }
            }
            result
        }
        installed = true
        logger.info(
            "ZUI dialog skin installed: divider=" + options.hideDivider +
                " filled=" + options.filledButtons +
                " radius=" + options.clampedRadiusDp +
                " followSystem=" + options.followSystemColors
        )
    }

    private fun readOptions(): DialogButtonSkinOptions = runCatching {
        DialogButtonSkinApplier.readOptions(xposed.getRemotePreferences(PREFS_NAME))
    }.getOrDefault(DialogButtonSkinOptions())

    /** ZUI dialogs all extend `zui.app.a`, which in turn extends the platform [Dialog]. */
    private fun isZuiDialog(dialog: Dialog): Boolean {
        var type: Class<*>? = dialog.javaClass
        while (type != null && type != Dialog::class.java) {
            if (type.name.startsWith(ZUI_DIALOG_PACKAGE)) return true
            type = type.superclass
        }
        return false
    }

    private fun skin(dialog: Dialog, options: DialogButtonSkinOptions) {
        val window = dialog.window ?: return
        DialogButtonSkinApplier.skinStandardDialogWindow(window, options)
    }

    private companion object {
        const val ZUI_DIALOG_PACKAGE = "zui.app."
    }
}
