package com.qimian233.ztool.hook.modules.launcher.grid

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.View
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
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap
import java.util.function.Consumer

/**
 * Removes the collapsed big folder background (fill plate, static/dynamic blur, and stroke)
 * while keeping PreviewBackground geometry intact for layout, touch bounds, and sibling hooks.
 * See docs/research/launcher_big_folder_disable_background.md.
 */
@SuppressLint("PrivateApi")
class BigFolderDisableBackgroundHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_BIG_FOLDER_DISABLE_BACKGROUND.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    private lateinit var pbSpanX: Field
    private lateinit var pbSpanY: Field
    private var infoSpanX: Field? = null
    private var infoSpanY: Field? = null

    private val isOpeningByFam: MutableMap<Any, Boolean> =
        Collections.synchronizedMap(WeakHashMap())

    // EndBounceInterpolator overshoots > 1f; unclamped ArgbEvaluator wraps alpha negative (~0xFE).
    private val clampingArgbEvaluator = object : ArgbEvaluator() {
        override fun evaluate(fraction: Float, startValue: Any, endValue: Any): Any =
            super.evaluate(fraction.coerceIn(0f, 1f), startValue, endValue)
    }

    @Volatile
    private var pendingOpenStaticBlurAlpha: Float? = null

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val modules = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
        val alignModule = modules?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_BIG_FOLDER_ALIGN)
        val extModule =
            modules?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_BIG_FOLDER_EXTERNAL_TITLE)
        val noLabelModule = modules?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_NO_LABEL_MODE)

        val pb = try {
            classLoader.loadClass(PREVIEW_BG_CLASS).also {
                pbSpanX = findField(it, "spanX")
                pbSpanY = findField(it, "spanY")
            }
        } catch (t: Throwable) {
            logger.error("BigFolderDisableBackground: resolve PreviewBackground failed", t)
            return
        }

        if (!hookPreviewBackgroundDrawing(pb)) return
        val blurOk = hookBigFolderBlur(classLoader)
        val animOk = hookOpenCloseTransitions(classLoader, pb, noLabelModule)
        val labelColorOk = hookLabelColor(classLoader, alignModule, extModule)

        logger.info(
            "BigFolderDisableBackgroundHook installed " +
                "(blur=$blurOk anim=$animOk labelColor=$labelColorOk)"
        )
    }

    private fun hookPreviewBackgroundDrawing(pb: Class<*>): Boolean {
        return try {
            val drawBackground = findMethod(pb, "drawBackground", Canvas::class.java, View::class.java)
            val drawBackgroundStroke = findMethod(pb, "drawBackgroundStroke", Canvas::class.java)
            hookWithId(drawBackground, "big_folder_disable_bg_draw") { chain ->
                if (isBigFolderBg(chain.thisObject)) null else chain.proceed()
            }
            hookWithId(drawBackgroundStroke, "big_folder_disable_bg_stroke") { chain ->
                if (isBigFolderBg(chain.thisObject)) null else chain.proceed()
            }
            true
        } catch (t: Throwable) {
            logger.error("BigFolderDisableBackground: hook PreviewBackground draw failed", t)
            false
        }
    }

    private fun hookBigFolderBlur(classLoader: ClassLoader): Boolean {
        var anyHooked = false
        try {
            val blurUtils = classLoader.loadClass(BLUR_UTILS_CLASS)
            runCatching { findMethod(blurUtils, "isBigFolderIconDynamicBlurEnable") }.getOrNull()?.let {
                hookWithId(it, "big_folder_disable_bg_dynamic_blur") { false }
                anyHooked = true
            }
            runCatching { findMethod(blurUtils, "isBigFolderIconStaticBlurEnable") }.getOrNull()?.let {
                hookWithId(it, "big_folder_disable_bg_static_blur") { false }
                anyHooked = true
            }
        } catch (t: Throwable) {
            logger.warn("BigFolderDisableBackground: BlurUtils hook skipped: ${t.message}")
        }

        try {
            val fi = classLoader.loadClass(FOLDER_ICON_CLASS)
            runCatching { findMethod(fi, "addBlurProvider") }.getOrNull()?.let {
                hookWithId(it, "big_folder_disable_bg_add_blur_provider") { null }
                anyHooked = true
            }
        } catch (t: Throwable) {
            logger.warn("BigFolderDisableBackground: FolderIcon.addBlurProvider hook skipped: ${t.message}")
        }
        return anyHooked
    }

    private fun hookOpenCloseTransitions(
        classLoader: ClassLoader,
        pb: Class<*>,
        noLabelModule: JsonObject?
    ): Boolean {
        var anyHooked = false
        runCatching { findMethod(pb, "getBgColor") }.getOrNull()?.let { method ->
            hookWithId(method, "big_folder_disable_bg_get_color") { chain ->
                if (isBigFolderBg(chain.thisObject)) Color.TRANSPARENT else chain.proceed()
            }
            anyHooked = true
        }
        // Host method name uses "Stoke" (typo in com.android.launcher3.folder.PreviewBackground).
        runCatching { findMethod(pb, "getFolderIconStokeColor") }.getOrNull()?.let { method ->
            hookWithId(method, "big_folder_disable_bg_get_stroke_color") { chain ->
                if (isBigFolderBg(chain.thisObject)) Color.TRANSPARENT else chain.proceed()
            }
            anyHooked = true
        }
        runCatching { findMethod(pb, "getFolderIconStrokeWidth") }.getOrNull()?.let { method ->
            hookWithId(method, "big_folder_disable_bg_get_stroke_width") { chain ->
                if (isBigFolderBg(chain.thisObject)) 0f else chain.proceed()
            }
            anyHooked = true
        }

        val folderInfoClass = runCatching { classLoader.loadClass(FOLDER_INFO_CLASS) }.getOrNull()
        val folderClass = runCatching { classLoader.loadClass(FOLDER_CLASS) }.getOrNull()
        if (folderInfoClass != null && folderClass != null) {
            ensureInfoSpanFields(folderInfoClass)
            val folderInfoField = resolveFieldByType(folderClass, null, folderInfoClass, "mInfo")
            if (folderInfoField != null) {
                if (hookFolderAnimBlurParams(classLoader, folderClass, folderInfoField)) {
                    anyHooked = true
                }
                if (hookFolderAnimationManagerColors(classLoader, folderClass, folderInfoField, noLabelModule)) {
                    anyHooked = true
                }
            }
        }
        return anyHooked
    }

    private fun hookFolderAnimBlurParams(
        classLoader: ClassLoader,
        folderClass: Class<*>,
        folderInfoField: Field
    ): Boolean {
        return try {
            val floatType = Float::class.javaPrimitiveType!!
            val intType = Int::class.javaPrimitiveType!!
            val boolType = Boolean::class.javaPrimitiveType!!
            val updateMethod = findMethod(
                folderClass,
                "updateFolderAnimBlurParams",
                floatType,
                Rect::class.java,
                floatType,
                floatType,
                intType,
                intType,
                boolType
            )

            val blurDataClass = runCatching { classLoader.loadClass(BLUR_AREA_DATA_CLASS) }.getOrNull()
            val folderBlurDataField = blurDataClass?.let { cls ->
                folderClass.declaredFields
                    .singleOrNull { !Modifier.isStatic(it.modifiers) && it.type == cls }
                    ?.apply { isAccessible = true }
            }
            val blurAlphaField = blurDataClass?.let { runCatching { findField(it, "blurAlpha") }.getOrNull() }
            val blurRadiusField = blurDataClass?.let { runCatching { findField(it, "blurRadius") }.getOrNull() }

            val staticBlurViewClass = runCatching { classLoader.loadClass(STATIC_BLUR_VIEW_CLASS) }.getOrNull()
            val folderStaticBlurViewField = staticBlurViewClass?.let { cls ->
                folderClass.declaredFields
                    .singleOrNull { !Modifier.isStatic(it.modifiers) && it.type == cls }
                    ?.apply { isAccessible = true }
            }

            val delegateClass = runCatching { classLoader.loadClass(LAUNCHER_DELEGATE_CLASS) }.getOrNull()
            val folderLauncherDelegateField =
                resolveFieldByType(folderClass, null, delegateClass, "mLauncherDelegate")
            val delegateGetLauncher = delegateClass?.let { runCatching { findMethod(it, "getLauncher") }.getOrNull() }
            val launcherClass = runCatching { classLoader.loadClass(LAUNCHER_CLASS) }.getOrNull()
            val updateBlurWithConsumer = launcherClass?.let {
                runCatching { findMethod(it, "updateAreaBlur", Consumer::class.java) }.getOrNull()
            }
            val updateBlurNoArgs = if (updateBlurWithConsumer == null) {
                launcherClass?.let { runCatching { findMethod(it, "updateAreaBlur") }.getOrNull() }
            } else {
                null
            }

            val updateStaticBlur = if (launcherClass != null && staticBlurViewClass != null) {
                runCatching {
                    findMethod(
                        launcherClass,
                        "updateStaticWallpaperBlurFolder",
                        staticBlurViewClass,
                        floatType
                    )
                }.getOrNull()
            } else {
                null
            }

            hookWithId(updateMethod, "big_folder_disable_bg_folder_anim_blur") { chain ->
                chain.proceed()
                try {
                    val folder = chain.thisObject ?: return@hookWithId null
                    if (!isBigFolderInfo(folderInfoField.get(folder))) {
                        pendingOpenStaticBlurAlpha = null
                        return@hookWithId null
                    }
                    val alpha = (chain.args[0] as Float).coerceIn(0f, 1f)
                    pendingOpenStaticBlurAlpha = alpha

                    if (folderBlurDataField != null && blurAlphaField != null && blurRadiusField != null) {
                        val blurData = folderBlurDataField.get(folder)
                        if (blurData != null &&
                            blurRadiusField.getFloat(blurData) > 0f &&
                            blurAlphaField.getFloat(blurData) > alpha
                        ) {
                            blurAlphaField.setFloat(blurData, alpha)
                            val launcher = folderLauncherDelegateField?.get(folder)
                                ?.let { delegateGetLauncher?.invoke(it) }
                            if (launcher != null) {
                                if (updateBlurWithConsumer != null) {
                                    updateBlurWithConsumer.invoke(launcher, null)
                                } else {
                                    updateBlurNoArgs?.invoke(launcher)
                                }
                            }
                        }
                    }

                    val staticBlurView = folderStaticBlurViewField?.get(folder) as? View
                    if (staticBlurView != null && staticBlurView.alpha > alpha) {
                        staticBlurView.alpha = alpha
                    }
                } catch (t: Throwable) {
                    logger.debug("BigFolderDisableBackground: updateFolderAnimBlurParams sync failed: ${t.message}")
                }
                null
            }

            updateStaticBlur?.let { method ->
                hookWithId(method, "big_folder_disable_bg_static_blur_init") { chain ->
                    chain.proceed()
                    val depth = chain.args.getOrNull(1) as? Float ?: return@hookWithId null
                    if (depth > 0f) {
                        val pendingAlpha = pendingOpenStaticBlurAlpha
                        if (pendingAlpha != null) {
                            pendingOpenStaticBlurAlpha = null
                            val view = chain.args.getOrNull(0) as? View
                            if (view != null && view.alpha > pendingAlpha) {
                                view.alpha = pendingAlpha
                            }
                        }
                    }
                    null
                }
            }
            true
        } catch (t: Throwable) {
            logger.warn("BigFolderDisableBackground: Folder.updateFolderAnimBlurParams skipped: ${t.message}")
            false
        }
    }

    private fun hookFolderAnimationManagerColors(
        classLoader: ClassLoader,
        folderClass: Class<*>,
        folderInfoField: Field,
        noLabelModule: JsonObject?
    ): Boolean {
        return try {
            val famClass = classLoader.loadClass(FOLDER_ANIM_MGR_CLASS)
            val famFolderField = resolveFieldByType(
                famClass,
                readString(noLabelModule, DexIndexConstants.Keys.NO_LABEL_FOLDER_ANIM_FOLDER_FIELD),
                folderClass,
                "mFolder"
            ) ?: return false

            val createSetName =
                readString(noLabelModule, DexIndexConstants.Keys.NO_LABEL_FOLDER_ANIM_CREATE_SET_METHOD)
                    ?: "createAnimatorSet"
            val createSetMethod = findMethod(famClass, createSetName, Boolean::class.javaPrimitiveType)

            val intType = Int::class.javaPrimitiveType!!
            val bgUpdateMethod = famClass.declaredMethods.singleOrNull { m ->
                Modifier.isStatic(m.modifiers) &&
                    m.returnType == Void.TYPE &&
                    m.parameterCount >= 18 &&
                    m.parameterTypes[0] == famClass &&
                    m.parameterTypes.last() == ValueAnimator::class.java &&
                    m.parameterTypes.contains(ArgbEvaluator::class.java) &&
                    m.parameterTypes.any { it.name == LAUNCHER_CLASS }
            }?.apply { isAccessible = true } ?: return false

            val argbIdx = bgUpdateMethod.parameterTypes.indexOf(ArgbEvaluator::class.java)
            if (argbIdx < 0 || argbIdx + 4 >= bgUpdateMethod.parameterCount) return false
            if ((1..4).any { bgUpdateMethod.parameterTypes[argbIdx + it] != intType }) return false

            hookWithId(createSetMethod, "big_folder_disable_bg_fam_create") { chain ->
                val fam = chain.thisObject
                val isOpening = chain.args.getOrNull(0) as? Boolean
                if (fam != null && isOpening != null) {
                    isOpeningByFam[fam] = isOpening
                }
                chain.proceed()
            }

            hookWithId(bgUpdateMethod, "big_folder_disable_bg_fam_bg_color") { chain ->
                try {
                    val fam = chain.args.getOrNull(0) ?: return@hookWithId chain.proceed()
                    val folder = famFolderField.get(fam) ?: return@hookWithId chain.proceed()
                    if (!isBigFolderInfo(folderInfoField.get(folder))) {
                        return@hookWithId chain.proceed()
                    }
                    val isOpening = isOpeningByFam[fam] ?: return@hookWithId chain.proceed()
                    val args = chain.args.toTypedArray()
                    args[argbIdx] = clampingArgbEvaluator
                    if (isOpening) {
                        val openFill = args[argbIdx + 2] as Int
                        val openStroke = args[argbIdx + 4] as Int
                        args[argbIdx + 1] = openFill and RGB_MASK
                        args[argbIdx + 3] = openStroke and RGB_MASK
                    } else {
                        val openFill = args[argbIdx + 1] as Int
                        val openStroke = args[argbIdx + 3] as Int
                        args[argbIdx + 2] = openFill and RGB_MASK
                        args[argbIdx + 4] = openStroke and RGB_MASK
                    }
                    return@hookWithId chain.proceed(args)
                } catch (t: Throwable) {
                    logger.debug("BigFolderDisableBackground: FAM color hook fallback: ${t.message}")
                }
                chain.proceed()
            }
            true
        } catch (t: Throwable) {
            logger.warn("BigFolderDisableBackground: FolderAnimationManager color hook skipped: ${t.message}")
            false
        }
    }

    private fun hookLabelColor(
        classLoader: ClassLoader,
        alignModule: JsonObject?,
        extModule: JsonObject?
    ): Boolean {
        return try {
            val fi = classLoader.loadClass(FOLDER_ICON_CLASS)
            val folderInfoClass = classLoader.loadClass(FOLDER_INFO_CLASS)
            ensureInfoSpanFields(folderInfoClass)

            val fiInfo = resolveFieldByType(
                fi,
                readString(alignModule, DexIndexConstants.Keys.BIG_FOLDER_ALIGN_FI_INFO_FIELD),
                folderInfoClass,
                "mInfo"
            ) ?: return false
            val bubbleClass = runCatching { classLoader.loadClass(BUBBLE_TEXT_VIEW_CLASS) }.getOrNull()
            val fiLabel = resolveFieldByType(
                fi,
                readString(alignModule, DexIndexConstants.Keys.BIG_FOLDER_ALIGN_FI_LABEL_FIELD),
                bubbleClass,
                "mFolderName",
                "folderBubbleTextView",
                "e"
            ) ?: return false
            val setNameColor = resolveOptionalMethodWithParams(
                fi,
                readString(extModule, DexIndexConstants.Keys.BIG_FOLDER_EXT_TITLE_FI_SET_NAME_COLOR_METHOD),
                listOf("setFolderNameTextColor"),
                Int::class.javaPrimitiveType
            ) ?: return false

            hookWithId(setNameColor, "big_folder_disable_bg_name_color") { chain ->
                val icon = chain.thisObject
                if (icon != null && isBigFolderInfo(runCatching { fiInfo.get(icon) }.getOrNull())) {
                    val color = chain.args.getOrNull(0) as? Int
                    val label = runCatching { fiLabel.get(icon) as? TextView }.getOrNull()
                    if (color != null && label != null) {
                        label.setTextColor(color)
                        label.invalidate()
                        return@hookWithId null
                    }
                }
                chain.proceed()
            }
            true
        } catch (t: Throwable) {
            logger.warn("BigFolderDisableBackground: label color hook skipped: ${t.message}")
            false
        }
    }

    private fun ensureInfoSpanFields(folderInfoClass: Class<*>) {
        if (infoSpanX == null) infoSpanX = findField(folderInfoClass, "spanX")
        if (infoSpanY == null) infoSpanY = findField(folderInfoClass, "spanY")
    }

    private fun isBigFolderBg(pbInstance: Any?): Boolean {
        if (pbInstance == null) return false
        return runCatching {
            pbSpanX.getInt(pbInstance) > 1 || pbSpanY.getInt(pbInstance) > 1
        }.getOrDefault(false)
    }

    private fun isBigFolderInfo(info: Any?): Boolean {
        if (info == null) return false
        val sx = infoSpanX ?: return false
        val sy = infoSpanY ?: return false
        return runCatching {
            sx.getInt(info) > 1 || sy.getInt(info) > 1
        }.getOrDefault(false)
    }

    private fun resolveFieldByType(
        owner: Class<*>,
        indexed: String?,
        targetType: Class<*>?,
        vararg fallbacks: String
    ): Field? {
        if (indexed != null) {
            runCatching { findField(owner, indexed) }.getOrNull()?.let { return it }
        }
        for (name in fallbacks) {
            runCatching { findField(owner, name) }.getOrNull()?.let { return it }
        }
        if (targetType == null) return null
        return owner.declaredFields
            .singleOrNull { !Modifier.isStatic(it.modifiers) && targetType.isAssignableFrom(it.type) }
            ?.apply { isAccessible = true }
    }

    private fun resolveOptionalMethodWithParams(
        owner: Class<*>,
        indexed: String?,
        fallbacks: List<String>,
        vararg paramTypes: Class<*>?
    ): Method? {
        if (indexed != null) {
            runCatching { findMethod(owner, indexed, *paramTypes) }.getOrNull()?.let { return it }
        }
        for (name in fallbacks) {
            runCatching { findMethod(owner, name, *paramTypes) }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun readString(module: JsonObject?, key: String): String? =
        module?.get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotEmpty() }

    private companion object {
        const val PREVIEW_BG_CLASS = "com.android.launcher3.folder.PreviewBackground"
        const val FOLDER_ICON_CLASS = "com.android.launcher3.folder.FolderIcon"
        const val FOLDER_CLASS = "com.android.launcher3.folder.Folder"
        const val FOLDER_INFO_CLASS = "com.android.launcher3.model.data.FolderInfo"
        const val FOLDER_ANIM_MGR_CLASS = "com.android.launcher3.folder.FolderAnimationManager"
        const val BUBBLE_TEXT_VIEW_CLASS = "com.android.launcher3.BubbleTextView"
        const val BLUR_UTILS_CLASS = "com.zui.launcher.blur.BlurUtils"
        const val BLUR_AREA_DATA_CLASS = "com.zui.launcher.blur.LauncherBlurAreaData"
        const val STATIC_BLUR_VIEW_CLASS = "com.zui.launcher.blur.StaticBlurView"
        const val LAUNCHER_DELEGATE_CLASS = "com.android.launcher3.folder.LauncherDelegate"
        const val LAUNCHER_CLASS = "com.android.launcher3.Launcher"
        const val RGB_MASK = 0x00FFFFFF
    }
}
