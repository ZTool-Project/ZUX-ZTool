package com.qimian233.ztool.hook.modules.systemframework.misc

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.provider.MediaStore
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import com.qimian233.ztool.hook.modules.resolver.ShareDeleteScreenshotContract
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tracks share target lifecycle in system_server via ATMS task-stack notifications and
 * ActivityRecord.finishIfPossible, then moves shared screenshots to MediaStore trash after a safety window.
 */
@SuppressLint("PrivateApi", "BlockedPrivateApi")
@Suppress("DEPRECATION")
class ShareDeleteScreenshotSystemHook : SystemHookModule() {

    private enum class TaskState {
        WAITING_TARGET_ENTER,
        TARGET_ACTIVE,
        PENDING_CONFIRM_DELETE
    }

    private class PendingDeleteTask(
        val id: Long,
        val uris: List<String>,
        val filePaths: List<String>,
        val targetPackage: String,
        val targetClass: String,
        val targetUserId: Int,
        val sourceUserId: Int,
        val createdAtElapsedMs: Long,
        var state: TaskState,
        var enterTimeoutRunnable: Runnable? = null,
        var confirmRunnable: Runnable? = null,
        var ttlRunnable: Runnable? = null
    )

    private class AtmsHandles(
        val taskClassLoader: ClassLoader,
        val globalLock: Any,
        val rootWindowContainer: Any,
        val getTopDisplayFocusedRootTask: Method,
        val rwcTopRunningActivity: Method,
        val taskTopRunningActivity: Method,
        val arPackageNameField: Field
    )

    override fun getModuleName(): String = PreferenceKeys.RESOLVER_SHARE_DELETE_SCREENSHOT.name

    override fun getTargetPackages(): Array<out String> =
        arrayOf(ScopeKeys.SYSTEM_SERVER.packageName)

    override fun handleSystemServerStarting(param: SystemServerStartingParam) {
        val classLoader = param.classLoader
        ensureRuntimeInitialized()
        installTaskChangeHooks(classLoader)
        installActivityFinishHook(classLoader)
        registerBroadcastBridge(classLoader)
    }

    private fun ensureRuntimeInitialized() {
        synchronized(initLock) {
            if (stateHandler == null) {
                val thread = HandlerThread("ztool-share-delete").apply { start() }
                stateHandler = Handler(thread.looper)
            }
            if (ioExecutor == null) {
                ioExecutor = Executors.newSingleThreadExecutor { runnable ->
                    Thread(runnable, "ztool-share-delete-io").apply { isDaemon = true }
                }
            }
        }
    }

    private fun installTaskChangeHooks(classLoader: ClassLoader) {
        try {
            val controllerClass =
                classLoader.loadClass("com.android.server.wm.TaskChangeNotificationController")
            val taskInfoClass = classLoader.loadClass("android.app.TaskInfo")

            val notifyTaskStackChanged = findMethod(controllerClass, "notifyTaskStackChanged")
            val notifyTaskMovedToFront =
                findMethod(controllerClass, "notifyTaskMovedToFront", taskInfoClass)
            val notifyTaskRemoved =
                findMethod(controllerClass, "notifyTaskRemoved", Int::class.javaPrimitiveType)
            val notifyTaskFocusChanged = findMethod(
                controllerClass,
                "notifyTaskFocusChanged",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )

            hookWithId(notifyTaskStackChanged, "share_delete_task_stack_changed") { chain ->
                val result = chain.proceed()
                if (activeTaskCount.get() > 0) {
                    scheduleForegroundEvaluation(classLoader, "stack_changed")
                }
                result
            }
            hookWithId(notifyTaskMovedToFront, "share_delete_task_moved_front") { chain ->
                val result = chain.proceed()
                if (activeTaskCount.get() > 0) {
                    scheduleForegroundEvaluation(classLoader, "moved_to_front")
                }
                result
            }
            hookWithId(notifyTaskRemoved, "share_delete_task_removed") { chain ->
                val result = chain.proceed()
                if (activeTaskCount.get() > 0) {
                    scheduleForegroundEvaluation(classLoader, "task_removed")
                }
                result
            }
            hookWithId(notifyTaskFocusChanged, "share_delete_task_focus_changed") { chain ->
                val result = chain.proceed()
                if (activeTaskCount.get() > 0) {
                    scheduleForegroundEvaluation(classLoader, "focus_changed")
                }
                result
            }
            logger.info("Hooked TaskChangeNotificationController for share-delete")
        } catch (t: Throwable) {
            logger.error("Failed hooking TaskChangeNotificationController", t)
        }
    }

