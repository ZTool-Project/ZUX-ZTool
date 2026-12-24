package com.qimian233.ztool.hook.modules.setting.aboutdevice

import android.annotation.SuppressLint
import android.content.Context
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.settings.AboutDeviceRamFormatter
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the RAM summary on the Settings "About device" page. */
// See docs/research/about_device_ram_reflection.md
@SuppressLint("PrivateApi")
class AboutDeviceRamHook : AboutDeviceSummaryHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val contextField = runCatching {
            findField(classLoader.loadClass(RAM_CLASS), "mContext")
        }.onFailure {
            logger.warn("Failed to locate RamSizePreferenceController.mContext: ${it.message}")
        }.getOrNull()

        hookSummary(
            classLoader = classLoader,
            targetClass = RAM_CLASS,
            valueKey = PreferenceKeys.ABOUT_DEVICE_INFO_RAM.name,
            hookId = "about_device_info_summary_ram",
            fieldName = "RAM"
        ) { template, controller ->
            val expansionI18n = runCatching {
                remotePreferences.getBoolean(
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N.name,
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N.default
                )
            }.getOrDefault(PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N.default)

            val expansionAuto = runCatching {
                remotePreferences.getBoolean(
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO.name,
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO.default
                )
            }.getOrDefault(PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO.default)

            val customExpansion = runCatching {
                remotePreferences.getString(
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION.name,
                    PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION.default
                )
            }.getOrNull() ?: PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION.default

            val context = controller?.let {
                runCatching { contextField?.get(it) }.getOrNull()
            } as? Context

            AboutDeviceRamFormatter.formatLazy(
                template = template,
                expansionI18nEnabled = expansionI18n,
                expansionAutoEnabled = expansionAuto,
                customExpansion = customExpansion,
                resolveMemoryMetrics = {
                    context?.let { AboutDeviceRamFormatter.readMemoryMetrics(it) }
                },
                resolveExpansion = {
                    val gbShort = context?.let {
                        AboutDeviceRamFormatter.resolveGigabyteShort(it)
                    } ?: "GB"
                    AboutDeviceRamFormatter.readSystemExpansion(
                        gbShort = gbShort,
                        getProp = AboutDeviceRamFormatter::getSystemPropertyViaReflection
                    )
                },
                formatExpansionSummary = { baseRam, expansionRam ->
                    context?.let {
                        AboutDeviceRamFormatter.formatExpansionSummaryWithContext(
                            it,
                            baseRam,
                            expansionRam
                        )
                    } ?: AboutDeviceRamFormatter.formatExpansionSummary(null, baseRam, expansionRam)
                }
            )
        }
    }

    companion object {
        private const val RAM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RamSizePreferenceController"
    }
}
