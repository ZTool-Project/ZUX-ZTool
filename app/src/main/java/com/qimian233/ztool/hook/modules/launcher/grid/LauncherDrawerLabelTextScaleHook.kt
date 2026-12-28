package com.qimian233.ztool.hook.modules.launcher.grid

import android.annotation.SuppressLint
import com.google.gson.JsonObject
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Scales app drawer and prediction-row icon label text sizes by a relative factor.
 *
 * Updates AllAppsProfile.iconTextSizePx after DeviceProfile construction and
 * expands AllAppsProfile.cellHeightPx by the calculated text-height delta so
 * enlarged labels do not clip vertically.
 */
@SuppressLint("PrivateApi")
class LauncherDrawerLabelTextScaleHook : AppHookModule() {

    private class Accessor(
        private val field: Field?,
        private val getter: Method?
    ) {
        fun read(dp: Any): Any? = runCatching {
            field?.get(dp) ?: getter?.invoke(dp)
        }.getOrNull()
    }

    private class TargetFields(
        val accessor: Accessor?,
        val textSizeField: Field,
        val cellHeightField: Field?,
        val maxLinesField: Field?
    )

    private val scaledProfiles: MutableMap<Any, Boolean> =
        Collections.synchronizedMap(WeakHashMap())

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val module = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
            ?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_GRID_METRICS)

        val dpClass = try {
            classLoader.loadClass("com.android.launcher3.DeviceProfile")
        } catch (t: Throwable) {
            logger.error("LauncherDrawerLabelTextScale: DeviceProfile not found", t)
            return
        }

        val dpConstructors = dpClass.declaredConstructors.filter { it.parameterCount > 0 }
        if (dpConstructors.isEmpty()) {
            logger.error("LauncherDrawerLabelTextScale: no parameterized DeviceProfile constructor found")
            return
        }

        val target = resolveAllAppsTarget(classLoader, dpClass, module)
            ?: resolveLegacyTarget(dpClass)
        if (target == null) {
            logger.error("LauncherDrawerLabelTextScale: allApps iconTextSizePx target missing")
            return
        }

        val calculateTextHeight = runCatching {
            findMethod(
                classLoader.loadClass("com.android.launcher3.Utilities"),
                "calculateTextHeight",
                Float::class.javaPrimitiveType
            )
        }.getOrNull()
        val dpInvField = runCatching { findField(dpClass, "inv") }.getOrNull()
        val invTwoLinesField = dpInvField?.let {
            runCatching { findField(it.type, "enableTwoLinesInAllApps") }.getOrNull()
        }

        dpConstructors.forEachIndexed { index, ctor ->
            hookWithId(ctor, "launcher_drawer_label_text_scale_dp_init_$index") { chain ->
                val result = chain.proceed()
                val dp = chain.thisObject ?: return@hookWithId result
                val scale = readScale() ?: return@hookWithId result
                applyDrawerScale(dp, scale, target, calculateTextHeight, dpInvField, invTwoLinesField)
                result
            }
        }

        logger.info("LauncherDrawerLabelTextScaleHook installed (${dpConstructors.size} DeviceProfile ctors)")
    }

    private fun resolveAllAppsTarget(
        classLoader: ClassLoader,
        dpClass: Class<*>,
        module: JsonObject?
    ): TargetFields? {
        return runCatching {
            val allAppsClassName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_ALL_APPS_PROFILE_CLASS
            ) ?: "com.android.launcher3.deviceprofile.AllAppsProfile"
            val allAppsClass = classLoader.loadClass(allAppsClassName)

            val profileFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_ALL_APPS_PROFILE_FIELD
            ) ?: "mAllAppsProfile"
            val profileGetterName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_GET_ALL_APPS_PROFILE_METHOD
            ) ?: "getAllAppsProfile"
            val profileField = runCatching { findField(dpClass, profileFieldName) }.getOrNull()
            val profileGetter = runCatching { findMethod(dpClass, profileGetterName) }.getOrNull()
            if (profileField == null && profileGetter == null) return null

            val textSizeFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_ALL_APPS_ICON_TEXT_SIZE_FIELD
            )
            val textSizeField = textSizeFieldName?.let {
                runCatching { findField(allAppsClass, it) }.getOrNull()
            } ?: runCatching {
                findField(allAppsClass, "iconTextSizePx")
            }.getOrNull() ?: allAppsClass.declaredFields.singleOrNull {
                !Modifier.isStatic(it.modifiers) && it.type == Float::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: return null

            val cellHeightFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_ALL_APPS_CELL_HEIGHT_FIELD
            ) ?: "cellHeightPx"
            val cellHeightField =
                runCatching { findField(allAppsClass, cellHeightFieldName) }.getOrNull()
            val maxLinesField =
                runCatching { findField(allAppsClass, "maxAllAppsTextLineCount") }.getOrNull()

            TargetFields(Accessor(profileField, profileGetter), textSizeField, cellHeightField, maxLinesField)
        }.getOrNull()
    }

    private fun resolveLegacyTarget(dpClass: Class<*>): TargetFields? {
        val textSizeField =
            runCatching { findField(dpClass, "allAppsIconTextSizePx") }.getOrNull() ?: return null
        val cellHeightField =
            runCatching { findField(dpClass, "allAppsCellHeightPx") }.getOrNull()
        return TargetFields(null, textSizeField, cellHeightField, null)
    }

    private fun applyDrawerScale(
        dp: Any,
        scale: Float,
        target: TargetFields,
        calculateTextHeight: Method?,
        dpInvField: Field?,
        invTwoLinesField: Field?
    ) {
        val targetObj = target.accessor?.read(dp) ?: dp
        synchronized(scaledProfiles) {
            if (scaledProfiles.containsKey(dp)) return
            scaledProfiles[dp] = true
        }

        val origSizePx = readNumericField(targetObj, target.textSizeField)
        if (origSizePx <= 0f) return
        val newSizePx = (origSizePx * scale).coerceAtLeast(1f)
        writeNumericField(targetObj, target.textSizeField, newSizePx)

        val heightField = target.cellHeightField ?: return
        val calcHeight = calculateTextHeight ?: return
        val oldTextH = calcHeight.invoke(null, origSizePx) as? Int ?: return
        val newTextH = calcHeight.invoke(null, newSizePx) as? Int ?: return
        val twoLines = runCatching {
            dpInvField?.get(dp)?.let { invTwoLinesField?.getBoolean(it) }
        }.getOrNull() == true
        val profileLines = runCatching {
            target.maxLinesField?.getInt(targetObj)
        }.getOrNull() ?: 1
        val lineCount = maxOf(profileLines, if (twoLines) 2 else 1)
        val delta = (newTextH - oldTextH) * lineCount
        if (delta > 0) {
            heightField.setInt(targetObj, heightField.getInt(targetObj) + delta)
        }
    }

    private fun readScale(): Float? {
        val prefs = remotePreferences
        val enabled = prefs.getBoolean(
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE.name,
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE.default
        )
        if (!enabled) return null
        val noLabel = prefs.getBoolean(
            PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE.name,
            PreferenceKeys.LAUNCHER_DRAWER_NO_LABEL_MODE.default
        )
        if (noLabel) return null
        val scale = prefs.getFloat(
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE.name,
            PreferenceKeys.LAUNCHER_DRAWER_LABEL_TEXT_SCALE_VALUE.default
        )
        return if (scale > 0f && abs(scale - 1.0f) >= 0.001f) scale else null
    }

    private fun readNumericField(target: Any, field: Field): Float =
        if (field.type == Float::class.javaPrimitiveType) {
            field.getFloat(target)
        } else {
            field.getInt(target).toFloat()
        }

    private fun writeNumericField(target: Any, field: Field, value: Float) {
        if (field.type == Float::class.javaPrimitiveType) {
            field.setFloat(target, value)
        } else {
            field.setInt(target, value.roundToInt().coerceAtLeast(1))
        }
    }

    private fun readString(module: JsonObject?, key: String): String? =
        module?.get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotEmpty() }
}
