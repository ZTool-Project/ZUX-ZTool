package com.qimian233.ztool.hook.modules.setting.aboutdevice

import android.annotation.SuppressLint
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the device model summary and header title on the Settings "About device" page. */
@SuppressLint("PrivateApi")
class AboutDeviceModelHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookSummary(
            classLoader = classLoader,
            targetClass = "com.android.settings.deviceinfo.hardwareinfo.DeviceModelPreferenceController",
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name,
            hookId = "about_device_info_summary_model",
            fieldName = "model"
        )
        hookHeaderText(classLoader)
    }

    private fun hookHeaderText(classLoader: ClassLoader) {
        try {
            val updateTextMethod = classLoader
                .loadClass("com.lenovo.settings.deviceinfo.aboutphone.PadTopImgPreference")
                .getDeclaredMethod("updateText")
            hookWithId(updateTextMethod, "update_text") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) {
                    return@hookWithId result
                }
                val model = try {
                    remotePreferences.getString(PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name, "")
                } catch (_: Throwable) {
                    ""
                }
                if (!model.isNullOrBlank()) {
                    val target = chain.thisObject ?: return@hookWithId result
                    val tvPadField = findField(target.javaClass, "tvPad")
                    val view = tvPadField.get(target)
                    if (view is TextView) {
                        view.text = model
                        logger.debug("Header model text -> $model")
                    }
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook header text", t)
        }
    }

    companion object {
    }
}
