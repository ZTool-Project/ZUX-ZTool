package com.qimian233.ztool.hook.modules.packageinstaller

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RelativeLayout
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Wraps Lenovo OEM `*Extra` installer flows in a translucent, non-animated rounded dialog card. */
@SuppressLint("PrivateApi", "DiscouragedApi")
class PackageInstallerOemDialogHook : AppHookModule() {

    @Volatile
    private var installed = false

    private val forcePhoneLayoutDepth = ThreadLocal.withInitial { 0 }

    override fun getModuleName(): String = PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.PACKAGE_INSTALLER.packageName)

    override fun isEnabled(): Boolean = runCatching {
        val prefs = remotePreferences
        isOemDialogStyleActive(
            nativeStyle = prefs.getBoolean(
                PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK.name,
                PreferenceKeys.PACKAGE_INSTALLER_STYLE_HOOK.default,
            ),
            oemDialogStyle = prefs.getBoolean(
                PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.name,
                PreferenceKeys.PACKAGE_INSTALLER_OEM_DIALOG_STYLE.default,
            ),
        )
    }.getOrDefault(false)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (installed) return
        val loader = param.defaultClassLoader
        installWindowAndTransitionHooks(loader)
        installUiUtilsHooks(loader)
        installActivityExtraHooks(loader)
        installSimpleExtraHook(
            loader = loader,
            className = CLASS_INSTALL_INSTALLING_EXTRA,
            hookId = "pi_oem_dlg_installing_init",
            dismissOnOutsideTap = false,
            stageCompactor = ::compactProgressStage,
        )
        installSuccessExtraHooks(loader)
        installSimpleExtraHook(
            loader = loader,
            className = CLASS_INSTALL_FAILED_EXTRA,
            hookId = "pi_oem_dlg_failed_init",
            dismissOnOutsideTap = true,
            stageCompactor = ::compactFailedStage,
        )
        installPackageUtilHook(loader)
        if (currentInitHookCount == 0) {
            logger.error("No supported PackageInstaller OEM dialog target found")
            return
        }
        installed = true
        logger.info("PackageInstaller OEM dialog sizing hooks installed")
    }

    private fun installUiUtilsHooks(loader: ClassLoader) {
        runCatching {
            val uiUtilsClass = loader.loadClass(CLASS_UI_UTILS)
            hookWithId(findMethod(uiUtilsClass, "isPadDevice"), "pi_oem_dlg_is_pad") { chain ->
                if (isEnabled() && (forcePhoneLayoutDepth.get() ?: 0) > 0) false else chain.proceed()
            }
            hookWithId(
                findMethod(uiUtilsClass, "setStatusBarHeight", Activity::class.java, Int::class.javaPrimitiveType),
                "pi_oem_dlg_status_bar_h",
            ) { chain ->
                if (isEnabled() && isTargetExtraActivity(chain.args.getOrNull(0))) null else chain.proceed()
            }
            runCatching {
                findMethod(
                    uiUtilsClass,
                    "SetNavbarIconDark",
                    Activity::class.java,
                    Boolean::class.javaObjectType,
                )
            }.getOrNull()?.let { method ->
                hookWithId(method, "pi_oem_dlg_navbar_dark") { chain ->
                    val activity = chain.args.getOrNull(0) as? Activity
                    if (isEnabled() && activity != null && isAnyOemExtraActivity(activity)) {
                        try {
                            enforceTransparentWindowChrome(
                                activity,
                                isCardActivity = isTargetExtraActivity(activity),
                            )
                        } catch (_: Throwable) {}
                        null
                    } else {
                        chain.proceed()
                    }
                }
            }
            runCatching {
                findMethod(
                    uiUtilsClass,
                    "setStatusBarStyle",
                    Activity::class.java,
                    Boolean::class.javaObjectType,
                )
            }.getOrNull()?.let { method ->
                hookWithId(method, "pi_oem_dlg_status_bar_style") { chain ->
                    val activity = chain.args.getOrNull(0) as? Activity
                    if (isEnabled() && activity != null && isAnyOemExtraActivity(activity)) {
                        try {
                            enforceTransparentWindowChrome(
                                activity,
                                isCardActivity = isTargetExtraActivity(activity),
                            )
                        } catch (_: Throwable) {}
                        true
                    } else {
                        chain.proceed()
                    }
                }
            }
        }.onFailure {
            logger.warn("UIUtils hooks unavailable: ${it.message}")
        }
    }

    private fun installWindowAndTransitionHooks(loader: ClassLoader) {
        runCatching {
            val onCreate = findMethod(Activity::class.java, "onCreate", Bundle::class.java)
            hookWithId(onCreate, "pi_oem_dlg_activity_on_create") { chain ->
                val activity = (chain.thisObject as? Activity)?.takeIf {
                    isEnabled() && isAnyOemExtraActivity(it)
                }
                if (activity != null) {
                    runCatching { prepareTranslucentWindowBeforeCreate(activity) }
                        .onFailure { logger.warn("prepareTranslucentWindowBeforeCreate skipped: ${it.message}") }
                }
                val result = chain.proceed()
                if (activity != null) {
                    runCatching {
                        enforceTransparentWindowChrome(
                            activity,
                            isCardActivity = isTargetExtraActivity(activity),
                        )
                    }.onFailure {
                        logger.warn("enforceTransparentWindowChrome skipped: ${it.message}")
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("Activity.onCreate translucent hook unavailable: ${it.message}")
        }

        runCatching {
            val startActivityForResult = findMethod(
                Activity::class.java,
                "startActivityForResult",
                Intent::class.java,
                Int::class.javaPrimitiveType,
                Bundle::class.java,
            )
            hookWithId(startActivityForResult, "pi_oem_dlg_start_activity") { chain ->
                if (!isEnabled()) return@hookWithId chain.proceed()
                val activity = chain.thisObject as? Activity
                val intent = chain.args.getOrNull(0) as? Intent
                if (activity != null && intent != null && isOemExtraActivityClass(intent.component?.className)) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    if (chain.args.getOrNull(2) == null) {
                        val noAnimOptions = runCatching {
                            ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle()
                        }.getOrNull()
                        if (noAnimOptions != null) {
                            return@hookWithId chain.proceed(arrayOf(intent, chain.args[1], noAnimOptions))
                        }
                    }
                }
                chain.proceed()
            }
        }.onFailure {
            logger.warn("Activity.startActivityForResult transition hook unavailable: ${it.message}")
        }

        runCatching {
            val finish = findMethod(Activity::class.java, "finish")
            hookWithId(finish, "pi_oem_dlg_finish") { chain ->
                val result = chain.proceed()
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isEnabled()) {
                    val activity = chain.thisObject as? Activity
                    if (activity != null && isAnyOemExtraActivity(activity)) {
                        @Suppress("DEPRECATION")
                        try { activity.overridePendingTransition(0, 0) } catch (_: Throwable) {}
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("Activity.finish transition hook unavailable: ${it.message}")
        }
    }

    private fun installActivityExtraHooks(loader: ClassLoader) {
        runCatching {
            val cls = loader.loadClass(CLASS_ACTIVITY_EXTRA)
            hookWithId(findMethod(cls, "extraView", Intent::class.java), "pi_oem_dlg_extra_view") { chain ->
                val result = proceedWithPhoneLayoutIfEnabled(chain)
                val activity = chain.thisObject as? Activity
                if (activity != null && isEnabled()) {
                    runCatching { wrapAndCompactActivity(activity, dismissOnOutsideTap = true) }
                        .onFailure { logger.warn("extraView card wrap skipped: ${it.message}") }
                }
                result
            }

            val simpleStageMethods = listOf(
                "showScanApp" to "pi_oem_dlg_show_scan",
                "scanIsUnSafe" to "pi_oem_dlg_scan_unsafe",
                "showResultIfFinish" to "pi_oem_dlg_show_result",
                "startCustomInstallConfirm" to "pi_oem_dlg_custom_confirm",
                "loadCustomPermissionView" to "pi_oem_dlg_load_custom_perm",
                "loadNextView" to "pi_oem_dlg_load_next",
                "loadCleanView" to "pi_oem_dlg_load_clean",
                "onVerifySuccess" to "pi_oem_dlg_verify_success",
            )
            for ((name, id) in simpleStageMethods) {
                runCatching { findMethod(cls, name) }.getOrNull()?.let { method ->
                    hookWithId(method, id) { chain ->
                        val result = chain.proceed()
                        val activity = chain.thisObject as? Activity
                        if (activity != null && isEnabled()) {
                            runCatching { compactDynamicContent(activity) }
                                .onFailure { logger.warn("$name compaction skipped: ${it.message}") }
                        }
                        result
                    }
                }
            }

            runCatching { findMethod(cls, "refreshSafeInstallView", ViewGroup::class.java) }.getOrNull()?.let { m ->
                hookWithId(m, "pi_oem_dlg_refresh_safe") { chain ->
                    val result = chain.proceed()
                    val activity = chain.thisObject as? Activity
                    if (activity != null && isEnabled()) {
                        runCatching { compactDynamicContent(activity) }
                            .onFailure { logger.warn("refreshSafeInstallView compaction skipped: ${it.message}") }
                    }
                    result
                }
            }
        }.onFailure {
            logger.warn("PackageInstallerActivityExtra dialog hooks unavailable: ${it.message}")
        }
    }

    private fun installSimpleExtraHook(
        loader: ClassLoader,
        className: String,
        hookId: String,
        dismissOnOutsideTap: Boolean,
        stageCompactor: (Activity) -> Unit,
    ) {
        runCatching {
            val cls = loader.loadClass(className)
            hookWithId(findMethod(cls, "initView"), hookId) { chain ->
                val result = proceedWithPhoneLayoutIfEnabled(chain)
                val activity = chain.thisObject as? Activity
                if (activity != null && isEnabled()) {
                    runCatching {
                        wrapAndCompactActivity(activity, dismissOnOutsideTap = dismissOnOutsideTap)
                        stageCompactor(activity)
                    }.onFailure {
                        logger.warn("$className card wrap skipped: ${it.message}")
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("$className dialog hook unavailable: ${it.message}")
        }
    }

    private fun installSuccessExtraHooks(loader: ClassLoader) {
        installSimpleExtraHook(
            loader = loader,
            className = CLASS_INSTALL_SUCCESS_EXTRA,
            hookId = "pi_oem_dlg_success_init",
            dismissOnOutsideTap = true,
            stageCompactor = ::compactSuccessStage,
        )
        runCatching {
            val cls = loader.loadClass(CLASS_INSTALL_SUCCESS_EXTRA)
            hookWithId(findMethod(cls, "initRecommendAppsData"), "pi_oem_dlg_success_recommend") { chain ->
                val result = chain.proceed()
                val activity = chain.thisObject as? Activity
                if (activity != null && isEnabled()) {
                    runCatching { compactSuccessStage(activity) }
                        .onFailure { logger.warn("initRecommendAppsData compaction skipped: ${it.message}") }
                }
                result
            }
        }.onFailure {
            logger.warn("InstallSuccessExtra.initRecommendAppsData hook unavailable: ${it.message}")
        }
    }

    private fun installPackageUtilHook(loader: ClassLoader) {
        runCatching {
            val packageUtilClass = loader.loadClass(CLASS_PACKAGE_UTIL)
            val appSnippetClass = loader.loadClass($$"com.android.packageinstaller.PackageUtil$AppSnippet")
            val initSnippet = findMethod(
                packageUtilClass,
                "initSnippetForNewApp",
                Activity::class.java,
                appSnippetClass,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            hookWithId(initSnippet, "pi_oem_dlg_init_snippet") { chain ->
                val result = chain.proceed()
                val activity = chain.args.getOrNull(0) as? Activity
                if (activity != null && isEnabled() && isTargetExtraActivity(activity)) {
                    runCatching {
                        compactHeaderAndPanels(activity)
                        requestCardRelayout(activity)
                    }.onFailure {
                        logger.warn("initSnippetForNewApp compaction skipped: ${it.message}")
                    }
                }
                result
            }
        }.onFailure {
            logger.warn("PackageUtil.initSnippetForNewApp hook unavailable: ${it.message}")
        }
    }

    private fun proceedWithPhoneLayoutIfEnabled(chain: Chain): Any? {
        if (!isEnabled()) return chain.proceed()
        val prev = forcePhoneLayoutDepth.get() ?: 0
        forcePhoneLayoutDepth.set(prev + 1)
        return try {
            chain.proceed()
        } finally {
            forcePhoneLayoutDepth.set(prev)
        }
    }

    private fun isTargetExtraActivity(target: Any?): Boolean =
        isOemDialogCardActivityClass((target as? Activity)?.javaClass?.name)

    private fun isAnyOemExtraActivity(target: Any?): Boolean =
        isOemExtraActivityClass((target as? Activity)?.javaClass?.name)

    private fun prepareTranslucentWindowBeforeCreate(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.setTranslucent(true)
        }
        activity.window?.setWindowAnimations(0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0, Color.TRANSPARENT)
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0, Color.TRANSPARENT)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(0, 0)
        }
    }

    private fun enforceTransparentWindowChrome(activity: Activity, isCardActivity: Boolean) {
        val window = activity.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setWindowAnimations(0)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
            if (isCardActivity) {
                window.insetsController?.setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
            }
        }
    }

    private fun wrapAndCompactActivity(activity: Activity, dismissOnOutsideTap: Boolean) {
        val contentParent = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (contentParent.childCount == 0) return

        val firstChild = contentParent.getChildAt(0)
        if (firstChild?.tag == BACKDROP_TAG) {
            enforceTransparentWindowChrome(activity, isCardActivity = true)
            compactHeaderAndPanels(activity)
            compactDynamicContent(activity)
            requestCardRelayout(activity)
            return
        }

        val hostRoot = firstChild
        contentParent.removeView(hostRoot)
        neutralizeContentInsets(contentParent)

        val backdrop = FrameLayout(activity).apply {
            tag = BACKDROP_TAG
            setBackgroundColor(Color.argb(if (isNight(activity)) 0x70 else 0x52, 0, 0, 0))
            setOnApplyWindowInsetsListener { view, insets ->
                applyBackdropInsets(view, insets)
            }
            if (dismissOnOutsideTap) {
                setOnClickListener {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        activity.finish()
                    }
                }
            }
        }

        hideViewByEntryName(hostRoot, activity, "status_bar")
        val cardBody = normalizeHostRootForCard(activity, hostRoot)

        val card = BoundedDialogCardView(activity).apply {
            tag = CARD_TAG
            isClickable = true
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = dp(activity, 12).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = resolveCardRadiusPx(activity)
                setColor(resolveCardBackgroundColor(activity))
            }
            addView(
                cardBody,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        backdrop.addView(
            card,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        contentParent.addView(
            backdrop,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        backdrop.requestApplyInsets()
        enforceTransparentWindowChrome(activity, isCardActivity = true)

        compactHeaderAndPanels(activity)
        compactDynamicContent(activity)
        requestCardRelayout(activity)
    }

    private fun neutralizeContentInsets(contentParent: ViewGroup) {
        contentParent.setPadding(0, 0, 0, 0)
        contentParent.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(0, 0, 0, 0)
            insets
        }
    }

    private fun applyBackdropInsets(view: View, insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            return WindowInsets.CONSUMED
        }
        @Suppress("DEPRECATION")
        view.setPadding(
            insets.systemWindowInsetLeft,
            insets.systemWindowInsetTop,
            insets.systemWindowInsetRight,
            insets.systemWindowInsetBottom,
        )
        @Suppress("DEPRECATION")
        return insets.consumeSystemWindowInsets()
    }

    private fun normalizeHostRootForCard(activity: Activity, hostRoot: View): View {
        val pkg = activity.packageName
        val resources = activity.resources
        val fixedPanels = setOf(
            "top_panel",
            "app_snippet",
            "bottom_panel",
            "buttons_panel",
            "buttons_success_panel",
            "buttons_fail_panel",
            "custom_install_choice",
            "bottom_line",
            "delApkLayout",
            "line_layout",
        )
        val contentContainers = setOf("center_panel", "scrollView", "recommendapp_layout")

        if (hostRoot is LinearLayout && hostRoot.orientation == LinearLayout.VERTICAL) {
            val initialChildren = (0 until hostRoot.childCount).map { hostRoot.getChildAt(it) }
            for (child in initialChildren) {
                if (child is RelativeLayout && isHorizontalSplitRelativeLayout(child, resources)) {
                    var insertAt = hostRoot.indexOfChild(child).coerceAtLeast(0)
                    hostRoot.removeView(child)
                    for ((flattenedView, flattenedLp) in buildFlattenedHorizontalSplitChildren(activity, child, resources)) {
                        hostRoot.addView(flattenedView, insertAt++, flattenedLp)
                    }
                }
            }
            for (i in 0 until hostRoot.childCount) {
                val child = hostRoot.getChildAt(i)
                val lp = child.layoutParams as? LinearLayout.LayoutParams ?: continue
                val entryName = resolveEntryName(resources, child.id)
                val isMiddle = child.tag != HEADER_CONTAINER_TAG && (
                    entryName in contentContainers ||
                        (entryName !in fixedPanels && (lp.weight > 0f || lp.height == ViewGroup.LayoutParams.MATCH_PARENT))
                    )
                if (isMiddle) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    lp.weight = 1f
                    child.layoutParams = lp
                } else {
                    lp.weight = 0f
                    if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT || (lp.height > 0 && !isThinDivider(child))) {
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                    child.layoutParams = lp
                }
            }
            return hostRoot
        }

        if (hostRoot is RelativeLayout) {
            return liftRelativeLayoutBottomViews(activity, hostRoot, pkg, resources, contentContainers)
        }

        return hostRoot
    }

    private fun liftRelativeLayoutBottomViews(
        activity: Activity,
        hostRoot: RelativeLayout,
        pkg: String,
        resources: android.content.res.Resources,
        contentContainers: Set<String>,
    ): View {
        val directChildren = (0 until hostRoot.childCount).map { hostRoot.getChildAt(it) }
        val liftedSet = linkedSetOf<View>()
        val bottomAnchored = directChildren.filter { child ->
            val lp = child.layoutParams as? RelativeLayout.LayoutParams ?: return@filter false
            lp.rules[RelativeLayout.ALIGN_PARENT_BOTTOM] != 0
        }
        liftedSet += bottomAnchored

        val liftableAboveNames = setOf("bottom_line", "custom_install_choice", "delApkLayout", "line_layout")
        var addedMore: Boolean
        do {
            addedMore = false
            val liftedIds = liftedSet.map { it.id }.filter { it != View.NO_ID }.toSet()
            for (child in directChildren) {
                if (child in liftedSet) continue
                val lp = child.layoutParams as? RelativeLayout.LayoutParams ?: continue
                val aboveTarget = lp.rules[RelativeLayout.ABOVE]
                val alignTopTarget = lp.rules[RelativeLayout.ALIGN_TOP]
                if ((aboveTarget != 0 && aboveTarget in liftedIds) ||
                    (alignTopTarget != 0 && alignTopTarget in liftedIds)
                ) {
                    val name = resolveEntryName(resources, child.id)
                    if (name in liftableAboveNames || isThinDivider(child)) {
                        liftedSet += child
                        addedMore = true
                    }
                }
            }
        } while (addedMore)

        if (liftedSet.isEmpty()) {
            for (child in directChildren) {
                val lp = child.layoutParams as? ViewGroup.MarginLayoutParams ?: continue
                if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    child.layoutParams = lp
                }
            }
            return hostRoot
        }

        val liftedList = sortLiftedViewsTopToBottom(liftedSet.toList(), resources)
        val liftedIds = liftedList.map { it.id }.filter { it != View.NO_ID }.toSet()

        val savedLayoutParams = liftedList.associateWith { child ->
            val oldLp = child.layoutParams as? ViewGroup.MarginLayoutParams
            val targetHeight = when {
                oldLp == null -> ViewGroup.LayoutParams.WRAP_CONTENT
                isThinDivider(child) -> oldLp.height
                oldLp.height == ViewGroup.LayoutParams.MATCH_PARENT -> ViewGroup.LayoutParams.WRAP_CONTENT
                else -> oldLp.height
            }
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, targetHeight, 0f).apply {
                if (oldLp != null) {
                    leftMargin = oldLp.leftMargin
                    rightMargin = oldLp.rightMargin
                    marginStart = oldLp.marginStart
                    marginEnd = oldLp.marginEnd
                    topMargin = oldLp.topMargin
                    bottomMargin = oldLp.bottomMargin
                }
            }
        }

        for (child in liftedList) {
            hostRoot.removeView(child)
        }

        for (i in 0 until hostRoot.childCount) {
            val remaining = hostRoot.getChildAt(i)
            val lp = remaining.layoutParams as? RelativeLayout.LayoutParams ?: continue
            val aboveId = lp.rules[RelativeLayout.ABOVE]
            if (aboveId != 0 && aboveId in liftedIds) {
                lp.removeRule(RelativeLayout.ABOVE)
            }
            val alignTopId = lp.rules[RelativeLayout.ALIGN_TOP]
            if (alignTopId != 0 && alignTopId in liftedIds) {
                lp.removeRule(RelativeLayout.ALIGN_TOP)
            }
            val name = resolveEntryName(resources, remaining.id)
            if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT && (name in contentContainers || remaining is ViewGroup)) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            remaining.layoutParams = lp
        }

        val remainingChildren = (0 until hostRoot.childCount).map { hostRoot.getChildAt(it) }
        val hasNestedSplit = remainingChildren.any {
            it is RelativeLayout && isHorizontalSplitRelativeLayout(it, resources)
        }
        if (isHorizontalSplitRelativeLayout(hostRoot, resources) || hasNestedSplit) {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                if (isHorizontalSplitRelativeLayout(hostRoot, resources)) {
                    for ((flattenedView, flattenedLp) in buildFlattenedHorizontalSplitChildren(activity, hostRoot, resources)) {
                        addView(flattenedView, flattenedLp)
                    }
                } else {
                    for (remaining in remainingChildren) {
                        hostRoot.removeView(remaining)
                        if (remaining is RelativeLayout && isHorizontalSplitRelativeLayout(remaining, resources)) {
                            for ((flattenedView, flattenedLp) in buildFlattenedHorizontalSplitChildren(activity, remaining, resources)) {
                                addView(flattenedView, flattenedLp)
                            }
                        } else if (isThinDivider(remaining)) {
                            addView(
                                remaining,
                                LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    remaining.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                                    0f,
                                ),
                            )
                        } else {
                            addView(
                                remaining,
                                LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    0f,
                                ),
                            )
                        }
                    }
                }
                for (child in liftedList) {
                    addView(child, savedLayoutParams.getValue(child))
                }
            }
        }

        hostRoot.minimumHeight = 0
        val outerLinear = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                hostRoot,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f,
                ),
            )
            for (child in liftedList) {
                addView(child, savedLayoutParams.getValue(child))
            }
        }
        return outerLinear
    }

    private fun isHorizontalSplitRelativeLayout(
        layout: RelativeLayout,
        resources: android.content.res.Resources,
    ): Boolean {
        val directChildren = (0 until layout.childCount).map { layout.getChildAt(it) }
        val headerNames = setOf("top_panel", "app_snippet")
        val headerIds = directChildren
            .filter { resolveEntryName(resources, it.id) in headerNames }
            .map { it.id }
            .filter { it != View.NO_ID }
            .toSet()
        val verticalLineIds = directChildren
            .filter { resolveEntryName(resources, it.id) == "vertical_line" }
            .map { it.id }
            .filter { it != View.NO_ID }
            .toSet()
        val splitAnchorIds = headerIds + verticalLineIds
        return verticalLineIds.isNotEmpty() || directChildren.any { child ->
            val lp = child.layoutParams as? RelativeLayout.LayoutParams ?: return@any false
            val rightOf = lp.rules[RelativeLayout.RIGHT_OF]
            val endOf = lp.rules[RelativeLayout.END_OF]
            (rightOf != 0 && rightOf in splitAnchorIds) || (endOf != 0 && endOf in splitAnchorIds)
        }
    }

    private fun buildFlattenedHorizontalSplitChildren(
        activity: Activity,
        splitRoot: RelativeLayout,
        resources: android.content.res.Resources,
    ): List<Pair<View, LinearLayout.LayoutParams>> {
        val children = (0 until splitRoot.childCount).map { splitRoot.getChildAt(it) }
        var headerView: View? = null
        var overlayView: View? = null
        val middleViews = ArrayList<View>()

        for (child in children) {
            splitRoot.removeView(child)
            when (resolveEntryName(resources, child.id)) {
                "vertical_line" -> child.visibility = View.GONE
                "top_panel", "app_snippet" -> if (headerView == null) headerView = child else middleViews += child
                "safeInstallSettingContainer" -> if (overlayView == null) overlayView = child else middleViews += child
                else -> middleViews += child
            }
        }

        val result = ArrayList<Pair<View, LinearLayout.LayoutParams>>()

        if (headerView != null) {
            headerView.minimumHeight = 0
            val rowView = if (overlayView != null) {
                FrameLayout(activity).apply {
                    tag = HEADER_CONTAINER_TAG
                    addView(
                        headerView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ),
                    )
                    addView(
                        overlayView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP or Gravity.END,
                        ).apply {
                            topMargin = dp(activity, 16)
                        },
                    )
                }
            } else {
                headerView
            }
            result += rowView to LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                0f,
            )
        } else if (overlayView != null) {
            middleViews.add(0, overlayView)
        }

        for (mid in middleViews) {
            mid.minimumHeight = 0
            if (mid is ViewGroup) {
                for (i in 0 until mid.childCount) {
                    val nested = mid.getChildAt(i)
                    val nestedLp = nested.layoutParams ?: continue
                    var changed = false
                    if (nestedLp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                        nestedLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        changed = true
                    }
                    if (nested is ViewGroup && nestedLp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                        nestedLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                        changed = true
                    }
                    if (mid is LinearLayout &&
                        mid.orientation == LinearLayout.VERTICAL &&
                        nestedLp is LinearLayout.LayoutParams
                    ) {
                        val targetWeight = if (resolveEntryName(resources, nested.id) == "center_panel") 1f else 0f
                        if (nestedLp.weight != targetWeight) {
                            nestedLp.weight = targetWeight
                            changed = true
                        }
                    }
                    if (changed) {
                        nested.layoutParams = nestedLp
                    }
                }
            }
            result += mid to LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f,
            )
        }

        return result
    }

    private fun sortLiftedViewsTopToBottom(
        views: List<View>,
        resources: android.content.res.Resources,
    ): List<View> {
        val byId = views.filter { it.id != View.NO_ID }.associateBy { it.id }
        val remaining = views.toMutableList()
        val sorted = ArrayList<View>(views.size)
        val visited = HashSet<View>()

        fun visit(view: View) {
            if (!visited.add(view)) return
            val lp = view.layoutParams as? RelativeLayout.LayoutParams
            val belowId = lp?.rules?.get(RelativeLayout.BELOW) ?: 0
            if (belowId != 0) {
                byId[belowId]?.let(::visit)
            }
            for (other in remaining) {
                val otherLp = other.layoutParams as? RelativeLayout.LayoutParams ?: continue
                if (view.id != View.NO_ID &&
                    (otherLp.rules[RelativeLayout.ABOVE] == view.id ||
                        otherLp.rules[RelativeLayout.ALIGN_TOP] == view.id)
                ) {
                    visit(other)
                }
            }
            sorted += view
        }

        fun rank(view: View): Int {
            return when (resolveEntryName(resources, view.id)) {
                "line_layout", "delApkLayout" -> 0
                "custom_install_choice" -> 1
                "bottom_line" -> 2
                else -> if (isThinDivider(view)) 2 else 3
            }
        }

        remaining.sortBy(::rank)
        for (view in remaining) {
            visit(view)
        }
        return sorted
    }

    private fun compactHeaderAndPanels(activity: Activity) {
        val minPadTop = dp(activity, 20)
        val maxPadTop = dp(activity, 24)
        val maxPadBottom = dp(activity, 12)
        val maxChildTop = dp(activity, 16)
        val clampChildTop = dp(activity, 12)
        val maxIconTop = dp(activity, 8)
        val maxIconSize = dp(activity, 64)
        val targetIconSize = dp(activity, 56)

        for (entryName in listOf("top_panel", "app_snippet")) {
            val container = findViewByEntryName(activity, entryName) as? ViewGroup ?: continue
            container.minimumHeight = 0
            val lp = container.layoutParams
            if (lp != null) {
                var changed = false
                if (lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    changed = true
                }
                if (lp.width > 0) {
                    lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    changed = true
                }
                if (changed) {
                    container.layoutParams = lp
                }
            }
            val newPadTop = container.paddingTop.coerceIn(minPadTop, maxPadTop)
            val newPadBottom = clampCompactSpacingPx(container.paddingBottom, maxPadBottom)
            if (newPadTop != container.paddingTop || newPadBottom != container.paddingBottom) {
                container.setPadding(container.paddingLeft, newPadTop, container.paddingRight, newPadBottom)
            }
            clampDescendantTopMargins(container, maxDepth = 3, thresholdPx = maxChildTop, targetPx = clampChildTop)

            val appIcon = findViewByEntryName(container, activity.packageName, "app_icon")
            if (appIcon != null) {
                clampTopMargin(appIcon, maxIconTop, maxIconTop)
                clampSquareSize(appIcon, maxIconSize, targetIconSize)
            }
        }

        findViewByEntryName(activity, "safeInstallSettingContainer")?.let { container ->
            val lp = container.layoutParams as? ViewGroup.MarginLayoutParams
            val targetTop = dp(activity, 16)
            if (lp != null && lp.topMargin != targetTop) {
                lp.topMargin = targetTop
                container.layoutParams = lp
            }
        }

        val detailsTagView = activity.window?.decorView?.findViewWithTag<View>(APP_DETAILS_VIEW_TAG)
        if (detailsTagView != null) {
            val lp = detailsTagView.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                val sideMargin = dp(activity, 24)
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.marginStart = sideMargin
                lp.marginEnd = sideMargin
                detailsTagView.layoutParams = lp
            }
        }
    }

    private fun compactDynamicContent(activity: Activity) {
        val maxCenterPad = dp(activity, 12)
        val maxCenterChildTop = dp(activity, 20)
        val clampCenterChildTop = dp(activity, 12)
        val maxStatusSize = dp(activity, 64)
        val targetStatusSize = dp(activity, 56)

        val centerPanel = findViewByEntryName(activity, "center_panel") as? ViewGroup
        if (centerPanel != null) {
            centerPanel.minimumHeight = 0
            val hasVisibleChild = (0 until centerPanel.childCount).any {
                centerPanel.getChildAt(it).visibility != View.GONE
            }
            val newPadTop = clampCompactSpacingPx(centerPanel.paddingTop, maxCenterPad)
            val newPadBottom = if (hasVisibleChild) {
                centerPanel.paddingBottom.coerceIn(dp(activity, 16), dp(activity, 20))
            } else {
                0
            }
            if (newPadTop != centerPanel.paddingTop || newPadBottom != centerPanel.paddingBottom) {
                centerPanel.setPadding(
                    centerPanel.paddingLeft,
                    newPadTop,
                    centerPanel.paddingRight,
                    newPadBottom,
                )
            }
            for (i in 0 until centerPanel.childCount) {
                val child = centerPanel.getChildAt(i)
                val lp = child.layoutParams
                if (lp != null && lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    child.layoutParams = lp
                }
            }
            clampDescendantTopMargins(
                root = centerPanel,
                maxDepth = 3,
                thresholdPx = maxCenterChildTop,
                targetPx = clampCenterChildTop,
                clampPaddingTopToo = true,
            )
            findViewByEntryName(centerPanel, activity.packageName, "manage_app_permission_layout")?.let {
                clampTopMargin(it, dp(activity, 8), dp(activity, 8))
            }
            findViewByEntryName(centerPanel, activity.packageName, "scan_status")?.let {
                clampSquareSize(it, maxStatusSize, targetStatusSize)
            }
            (findViewByEntryName(centerPanel, activity.packageName, "pLv") as? ListView)?.let { listView ->
                sizePermissionListToContent(listView)
            }
        }

        val choicePanel = findViewByEntryName(activity, "custom_install_choice") as? ViewGroup
        if (choicePanel != null) {
            val lp = choicePanel.layoutParams
            if (lp != null) {
                var changed = false
                if (lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    changed = true
                }
                if (lp.width > 0) {
                    lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    changed = true
                }
                if (changed) {
                    choicePanel.layoutParams = lp
                }
            }
            val padH = dp(activity, 24)
            val padLeft = maxOf(choicePanel.paddingLeft, padH)
            val padRight = maxOf(choicePanel.paddingRight, padH)
            val padTop = clampCompactSpacingPx(choicePanel.paddingTop, maxCenterPad)
            val padBottom = if (choicePanel.visibility == View.VISIBLE) {
                choicePanel.paddingBottom.coerceIn(dp(activity, 16), dp(activity, 20))
            } else {
                clampCompactSpacingPx(choicePanel.paddingBottom, maxCenterPad)
            }
            if (padLeft != choicePanel.paddingLeft ||
                padTop != choicePanel.paddingTop ||
                padRight != choicePanel.paddingRight ||
                padBottom != choicePanel.paddingBottom
            ) {
                choicePanel.setPadding(padLeft, padTop, padRight, padBottom)
            }
            for (i in 0 until choicePanel.childCount) {
                val child = choicePanel.getChildAt(i)
                val childLp = child.layoutParams
                if (childLp != null) {
                    var childChanged = false
                    if (childLp.height == ViewGroup.LayoutParams.MATCH_PARENT || childLp.height > 0) {
                        childLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        childChanged = true
                    }
                    if (childLp.width > 0) {
                        childLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                        childChanged = true
                    }
                    if (childChanged) {
                        child.layoutParams = childLp
                    }
                }
                clampTopMargin(child, dp(activity, 16), dp(activity, 12))
            }
        }

        requestCardRelayout(activity)
    }

    private fun sizePermissionListToContent(listView: ListView) {
        val adapter = listView.adapter ?: return
        val count = adapter.count
        if (count !in 1..6) return

        val dm = listView.resources.displayMetrics
        val bounds = computeOemDialogBounds(
            availableWidthPx = dm.widthPixels,
            availableHeightPx = dm.heightPixels,
            density = dm.density,
        )
        val availableWidth = listView.width.takeIf { it > 0 } ?: bounds.cardWidthPx
        val contentWidth = (availableWidth - listView.paddingLeft - listView.paddingRight)
            .coerceAtLeast(dp(listView.context, 200))
        val widthSpec = View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.AT_MOST)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)

        var totalHeight = listView.paddingTop + listView.paddingBottom
        for (i in 0 until count) {
            val itemView = adapter.getView(i, null, listView)
            itemView.measure(widthSpec, heightSpec)
            totalHeight += itemView.measuredHeight
        }
        if (count > 1) {
            totalHeight += listView.dividerHeight.coerceAtLeast(0) * (count - 1)
        }

        val lp = listView.layoutParams ?: return
        var changed = false
        if (lp.height != totalHeight) {
            lp.height = totalHeight
            changed = true
        }
        if (lp is LinearLayout.LayoutParams && lp.weight != 1f) {
            lp.weight = 1f
            changed = true
        }
        if (changed) {
            listView.layoutParams = lp
        }
        listView.isVerticalScrollBarEnabled = true
    }

    private fun compactProgressStage(activity: Activity) {
        val progressBar = findViewByEntryName(activity, "progress_bar") ?: return
        val maxTop = dp(activity, 24)
        val clampTop = dp(activity, 20)
        val maxBottom = dp(activity, 24)
        val clampBottom = dp(activity, 16)
        clampTopMargin(progressBar, maxTop, clampTop)
        clampBottomMargin(progressBar, maxBottom, clampBottom)
        (progressBar.parent as? View)?.let { parent ->
            clampTopMargin(parent, maxTop, clampTop)
            clampBottomMargin(parent, maxBottom, clampBottom)
            clampPaddingTopBottom(parent, clampTop, clampBottom)
        }
        findViewByEntryName(activity, "center_text")?.let { centerText ->
            val minPadBottom = dp(activity, 20)
            if (centerText.paddingBottom < minPadBottom) {
                centerText.setPadding(
                    centerText.paddingLeft,
                    centerText.paddingTop,
                    centerText.paddingRight,
                    minPadBottom,
                )
            }
        }
        requestCardRelayout(activity)
    }

    private fun compactSuccessStage(activity: Activity) {
        val maxTop = dp(activity, 20)
        val clampTop = dp(activity, 12)
        for (entryName in listOf("delApkLayout", "recommendapp_layout")) {
            findViewByEntryName(activity, entryName)?.let {
                clampTopMargin(it, maxTop, clampTop)
            }
        }
        val delApkLayout = findViewByEntryName(activity, "delApkLayout")
        val recommendLayout = findViewByEntryName(activity, "recommendapp_layout")
        if (delApkLayout != null && recommendLayout?.visibility != View.VISIBLE) {
            val lp = delApkLayout.layoutParams as? ViewGroup.MarginLayoutParams
            val minBottomMargin = dp(activity, 12)
            if (lp != null && lp.bottomMargin < minBottomMargin) {
                lp.bottomMargin = minBottomMargin
                delApkLayout.layoutParams = lp
            }
        }
        requestCardRelayout(activity)
    }

    private fun compactFailedStage(activity: Activity) {
        val maxTop = dp(activity, 20)
        val clampTop = dp(activity, 12)
        for (entryName in listOf(
            "center_fail_text",
            "center_fail_explanation",
            "fail_text_clean_space_tip_container",
        )) {
            findViewByEntryName(activity, entryName)?.let {
                clampTopMargin(it, maxTop, clampTop)
            }
        }
        findViewByEntryName(activity, "center_fail_text")?.let { failText ->
            val minPadBottom = dp(activity, 16)
            if (failText.paddingBottom < minPadBottom) {
                failText.setPadding(
                    failText.paddingLeft,
                    failText.paddingTop,
                    failText.paddingRight,
                    minPadBottom,
                )
            }
        }
        requestCardRelayout(activity)
    }

    private fun clampDescendantTopMargins(
        root: ViewGroup,
        maxDepth: Int,
        thresholdPx: Int,
        targetPx: Int,
        clampPaddingTopToo: Boolean = false,
    ) {
        if (maxDepth <= 0) return
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            clampTopMargin(child, thresholdPx, targetPx)
            if (clampPaddingTopToo && child.paddingTop > thresholdPx) {
                child.setPadding(child.paddingLeft, targetPx, child.paddingRight, child.paddingBottom)
            }
            if (child is ViewGroup) {
                clampDescendantTopMargins(
                    root = child,
                    maxDepth = maxDepth - 1,
                    thresholdPx = thresholdPx,
                    targetPx = targetPx,
                    clampPaddingTopToo = clampPaddingTopToo,
                )
            }
        }
    }

    private fun clampPaddingTopBottom(view: View, maxTopPx: Int, maxBottomPx: Int) {
        val newTop = clampCompactSpacingPx(view.paddingTop, maxTopPx)
        val newBottom = clampCompactSpacingPx(view.paddingBottom, maxBottomPx)
        if (newTop != view.paddingTop || newBottom != view.paddingBottom) {
            view.setPadding(view.paddingLeft, newTop, view.paddingRight, newBottom)
        }
    }

    private fun clampTopMargin(view: View, thresholdPx: Int, targetPx: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.topMargin > thresholdPx) {
            lp.topMargin = targetPx
            view.layoutParams = lp
        }
    }

    private fun clampBottomMargin(view: View, thresholdPx: Int, targetPx: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.bottomMargin > thresholdPx) {
            lp.bottomMargin = targetPx
            view.layoutParams = lp
        }
    }

    private fun clampSquareSize(view: View, maxSizePx: Int, targetSizePx: Int) {
        val lp = view.layoutParams ?: return
        var changed = false
        if (lp.width > maxSizePx) {
            lp.width = targetSizePx
            changed = true
        }
        if (lp.height > maxSizePx) {
            lp.height = targetSizePx
            changed = true
        }
        if (changed) {
            view.layoutParams = lp
        }
    }

    private fun requestCardRelayout(activity: Activity) {
        activity.window?.decorView?.findViewWithTag<View>(CARD_TAG)?.requestLayout()
    }

    private fun hideViewByEntryName(root: View, activity: Activity, entryName: String) {
        val id = activity.resources.getIdentifier(entryName, "id", activity.packageName)
        if (id != 0) {
            root.findViewById<View>(id)?.visibility = View.GONE
        }
    }

    private fun findViewByEntryName(activity: Activity, entryName: String): View? {
        val id = activity.resources.getIdentifier(entryName, "id", activity.packageName)
        return if (id != 0) activity.findViewById(id) else null
    }

    private fun findViewByEntryName(root: View, pkg: String, entryName: String): View? {
        val id = root.resources.getIdentifier(entryName, "id", pkg)
        return if (id != 0) root.findViewById(id) else null
    }

    private fun resolveEntryName(resources: android.content.res.Resources, id: Int): String? {
        if (id == View.NO_ID) return null
        return runCatching { resources.getResourceEntryName(id) }.getOrNull()
    }

    private fun isThinDivider(view: View): Boolean {
        if (view.javaClass !== View::class.java) return false
        val lp = view.layoutParams ?: return false
        val maxDividerPx = dp(view.context, 2).coerceAtLeast(4)
        return lp.height in 1..maxDividerPx
    }

    private fun resolveCardRadiusPx(context: Context): Float {
        val res = context.resources
        val id = res.getIdentifier("dialog_radius_zui", "dimen", context.packageName)
        if (id != 0) {
            val px = runCatching { res.getDimensionPixelSize(id).toFloat() }.getOrNull()
            if (px != null && px > 0f) return px
        }
        return dp(context, 24).toFloat()
    }

    private fun resolveCardBackgroundColor(context: Context): Int {
        val res = context.resources
        val pkg = context.packageName
        for (name in listOf("dialog_background_zui", "background_zui")) {
            val id = res.getIdentifier(name, "color", pkg)
            if (id != 0) {
                val color = runCatching { res.getColor(id, context.theme) }.getOrNull()
                if (color != null) return color
            }
        }
        return if (isNight(context)) 0xFF2E2E31.toInt() else 0xFFFAFAFA.toInt()
    }

    private fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()

    private class BoundedDialogCardView(context: Context) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val availW = MeasureSpec.getSize(widthMeasureSpec)
            val availH = MeasureSpec.getSize(heightMeasureSpec)
            if (availW <= 0 || availH <= 0) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                return
            }
            val bounds = computeOemDialogBounds(
                availableWidthPx = availW,
                availableHeightPx = availH,
                density = resources.displayMetrics.density,
            )
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(bounds.cardWidthPx, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(bounds.maxCardHeightPx, MeasureSpec.AT_MOST),
            )
            setMeasuredDimension(
                measuredWidth.coerceAtMost(bounds.cardWidthPx),
                measuredHeight.coerceAtMost(bounds.maxCardHeightPx),
            )
        }
    }

    private companion object {
        const val CLASS_UI_UTILS = "com.android.packageinstaller.extra.UIUtils"
        const val CLASS_PACKAGE_UTIL = "com.android.packageinstaller.PackageUtil"
        const val CLASS_ACTIVITY_EXTRA = "com.android.packageinstaller.PackageInstallerActivityExtra"
        const val CLASS_INSTALL_INSTALLING_EXTRA = "com.android.packageinstaller.InstallInstallingExtra"
        const val CLASS_INSTALL_SUCCESS_EXTRA = "com.android.packageinstaller.InstallSuccessExtra"
        const val CLASS_INSTALL_FAILED_EXTRA = "com.android.packageinstaller.InstallFailedExtra"

        const val BACKDROP_TAG = "ztool_pi_oem_dialog_backdrop"
        const val CARD_TAG = "ztool_pi_oem_dialog_card"
        const val HEADER_CONTAINER_TAG = "ztool_pi_oem_dialog_header"
        const val APP_DETAILS_VIEW_TAG = "ztool_package_installer_app_details"
    }
}
