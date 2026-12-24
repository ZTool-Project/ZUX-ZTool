package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Path
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Field
import java.util.Collections
import java.util.WeakHashMap

/** Forces SystemUI split-shade in portrait, aligns portrait split-shade notifications, and optionally overrides portrait QS tile columns. */
class PortraitSplitShadeHook : AppHookModule() {

    companion object {
        private const val RES_NAME_SPLIT_SHADE = "config_use_split_notification_shade"
        private const val RES_NAME_NUM_COLUMNS = "quick_settings_num_columns"
        private const val RES_NAME_MAX_TILES = "quick_qs_panel_max_tiles"
        private const val HOOK_ID_SPLIT_SHADE = "portrait_split_shade_res_bool"
        private const val HOOK_ID_TILE_COLUMNS = "portrait_split_shade_res_int"
        private const val HOOK_ID_SLIDER_WIDTH = "portrait_split_shade_slider_width"
        private const val TOGGLE_SLIDER_VIEW_CLASS = "com.android.systemui.settings.ToggleSliderView"
        private const val NSSL_CLASS =
            "com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout"
        private const val SWIPE_HELPER_CLASS =
            "com.android.systemui.statusbar.notification.stack.NotificationSwipeHelper"
        private const val SIZE_CALC_CLASS =
            "com.android.systemui.statusbar.notification.stack.NotificationStackSizeCalculator"
        private const val EMPTY_SHADE_VIEW_CLASS =
            "com.android.systemui.statusbar.notification.emptyshade.ui.view.EmptyShadeIconView"
        private const val EMPTY_SHADE_VIEW_STATE_CLASS =
            "com.android.systemui.statusbar.notification.emptyshade.ui.view.EmptyShadeIconView\$EmptyShadeViewState"
        private const val EXPANDABLE_VIEW_STATE_CLASS =
            "com.android.systemui.statusbar.notification.stack.ExpandableViewState"
        private const val ANIMATION_PROPERTIES_CLASS =
            "com.android.systemui.statusbar.notification.stack.AnimationProperties"

        private const val RES_HEADER_ACTIONS_HEIGHT = "qqs_header_footer_actions_height"
        private const val RES_FIXED_QS_PADDING_TOP = "fixed_qs_panel_container_padding_top"
        private const val RES_DEFAULT_NSSL_TOP_PADDING = "notification_stack_scroller_top_padding"

        private const val HOOK_ID_INIT_VIEW = "portrait_split_shade_notif_align_init_view"
        private const val HOOK_ID_UPDATE_SPLIT = "portrait_split_shade_notif_align_update_split"
        private const val HOOK_ID_CONFIG_CHANGED = "portrait_split_shade_notif_align_config_changed"
        private const val HOOK_ID_CLIP_PATH = "portrait_split_shade_notif_align_clip_path"
        private const val HOOK_ID_EMPTY_APPLY = "portrait_split_shade_notif_align_empty_apply"
        private const val HOOK_ID_EMPTY_ANIMATE = "portrait_split_shade_notif_align_empty_animate"

        private const val HORIZONTAL_SLIDER_TYPE = 2
        private const val MIN_TILE_COLUMNS = 2
        private const val MAX_TILE_COLUMNS = 8
        private const val STATUS_BAR_STATE_SHADE = 0
        private const val STATUS_BAR_STATE_KEYGUARD = 1
        private const val MAX_CONTAINER_PARENT_DEPTH = 4
    }

    @Volatile
    private var cachedSplitShadeResId = 0

    @Volatile
    private var cachedNumColumnsResId = 0

    @Volatile
    private var cachedMaxTilesResId = 0

    @Volatile
    private var cachedNativeNumColumns = 0

    @Volatile
    private var cachedHeaderActionsResId = 0

    @Volatile
    private var cachedFixedQsPaddingTopResId = 0

    @Volatile
    private var cachedDefaultTopPaddingResId = 0

    private val isReadingNative = ThreadLocal.withInitial { false }

