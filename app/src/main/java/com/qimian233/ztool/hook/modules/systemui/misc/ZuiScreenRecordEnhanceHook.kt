package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.Dialog
import android.app.Fragment
import android.content.Context
import android.content.DialogInterface
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.VirtualDisplay
import android.hardware.display.VirtualDisplayConfig
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCrypto
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.ListPopupWindow
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.roundToInt

/**
 * Enhances ZUXOS screen recorder settings UI, floating panel, and encoder limits.
 */
@Suppress("DEPRECATION")
@SuppressLint("PrivateApi", "DiscouragedApi")
class ZuiScreenRecordEnhanceHook : AppHookModule() {

    private class SizePageState(
        val ultraPref: Any,
        val pref1080: Any?,
        val pref720: Any?,
        val pref640: Any?,
        val base1080Title: CharSequence?,
        val base720Title: CharSequence?,
        val base640Title: CharSequence?,
    )

    private class MainPageState(
        val fpsPref: Any,
        val bitratePref: Any,
        var observer: ContentObserver? = null,
    )

    private class FloatDialogState(
        val context: Context,
        val cb1: RadioButton,
        val cb2: RadioButton,
        val cb3: RadioButton,
        val cbUltra: RadioButton,
        var selectedFps: Int,
        var selectedBitrateMbps: Int,
    )

    private val sizePageStates = Collections.synchronizedMap(WeakHashMap<Any, SizePageState>())
    private val mainPageStates = Collections.synchronizedMap(WeakHashMap<Any, MainPageState>())
    private val floatDialogStates = Collections.synchronizedMap(WeakHashMap<DialogInterface, FloatDialogState>())
    private val injectedPrefPadding = Collections.synchronizedMap(WeakHashMap<Any, Pair<Int, Int>>())

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeRecordVideoSize: Pair<Int, Int>? = null

