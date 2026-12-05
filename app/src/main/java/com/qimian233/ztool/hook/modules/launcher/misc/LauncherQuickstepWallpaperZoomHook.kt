package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.app.Activity
import android.app.WallpaperManager
import android.graphics.PointF
import android.os.IBinder
import android.view.MotionEvent
import com.google.gson.JsonObject
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max

/**
 * Controls QuickStep Recents wallpaper zoom in ZUX Launcher across three active modes:
 * continuous, gesture-start trigger, or disabled.
 */
@SuppressLint("PrivateApi")
class LauncherQuickstepWallpaperZoomHook : AppHookModule() {

    private var lastSentProgress = 0f
    private var homeDragActive = false
    private var bridgeStartProgress = 0f
    private var cachedWallpaperManager: WallpaperManager? = null
    private var setWallpaperZoomOutMethod: Method? = null

    private val suppressZoomDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.LAUNCHER.packageName) return
        val classLoader = param.defaultClassLoader

        setWallpaperZoomOutMethod = try {
            findMethod(
                WallpaperManager::class.java,
                "setWallpaperZoomOut",
                IBinder::class.java,
                Float::class.javaPrimitiveType
            ).apply { isAccessible = true }
        } catch (t: Throwable) {
            logger.error("Failed to resolve WallpaperManager.setWallpaperZoomOut", t)
            null
        }

        val module = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
            ?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM)

        val statefulActivityClass: Class<*>
        val getZoomUtilsMethod: Method
        val zoomUtilsZoomMethod: Method
        try {
            statefulActivityClass = classLoader.loadClass(STATEFUL_ACTIVITY)
            getZoomUtilsMethod = findMethod(statefulActivityClass, "getWallpaperZoomUtils")
            val zoomUtilsClass = getZoomUtilsMethod.returnType
            zoomUtilsZoomMethod = resolveZoomUtilsMethod(zoomUtilsClass, module)
                ?: throw NoSuchMethodException("No void(boolean) zoom method on ${zoomUtilsClass.name}")
        } catch (t: Throwable) {
            logger.error("Failed to resolve StatefulActivity wallpaper zoom utils", t)
            return
        }

        val launcherStateClass = loadClassOrNull(classLoader, LAUNCHER_STATE)
        val ordinalField = launcherStateClass?.let { optionalField(it, "ordinal") }

        hookZoomUtilsGate(zoomUtilsZoomMethod)
        hookStateSuppressors(
            classLoader,
            statefulActivityClass,
            launcherStateClass,
            ordinalField
        )
        hookQuickSwitchDetector(
            classLoader,
            statefulActivityClass,
            getZoomUtilsMethod,
            zoomUtilsZoomMethod,
            module
        )
        hookHomeOverviewTouchController(
            classLoader,
            statefulActivityClass,
            getZoomUtilsMethod,
            zoomUtilsZoomMethod,
            module
        )
        hookDepthController(classLoader, ordinalField, module)
        hookAppSwipeUpHandlers(
            classLoader,
            statefulActivityClass,
            getZoomUtilsMethod,
            zoomUtilsZoomMethod
        )
        logger.info("LauncherQuickstepWallpaperZoomHook installed")
    }

    private fun resolveZoomUtilsMethod(zoomUtilsClass: Class<*>, module: JsonObject?): Method? {
        val indexedName = readString(module, DexIndexConstants.Keys.WALLPAPER_ZOOM_UTILS_METHOD)
        if (indexedName != null) {
            optionalMethod(zoomUtilsClass, indexedName, Boolean::class.javaPrimitiveType)
                ?.takeIf { it.returnType == Void.TYPE }
                ?.let { return it }
        }
        optionalMethod(zoomUtilsClass, "zoom", Boolean::class.javaPrimitiveType)
            ?.takeIf { it.returnType == Void.TYPE }
            ?.let { return it }
        return zoomUtilsClass.declaredMethods.singleOrNull { method ->
            method.parameterTypes.size == 1 &&
                method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
                method.returnType == Void.TYPE
        }?.apply { isAccessible = true }
    }

    private fun hookZoomUtilsGate(zoomUtilsZoomMethod: Method) {
        try {
            hookWithId(zoomUtilsZoomMethod, "launcher_quickstep_zoom_utils_gate") { chain ->
                val depth = suppressZoomDepth.get() ?: 0
                if (isEnabled() && depth > 0 && currentMode() != WallpaperZoomModes.GESTURE_START) {
                    return@hookWithId null
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            logger.warn("Failed to hook zoom utils gate: ${t.message}")
        }
    }

    private fun hookStateSuppressors(
        classLoader: ClassLoader,
        statefulActivityClass: Class<*>,
        launcherStateClass: Class<*>?,
        ordinalField: Field?
    ) {
        val stateHooks = listOf(
            OVERVIEW_STATE to "launcher_quickstep_suppress_overview",
            BACKGROUND_APP_STATE to "launcher_quickstep_suppress_bgapp"
        )
        for ((className, hookId) in stateHooks) {
            try {
                val cls = classLoader.loadClass(className)
                val method = findMethod(cls, "onStateEnabled", statefulActivityClass)
                hookWithId(method, hookId) { chain ->
                    withZoomSuppressed { chain.proceed() }
                }
            } catch (t: Throwable) {
                logger.warn("Failed to hook $className.onStateEnabled: ${t.message}")
            }
        }

        if (launcherStateClass != null) {
            try {
                val method = findMethod(launcherStateClass, "onStateEnabled", statefulActivityClass)
                hookWithId(method, "launcher_quickstep_suppress_normal") { chain ->
                    val result = withZoomSuppressed { chain.proceed() }
                    if (isEnabled() && currentMode() == WallpaperZoomModes.CONTINUOUS) {
                        val state = chain.thisObject
                        val activity = chain.getArg(0) as? Activity
                        val ordinal = if (state != null && ordinalField != null) {
                            ordinalField.getInt(state)
                        } else {
                            -1
                        }
                        if (ordinal == ORDINAL_NORMAL && activity != null) {
                            homeDragActive = false
                            bridgeStartProgress = 0f
                            dispatchZoom(activity, 0f)
                        }
                    }
                    result
                }
            } catch (t: Throwable) {
                logger.warn("Failed to hook LauncherState.onStateEnabled: ${t.message}")
            }
        }
    }

    private fun hookQuickSwitchDetector(
        classLoader: ClassLoader,
        statefulActivityClass: Class<*>,
        getZoomUtilsMethod: Method,
        zoomUtilsZoomMethod: Method,
        module: JsonObject?
    ) {
        try {
            val detectorClass = classLoader.loadClass(BOTH_AXES_SWIPE_DETECTOR)
            val mListenerField = resolveDetectorListenerField(classLoader, detectorClass, module)
                ?: throw NoSuchFieldException("mListener in ${detectorClass.name}")

            val indexedLauncherName = readString(
                module,
                DexIndexConstants.Keys.WALLPAPER_ZOOM_QUICKSWITCH_LAUNCHER_FIELD
            )
            val indexedXRangeName = readString(
                module,
                DexIndexConstants.Keys.WALLPAPER_ZOOM_QUICKSWITCH_XRANGE_FIELD
            )
            val listenerFieldsCache = ConcurrentHashMap<Class<*>, QuickSwitchFields>()

            fun fieldsFor(listener: Any): QuickSwitchFields {
                val cls = listener.javaClass
                return listenerFieldsCache[cls] ?: resolveQuickSwitchFields(
                    cls,
                    indexedLauncherName,
                    indexedXRangeName
                ).also { listenerFieldsCache.putIfAbsent(cls, it) }
            }

            val dragStartMethod = findMethod(
                detectorClass,
                "reportDragStartInternal",
                Boolean::class.javaPrimitiveType
            )
            hookWithId(dragStartMethod, "launcher_quickstep_quickswitch_start") { chain ->
                val result = chain.proceed()
                if (!isEnabled() || currentMode() != WallpaperZoomModes.GESTURE_START) {
                    return@hookWithId result
                }
                val isSettling = chain.getArg(0) as Boolean
                if (!isSettling) {
                    val detector = chain.thisObject ?: return@hookWithId result
                    val listener = mListenerField.get(detector) ?: return@hookWithId result
                    val launcher = fieldsFor(listener).launcherField?.get(listener)
                    if (launcher != null && statefulActivityClass.isInstance(launcher)) {
                        getZoomUtilsMethod.invoke(launcher)?.let {
                            zoomUtilsZoomMethod.invoke(it, true)
                        }
                    }
                }
                result
            }

            val draggingMethod = findMethod(
                detectorClass,
                "reportDraggingInternal",
                PointF::class.java,
                MotionEvent::class.java
            )
            hookWithId(draggingMethod, "launcher_quickstep_suppress_quickswitch") { chain ->
                val result = withZoomSuppressed { chain.proceed() }
                if (!isEnabled() || currentMode() != WallpaperZoomModes.CONTINUOUS) {
                    return@hookWithId result
                }
                val detector = chain.thisObject ?: return@hookWithId result
                val point = chain.getArg(0) as? PointF ?: return@hookWithId result
                val listener = mListenerField.get(detector) ?: return@hookWithId result
                val fields = fieldsFor(listener)
                val launcher = fields.launcherField?.get(listener) as? Activity
                    ?: return@hookWithId result
                val xRange = fields.xRangeField?.getFloat(listener) ?: 0f
                if (xRange > 0f) {
                    val progress = (max(0f, point.x) / xRange).coerceIn(0f, 1f)
                    dispatchZoom(launcher, progress)
                }
                result
            }
        } catch (t: Throwable) {
            logger.warn("Failed to hook BothAxesSwipeDetector: ${t.message}")
        }
    }

    private fun resolveDetectorListenerField(
        classLoader: ClassLoader,
        detectorClass: Class<*>,
        module: JsonObject?
    ): Field? {
        val indexedName = readString(module, DexIndexConstants.Keys.WALLPAPER_ZOOM_DETECTOR_LISTENER_FIELD)
        if (indexedName != null) {
            optionalField(detectorClass, indexedName)
                ?.takeIf { !Modifier.isStatic(it.modifiers) && !it.type.isPrimitive }
                ?.let { return it }
        }
        val listenerInterface = loadClassOrNull(classLoader, BOTH_AXES_SWIPE_DETECTOR_LISTENER)
        if (listenerInterface != null) {
            detectorClass.declaredFields.singleOrNull {
                !Modifier.isStatic(it.modifiers) && it.type == listenerInterface
            }?.apply { isAccessible = true }?.let { return it }
        }
        return optionalField(detectorClass, "mListener")
            ?.takeIf { !Modifier.isStatic(it.modifiers) }
    }

    private fun resolveQuickSwitchFields(
        concreteClass: Class<*>,
        indexedLauncherName: String?,
        indexedXRangeName: String?
    ): QuickSwitchFields {
        val launcherField = resolveActivityField(concreteClass, indexedLauncherName)
        val xRangeField = resolveTypedField(
            concreteClass,
            indexedXRangeName,
            "mXRange",
            Float::class.javaPrimitiveType!!
        )
        return QuickSwitchFields(launcherField, xRangeField)
    }

    private fun hookHomeOverviewTouchController(
        classLoader: ClassLoader,
        statefulActivityClass: Class<*>,
        getZoomUtilsMethod: Method,
        zoomUtilsZoomMethod: Method,
        module: JsonObject?
    ) {
        try {
            val ctrlClass = classLoader.loadClass(NO_BUTTON_NAVBAR_TO_OVERVIEW_CONTROLLER)
            val indexedHandlingName = readString(
                module,
                DexIndexConstants.Keys.WALLPAPER_ZOOM_HOME_HANDLING_METHOD
            )
            val handlingOverviewMethod = indexedHandlingName?.let { name ->
                optionalMethod(ctrlClass, name)?.takeIf { it.returnType == Boolean::class.javaPrimitiveType }
            } ?: findMethod(ctrlClass, "handlingOverviewAnim")
            val mLauncherField = resolveActivityField(
                ctrlClass,
                readString(module, DexIndexConstants.Keys.WALLPAPER_ZOOM_HOME_LAUNCHER_FIELD)
            ) ?: throw NoSuchFieldException("mLauncher in ${ctrlClass.name}")
            val mStartedOverviewField = resolveTypedField(
                ctrlClass,
                readString(module, DexIndexConstants.Keys.WALLPAPER_ZOOM_HOME_STARTED_FIELD),
                "mStartedOverview",
                Boolean::class.javaPrimitiveType!!
            ) ?: throw NoSuchFieldException("mStartedOverview in ${ctrlClass.name}")

            val onDragStartMethod = findMethod(
                ctrlClass,
                "onDragStart",
                Boolean::class.javaPrimitiveType,
                Float::class.javaPrimitiveType
            )
            hookWithId(onDragStartMethod, "launcher_quickstep_home_drag_start") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                val ctrl = chain.thisObject ?: return@hookWithId result
                val launcher = mLauncherField.get(ctrl) as? Activity ?: return@hookWithId result
                if (!(handlingOverviewMethod.invoke(ctrl) as Boolean)) {
                    return@hookWithId result
                }
                val mode = currentMode()
                if (mode == WallpaperZoomModes.GESTURE_START) {
                    if (statefulActivityClass.isInstance(launcher)) {
                        getZoomUtilsMethod.invoke(launcher)?.let {
                            zoomUtilsZoomMethod.invoke(it, true)
                        }
                    }
                } else if (mode == WallpaperZoomModes.CONTINUOUS) {
                    homeDragActive = true
                    bridgeStartProgress = 0f
                }
                result
            }

            val updateProgressMethod = findMethod(
                ctrlClass,
                "updateProgress",
                Float::class.javaPrimitiveType
            )
            hookWithId(updateProgressMethod, "launcher_quickstep_home_progress") { chain ->
                val result = chain.proceed()
                if (!isEnabled() || currentMode() != WallpaperZoomModes.CONTINUOUS) {
                    return@hookWithId result
                }
                val ctrl = chain.thisObject ?: return@hookWithId result
                val launcher = mLauncherField.get(ctrl) as? Activity ?: return@hookWithId result
                if ((handlingOverviewMethod.invoke(ctrl) as Boolean) &&
                    !mStartedOverviewField.getBoolean(ctrl)
                ) {
                    val f = chain.getArg(0) as Float
                    val mapped = (f * 3.0f).coerceIn(0f, 0.85f)
                    bridgeStartProgress = mapped
                    dispatchZoom(launcher, mapped)
                }
                result
            }

            val onDragEndMethod = findMethod(
                ctrlClass,
                "onDragEnd",
                Float::class.javaPrimitiveType
            )
            hookWithId(onDragEndMethod, "launcher_quickstep_home_drag_end") { chain ->
                val result = chain.proceed()
                if (isEnabled()) {
                    homeDragActive = false
                }
                result
            }
        } catch (t: Throwable) {
            logger.warn("Failed to hook NoButtonNavbarToOverviewTouchController: ${t.message}")
        }
    }

    private fun hookDepthController(
        classLoader: ClassLoader,
        ordinalField: Field?,
        module: JsonObject?
    ) {
        try {
            val depthClass = classLoader.loadClass(BASE_DEPTH_CONTROLLER_IMPL)
            val indexedSetDepthName = readString(
                module,
                DexIndexConstants.Keys.WALLPAPER_ZOOM_DEPTH_SET_METHOD
            )
            val setDepthMethod = indexedSetDepthName?.let { name ->
                optionalMethod(depthClass, name, Float::class.javaPrimitiveType)
                    ?.takeIf { it.returnType == Void.TYPE }
            } ?: findMethod(depthClass, "setDepth", Float::class.javaPrimitiveType)
            val mContainerField = findField(depthClass, "mContainer")
            val mDepthField = resolveTypedField(
                depthClass,
                readString(module, DexIndexConstants.Keys.WALLPAPER_ZOOM_DEPTH_FIELD),
                "mDepth",
                Float::class.javaPrimitiveType!!
            ) ?: throw NoSuchFieldException("mDepth in ${depthClass.name}")

            val launcherClass = loadClassOrNull(classLoader, LAUNCHER_CLASS)
            val getStateManagerMethod = launcherClass?.let { optionalMethod(it, "getStateManager") }
            val mStateManagerField = launcherClass?.let { optionalField(it, "mStateManager") }
            val smClass = getStateManagerMethod?.returnType ?: mStateManagerField?.type
            val getStateMethod = smClass?.let { optionalMethod(it, "getState") }
            val getTargetStateMethod = smClass?.let { optionalMethod(it, "getTargetState") }
            val mStateField = smClass?.let { optionalField(it, "mState") }
            val mConfigField = smClass?.let { optionalField(it, "mConfig") }
            val mTargetStateField = mConfigField?.type?.let { optionalField(it, "targetState") }

            hookWithId(setDepthMethod, "launcher_quickstep_depth_follow") { chain ->
                val result = chain.proceed()
                if (!isEnabled() || currentMode() != WallpaperZoomModes.CONTINUOUS) {
                    return@hookWithId result
                }
                val ctrl = chain.thisObject ?: return@hookWithId result
                val activity = mContainerField.get(ctrl) as? Activity ?: return@hookWithId result
                if (homeDragActive) {
                    return@hookWithId result
                }

                var currentOrdinal = -1
                var targetOrdinal = -1
                val canReadCurState = getStateMethod != null || mStateField != null
                val canReadTargetState = getTargetStateMethod != null ||
                    (mConfigField != null && mTargetStateField != null)
                if (launcherClass != null && launcherClass.isInstance(activity) &&
                    (getStateManagerMethod != null || mStateManagerField != null) &&
                    canReadCurState && canReadTargetState && ordinalField != null
                ) {
                    val sm = getStateManagerMethod?.invoke(activity) ?: mStateManagerField?.get(activity)
                    val curState = sm?.let {
                        if (getStateMethod != null) getStateMethod.invoke(it) else mStateField?.get(it)
                    }
                    val tgtState = sm?.let {
                        if (getTargetStateMethod != null) {
                            getTargetStateMethod.invoke(it)
                        } else {
                            mConfigField?.get(it)?.let { cfg -> mTargetStateField?.get(cfg) }
                        }
                    }
                    if (curState != null && ordinalField.declaringClass.isInstance(curState)) {
                        currentOrdinal = ordinalField.getInt(curState)
                    }
                    targetOrdinal = if (tgtState != null && ordinalField.declaringClass.isInstance(tgtState)) {
                        ordinalField.getInt(tgtState)
                    } else {
                        currentOrdinal
                    }
                    if ((currentOrdinal == ORDINAL_ALL_APPS || targetOrdinal == ORDINAL_ALL_APPS) &&
                        currentOrdinal !in OVERVIEW_FAMILY_ORDINALS &&
                        targetOrdinal !in OVERVIEW_FAMILY_ORDINALS
                    ) {
                        return@hookWithId result
                    }
                }

                val depth = mDepthField.getFloat(ctrl)
                val progress = if (targetOrdinal in OVERVIEW_BRIDGE_ORDINALS && bridgeStartProgress > 0f) {
                    val t = ((depth - 0.05f) / 0.95f).coerceIn(0f, 1f)
                    bridgeStartProgress + t * (1f - bridgeStartProgress)
                } else {
                    depth.coerceIn(0f, 1f)
                }
                if (depth >= 0.99f || depth <= 0.01f) {
                    bridgeStartProgress = 0f
                }
                dispatchZoom(activity, progress)
                result
            }
        } catch (t: Throwable) {
            logger.warn("Failed to hook BaseDepthControllerImpl.setDepth: ${t.message}")
        }
    }

    private fun hookAppSwipeUpHandlers(
        classLoader: ClassLoader,
        statefulActivityClass: Class<*>,
        getZoomUtilsMethod: Method,
        zoomUtilsZoomMethod: Method
    ) {
        try {
            val logicClass = classLoader.loadClass(SWIPE_UP_ANIMATION_LOGIC)
            val absHandlerClass = classLoader.loadClass(ABS_SWIPE_UP_HANDLER)
            val mCurrentShiftField = findField(logicClass, "mCurrentShift")
            val mValueField = findField(mCurrentShiftField.type, "value")
            val mContainerField = findField(absHandlerClass, "mContainer")

            val gestureStartedMethod = findMethod(
                absHandlerClass,
                "onGestureStarted",
                Boolean::class.javaPrimitiveType
            )
            hookWithId(gestureStartedMethod, "launcher_quickstep_app_gesture_start") { chain ->
                val result = chain.proceed()
                if (!isEnabled() || currentMode() != WallpaperZoomModes.GESTURE_START) {
                    return@hookWithId result
                }
                val handler = chain.thisObject ?: return@hookWithId result
                val container = mContainerField.get(handler)
                if (container != null && statefulActivityClass.isInstance(container)) {
                    getZoomUtilsMethod.invoke(container)?.let {
                        zoomUtilsZoomMethod.invoke(it, true)
                    }
                }
                result
            }

            val updateDispMethod = findMethod(
                logicClass,
                "updateDisplacement",
                Float::class.javaPrimitiveType
            )
            hookWithId(updateDispMethod, "launcher_quickstep_app_swipe_shift") { chain ->
                val result = chain.proceed()
                if (!isEnabled() || currentMode() != WallpaperZoomModes.CONTINUOUS) {
                    return@hookWithId result
                }
                val logic = chain.thisObject ?: return@hookWithId result
                if (!absHandlerClass.isInstance(logic)) return@hookWithId result
                val activity = mContainerField.get(logic) as? Activity ?: return@hookWithId result
                val shiftObj = mCurrentShiftField.get(logic) ?: return@hookWithId result
                val shift = mValueField.getFloat(shiftObj)
                if (shift.isNaN()) return@hookWithId result
                dispatchZoom(activity, shift.coerceIn(0f, 1f))
                result
            }
        } catch (t: Throwable) {
            logger.warn("Failed to hook SwipeUpAnimationLogic/AbsSwipeUpHandler: ${t.message}")
        }
    }

    private inline fun <T> withZoomSuppressed(block: () -> T): T {
        if (!isEnabled() || currentMode() == WallpaperZoomModes.GESTURE_START) {
            return block()
        }
        val prev = suppressZoomDepth.get() ?: 0
        suppressZoomDepth.set(prev + 1)
        return try {
            block()
        } finally {
            suppressZoomDepth.set(prev)
        }
    }

    private fun dispatchZoom(activity: Activity, progress: Float) {
        val target = progress.coerceIn(0f, MAX_PROGRESS)
        val shouldSend = (target == 0f && lastSentProgress != 0f) ||
            (target == 1f && lastSentProgress != 1f) ||
            abs(target - lastSentProgress) >= PROGRESS_DELTA_THRESHOLD
        if (!shouldSend) return
        val decorView = activity.window?.decorView ?: return
        if (!decorView.isAttachedToWindow) return
        val token = decorView.windowToken ?: return
        val method = setWallpaperZoomOutMethod ?: return
        val wallpaperManager = cachedWallpaperManager
            ?: activity.getSystemService(WallpaperManager::class.java)
                ?.also { cachedWallpaperManager = it }
            ?: return
        method.invoke(wallpaperManager, token, WallpaperZoomModes.encodeProgress(target))
        lastSentProgress = target
    }

    private fun currentMode(): String = try {
        WallpaperZoomModes.normalizeQuickstep(
            remotePreferences.getString(
                PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.name,
                PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.default
            )
        )
    } catch (_: Throwable) {
        PreferenceKeys.LAUNCHER_QUICKSTEP_WALLPAPER_ZOOM_MODE.default
    }

    private fun readString(module: JsonObject?, key: String): String? =
        module?.get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotEmpty() }

    private fun resolveActivityField(owner: Class<*>, indexedName: String?): Field? {
        if (indexedName != null) {
            optionalField(owner, indexedName)
                ?.takeIf { !Modifier.isStatic(it.modifiers) && Activity::class.java.isAssignableFrom(it.type) }
                ?.let { return it }
        }
        optionalField(owner, "mLauncher")
            ?.takeIf { !Modifier.isStatic(it.modifiers) && Activity::class.java.isAssignableFrom(it.type) }
            ?.let { return it }
        return findSingleActivityField(owner)
    }

    private fun findSingleActivityField(startClass: Class<*>): Field? {
        var current: Class<*>? = startClass
        while (current != null && current != Any::class.java) {
            val candidates = current.declaredFields.filter {
                !Modifier.isStatic(it.modifiers) && Activity::class.java.isAssignableFrom(it.type)
            }
            if (candidates.size == 1) {
                return candidates[0].apply { isAccessible = true }
            }
            if (candidates.size > 1) return null
            current = current.superclass
        }
        return null
    }

    private fun resolveTypedField(
        owner: Class<*>,
        indexedName: String?,
        fallbackName: String,
        expectedType: Class<*>
    ): Field? {
        if (indexedName != null) {
            optionalField(owner, indexedName)
                ?.takeIf { !Modifier.isStatic(it.modifiers) && it.type == expectedType }
                ?.let { return it }
        }
        return optionalField(owner, fallbackName)
            ?.takeIf { !Modifier.isStatic(it.modifiers) && it.type == expectedType }
    }

    private fun optionalMethod(
        startClass: Class<*>,
        name: String,
        vararg parameterTypes: Class<*>?
    ): Method? =
        try {
            findMethod(startClass, name, *parameterTypes)
        } catch (_: NoSuchMethodException) {
            null
        }

    private fun loadClassOrNull(classLoader: ClassLoader, name: String): Class<*>? =
        try {
            classLoader.loadClass(name)
        } catch (_: ClassNotFoundException) {
            null
        }

    private fun optionalField(startClass: Class<*>, name: String): Field? =
        try {
            findField(startClass, name)
        } catch (_: NoSuchFieldException) {
            null
        }

    private class QuickSwitchFields(
        val launcherField: Field?,
        val xRangeField: Field?
    )

    companion object {
        private const val STATEFUL_ACTIVITY = "com.android.launcher3.statemanager.StatefulActivity"
        private const val LAUNCHER_CLASS = "com.android.launcher3.Launcher"
        private const val LAUNCHER_STATE = "com.android.launcher3.LauncherState"
        private const val OVERVIEW_STATE = "com.android.launcher3.uioverrides.states.OverviewState"
        private const val BACKGROUND_APP_STATE =
            "com.android.launcher3.uioverrides.states.BackgroundAppState"
        private const val BOTH_AXES_SWIPE_DETECTOR =
            "com.android.launcher3.touch.BothAxesSwipeDetector"
        private const val BOTH_AXES_SWIPE_DETECTOR_LISTENER =
            $$"com.android.launcher3.touch.BothAxesSwipeDetector$Listener"
        private const val NO_BUTTON_NAVBAR_TO_OVERVIEW_CONTROLLER =
            "com.android.launcher3.uioverrides.touchcontrollers.NoButtonNavbarToOverviewTouchController"
        private const val BASE_DEPTH_CONTROLLER_IMPL =
            "com.android.quickstep.util.BaseDepthControllerImpl"
        private const val SWIPE_UP_ANIMATION_LOGIC = "com.android.quickstep.SwipeUpAnimationLogic"
        private const val ABS_SWIPE_UP_HANDLER = "com.android.quickstep.AbsSwipeUpHandler"

        private const val ORDINAL_NORMAL = 0
        private const val ORDINAL_ALL_APPS = 5
        private val OVERVIEW_FAMILY_ORDINALS = setOf(2, 3, 4, 6, 9)
        private val OVERVIEW_BRIDGE_ORDINALS = setOf(2, 3, 4, 9)
        private const val MAX_PROGRESS = 1.0f
        private const val PROGRESS_DELTA_THRESHOLD = 0.0005f
    }
}