    private fun installActivityFinishHook(classLoader: ClassLoader) {
        try {
            val arClass = classLoader.loadClass("com.android.server.wm.ActivityRecord")
            val finishMethod = arClass.declaredMethods.firstOrNull {
                it.name == "finishIfPossible" && it.parameterCount == 5
            } ?: throw NoSuchMethodException("ActivityRecord.finishIfPossible(5) not found")

            val packageNameField = findField(arClass, "packageName")
            val componentField = findField(arClass, "mActivityComponent")
            val userIdField = findField(arClass, "mUserId")

            hookWithId(finishMethod, "share_delete_activity_finish") { chain ->
                val result = chain.proceed()
                if (activeTaskCount.get() == 0) return@hookWithId result
                // FINISH_RESULT_CANCELLED == 0; only track actual finish transitions.
                if ((result as? Int) == 0) return@hookWithId result

                val ar = chain.thisObject ?: return@hookWithId result
                val pkg = packageNameField.get(ar) as? String
                if (pkg.isNullOrBlank()) return@hookWithId result
                val comp = componentField.get(ar) as? ComponentName
                val uid = userIdField.getInt(ar)
                stateHandler?.post {
                    onActivityFinished(classLoader, pkg, comp?.className.orEmpty(), uid)
                }
                result
            }
            logger.info("Hooked ActivityRecord.finishIfPossible for share-delete")
        } catch (t: Throwable) {
            logger.error("Failed hooking ActivityRecord.finishIfPossible", t)
        }
    }

    private fun scheduleForegroundEvaluation(classLoader: ClassLoader, reason: String) {
        val handler = stateHandler ?: return
        handler.post {
            evaluateForegroundState(classLoader, reason)
        }
    }

