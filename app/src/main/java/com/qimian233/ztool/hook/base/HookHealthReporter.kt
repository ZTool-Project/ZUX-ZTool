package com.qimian233.ztool.hook.base

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.qimian233.ztool.BuildConfig
import com.qimian233.ztool.data.health.HookErrorRecord
import com.qimian233.ztool.data.health.HookHealthBatchPayload
import com.qimian233.ztool.data.health.HookRecordKey
import com.qimian233.ztool.provider.HookHealthProvider
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit

/**
 * Batched, non-blocking health reporter running inside hooked host processes.
 * Buffers latest outcomes per [HookRecordKey] and retries across early boot / Direct Boot.
 */
internal object HookHealthReporter {
    private const val TAG = "ZToolHookHealth"
    private const val MAX_PENDING_KEYS = 256
    private const val CHUNK_SIZE = 32
    private val RETRY_DELAYS_MS = longArrayOf(
        500L,
        2_000L,
        6_000L,
        15_000L,
        30_000L,
        60_000L,
        120_000L,
        300_000L
    )

    private sealed interface PendingEntry {
        val sequence: Long
        data class Upsert(val record: HookErrorRecord, override val sequence: Long) : PendingEntry
        data class Clear(val key: HookRecordKey, override val sequence: Long) : PendingEntry
    }

    private val lock = Any()
    private val pending = LinkedHashMap<HookRecordKey, PendingEntry>()
    private var nextSequence: Long = 1L
    private var retryAttempt: Int = 0
    private var allowSystemContext: Boolean = false
    private var scheduledFlush: ScheduledFuture<*>? = null
    private var executor: ScheduledThreadPoolExecutor? = null

    @Volatile
    private var shutDown: Boolean = false