    override fun getModuleName(): String = PreferenceKeys.ZUI_SCREEN_RECORD_ENHANCE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return
        val processName = resolveProcessName()
        when {
            processName.endsWith(":settings") -> installSettingsProcessHooks(param.defaultClassLoader)
            processName == PROCESS_RECORDER -> installRecorderProcessHooks(param.defaultClassLoader)
        }
    }

    private fun resolveProcessName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { Application.getProcessName() }.getOrNull()?.let { return it }
        }
        return runCatching {
            Class.forName("android.app.ActivityThread")
                .getMethod("currentProcessName")
                .invoke(null) as? String
        }.getOrNull().orEmpty()
    }

    private fun resolveApplicationContext(): Context? {
        appContext?.let { return it }
        val resolved = runCatching {
            Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null) as? Context
        }.getOrNull()?.applicationContext
        if (resolved != null) {
            appContext = resolved
        }
        return resolved
    }

    // -------------------------------------------------------------------------
    // Settings Process (:settings)
    // -------------------------------------------------------------------------

    private fun installSettingsProcessHooks(cl: ClassLoader) {
        installPreferencePaddingHooks(cl)
        installSizeSettingsFragmentHooks(cl)
        installMainSettingsFragmentHooks(cl)
    }

    private fun installPreferencePaddingHooks(cl: ClassLoader) {
        runCatching {
            val holderClass = cl.loadClass(CLASS_PREF_VIEW_HOLDER)
            val itemViewField = findField(holderClass, "itemView")
            val targets = listOf(
                CLASS_ZUI_ARROW_PREF to ID_ARROW_PREF_BIND,
                CLASS_RADIO_PREF to ID_RADIO_PREF_BIND,
            )
            for ((className, hookId) in targets) {
                runCatching {
                    val prefCls = cl.loadClass(className)
                    val bindMethod = findMethod(prefCls, "onBindViewHolder", holderClass)
                    hookWithId(bindMethod, hookId) { chain ->
                        val result = chain.proceed()
                        if (!isEnabled()) return@hookWithId result
                        val pad = chain.thisObject?.let { injectedPrefPadding[it] }
                            ?: return@hookWithId result
                        val holder = chain.args.getOrNull(0) ?: return@hookWithId result
                        val itemView = runCatching { itemViewField.get(holder) as? View }.getOrNull()
                        itemView?.setPaddingRelative(
                            pad.first,
                            itemView.paddingTop,
                            pad.second,
                            itemView.paddingBottom
                        )
                        result
                    }
                }.onFailure { logger.warn("onBindViewHolder hook failed for $className: ${it.message}") }
            }
        }.onFailure { logger.warn("installPreferencePaddingHooks failed: ${it.message}") }
    }

    private fun installSizeSettingsFragmentHooks(cl: ClassLoader) {
        try {
            val sizeFragClass = cl.loadClass(CLASS_SIZE_SETTINGS_FRAGMENT)
            val prefFragClass = cl.loadClass(CLASS_PREF_FRAGMENT)
            val prefGroupClass = cl.loadClass(CLASS_PREF_GROUP)
            val prefClass = cl.loadClass(CLASS_PREF)
            val twoStateClass = cl.loadClass(CLASS_TWO_STATE_PREF)
            val radioPrefClass = cl.loadClass(CLASS_RADIO_PREF)

            val findPrefMethod = findMethod(prefFragClass, "findPreference", CharSequence::class.java)
            val addPrefMethod = findMethod(prefGroupClass, "addPreference", prefClass)
            val onAttachedMethod = findMethod(prefGroupClass, "onAttached")
            val setKeyMethod = findMethod(prefClass, "setKey", String::class.java)
            val setOrderMethod = findMethod(prefClass, "setOrder", Int::class.javaPrimitiveType)
            val setTitleMethod = findMethod(prefClass, "setTitle", CharSequence::class.java)
            val setCheckedMethod = findMethod(twoStateClass, "setChecked", Boolean::class.javaPrimitiveType)
            val radioCtor = radioPrefClass.getConstructor(Context::class.java, AttributeSet::class.java)

            val onCreateMethod = findMethod(sizeFragClass, "onCreate", Bundle::class.java)
            hookWithId(onCreateMethod, ID_SIZE_ON_CREATE) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId result
                val activity = fragment.activity ?: return@hookWithId result
                runCatching {
                    ensureSizePageState(
                        fragment, activity, findPrefMethod, addPrefMethod,
                        setKeyMethod, setOrderMethod, radioCtor, reattachCategory = false, onAttachedMethod = onAttachedMethod
                    )
                }.onFailure { logger.warn("SizePage onCreate inject failed: ${it.message}") }
                result
            }

            val onResumeMethod = findMethod(sizeFragClass, "onResume")
            hookWithId(onResumeMethod, ID_SIZE_ON_RESUME) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId result
                val activity = fragment.activity ?: return@hookWithId result

                runCatching {
                    val state = ensureSizePageState(
                        fragment, activity, findPrefMethod, addPrefMethod,
                        setKeyMethod, setOrderMethod, radioCtor, reattachCategory = true, onAttachedMethod = onAttachedMethod
                    ) ?: return@runCatching

                    val tiers = ZuiScreenRecordConfig.computeTierResolutions(activity)
                    val ultraLabel = ZuiScreenRecordStrings.get(
                        activity,
                        ZuiScreenRecordStrings.STRING_ULTRA_LABEL,
                        ZuiScreenRecordStrings.FALLBACK_ULTRA_LABEL
                    )
                    setTitleMethod.invoke(
                        state.ultraPref,
                        "$ultraLabel (${ZuiScreenRecordConfig.formatResolution(tiers.ultra.first, tiers.ultra.second)})"
                    )
                    state.pref1080?.let {
                        setTitleMethod.invoke(
                            it,
                            "${state.base1080Title} (${ZuiScreenRecordConfig.formatResolution(tiers.high.first, tiers.high.second)})"
                        )
                    }
                    state.pref720?.let {
                        setTitleMethod.invoke(
                            it,
                            "${state.base720Title} (${ZuiScreenRecordConfig.formatResolution(tiers.medium.first, tiers.medium.second)})"
                        )
                    }
                    state.pref640?.let {
                        setTitleMethod.invoke(
                            it,
                            "${state.base640Title} (${ZuiScreenRecordConfig.formatResolution(tiers.low.first, tiers.low.second)})"
                        )
                    }

                    applySizePageCheckedState(activity, state, setCheckedMethod)
                }.onFailure { logger.warn("SizePage onResume inject failed: ${it.message}") }
                result
            }

            runCatching {
                val updateUiMethod = findMethod(sizeFragClass, "updateUI")
                hookWithId(updateUiMethod, ID_SIZE_UPDATE_UI) { chain ->
                    val result = chain.proceed()
                    if (!isEnabled()) return@hookWithId result
                    val fragment = chain.thisObject as? Fragment ?: return@hookWithId result
                    val activity = fragment.activity ?: return@hookWithId result
                    val state = sizePageStates[fragment] ?: return@hookWithId result
                    runCatching { applySizePageCheckedState(activity, state, setCheckedMethod) }
                    result
                }
            }

            val treeClickMethod = findMethod(sizeFragClass, "onPreferenceTreeClick", prefClass)
            hookWithId(treeClickMethod, ID_SIZE_PREF_CLICK) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId chain.proceed()
                val activity = fragment.activity ?: return@hookWithId chain.proceed()
                val state = sizePageStates[fragment] ?: return@hookWithId chain.proceed()
                val clicked = chain.args.getOrNull(0) ?: return@hookWithId chain.proceed()

                if (clicked === state.ultraPref) {
                    if (ZuiScreenRecordConfig.isRecording(activity)) {
                        showRecordingBusyToast(activity)
                        activity.finish()
                        return@hookWithId true
                    }
                    ZuiScreenRecordConfig.setUltraResolutionEnabled(activity, true)
                    ZuiScreenRecordConfig.notifyResolutionChanged(activity, ZuiScreenRecordConfig.ULTRA_NOTIFY_VALUE)
                    applySizePageCheckedState(activity, state, setCheckedMethod)
                    return@hookWithId true
                }

                if (clicked === state.pref1080 || clicked === state.pref720 || clicked === state.pref640) {
                    if (!ZuiScreenRecordConfig.isRecording(activity)) {
                        ZuiScreenRecordConfig.setUltraResolutionEnabled(activity, false)
                        runCatching { setCheckedMethod.invoke(state.ultraPref, false) }
                    }
                    val handled = chain.proceed()
                    if (!ZuiScreenRecordConfig.isRecording(activity)) {
                        ZuiScreenRecordConfig.notifyResolutionChanged(
                            activity,
                            ZuiScreenRecordConfig.getVideoSizeTips(activity)
                        )
                    }
                    return@hookWithId handled
                }

                chain.proceed()
            }
            logger.info("Installed ScreenRecordSizeSettingsFragment hooks")
        } catch (t: Throwable) {
            logger.error("Failed to hook ScreenRecordSizeSettingsFragment", t)
        }
    }

    private fun ensureSizePageState(
        fragment: Fragment,
        activity: Activity,
        findPrefMethod: Method,
        addPrefMethod: Method,
        setKeyMethod: Method,
        setOrderMethod: Method,
        radioCtor: java.lang.reflect.Constructor<*>,
        reattachCategory: Boolean,
        onAttachedMethod: Method,
    ): SizePageState? {
        sizePageStates[fragment]?.let { return it }
        val category = findPrefMethod.invoke(fragment, KEY_SIZE_CATEGORY) ?: return null
        val p1080 = findPrefMethod.invoke(fragment, KEY_1080P)
        val p720 = findPrefMethod.invoke(fragment, KEY_720P)
        val p640 = findPrefMethod.invoke(fragment, KEY_640P)
        var added = false
        val ultraPref = findPrefMethod.invoke(fragment, KEY_ULTRA_PREF)
            ?: radioCtor.newInstance(activity, null).also {
                setKeyMethod.invoke(it, KEY_ULTRA_PREF)
                setOrderMethod.invoke(it, -1)
                addPrefMethod.invoke(category, it)
                added = true
            }
        val pad = ZuiScreenRecordConfig.readHostDimenPx(activity, "preference_padding")
        if (pad >= 0) {
            injectedPrefPadding[ultraPref] = pad to pad
        }
        if (added && reattachCategory) {
            runCatching { onAttachedMethod.invoke(category) }
        }
        val base1080 = ZuiScreenRecordConfig.readHostString(activity, "settings_1080p", "1080P")
        val base720 = ZuiScreenRecordConfig.readHostString(activity, "settings_720p", "720P")
        val base640 = ZuiScreenRecordConfig.readHostString(activity, "settings_640p", "640P")
        return SizePageState(ultraPref, p1080, p720, p640, base1080, base720, base640).also {
            sizePageStates[fragment] = it
        }
    }

    private fun applySizePageCheckedState(
        context: Context,
        state: SizePageState,
        setCheckedMethod: Method,
    ) {
        if (ZuiScreenRecordConfig.isUltraResolutionEnabled(context)) {
            setCheckedMethod.invoke(state.ultraPref, true)
            state.pref1080?.let { setCheckedMethod.invoke(it, false) }
            state.pref720?.let { setCheckedMethod.invoke(it, false) }
            state.pref640?.let { setCheckedMethod.invoke(it, false) }
            return
        }
        setCheckedMethod.invoke(state.ultraPref, false)
        val tips = ZuiScreenRecordConfig.getVideoSizeTips(context)
        state.pref1080?.let { setCheckedMethod.invoke(it, tips != 2 && tips != 3) }
        state.pref720?.let { setCheckedMethod.invoke(it, tips == 2) }
        state.pref640?.let { setCheckedMethod.invoke(it, tips == 3) }
    }

    private fun installMainSettingsFragmentHooks(cl: ClassLoader) {
        try {
            val mainFragClass = cl.loadClass(CLASS_MAIN_SETTINGS_FRAGMENT)
            val prefFragClass = cl.loadClass(CLASS_PREF_FRAGMENT)
            val prefGroupClass = cl.loadClass(CLASS_PREF_GROUP)
            val prefClass = cl.loadClass(CLASS_PREF)
            val arrowPrefClass = runCatching { cl.loadClass(CLASS_ZUI_ARROW_PREF) }
                .getOrElse { cl.loadClass(CLASS_ZUI_PREF) }

            val findPrefMethod = findMethod(prefFragClass, "findPreference", CharSequence::class.java)
            val addPrefMethod = findMethod(prefGroupClass, "addPreference", prefClass)
            val onAttachedMethod = findMethod(prefGroupClass, "onAttached")
            val setKeyMethod = findMethod(prefClass, "setKey", String::class.java)
            val setOrderMethod = findMethod(prefClass, "setOrder", Int::class.javaPrimitiveType)
            val setTitleMethod = findMethod(prefClass, "setTitle", CharSequence::class.java)
            val setSummaryMethod = findMethod(prefClass, "setSummary", CharSequence::class.java)
            val setEnabledMethod = findMethod(prefClass, "setEnabled", Boolean::class.javaPrimitiveType)
            val prefCtor = arrowPrefClass.getConstructor(Context::class.java)

            val onCreateMethod = findMethod(mainFragClass, "onCreate", Bundle::class.java)
            hookWithId(onCreateMethod, ID_MAIN_ON_CREATE) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId result
                val activity = fragment.activity ?: return@hookWithId result

                val state = ensureMainPageState(
                    fragment, activity, findPrefMethod, addPrefMethod, setKeyMethod,
                    setOrderMethod, setTitleMethod, prefCtor, reattachCategory = false, onAttachedMethod = onAttachedMethod
                ) ?: return@hookWithId result

                if (state.observer == null) {
                    val mainHandler = Handler(Looper.getMainLooper())
                    val observer = object : ContentObserver(mainHandler) {
                        override fun onChange(selfChange: Boolean) {
                            val act = fragment.activity ?: return
                            act.runOnUiThread {
                                runCatching {
                                    refreshMainPage(
                                        act, fragment, state, findPrefMethod, setSummaryMethod, setEnabledMethod
                                    )
                                }
                            }
                        }
                    }
                    val resolver = activity.contentResolver
                    val uris = listOf(
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_ULTRA_RES),
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_FPS),
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_BITRATE_MBPS),
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_VIDEO_SIZE_TIPS),
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_SCREEN_RECORDER_RESOLUTION),
                        Settings.System.getUriFor(ZuiScreenRecordConfig.KEY_DISABLE_SCREENRECORD_CSDK),
                    )
                    uris.forEach { uri ->
                        runCatching { resolver.registerContentObserver(uri, false, observer) }
                    }
                    state.observer = observer
                }
                result
            }

            val onDestroyViewMethod = findMethod(mainFragClass, "onDestroyView")
            hookWithId(onDestroyViewMethod, ID_MAIN_ON_DESTROY_VIEW) { chain ->
                val fragment = chain.thisObject as? Fragment
                val state = fragment?.let { mainPageStates.remove(it) }
                val observer = state?.observer
                if (observer != null) {
                    runCatching { fragment.activity?.contentResolver?.unregisterContentObserver(observer) }
                    state.observer = null
                }
                chain.proceed()
            }

            val onResumeMethod = findMethod(mainFragClass, "onResume")
            hookWithId(onResumeMethod, ID_MAIN_ON_RESUME) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId result
                val activity = fragment.activity ?: return@hookWithId result

                runCatching {
                    val state = ensureMainPageState(
                        fragment, activity, findPrefMethod, addPrefMethod, setKeyMethod,
                        setOrderMethod, setTitleMethod, prefCtor, reattachCategory = true, onAttachedMethod = onAttachedMethod
                    ) ?: return@runCatching

                    refreshMainPage(activity, fragment, state, findPrefMethod, setSummaryMethod, setEnabledMethod)
                }.onFailure { logger.warn("MainPage onResume inject failed: ${it.message}") }
                result
            }

            val treeClickMethod = findMethod(mainFragClass, "onPreferenceTreeClick", prefClass)
            hookWithId(treeClickMethod, ID_MAIN_PREF_CLICK) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val fragment = chain.thisObject as? Fragment ?: return@hookWithId chain.proceed()
                val activity = fragment.activity ?: return@hookWithId chain.proceed()
                val state = mainPageStates[fragment] ?: return@hookWithId chain.proceed()
                val clicked = chain.args.getOrNull(0) ?: return@hookWithId chain.proceed()

                if (clicked === state.fpsPref) {
                    if (ZuiScreenRecordConfig.isRecording(activity)) {
                        showRecordingBusyToast(activity)
                        return@hookWithId true
                    }
                    showFpsPickerDialog(activity) {
                        refreshMainPage(activity, fragment, state, findPrefMethod, setSummaryMethod, setEnabledMethod)
                    }
                    return@hookWithId true
                }

                if (clicked === state.bitratePref) {
                    if (ZuiScreenRecordConfig.isRecording(activity)) {
                        showRecordingBusyToast(activity)
                        return@hookWithId true
                    }
                    showBitratePickerDialog(activity) {
                        refreshMainPage(activity, fragment, state, findPrefMethod, setSummaryMethod, setEnabledMethod)
                    }
                    return@hookWithId true
                }

                chain.proceed()
            }
            logger.info("Installed ScreenRecordSettingsFragment hooks")
        } catch (t: Throwable) {
            logger.error("Failed to hook ScreenRecordSettingsFragment", t)
        }
    }

    private fun ensureMainPageState(
        fragment: Fragment,
        activity: Activity,
        findPrefMethod: Method,
        addPrefMethod: Method,
        setKeyMethod: Method,
        setOrderMethod: Method,
        setTitleMethod: Method,
        prefCtor: java.lang.reflect.Constructor<*>,
        reattachCategory: Boolean,
        onAttachedMethod: Method,
    ): MainPageState? {
        mainPageStates[fragment]?.let { existing ->
            return existing
        }
        val category = findPrefMethod.invoke(fragment, KEY_RECORDER_CATEGORY) ?: return null
        findPrefMethod.invoke(fragment, KEY_RECORDER_SHORTCUT)?.let { setOrderMethod.invoke(it, 0) }
        findPrefMethod.invoke(fragment, KEY_MAIN_RESOLUTION)?.let { setOrderMethod.invoke(it, 1) }
        findPrefMethod.invoke(fragment, KEY_MAIN_SOUND_SOURCE)?.let { setOrderMethod.invoke(it, 4) }
        findPrefMethod.invoke(fragment, KEY_MAIN_SHOW_TOUCH)?.let { setOrderMethod.invoke(it, 5) }

        var added = false
        val fpsPref = findPrefMethod.invoke(fragment, KEY_MAIN_FPS)
            ?: prefCtor.newInstance(activity).also {
                setKeyMethod.invoke(it, KEY_MAIN_FPS)
                setTitleMethod.invoke(
                    it,
                    ZuiScreenRecordStrings.get(
                        activity,
                        ZuiScreenRecordStrings.STRING_FPS_TITLE,
                        ZuiScreenRecordStrings.FALLBACK_FPS_TITLE
                    )
                )
                setOrderMethod.invoke(it, 2)
                addPrefMethod.invoke(category, it)
                added = true
            }
        val bitratePref = findPrefMethod.invoke(fragment, KEY_MAIN_BITRATE)
            ?: prefCtor.newInstance(activity).also {
                setKeyMethod.invoke(it, KEY_MAIN_BITRATE)
                setTitleMethod.invoke(
                    it,
                    ZuiScreenRecordStrings.get(
                        activity,
                        ZuiScreenRecordStrings.STRING_BITRATE_TITLE,
                        ZuiScreenRecordStrings.FALLBACK_BITRATE_TITLE
                    )
                )
                setOrderMethod.invoke(it, 3)
                addPrefMethod.invoke(category, it)
                added = true
            }
        val padStart = ZuiScreenRecordConfig.readHostDimenPx(activity, "screen_setting_margin_left")
        val padEnd = ZuiScreenRecordConfig.readHostDimenPx(activity, "screen_setting_margin_right")
        if (padStart >= 0 && padEnd >= 0) {
            injectedPrefPadding[fpsPref] = padStart to padEnd
            injectedPrefPadding[bitratePref] = padStart to padEnd
        }
        if (added && reattachCategory) {
            runCatching { onAttachedMethod.invoke(category) }
        }
        return MainPageState(fpsPref, bitratePref).also {
            mainPageStates[fragment] = it
        }
    }

    private fun refreshMainPage(
        activity: Activity,
        fragment: Fragment,
        state: MainPageState,
        findPrefMethod: Method,
        setSummaryMethod: Method,
        setEnabledMethod: Method,
    ) {
        val tiers = ZuiScreenRecordConfig.computeTierResolutions(activity)
        val resPref = findPrefMethod.invoke(fragment, KEY_MAIN_RESOLUTION)
        if (resPref != null) {
            val resSummary = if (ZuiScreenRecordConfig.isUltraResolutionEnabled(activity)) {
                val ultraLabel = ZuiScreenRecordStrings.get(
                    activity,
                    ZuiScreenRecordStrings.STRING_ULTRA_LABEL,
                    ZuiScreenRecordStrings.FALLBACK_ULTRA_LABEL
                )
                "$ultraLabel (${ZuiScreenRecordConfig.formatResolution(tiers.ultra.first, tiers.ultra.second)})"
            } else {
                when (ZuiScreenRecordConfig.getVideoSizeTips(activity)) {
                    2 -> {
                        val base = ZuiScreenRecordConfig.readHostString(activity, "settings_720p", "720P")
                        "$base (${ZuiScreenRecordConfig.formatResolution(tiers.medium.first, tiers.medium.second)})"
                    }
                    3 -> {
                        val base = ZuiScreenRecordConfig.readHostString(activity, "settings_640p", "640P")
                        "$base (${ZuiScreenRecordConfig.formatResolution(tiers.low.first, tiers.low.second)})"
                    }
                    else -> {
                        val base = ZuiScreenRecordConfig.readHostString(activity, "settings_1080p", "1080P")
                        "$base (${ZuiScreenRecordConfig.formatResolution(tiers.high.first, tiers.high.second)})"
                    }
                }
            }
            setSummaryMethod.invoke(resPref, resSummary)
        }

        val fps = ZuiScreenRecordConfig.getTargetFps(activity)
        val bitrate = ZuiScreenRecordConfig.getTargetBitrateMbps(activity)
        setSummaryMethod.invoke(state.fpsPref, ZuiScreenRecordConfig.formatFps(activity, fps))
        setSummaryMethod.invoke(state.bitratePref, ZuiScreenRecordConfig.formatBitrate(activity, bitrate))

        val enabled = !ZuiScreenRecordConfig.isScreenRecordDisabledByCsdk(activity)
        setEnabledMethod.invoke(state.fpsPref, enabled)
        setEnabledMethod.invoke(state.bitratePref, enabled)
    }

    private fun showFpsPickerDialog(activity: Activity, onSelected: () -> Unit) {
        val options = ZuiScreenRecordConfig.getFpsOptions(activity)
        val current = ZuiScreenRecordConfig.getTargetFps(activity)
        val labels = options.map { ZuiScreenRecordConfig.formatFps(activity, it) }.toTypedArray()
        val checkedIndex = options.indexOf(current).coerceAtLeast(0)
        val title = ZuiScreenRecordStrings.get(
            activity,
            ZuiScreenRecordStrings.STRING_FPS_TITLE,
            ZuiScreenRecordStrings.FALLBACK_FPS_TITLE
        )
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options.getOrNull(which) ?: 0
                ZuiScreenRecordConfig.setTargetFps(activity, chosen)
                onSelected()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showBitratePickerDialog(activity: Activity, onSelected: () -> Unit) {
        val options = ZuiScreenRecordConfig.BITRATE_MBPS_OPTIONS
        val current = ZuiScreenRecordConfig.getTargetBitrateMbps(activity)
        val labels = options.map { ZuiScreenRecordConfig.formatBitrate(activity, it) }.toTypedArray()
        val checkedIndex = options.indexOf(current).coerceAtLeast(0)
        val title = ZuiScreenRecordStrings.get(
            activity,
            ZuiScreenRecordStrings.STRING_BITRATE_TITLE,
            ZuiScreenRecordStrings.FALLBACK_BITRATE_TITLE
        )
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options.getOrNull(which) ?: 0
                ZuiScreenRecordConfig.setTargetBitrateMbps(activity, chosen)
                onSelected()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // -------------------------------------------------------------------------
    // Recorder Process (com.zui.screenrecorder)
    // -------------------------------------------------------------------------

    private fun installRecorderProcessHooks(cl: ClassLoader) {
        installFloatDialogHooks(cl)
        installMediaCodecHooks()
        installVirtualDisplayHooks()
        installMediaRecorderFallbackHooks()
    }

    private fun installFloatDialogHooks(cl: ClassLoader) {
        runCatching {
            val builderClass = cl.loadClass(CLASS_ZUI_DIALOG_BUILDER)
            val setPosMethod = findMethod(
                builderClass,
                "setPositiveButton",
                Int::class.javaPrimitiveType,
                DialogInterface.OnClickListener::class.java
            )
            hookWithId(setPosMethod, ID_FLOAT_POSITIVE_BTN) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val saveResId = ctx.resources.getIdentifier(
                    "screen_setting_expands_view_save",
                    "string",
                    ZuiScreenRecordConfig.HOST_PACKAGE
                )
                val titleId = chain.args.getOrNull(0) as? Int
                if (saveResId != 0 && titleId == saveResId) {
                    val origListener = chain.args.getOrNull(1) as? DialogInterface.OnClickListener
                    val wrapped = DialogInterface.OnClickListener { dialog, which ->
                        val state = floatDialogStates.remove(dialog)
                        origListener?.onClick(dialog, which)
                        if (state != null && !ZuiScreenRecordConfig.isRecording(state.context)) {
                            val ultraChecked = state.cbUltra.isChecked
                            ZuiScreenRecordConfig.setUltraResolutionEnabled(state.context, ultraChecked)
                            if (ultraChecked) {
                                ZuiScreenRecordConfig.notifyResolutionChanged(
                                    state.context,
                                    ZuiScreenRecordConfig.ULTRA_NOTIFY_VALUE
                                )
                            }
                            ZuiScreenRecordConfig.setTargetFps(state.context, state.selectedFps)
                            ZuiScreenRecordConfig.setTargetBitrateMbps(
                                state.context,
                                state.selectedBitrateMbps
                            )
                        }
                    }
                    val args = chain.args.toMutableList()
                    args[1] = wrapped
                    return@hookWithId chain.proceed(args.toTypedArray())
                }
                chain.proceed()
            }
        }.onFailure { logger.warn("MessageDialog.Builder.setPositiveButton hook failed: ${it.message}") }

        try {
            val dialogShowMethod = findMethod(Dialog::class.java, "show")
            hookWithId(dialogShowMethod, ID_FLOAT_DIALOG_SHOW) { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val dialog = chain.thisObject as? Dialog ?: return@hookWithId result
                runCatching { enhanceFloatSettingsDialog(dialog) }
                    .onFailure { logger.warn("enhanceFloatSettingsDialog failed: ${it.message}") }
                result
            }
            logger.info("Installed FloatView Dialog hooks")
        } catch (t: Throwable) {
            logger.error("Failed to hook Dialog.show", t)
        }
    }

    private fun enhanceFloatSettingsDialog(dialog: Dialog) {
        val ctx = dialog.context
        val res = ctx.resources
        val id1 = res.getIdentifier("radio_btn_quality_checkbox1", "id", ZuiScreenRecordConfig.HOST_PACKAGE)
        val id2 = res.getIdentifier("radio_btn_quality_checkbox2", "id", ZuiScreenRecordConfig.HOST_PACKAGE)
        val id3 = res.getIdentifier("radio_btn_quality_checkbox3", "id", ZuiScreenRecordConfig.HOST_PACKAGE)
        if (id1 == 0 || id2 == 0 || id3 == 0) return

        val cb1 = dialog.findViewById<RadioButton>(id1) ?: return
        val cb2 = dialog.findViewById<RadioButton>(id2) ?: return
        val cb3 = dialog.findViewById<RadioButton>(id3) ?: return
        if (cb1.getTag(TAG_ENHANCED_MARKER) == true) return
        cb1.setTag(TAG_ENHANCED_MARKER, true)

        val qualityContainer = cb1.parent as? LinearLayout ?: return
        val sectionsContainer = qualityContainer.parent as? LinearLayout ?: return

        val tiers = ZuiScreenRecordConfig.computeTierResolutions(ctx)
        val base1 = ZuiScreenRecordConfig.readHostString(ctx, "settings_1080p", cb1.text.toString())
        val base2 = ZuiScreenRecordConfig.readHostString(ctx, "settings_720p", cb2.text.toString())
        val base3 = ZuiScreenRecordConfig.readHostString(ctx, "settings_640p", cb3.text.toString())
        cb1.text = "$base1 (${ZuiScreenRecordConfig.formatResolution(tiers.high.first, tiers.high.second)})"
        cb2.text = "$base2 (${ZuiScreenRecordConfig.formatResolution(tiers.medium.first, tiers.medium.second)})"
        cb3.text = "$base3 (${ZuiScreenRecordConfig.formatResolution(tiers.low.first, tiers.low.second)})"

        val ultraLabel = ZuiScreenRecordStrings.get(
            ctx,
            ZuiScreenRecordStrings.STRING_ULTRA_LABEL,
            ZuiScreenRecordStrings.FALLBACK_ULTRA_LABEL
        )
        val cbUltra = createStyledRadioButton(ctx, cb1).apply {
            text = "$ultraLabel (${ZuiScreenRecordConfig.formatResolution(tiers.ultra.first, tiers.ultra.second)})"
            contentDescription = text
        }
        val insertIdx = qualityContainer.indexOfChild(cb1).coerceAtLeast(0)
        qualityContainer.addView(cbUltra, insertIdx)

        val isUltra = ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx)
        if (isUltra) {
            cb1.isChecked = false
            cb2.isChecked = false
            cb3.isChecked = false
            cbUltra.isChecked = true
        }

        val state = FloatDialogState(
            context = ctx,
            cb1 = cb1,
            cb2 = cb2,
            cb3 = cb3,
            cbUltra = cbUltra,
            selectedFps = ZuiScreenRecordConfig.getTargetFps(ctx),
            selectedBitrateMbps = ZuiScreenRecordConfig.getTargetBitrateMbps(ctx)
        )

        val clearUltraOnCheck = CompoundButton.OnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                cbUltra.isChecked = false
            }
        }
        cb1.setOnCheckedChangeListener(clearUltraOnCheck)
        cb2.setOnCheckedChangeListener(clearUltraOnCheck)
        cb3.setOnCheckedChangeListener(clearUltraOnCheck)

        cbUltra.setOnClickListener {
            if (ZuiScreenRecordConfig.isRecording(ctx)) {
                cbUltra.isChecked = ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx)
                showRecordingBusyToast(ctx)
                return@setOnClickListener
            }
            cbUltra.isChecked = true
            cb1.isChecked = false
            cb2.isChecked = false
            cb3.isChecked = false
        }

        val dividerTemplate = res.getIdentifier("mView2", "id", ZuiScreenRecordConfig.HOST_PACKAGE)
            .takeIf { it != 0 }
            ?.let { dialog.findViewById<View>(it) }

        val accentColor = resolveAccentColor(ctx)
        val normalTextColor = cb1.currentTextColor

        val dropdownContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = copyMarginLayoutParams(qualityContainer.layoutParams, forceWrapHeight = true)
        }

        val fpsTitle = ZuiScreenRecordStrings.get(
            ctx,
            ZuiScreenRecordStrings.STRING_FPS_TITLE,
            ZuiScreenRecordStrings.FALLBACK_FPS_TITLE
        )
        val fpsOptions = ZuiScreenRecordConfig.getFpsOptions(ctx).toList()
        dropdownContainer.addView(
            buildDropdownRow(
                ctx = ctx,
                labelTemplate = cb1,
                title = fpsTitle,
                options = fpsOptions,
                labelFor = { fps -> ZuiScreenRecordConfig.formatFps(ctx, fps) },
                selectedValue = { state.selectedFps },
                onSelect = { chosen ->
                    if (ZuiScreenRecordConfig.isRecording(ctx)) {
                        showRecordingBusyToast(ctx)
                        false
                    } else {
                        state.selectedFps = chosen
                        true
                    }
                },
                accentColor = accentColor,
                normalTextColor = normalTextColor
            )
        )

        val bitrateTitle = ZuiScreenRecordStrings.get(
            ctx,
            ZuiScreenRecordStrings.STRING_BITRATE_TITLE,
            ZuiScreenRecordStrings.FALLBACK_BITRATE_TITLE
        )
        dropdownContainer.addView(
            buildDropdownRow(
                ctx = ctx,
                labelTemplate = cb1,
                title = bitrateTitle,
                options = ZuiScreenRecordConfig.BITRATE_MBPS_OPTIONS.toList(),
                labelFor = { mbps -> ZuiScreenRecordConfig.formatBitrate(ctx, mbps) },
                selectedValue = { state.selectedBitrateMbps },
                onSelect = { chosen ->
                    if (ZuiScreenRecordConfig.isRecording(ctx)) {
                        showRecordingBusyToast(ctx)
                        false
                    } else {
                        state.selectedBitrateMbps = chosen
                        true
                    }
                },
                accentColor = accentColor,
                normalTextColor = normalTextColor
            )
        )

        val afterQualityIdx = (sectionsContainer.indexOfChild(qualityContainer) + 1).coerceAtLeast(0)
        sectionsContainer.addView(cloneDividerView(ctx, dividerTemplate), afterQualityIdx)
        sectionsContainer.addView(dropdownContainer, afterQualityIdx + 1)

        floatDialogStates[dialog] = state
    }

    private fun createStyledRadioButton(ctx: Context, template: RadioButton): RadioButton {
        val styleId = ctx.resources.getIdentifier(
            "ScreenRecordRadioButton",
            "style",
            ZuiScreenRecordConfig.HOST_PACKAGE
        )
        val btn = if (styleId != 0) {
            RadioButton(ctx, null, 0, styleId)
        } else {
            RadioButton(ctx).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_PX, template.textSize)
                setTextColor(template.textColors)
                typeface = template.typeface
                template.buttonDrawable?.constantState?.newDrawable()?.mutate()?.let { buttonDrawable = it }
            }
        }
        btn.gravity = template.gravity
        btn.includeFontPadding = template.includeFontPadding
        btn.compoundDrawablePadding = template.compoundDrawablePadding
        btn.isFocusable = true
        btn.minimumHeight = template.minimumHeight
        btn.setPadding(
            template.paddingLeft,
            template.paddingTop,
            template.paddingRight,
            template.paddingBottom
        )
        btn.layoutParams = copyMarginLayoutParams(template.layoutParams)
        return btn
    }

    private fun copyMarginLayoutParams(
        lp: ViewGroup.LayoutParams?,
        forceWrapHeight: Boolean = false,
    ): LinearLayout.LayoutParams =
        if (lp is ViewGroup.MarginLayoutParams) {
            val targetHeight = if (forceWrapHeight) ViewGroup.LayoutParams.WRAP_CONTENT else lp.height
            LinearLayout.LayoutParams(lp.width, targetHeight).apply {
                setMargins(lp.leftMargin, lp.topMargin, lp.rightMargin, lp.bottomMargin)
                marginStart = lp.marginStart
                marginEnd = lp.marginEnd
            }
        } else {
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

    private fun cloneDividerView(ctx: Context, template: View?): View =
        View(ctx).apply {
            if (template != null) {
                template.background?.constantState?.newDrawable()?.mutate()?.let { background = it }
                val lp = template.layoutParams
                layoutParams = if (lp is ViewGroup.MarginLayoutParams) {
                    LinearLayout.LayoutParams(lp.width, lp.height).apply {
                        setMargins(lp.leftMargin, lp.topMargin, lp.rightMargin, lp.bottomMargin)
                        marginStart = lp.marginStart
                        marginEnd = lp.marginEnd
                    }
                } else {
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                }
            } else {
                setBackgroundColor(0x22888888)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                    val vMargin = dp(ctx, 8)
                    setMargins(0, vMargin, 0, vMargin)
                }
            }
        }

    private fun buildDropdownRow(
        ctx: Context,
        labelTemplate: TextView,
        title: String,
        options: List<Int>,
        labelFor: (Int) -> String,
        selectedValue: () -> Int,
        onSelect: (Int) -> Boolean,
        accentColor: Int,
        normalTextColor: Int,
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 44)
            setPadding(0, dp(ctx, 4), 0, dp(ctx, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val titleView = TextView(ctx).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_PX, labelTemplate.textSize)
            setTextColor(labelTemplate.textColors)
            typeface = labelTemplate.typeface
        }
        row.addView(
            titleView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(ctx, 12)
            }
        )

        val valueView = TextView(ctx).apply {
            text = labelFor(selectedValue())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(normalTextColor)
            maxLines = 1
        }
        val chevronView = TextView(ctx).apply {
            text = "▾"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(withAlpha(normalTextColor, 0x99))
            setPadding(dp(ctx, 6), 0, 0, 0)
        }

        val trigger = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 10).toFloat()
                setColor(withAlpha(normalTextColor, 0x14))
                setStroke(dp(ctx, 1), withAlpha(normalTextColor, 0x26))
            }
            isClickable = true
            isFocusable = true
            addView(valueView)
            addView(chevronView)
        }
        row.addView(trigger)

        var activePopup: ListPopupWindow? = null
        trigger.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                activePopup?.dismiss()
                activePopup = null
            }
        })

        val openDropdown = View.OnClickListener {
            if (ZuiScreenRecordConfig.isRecording(ctx)) {
                showRecordingBusyToast(ctx)
                return@OnClickListener
            }
            activePopup?.dismiss()
            val popup = createStyledListPopupWindow(
                ctx = ctx,
                anchor = trigger,
                options = options,
                labelFor = labelFor,
                selectedValue = selectedValue,
                accentColor = accentColor,
                normalTextColor = normalTextColor,
            ) { chosen ->
                if (onSelect(chosen)) {
                    valueView.text = labelFor(chosen)
                }
                activePopup = null
            }
            activePopup = popup
            popup.show()
        }
        trigger.setOnClickListener(openDropdown)
        row.setOnClickListener(openDropdown)
        return row
    }

    private fun createStyledListPopupWindow(
        ctx: Context,
        anchor: View,
        options: List<Int>,
        labelFor: (Int) -> String,
        selectedValue: () -> Int,
        accentColor: Int,
        normalTextColor: Int,
        onPicked: (Int) -> Unit,
    ): ListPopupWindow {
        val isDarkText = Color.luminance(normalTextColor) < 0.5f
        val fallbackBg = if (isDarkText) 0xFFFDFDFD.toInt() else 0xFF262628.toInt()
        val popupBgColor = ZuiScreenRecordConfig.readHostColor(ctx, "float_dialog_background_color", fallbackBg)
        val cornerRadiusPx = ZuiScreenRecordConfig.readHostDimenPx(
            ctx,
            "common_corner_radius_zui",
            dp(ctx, 16)
        ).toFloat()

        val popup = ListPopupWindow(ctx).apply {
            anchorView = anchor
            isModal = true
            width = maxOf(anchor.width, dp(ctx, 148))
            height = ViewGroup.LayoutParams.WRAP_CONTENT
            verticalOffset = dp(ctx, 4)
            setBackgroundDrawable(
                GradientDrawable().apply {
                    cornerRadius = cornerRadiusPx
                    setColor(popupBgColor)
                    setStroke(dp(ctx, 1), withAlpha(normalTextColor, 0x22))
                }
            )
        }

        val adapter = object : ArrayAdapter<Int>(ctx, 0, options) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val itemRow = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(ctx, 16), dp(ctx, 11), dp(ctx, 16), dp(ctx, 11))
                    addView(
                        TextView(ctx).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f) },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    addView(
                        TextView(ctx).apply {
                            text = "✓"
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            setPadding(dp(ctx, 8), 0, 0, 0)
                        }
                    )
                }
                val itemValue = getItem(position) ?: 0
                val isSelected = itemValue == selectedValue()
                val textTv = itemRow.getChildAt(0) as TextView
                val checkTv = itemRow.getChildAt(1) as TextView
                textTv.text = labelFor(itemValue)
                textTv.setTextColor(if (isSelected) accentColor else normalTextColor)
                checkTv.setTextColor(accentColor)
                checkTv.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
                return itemRow
            }
        }
        popup.setAdapter(adapter)
        popup.setOnItemClickListener { _, _, position, _ ->
            options.getOrNull(position)?.let(onPicked)
            popup.dismiss()
        }
        return popup
    }

    private fun installMediaCodecHooks() {
        try {
            val configureMethod = findMethod(
                MediaCodec::class.java,
                "configure",
                MediaFormat::class.java,
                Surface::class.java,
                MediaCrypto::class.java,
                Int::class.javaPrimitiveType
            )
            hookWithId(configureMethod, ID_MEDIACODEC_CONFIGURE) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val codec = chain.thisObject as? MediaCodec
                val format = chain.args.getOrNull(0) as? MediaFormat
                val flags = chain.args.getOrNull(3) as? Int ?: 0
                if (format == null || (flags and MediaCodec.CONFIGURE_FLAG_ENCODE) == 0) {
                    return@hookWithId chain.proceed()
                }
                val mime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull()
                if (mime == null || !mime.startsWith("video/")) {
                    return@hookWithId chain.proceed()
                }

                val ultraRes = ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx)
                val targetFps = ZuiScreenRecordConfig.getTargetFps(ctx)
                val targetBitrateMbps = ZuiScreenRecordConfig.getTargetBitrateMbps(ctx)
                if (!ultraRes && targetFps <= 0 && targetBitrateMbps <= 0) {
                    activeRecordVideoSize = null
                    return@hookWithId chain.proceed()
                }

                val origW = readIntFormatKey(format, MediaFormat.KEY_WIDTH, 0)
                val origH = readIntFormatKey(format, MediaFormat.KEY_HEIGHT, 0)
                val origFps = readIntFormatKey(format, MediaFormat.KEY_FRAME_RATE, 30)
                val origBitrate = readIntFormatKey(format, MediaFormat.KEY_BIT_RATE, 0)
                val hasOrigRepeat = format.containsKey(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER)
                val origRepeat = if (hasOrigRepeat) {
                    runCatching { format.getLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER) }.getOrNull()
                } else {
                    null
                }
                val hadMaxFps = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    format.containsKey(MediaFormat.KEY_MAX_FPS_TO_ENCODER)
                val origMaxFps = if (hadMaxFps && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { format.getFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER) }.getOrNull()
                } else {
                    null
                }

                val videoCaps = runCatching {
                    codec?.codecInfo?.getCapabilitiesForType(mime)?.videoCapabilities
                }.getOrNull()

                var finalW = origW
                var finalH = origH
                if (ultraRes && origW > 0 && origH > 0) {
                    val (nw, nh) = ZuiScreenRecordConfig.computeNativeEncodeSize(ctx, videoCaps, origW, origH)
                    finalW = nw
                    finalH = nh
                    format.setInteger(MediaFormat.KEY_WIDTH, finalW)
                    format.setInteger(MediaFormat.KEY_HEIGHT, finalH)
                    activeRecordVideoSize = finalW to finalH
                } else {
                    activeRecordVideoSize = null
                }

                if (targetFps > 0) {
                    val maxSupportedFps = if (finalW > 0 && finalH > 0 && videoCaps != null) {
                        runCatching { videoCaps.getSupportedFrameRatesFor(finalW, finalH).upper.toInt() }
                            .getOrNull()
                    } else {
                        null
                    }
                    val effectiveFps = if (maxSupportedFps != null && maxSupportedFps > 0) {
                        targetFps.coerceAtMost(maxSupportedFps)
                    } else {
                        targetFps
                    }.coerceAtLeast(1)
                    format.setInteger(MediaFormat.KEY_FRAME_RATE, effectiveFps)
                    format.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 1_000_000L / effectiveFps)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        format.setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER, effectiveFps.toFloat())
                    }
                }

                val desiredBitrate = when {
                    targetBitrateMbps > 0 -> targetBitrateMbps * 1_000_000
                    ultraRes && origBitrate > 0 && origW > 0 && origH > 0 && finalW * finalH > origW * origH -> {
                        val ratio = (finalW.toDouble() * finalH.toDouble()) / (origW.toDouble() * origH.toDouble())
                        (origBitrate.toDouble() * ratio).roundToInt()
                    }
                    else -> 0
                }
                if (desiredBitrate > 0) {
                    val clampedBitrate = clampBitrate(desiredBitrate, videoCaps)
                    format.setInteger(MediaFormat.KEY_BIT_RATE, clampedBitrate)
                }

                try {
                    return@hookWithId chain.proceed()
                } catch (t: Throwable) {
                    logger.warn("Enhanced MediaCodec.configure failed, falling back to stock format: ${t.message}")
                    if (origW > 0) format.setInteger(MediaFormat.KEY_WIDTH, origW)
                    if (origH > 0) format.setInteger(MediaFormat.KEY_HEIGHT, origH)
                    if (origFps > 0) format.setInteger(MediaFormat.KEY_FRAME_RATE, origFps)
                    if (origBitrate > 0) format.setInteger(MediaFormat.KEY_BIT_RATE, origBitrate)
                    if (hasOrigRepeat && origRepeat != null) {
                        format.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, origRepeat)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        if (hadMaxFps && origMaxFps != null) {
                            format.setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER, origMaxFps)
                        } else {
                            format.removeKey(MediaFormat.KEY_MAX_FPS_TO_ENCODER)
                        }
                    }
                    activeRecordVideoSize = null
                    return@hookWithId chain.proceed()
                }
            }
            logger.info("Installed MediaCodec.configure hook")
        } catch (t: Throwable) {
            logger.error("Failed to hook MediaCodec.configure", t)
        }
    }

    private fun installVirtualDisplayHooks() {
        try {
            val createVdMethod = findMethod(
                MediaProjection::class.java,
                "createVirtualDisplay",
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Surface::class.java,
                VirtualDisplay.Callback::class.java,
                Handler::class.java
            )
            hookWithId(createVdMethod, ID_VD_LEGACY) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val name = chain.args.getOrNull(0) as? String
                if (name != RECORDING_DISPLAY_NAME) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val argW = chain.args.getOrNull(1) as? Int ?: return@hookWithId chain.proceed()
                val argH = chain.args.getOrNull(2) as? Int ?: return@hookWithId chain.proceed()
                val targetSize = resolveTargetVirtualDisplaySize(ctx, argW, argH) ?: return@hookWithId chain.proceed()
                val args = chain.args.toMutableList()
                args[1] = targetSize.first
                args[2] = targetSize.second
                chain.proceed(args.toTypedArray())
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook MediaProjection.createVirtualDisplay", t)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val builderCtor = VirtualDisplayConfig.Builder::class.java.getConstructor(
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                )
                hookWithId(builderCtor, ID_VD_CONFIG_BUILDER) { chain ->
                    if (!isEnabled()) return@hookWithId chain.proceed()
                    val name = chain.args.getOrNull(0) as? String
                    if (name != RECORDING_DISPLAY_NAME) return@hookWithId chain.proceed()
                    val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                    val argW = chain.args.getOrNull(1) as? Int ?: return@hookWithId chain.proceed()
                    val argH = chain.args.getOrNull(2) as? Int ?: return@hookWithId chain.proceed()
                    val targetSize = resolveTargetVirtualDisplaySize(ctx, argW, argH)
                        ?: return@hookWithId chain.proceed()
                    val args = chain.args.toMutableList()
                    args[1] = targetSize.first
                    args[2] = targetSize.second
                    chain.proceed(args.toTypedArray())
                }
            }.onFailure { logger.warn("VirtualDisplayConfig.Builder hook failed: ${it.message}") }
        }
    }

    private fun resolveTargetVirtualDisplaySize(
        ctx: Context,
        origW: Int,
        origH: Int,
    ): Pair<Int, Int>? {
        if (!ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx)) return null
        activeRecordVideoSize?.let { return it }
        val caps = ZuiScreenRecordConfig.resolvePrimaryVideoCapabilities(ctx)
        return ZuiScreenRecordConfig.computeNativeEncodeSize(ctx, caps, origW, origH)
    }

    private fun installMediaRecorderFallbackHooks() {
        runCatching {
            val setSizeMethod = findMethod(
                MediaRecorder::class.java,
                "setVideoSize",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            hookWithId(setSizeMethod, ID_MR_VIDEO_SIZE) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                if (!ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx)) {
                    activeRecordVideoSize = null
                    return@hookWithId chain.proceed()
                }
                val origW = chain.args.getOrNull(0) as? Int ?: return@hookWithId chain.proceed()
                val origH = chain.args.getOrNull(1) as? Int ?: return@hookWithId chain.proceed()
                val caps = ZuiScreenRecordConfig.resolvePrimaryVideoCapabilities(ctx)
                val (nw, nh) = ZuiScreenRecordConfig.computeNativeEncodeSize(ctx, caps, origW, origH)
                activeRecordVideoSize = nw to nh
                val args = chain.args.toMutableList()
                args[0] = nw
                args[1] = nh
                chain.proceed(args.toTypedArray())
            }

            val setFpsMethod = findMethod(
                MediaRecorder::class.java,
                "setVideoFrameRate",
                Int::class.javaPrimitiveType
            )
            hookWithId(setFpsMethod, ID_MR_VIDEO_FPS) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val targetFps = ZuiScreenRecordConfig.getTargetFps(ctx)
                if (targetFps <= 0) return@hookWithId chain.proceed()
                val caps = ZuiScreenRecordConfig.resolvePrimaryVideoCapabilities(ctx)
                val maxFps = caps?.supportedFrameRates?.upper
                val effectiveFps = if (maxFps != null && maxFps > 0) {
                    targetFps.coerceAtMost(maxFps)
                } else {
                    targetFps
                }.coerceAtLeast(1)
                val args = chain.args.toMutableList()
                args[0] = effectiveFps
                chain.proceed(args.toTypedArray())
            }

            val setBitrateMethod = findMethod(
                MediaRecorder::class.java,
                "setVideoEncodingBitRate",
                Int::class.javaPrimitiveType
            )
            hookWithId(setBitrateMethod, ID_MR_VIDEO_BITRATE) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val mbps = ZuiScreenRecordConfig.getTargetBitrateMbps(ctx)
                if (mbps <= 0) return@hookWithId chain.proceed()
                val caps = ZuiScreenRecordConfig.resolvePrimaryVideoCapabilities(ctx)
                val clamped = clampBitrate(mbps * 1_000_000, caps)
                val args = chain.args.toMutableList()
                args[0] = clamped
                chain.proceed(args.toTypedArray())
            }

            val setProfileMethod = findMethod(
                MediaRecorder::class.java,
                "setVideoEncodingProfileLevel",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            hookWithId(setProfileMethod, ID_MR_PROFILE_LEVEL) { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val ctx = resolveApplicationContext() ?: return@hookWithId chain.proceed()
                val needsBypass = ZuiScreenRecordConfig.isUltraResolutionEnabled(ctx) ||
                    ZuiScreenRecordConfig.getTargetFps(ctx) > 30 ||
                    ZuiScreenRecordConfig.getTargetBitrateMbps(ctx) >= 16
                if (needsBypass) null else chain.proceed()
            }
        }.onFailure { logger.warn("MediaRecorder fallback hooks failed: ${it.message}") }
    }

    private fun readIntFormatKey(format: MediaFormat, key: String, fallback: Int): Int =
        if (format.containsKey(key)) {
            runCatching { format.getInteger(key) }.getOrDefault(fallback)
        } else {
            fallback
        }

    private fun clampBitrate(bitrate: Int, caps: MediaCodecInfo.VideoCapabilities?): Int {
        val range = caps?.bitrateRange ?: return bitrate.coerceAtLeast(100_000)
        return bitrate.coerceIn(range.lower, range.upper)
    }

    private fun showRecordingBusyToast(context: Context) {
        val hostMsg = ZuiScreenRecordConfig.readHostString(
            context,
            "screen_capture_recoding_can_not_set",
            ""
        )
        val msg = hostMsg.ifEmpty {
            ZuiScreenRecordStrings.get(
                context,
                ZuiScreenRecordStrings.STRING_RECORDING_BUSY_MESSAGE,
                ZuiScreenRecordStrings.FALLBACK_RECORDING_BUSY_MESSAGE
            )
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    private fun resolveAccentColor(context: Context): Int {
        val tv = TypedValue()
        if (context.theme.resolveAttribute(android.R.attr.colorAccent, tv, true) && tv.data != 0) {
            return tv.data
        }
        return FALLBACK_ACCENT_COLOR
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    companion object {
        private const val PROCESS_RECORDER = "com.zui.screenrecorder"
        private const val RECORDING_DISPLAY_NAME = "Recording Display"

        private const val CLASS_SIZE_SETTINGS_FRAGMENT =
            "com.zui.screenrecorder.settings.ScreenRecordSizeSettingsFragment"
        private const val CLASS_MAIN_SETTINGS_FRAGMENT =
            "com.zui.screenrecorder.settings.ScreenRecordSettingsFragment"
        private const val CLASS_PREF_FRAGMENT = "androidx.preference.PreferenceFragment"
        private const val CLASS_PREF_GROUP = "androidx.preference.PreferenceGroup"
        private const val CLASS_PREF = "androidx.preference.Preference"
        private const val CLASS_PREF_VIEW_HOLDER = "androidx.preference.PreferenceViewHolder"
        private const val CLASS_TWO_STATE_PREF = "androidx.preference.TwoStatePreference"
        private const val CLASS_RADIO_PREF =
            "com.zui.screenrecorder.settings.ScreenRecordRadioButtonPreference"
        private const val CLASS_ZUI_ARROW_PREF = "zui.appcompat.preference.PreferenceWithArrow"
        private const val CLASS_ZUI_PREF = "zui.appcompat.preference.Preference"
        private const val CLASS_ZUI_DIALOG_BUILDER = $$"zui.app.MessageDialog$Builder"

        private const val KEY_SIZE_CATEGORY = "screenrecorder_preferecnescreen_size_setting_category"
        private const val KEY_1080P = "settings_1080p"
        private const val KEY_720P = "settings_720p"
        private const val KEY_640P = "settings_640p"
        private const val KEY_ULTRA_PREF = "settings_ztool_native"

        private const val KEY_RECORDER_CATEGORY = "pre_category_screen_recorder_setting"
        private const val KEY_RECORDER_SHORTCUT = "pre_screen_recorder_shortcut"
        private const val KEY_MAIN_RESOLUTION = "pre_resolution_setting"
        private const val KEY_MAIN_FPS = "pre_ztool_fps_setting"
        private const val KEY_MAIN_BITRATE = "pre_ztool_bitrate_setting"
        private const val KEY_MAIN_SOUND_SOURCE = "pre_sound_source"
        private const val KEY_MAIN_SHOW_TOUCH = "pre_show_touch_point_setting"

        private const val TAG_ENHANCED_MARKER = 0x7A540001
        private const val FALLBACK_ACCENT_COLOR = 0xFF2B6BF3.toInt()

        private const val ID_ARROW_PREF_BIND = "zui_sr_enhance_arrow_pref_bind"
        private const val ID_RADIO_PREF_BIND = "zui_sr_enhance_radio_pref_bind"
        private const val ID_SIZE_ON_CREATE = "zui_sr_enhance_size_on_create"
        private const val ID_SIZE_ON_RESUME = "zui_sr_enhance_size_on_resume"
        private const val ID_SIZE_UPDATE_UI = "zui_sr_enhance_size_update_ui"
        private const val ID_SIZE_PREF_CLICK = "zui_sr_enhance_size_pref_click"
        private const val ID_MAIN_ON_CREATE = "zui_sr_enhance_main_on_create"
        private const val ID_MAIN_ON_DESTROY_VIEW = "zui_sr_enhance_main_on_destroy_view"
        private const val ID_MAIN_ON_RESUME = "zui_sr_enhance_main_on_resume"
        private const val ID_MAIN_PREF_CLICK = "zui_sr_enhance_main_pref_click"
        private const val ID_FLOAT_POSITIVE_BTN = "zui_sr_enhance_float_positive_btn"
        private const val ID_FLOAT_DIALOG_SHOW = "zui_sr_enhance_float_dialog_show"
        private const val ID_MEDIACODEC_CONFIGURE = "zui_sr_enhance_mediacodec_configure"
        private const val ID_VD_LEGACY = "zui_sr_enhance_vd_legacy"
        private const val ID_VD_CONFIG_BUILDER = "zui_sr_enhance_vd_config_builder"
        private const val ID_MR_VIDEO_SIZE = "zui_sr_enhance_mr_video_size"
        private const val ID_MR_VIDEO_FPS = "zui_sr_enhance_mr_video_fps"
        private const val ID_MR_VIDEO_BITRATE = "zui_sr_enhance_mr_video_bitrate"
        private const val ID_MR_PROFILE_LEVEL = "zui_sr_enhance_mr_profile_level"
    }
}
