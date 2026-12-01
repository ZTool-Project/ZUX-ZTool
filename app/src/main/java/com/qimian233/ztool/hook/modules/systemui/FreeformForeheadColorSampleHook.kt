package com.qimian233.ztool.hook.modules.systemui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.hardware.HardwareBuffer
import android.os.Handler
import android.view.SurfaceControl
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Samples pixels from the app's top bar strip in tablet freeform mode and tints the
 * WindowDecoration2 task surface forehead background with dominant-color clustering,
 * per-task debouncing, and TaskDescription fallback. Mutually exclusive with
 * FreeformForeheadOverlayHook.
 */
@SuppressLint("PrivateApi", "NewApi")
class FreeformForeheadColorSampleHook : AppHookModule() {
    private val taskStates = ConcurrentHashMap<Int, TaskState>()
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ztool-forehead-sample").apply { isDaemon = true }
    }

    override fun getModuleName(): String =
        PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean = super.isEnabled() && !isNoForeheadEnabled()

    private fun isNoForeheadEnabled(): Boolean = runCatching {
        remotePreferences.getBoolean(
            PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD.name,
            PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD.default
        )
    }.getOrDefault(false)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        try {
            install(param)
        } catch (t: Throwable) {
            logger.error("Freeform forehead color sample install failed", t)
        }
    }

    private fun install(param: PackageLoadedParam) {
        val loader = param.defaultClassLoader
        val decorClass = loadClass(loader, DECOR_CLASS) ?: return
        val paramsClass = loadClass(loader, RELAYOUT_PARAMS_CLASS) ?: return
        val captionControllerClass = loadClass(loader, CAPTION_CONTROLLER_CLASS) ?: return
        val relayoutResultClass = loadClass(loader, CAPTION_RELAYOUT_RESULT_CLASS) ?: return
        val winDecorUtilsClass = loadClass(loader, OV_WIN_DECOR_UTILS_CLASS) ?: return
        val ovfUtilsClass = optionalClass(loader, OVF_UTILS_CLASS)

        val taskSurfaceField = findField(decorClass, "taskSurface")
        val decorContainerField = findField(decorClass, "decorationContainerSurface")
        val taskInfoField = findField(decorClass, "taskInfo")
        val captionControllerField = findField(decorClass, "captionController")
        val handlerField = findField(decorClass, "handler")
        val contextField = findField(decorClass, "context")

        val runningTaskInfoField = findField(paramsClass, "runningTaskInfo")
        val shouldSetBackgroundField = findField(paramsClass, "shouldSetBackground")
        val taskConfigField = findField(ActivityManager.RunningTaskInfo::class.java, "configuration")
        val windowConfigField = findField(Configuration::class.java, "windowConfiguration")
        val getBoundsMethod = findMethod(windowConfigField.type, "getBounds")
        val captionLayoutResultField = findField(captionControllerClass, "captionLayoutResult")
        val getCaptionHeightMethod = findMethod(captionControllerClass, "getCaptionHeight")
        val captionHeightField = findField(relayoutResultClass, "captionHeight")

        val taskDescClass = ActivityManager.TaskDescription::class.java
        val getStatusBarColorMethod = optionalMethodByWalk(taskDescClass, "getStatusBarColor")
        val getPrimaryColorMethod = optionalMethodByWalk(taskDescClass, "getPrimaryColor")
        val getBackgroundColorMethod = optionalMethodByWalk(taskDescClass, "getBackgroundColor")

        val isFreeformMethod = staticMethod(
            winDecorUtilsClass,
            "isFreeform",
            ActivityManager.RunningTaskInfo::class.java
        ) ?: return
        val isOnOvNormalModeMethod = staticMethod(
            winDecorUtilsClass,
            "isOnOvNormalMode",
            ActivityManager.RunningTaskInfo::class.java
        ) ?: return
        val getInverseScaleMethod = optionalStaticMethod(
            winDecorUtilsClass,
            "getInverseProportionalScaleSize",
            Int::class.javaPrimitiveType!!,
            ActivityManager.RunningTaskInfo::class.java
        )
        val isSmartConnectMethod = ovfUtilsClass?.let {
            optionalStaticMethod(it, "isSmartConnect", ActivityManager.RunningTaskInfo::class.java)
        }

        val setColorMethod = methodByWalk(
            SurfaceControl.Transaction::class.java,
            "setColor",
            SurfaceControl::class.java,
            FloatArray::class.java
        ) ?: return

        val captureOps = resolveCaptureOps(loader) ?: return

        val updateTaskSurface = decorClass.declaredMethods.firstOrNull {
            it.name == "updateTaskSurface" &&
                it.parameterTypes.size == 9 &&
                it.parameterTypes[0].name == RELAYOUT_PARAMS_CLASS &&
                it.parameterTypes[1] == SurfaceControl.Transaction::class.java
        }?.apply { isAccessible = true } ?: run {
            logger.error("WindowDecoration2.updateTaskSurface not found")
            return
        }

        val relayoutMethod = decorClass.declaredMethods.firstOrNull {
            it.name == "relayout" &&
                it.parameterTypes.size == 5 &&
                it.parameterTypes[0].name == RELAYOUT_PARAMS_CLASS &&
                it.parameterTypes[1] == SurfaceControl.Transaction::class.java
        }?.apply { isAccessible = true } ?: run {
            logger.error("WindowDecoration2.relayout(5-arg) not found")
            return
        }

        val closeMethod = findMethod(decorClass, "close")

        val env = DecorEnv(
            taskSurfaceField = taskSurfaceField,
            decorContainerField = decorContainerField,
            taskInfoField = taskInfoField,
            captionControllerField = captionControllerField,
            handlerField = handlerField,
            contextField = contextField,
            runningTaskInfoField = runningTaskInfoField,
            shouldSetBackgroundField = shouldSetBackgroundField,
            taskConfigField = taskConfigField,
            windowConfigField = windowConfigField,
            getBoundsMethod = getBoundsMethod,
            captionLayoutResultField = captionLayoutResultField,
            getCaptionHeightMethod = getCaptionHeightMethod,
            captionHeightField = captionHeightField,
            getStatusBarColorMethod = getStatusBarColorMethod,
            getPrimaryColorMethod = getPrimaryColorMethod,
            getBackgroundColorMethod = getBackgroundColorMethod,
            isFreeformMethod = isFreeformMethod,
            isOnOvNormalModeMethod = isOnOvNormalModeMethod,
            getInverseScaleMethod = getInverseScaleMethod,
            isSmartConnectMethod = isSmartConnectMethod,
            setColorMethod = setColorMethod,
            captureOps = captureOps
        )

        hookWithId(updateTaskSurface, "freeform_forehead_color_apply") { chain ->
            val result = chain.proceed()
            try {
                val decor = chain.thisObject ?: return@hookWithId result
                val params = chain.args.getOrNull(0) ?: return@hookWithId result
                val tx = chain.args.getOrNull(1) as? SurfaceControl.Transaction
                    ?: return@hookWithId result
                val task = env.runningTaskInfoField.get(params) as? ActivityManager.RunningTaskInfo
                    ?: return@hookWithId result
                if (!env.shouldSample(params, task)) return@hookWithId result

                val state = taskStates.computeIfAbsent(task.taskId) { TaskState() }
                val taskSurface = env.taskSurfaceField.get(decor) as? SurfaceControl
                    ?: return@hookWithId result
                val overrideColor = state.sampledColor ?: env.resolveFallbackColor(task)
                if (overrideColor != null && taskSurface.isValid) {
                    env.setColorMethod.invoke(tx, taskSurface, toRgbFloat(overrideColor))
                    state.appliedColor = overrideColor
                } else {
                    state.appliedColor = env.resolveHostColor(decor, task)
                }
            } catch (t: Throwable) {
                logger.error("Freeform forehead color apply failed", t)
            }
            result
        }

        hookWithId(relayoutMethod, "freeform_forehead_color_sample") { chain ->
            val result = chain.proceed()
            try {
                val decor = chain.thisObject ?: return@hookWithId result
                val params = chain.args.getOrNull(0) ?: return@hookWithId result
                val task = env.runningTaskInfoField.get(params) as? ActivityManager.RunningTaskInfo
                    ?: return@hookWithId result
                if (!task.isVisible) {
                    taskStates[task.taskId]?.let(::cancelPending)
                    return@hookWithId result
                }
                if (!env.shouldSample(params, task)) return@hookWithId result

                val taskSurface = env.taskSurfaceField.get(decor) as? SurfaceControl
                    ?: return@hookWithId result
                if (!taskSurface.isValid) return@hookWithId result

                val captionHeight = env.resolveCaptionHeight(decor)
                val bounds = env.taskBounds(task) ?: return@hookWithId result
                if (captionHeight <= 0 || bounds.width() <= 0 || bounds.height() <= 0) {
                    return@hookWithId result
                }
                val effectiveCaptionH = env.scaleCaptionHeight(captionHeight, task)
                val decorContainer = env.decorContainerField.get(decor) as? SurfaceControl
                val handler = env.handlerField.get(decor) as? Handler ?: return@hookWithId result
                val taskId = task.taskId
                val pkg = task.topActivity?.packageName ?: task.baseActivity?.packageName ?: "unknown"
                val activityKey = task.topActivity?.flattenToShortString()
                    ?: task.baseActivity?.flattenToShortString()
                val uiNight = env.uiNightMode(task)
                val fallbackColor = env.resolveFallbackColor(task) ?: env.resolveHostColor(decor, task)
                val width = bounds.width()
                val height = bounds.height()

                val state = taskStates.computeIfAbsent(taskId) { TaskState() }
                state.handler = handler
                val needsConfirm = state.sampledColor == null ||
                    state.lastActivity != activityKey ||
                    state.lastUiNightMode != uiNight
                state.lastActivity = activityKey
                state.lastUiNightMode = uiNight

                cancelPending(state)
                val gen = state.generation.incrementAndGet()

                val makeSampleRunnable = {
                    Runnable {
                        captureExecutor.execute {
                            sampleAndApply(
                                env = env,
                                state = state,
                                expectedGen = gen,
                                taskId = taskId,
                                pkg = pkg,
                                taskSurface = taskSurface,
                                decorContainer = decorContainer,
                                handler = handler,
                                effectiveCaptionH = effectiveCaptionH,
                                width = width,
                                height = height,
                                fallbackColor = fallbackColor
                            )
                        }
                    }
                }
                val initialRunnable = makeSampleRunnable()
                state.pendingRunnable = initialRunnable
                handler.postDelayed(initialRunnable, DEBOUNCE_DELAY_MS)

                if (needsConfirm) {
                    val confirmRunnable = makeSampleRunnable()
                    state.confirmRunnable = confirmRunnable
                    handler.postDelayed(confirmRunnable, CONFIRM_DELAY_MS)
                }
            } catch (t: Throwable) {
                logger.error("Freeform forehead color sample schedule failed", t)
            }
            result
        }

        hookWithId(closeMethod, "freeform_forehead_color_close") { chain ->
            try {
                val decor = chain.thisObject
                val task = decor?.let { env.taskInfoField.get(it) as? ActivityManager.RunningTaskInfo }
                if (task != null) {
                    taskStates.remove(task.taskId)?.let { state ->
                        state.closed = true
                        cancelPending(state)
                        state.handler?.post {
                            state.animator?.cancel()
                            state.animator = null
                        }
                    }
                }
            } catch (t: Throwable) {
                logger.warn("Freeform forehead color cache cleanup failed: ${t.message}")
            }
            chain.proceed()
        }

        logger.info("Freeform forehead color sample hook installed")
    }

    private fun cancelPending(state: TaskState) {
        state.generation.incrementAndGet()
        val handler = state.handler
        if (handler != null) {
            state.pendingRunnable?.let(handler::removeCallbacks)
            state.confirmRunnable?.let(handler::removeCallbacks)
        }
        state.pendingRunnable = null
        state.confirmRunnable = null
    }

    private fun sampleAndApply(
        env: DecorEnv,
        state: TaskState,
        expectedGen: Long,
        taskId: Int,
        pkg: String,
        taskSurface: SurfaceControl,
        decorContainer: SurfaceControl?,
        handler: Handler,
        effectiveCaptionH: Int,
        width: Int,
        height: Int,
        fallbackColor: Int?
    ) {
        try {
            if (state.closed || state.generation.get() != expectedGen || !taskSurface.isValid) {
                return
            }
            val marginX = (width * STRIP_SIDE_MARGIN_RATIO).toInt()
                .coerceIn(STRIP_MARGIN_MIN_PX, STRIP_MARGIN_MAX_PX)
            val top = effectiveCaptionH + STRIP_TOP_OFFSET_PX
            val bottom = (effectiveCaptionH + STRIP_BOTTOM_OFFSET_PX).coerceAtMost(height)
            if (width <= marginX * 2 || top >= bottom) return

            val crop = Rect(marginX, top, width - marginX, bottom)
            val capture = env.captureOps
            val builder = capture.builderCtor.newInstance(taskSurface)
            capture.setSourceCrop.invoke(builder, crop)
            if (decorContainer != null && decorContainer.isValid) {
                capture.setExcludeLayers.invoke(builder, arrayOf(decorContainer))
            }
            capture.setFrameScale?.invoke(builder, CAPTURE_SCALE, CAPTURE_SCALE)
            capture.setPreserveDisplayColors?.invoke(builder, true)
            capture.setSecureContentPolicy?.invoke(builder, POLICY_ENABLE)
            capture.setProtectedContentPolicy?.invoke(builder, POLICY_ENABLE)
            capture.setChildrenOnly?.invoke(builder, true)

            val args = capture.build.invoke(builder)
            val bufferWrapper = capture.captureLayers.invoke(null, args) ?: return
            val hwBitmap = capture.asBitmap.invoke(bufferWrapper) as? Bitmap
            val hwBuffer = runCatching {
                capture.getHardwareBuffer?.invoke(bufferWrapper) as? HardwareBuffer
            }.getOrNull()

            var sampledWidth = 0
            var sampledHeight = 0
            var swBitmap: Bitmap? = null
            val outcome: SampleOutcome = try {
                if (hwBitmap == null) {
                    SampleOutcome.Uncertain
                } else {
                    sampledWidth = hwBitmap.width
                    sampledHeight = hwBitmap.height
                    swBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                    swBitmap?.let(::extractDominantColor) ?: SampleOutcome.Uncertain
                }
            } finally {
                runCatching { swBitmap?.recycle() }
                runCatching { hwBitmap?.recycle() }
                runCatching { hwBuffer?.close() }
            }

            if (state.closed || state.generation.get() != expectedGen || !taskSurface.isValid) {
                return
            }

            when (outcome) {
                is SampleOutcome.Solid -> {
                    state.sampledColor = outcome.color
                    val prev = state.appliedColor
                    if (prev != null && maxChannelDiff(prev, outcome.color) <= COLOR_DIFF_SKIP_THRESHOLD) {
                        return
                    }
                    applyColorSmooth(env, state, handler, taskSurface, prev, outcome.color)
                    val domPct = (outcome.dominance * 100f).toInt()
                    logger.info(
                        "Forehead color sampled: task=$taskId pkg=$pkg crop=$crop " +
                            "bmp=${sampledWidth}x$sampledHeight dom=$domPct% " +
                            "color=#${Integer.toHexString(outcome.color)}"
                    )
                }

                SampleOutcome.Uncertain -> {
                    if (state.sampledColor != null) {
                        state.sampledColor = null
                        val prev = state.appliedColor
                        if (fallbackColor != null &&
                            (prev == null || maxChannelDiff(prev, fallbackColor) > COLOR_DIFF_SKIP_THRESHOLD)
                        ) {
                            applyColorSmooth(env, state, handler, taskSurface, prev, fallbackColor)
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            logger.warn("Forehead color sample failed for task=$taskId: ${t.message}")
        }
    }

    private fun applyColorSmooth(
        env: DecorEnv,
        state: TaskState,
        handler: Handler,
        taskSurface: SurfaceControl,
        fromColor: Int?,
        toColor: Int
    ) {
        handler.post {
            if (state.closed || !taskSurface.isValid) return@post
            state.animator?.cancel()
            state.animator = null
            if (fromColor == null || maxChannelDiff(fromColor, toColor) <= COLOR_DIFF_SKIP_THRESHOLD) {
                applyImmediate(env, taskSurface, toColor)
                state.appliedColor = toColor
                return@post
            }
            val anim = ValueAnimator.ofArgb(fromColor, toColor).apply {
                duration = COLOR_ANIM_DURATION_MS
                addUpdateListener { va ->
                    if (state.closed || !taskSurface.isValid) {
                        va.cancel()
                        return@addUpdateListener
                    }
                    val animated = va.animatedValue as Int
                    state.appliedColor = animated
                    applyImmediate(env, taskSurface, animated)
                }
            }
            state.animator = anim
            anim.start()
        }
    }

    private fun applyImmediate(env: DecorEnv, taskSurface: SurfaceControl, color: Int) {
        runCatching {
            if (!taskSurface.isValid) return
            SurfaceControl.Transaction().use { tx ->
                env.setColorMethod.invoke(tx, taskSurface, toRgbFloat(color))
                tx.apply()
            }
        }
    }

    private fun extractDominantColor(bitmap: Bitmap): SampleOutcome {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return SampleOutcome.Uncertain
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val buckets = HashMap<Int, ColorBucket>()
        var opaqueCount = 0
        for (px in pixels) {
            if (Color.alpha(px) < OPAQUE_ALPHA_THRESHOLD) continue
            opaqueCount++
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val key = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
            val bucket = buckets.getOrPut(key) { ColorBucket() }
            bucket.count++
            bucket.rSum += r
            bucket.gSum += g
            bucket.bSum += b
        }

        if (opaqueCount < MIN_OPAQUE_PIXELS || opaqueCount * 2 < pixels.size) {
            return SampleOutcome.Uncertain
        }
        val best = buckets.values.maxByOrNull { it.count } ?: return SampleOutcome.Uncertain
        val centerR = (best.rSum / best.count).toInt()
        val centerG = (best.gSum / best.count).toInt()
        val centerB = (best.bSum / best.count).toInt()

        var clusterCount = 0
        var clusterR = 0L
        var clusterG = 0L
        var clusterB = 0L
        for (px in pixels) {
            if (Color.alpha(px) < OPAQUE_ALPHA_THRESHOLD) continue
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val dist = maxOf(abs(r - centerR), abs(g - centerG), abs(b - centerB))
            if (dist <= COLOR_CLUSTER_TOLERANCE) {
                clusterCount++
                clusterR += r
                clusterG += g
                clusterB += b
            }
        }

        if (clusterCount == 0) return SampleOutcome.Uncertain
        val dominance = clusterCount.toFloat() / opaqueCount.toFloat()
        if (dominance < MIN_DOMINANCE_RATIO) return SampleOutcome.Uncertain
        return SampleOutcome.Solid(
            color = Color.rgb(
                (clusterR / clusterCount).toInt(),
                (clusterG / clusterCount).toInt(),
                (clusterB / clusterCount).toInt()
            ),
            dominance = dominance
        )
    }

    private fun maxChannelDiff(a: Int, b: Int): Int = maxOf(
        abs(Color.red(a) - Color.red(b)),
        abs(Color.green(a) - Color.green(b)),
        abs(Color.blue(a) - Color.blue(b))
    )

    private fun resolveCaptureOps(loader: ClassLoader): CaptureOps? {
        val screenCaptureClass = loadClass(loader, SCREEN_CAPTURE_CLASS) ?: return null
        val layerCaptureArgsClass = loadClass(loader, LAYER_CAPTURE_ARGS_CLASS) ?: return null
        val builderClass = loadClass(loader, LAYER_CAPTURE_ARGS_BUILDER_CLASS) ?: return null
        val bufferClass = loadClass(loader, SCREENSHOT_BUFFER_CLASS) ?: return null

        val builderCtor = builderClass.getDeclaredConstructor(SurfaceControl::class.java)
            .apply { isAccessible = true }
        val setSourceCrop = methodByWalk(builderClass, "setSourceCrop", Rect::class.java)
            ?: return null
        val setExcludeLayers = methodByWalk(
            builderClass,
            "setExcludeLayers",
            Array<SurfaceControl>::class.java
        ) ?: return null
        val setFrameScale = optionalMethodByWalk(
            builderClass,
            "setFrameScale",
            Float::class.javaPrimitiveType!!,
            Float::class.javaPrimitiveType!!
        )
        val setPreserveDisplayColors = optionalMethodByWalk(
            builderClass,
            "setPreserveDisplayColors",
            Boolean::class.javaPrimitiveType!!
        )
        val setSecureContentPolicy = optionalMethodByWalk(
            builderClass,
            "setSecureContentPolicy",
            Int::class.javaPrimitiveType!!
        )
        val setProtectedContentPolicy = optionalMethodByWalk(
            builderClass,
            "setProtectedContentPolicy",
            Int::class.javaPrimitiveType!!
        )
        val setChildrenOnly = optionalMethodByWalk(
            builderClass,
            "setChildrenOnly",
            Boolean::class.javaPrimitiveType!!
        )
        val build = methodByWalk(builderClass, "build") ?: return null
        val captureLayers = staticMethod(screenCaptureClass, "captureLayers", layerCaptureArgsClass)
            ?: return null
        val asBitmap = methodByWalk(bufferClass, "asBitmap") ?: return null
        val getHardwareBuffer = optionalMethodByWalk(bufferClass, "getHardwareBuffer")

        return CaptureOps(
            builderCtor = builderCtor,
            setSourceCrop = setSourceCrop,
            setExcludeLayers = setExcludeLayers,
            setFrameScale = setFrameScale,
            setPreserveDisplayColors = setPreserveDisplayColors,
            setSecureContentPolicy = setSecureContentPolicy,
            setProtectedContentPolicy = setProtectedContentPolicy,
            setChildrenOnly = setChildrenOnly,
            build = build,
            captureLayers = captureLayers,
            asBitmap = asBitmap,
            getHardwareBuffer = getHardwareBuffer
        )
    }

    private fun toRgbFloat(color: Int): FloatArray = floatArrayOf(
        Color.red(color) / 255.0f,
        Color.green(color) / 255.0f,
        Color.blue(color) / 255.0f
    )

    private fun loadClass(loader: ClassLoader, name: String): Class<*>? =
        try {
            loader.loadClass(name)
        } catch (t: Throwable) {
            logger.error("$name not found", t)
            null
        }

    private fun optionalClass(loader: ClassLoader, name: String): Class<*>? =
        runCatching { loader.loadClass(name) }.getOrNull()

    private fun staticMethod(owner: Class<*>, name: String, vararg types: Class<*>): Method? =
        try {
            owner.getDeclaredMethod(name, *types).apply { isAccessible = true }
        } catch (t: Throwable) {
            logger.error("Static method $name not found on ${owner.name}", t)
            null
        }

    private fun optionalStaticMethod(
        owner: Class<*>,
        name: String,
        vararg types: Class<*>
    ): Method? =
        runCatching {
            owner.getDeclaredMethod(name, *types).apply { isAccessible = true }
        }.getOrNull()

    private fun methodByWalk(owner: Class<*>, name: String, vararg types: Class<*>): Method? =
        optionalMethodByWalk(owner, name, *types) ?: run {
            logger.error("Method $name not found on ${owner.name}")
            null
        }

    private fun optionalMethodByWalk(
        owner: Class<*>,
        name: String,
        vararg types: Class<*>
    ): Method? {
        var type: Class<*>? = owner
        while (type != null) {
            try {
                return type.getDeclaredMethod(name, *types).apply { isAccessible = true }
            } catch (_: NoSuchMethodException) {
                type = type.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }

    private sealed interface SampleOutcome {
        data class Solid(val color: Int, val dominance: Float) : SampleOutcome
        data object Uncertain : SampleOutcome
    }

    private class ColorBucket {
        var count = 0
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
    }

    private class TaskState {
        @Volatile var sampledColor: Int? = null
        @Volatile var appliedColor: Int? = null
        @Volatile var lastActivity: String? = null
        @Volatile var lastUiNightMode: Int = -1
        @Volatile var pendingRunnable: Runnable? = null
        @Volatile var confirmRunnable: Runnable? = null
        @Volatile var handler: Handler? = null
        @Volatile var animator: ValueAnimator? = null
        val generation = AtomicLong(0L)
        @Volatile var closed = false
    }

    private class DecorEnv(
        val taskSurfaceField: Field,
        val decorContainerField: Field,
        val taskInfoField: Field,
        val captionControllerField: Field,
        val handlerField: Field,
        val contextField: Field,
        val runningTaskInfoField: Field,
        val shouldSetBackgroundField: Field,
        val taskConfigField: Field,
        val windowConfigField: Field,
        val getBoundsMethod: Method,
        val captionLayoutResultField: Field,
        val getCaptionHeightMethod: Method,
        val captionHeightField: Field,
        val getStatusBarColorMethod: Method?,
        val getPrimaryColorMethod: Method?,
        val getBackgroundColorMethod: Method?,
        val isFreeformMethod: Method,
        val isOnOvNormalModeMethod: Method,
        val getInverseScaleMethod: Method?,
        val isSmartConnectMethod: Method?,
        val setColorMethod: Method,
        val captureOps: CaptureOps
    ) {
        fun shouldSample(params: Any, task: ActivityManager.RunningTaskInfo): Boolean {
            if (!shouldSetBackgroundField.getBoolean(params)) return false
            if (isFreeformMethod.invoke(null, task) as? Boolean != true) return false
            if (isOnOvNormalModeMethod.invoke(null, task) as? Boolean != true) return false
            val smartConnect = isSmartConnectMethod
            if (smartConnect != null &&
                runCatching { smartConnect.invoke(null, task) as? Boolean == true }
                    .getOrDefault(false)
            ) {
                return false
            }
            return true
        }

        fun taskBounds(task: ActivityManager.RunningTaskInfo): Rect? {
            val config = taskConfigField.get(task) ?: return null
            val windowConfig = windowConfigField.get(config) ?: return null
            return getBoundsMethod.invoke(windowConfig) as? Rect
        }

        fun uiNightMode(task: ActivityManager.RunningTaskInfo): Int {
            val config = runCatching { taskConfigField.get(task) as? Configuration }.getOrNull()
                ?: return -1
            return config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        }

        fun resolveFallbackColor(task: ActivityManager.RunningTaskInfo): Int? {
            val desc = task.taskDescription ?: return null
            val statusColor = readDescColor(desc, getStatusBarColorMethod)
            if (statusColor != 0 && Color.alpha(statusColor) >= FALLBACK_MIN_ALPHA) {
                return statusColor or OPAQUE_ALPHA_MASK
            }
            val primaryColor = readDescColor(desc, getPrimaryColorMethod)
            if (primaryColor != 0 && Color.alpha(primaryColor) >= FALLBACK_MIN_ALPHA) {
                return primaryColor or OPAQUE_ALPHA_MASK
            }
            return null
        }

        fun resolveHostColor(decor: Any, task: ActivityManager.RunningTaskInfo): Int? {
            val desc = task.taskDescription
            if (desc != null) {
                val bgColor = readDescColor(desc, getBackgroundColorMethod)
                if (bgColor != 0) return bgColor or OPAQUE_ALPHA_MASK
            }
            val context = runCatching { contextField.get(decor) as? Context }.getOrNull()
                ?: return null
            return runCatching {
                val id = context.resources.getIdentifier(
                    HOST_BG_COLOR_RES,
                    "color",
                    SYSTEMUI_PACKAGE
                )
                if (id != 0) context.getColor(id) or OPAQUE_ALPHA_MASK else null
            }.getOrNull()
        }

        private fun readDescColor(desc: ActivityManager.TaskDescription, method: Method?): Int {
            val m = method ?: return 0
            return runCatching { m.invoke(desc) as? Int }.getOrNull() ?: 0
        }

        fun resolveCaptionHeight(decor: Any): Int {
            val controller = captionControllerField.get(decor) ?: return 0
            val layoutResult = captionLayoutResultField.get(controller)
            if (layoutResult != null) {
                val height = captionHeightField.getInt(layoutResult)
                if (height > 0) return height
            }
            return (getCaptionHeightMethod.invoke(controller) as? Int) ?: 0
        }

        fun scaleCaptionHeight(captionHeight: Int, task: ActivityManager.RunningTaskInfo): Int {
            val method = getInverseScaleMethod ?: return captionHeight
            return runCatching { method.invoke(null, captionHeight, task) as? Int }
                .getOrNull() ?: captionHeight
        }
    }

    private class CaptureOps(
        val builderCtor: Constructor<*>,
        val setSourceCrop: Method,
        val setExcludeLayers: Method,
        val setFrameScale: Method?,
        val setPreserveDisplayColors: Method?,
        val setSecureContentPolicy: Method?,
        val setProtectedContentPolicy: Method?,
        val setChildrenOnly: Method?,
        val build: Method,
        val captureLayers: Method,
        val asBitmap: Method,
        val getHardwareBuffer: Method?
    )

    private companion object {
        const val DECOR_CLASS = "com.android.wm.shell.windowdecor.WindowDecoration2"
        const val RELAYOUT_PARAMS_CLASS =
            $$"com.android.wm.shell.windowdecor.WindowDecoration2$RelayoutParams"
        const val CAPTION_CONTROLLER_CLASS =
            "com.android.wm.shell.windowdecor.caption.CaptionController"
        const val CAPTION_RELAYOUT_RESULT_CLASS =
            $$"com.android.wm.shell.windowdecor.caption.CaptionController$CaptionRelayoutResult"
        const val OV_WIN_DECOR_UTILS_CLASS = "com.android.wm.shell.ov.utils.OvShellWinDecorUtils"
        const val OVF_UTILS_CLASS = "com.android.wm.shell.util.OvfUtils"
        const val SCREEN_CAPTURE_CLASS = "android.window.ScreenCaptureInternal"
        const val LAYER_CAPTURE_ARGS_CLASS =
            $$"android.window.ScreenCaptureInternal$LayerCaptureArgs"
        const val LAYER_CAPTURE_ARGS_BUILDER_CLASS =
            $$"android.window.ScreenCaptureInternal$LayerCaptureArgs$Builder"
        const val SCREENSHOT_BUFFER_CLASS =
            $$"android.window.ScreenCaptureInternal$ScreenshotHardwareBuffer"
        const val HOST_BG_COLOR_RES = "ovc_wd_task_surface_background_color"
        const val SYSTEMUI_PACKAGE = "com.android.systemui"

        const val DEBOUNCE_DELAY_MS = 180L
        const val CONFIRM_DELAY_MS = 480L
        const val COLOR_ANIM_DURATION_MS = 140L
        const val STRIP_SIDE_MARGIN_RATIO = 0.1f
        const val STRIP_MARGIN_MIN_PX = 16
        const val STRIP_MARGIN_MAX_PX = 120
        const val STRIP_TOP_OFFSET_PX = 2
        const val STRIP_BOTTOM_OFFSET_PX = 10
        const val CAPTURE_SCALE = 0.25f
        const val POLICY_ENABLE = 1
        const val OPAQUE_ALPHA_THRESHOLD = 200
        const val FALLBACK_MIN_ALPHA = 230
        const val OPAQUE_ALPHA_MASK = 0xFF000000.toInt()
        const val MIN_OPAQUE_PIXELS = 16
        const val COLOR_CLUSTER_TOLERANCE = 18
        const val MIN_DOMINANCE_RATIO = 0.45f
        const val COLOR_DIFF_SKIP_THRESHOLD = 2
    }
}
