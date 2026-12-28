package com.qimian233.ztool.hook.modules.setting.aboutdevice

import android.annotation.SuppressLint
import android.content.Context
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.settings.AboutDeviceRomFormatter
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the ROM storage summary on the Settings "About device" page. */
// See docs/research/about_device_rom_available_space.md
@SuppressLint("PrivateApi")
class AboutDeviceRomHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val contextField = runCatching {
            findField(classLoader.loadClass(ROM_CLASS), "mContext")
        }.onFailure {
            logger.warn("Failed to locate RomSizePreferenceController.mContext: ${it.message}")
        }.getOrNull()

        val romFilterBridge = runCatching {
            val filterClass = classLoader.loadClass(AboutDeviceRomFormatter.ROM_FILTER_CLASS)
            val ctor = filterClass.getDeclaredConstructor().apply { isAccessible = true }
            val method = findMethod(
                filterClass,
                AboutDeviceRomFormatter.GET_AVAIL_SD_METHOD,
                Context::class.java
            )
            ctor to method
        }.onFailure {
            logger.warn("Failed to locate RomFilter.getAvailSD(Context): ${it.message}")
        }.getOrNull()

        hookSummary(
            classLoader = classLoader,
            targetClass = ROM_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_ROM.name,
            hookId = "about_device_info_summary_rom",
            fieldName = "ROM"
        ) { template, controller ->
            val context = controller?.let {
                runCatching { contextField?.get(it) }.getOrNull()
            } as? Context
            AboutDeviceRomFormatter.format(
                template = template,
                resolveAvailableSpace = {
                    val targetContext = context ?: return@format null
                    val (ctor, method) = romFilterBridge ?: return@format null
                    runCatching {
                        (method.invoke(ctor.newInstance(), targetContext) as? String)
                            ?.takeIf { it.isNotEmpty() }
                    }.onFailure {
                        logger.warn("Failed to invoke RomFilter.getAvailSD(Context): ${it.message}")
                    }.getOrNull()
                },
                resolveAvailableSpaceI18n = { avail ->
                    context?.let { AboutDeviceRomFormatter.formatAvailableSpaceI18n(it, avail) }
                        ?: avail
                }
            )
        }
    }

    companion object {
        private const val ROM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RomSizePreferenceController"
    }
}
