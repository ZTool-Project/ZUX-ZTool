package com.qimian233.ztool.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.qimian233.ztool.XposedServiceBridge
import com.qimian233.ztool.data.health.HookHealthBatchPayload
import com.qimian233.ztool.data.health.HookHealthStore
import com.qimian233.ztool.data.keys.ScopeKeys

/**
 * Restricted IPC endpoint receiving batched Hook initialization health reports.
 * Accepts calls only from system UID, self UID, static [ScopeKeys], or active LSPosed scopes.
 */
class HookHealthProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = context ?: throw IllegalStateException("Provider context unavailable")
        val callingUid = Binder.getCallingUid()
        if (!isAuthorizedCaller(ctx, callingUid)) {
            Log.w(TAG, "Rejected unauthorized caller uid=$callingUid for method=$method")
            throw SecurityException("Unauthorized caller uid=$callingUid")
        }

        return when (method) {
            METHOD_PING -> Bundle().apply {
                putBoolean(KEY_OK, true)
                putInt(KEY_CALLING_UID, callingUid)
            }

            METHOD_REPORT_BATCH -> {
                val rawJson = extras?.getString(EXTRA_BATCH_JSON) ?: arg.orEmpty()
                val payload = HookHealthBatchPayload.fromJsonString(rawJson)
                val activeCount = HookHealthStore.getInstance(ctx).applyBatch(payload)
                Bundle().apply {
                    putBoolean(KEY_OK, true)
                    putInt(KEY_ACTIVE_COUNT, activeCount)
                }
            }

            METHOD_CLEAR_ALL -> {
                if (callingUid != Process.myUid() && callingUid != Process.SYSTEM_UID) {
                    throw SecurityException("clear_all restricted to module or system UID")
                }
                HookHealthStore.getInstance(ctx).clearAll()
                Bundle().apply {
                    putBoolean(KEY_OK, true)
                    putInt(KEY_ACTIVE_COUNT, 0)
                }
            }

            else -> Bundle().apply {
                putBoolean(KEY_OK, false)
            }
        }
    }

    private fun isAuthorizedCaller(ctx: Context, callingUid: Int): Boolean {
        if (callingUid == Process.SYSTEM_UID || callingUid == Process.myUid()) {
            return true
        }
        val packages = runCatching {
            ctx.packageManager.getPackagesForUid(callingUid)
        }.getOrNull() ?: return false

        if (packages.any { ScopeKeys.findByPackage(it) != null }) {
            return true
        }
        val dynamicScopes = getDynamicScopePackages()
        return dynamicScopes.isNotEmpty() && packages.any { it in dynamicScopes }
    }

    private fun getDynamicScopePackages(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        val cached = cachedDynamicScopes
        if (cached != null && now - cachedDynamicScopesAtMs < DYNAMIC_SCOPE_CACHE_TTL_MS) {
            return cached
        }
        val fresh = runCatching { XposedServiceBridge.getScope().toSet() }.getOrDefault(emptySet())
        cachedDynamicScopes = fresh
        cachedDynamicScopesAtMs = now
        return fresh
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor = throw UnsupportedOperationException("HookHealthProvider supports call() only")

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri =
        throw UnsupportedOperationException("HookHealthProvider supports call() only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("HookHealthProvider supports call() only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("HookHealthProvider supports call() only")

    companion object {
        private const val TAG = "HookHealthProvider"
        const val AUTHORITY = "com.qimian233.ztool.hook_health"
        val URI: Uri = Uri.parse("content://$AUTHORITY")

        const val METHOD_PING = "ping"
        const val METHOD_REPORT_BATCH = "report_batch"
        const val METHOD_CLEAR_ALL = "clear_all"

        const val EXTRA_BATCH_JSON = "batch_json"

        const val KEY_OK = "ok"
        const val KEY_CALLING_UID = "calling_uid"
        const val KEY_ACTIVE_COUNT = "active_count"

        private const val DYNAMIC_SCOPE_CACHE_TTL_MS = 5_000L

        @Volatile
        private var cachedDynamicScopes: Set<String>? = null

        @Volatile
        private var cachedDynamicScopesAtMs: Long = 0L
    }
}
