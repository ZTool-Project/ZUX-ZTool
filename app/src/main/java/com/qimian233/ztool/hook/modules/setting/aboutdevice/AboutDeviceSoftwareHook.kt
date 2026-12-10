package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the software version summary on the Settings "About device" page. */
class AboutDeviceSoftwareHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        hookSummary(
            classLoader = param.defaultClassLoader,
            targetClass = SOFTWARE_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE.name,
            hookId = "about_device_info_summary_software",
            fieldName = "software"
        )
    }

    companion object {
        private const val SOFTWARE_CLASS =
            "com.android.settings.deviceinfo.BuildNumberPreferenceController"
    }
}
