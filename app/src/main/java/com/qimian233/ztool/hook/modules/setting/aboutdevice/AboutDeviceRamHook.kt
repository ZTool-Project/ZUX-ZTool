package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the RAM summary on the Settings "About device" page. */
class AboutDeviceRamHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        hookSummary(
            classLoader = param.defaultClassLoader,
            targetClass = RAM_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_RAM.name,
            hookId = "about_device_info_summary_ram",
            fieldName = "RAM"
        )
    }

    companion object {
        private const val RAM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RamSizePreferenceController"
    }
}
