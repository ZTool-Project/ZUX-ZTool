package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the CPU info summary on the Settings "About device" page. */
class AboutDeviceCpuHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        hookSummary(
            classLoader = param.defaultClassLoader,
            targetClass = CPU_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_CPU.name,
            hookId = "about_device_info_summary_cpu",
            fieldName = "CPU"
        )
    }

    companion object {
        private const val CPU_CLASS =
            "com.lenovo.settings.deviceinfo.controller.CpuInfoDisplayPreferenceController"
    }
}
