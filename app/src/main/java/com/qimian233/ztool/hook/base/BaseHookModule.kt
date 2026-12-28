package com.qimian233.ztool.hook.base

import android.content.SharedPreferences
import android.util.Log
import com.qimian233.ztool.BuildConfig
import com.qimian233.ztool.data.health.HookErrorRecord
import com.qimian233.ztool.data.health.HookRecordKey
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.FloatKey
import com.qimian233.ztool.data.keys.IntKey
import com.qimian233.ztool.data.keys.LogLevel
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.StringKey
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedInterface.ExceptionMode
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Executable
import java.lang.reflect.Field
import java.lang.reflect.Method

/** Outcome of one [BaseHookModule] initialization pass for health self-check reporting. */
internal sealed interface HookInitOutcome {
    data object Skipped : HookInitOutcome
    data class Healthy(val key: HookRecordKey) : HookInitOutcome
    data class Failed(val record: HookErrorRecord) : HookInitOutcome
}

/**
 * Base class for all libxposed Hook modules; extend [AppHookModule] or [SystemHookModule].
 * Passing [moduleKey] and [targetScopes] derives [getModuleName], [getTargetPackages], and
 * default-aware [isEnabled] automatically.
 */
// See docs/hook/libxposed_guide_ztool_ver.md for priority, exceptionMode, and hot-reload rules.
abstract class BaseHookModule(
    protected val moduleKey: BoolKey? = null,
    vararg targetScopes: Scope
) {
    private val defaultTargetPackages: Array<String> =
        Array(targetScopes.size) { targetScopes[it].packageName }

    protected lateinit var xposed: XposedInterface

    protected var logger: ModuleLog = ModuleLog("", null)

    @Volatile
    private var activeInitCapture: InitCapture? = null

    @Volatile
    private var hasReportedFailureInProcess: Boolean = false

    open fun getModuleName(): String =
        moduleKey?.name
            ?: error("${javaClass.name} must pass moduleKey or override getModuleName()")

    open fun getTargetPackages(): Array<out String> =
        if (defaultTargetPackages.isNotEmpty()) {
            defaultTargetPackages
        } else {
            error("${javaClass.name} must pass targetScopes or override getTargetPackages()")
        }

    @Throws(Throwable::class)
    open fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) = Unit

    open fun setXposedInterface(xposed: XposedInterface) {
        this.xposed = xposed
        this.logger = ModuleLog(getModuleName(), xposed)
    }

    /** Whether to run when a target package loads as a secondary package in another process. */
    protected open val allowSecondaryPackage: Boolean = false

    open fun supportsPackage(packageName: String?): Boolean {
        for (target in getTargetPackages()) {
            if (target == packageName) {
                return true
            }
        }
        return false
    }

    open fun isEnabled(): Boolean {
        val moduleName = getModuleName()
        if (moduleName == PreferenceKeys.TEST_HOOK.name) return true
        val defaultEnabled = moduleKey?.default
            ?: PreferenceKeys.findBooleanKey(moduleName)?.default
            ?: false
        return try {
            xposed.getRemotePreferences(PREFS_NAME).getBoolean(moduleName, defaultEnabled)
        } catch (_: Throwable) {
            false
        }
    }

    @Throws(Throwable::class)
    open fun handleSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) = Unit

    internal fun safeHandleLoadPackage(
        param: XposedModuleInterface.PackageLoadedParam,
        processName: String
    ): HookInitOutcome {
        if (!param.isFirstPackage && !allowSecondaryPackage) return HookInitOutcome.Skipped
        val packageName = param.packageName
        if (!supportsPackage(packageName)) return HookInitOutcome.Skipped
        if (!isEnabled()) {
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) Log.d(TAG, "module disabled: " + getModuleName())
            return HookInitOutcome.Skipped
        }
        return executeCapturedInit(
            processName = processName.ifBlank { packageName },
            packageName = packageName,
            stage = HookErrorRecord.STAGE_INIT
        ) {
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) {
                Log.d(TAG, "Executing hook module: " + getModuleName() + " for package: " + packageName)
            }
            handleLoadPackage(param)
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) {
                Log.d(TAG, "Hook module executed successfully: " + getModuleName())
            }
        }
    }

    internal fun safeHandleSystemServerStarting(
        param: XposedModuleInterface.SystemServerStartingParam,
        processName: String
    ): HookInitOutcome {
        val sysPackage = ScopeKeys.SYSTEM_SERVER.packageName
        if (!supportsPackage(sysPackage)) return HookInitOutcome.Skipped
        if (!isEnabled()) {
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) {
                Log.d(TAG, "module disabled for system server: " + getModuleName())
            }
            return HookInitOutcome.Skipped
        }
        return executeCapturedInit(
            processName = processName.ifBlank { SYSTEM_SERVER_PROCESS },
            packageName = sysPackage,
            stage = HookErrorRecord.STAGE_SYSTEM_SERVER_INIT
        ) {
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) {
                Log.d(TAG, "Executing system server hook module: " + getModuleName())
            }
            handleSystemServerStarting(param)
            if (ModuleLog.shouldLog(LogLevel.DEBUG)) {
                Log.d(TAG, "System server hook module executed successfully: " + getModuleName())
            }
        }
    }

    private inline fun executeCapturedInit(
        processName: String,
        packageName: String,
        stage: String,
        block: () -> Unit
    ): HookInitOutcome {
        val capture = InitCapture()
        val previousCapture = activeInitCapture
        val previousSink = logger.errorSink
        activeInitCapture = capture
        logger.errorSink = { msg, t, syntheticStack ->
            capture.recordError(msg, t, syntheticStack)
        }
        try {
            block()
        } catch (t: Throwable) {
            Log.e(TAG, "Error in hook module (${stage}): " + getModuleName(), t)
            logger.errorSink = null
            try { logger.logUncaughtErrorWithoutSink("Unhandled exception in $stage", t) } catch (_: Throwable) {}
            capture.recordUncaught(t)
        } finally {
            logger.errorSink = previousSink
            activeInitCapture = previousCapture
        }

        val moduleName = getModuleName()
        val recordKey = HookRecordKey(
            moduleKey = moduleName,
            hookClass = javaClass.name,
            processName = processName
        )
        if (capture.errors.isNotEmpty()) {
            hasReportedFailureInProcess = true
            return HookInitOutcome.Failed(
                capture.toErrorRecord(
                    key = recordKey,
                    packageName = packageName,
                    stage = stage
                )
            )
        }
        if (hasReportedFailureInProcess && capture.hookCount == 0) {
            return HookInitOutcome.Skipped
        }
        hasReportedFailureInProcess = false
        return HookInitOutcome.Healthy(recordKey)
    }

    /** Number of hooks installed via [hookWithId] during the active initialization pass. */
    protected val currentInitHookCount: Int
        get() = activeInitCapture?.hookCount ?: 0

    /** Installs a hook carrying a stable per-scope [id] for atomic hot-reload replacement. */
    protected open fun hookWithId(
        target: Executable,
        id: String,
        hooker: Hooker
    ): XposedInterface.HookHandle = hookWithId(
        target,
        id,
        XposedInterface.PRIORITY_DEFAULT,
        ExceptionMode.DEFAULT,
        hooker
    )

    /** Installs a hook carrying a stable per-scope [id] and explicit interceptor [priority]. */
    protected open fun hookWithId(
        target: Executable,
        id: String,
        priority: Int,
        hooker: Hooker
    ): XposedInterface.HookHandle = hookWithId(target, id, priority, ExceptionMode.DEFAULT, hooker)

    /** Installs a hook with explicit [id], [priority], and [exceptionMode]. */
    protected open fun hookWithId(
        target: Executable,
        id: String,
        priority: Int,
        exceptionMode: ExceptionMode,
        hooker: Hooker
    ): XposedInterface.HookHandle {
        val handle = if (xposed.apiVersion >= XposedInterface.API_102) {
            xposed.hook(target).setId(id).setPriority(priority).setExceptionMode(exceptionMode).intercept(hooker)
        } else {
            xposed.hook(target).setPriority(priority).setExceptionMode(exceptionMode).intercept(hooker)
        }
        activeInitCapture?.hookCount?.let { activeInitCapture?.hookCount = it + 1 }
        return handle
    }

    /** Walks the superclass chain from [startClass] to find and unlock field [name]. */
    @Throws(NoSuchFieldException::class)
    protected open fun findField(startClass: Class<*>?, name: String): Field =
        HookReflectionHelper.findField(startClass, name)

    /** Walks the superclass chain from [startClass] to find and unlock method [name]. */
    @Throws(NoSuchMethodException::class)
    protected open fun findMethod(
        startClass: Class<*>?,
        name: String,
        vararg parameterTypes: Class<*>?
    ): Method = HookReflectionHelper.findMethod(startClass, name, *parameterTypes)

    /** Read-only remote `xposed_module_config` SharedPreferences handle. */
    open val remotePreferences: SharedPreferences
        get() = xposed.getRemotePreferences(PREFS_NAME)

    protected fun readPref(key: BoolKey): Boolean =
        remotePreferences.getBoolean(key.name, key.default)

    protected fun readPref(key: IntKey): Int =
        remotePreferences.getInt(key.name, key.default)

    protected fun readPref(key: FloatKey): Float =
        remotePreferences.getFloat(key.name, key.default)

    protected fun readPref(key: StringKey): String =
        remotePreferences.getString(key.name, key.default) ?: key.default

    private class CapturedInitError(
        val message: String,
        val throwable: Throwable?,
        val callSiteStack: String?
    )

    private class InitCapture {
        var hookCount: Int = 0
        val errors = ArrayList<CapturedInitError>(2)

        fun recordError(msg: String, t: Throwable?, callSiteStack: String?) {
            if (errors.size >= MAX_CAPTURED_ERRORS) return
            errors.add(CapturedInitError(msg, t, callSiteStack))
        }

        fun recordUncaught(t: Throwable) {
            if (errors.any { it.throwable === t }) return
            val label = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            errors.add(CapturedInitError("Unhandled exception: $label", t, null))
        }

        fun toErrorRecord(
            key: HookRecordKey,
            packageName: String,
            stage: String
        ): HookErrorRecord {
            val primary = errors.first()
            val firstThrowable = errors.firstNotNullOfOrNull { it.throwable }
            val exceptionClass = when {
                firstThrowable != null -> firstThrowable.javaClass.name
                hookCount > 0 -> "PartialHookInitError"
                else -> "HookInitError"
            }
            val baseMessage = primary.message.ifBlank {
                firstThrowable?.message?.takeIf { it.isNotBlank() } ?: exceptionClass
            }
            val summaryMessage = if (errors.size > 1) {
                "$baseMessage (+${errors.size - 1} more)"
            } else {
                baseMessage
            }
            val combinedStack = buildString {
                errors.forEachIndexed { index, item ->
                    if (index > 0) append("\n\n")
                    if (errors.size > 1) {
                        append('[').append(index + 1).append('/').append(errors.size).append("] ")
                    }
                    append(item.message)
                    val trace = when {
                        item.throwable != null -> runCatching {
                            Log.getStackTraceString(item.throwable).trimEnd()
                        }.getOrDefault(item.throwable.toString())
                        !item.callSiteStack.isNullOrBlank() -> item.callSiteStack
                        else -> ""
                    }
                    if (trace.isNotBlank()) {
                        append('\n').append(trace)
                    }
                }
            }
            return HookErrorRecord(
                moduleKey = key.moduleKey,
                hookClass = key.hookClass,
                processName = key.processName,
                packageName = packageName,
                stage = stage,
                timestamp = System.currentTimeMillis(),
                exceptionClass = exceptionClass,
                message = HookErrorRecord.truncate(summaryMessage, HookErrorRecord.MAX_MESSAGE_CHARS),
                stackTrace = HookErrorRecord.truncate(combinedStack, HookErrorRecord.MAX_STACK_TRACE_CHARS),
                installedHooks = hookCount,
                errorCount = errors.size,
                moduleVersionCode = BuildConfig.VERSION_CODE
            )
        }

        companion object {
            private const val MAX_CAPTURED_ERRORS = 8
        }
    }

    companion object {
        private const val TAG = "ZToolXposedModule"
        private const val SYSTEM_SERVER_PROCESS = "system_server"
    }

    @Suppress("PropertyName")
    protected val PREFS_NAME: String = "xposed_module_config"
}
