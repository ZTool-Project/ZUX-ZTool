package com.qimian233.ztool.data.settings

import android.content.Context
import android.util.Log
import com.qimian233.ztool.data.keys.ScopeKeys
import dalvik.system.PathClassLoader
import java.io.File

/**
 * Formats About Device ROM templates using ZUI Settings' `RomFilter.getAvailSD(Context)`.
 *
 * Only `${available}` is substituted; no prefix such as "可用空间：" is added automatically.
 */
// See docs/research/about_device_rom_available_space.md
object AboutDeviceRomFormatter {

    const val PLACEHOLDER_AVAILABLE_SPACE = $$"${available}"
    const val ROM_FILTER_CLASS = "com.lenovo.settings.deviceinfo.crr.RomFilter"
    const val GET_AVAIL_SD_METHOD = "getAvailSD"

    private const val TAG = "AboutDeviceRomFormatter"

    private val loaderLock = Any()
    private var cachedDexPath: String? = null
    private var cachedStamp: Long = -1L
    private var cachedClassLoader: PathClassLoader? = null

    /** Replaces `${available}` in [template] with [availableSpace], or returns [template] unchanged. */
    fun format(template: String, availableSpace: String?): String {
        if (!template.contains(PLACEHOLDER_AVAILABLE_SPACE) || availableSpace.isNullOrEmpty()) {
            return template
        }
        return template.replace(PLACEHOLDER_AVAILABLE_SPACE, availableSpace)
    }

    /** Replaces `${available}` in [template] lazily without invoking [resolveAvailableSpace] unless needed. */
    fun format(template: String, resolveAvailableSpace: () -> String?): String {
        if (!template.contains(PLACEHOLDER_AVAILABLE_SPACE)) {
            return template
        }
        val availableSpace = resolveAvailableSpace()
        if (availableSpace.isNullOrEmpty()) {
            return template
        }
        return template.replace(PLACEHOLDER_AVAILABLE_SPACE, availableSpace)
    }

    /** Reflects `RomFilter.getAvailSD(Context)` via [classLoader]; returns `null` on any failure. */
    fun reflectAvailableSpace(classLoader: ClassLoader, context: Context): String? {
        return runCatching {
            val filterClass = Class.forName(ROM_FILTER_CLASS, true, classLoader)
            val constructor = filterClass.getDeclaredConstructor().apply { isAccessible = true }
            val instance = constructor.newInstance()
            val method = filterClass.getMethod(GET_AVAIL_SD_METHOD, Context::class.java)
            (method.invoke(instance, context) as? String)?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    /** Resolves free space by reflecting `RomFilter.getAvailSD(Context)` from installed Settings APK. */
    fun resolveAvailableSpaceFromSettings(context: Context): String? {
        val settingsPackage = ScopeKeys.SETTINGS.packageName
        val appContext = context.applicationContext ?: context
        val pm = appContext.packageManager

        val loader = getOrCreateSettingsClassLoader(appContext)
        val targetContext = runCatching {
            appContext.createPackageContext(settingsPackage, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrElse { appContext }

        if (loader != null) {
            reflectAvailableSpace(loader, targetContext)?.let { return it }
        }

        // Fallback reflection path using package code context when PathClassLoader probe fails.
        val codeContextResult = runCatching {
            val codeContext = appContext.createPackageContext(
                settingsPackage,
                Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY
            )
            reflectAvailableSpace(codeContext.classLoader, codeContext)
        }.getOrNull()
        if (codeContextResult != null) {
            return codeContextResult
        }

        val installed = runCatching { pm.getApplicationInfo(settingsPackage, 0) }.isSuccess
        Log.w(TAG, "Failed to reflect RomFilter.getAvailSD from $settingsPackage (installed=$installed)")
        return null
    }

    private fun getOrCreateSettingsClassLoader(context: Context): PathClassLoader? {
        val settingsPackage = ScopeKeys.SETTINGS.packageName
        val pm = context.packageManager
        val appInfo = runCatching { pm.getApplicationInfo(settingsPackage, 0) }.getOrNull() ?: return null
        val stamp = runCatching {
            pm.getPackageInfo(settingsPackage, 0).lastUpdateTime
        }.getOrDefault(0L)
        val dexPath = (listOfNotNull(appInfo.sourceDir) + appInfo.splitSourceDirs.orEmpty())
            .joinToString(File.pathSeparator)
        if (dexPath.isEmpty()) return null

        synchronized(loaderLock) {
            val existing = cachedClassLoader
            if (existing != null && dexPath == cachedDexPath && stamp == cachedStamp) {
                return existing
            }
            val created = runCatching { PathClassLoader(dexPath, context.classLoader) }.getOrNull()
            if (created != null) {
                cachedDexPath = dexPath
                cachedStamp = stamp
                cachedClassLoader = created
            }
            return created
        }
    }
}
