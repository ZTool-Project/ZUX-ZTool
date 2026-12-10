package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the Android version summary on the Settings "About device" page. */
class AboutDeviceAndroidVersionHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        hookSummary(
            classLoader = param.defaultClassLoader,
            targetClass = ANDROID_VERSION_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION.name,
            hookId = "about_device_info_summary_android_version",
            fieldName = "android_version"
        )
    }

    companion object {
        private const val ANDROID_VERSION_CLASS =
            "com.lenovo.settings.deviceinfo.controller.FirmwareVersionPreferenceController"
    }
}