    private val suppressQsOverScroll = ThreadLocal.withInitial { false }

    override fun getModuleName(): String = PreferenceKeys.PORTRAIT_SPLIT_SHADE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        if (remotePreferences.getBoolean(
                PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.name,
                PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.default
            )
        ) {
            logger.warn("PortraitSplitShadeHook takes precedence over expand_qs_panel_portrait")
        }

        val classLoader = param.defaultClassLoader
        hookSplitShadeResource()
        hookPortraitSplitShadeReboundFix(classLoader)
        hookHorizontalSliderWidth(classLoader)
        hookSplitShadeNotificationAlign(classLoader)
        hookPortraitTileColumns()
    }

    @SuppressLint("DiscouragedApi")
    private fun hookSplitShadeResource() {
        val getBooleanMethod = findMethod(
            Resources::class.java,
            "getBoolean",
            Int::class.javaPrimitiveType
        )

        hookWithId(getBooleanMethod, HOOK_ID_SPLIT_SHADE) { chain ->
            val id = chain.args[0] as Int
            var targetId = cachedSplitShadeResId
            val res = chain.thisObject as? Resources
            if (targetId == 0 && (id ushr 24) != 0x01 && res != null) {
                val resolved = res.getIdentifier(
                    RES_NAME_SPLIT_SHADE,
                    "bool",
                    ScopeKeys.SYSTEM_UI.packageName
                )
                if (resolved != 0) {
                    cachedSplitShadeResId = resolved
                    targetId = resolved
                    logger.info("Resolved $RES_NAME_SPLIT_SHADE = 0x${resolved.toString(16)}")
                }
            }

            if (targetId != 0 && id == targetId && res != null) {
                val matchesPackage = runCatching {
                    res.getResourcePackageName(id) == ScopeKeys.SYSTEM_UI.packageName
                }.getOrDefault(false)
                if (matchesPackage) {
                    logger.trace("Overriding $RES_NAME_SPLIT_SHADE -> true")
                    return@hookWithId true
                }
            }

            chain.proceed()
        }

        logger.info("PortraitSplitShadeHook installed")
    }

    @SuppressLint("DiscouragedApi")
    private fun hookPortraitTileColumns() {
        val customColumnsEnabled = remotePreferences.getBoolean(
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.name,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.default
        )
        if (!customColumnsEnabled) return

        val customColumns = remotePreferences.getInt(
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.name,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.default
        ).coerceIn(MIN_TILE_COLUMNS, MAX_TILE_COLUMNS)

        val getIntegerMethod = findMethod(
            Resources::class.java,
            "getInteger",
            Int::class.javaPrimitiveType
        )

        hookWithId(getIntegerMethod, HOOK_ID_TILE_COLUMNS) { chain ->
            val id = chain.args[0] as Int
            var numColsId = cachedNumColumnsResId
            var maxTilesId = cachedMaxTilesResId
            val res = chain.thisObject as? Resources
            if ((numColsId == 0 || maxTilesId == 0) && (id ushr 24) != 0x01 && res != null) {
                if (numColsId == 0) {
                    val resolved = res.getIdentifier(
                        RES_NAME_NUM_COLUMNS,
                        "integer",
                        ScopeKeys.SYSTEM_UI.packageName
                    )
                    if (resolved != 0) {
                        cachedNumColumnsResId = resolved
                        numColsId = resolved
                    }
                }
                if (maxTilesId == 0) {
                    val resolved = res.getIdentifier(
                        RES_NAME_MAX_TILES,
                        "integer",
                        ScopeKeys.SYSTEM_UI.packageName
                    )
                    if (resolved != 0) {
                        cachedMaxTilesResId = resolved
                        maxTilesId = resolved
                    }
                }
            }

            if (id != numColsId && id != maxTilesId) {
                return@hookWithId chain.proceed()
            }
            if (isReadingNative.get() == true || res == null) {
                return@hookWithId chain.proceed()
            }
            val matchesPackage = runCatching {
                res.getResourcePackageName(id) == ScopeKeys.SYSTEM_UI.packageName
            }.getOrDefault(false)
            if (!matchesPackage || res.configuration.orientation != Configuration.ORIENTATION_PORTRAIT) {
                return@hookWithId chain.proceed()
            }

            if (id == numColsId) {
                if (cachedNativeNumColumns == 0) {
                    cachedNativeNumColumns = chain.proceed() as Int
                }
                return@hookWithId customColumns
            }

            // Scale quick_qs_panel_max_tiles proportionally to keep the native row count in portrait.
            val nativeMaxTiles = chain.proceed() as Int
            if (cachedNativeNumColumns == 0 && numColsId != 0) {
                isReadingNative.set(true)
                try {
                    cachedNativeNumColumns = res.getInteger(numColsId)
                } finally {
                    isReadingNative.set(false)
                }
            }
            val nativeRows = if (cachedNativeNumColumns > 0) {
                (nativeMaxTiles / cachedNativeNumColumns).coerceAtLeast(1)
            } else {
                2
            }
            customColumns * nativeRows
        }

        logger.info("PortraitSplitShadeHook: portrait custom columns enabled ($customColumns)")
    }

    // See docs/research/portrait_split_shade_rebound_regression.md
    private fun hookPortraitSplitShadeReboundFix(classLoader: ClassLoader) {
        val animEnableMethod = runCatching {
            val reboundFeatureClass = classLoader.loadClass("com.android.systemui.shade.QsReboundFeature")
            findMethod(reboundFeatureClass, "animEnable")
        }.getOrNull() ?: return

        runCatching {
            val npvcClass = classLoader.loadClass("com.android.systemui.shade.NotificationPanelViewController")
            val qsControllerClass = classLoader.loadClass("com.android.systemui.shade.QuickSettingsControllerImpl")
            val qsFragmentLegacyClass = classLoader.loadClass("com.android.systemui.qs.QSFragmentLegacy")
            val qsImplClass = classLoader.loadClass("com.android.systemui.qs.QSImpl")
            val notifQsContainerClass =
                classLoader.loadClass("com.android.systemui.shade.NotificationsQuickSettingsContainer")
            val zuiNotifQsContainerClass =
                classLoader.loadClass("com.android.systemui.shade.ZuiNotificationsQuickSettingsContainer")

            val npvcSplitShadeField = findField(npvcClass, "mSplitShadeEnabled")
            val npvcBarStateField = findField(npvcClass, "mBarState")
            val npvcViewField = findField(npvcClass, "mView")
            val npvcQsControllerField = findField(npvcClass, "mQsController")
            val qsField = findField(qsControllerClass, "mQs")
            val qsImplField = findField(qsFragmentLegacyClass, "mQsImpl")

            val qsOverScrollingField = findField(qsImplClass, "mOverScrolling")
            val qsInSplitShadeField = findField(qsImplClass, "mInSplitShade")
            val qsStatusBarStateField = findField(qsImplClass, "mStatusBarState")
            val qsRootViewField = findField(qsImplClass, "mRootView")

            val zuiNotifQsContainerField =
                findField(notifQsContainerClass, "mZuiNotificationsQuickSettingsContainer")
            val overallReboundAnimField =
                findField(zuiNotifQsContainerClass, "mZuiOverallReboundAnimation")
            val zuiQsReboundTargetField =
                findField(zuiNotifQsContainerClass, "mZuiQsReboundTarget")
            val animRunningField = findField(overallReboundAnimField.type, "mRunning")

            fun isReboundAnimEnabled(): Boolean =
                runCatching { animEnableMethod.invoke(null) as? Boolean == true }.getOrDefault(false)

            fun resolveQsImpl(npvc: Any): Any? {
                val qsController = npvcQsControllerField.get(npvc) ?: return null
                val qs = qsField.get(qsController) ?: return null
                return when {
                    qsImplClass.isInstance(qs) -> qs
                    qsFragmentLegacyClass.isInstance(qs) -> qsImplField.get(qs)
                    else -> null
                }
            }

            fun isOverallQsReboundRunning(rootView: View): Boolean {
                var current = rootView.parent
                var depth = 0
                while (current != null && depth < MAX_CONTAINER_PARENT_DEPTH) {
                    if (notifQsContainerClass.isInstance(current)) {
                        val zuiContainer = zuiNotifQsContainerField.get(current) ?: return false
                        if (zuiQsReboundTargetField.get(zuiContainer) == null) return false
                        val springAnim = overallReboundAnimField.get(zuiContainer) ?: return false
                        return animRunningField.getBoolean(springAnim)
                    }
                    current = current.parent
                    depth++
                }
                return false
            }

            val setOverExpansionMethod = findMethod(
                npvcClass,
                "setOverExpansion",
                Float::class.javaPrimitiveType
            )
            hookWithId(setOverExpansionMethod, "portrait_split_shade_rebound_over_expansion") { chain ->
                val npvc = chain.thisObject ?: return@hookWithId chain.proceed()
                val view = npvcViewField.get(npvc) as? View ?: return@hookWithId chain.proceed()
                val shouldSuppress = npvcSplitShadeField.getBoolean(npvc) &&
                    npvcBarStateField.getInt(npvc) == STATUS_BAR_STATE_SHADE &&
                    isPortrait(view.resources) &&
                    isReboundAnimEnabled()
                if (!shouldSuppress) return@hookWithId chain.proceed()

                val overExpansion = chain.args[0] as Float
                val qsImpl = resolveQsImpl(npvc)
                if (overExpansion == 0f && qsImpl != null && qsOverScrollingField.getBoolean(qsImpl)) {
                    return@hookWithId chain.proceed()
                }

                suppressQsOverScroll.set(true)
                try {
                    chain.proceed()
                } finally {
                    suppressQsOverScroll.set(false)
                }
            }

            val setOverScrollAmountMethod = findMethod(
                qsImplClass,
                "setOverScrollAmount",
                Int::class.javaPrimitiveType
            )
            hookWithId(setOverScrollAmountMethod, "portrait_split_shade_rebound_qs_overscroll") { chain ->
                if (suppressQsOverScroll.get() == true) {
                    return@hookWithId null
                }
                chain.proceed()
            }

            val setQsExpansionMethod = findMethod(
                qsImplClass,
                "setQsExpansion",
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType
            )
            hookWithId(setQsExpansionMethod, "portrait_split_shade_rebound_qs_expansion") { chain ->
                val qsImpl = chain.thisObject ?: return@hookWithId chain.proceed()
                if (!qsInSplitShadeField.getBoolean(qsImpl) ||
                    qsStatusBarStateField.getInt(qsImpl) != STATUS_BAR_STATE_SHADE ||
                    qsOverScrollingField.getBoolean(qsImpl)
                ) {
                    return@hookWithId chain.proceed()
                }
                val rootView = qsRootViewField.get(qsImpl) as? View ?: return@hookWithId chain.proceed()
                if (!isPortrait(rootView.resources) || !isOverallQsReboundRunning(rootView)) {
                    return@hookWithId chain.proceed()
                }

                qsOverScrollingField.setBoolean(qsImpl, true)
                try {
                    chain.proceed()
                } finally {
                    qsOverScrollingField.setBoolean(qsImpl, false)
                }
            }

            logger.info("PortraitSplitShadeHook: portrait split-shade rebound preservation installed")
        }.onFailure {
            logger.warn("PortraitSplitShadeHook: rebound preservation unavailable: ${it.message}")
        }
    }

    private fun hookHorizontalSliderWidth(classLoader: ClassLoader) {
        runCatching {
            val toggleSliderClass = classLoader.loadClass(TOGGLE_SLIDER_VIEW_CLASS)
            val fromTypeField = findField(toggleSliderClass, "mFromType")
            val refreshSeekBarMethod = findMethod(
                toggleSliderClass,
                "refreshSeekBar",
                ProgressBar::class.java
            )
            hookWithId(refreshSeekBarMethod, HOOK_ID_SLIDER_WIDTH) { chain ->
                val result = chain.proceed()
                val sliderView = chain.thisObject
                val progressBar = chain.args[0] as? ProgressBar ?: return@hookWithId result
                if (fromTypeField.getInt(sliderView) == HORIZONTAL_SLIDER_TYPE) {
                    val lp = progressBar.layoutParams
                    if (lp != null && lp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                        lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                        progressBar.layoutParams = lp
                    }
                }
                result
            }
            logger.info("PortraitSplitShadeHook: hooked ToggleSliderView.refreshSeekBar for MATCH_PARENT width")
        }.onFailure {
            logger.warn("PortraitSplitShadeHook: failed to hook ToggleSliderView.refreshSeekBar: ${it.message}")
        }
    }

    private fun isPortrait(res: Resources, configOverride: Configuration? = null): Boolean {
        val orientation = configOverride?.orientation?.takeIf {
            it != Configuration.ORIENTATION_UNDEFINED
        } ?: res.configuration.orientation
        return orientation == Configuration.ORIENTATION_PORTRAIT
    }

    private fun hookSplitShadeNotificationAlign(classLoader: ClassLoader) {
        runCatching {
            val nsslClass = classLoader.loadClass(NSSL_CLASS)
            val swipeHelperClass = classLoader.loadClass(SWIPE_HELPER_CLASS)
            val sizeCalcClass = classLoader.loadClass(SIZE_CALC_CLASS)

            val shouldUseSplitField = findField(nsslClass, "mShouldUseSplitNotificationShade")
            val scrimTopPaddingField = findField(nsslClass, "mScrimTopPadding")
            val stackScrollAlgoField = findField(nsslClass, "mStackScrollAlgorithm")
            val ambientStateField = findField(nsslClass, "mAmbientState")
            val inHeadsUpPinnedField = findField(nsslClass, "mInHeadsUpPinnedMode")
            val headsUpAnimatingAwayField = findField(nsslClass, "mHeadsUpAnimatingAway")
            val roundedClipPathField = findField(nsslClass, "mRoundedClipPath")
            val clipLeftField = findField(nsslClass, "mRoundedRectClippingLeft")
            val clipTopField = findField(nsslClass, "mRoundedRectClippingTop")
            val clipRightField = findField(nsslClass, "mRoundedRectClippingRight")
            val clipBottomField = findField(nsslClass, "mRoundedRectClippingBottom")
            val clipYTransField = findField(nsslClass, "mRoundedRectClippingYTranslation")
            val clipRadiiField = findField(nsslClass, "mRoundedClipCornerRadii")
            val shouldUseRoundedClipField = findField(nsslClass, "mShouldUseRoundedRectClipping")

            val notifScrimPaddingField = findField(
                stackScrollAlgoField.type,
                "mNotificationScrimPadding"
            )
            val statusBarStateField = findField(ambientStateField.type, "mStatusBarState")
            val alignedInstances = Collections.synchronizedSet(
                Collections.newSetFromMap(WeakHashMap<Any, Boolean>())
            )

            fun syncTopPadding(
                nssl: Any,
                configOverride: Configuration? = null,
                resetByHost: Boolean = false
            ) {
                val res = (nssl as? View)?.resources ?: return
                val shouldAlign = shouldUseSplitField.getBoolean(nssl) &&
                    isPortrait(res, configOverride)
                if (shouldAlign) {
                    val paddingPx = resolveAlignedTopPadding(res) ?: return
                    scrimTopPaddingField.setInt(nssl, paddingPx)
                    val algo = stackScrollAlgoField.get(nssl)
                    if (algo != null) {
                        notifScrimPaddingField.setFloat(algo, paddingPx.toFloat())
                    }
                    alignedInstances.add(nssl)
                    return
                }

                if (resetByHost) {
                    alignedInstances.remove(nssl)
                    return
                }

                if (!alignedInstances.contains(nssl)) return
                val defaultPaddingPx = resolveDefaultTopPadding(res) ?: return
                scrimTopPaddingField.setInt(nssl, defaultPaddingPx)
                val algo = stackScrollAlgoField.get(nssl)
                if (algo != null) {
                    notifScrimPaddingField.setFloat(algo, defaultPaddingPx.toFloat())
                }
                alignedInstances.remove(nssl)
            }

            fun isAlignedSplitShadeActive(nssl: Any): Boolean {
                if (!shouldUseSplitField.getBoolean(nssl)) return false
                val res = (nssl as? View)?.resources ?: return false
                if (!isPortrait(res)) return false
                val ambientState = ambientStateField.get(nssl) ?: return false
                return statusBarStateField.getInt(ambientState) != STATUS_BAR_STATE_KEYGUARD
            }

            val initViewMethod = findMethod(
                nsslClass,
                "initView",
                Context::class.java,
                swipeHelperClass,
                sizeCalcClass
            )
            hookWithId(initViewMethod, HOOK_ID_INIT_VIEW) { chain ->
                val result = chain.proceed()
                syncTopPadding(chain.thisObject, resetByHost = true)
                result
            }

            val updateSplitMethod = findMethod(nsslClass, "updateSplitNotificationShade")
            hookWithId(updateSplitMethod, HOOK_ID_UPDATE_SPLIT) { chain ->
                val result = chain.proceed()
                syncTopPadding(chain.thisObject)
                result
            }

            val onConfigChangedMethod = findMethod(
                nsslClass,
                "onConfigurationChanged",
                Configuration::class.java
            )
            hookWithId(onConfigChangedMethod, HOOK_ID_CONFIG_CHANGED) { chain ->
                val result = chain.proceed()
                val target = chain.thisObject
                if (nsslClass.isInstance(target)) {
                    syncTopPadding(target, configOverride = chain.args[0] as? Configuration)
                }
                result
            }

            val updateClipPathMethod = findMethod(nsslClass, "updateRoundedClipPath")
            hookWithId(updateClipPathMethod, HOOK_ID_CLIP_PATH) { chain ->
                val result = chain.proceed()
                val nssl = chain.thisObject
                if (!isAlignedSplitShadeActive(nssl)) return@hookWithId result
                if (inHeadsUpPinnedField.getBoolean(nssl) || headsUpAnimatingAwayField.getBoolean(nssl)) {
                    return@hookWithId result
                }

                // Negative rawTop indicates HUN pull-down expansion; leave host bounds intact.
                val rawTop = clipTopField.getInt(nssl)
                if (rawTop < 0) return@hookWithId result

                val targetPadding = scrimTopPaddingField.getInt(nssl)
                if (targetPadding <= rawTop) return@hookWithId result

                val yTrans = clipYTransField.getInt(nssl)
                val effectiveTop = targetPadding + yTrans
                val effectiveBottom = clipBottomField.getInt(nssl) + yTrans
                if (effectiveTop >= effectiveBottom) return@hookWithId result

                val clipPath = roundedClipPathField.get(nssl) as? Path ?: return@hookWithId result
                val radii = clipRadiiField.get(nssl) as? FloatArray ?: return@hookWithId result
                val left = clipLeftField.getInt(nssl).toFloat()
                val right = clipRightField.getInt(nssl).toFloat()

                clipPath.reset()
                clipPath.addRoundRect(
                    left,
                    effectiveTop.toFloat(),
                    right,
                    effectiveBottom.toFloat(),
                    radii,
                    Path.Direction.CW
                )
                if (shouldUseRoundedClipField.getBoolean(nssl)) {
                    (nssl as? View)?.invalidate()
                }
                result
            }

            hookEmptyShadeAlignment(
                classLoader = classLoader,
                nsslClass = nsslClass,
                scrimTopPaddingField = scrimTopPaddingField,
                isAlignedSplitShadeActive = ::isAlignedSplitShadeActive
            )

            logger.info("PortraitSplitShadeHook: portrait split-shade notification alignment installed")
        }.onFailure {
            logger.warn("PortraitSplitShadeHook: notification alignment unavailable: ${it.message}")
        }
    }

    private fun hookEmptyShadeAlignment(
        classLoader: ClassLoader,
        nsslClass: Class<*>,
        scrimTopPaddingField: Field,
        isAlignedSplitShadeActive: (Any) -> Boolean
    ) {
        runCatching {
            val emptyShadeViewClass = classLoader.loadClass(EMPTY_SHADE_VIEW_CLASS)
            val emptyShadeViewStateClass = classLoader.loadClass(EMPTY_SHADE_VIEW_STATE_CLASS)
            val expandableViewStateClass = classLoader.loadClass(EXPANDABLE_VIEW_STATE_CLASS)
            val animPropsClass = classLoader.loadClass(ANIMATION_PROPERTIES_CLASS)
            val yTranslationField = findField(expandableViewStateClass, "mYTranslation")

            fun applyEmptyShadeOffset(viewState: Any, view: Any?) {
                val targetView = view as? View ?: return
                val parent = targetView.parent ?: return
                if (!nsslClass.isInstance(parent)) return
                if (!isAlignedSplitShadeActive(parent)) return
                val paddingPx = scrimTopPaddingField.getInt(parent)
                if (paddingPx > 0) {
                    yTranslationField.setFloat(viewState, paddingPx.toFloat())
                }
            }

            val applyToViewMethod = findMethod(
                emptyShadeViewStateClass,
                "applyToView",
                View::class.java
            )
            hookWithId(applyToViewMethod, HOOK_ID_EMPTY_APPLY) { chain ->
                applyEmptyShadeOffset(chain.thisObject, chain.args[0])
                chain.proceed()
            }

            val animateToMethod = findMethod(
                expandableViewStateClass,
                "animateTo",
                View::class.java,
                animPropsClass
            )
            hookWithId(animateToMethod, HOOK_ID_EMPTY_ANIMATE) { chain ->
                val targetView = chain.args[0]
                if (emptyShadeViewClass.isInstance(targetView)) {
                    applyEmptyShadeOffset(chain.thisObject, targetView)
                }
                chain.proceed()
            }
        }.onFailure {
            logger.warn("PortraitSplitShadeHook: empty shade alignment unavailable: ${it.message}")
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun resolveDimenId(res: Resources, name: String, cached: Int): Int {
        if (cached != 0) return cached
        return res.getIdentifier(name, "dimen", ScopeKeys.SYSTEM_UI.packageName)
    }

    private fun resolveAlignedTopPadding(res: Resources): Int? {
        val headerId = resolveDimenId(res, RES_HEADER_ACTIONS_HEIGHT, cachedHeaderActionsResId)
            .also { if (it != 0) cachedHeaderActionsResId = it }
        val fixedTopId = resolveDimenId(res, RES_FIXED_QS_PADDING_TOP, cachedFixedQsPaddingTopResId)
            .also { if (it != 0) cachedFixedQsPaddingTopResId = it }
        if (headerId == 0 || fixedTopId == 0) return null
        val sum = res.getDimensionPixelSize(headerId) + res.getDimensionPixelSize(fixedTopId)
        return sum.takeIf { it > 0 }
    }

    private fun resolveDefaultTopPadding(res: Resources): Int? {
        val defaultId = resolveDimenId(res, RES_DEFAULT_NSSL_TOP_PADDING, cachedDefaultTopPaddingResId)
            .also { if (it != 0) cachedDefaultTopPaddingResId = it }
        if (defaultId == 0) return null
        return res.getDimensionPixelSize(defaultId)
    }
}