    /** Resolves the current process name safely across API 27+ and `system_server`. */
    fun resolveProcessName(fallback: String = ""): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val name = runCatching { Application.getProcessName() }.getOrNull()
            if (!name.isNullOrBlank()) return name
        }
        val reflected = runCatching {
            @SuppressLint("PrivateApi")
            val atClass = Class.forName("android.app.ActivityThread")
            atClass.getDeclaredMethod("currentProcessName").invoke(null) as? String
        }.getOrNull()
        return reflected?.takeIf { it.isNotBlank() } ?: fallback
    }

    /** Enqueues a batch of [outcomes] for asynchronous IPC delivery to [HookHealthProvider]. */
    fun enqueue(outcomes: List<HookInitOutcome>, isSystemServer: Boolean) {
        if (shutDown || outcomes.isEmpty()) return
        try {
            var addedAny = false
            synchronized(lock) {
                if (shutDown) return
                if (isSystemServer) {
                    allowSystemContext = true
                }
                for (outcome in outcomes) {
                    when (outcome) {
                        HookInitOutcome.Skipped -> continue
                        is HookInitOutcome.Healthy -> {
                            if (outcome.key.processName.startsWith(BuildConfig.APPLICATION_ID)) continue
                            putBoundedLocked(
                                outcome.key,
                                PendingEntry.Clear(outcome.key, nextSequence++)
                            )
                            addedAny = true
                        }
                        is HookInitOutcome.Failed -> {
                            if (outcome.record.processName.startsWith(BuildConfig.APPLICATION_ID)) continue
                            putBoundedLocked(
                                outcome.record.key,
                                PendingEntry.Upsert(outcome.record, nextSequence++)
                            )
                            addedAny = true
                        }
                    }
                }
                if (!addedAny) return
                retryAttempt = 0
            }

            if (!isSystemServer && resolveCurrentApplication() == null) {
                val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull()
                if (mainLooper != null) {
                    val posted = runCatching {
                        Handler(mainLooper).post { scheduleFlush(0L) }
                    }.getOrDefault(false)
                    if (posted) return
                }
            }
            scheduleFlush(if (isSystemServer) RETRY_DELAYS_MS[0] else 0L)
        } catch (_: Throwable) {
            // Reporter failures must never affect hook initialization.
        }
    }

    /** Stops background worker threads before LSPosed hot-reloads a new module generation. */
    fun shutdown() {
        val execToStop: ScheduledThreadPoolExecutor?
        synchronized(lock) {
            shutDown = true
            scheduledFlush?.cancel(false)
            scheduledFlush = null
            pending.clear()
            execToStop = executor
            executor = null
        }
        try { execToStop?.shutdownNow() } catch (_: Throwable) {}
    }

    private fun putBoundedLocked(key: HookRecordKey, entry: PendingEntry) {
        pending.remove(key)
        if (pending.size >= MAX_PENDING_KEYS) {
            val eldestKey = pending.entries.firstOrNull()?.key
            if (eldestKey != null) {
                pending.remove(eldestKey)
            }
        }
        pending[key] = entry
    }

    private fun scheduleFlush(delayMs: Long) {
        if (shutDown) return
        synchronized(lock) {
            if (shutDown || pending.isEmpty()) return
            if (delayMs == 0L) {
                scheduledFlush?.cancel(false)
                scheduledFlush = null
            } else if (scheduledFlush?.isDone == false) {
                return
            }
            val pool = getOrCreateExecutorLocked()
            scheduledFlush = runCatching {
                pool.schedule({ flushWorker() }, delayMs, TimeUnit.MILLISECONDS)
            }.getOrNull()
        }
    }

    private fun getOrCreateExecutorLocked(): ScheduledThreadPoolExecutor {
        executor?.let { return it }
        val factory = ThreadFactory { runnable ->
            Thread(runnable, "ztool-health-reporter").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
                contextClassLoader = null
            }
        }
        return ScheduledThreadPoolExecutor(1, factory).apply {
            setKeepAliveTime(5L, TimeUnit.SECONDS)
            allowCoreThreadTimeOut(true)
            executeExistingDelayedTasksAfterShutdownPolicy = false
            removeOnCancelPolicy = true
        }.also { executor = it }
    }

    private fun flushWorker() {
        try {
            val snapshot: List<Pair<HookRecordKey, PendingEntry>>
            val useSystemCtx: Boolean
            synchronized(lock) {
                scheduledFlush = null
                if (shutDown || pending.isEmpty()) return
                snapshot = pending.entries.map { it.key to it.value }
                useSystemCtx = allowSystemContext
            }

            val context = resolveHostContext(useSystemCtx)
            if (context == null) {
                scheduleNextRetry()
                return
            }

            val chunks = snapshot.chunked(CHUNK_SIZE)
            for (chunk in chunks) {
                if (shutDown) return
                val upserts = ArrayList<HookErrorRecord>()
                val clears = ArrayList<HookRecordKey>()
                for ((_, entry) in chunk) {
                    when (entry) {
                        is PendingEntry.Upsert -> upserts.add(entry.record)
                        is PendingEntry.Clear -> clears.add(entry.key)
                    }
                }
                val payload = HookHealthBatchPayload(upserts = upserts, clears = clears)
                val extras = Bundle().apply {
                    putString(HookHealthProvider.EXTRA_BATCH_JSON, payload.toJsonString())
                }
                val reply = runCatching {
                    context.contentResolver.call(
                        HookHealthProvider.URI,
                        HookHealthProvider.METHOD_REPORT_BATCH,
                        null,
                        extras
                    )
                }.getOrNull()
                val delivered = reply?.getBoolean(HookHealthProvider.KEY_OK, false) == true
                if (!delivered) {
                    scheduleNextRetry()
                    return
                }
                synchronized(lock) {
                    for ((key, sentEntry) in chunk) {
                        val current = pending[key]
                        if (current != null && current.sequence == sentEntry.sequence) {
                            pending.remove(key)
                        }
                    }
                }
            }

            synchronized(lock) {
                if (pending.isNotEmpty() && !shutDown) {
                    retryAttempt = 0
                    scheduleFlush(0L)
                }
            }
        } catch (t: Throwable) {
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, "Health report flush deferred: ${t.message}")
            }
            scheduleNextRetry()
        }
    }

    private fun scheduleNextRetry() {
        if (shutDown) return
        val delayMs: Long
        synchronized(lock) {
            if (shutDown || pending.isEmpty()) return
            if (retryAttempt >= RETRY_DELAYS_MS.size) {
                // Bounded retry budget exhausted (e.g. ZTool uninstalled or permanently disabled).
                return
            }
            delayMs = RETRY_DELAYS_MS[retryAttempt]
            retryAttempt++
        }
        scheduleFlush(delayMs)
    }

    private fun resolveHostContext(allowSystem: Boolean): Context? {
        resolveCurrentApplication()?.let { app ->
            return app.applicationContext ?: app
        }
        if (!allowSystem) return null
        return resolveSystemServerContext()
    }

    @SuppressLint("PrivateApi")
    private fun resolveCurrentApplication(): Application? = runCatching {
        val atClass = Class.forName("android.app.ActivityThread")
        atClass.getDeclaredMethod("currentApplication").invoke(null) as? Application
    }.getOrNull()

    @SuppressLint("PrivateApi")
    private fun resolveSystemServerContext(): Context? = runCatching {
        val atClass = Class.forName("android.app.ActivityThread")
        val activityThread = atClass.getDeclaredMethod("currentActivityThread").invoke(null)
            ?: return@runCatching null
        atClass.getDeclaredMethod("getSystemContext").invoke(activityThread) as? Context
    }.getOrNull()
}
