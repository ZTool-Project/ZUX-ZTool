package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.Path
import android.view.View
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Field

/** Aligns the split-shade notification stack top with the first QS tile row. */
class SplitShadeNotificationAlignHook : AppHookModule() {

    companion object {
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

        private const val HOOK_ID_INIT_VIEW = "split_shade_notif_align_init_view"
        private const val HOOK_ID_UPDATE_SPLIT = "split_shade_notif_align_update_split"
        private const val HOOK_ID_CLIP_PATH = "split_shade_notif_align_clip_path"
        private const val HOOK_ID_EMPTY_APPLY = "split_shade_notif_align_empty_apply"
        private const val HOOK_ID_EMPTY_ANIMATE = "split_shade_notif_align_empty_animate"

        private const val STATUS_BAR_STATE_KEYGUARD = 1
    }

    @Volatile
    private var cachedHeaderActionsResId = 0

    @Volatile
    private var cachedFixedQsPaddingTopResId = 0

    @Volatile
    private var cachedDefaultTopPaddingResId = 0

    override fun getModuleName(): String = PreferenceKeys.SPLIT_SHADE_ALIGN_NOTIFICATIONS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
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

        fun syncTopPadding(nssl: Any) {
            val res = (nssl as? View)?.resources ?: return
            val isSplit = shouldUseSplitField.getBoolean(nssl)
            val paddingPx = if (isSplit) {
                resolveAlignedTopPadding(res)
            } else {
                resolveDefaultTopPadding(res)
            } ?: return

            scrimTopPaddingField.setInt(nssl, paddingPx)
            val algo = stackScrollAlgoField.get(nssl)
            if (algo != null) {
                notifScrimPaddingField.setFloat(algo, paddingPx.toFloat())
            }
        }

        fun isAlignedSplitShadeActive(nssl: Any): Boolean {
            if (!shouldUseSplitField.getBoolean(nssl)) return false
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
            syncTopPadding(chain.thisObject)
            result
        }

        val updateSplitMethod = findMethod(nsslClass, "updateSplitNotificationShade")
        hookWithId(updateSplitMethod, HOOK_ID_UPDATE_SPLIT) { chain ->
            val result = chain.proceed()
            syncTopPadding(chain.thisObject)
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

        logger.info("SplitShadeNotificationAlignHook installed")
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
            logger.warn("SplitShadeNotificationAlignHook: empty shade alignment unavailable: ${it.message}")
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
