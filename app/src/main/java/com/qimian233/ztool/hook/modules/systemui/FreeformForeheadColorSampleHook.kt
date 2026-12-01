package com.qimian233.ztool.hook.modules.systemui

import android.annotation.SuppressLint
import android.app.ActivityManager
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

/**
 * Samples pixels from the app's top bar strip in tablet freeform mode and tints the
 * WindowDecoration2 task surface forehead background. Mutually exclusive with
 * FreeformForeheadOverlayHook.
 */
@SuppressLint("PrivateApi", "NewApi")
class FreeformForeheadColorSampleHook : AppHookModule() {
    private val sampledColors = ConcurrentHashMap<Int, Int>()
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

        val runningTaskInfoField = findField(paramsClass, "runningTaskInfo")
        val shouldSetBackgroundField = findField(paramsClass, "shouldSetBackground")
        val taskConfigField = findField(ActivityManager.RunningTaskInfo::class.java, "configuration")
        val windowConfigField = findField(Configuration::class.java, "windowConfiguration")
        val getBoundsMethod = findMethod(windowConfigField.type, "getBounds")
        val captionLayoutResultField = findField(captionControllerClass, "captionLayoutResult")
        val getCaptionHeightMethod = findMethod(captionControllerClass, "getCaptionHeight")
        val captionHeightField = findField(relayoutResultClass, "captionHeight")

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
            runningTaskInfoField = runningTaskInfoField,
            shouldSetBackgroundField = shouldSetBackgroundField,
            taskConfigField = taskConfigField,
            windowConfigField = windowConfigField,
            getBoundsMethod = getBoundsMethod,
            captionLayoutResultField = captionLayoutResultField,
            getCaptionHeightMethod = getCaptionHeightMethod,
            captionHeightField = captionHeightField,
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

                val cachedColor = sampledColors[task.taskId] ?: return@hookWithId result
                val taskSurface = env.taskSurfaceField.get(decor) as? SurfaceControl
                    ?: return@hookWithId result
                if (taskSurface.isValid) {
                    env.setColorMethod.invoke(tx, taskSurface, toRgbFloat(cachedColor))
                }
            } catch (t: Throwable) {
                logger.error("Freeform forehead cached color apply failed", t)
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
                if (!task.isVisible || !env.shouldSample(params, task)) {
                    return@hookWithId result
                }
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
                val width = bounds.width()
                val height = bounds.height()

                handler.postDelayed({
                    captureExecutor.execute {
                        sampleAndApply(
                            env = env,
                            taskId = taskId,
                            pkg = pkg,
                            taskSurface = taskSurface,
                            decorContainer = decorContainer,
                            effectiveCaptionH = effectiveCaptionH,
                            width = width,
                            height = height
                        )
                    }
                }, SAMPLE_DELAY_MS)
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
                    sampledColors.remove(task.taskId)
                }
            } catch (t: Throwable) {
                logger.warn("Freeform forehead color cache cleanup failed: ${t.message}")
            }
            chain.proceed()
        }

        logger.info("Freeform forehead color sample hook installed")
    }

    private fun sampleAndApply(
        env: DecorEnv,
        taskId: Int,
        pkg: String,
        taskSurface: SurfaceControl,
        decorContainer: SurfaceControl?,
        effectiveCaptionH: Int,
        width: Int,
        height: Int
    ) {
        try {
            if (!taskSurface.isValid) return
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
            val color: Int? = try {
                if (hwBitmap == null) {
                    null
                } else {
                    sampledWidth = hwBitmap.width
                    sampledHeight = hwBitmap.height
                    swBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                    swBitmap?.let(::averageOpaqueColor)
                }
            } finally {
                runCatching { swBitmap?.recycle() }
                runCatching { hwBitmap?.recycle() }
                runCatching { hwBuffer?.close() }
            }

            if (color == null || !taskSurface.isValid) return
            sampledColors[taskId] = color
            SurfaceControl.Transaction().use { tx ->
                env.setColorMethod.invoke(tx, taskSurface, toRgbFloat(color))
                tx.apply()
            }
            logger.info(
                "Forehead color sampled: task=$taskId pkg=$pkg crop=$crop " +
                    "bmp=${sampledWidth}x$sampledHeight color=#${Integer.toHexString(color)}"
            )
        } catch (t: Throwable) {
            logger.warn("Forehead color sample failed for task=$taskId: ${t.message}")
        }
    }

    private fun averageOpaqueColor(bitmap: Bitmap): Int? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        for (px in pixels) {
            if (Color.alpha(px) >= OPAQUE_ALPHA_THRESHOLD) {
                rSum += Color.red(px)
                gSum += Color.green(px)
                bSum += Color.blue(px)
                count++
            }
        }
        if (count == 0L) return null
        return Color.rgb(
            (rSum / count).toInt(),
            (gSum / count).toInt(),
            (bSum / count).toInt()
        )
    }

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

    private class DecorEnv(
        val taskSurfaceField: Field,
        val decorContainerField: Field,
        val taskInfoField: Field,
        val captionControllerField: Field,
        val handlerField: Field,
        val runningTaskInfoField: Field,
        val shouldSetBackgroundField: Field,
        val taskConfigField: Field,
        val windowConfigField: Field,
        val getBoundsMethod: Method,
        val captionLayoutResultField: Field,
        val getCaptionHeightMethod: Method,
        val captionHeightField: Field,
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

        const val SAMPLE_DELAY_MS = 200L
        const val STRIP_SIDE_MARGIN_RATIO = 0.1f
        const val STRIP_MARGIN_MIN_PX = 16
        const val STRIP_MARGIN_MAX_PX = 120
        const val STRIP_TOP_OFFSET_PX = 2
        const val STRIP_BOTTOM_OFFSET_PX = 10
        const val CAPTURE_SCALE = 0.25f
        const val POLICY_ENABLE = 1
        const val OPAQUE_ALPHA_THRESHOLD = 200
    }
}
