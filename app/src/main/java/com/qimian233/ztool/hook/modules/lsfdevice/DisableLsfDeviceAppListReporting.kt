package com.qimian233.ztool.hook.modules.lsfdevice

import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Disables installed-app list reporting in `com.lenovo.lsf.device` by returning empty lists
 * from `PackageManager.getInstalledPackages` and `getInstalledApplications`.
 */
// See docs/research/zui_ota_and_policy_hooks.md
@SuppressLint("PrivateApi")
class DisableLsfDeviceAppListReporting : AppHookModule() {

    override fun getModuleName(): String =
        PreferenceKeys.DISABLE_LSF_DEVICE_APP_LIST_REPORTING.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.LENOVO_DEVICE_SERVICE.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        // android.app.ApplicationPackageManager is a @hide class; resolve it at runtime
        val appPmClass = try {
            Class.forName("android.app.ApplicationPackageManager")
        } catch (t: Throwable) {
            logger.error("ApplicationPackageManager not found, reporting hook not installed", t)
            return
        }

        try {
            val getInstalledPackages = findMethod(
                appPmClass,
                "getInstalledPackages",
                Int::class.javaPrimitiveType
            )
            hookWithId(getInstalledPackages, "lsf_device_report_installed_packages") { _ ->
                logger.debug("Faked empty getInstalledPackages for app-list reporting")
                ArrayList<PackageInfo>()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook getInstalledPackages", t)
        }

        try {
            val getInstalledApplications = findMethod(
                appPmClass,
                "getInstalledApplications",
                Int::class.javaPrimitiveType
            )
            hookWithId(getInstalledApplications, "lsf_device_report_installed_apps") { _ ->
                logger.debug("Faked empty getInstalledApplications for app-list reporting")
                ArrayList<ApplicationInfo>()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook getInstalledApplications", t)
        }
    }
}