    private fun registerBroadcastBridge(classLoader: ClassLoader) {
        if (bridgeRegistered) return
        Thread({
            var lastError: Throwable? = null
            for (attempt in 1..BRIDGE_REGISTER_MAX_ATTEMPTS) {
                try {
                    if (registerReceiverInternal(classLoader)) return@Thread
                } catch (t: Throwable) {
                    lastError = (t as? InvocationTargetException)?.cause ?: t
                }
                try {
                    Thread.sleep(BRIDGE_REGISTER_RETRY_INTERVAL_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
            logger.error(
                "Share-delete bridge registration failed after $BRIDGE_REGISTER_MAX_ATTEMPTS attempts",
                lastError
            )
        }, "ztool-share-delete-bridge").start()
    }

    private fun registerReceiverInternal(classLoader: ClassLoader): Boolean {
        val systemContext = resolveSystemContext(classLoader) ?: return false
        synchronized(initLock) {
            if (bridgeRegistered) return true
            val filter = IntentFilter(ShareDeleteScreenshotContract.ACTION_SCHEDULE_DELETE)
            val receiver = ScheduleDeleteReceiver(classLoader)
            val handler = stateHandler
            val flags = if (Build.VERSION.SDK_INT >= 33) RECEIVER_EXPORTED else 0

            val registeredAsUser = runCatching {
                val allUser = UserHandle::class.java.getField("ALL").get(null) as UserHandle
                val method = systemContext.javaClass.getMethod(
                    "registerReceiverAsUser",
                    BroadcastReceiver::class.java,
                    UserHandle::class.java,
                    IntentFilter::class.java,
                    String::class.java,
                    Handler::class.java,
                    Int::class.javaPrimitiveType
                )
                method.invoke(systemContext, receiver, allUser, filter, null, handler, flags)
            }.isSuccess

            if (!registeredAsUser) {
                val registerMethod = systemContext.javaClass.getMethod(
                    "registerReceiver",
                    BroadcastReceiver::class.java,
                    IntentFilter::class.java,
                    Int::class.javaPrimitiveType
                )
                registerMethod.invoke(systemContext, receiver, filter, flags)
            }

            bridgeContext = systemContext
            bridgeRegistered = true
            logger.info("Share-delete broadcast bridge registered")
            return true
        }
    }

    private fun resolveSystemContext(classLoader: ClassLoader): Context? {
        return try {
            val atClass = classLoader.loadClass("android.app.ActivityThread")
            val current = atClass.getMethod("currentActivityThread").invoke(null) ?: return null
            atClass.getMethod("getSystemContext").invoke(current) as? Context
        } catch (t: Throwable) {
            logger.debug("resolveSystemContext failed: ${t.message}")
            null
        }
    }

    private inner class ScheduleDeleteReceiver(
        private val classLoader: ClassLoader
    ) : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent) {
            if (!isEnabled()) return
            val senderUid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                runCatching {
                    javaClass.getMethod("getSentFromUid").invoke(this) as Int
                }.getOrDefault(-1)
            } else {
                0
            }

            if (!isAllowedSender(senderUid, context)) {
                logger.warn(
                    "Rejected schedule-delete broadcast from untrusted uid=$senderUid, " +
                        "resolverAppId=$resolverAppId"
                )
                return
            }

            val uris = intent.getStringArrayListExtra(ShareDeleteScreenshotContract.EXTRA_URIS)
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val filePaths =
                intent.getStringArrayListExtra(ShareDeleteScreenshotContract.EXTRA_FILE_PATHS)
                    ?: ArrayList()
            val targetPackage =
                intent.getStringExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_PACKAGE)
            val targetClass =
                intent.getStringExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_CLASS).orEmpty()
            val targetUserId =
                intent.getIntExtra(ShareDeleteScreenshotContract.EXTRA_TARGET_USER_ID, 0)
            val sourceUserId =
                intent.getIntExtra(ShareDeleteScreenshotContract.EXTRA_SOURCE_USER_ID, 0)
            val createdAt = intent.getLongExtra(
                ShareDeleteScreenshotContract.EXTRA_TIMESTAMP_MS,
                SystemClock.elapsedRealtime()
            )

            if (uris.isEmpty() || targetPackage.isNullOrBlank()) {
                logger.warn("Ignored incomplete schedule-delete broadcast")
                return
            }

