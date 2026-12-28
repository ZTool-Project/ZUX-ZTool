package com.qimian233.ztool.hook.modules.resolver

import android.annotation.SuppressLint
import android.app.Activity
import android.app.BroadcastOptions
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.Executors

/**
 * Adds a "delete screenshot after sharing" toggle in ChooserActivity for screenshot shares
 * and notifies system_server to perform deletion once the share target exits.
 */
@Suppress("DEPRECATION")
@SuppressLint("PrivateApi")
class ShareDeleteScreenshotResolverHook : AppHookModule() {

    private class SessionState(
        var isScreenshot: Boolean = false,
        var deleteAfterShareEnabled: Boolean = false,
        var dispatched: Boolean = false,
        var uris: List<String> = emptyList(),
        var filePaths: List<String> = emptyList(),
        var callerPackage: String = "",
        var analysisStarted: Boolean = false
    )

    private val sessions = Collections.synchronizedMap(WeakHashMap<Activity, SessionState>())

    private val resolveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ZTool-ShareDeleteResolve").apply { isDaemon = true }
    }

    private val userHandleIdentifierMethod: Method? by lazy {
        runCatching { UserHandle::class.java.getMethod("getIdentifier") }.getOrNull()
    }

    override fun getModuleName(): String = PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.ZUI_RESOLVER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val cl = param.defaultClassLoader
        val chooserActivityClass = cl.loadClass("com.zui.resolver.ChooserActivity")
        val chooserRequestClass = cl.loadClass("com.zui.resolver.data.model.ChooserRequest")
        val targetInfoClass = cl.loadClass("com.zui.resolver.chooser.TargetInfo")

        val requestField = findField(chooserActivityClass, "mRequest")
        val updateStickyMethod = findMethod(chooserActivityClass, "updateStickyContentPreview")
        val safelyStartMethod = findMethod(
            chooserActivityClass,
            "safelyStartActivityInternal",
            targetInfoClass,
            UserHandle::class.java,
            Bundle::class.java
        )
        val onDestroyMethod = findMethod(chooserActivityClass, "onDestroy")

        val getTargetIntentMethod = findMethod(chooserRequestClass, "getTargetIntent")
        val getLaunchedFromPackageMethod = findMethod(chooserRequestClass, "getLaunchedFromPackage")
        val getReferrerPackageMethod = findMethod(chooserRequestClass, "getReferrerPackage")

        val tiGetTargetIntent = findMethod(targetInfoClass, "getTargetIntent")
        val tiGetResolvedIntent = findMethod(targetInfoClass, "getResolvedIntent")
        val tiGetResolvedComp = findMethod(targetInfoClass, "getResolvedComponentName")
        val tiGetChooserComp = findMethod(targetInfoClass, "getChooserTargetComponentName")
        val tiGetResolveInfo = findMethod(targetInfoClass, "getResolveInfo")
        val tiIsSuspended = findMethod(targetInfoClass, "isSuspended")

        hookWithId(updateStickyMethod, "share_delete_screenshot_chooser_ui") { chain ->
            val result = chain.proceed()
            if (!isEnabled()) return@hookWithId result
            val activity = chain.thisObject as? Activity ?: return@hookWithId result
            val request = requestField.get(activity) ?: return@hookWithId result
            val targetIntent = getTargetIntentMethod.invoke(request) as? Intent
                ?: return@hookWithId result

            val action = targetIntent.action
            if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
                return@hookWithId result
            }

            val uris = extractSharedUris(targetIntent)
            if (uris.isEmpty()) return@hookWithId result

            val mimeType = targetIntent.type
            if (mimeType != null && mimeType != "*/*" && !mimeType.startsWith("image/")) {
                return@hookWithId result
            }

            val launchedFrom = runCatching {
                getLaunchedFromPackageMethod.invoke(request) as? String
            }.getOrNull().orEmpty()
            val referrerPkg = runCatching {
                getReferrerPackageMethod.invoke(request) as? String
            }.getOrNull().orEmpty()
            val callerPkg = launchedFrom.ifEmpty { referrerPkg }
            val fromSystemUi = launchedFrom == ShareDeleteScreenshotContract.SYSTEMUI_PACKAGE ||
                referrerPkg == ShareDeleteScreenshotContract.SYSTEMUI_PACKAGE

            val session = synchronized(sessions) {
                sessions.getOrPut(activity) {
                    SessionState(
                        isScreenshot = fromSystemUi,
                        deleteAfterShareEnabled = loadInitialToggleState(activity),
                        uris = uris.map { it.toString() },
                        filePaths = List(uris.size) { "" },
                        callerPackage = callerPkg
                    )
                }
            }

            if (fromSystemUi) {
                synchronized(session) {
                    session.isScreenshot = true
                    if (session.uris.isEmpty()) {
                        session.uris = uris.map { it.toString() }
                        session.filePaths = List(uris.size) { "" }
                    }
                    if (session.callerPackage.isEmpty()) session.callerPackage = callerPkg
                }
                ensureToggleRowAttached(activity, session)
            }

            val shouldAnalyze = synchronized(session) {
                if (session.analysisStarted) {
                    false
                } else {
                    session.analysisStarted = true
                    true
                }
            }
            if (shouldAnalyze) {
                val appContext = activity.applicationContext ?: activity
                resolveExecutor.execute {
                    analyzeAndResolveScreenshots(activity, appContext, uris, session, fromSystemUi)
                }
            } else if (synchronized(session) { session.isScreenshot }) {
                ensureToggleRowAttached(activity, session)
            }
            result
        }

        hookWithId(safelyStartMethod, "share_delete_screenshot_chooser_start") { chain ->
            val activity = chain.thisObject as? Activity
            val targetInfo = chain.args[0]
            val userHandle = chain.args[1] as? UserHandle

            if (activity != null && targetInfo != null && isEnabled()) {
                runCatching {
                    maybeScheduleDeletion(
                        activity = activity,
                        targetInfo = targetInfo,
                        userHandle = userHandle,
                        tiGetTargetIntent = tiGetTargetIntent,
                        tiGetResolvedIntent = tiGetResolvedIntent,
                        tiGetResolvedComp = tiGetResolvedComp,
                        tiGetChooserComp = tiGetChooserComp,
                        tiGetResolveInfo = tiGetResolveInfo,
                        tiIsSuspended = tiIsSuspended
                    )
                }.onFailure { t ->
                    logger.error("Failed preparing share-delete task", t)
                }
            }
            chain.proceed()
        }

        hookWithId(onDestroyMethod, "share_delete_screenshot_chooser_destroy") { chain ->
            val result = chain.proceed()
            val activity = chain.thisObject as? Activity
            if (activity != null) {
                synchronized(sessions) {
                    sessions.remove(activity)
                }
            }
            result
        }

        logger.info("ShareDeleteScreenshotResolverHook installed")
    }

    private fun maybeScheduleDeletion(
        activity: Activity,
        targetInfo: Any,
        userHandle: UserHandle?,
        tiGetTargetIntent: Method,
        tiGetResolvedIntent: Method,
        tiGetResolvedComp: Method,
        tiGetChooserComp: Method,
        tiGetResolveInfo: Method,
        tiIsSuspended: Method
    ) {
        val session = synchronized(sessions) { sessions[activity] } ?: return
        val uris: List<String>
        val filePaths: List<String>
        val callerPackage: String
        synchronized(session) {
            if (!session.isScreenshot || !session.deleteAfterShareEnabled || session.dispatched) {
                return
            }
            uris = session.uris.toList()
            filePaths = session.filePaths.toList()
            callerPackage = session.callerPackage
        }
        if (uris.isEmpty()) return

        if (tiIsSuspended.invoke(targetInfo) == true) return

        val targetIntent = runCatching { tiGetTargetIntent.invoke(targetInfo) as? Intent }.getOrNull()
        val resolvedIntent = runCatching { tiGetResolvedIntent.invoke(targetInfo) as? Intent }.getOrNull()
        if (isEditTargetIntent(targetIntent) || isEditTargetIntent(resolvedIntent)) {
            logger.debug("Skipping delete scheduling for edit_source target")
            return
        }

        val targetComponent = resolveTargetComponent(
            targetInfo = targetInfo,
            resolvedIntent = resolvedIntent,
            tiGetChooserComp = tiGetChooserComp,
            tiGetResolvedComp = tiGetResolvedComp,
            tiGetResolveInfo = tiGetResolveInfo
        )
        val targetPackage = targetComponent?.packageName ?: resolvedIntent?.`package`
        val targetClass = targetComponent?.className.orEmpty()
        if (targetPackage.isNullOrBlank() || targetPackage == ScopeKeys.ZUI_RESOLVER.packageName) {
            return
        }

        val sourceUserId = resolveUserId(Process.myUserHandle(), 0)
        val targetUserId = resolveUserId(userHandle, sourceUserId)

        synchronized(session) {
            if (session.dispatched) return
            session.dispatched = true
        }

        val broadcast = Intent(ShareDeleteScreenshotContract.ACTION_SCHEDULE_DELETE).apply {
            setPackage(ShareDeleteScreenshotContract.TARGET_SYSTEM_PACKAGE)
            putStringArrayListExtra(ShareDeleteScreenshotContract.EXTRA_URIS, ArrayList(uris))
            putStringArrayListExtra(ShareDeleteScreenshotContract.EXTRA_FILE_PATHS, ArrayList(filePaths))
            putExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_PACKAGE, targetPackage)
            putExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_CLASS, targetClass)
            putExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_USER_ID, targetUserId)
            putExtra(ShareDeleteScreenshotContract.EXTRA_SOURCE_USER_ID, sourceUserId)
            putExtra(ShareDeleteScreenshotContract.EXTRA_CALLER_PACKAGE, callerPackage)
            putExtra(ShareDeleteScreenshotContract.EXTRA_TIMESTAMP_MS, SystemClock.elapsedRealtime())
        }
        sendScheduleBroadcast(activity.applicationContext ?: activity, broadcast)
        logger.info(
            "Scheduled screenshot delete: target=$targetPackage/$targetClass, " +
                "uris=${uris.size}, sourceUser=$sourceUserId, targetUser=$targetUserId"
        )
    }

    private fun sendScheduleBroadcast(context: Context, broadcast: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = BroadcastOptions.makeBasic()
                .setShareIdentityEnabled(true)
                .toBundle()
            context.sendOrderedBroadcast(
                broadcast,
                null,
                options,
                null,
                null,
                Activity.RESULT_CANCELED,
                null,
                null
            )
        } else {
            context.sendBroadcast(broadcast)
        }
    }

    private fun isEditTargetIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.hasExtra(ShareDeleteScreenshotContract.EDIT_SOURCE_EXTRA) ||
            intent.action == Intent.ACTION_EDIT
    }

    private fun resolveTargetComponent(
        targetInfo: Any,
        resolvedIntent: Intent?,
        tiGetChooserComp: Method,
        tiGetResolvedComp: Method,
        tiGetResolveInfo: Method
    ): ComponentName? {
        runCatching { tiGetChooserComp.invoke(targetInfo) as? ComponentName }.getOrNull()?.let {
            return it
        }
        runCatching { tiGetResolvedComp.invoke(targetInfo) as? ComponentName }.getOrNull()?.let {
            return it
        }
        resolvedIntent?.component?.let { return it }
        val resolveInfo = runCatching { tiGetResolveInfo.invoke(targetInfo) as? ResolveInfo }.getOrNull()
        val ai = resolveInfo?.activityInfo ?: return null
        return ComponentName(ai.packageName, ai.name)
    }

    private fun extractSharedUris(intent: Intent): List<Uri> {
        val uris = LinkedHashSet<Uri>()
        if (intent.action == Intent.ACTION_SEND) {
            (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { uris.add(it) }
            if (uris.isEmpty()) {
                intent.data?.let { uris.add(it) }
            }
        } else if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val streamList = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            if (streamList != null) {
                for (uri in streamList) {
                    if (uri != null) uris.add(uri)
                }
            }
        }
        if (uris.isEmpty()) {
            val clip = intent.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            }
        }
        return uris.toList()
    }

    private fun analyzeAndResolveScreenshots(
        activity: Activity,
        appContext: Context,
        uris: List<Uri>,
        session: SessionState,
        alreadyMatchedSystemUi: Boolean
    ) {
        val resolver = appContext.contentResolver
        val resolvedUris = ArrayList<String>(uris.size)
        val resolvedPaths = ArrayList<String>(uris.size)
        var allMatch = true

        for (uri in uris) {
            val match = inspectUri(resolver, uri, alreadyMatchedSystemUi)
            if (!match.isScreenshot) {
                allMatch = false
            }
            resolvedUris.add(match.canonicalUri.toString())
            resolvedPaths.add(match.filePath.orEmpty())
        }

        synchronized(session) {
            session.uris = resolvedUris
            session.filePaths = resolvedPaths
            if (allMatch) {
                session.isScreenshot = true
            }
        }

        if (allMatch && !alreadyMatchedSystemUi) {
            activity.runOnUiThread {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    ensureToggleRowAttached(activity, session)
                }
            }
        }
    }

    private data class UriInspection(
        val isScreenshot: Boolean,
        val canonicalUri: Uri,
        val filePath: String?
    )

    private fun inspectUri(
        resolver: ContentResolver,
        uri: Uri,
        trustSystemUi: Boolean
    ): UriInspection {
        val type = runCatching { resolver.getType(uri) }.getOrNull()
        if (type != null && !type.startsWith("image/")) {
            return UriInspection(false, uri, null)
        }

        var relativePath: String? = null
        var displayName: String? = null
        var dataPath: String? = null
        var bucketName: String? = null

        val fullProjection = arrayOf(
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
        )
        val fallbackProjection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA
        )

        val cursor = try {
            resolver.query(uri, fullProjection, null, null, null)
        } catch (_: Throwable) {
            runCatching { resolver.query(uri, fallbackProjection, null, null, null) }.getOrNull()
                ?: runCatching { resolver.query(uri, null, null, null, null) }.getOrNull()
        }

        cursor?.use { c ->
            if (c.moveToFirst()) {
                relativePath = readStringColumn(c, MediaStore.MediaColumns.RELATIVE_PATH)
                displayName = readStringColumn(c, MediaStore.MediaColumns.DISPLAY_NAME)
                dataPath = readStringColumn(c, MediaStore.MediaColumns.DATA)
                bucketName = readStringColumn(c, MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            }
        }

        val uriPath = uri.path.orEmpty()
        val lastSegment = uri.lastPathSegment.orEmpty()
        val isScreenshot = trustSystemUi ||
            containsScreenshotsDir(relativePath) ||
            bucketName.equals("screenshots", ignoreCase = true) ||
            containsScreenshotsDir(dataPath) ||
            containsScreenshotsDir(uriPath) ||
            hasScreenshotNamePrefix(displayName) ||
            hasScreenshotNamePrefix(lastSegment)

        var canonicalUri = uri
        if (isScreenshot && !isMediaAuthority(uri.authority)) {
            resolveCanonicalMediaUri(resolver, dataPath, displayName)?.let {
                canonicalUri = it
            }
        }
        return UriInspection(isScreenshot, canonicalUri, dataPath)
    }

    private fun readStringColumn(cursor: android.database.Cursor, column: String): String? {
        val idx = cursor.getColumnIndex(column)
        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
    }

    private fun containsScreenshotsDir(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val normalized = path.replace('\\', '/')
        return normalized.contains("/screenshots/", ignoreCase = true) ||
            normalized.endsWith("/screenshots", ignoreCase = true) ||
            normalized.contains("screenshots", ignoreCase = true)
    }

    private fun hasScreenshotNamePrefix(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return name.startsWith("screenshot_", ignoreCase = true) ||
            name.startsWith("screenshot-", ignoreCase = true) ||
            name.startsWith("截屏") ||
            name.startsWith("屏幕截图")
    }

    private fun isMediaAuthority(authority: String?): Boolean {
        if (authority.isNullOrBlank()) return false
        val clean = authority.substringAfter('@')
        return clean == MediaStore.AUTHORITY
    }

    private fun resolveCanonicalMediaUri(
        resolver: ContentResolver,
        dataPath: String?,
        displayName: String?
    ): Uri? {
        if (!dataPath.isNullOrBlank()) {
            try {
                resolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    "${MediaStore.MediaColumns.DATA}=?",
                    arrayOf(dataPath),
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(0)
                        return Uri.withAppendedPath(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id.toString()
                        )
                    }
                }
            } catch (_: Throwable) {}
        }
        if (!displayName.isNullOrBlank()) {
            try {
                resolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf(displayName, "%Screenshots%"),
                    "${MediaStore.MediaColumns.DATE_ADDED} DESC"
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(0)
                        return Uri.withAppendedPath(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id.toString()
                        )
                    }
                }
            } catch (_: Throwable) {}
        }
        return null
    }

    private fun ensureToggleRowAttached(activity: Activity, session: SessionState) {
        val resolverPkg = ScopeKeys.ZUI_RESOLVER.packageName
        val res = activity.resources

        val previewId = res.getIdentifier("content_preview_container", "id", resolverPkg)
        val previewView = if (previewId != 0) activity.findViewById<View>(previewId) else null
        var hostParent = previewView?.parent as? LinearLayout
        var insertIndex = if (hostParent != null && previewView != null) {
            hostParent.indexOfChild(previewView) + 1
        } else {
            -1
        }

        if (hostParent == null) {
            val dialogId = res.getIdentifier("chooser_dialog_content", "id", resolverPkg)
            val dialogContainer = if (dialogId != 0) {
                activity.findViewById<View>(dialogId) as? LinearLayout
            } else {
                null
            }
            if (dialogContainer != null) {
                hostParent = dialogContainer
                insertIndex = minOf(1, dialogContainer.childCount)
            }
        }

        val container = hostParent ?: return
        val existingRow = container.findViewWithTag<View>(TOGGLE_ROW_TAG)
        val checked = synchronized(session) { session.deleteAfterShareEnabled }
        if (existingRow != null) {
            val existingSwitch = existingRow.findViewWithTag<Switch>(TOGGLE_SWITCH_TAG)
            if (existingSwitch != null && existingSwitch.isChecked != checked) {
                existingSwitch.isChecked = checked
            }
            return
        }

        val isNight = (res.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val surfaceColor = resolveColor(
            activity,
            "materialColorSurfaceContainer",
            if (isNight) Color.parseColor("#1E1F22") else Color.parseColor("#F5F6F8")
        )
        val textColor = resolveColor(
            activity,
            "materialColorOnSurface",
            if (isNight) Color.parseColor("#E6E6E6") else Color.parseColor("#1C1B1F")
        )
        val dividerColor = resolveColor(
            activity,
            "materialColorSurfaceContainerHighest",
            if (isNight) Color.parseColor("#2E3035") else Color.parseColor("#E0E2E6")
        )
        val horizontalPadding = resolveDimenPx(
            activity,
            "chooser_edge_margin_normal",
            dpToPx(activity, 24)
        )

        val rowWrapper = LinearLayout(activity).apply {
            tag = TOGGLE_ROW_TAG
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceColor)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val clickRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dpToPx(activity, 48)
            setPadding(horizontalPadding, dpToPx(activity, 8), horizontalPadding, dpToPx(activity, 8))
            isClickable = true
            isFocusable = true
            val outValue = TypedValue()
            if (activity.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)) {
                setBackgroundResource(outValue.resourceId)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val labelText = if (Locale.getDefault().language == "zh") {
            "分享后删除截图"
        } else {
            "Delete screenshot after sharing"
        }
        val titleView = TextView(activity).apply {
            text = labelText
            textSize = 14f
            setTextColor(textColor)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(activity, 12)
            }
        }

        val switchView = Switch(activity).apply {
            tag = TOGGLE_SWITCH_TAG
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked ->
                synchronized(session) {
                    session.deleteAfterShareEnabled = isChecked
                }
                persistToggleStateIfEnabled(activity, isChecked)
                logger.debug("Delete screenshot after share toggled: $isChecked")
            }
        }

        clickRow.setOnClickListener {
            switchView.toggle()
        }
        clickRow.addView(titleView)
        clickRow.addView(switchView)

        val divider = View(activity).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(activity, 1)
            )
        }

        rowWrapper.addView(clickRow)
        rowWrapper.addView(divider)

        if (insertIndex in 0..container.childCount) {
            container.addView(rowWrapper, insertIndex)
        } else {
            container.addView(rowWrapper)
        }
        logger.debug("Attached delete-screenshot toggle row to ChooserActivity")
    }

    private fun resolveColor(context: Context, name: String, fallback: Int): Int {
        val id = context.resources.getIdentifier(name, "color", ScopeKeys.ZUI_RESOLVER.packageName)
        return if (id != 0) runCatching { context.getColor(id) }.getOrDefault(fallback) else fallback
    }

    private fun resolveDimenPx(context: Context, name: String, fallback: Int): Int {
        val id = context.resources.getIdentifier(name, "dimen", ScopeKeys.ZUI_RESOLVER.packageName)
        return if (id != 0) {
            runCatching { context.resources.getDimensionPixelSize(id) }.getOrDefault(fallback)
        } else {
            fallback
        }
    }

    private fun dpToPx(context: Context, dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun isRememberLastChoiceEnabled(): Boolean {
        return runCatching {
            remotePreferences.getBoolean(
                PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER.name,
                PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT_REMEMBER.default
            )
        }.getOrDefault(false)
    }

    private fun getHostPrefs(context: Context): SharedPreferences? {
        val appContext = context.applicationContext ?: context
        return runCatching {
            appContext.createDeviceProtectedStorageContext()
                .getSharedPreferences(HOST_PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull() ?: runCatching {
            appContext.getSharedPreferences(HOST_PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull()
    }

    private fun loadInitialToggleState(context: Context): Boolean {
        if (!isRememberLastChoiceEnabled()) return false
        return runCatching {
            getHostPrefs(context)?.getBoolean(HOST_KEY_DELETE_AFTER_SHARE, false) ?: false
        }.getOrDefault(false)
    }

    private fun persistToggleStateIfEnabled(context: Context, checked: Boolean) {
        if (!isRememberLastChoiceEnabled()) return
        runCatching {
            getHostPrefs(context)?.edit()?.putBoolean(HOST_KEY_DELETE_AFTER_SHARE, checked)?.apply()
        }.onFailure { t ->
            logger.debug("Failed persisting share-delete toggle state: ${t.message}")
        }
    }

    private fun resolveUserId(userHandle: UserHandle?, fallback: Int): Int {
        if (userHandle == null) return fallback
        return runCatching { userHandleIdentifierMethod?.invoke(userHandle) as? Int }.getOrNull()
            ?: fallback
    }

    companion object {
        private const val TOGGLE_ROW_TAG = "ztool_delete_screenshot_row"
        private const val TOGGLE_SWITCH_TAG = "ztool_delete_screenshot_switch"
        private const val HOST_PREFS_NAME = "ztool_share_delete_prefs"
        private const val HOST_KEY_DELETE_AFTER_SHARE = "delete_after_share_checked"
    }
}
