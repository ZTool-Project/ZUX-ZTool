package com.qimian233.ztool.hook.modules.setting.aboutdevice

import com.qimian233.ztool.hook.base.AppHookModule

/** Base hook module for overriding Settings "About device" summary rows. */
abstract class AboutDeviceSummaryHookModule : AppHookModule() {
    protected fun hookSummary(
        classLoader: ClassLoader,
        targetClass: String,
        valueKey: String,
        hookId: String,
        fieldName: String
    ) {
        try {
            val method = classLoader.loadClass(targetClass).getDeclaredMethod("getSummary")
            hookWithId(method, hookId) { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val value = try {
                    remotePreferences.getString(valueKey, "")
                } catch (_: Throwable) {
                    ""
                }
                if (!value.isNullOrBlank()) {
                    logger.debug("$fieldName summary -> $value")
                    return@hookWithId value
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook $fieldName summary", t)
        }
    }
}
