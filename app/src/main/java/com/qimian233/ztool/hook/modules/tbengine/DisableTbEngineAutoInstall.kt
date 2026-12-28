package com.qimian233.ztool.hook.modules.tbengine

import android.annotation.SuppressLint
import android.content.Context
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Disables automatic A/B and Recovery OTA installation plus nightly auto-install in
 * `com.lenovo.tbengine`. Also blocks manual reboot-install via `RecoverySystem.installPackage`.
 */
// See docs/research/tbengine_hook_audit_261029.md
@SuppressLint("PrivateApi")
class DisableTbEngineAutoInstall : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.DISABLE_TB_ENGINE_AUTO_INSTALL.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.TB_ENGINE.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader

        try {
            val serviceControllerClass = classLoader.loadClass(
                "com.lenovo.tbengine.core.services.ServiceController"
            )
            val startABInstalling = findMethod(
                serviceControllerClass,
                "startABInstalling",
                Context::class.java
            )
            hookWithId(startABInstalling, "tbengine_auto_install_ab") { _ ->
                logger.debug("Blocked automatic A/B seamless install trigger.")
                // no-op: swallow automatic A/B install entry
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook ServiceController.startABInstalling", t)
        }

        try {
            val recoverySystemClass = classLoader.loadClass("android.os.RecoverySystem")
            val installPackage = findMethod(
                recoverySystemClass,
                "installPackage",
                Context::class.java,
                java.io.File::class.java
            )
            hookWithId(installPackage, "tbengine_auto_install_recovery") { _ ->
                logger.debug("Blocked reboot-to-recovery install.")
                // no-op: swallow reboot-to-recovery install
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook RecoverySystem.installPackage", t)
        }

        try {
            val otaPolicyClass = classLoader.loadClass(
                "com.lenovo.tbengine.core.policy.OtaPolicy"
            )
            val autoInstallSetter = findMethod(
                otaPolicyClass,
                "setmSettingNormalAutoInstall",
                Boolean::class.java
            )
            hookWithId(autoInstallSetter, "tbengine_auto_install_policy_set") { chain ->
                chain.proceed(arrayOf(false))
                logger.debug("Forced OtaPolicy.mSettingNormalAutoInstall to false.")
            }
            val autoInstallGetter = findMethod(otaPolicyClass, "getmSettingNormalAutoInstall")
            hookWithId(autoInstallGetter, "tbengine_auto_install_policy_get") { _ ->
                logger.debug("Forced OtaPolicy.mSettingNormalAutoInstall read to false.")
                false
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook OtaPolicy auto install policy", t)
        }
    }
}
