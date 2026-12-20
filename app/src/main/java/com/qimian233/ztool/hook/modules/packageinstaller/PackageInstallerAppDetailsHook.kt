package com.qimian233.ztool.hook.modules.packageinstaller

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.ModuleResources
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.io.FileInputStream
import java.lang.reflect.Field
import java.lang.reflect.Method

/** Shows version, SDK, and size changes on pre-install confirmation screens. */
@SuppressLint("PrivateApi", "DiscouragedApi")
class PackageInstallerAppDetailsHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.PACKAGE_INSTALLER_SHOW_APP_DETAILS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.PACKAGE_INSTALLER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val loader = param.defaultClassLoader
        runCatching { installV2Hooks(loader) }
            .onFailure { logger.warn("PackageInstaller v2 details hooks skipped: ${it.message}") }
        runCatching { installV1Hooks(loader) }
            .onFailure { logger.warn("PackageInstaller v1 details hooks skipped: ${it.message}") }
        runCatching { installOemHooks(loader) }
            .onFailure { logger.warn("PackageInstaller OEM details hooks skipped: ${it.message}") }
        if (currentInitHookCount == 0) {
            logger.error("No supported PackageInstaller app details target found")
        }
    }

    private fun installV2Hooks(loader: ClassLoader) {
        val fragmentClass = loader.loadClass(CLASS_V2_INSTALLATION_FRAGMENT)
        val userActionClass = loader.loadClass(CLASS_V2_USER_ACTION_REQUIRED)
        val installLaunchClass = loader.loadClass(CLASS_V2_INSTALL_LAUNCH)
        val viewModelClass = loader.loadClass(CLASS_V2_INSTALL_VIEW_MODEL)
        val repoClass = loader.loadClass(CLASS_V2_INSTALL_REPOSITORY)

        val updateUi = findMethod(fragmentClass, "updateUI")
        val updateConfirmUi =
            findMethod(fragmentClass, "updateInstallConfirmationUI", Dialog::class.java, userActionClass)

        val mDialogField = findField(fragmentClass, "mDialog")
        val mAppSnippetField = runCatching { findField(fragmentClass, "mAppSnippet") }.getOrNull()
        val mAppLabelField = runCatching { findField(fragmentClass, "mAppLabelTextView") }.getOrNull()
        val mCustomMsgField = runCatching { findField(fragmentClass, "mCustomMessageTextView") }.getOrNull()
        val mCustomViewPanelField = runCatching { findField(fragmentClass, "mCustomViewPanel") }.getOrNull()

        val vmField = runCatching { findField(installLaunchClass, "installViewModel") }.getOrNull()
        val repoFallbackField = runCatching { findField(installLaunchClass, "installRepository") }.getOrNull()
        val getRepoMethod = runCatching { findMethod(viewModelClass, "getRepository") }.getOrNull()

        val newPkgInfoField = findField(repoClass, "newPackageInfo")
        val sessionIdField = findField(repoClass, "sessionId")
        val stagedSessionIdField = findField(repoClass, "stagedSessionId")
        val intentField = findField(repoClass, "intent")
        val packageInstallerField = findField(repoClass, "packageInstaller")

        val getActivityMethod = findMethod(fragmentClass, "getActivity")

        hookWithId(updateUi, "pi_details_v2_update_ui") { chain ->
            val fragment = chain.thisObject
            if (fragment != null) {
                hideV2DetailsView(
                    mDialogField.get(fragment) as? Dialog,
                    mCustomViewPanelField?.get(fragment) as? View,
                    mAppSnippetField?.get(fragment) as? View,
                )
            }
            chain.proceed()
        }

        hookWithId(updateConfirmUi, "pi_details_v2_confirm_ui") { chain ->
            val result = chain.proceed()
            if (!isEnabled()) return@hookWithId result
            val fragment = chain.thisObject ?: return@hookWithId result
            val activity = runCatching { getActivityMethod.invoke(fragment) as? Activity }
                .getOrNull() ?: return@hookWithId result

            val repo = resolveV2Repository(activity, vmField, getRepoMethod, repoFallbackField)
                ?: return@hookWithId result
            val newPkgInfo = runCatching { newPkgInfoField.get(repo) as? PackageInfo }.getOrNull()
                ?: return@hookWithId result
            val sessionId = runCatching { sessionIdField.getInt(repo) }.getOrDefault(-1)
            val stagedSessionId = runCatching { stagedSessionIdField.getInt(repo) }.getOrDefault(-1)
            val repoIntent = runCatching { intentField.get(repo) as? Intent }.getOrNull()
            val installer = runCatching { packageInstallerField.get(repo) as? PackageInstaller }.getOrNull()

            val activeSessionId = when {
                sessionId > 0 -> sessionId
                stagedSessionId > 0 -> stagedSessionId
                else -> -1
            }
            val baseFile = when {
                activeSessionId > 0 -> resolveSessionBaseApk(installer, activeSessionId)
                repoIntent?.data?.scheme == "file" -> repoIntent.data?.path?.let(::File)
                else -> null
            }

            val lines = buildDetailsLines(
                context = activity,
                incomingPkg = newPkgInfo,
                baseFile = baseFile,
                isSessionScopedDir = activeSessionId > 0,
            )

            val customMsg = mCustomMsgField?.get(fragment) as? TextView
            val appLabel = mAppLabelField?.get(fragment) as? TextView
            val customPanel = mCustomViewPanelField?.get(fragment) as? View
            val appSnippet = mAppSnippetField?.get(fragment) as? View
            val dialog = chain.args.getOrNull(0) as? Dialog

            if (lines.isEmpty()) {
                hideV2DetailsView(dialog, customPanel, appSnippet)
                return@hookWithId result
            }

            val textColor = customMsg?.currentTextColor
                ?: appLabel?.currentTextColor
                ?: defaultDialogTextColor(activity)
            val card = findOrCreateCard(
                searchRoots = listOfNotNull(
                    customMsg?.parent as? ViewGroup,
                    customPanel as? ViewGroup,
                    appSnippet?.parent as? ViewGroup,
                    dialog?.window?.decorView,
                ),
                context = activity,
                lines = lines,
                textColor = textColor,
                centered = false,
            )

            if (card.parent == null) {
                attachToV2Container(card, customMsg, customPanel, appSnippet)
            }
            card.visibility = View.VISIBLE
            result
        }
    }

    private fun resolveV2Repository(
        activity: Activity,
        vmField: Field?,
        getRepoMethod: Method?,
        repoFallbackField: Field?,
    ): Any? {
        val vm = runCatching { vmField?.get(activity) }.getOrNull()
        val fromVm = if (vm != null && getRepoMethod != null) {
            runCatching { getRepoMethod.invoke(vm) }.getOrNull()
        } else {
            null
        }
        return fromVm ?: runCatching { repoFallbackField?.get(activity) }.getOrNull()
    }

    private fun hideV2DetailsView(dialog: Dialog?, customPanel: View?, appSnippet: View?) {
        val roots = listOfNotNull(
            customPanel,
            appSnippet?.parent as? View,
            dialog?.window?.decorView,
        )
        for (root in roots) {
            root.findViewWithTag<View>(VIEW_TAG)?.visibility = View.GONE
        }
    }

    private fun attachToV2Container(
        card: TextView,
        customMsg: TextView?,
        customPanel: View?,
        appSnippet: View?,
    ) {
        val marginV = dp(customMsg?.context ?: customPanel?.context ?: return, 8)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = marginV
            bottomMargin = marginV
        }
        val msgParent = customMsg?.parent as? ViewGroup
        if (msgParent is LinearLayout && msgParent.orientation == LinearLayout.VERTICAL) {
            val idx = msgParent.indexOfChild(customMsg).coerceAtLeast(0)
            msgParent.addView(card, idx, lp)
            return
        }
        if (customPanel is LinearLayout && customPanel.orientation == LinearLayout.VERTICAL) {
            customPanel.addView(card, 0, lp)
            return
        }
        val snippetParent = appSnippet?.parent as? ViewGroup
        if (snippetParent is LinearLayout && snippetParent.orientation == LinearLayout.VERTICAL) {
            val idx = (snippetParent.indexOfChild(appSnippet) + 1)
                .coerceIn(0, snippetParent.childCount)
            snippetParent.addView(card, idx, lp)
        }
    }

    private fun installV1Hooks(loader: ClassLoader) {
        val activityClass = loader.loadClass(CLASS_V1_ACTIVITY)
        val startInstallConfirm = findMethod(activityClass, "startInstallConfirm")
        val mDialogField = findField(activityClass, "mDialog")
        val mPkgInfoField = findField(activityClass, "mPkgInfo")
        val mPackageUriField = findField(activityClass, "mPackageURI")
        val mSessionIdField = findField(activityClass, "mSessionId")

        val idClass = loader.loadClass($$"com.android.packageinstaller.R$id")
        val questionId = findField(idClass, "install_confirm_question").getInt(null)
        val questionUpdateId = findField(idClass, "install_confirm_question_update").getInt(null)

        hookWithId(startInstallConfirm, "pi_details_v1_confirm") { chain ->
            val result = chain.proceed()
            val activity = chain.thisObject as? Activity ?: return@hookWithId result
            val dialog = runCatching { mDialogField.get(activity) as? AlertDialog }.getOrNull()
                ?: return@hookWithId result

            if (!isEnabled()) {
                dialog.window?.decorView?.findViewWithTag<View>(VIEW_TAG)?.visibility = View.GONE
                return@hookWithId result
            }

            val pkgInfo = runCatching { mPkgInfoField.get(activity) as? PackageInfo }.getOrNull()
                ?: return@hookWithId result
            val pkgUri = runCatching { mPackageUriField.get(activity) as? Uri }.getOrNull()
            val sessionId = runCatching { mSessionIdField.getInt(activity) }.getOrDefault(-1)
            val stagedSessionId = activity.intent?.getIntExtra("EXTRA_STAGED_SESSION_ID", 0) ?: 0
            val isSessionScoped = sessionId != -1 || stagedSessionId > 0
            val baseFile = if (pkgUri?.scheme == "file") pkgUri.path?.let(::File) else null

            val lines = buildDetailsLines(
                context = activity,
                incomingPkg = pkgInfo,
                baseFile = baseFile,
                isSessionScopedDir = isSessionScoped,
            )
            if (lines.isEmpty()) {
                dialog.window?.decorView?.findViewWithTag<View>(VIEW_TAG)?.visibility = View.GONE
                return@hookWithId result
            }

            val qUpdate = dialog.findViewById<TextView>(questionUpdateId)
            val qInstall = dialog.findViewById<TextView>(questionId)
            val anchor = when {
                qUpdate != null && qUpdate.visibility == View.VISIBLE -> qUpdate
                qInstall != null && qInstall.visibility == View.VISIBLE -> qInstall
                else -> qUpdate ?: qInstall
            } ?: return@hookWithId result

            val container = findVerticalLinearParent(anchor) ?: return@hookWithId result
            val card = findOrCreateCard(
                searchRoots = listOf(container),
                context = activity,
                lines = lines,
                textColor = anchor.currentTextColor,
                centered = false,
            )
            if (card.parent == null) {
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = dp(activity, 4)
                    bottomMargin = dp(activity, 10)
                }
                val idx = container.indexOfChild(anchor).coerceAtLeast(0)
                container.addView(card, idx, lp)
            }
            card.visibility = View.VISIBLE
            result
        }
    }

    private fun installOemHooks(loader: ClassLoader) {
        val packageUtilClass = loader.loadClass(CLASS_V1_PACKAGE_UTIL)
        val appSnippetClass = loader.loadClass($$"com.android.packageinstaller.PackageUtil$AppSnippet")
        val activityExtraClass = loader.loadClass(CLASS_OEM_ACTIVITY_EXTRA)

        val initSnippet = findMethod(
            packageUtilClass,
            "initSnippetForNewApp",
            Activity::class.java,
            appSnippetClass,
            Int::class.javaPrimitiveType,
            String::class.java,
        )

        val mPkgInfoField = findField(activityExtraClass, "mPkgInfo")
        val mPackageUriField = findField(activityExtraClass, "mPackageURI")
        val mSessionIdField = findField(activityExtraClass, "mSessionId")
        val mInstallerField = runCatching { findField(activityExtraClass, "mInstaller") }.getOrNull()
        val mTopLayoutField = runCatching { findField(activityExtraClass, "mTopLayout") }.getOrNull()
        val mCenterPanelField = runCatching { findField(activityExtraClass, "mCenterPanel") }.getOrNull()

        val idClass = loader.loadClass($$"com.android.packageinstaller.R$id")
        val topPanelId = findField(idClass, "top_panel").getInt(null)
        val centerPanelId = runCatching { findField(idClass, "center_panel").getInt(null) }.getOrDefault(0)
        val appIconId = runCatching { findField(idClass, "app_icon").getInt(null) }.getOrDefault(0)
        val questionId = runCatching { findField(idClass, "app_install_question").getInt(null) }.getOrDefault(0)
        val appNameId = runCatching { findField(idClass, "app_name").getInt(null) }.getOrDefault(0)

        hookWithId(initSnippet, "pi_details_oem_init_snippet") { chain ->
            val result = chain.proceed()
            val activity = chain.args.getOrNull(0) as? Activity ?: return@hookWithId result
            if (!activityExtraClass.isInstance(activity)) return@hookWithId result

            val topPanel = (runCatching { mTopLayoutField?.get(activity) }.getOrNull()
                ?: activity.findViewById<View>(topPanelId)) as? ViewGroup
                ?: return@hookWithId result
            val centerPanel = runCatching { mCenterPanelField?.get(activity) as? View }.getOrNull()
                ?: if (centerPanelId != 0) activity.findViewById<View>(centerPanelId) else null
            val target = resolveOemInsertionTarget(topPanel, centerPanel)
            val targetContainer = target?.first
            val searchRoots = listOfNotNull(targetContainer, topPanel, activity.window?.decorView)

            if (!isEnabled()) {
                hideTaggedViews(searchRoots)
                return@hookWithId result
            }

            val pkgInfo = runCatching { mPkgInfoField.get(activity) as? PackageInfo }.getOrNull()
                ?: return@hookWithId result
            val pkgUri = runCatching { mPackageUriField.get(activity) as? Uri }.getOrNull()
            val sessionId = runCatching { mSessionIdField.getInt(activity) }.getOrDefault(-1)
            val stagedSessionId = activity.intent?.getIntExtra("EXTRA_STAGED_SESSION_ID", 0) ?: 0
            val isSessionScoped = sessionId != -1 || stagedSessionId > 0
            val baseFile = when {
                pkgUri?.scheme == "file" -> pkgUri.path?.let(::File)
                sessionId > 0 -> resolveSessionBaseApk(
                    runCatching { mInstallerField?.get(activity) as? PackageInstaller }.getOrNull(),
                    sessionId,
                )
                else -> null
            }

            val lines = buildDetailsLines(
                context = activity,
                incomingPkg = pkgInfo,
                baseFile = baseFile,
                isSessionScopedDir = isSessionScoped,
            )
            if (lines.isEmpty()) {
                hideTaggedViews(searchRoots)
                return@hookWithId result
            }

            if (target == null) return@hookWithId result
            val (container, insertIndex) = target

            val questionTv = if (questionId != 0) topPanel.findViewById<TextView>(questionId) else null
            val appNameTv = if (appNameId != 0) topPanel.findViewById<TextView>(appNameId) else null
            val textColor = when {
                questionTv != null -> adjustColorAlpha(questionTv.currentTextColor, 0.88f)
                appNameTv != null -> adjustColorAlpha(appNameTv.currentTextColor, 0.88f)
                else -> defaultDialogTextColor(activity)
            }

            if (container === topPanel) {
                val topLp = topPanel.layoutParams
                if (topLp != null && topLp.height > 0) {
                    topLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    topPanel.layoutParams = topLp
                }
            }

            val inDialogCard = isInsideOemDialogCard(topPanel)
            val card = findOrCreateCard(
                searchRoots = listOfNotNull(container, topPanel, activity.window?.decorView),
                context = activity,
                lines = lines,
                textColor = textColor,
                centered = true,
            )
            val cardLp = if (inDialogCard) {
                val side = dp(activity, 24)
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    marginStart = side
                    marginEnd = side
                    topMargin = dp(activity, 8)
                    bottomMargin = dp(activity, 8)
                }
            } else {
                val appIcon = if (appIconId != 0) topPanel.findViewById<View>(appIconId) else null
                val iconMarginStart = (appIcon?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart ?: 0
                val leftInset = (topPanel.paddingStart + iconMarginStart).takeIf { it > 0 } ?: dp(activity, 24)
                val availWidth = (activity.resources.displayMetrics.widthPixels - leftInset * 2)
                    .coerceAtLeast(dp(activity, 200))
                val cardWidth = minOf(availWidth, dp(activity, 420))
                LinearLayout.LayoutParams(
                    cardWidth,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    gravity = Gravity.START
                    marginStart = leftInset
                    marginEnd = leftInset
                    topMargin = dp(activity, 8)
                    bottomMargin = dp(activity, 4)
                }
            }
            val oldParent = card.parent as? ViewGroup
            if (oldParent != null && oldParent !== container) {
                oldParent.removeView(card)
            }
            if (card.parent == null) {
                container.addView(card, insertIndex.coerceIn(0, container.childCount), cardLp)
            } else {
                card.layoutParams = cardLp
            }
            card.visibility = View.VISIBLE
            result
        }
    }

    private fun resolveOemInsertionTarget(
        topPanel: ViewGroup,
        centerPanel: View?,
    ): Pair<LinearLayout, Int>? {
        val root = findVerticalLinearParent(topPanel)
        if (root != null && centerPanel != null) {
            val topBranch = findChildBranchIn(root, topPanel)
            val centerBranch = findChildBranchIn(root, centerPanel)
            if (topBranch != null && centerBranch != null && topBranch !== centerBranch) {
                val topIndex = root.indexOfChild(topBranch)
                val centerIndex = root.indexOfChild(centerBranch)
                if (shouldInsertDetailsBeforeCenterBranch(topIndex, centerIndex)) {
                    return root to centerIndex
                }
            }
        }
        val centerParent = centerPanel?.parent as? LinearLayout
        if (centerParent != null &&
            centerParent.orientation == LinearLayout.VERTICAL &&
            centerParent !== topPanel.parent
        ) {
            val index = centerParent.indexOfChild(centerPanel)
            if (index >= 0) return centerParent to index
        }
        if (topPanel is LinearLayout && topPanel.orientation == LinearLayout.VERTICAL) {
            return topPanel to topPanel.childCount
        }
        return null
    }

    private fun findChildBranchIn(root: ViewGroup, target: View): View? {
        var branch: View? = target
        while (branch != null && branch.parent !== root) {
            branch = branch.parent as? View
        }
        return branch
    }

    private fun isInsideOemDialogCard(view: View): Boolean {
        var current = view.parent
        while (current is ViewGroup) {
            if (current.tag == OEM_DIALOG_CARD_TAG) return true
            current = current.parent
        }
        return false
    }

    private fun hideTaggedViews(roots: List<View>) {
        for (root in roots) {
            root.findViewWithTag<View>(VIEW_TAG)?.visibility = View.GONE
        }
    }

    private fun buildDetailsLines(
        context: Context,
        incomingPkg: PackageInfo,
        baseFile: File?,
        isSessionScopedDir: Boolean,
    ): List<String> {
        val incomingMetrics = extractIncomingMetrics(incomingPkg, baseFile, isSessionScopedDir)
        if (isStubApkMetrics(incomingMetrics)) return emptyList()

        val installedPkg = resolveInstalledPackageInfo(context.packageManager, incomingPkg.packageName)
        val installedMetrics = installedPkg?.let(::extractInstalledMetrics)
        val labels = loadLabels(context)
        return formatAppDetailsLines(installedMetrics, incomingMetrics, labels)
    }

    private fun extractIncomingMetrics(
        pkgInfo: PackageInfo,
        baseFile: File?,
        isSessionScopedDir: Boolean,
    ): ApkMetrics {
        val appInfo = pkgInfo.applicationInfo
        val sizeBytes = resolveIncomingApkSize(appInfo, baseFile, isSessionScopedDir)
        return ApkMetrics(
            versionName = pkgInfo.versionName,
            versionCode = packageVersionCode(pkgInfo),
            minSdk = appInfo?.minSdkVersion ?: 0,
            targetSdk = appInfo?.targetSdkVersion ?: 0,
            sizeBytes = sizeBytes,
        )
    }

    private fun extractInstalledMetrics(pkgInfo: PackageInfo): ApkMetrics {
        val appInfo = pkgInfo.applicationInfo
        val isArchived = appInfo != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            appInfo.isArchived
        val sizeBytes = if (isArchived || appInfo == null) {
            null
        } else {
            sumExistingFileSizes(collectAppInfoApkPaths(appInfo))
        }
        return ApkMetrics(
            versionName = pkgInfo.versionName,
            versionCode = packageVersionCode(pkgInfo),
            minSdk = appInfo?.minSdkVersion ?: 0,
            targetSdk = appInfo?.targetSdkVersion ?: 0,
            sizeBytes = sizeBytes,
        )
    }

    private fun resolveInstalledPackageInfo(pm: PackageManager, rawPackageName: String?): PackageInfo? {
        if (rawPackageName.isNullOrBlank()) return null
        val canonicalName = runCatching {
            pm.canonicalToCurrentPackageNames(arrayOf(rawPackageName))
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: rawPackageName

        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    canonicalName,
                    PackageManager.PackageInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(canonicalName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            }
        }.getOrNull() ?: return null

        val appInfo = pkgInfo.applicationInfo ?: return null
        val isInstalled = (appInfo.flags and ApplicationInfo.FLAG_INSTALLED) != 0
        val isArchived = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            appInfo.isArchived
        return if (isInstalled || isArchived) pkgInfo else null
    }

    private fun resolveIncomingApkSize(
        appInfo: ApplicationInfo?,
        baseFile: File?,
        isSessionScopedDir: Boolean,
    ): Long? {
        if (baseFile != null && baseFile.isFile) {
            val parent = baseFile.parentFile
            if (parent != null && (isSessionScopedDir || isSessionStagingDirName(parent.name))) {
                val total = sumSessionStagingApks(parent, baseFile)
                if (total > 0L) return total
            }
            val paths = linkedSetOf(baseFile.absolutePath)
            if (appInfo != null) {
                addPaths(paths, appInfo.splitPublicSourceDirs)
                addPaths(paths, appInfo.splitSourceDirs)
            }
            return sumExistingFileSizes(paths)
        }
        if (appInfo != null) {
            return sumExistingFileSizes(collectAppInfoApkPaths(appInfo))
        }
        return null
    }

    private fun sumSessionStagingApks(dir: File, baseFile: File): Long {
        val children = dir.listFiles() ?: return baseFile.length()
        val baseCanonical = runCatching { baseFile.canonicalPath }.getOrDefault(baseFile.absolutePath)
        var total = 0L
        for (child in children) {
            if (!child.isFile) continue
            val name = child.name
            val isBase = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath) == baseCanonical
            if (isBase || name.endsWith(".apk", ignoreCase = true)) {
                total += child.length()
            } else if (!isExcludedStagingSidecar(name) && hasZipMagic(child)) {
                total += child.length()
            }
        }
        return total
    }

    private fun hasZipMagic(file: File): Boolean = runCatching {
        FileInputStream(file).use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }.getOrDefault(false)

    private fun collectAppInfoApkPaths(appInfo: ApplicationInfo): Set<String> {
        val paths = linkedSetOf<String>()
        val base = appInfo.publicSourceDir ?: appInfo.sourceDir
        if (!base.isNullOrBlank()) {
            paths.add(base)
        }
        addPaths(paths, appInfo.splitPublicSourceDirs)
        if (appInfo.splitPublicSourceDirs.isNullOrEmpty()) {
            addPaths(paths, appInfo.splitSourceDirs)
        }
        return paths
    }

    private fun addPaths(target: MutableSet<String>, paths: Array<String>?) {
        if (paths == null) return
        for (path in paths) {
            if (!path.isNullOrBlank()) {
                target.add(path)
            }
        }
    }

    private fun sumExistingFileSizes(paths: Collection<String>): Long? {
        var total = 0L
        var anyFound = false
        for (path in paths) {
            val file = File(path)
            if (file.isFile) {
                total += file.length()
                anyFound = true
            }
        }
        return if (anyFound && total > 0L) total else null
    }

    private fun resolveSessionBaseApk(installer: PackageInstaller?, sessionId: Int): File? {
        if (installer == null || sessionId <= 0) return null
        val info = runCatching { installer.getSessionInfo(sessionId) }.getOrNull() ?: return null
        val path = runCatching {
            val getter = info.javaClass.getMethod("getResolvedBaseApkPath")
            getter.invoke(info) as? String
        }.getOrNull() ?: runCatching {
            findField(info.javaClass, "resolvedBaseCodePath").get(info) as? String
        }.getOrNull()
        return path?.takeIf { it.isNotBlank() }?.let(::File)
    }

    private fun loadLabels(context: Context): AppDetailsLabels {
        val res = ModuleResources.load(context, xposed, logger)
        return AppDetailsLabels(
            versionName = ModuleResources.getString(
                res,
                STRING_VERSION_NAME_LABEL,
                FALLBACK_VERSION_NAME_LABEL,
                logger,
            ),
            versionCode = ModuleResources.getString(
                res,
                STRING_VERSION_CODE_LABEL,
                FALLBACK_VERSION_CODE_LABEL,
                logger,
            ),
            sdk = ModuleResources.getString(
                res,
                STRING_SDK_LABEL,
                FALLBACK_SDK_LABEL,
                logger,
            ),
            appSize = ModuleResources.getString(
                res,
                STRING_APP_SIZE_LABEL,
                FALLBACK_APP_SIZE_LABEL,
                logger,
            ),
        )
    }

    private fun findOrCreateCard(
        searchRoots: List<View?>,
        context: Context,
        lines: List<String>,
        textColor: Int,
        centered: Boolean,
    ): TextView {
        val existing = searchRoots.asSequence()
            .filterNotNull()
            .mapNotNull { it.findViewWithTag<View>(VIEW_TAG) as? TextView }
            .firstOrNull()
        val tv = existing ?: TextView(context).apply {
            tag = VIEW_TAG
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setLineSpacing(dp(context, 3).toFloat(), 1f)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            gravity = Gravity.START
            val padH = dp(context, 16)
            val padV = dp(context, 12)
            setPadding(padH, padV, padH, padV)
        }
        tv.text = lines.joinToString("\n")
        tv.setTextColor(textColor)
        tv.background = createCardBackground(context, textColor, centered)
        return tv
    }

    private fun createCardBackground(context: Context, textColor: Int, elevated: Boolean): GradientDrawable {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val alpha = when {
            night && elevated -> 0x16
            night -> 0x18
            elevated -> 0x0B
            else -> 0x0D
        }
        val baseColor = Color.argb(alpha, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 12).toFloat()
            setColor(baseColor)
        }
    }

    private fun findVerticalLinearParent(view: View): LinearLayout? {
        var current = view.parent
        while (current is ViewGroup) {
            if (current is LinearLayout && current.orientation == LinearLayout.VERTICAL) {
                return current
            }
            current = current.parent
        }
        return null
    }

    private fun defaultDialogTextColor(context: Context): Int {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) 0xFFE6E0E9.toInt() else 0xFF1D1B20.toInt()
    }

    private fun adjustColorAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun packageVersionCode(pkgInfo: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }

    private fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()

    private companion object {
        const val VIEW_TAG = "ztool_package_installer_app_details"
        const val OEM_DIALOG_CARD_TAG = "ztool_pi_oem_dialog_card"

        const val CLASS_V2_INSTALLATION_FRAGMENT =
            "com.android.packageinstaller.v2.ui.fragments.InstallationFragment"
        const val CLASS_V2_USER_ACTION_REQUIRED =
            "com.android.packageinstaller.v2.model.InstallUserActionRequired"
        const val CLASS_V2_INSTALL_LAUNCH =
            "com.android.packageinstaller.v2.ui.InstallLaunch"
        const val CLASS_V2_INSTALL_VIEW_MODEL =
            "com.android.packageinstaller.v2.viewmodel.InstallViewModel"
        const val CLASS_V2_INSTALL_REPOSITORY =
            "com.android.packageinstaller.v2.model.InstallRepository"

        const val CLASS_V1_ACTIVITY = "com.android.packageinstaller.PackageInstallerActivity"
        const val CLASS_V1_PACKAGE_UTIL = "com.android.packageinstaller.PackageUtil"
        const val CLASS_OEM_ACTIVITY_EXTRA =
            "com.android.packageinstaller.PackageInstallerActivityExtra"

        const val STRING_VERSION_NAME_LABEL = "ztool_package_installer_version_name_label"
        const val STRING_VERSION_CODE_LABEL = "ztool_package_installer_version_code_label"
        const val STRING_SDK_LABEL = "ztool_package_installer_sdk_label"
        const val STRING_APP_SIZE_LABEL = "ztool_package_installer_app_size_label"

        const val FALLBACK_VERSION_NAME_LABEL = "版本名称"
        const val FALLBACK_VERSION_CODE_LABEL = "版本代码"
        const val FALLBACK_SDK_LABEL = "支持 SDK"
        const val FALLBACK_APP_SIZE_LABEL = "应用大小"
    }
}
