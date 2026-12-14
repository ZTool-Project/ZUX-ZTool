package com.qimian233.ztool.data.settings

import android.content.Context
import android.util.Log
import com.qimian233.ztool.data.keys.ScopeKeys
import dalvik.system.PathClassLoader
import java.io.File

/**
 * Formats About Device ROM templates using ZUI Settings' `RomFilter.getAvailSD(Context)`.
 *
 * Supports `${available}` (raw size) and `${available_i18n}` (`rom_info_avail_no_unit`).
 */
// See docs/research/about_device_rom_available_space.md
object AboutDeviceRomFormatter {

    const val PLACEHOLDER_AVAILABLE_SPACE = $$"${available}"
    const val PLACEHOLDER_AVAILABLE_SPACE_I18N = $$"${available_i18n}"
    const val ROM_FILTER_CLASS = "com.lenovo.settings.deviceinfo.crr.RomFilter"
    const val GET_AVAIL_SD_METHOD = "getAvailSD"
    const val RES_ROM_INFO_AVAIL_NO_UNIT = "rom_info_avail_no_unit"

    private const val TAG = "AboutDeviceRomFormatter"

    private val loaderLock = Any()
    private var cachedDexPath: String? = null
    private var cachedStamp: Long = -1L
    private var cachedClassLoader: PathClassLoader? = null

    /** Replaces `${available_i18n}` and `${available}` in [template] when corresponding values exist. */
    fun format(
        template: String,
        availableSpace: String?,
        availableSpaceI18n: String? = null
    ): String {
        var result = template
        if (!availableSpaceI18n.isNullOrEmpty() && result.contains(PLACEHOLDER_AVAILABLE_SPACE_I18N)) {
            result = result.replace(PLACEHOLDER_AVAILABLE_SPACE_I18N, availableSpaceI18n)
        }
        if (!availableSpace.isNullOrEmpty() && result.contains(PLACEHOLDER_AVAILABLE_SPACE)) {
            result = result.replace(PLACEHOLDER_AVAILABLE_SPACE, availableSpace)
        }
        return result
    }

    /** Lazily resolves free space and localized free-space text only when placeholders exist. */
    fun format(
        template: String,
        resolveAvailableSpace: () -> String?,
        resolveAvailableSpaceI18n: (String) -> String? = { null }
    ): String {
        val needsRaw = template.contains(PLACEHOLDER_AVAILABLE_SPACE)
        val needsI18n = template.contains(PLACEHOLDER_AVAILABLE_SPACE_I18N)
        if (!needsRaw && !needsI18n) {
            return template
        }
        val availableSpace = resolveAvailableSpace()
        if (availableSpace.isNullOrEmpty()) {
            return template
        }
        var result = template
        if (needsI18n) {
            val i18nValue = resolveAvailableSpaceI18n(availableSpace)
            if (!i18nValue.isNullOrEmpty()) {
                result = result.replace(PLACEHOLDER_AVAILABLE_SPACE_I18N, i18nValue)
            }
        }
        if (needsRaw) {
            result = result.replace(PLACEHOLDER_AVAILABLE_SPACE, availableSpace)
        }
        return result
    }

    /** Formats [availableSpace] with Settings' `rom_info_avail_no_unit` resource, falling back to raw. */
    fun formatAvailableSpaceI18n(context: Context, availableSpace: String): String {
        val resId = runCatching {
            context.resources.getIdentifier(
                RES_ROM_INFO_AVAIL_NO_UNIT,
                "string",
                ScopeKeys.SETTINGS.packageName
            )
        }.getOrDefault(0)
        if (resId == 0) {
            return availableSpace
        }
        return runCatching { context.getString(resId, availableSpace) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: availableSpace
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
