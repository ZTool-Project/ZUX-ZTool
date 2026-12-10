package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the ROM storage summary on the Settings "About device" page. */
class AboutDeviceRomHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        hookSummary(
            classLoader = param.defaultClassLoader,
            targetClass = ROM_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_ROM.name,
            hookId = "about_device_info_summary_rom",
            fieldName = "ROM"
        )
    }

    companion object {
        private const val ROM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RomSizePreferenceController"
    }
}