            val alignedPaths = List(uris.size) { index -> filePaths.getOrNull(index).orEmpty() }
            stateHandler?.post {
                enqueueTask(
                    classLoader = classLoader,
                    uris = uris,
                    filePaths = alignedPaths,
                    targetPackage = targetPackage,
                    targetClass = targetClass,
                    targetUserId = targetUserId,
                    sourceUserId = sourceUserId,
                    createdAt = createdAt
                )
            }
        }
    }

    private fun isAllowedSender(uid: Int, context: Context): Boolean {
        if (uid == 0 || uid == Process.SYSTEM_UID) return true
        if (uid < 0) return false
        val appId = uid % PER_USER_RANGE
        val cachedAppId = resolverAppId
        if (cachedAppId >= 0) {
            return appId == cachedAppId
        }
        val resolvedAppId = runCatching {
            context.packageManager
                .getApplicationInfo(ScopeKeys.ZUI_RESOLVER.packageName, 0)
                .uid % PER_USER_RANGE
        }.getOrDefault(-1)
        if (resolvedAppId >= 0) {
            resolverAppId = resolvedAppId
            return appId == resolvedAppId
        }
        return false
    }

    private fun enqueueTask(
        classLoader: ClassLoader,
        uris: List<String>,
        filePaths: List<String>,
        targetPackage: String,
        targetClass: String,
        targetUserId: Int,
        sourceUserId: Int,
        createdAt: Long
    ) {
        val uriSet = uris.toSet()
        val toRemove = pendingTasks.values.filter { existing ->
            existing.uris.any { it in uriSet }
        }
        for (stale in toRemove) {
            removeTask(stale)
        }

        val id = nextTaskId++
        val task = PendingDeleteTask(
            id = id,
            uris = uris,
            filePaths = filePaths,
            targetPackage = targetPackage,
            targetClass = targetClass,
            targetUserId = targetUserId,
            sourceUserId = sourceUserId,
            createdAtElapsedMs = createdAt,
            state = TaskState.WAITING_TARGET_ENTER
        )
        pendingTasks[id] = task
        activeTaskCount.set(pendingTasks.size)

        val ttlRunnable = Runnable {
            if (pendingTasks.containsKey(task.id)) {
                logger.warn("Expired pending delete task#${task.id} for ${task.targetPackage}")
                removeTask(task)
            }
        }
        task.ttlRunnable = ttlRunnable
        stateHandler?.postDelayed(ttlRunnable, MAX_TASK_TTL_MS)

        val topPkg = queryTopForegroundPackage(classLoader)
        if (topPkg == targetPackage) {
            task.state = TaskState.TARGET_ACTIVE
        } else {
            val enterTimeoutRunnable = Runnable {
                if (pendingTasks.containsKey(task.id) &&
                    task.state == TaskState.WAITING_TARGET_ENTER
                ) {
                    logger.debug(
                        "Target ${task.targetPackage} never entered foreground within " +
                            "${ENTER_TIMEOUT_MS}ms; cancelling task#${task.id}"
                    )
                    removeTask(task)
                }
            }
            task.enterTimeoutRunnable = enterTimeoutRunnable
            stateHandler?.postDelayed(enterTimeoutRunnable, ENTER_TIMEOUT_MS)
        }

        logger.info(
            "Enqueued share-delete task#${task.id}: target=$targetPackage, " +
                "state=${task.state}, topPkg=$topPkg, uris=${uris.size}"
        )
    }

    private fun evaluateForegroundState(classLoader: ClassLoader, reason: String) {
        if (pendingTasks.isEmpty()) return
        val topPkg = queryTopForegroundPackage(classLoader) ?: return

        val snapshot = pendingTasks.values.toList()
        for (task in snapshot) {
            if (!pendingTasks.containsKey(task.id)) continue
            when (task.state) {
                TaskState.WAITING_TARGET_ENTER -> {
                    if (topPkg == task.targetPackage) {
                        cancelEnterTimeout(task)
                        task.state = TaskState.TARGET_ACTIVE
                        logger.debug(
                            "Task#${task.id} target entered foreground ($reason): ${task.targetPackage}"
                        )
                    }
                }
                TaskState.TARGET_ACTIVE -> {
                    if (topPkg != task.targetPackage && !isTransientOverlayPackage(topPkg)) {
                        armConfirmDelete(classLoader, task, "fg_left:$reason->$topPkg")
                    }
                }
                TaskState.PENDING_CONFIRM_DELETE -> {
                    if (topPkg == task.targetPackage) {
                        cancelConfirm(task)
                        task.state = TaskState.TARGET_ACTIVE
                        logger.debug(
                            "Task#${task.id} target returned to foreground ($reason); cancelled confirm"
                        )
                    }
                }
            }
        }
    }

    private fun onActivityFinished(
        classLoader: ClassLoader,
        finishedPkg: String,
        finishedClass: String,
        finishedUserId: Int
    ) {
        if (pendingTasks.isEmpty()) return
        val snapshot = pendingTasks.values.toList()
        for (task in snapshot) {
            if (!pendingTasks.containsKey(task.id)) continue
            if (task.targetPackage != finishedPkg) continue
            if (task.state == TaskState.WAITING_TARGET_ENTER ||
                task.state == TaskState.TARGET_ACTIVE
            ) {
                cancelEnterTimeout(task)
                armConfirmDelete(
                    classLoader,
                    task,
                    "activity_finish:$finishedClass(user=$finishedUserId)"
                )
            }
        }
    }

    private fun armConfirmDelete(classLoader: ClassLoader, task: PendingDeleteTask, reason: String) {
        cancelConfirm(task)
        task.state = TaskState.PENDING_CONFIRM_DELETE
        val confirmRunnable = Runnable {
            if (!pendingTasks.containsKey(task.id)) return@Runnable
            val topPkg = queryTopForegroundPackage(classLoader)
            if (topPkg == task.targetPackage || isTransientOverlayPackage(topPkg)) {
                task.state = TaskState.TARGET_ACTIVE
                task.confirmRunnable = null
                logger.debug(
                    "Task#${task.id} confirm aborted ($reason); topPkg=$topPkg still active"
                )
                return@Runnable
            }
            removeTask(task)
            logger.info(
                "Confirmed share-delete task#${task.id} ($reason, topPkg=$topPkg); " +
                    "deleting ${task.uris.size} URI(s)"
            )
            ioExecutor?.execute {
                executeDeleteTask(task)
            }
        }
        task.confirmRunnable = confirmRunnable
        stateHandler?.postDelayed(confirmRunnable, CONFIRM_DELAY_MS)
        logger.debug("Armed confirm timer (${CONFIRM_DELAY_MS}ms) for task#${task.id}: $reason")
    }

    private fun cancelEnterTimeout(task: PendingDeleteTask) {
        task.enterTimeoutRunnable?.let { stateHandler?.removeCallbacks(it) }
        task.enterTimeoutRunnable = null
    }

    private fun cancelConfirm(task: PendingDeleteTask) {
        task.confirmRunnable?.let { stateHandler?.removeCallbacks(it) }
        task.confirmRunnable = null
    }

    private fun removeTask(task: PendingDeleteTask) {
        cancelEnterTimeout(task)
        cancelConfirm(task)
        task.ttlRunnable?.let { stateHandler?.removeCallbacks(it) }
        task.ttlRunnable = null
        pendingTasks.remove(task.id)
        activeTaskCount.set(pendingTasks.size)
    }

    private fun isTransientOverlayPackage(pkg: String?): Boolean {
        return pkg == ScopeKeys.ZUI_RESOLVER.packageName ||
            pkg == ScopeKeys.PERMISSION_CONTROLLER.packageName
    }

    private fun queryTopForegroundPackage(classLoader: ClassLoader): String? {
        return try {
            val handles = resolveAtmsHandles(classLoader)
            synchronized(handles.globalLock) {
                val focusedTask = handles.getTopDisplayFocusedRootTask.invoke(
                    handles.rootWindowContainer
                )
                val topActivity = if (focusedTask != null) {
                    handles.taskTopRunningActivity.invoke(focusedTask)
                } else {
                    null
                } ?: handles.rwcTopRunningActivity.invoke(handles.rootWindowContainer)
                topActivity?.let { handles.arPackageNameField.get(it) as? String }
            }
        } catch (t: Throwable) {
            logger.debug("queryTopForegroundPackage failed: ${t.message}")
            null
        }
    }

    private fun resolveAtmsHandles(classLoader: ClassLoader): AtmsHandles {
        atmsHandlesCache?.let { cached ->
            if (cached.taskClassLoader === classLoader) return cached
        }
        val atms = resolveAtms(classLoader)
        val atmsClass = atms.javaClass
        val globalLock = findField(atmsClass, "mGlobalLock").get(atms)
            ?: error("ATMS.mGlobalLock is null")
        val rwc = findField(atmsClass, "mRootWindowContainer").get(atms)
            ?: error("ATMS.mRootWindowContainer is null")
        val rwcClass = classLoader.loadClass("com.android.server.wm.RootWindowContainer")
        val taskClass = classLoader.loadClass("com.android.server.wm.Task")
        val arClass = classLoader.loadClass("com.android.server.wm.ActivityRecord")

        val handles = AtmsHandles(
            taskClassLoader = classLoader,
            globalLock = globalLock,
            rootWindowContainer = rwc,
            getTopDisplayFocusedRootTask = findMethod(rwcClass, "getTopDisplayFocusedRootTask"),
            rwcTopRunningActivity = findMethod(rwcClass, "topRunningActivity"),
            taskTopRunningActivity = findMethod(taskClass, "topRunningActivity"),
            arPackageNameField = findField(arClass, "packageName")
        )
        atmsHandlesCache = handles
        return handles
    }

    private fun resolveAtms(classLoader: ClassLoader): Any {
        val atmsClass = classLoader.loadClass("com.android.server.wm.ActivityTaskManagerService")
        return try {
            val getInstance = atmsClass.getDeclaredMethod("getInstance")
            getInstance.isAccessible = true
            getInstance.invoke(null)
        } catch (_: Throwable) {
            val localServicesClass = classLoader.loadClass("com.android.server.LocalServices")
            val internalClass =
                classLoader.loadClass("com.android.server.wm.ActivityTaskManagerInternal")
            val getService = localServicesClass.getDeclaredMethod("getService", Class::class.java)
            val internal = getService.invoke(null, internalClass)
                ?: error("ActivityTaskManagerInternal not in LocalServices")
            for (cls in generateSequence(internal.javaClass) { it.superclass }) {
                for (field in cls.declaredFields) {
                    if (!Modifier.isStatic(field.modifiers)) {
                        try {
                            field.isAccessible = true
                            val value = field.get(internal)
                            if (value != null && value.javaClass.name == atmsClass.name) {
                                return value
                            }
                        } catch (_: Throwable) {}
                    }
                }
            }
            error("No ATMS reference found on ${internal.javaClass.name}")
        }
    }

    private fun executeDeleteTask(task: PendingDeleteTask) {
        val systemContext = bridgeContext ?: return
        val identityToken = Binder.clearCallingIdentity()
        try {
            val userHandle = createUserHandle(task.sourceUserId)
            val userContext = createUserContext(systemContext, userHandle)
            val resolver = userContext.contentResolver

            var trashedCount = 0
            val methodSummary = ArrayList<String>(task.uris.size)
            for (i in task.uris.indices) {
                val rawUri = runCatching { Uri.parse(task.uris[i]) }.getOrNull() ?: continue
                val normalizedUri = normalizeUriAuthority(rawUri)
                var filePath = task.filePaths.getOrNull(i).orEmpty()
                if (filePath.isBlank()) {
                    filePath = queryDataPath(resolver, normalizedUri).orEmpty()
                }

                var method = "failed"
                var trashed = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (trashViaMediaStore(resolver, normalizedUri) > 0) {
                        trashed = true
                        method = "mediastore"
                    } else if (filePath.isNotBlank()) {
                        val resolvedUri = queryMediaUriByPath(resolver, filePath)
                        if (resolvedUri != null && trashViaMediaStore(resolver, resolvedUri) > 0) {
                            trashed = true
                            method = "mediastore_by_path"
                        }
                    }
                }

                var trashedPath: String? = null
                if (!trashed && filePath.isNotBlank()) {
                    trashedPath = trashViaFileRename(filePath)
                    if (trashedPath != null) {
                        trashed = true
                        method = "file_rename"
                    }
                }

                if (trashed) {
                    trashedCount++
                }
                methodSummary.add(method)
                refreshMediaStore(userContext, resolver, normalizedUri, filePath, trashedPath)
            }

            logger.info(
                "Share-delete task#${task.id} completed: trashed=$trashedCount/${task.uris.size}, " +
                    "methods=$methodSummary, target=${task.targetPackage}"
            )
        } catch (t: Throwable) {
            logger.error("Share-delete task#${task.id} execution failed", t)
        } finally {
            Binder.restoreCallingIdentity(identityToken)
        }
    }

    private fun createUserHandle(userId: Int): UserHandle {
        return runCatching {
            UserHandle::class.java
                .getMethod("of", Int::class.javaPrimitiveType)
                .invoke(null, userId) as UserHandle
        }.getOrElse {
            UserHandle.getUserHandleForUid(userId * PER_USER_RANGE)
        }
    }

    private fun createUserContext(systemContext: Context, userHandle: UserHandle): Context {
        return runCatching {
            systemContext.javaClass
                .getMethod("createContextAsUser", UserHandle::class.java, Int::class.javaPrimitiveType)
                .invoke(systemContext, userHandle, 0) as? Context
        }.getOrNull() ?: systemContext
    }

    private fun normalizeUriAuthority(uri: Uri): Uri {
        val authority = uri.authority ?: return uri
        val atIdx = authority.indexOf('@')
        if (atIdx < 0) return uri
        val cleanAuthority = authority.substring(atIdx + 1)
        return uri.buildUpon().authority(cleanAuthority).build()
    }

    private fun queryDataPath(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun queryMediaUriByPath(resolver: ContentResolver, filePath: String): Uri? {
        return runCatching {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                "${MediaStore.MediaColumns.DATA}=?",
                arrayOf(filePath),
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        c.getLong(0).toString()
                    )
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun trashViaMediaStore(resolver: ContentResolver, uri: Uri): Int {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_TRASHED, 1)
            }
            resolver.update(uri, values, null, null)
        } catch (t: Throwable) {
            logger.warn("MediaStore trash update failed for $uri: ${t.javaClass.simpleName}: ${t.message}")
            0
        }
    }

    private fun trashViaFileRename(filePath: String): String? {
        return try {
            val srcFile = File(filePath)
            if (!srcFile.exists() || srcFile.name.startsWith(".trashed-")) {
                return null
            }
            val parent = srcFile.parentFile ?: return null
            val expiresSec = System.currentTimeMillis() / 1000L + TRASH_RETENTION_SECONDS
            val trashedFile = File(parent, ".trashed-$expiresSec-${srcFile.name}")
            if (srcFile.renameTo(trashedFile)) {
                trashedFile.absolutePath
            } else {
                logger.warn("File.renameTo failed: $filePath -> ${trashedFile.absolutePath}")
                null
            }
        } catch (t: Throwable) {
            logger.warn("File trash rename failed for $filePath: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    private fun refreshMediaStore(
        context: Context,
        resolver: ContentResolver,
        uri: Uri,
        filePath: String,
        trashedPath: String?
    ) {
        try { resolver.notifyChange(uri, null) } catch (_: Throwable) {}
        try { resolver.notifyChange(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null) } catch (_: Throwable) {}
        val scanPaths = listOfNotNull(
            filePath.takeIf { it.isNotBlank() },
            trashedPath?.takeIf { it.isNotBlank() }
        ).distinct()
        if (scanPaths.isNotEmpty()) {
            try {
                MediaScannerConnection.scanFile(
                    context,
                    scanPaths.toTypedArray(),
                    null
                ) { path, scannedUri ->
                    logger.debug("MediaScanner refreshed: path=$path uri=$scannedUri")
                }
            } catch (_: Throwable) {}
        }
    }

    companion object {
        private const val RECEIVER_EXPORTED = 0x2
        private const val PER_USER_RANGE = 100000
        private const val TRASH_RETENTION_SECONDS = 30L * 24 * 60 * 60
        private const val CONFIRM_DELAY_MS = 2500L
        private const val ENTER_TIMEOUT_MS = 15_000L
        private const val MAX_TASK_TTL_MS = 10 * 60 * 1000L
        private const val BRIDGE_REGISTER_MAX_ATTEMPTS = 120
        private const val BRIDGE_REGISTER_RETRY_INTERVAL_MS = 500L

        private val initLock = Any()
        private val activeTaskCount = AtomicInteger(0)
        private val pendingTasks = LinkedHashMap<Long, PendingDeleteTask>()
        private var nextTaskId = 1L

        @Volatile private var bridgeRegistered = false
        @Volatile private var bridgeContext: Context? = null
        @Volatile private var resolverAppId = -1
        @Volatile private var atmsHandlesCache: AtmsHandles? = null
        private var stateHandler: Handler? = null
        private var ioExecutor: ExecutorService? = null
    }
}
