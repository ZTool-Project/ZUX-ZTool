package com.qimian233.ztool.hook.modules.launcher.grid

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import com.google.gson.JsonObject
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Scales desktop icon and 1x1/child folder label text sizes by a relative factor.
 *
 * Updates WorkspaceProfile.iconTextSizePx and FolderProfile.childTextSizePx after
 * DeviceProfile construction, leaving native big-folder internal titles and
 * DeepShortcutTextView popups untouched.
 */
@SuppressLint("PrivateApi")
class LauncherLabelTextScaleHook : AppHookModule() {

    private class Accessor(
        private val field: Field?,
        private val getter: Method?
    ) {
        fun read(dp: Any): Any? = runCatching {
            field?.get(dp) ?: getter?.invoke(dp)
        }.getOrNull()
    }

    private val origWorkspaceTextSizeByDp: MutableMap<Any, Int> =
        Collections.synchronizedMap(WeakHashMap())

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val module = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
            ?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_GRID_METRICS)

        val dpClass = try {
            classLoader.loadClass("com.android.launcher3.DeviceProfile")
        } catch (t: Throwable) {
            logger.error("LauncherLabelTextScale: DeviceProfile not found", t)
            return
        }

        val dpConstructors = dpClass.declaredConstructors.filter { it.parameterCount > 0 }
        if (dpConstructors.isEmpty()) {
            logger.error("LauncherLabelTextScale: no parameterized DeviceProfile constructor found")
            return
        }

        val wsResult = resolveWorkspaceTarget(classLoader, dpClass, module)
        val folderResult = resolveFolderTarget(classLoader, dpClass, module)

        val wsTarget: Pair<Accessor?, Field>
        val folderTarget: Pair<Accessor?, Field>?
        if (wsResult != null) {
            wsTarget = wsResult
            folderTarget = folderResult
        } else {
            val legacyWsField = runCatching { findField(dpClass, "iconTextSizePx") }.getOrNull()
            if (legacyWsField == null) {
                logger.error("LauncherLabelTextScale: workspace iconTextSizePx target missing")
                return
            }
            wsTarget = null to legacyWsField
            val legacyFolderField =
                runCatching { findField(dpClass, "folderChildTextSizePx") }.getOrNull()
            folderTarget = legacyFolderField?.let { null to it }
        }

        dpConstructors.forEachIndexed { index, ctor ->
            hookWithId(ctor, "launcher_label_text_scale_dp_init_$index") { chain ->
                val result = chain.proceed()
                val dp = chain.thisObject ?: return@hookWithId result
                val scale = readScale() ?: return@hookWithId result
                applyDesktopScale(dp, scale, wsTarget, folderTarget)
                result
            }
        }

        installDeepShortcutIsolationHook(classLoader)
        logger.info("LauncherLabelTextScaleHook installed (${dpConstructors.size} DeviceProfile ctors)")
    }

    private fun resolveWorkspaceTarget(
        classLoader: ClassLoader,
        dpClass: Class<*>,
        module: JsonObject?
    ): Pair<Accessor, Field>? {
        return runCatching {
            val wsClassName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_WORKSPACE_PROFILE_CLASS
            ) ?: "com.android.launcher3.deviceprofile.WorkspaceProfile"
            val wsClass = classLoader.loadClass(wsClassName)

            val wsFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_WORKSPACE_PROFILE_FIELD
            ) ?: "mWorkspaceProfile"
            val wsGetterName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_GET_WORKSPACE_PROFILE_METHOD
            ) ?: "getWorkspaceProfile"
            val wsField = runCatching { findField(dpClass, wsFieldName) }.getOrNull()
            val wsGetter = runCatching { findMethod(dpClass, wsGetterName) }.getOrNull()
            if (wsField == null && wsGetter == null) return null

            val textSizeFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_WS_ICON_TEXT_SIZE_FIELD
            ) ?: "iconTextSizePx"
            val textSizeField = findField(wsClass, textSizeFieldName)
            Accessor(wsField, wsGetter) to textSizeField
        }.getOrNull()
    }

    private fun resolveFolderTarget(
        classLoader: ClassLoader,
        dpClass: Class<*>,
        module: JsonObject?
    ): Pair<Accessor, Field>? {
        return runCatching {
            val folderClassName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_FOLDER_PROFILE_CLASS
            ) ?: "com.android.launcher3.deviceprofile.FolderProfile"
            val folderClass = classLoader.loadClass(folderClassName)

            val folderFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_FOLDER_PROFILE_FIELD
            ) ?: "mFolderProfile"
            val folderGetterName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_DP_GET_FOLDER_PROFILE_METHOD
            ) ?: "getFolderProfile"
            val folderField = runCatching { findField(dpClass, folderFieldName) }.getOrNull()
            val folderGetter = runCatching { findMethod(dpClass, folderGetterName) }.getOrNull()
            if (folderField == null && folderGetter == null) return null

            val childTextFieldName = readString(
                module,
                DexIndexConstants.Keys.GRID_METRICS_FOLDER_CHILD_TEXT_SIZE_FIELD
            ) ?: "childTextSizePx"
            val childTextField = findField(folderClass, childTextFieldName)
            Accessor(folderField, folderGetter) to childTextField
        }.getOrNull()
    }

    private fun applyDesktopScale(
        dp: Any,
        scale: Float,
        wsTarget: Pair<Accessor?, Field>,
        folderTarget: Pair<Accessor?, Field>?
    ) {
        val wsObj = wsTarget.first?.read(dp) ?: dp
        val wsField = wsTarget.second
        val origWsPx = readNumericField(wsObj, wsField)
        if (origWsPx <= 0f) return

        synchronized(origWorkspaceTextSizeByDp) {
            if (origWorkspaceTextSizeByDp.containsKey(dp)) return
            origWorkspaceTextSizeByDp[dp] = origWsPx.roundToInt()
        }
        writeNumericField(wsObj, wsField, (origWsPx * scale).coerceAtLeast(1f))

        if (folderTarget != null) {
            val folderObj = folderTarget.first?.read(dp) ?: dp
            val folderField = folderTarget.second
            val origFolderPx = readNumericField(folderObj, folderField)
            if (origFolderPx > 0f) {
                writeNumericField(folderObj, folderField, (origFolderPx * scale).coerceAtLeast(1f))
            }
        }
    }

    private fun installDeepShortcutIsolationHook(classLoader: ClassLoader) {
        runCatching {
            val deepShortcutClass =
                classLoader.loadClass("com.android.launcher3.shortcuts.DeepShortcutTextView")
            val bubbleTextViewClass =
                classLoader.loadClass("com.android.launcher3.BubbleTextView")
            val ctor = deepShortcutClass.getDeclaredConstructor(
                Context::class.java,
                AttributeSet::class.java,
                Int::class.javaPrimitiveType!!
            )
            val mDisplayField = findField(bubbleTextViewClass, "mDisplay")
            val mDeviceProfileField = findField(bubbleTextViewClass, "mDeviceProfile")

            hookWithId(ctor, "launcher_label_text_scale_deep_shortcut") { chain ->
                val result = chain.proceed()
                val view = chain.thisObject as? TextView ?: return@hookWithId result
                if (mDisplayField.getInt(view) == 0) {
                    val dp = mDeviceProfileField.get(view)
                    val origPx = dp?.let { origWorkspaceTextSizeByDp[it] }
                    if (origPx != null && origPx > 0) {
                        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, origPx.toFloat())
                    }
                }
                result
            }
        }.onFailure {
            logger.debug("LauncherLabelTextScale: DeepShortcutTextView isolation skipped (${it.message})")
        }
    }

    private fun readScale(): Float? {
        val prefs = remotePreferences
        val enabled = prefs.getBoolean(
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE.name,
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE.default
        )
        if (!enabled) return null
        val noLabel = prefs.getBoolean(
            PreferenceKeys.LAUNCHER_NO_LABEL_MODE.name,
            PreferenceKeys.LAUNCHER_NO_LABEL_MODE.default
        )
        if (noLabel) return null
        val scale = prefs.getFloat(
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE_VALUE.name,
            PreferenceKeys.LAUNCHER_LABEL_TEXT_SCALE_VALUE.default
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
