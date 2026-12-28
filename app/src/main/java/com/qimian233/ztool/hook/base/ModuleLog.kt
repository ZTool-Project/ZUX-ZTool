package com.qimian233.ztool.hook.base

import android.util.Log
import com.qimian233.ztool.data.keys.LogLevel
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.HookInit
import io.github.libxposed.api.XposedInterface

/**
 * Six-level threshold-gated logger for [BaseHookModule] subclasses.
 * Refreshes its global [LEVEL] from remote preferences at most once per second.
 */
class ModuleLog(
    private val moduleName: String,
    @Volatile var xposed: XposedInterface? = null
) {
    /** Optional initialization-phase sink invoked on [error] and [fatal] regardless of [LEVEL]. */
    @Volatile
    internal var errorSink: ((msg: String, t: Throwable?, callSiteStack: String?) -> Unit)? = null

    /** VERBOSE — lowest-priority diagnostics. */
    fun trace(msg: String) = log(LogLevel.TRACE, msg)

    /** DEBUG — verbose debugging info. */
    fun debug(msg: String) = log(LogLevel.DEBUG, msg)

    /** INFO — routine operational logs. */
    fun info(msg: String) = log(LogLevel.INFO, msg)

    /** WARN — warnings. */
    fun warn(msg: String) = log(LogLevel.WARN, msg)

    /** ERROR — logs [msg] and optional [t], notifying [errorSink] before threshold filtering. */
    fun error(msg: String, t: Throwable? = null) {
        notifyErrorSink(msg, t)
        val body = if (t != null) formatWithStack(msg, t) else "[$moduleName] $msg"
        log(LogLevel.ERROR, body)
    }

    /** FATAL — logs [msg] and optional [t], notifying [errorSink] before threshold filtering. */
    fun fatal(msg: String, t: Throwable? = null) {
        notifyErrorSink(msg, t)
        val body = if (t != null) formatWithStack(msg, t) else "[$moduleName] $msg"
        log(LogLevel.FATAL, body)
    }

    internal fun logUncaughtErrorWithoutSink(msg: String, t: Throwable) {
        val body = formatWithStack(msg, t)
        log(LogLevel.ERROR, body)
    }

    private fun notifyErrorSink(msg: String, t: Throwable?) {
        val sink = errorSink ?: return
        val syntheticStack = if (t == null) captureCallSiteStack() else null
        try { sink.invoke(msg, t, syntheticStack) } catch (_: Throwable) {}
    }

    private fun captureCallSiteStack(): String = runCatching {
        val frames = Thread.currentThread().stackTrace
        val sb = StringBuilder()
        var added = 0
        for (frame in frames) {
            val cls = frame.className
            if (cls == Thread::class.java.name ||
                cls.startsWith("dalvik.system.VMStack") ||
                cls == ModuleLog::class.java.name
            ) {
                continue
            }
            if (added > 0) sb.append('\n')
            sb.append("    at ").append(frame.toString())
            added++
            if (added >= 16) break
        }
        sb.toString()
    }.getOrDefault("")

    private fun log(level: LogLevel, msg: String) {
        refreshLogLevel()
        if (LEVEL.priority > level.priority) return
        xposed?.log(level.priority, TAG, "[$moduleName] $msg")
    }

    private fun formatWithStack(msg: String, t: Throwable): String {
        val sb = StringBuilder("[$moduleName] $msg\n")
        val lines = Log.getStackTraceString(t).split("\n")
        if (shouldLog(LogLevel.DEBUG)) {
            val max = minOf(lines.size, 10)
            for (i in 0 until max) {
                if (i > 0) sb.append("\n")
                sb.append(lines[i])
            }
        } else if (lines.isNotEmpty()) {
            sb.append(lines[0]).append("\n")
        }
        return sb.toString()
    }

    companion object {
        private const val TAG = "ZToolXposedModule"
        private const val PREFS_NAME = "xposed_module_config"
        private const val LEVEL_REFRESH_INTERVAL_MS = 1000L

        /** Currently configured threshold level. */
        @Volatile
        var LEVEL: LogLevel = LogLevel.DEFAULT
            private set

        @Volatile
        private var lastLevelRefreshTime: Long = 0L

        /** Refreshes [LEVEL] from remote preferences, throttled by [LEVEL_REFRESH_INTERVAL_MS]. */
        fun refreshLogLevel() {
            val now = System.currentTimeMillis()
            if (now - lastLevelRefreshTime < LEVEL_REFRESH_INTERVAL_MS) return
            synchronized(this) {
                if (now - lastLevelRefreshTime >= LEVEL_REFRESH_INTERVAL_MS) {
                    lastLevelRefreshTime = now
                    readConfiguredLevel()?.let { LEVEL = it }
                }
            }
        }

        /** Whether a call at [level] passes the currently configured threshold. */
        fun shouldLog(level: LogLevel): Boolean {
            refreshLogLevel()
            return LEVEL.priority <= level.priority
        }

        private fun readConfiguredLevel(): LogLevel? {
            return try {
                val xi = HookInit.getXposedInterface()
                xi?.getRemotePreferences(PREFS_NAME)
                    ?.getInt(PreferenceKeys.LOG_LEVEL.name, LogLevel.DEFAULT.priority)
                    ?.let(LogLevel::fromPriority)
            } catch (_: Throwable) {
                null
            }
        }
    }
}
