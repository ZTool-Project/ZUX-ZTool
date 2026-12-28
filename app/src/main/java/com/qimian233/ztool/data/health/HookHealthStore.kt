package com.qimian233.ztool.data.health

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.qimian233.ztool.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Thread-safe, atomic JSON file store for Hook health records in `noBackupFilesDir`.
 * Filters out records whose `moduleVersionCode` differs from [currentVersionCode].
 */
class HookHealthFileStore(
    private val storeFile: File,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE
) {
    private val lock = Any()
    private val recordsByKey = LinkedHashMap<HookRecordKey, HookErrorRecord>()
    private val _recordsFlow: MutableStateFlow<List<HookErrorRecord>>

    /** Live list of current-version error records sorted newest-first. */
    val recordsFlow: StateFlow<List<HookErrorRecord>>
        get() = _recordsFlow.asStateFlow()

    init {
        val initial = synchronized(lock) {
            val loaded = readFromDiskLocked()
            var hadStale = false
            for (record in loaded) {
                if (record.moduleVersionCode == currentVersionCode) {
                    val existing = recordsByKey[record.key]
                    if (existing == null || record.timestamp >= existing.timestamp) {
                        recordsByKey[record.key] = record
                    }
                } else {
                    hadStale = true
                }
            }
            trimToCapLocked()
            if (hadStale) {
                writeToDiskLocked()
            }
            snapshotLocked()
        }
        _recordsFlow = MutableStateFlow(initial)
    }

    fun readAll(): List<HookErrorRecord> = _recordsFlow.value

    /** Applies batched [payload] upserts and clears atomically and returns active record count. */
    fun applyBatch(payload: HookHealthBatchPayload): Int {
        if (payload.isEmpty) return _recordsFlow.value.size
        val updatedSnapshot: List<HookErrorRecord>?
        val size: Int
        synchronized(lock) {
            var changed = false
            for (clearKey in payload.clears) {
                if (recordsByKey.remove(clearKey) != null) {
                    changed = true
                }
            }
            for (incoming in payload.upserts) {
                if (incoming.moduleVersionCode != currentVersionCode) continue
                val sanitized = incoming.sanitized()
                val previous = recordsByKey[sanitized.key]
                if (previous != sanitized) {
                    recordsByKey[sanitized.key] = sanitized
                    changed = true
                }
            }
            if (changed) {
                trimToCapLocked()
                writeToDiskLocked()
                updatedSnapshot = snapshotLocked()
            } else {
                updatedSnapshot = null
            }
            size = recordsByKey.size
        }
        if (updatedSnapshot != null) {
            _recordsFlow.value = updatedSnapshot
        }
        return size
    }

    /** Removes a single record identified by [key]. */
    fun clearRecord(key: HookRecordKey) {
        val updatedSnapshot = synchronized(lock) {
            if (recordsByKey.remove(key) != null) {
                writeToDiskLocked()
                snapshotLocked()
            } else {
                null
            }
        }
        if (updatedSnapshot != null) {
            _recordsFlow.value = updatedSnapshot
        }
    }

    /** Removes all records belonging to any of [moduleKeys]. */
    fun clearModules(moduleKeys: Collection<String>) {
        if (moduleKeys.isEmpty()) return
        val targetSet = moduleKeys.toSet()
        val updatedSnapshot = synchronized(lock) {
            val removed = recordsByKey.keys.removeAll { it.moduleKey in targetSet }
            if (removed) {
                writeToDiskLocked()
                snapshotLocked()
            } else {
                null
            }
        }
        if (updatedSnapshot != null) {
            _recordsFlow.value = updatedSnapshot
        }
    }

    /** Clears all stored health error records. */
    fun clearAll() {
        val updatedSnapshot: List<HookErrorRecord>? = synchronized(lock) {
            if (recordsByKey.isNotEmpty() || storeFile.exists()) {
                recordsByKey.clear()
                if (storeFile.exists()) {
                    storeFile.delete()
                }
                emptyList()
            } else {
                null
            }
        }
        if (updatedSnapshot != null) {
            _recordsFlow.value = updatedSnapshot
        }
    }

    private fun trimToCapLocked() {
        if (recordsByKey.size <= MAX_TOTAL_RECORDS) return
        val kept = recordsByKey.values
            .sortedByDescending { it.timestamp }
            .take(MAX_TOTAL_RECORDS)
        recordsByKey.clear()
        for (record in kept) {
            recordsByKey[record.key] = record
        }
    }

    private fun snapshotLocked(): List<HookErrorRecord> =
        recordsByKey.values.sortedWith(
            compareByDescending<HookErrorRecord> { it.timestamp }
                .thenBy { it.moduleKey }
                .thenBy { it.processName }
        )

    private fun readFromDiskLocked(): List<HookErrorRecord> {
        if (!storeFile.isFile) return emptyList()
        return try {
            val root = JsonParser.parseString(storeFile.readText(Charsets.UTF_8)).asJsonObject
            val arr = root.getAsJsonArray(FIELD_RECORDS) ?: return emptyList()
            buildList(arr.size()) {
                for (i in 0 until arr.size()) {
                    val obj = arr[i]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    HookErrorRecord.fromJson(obj)?.let(::add)
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeToDiskLocked() {
        if (recordsByKey.isEmpty()) {
            if (storeFile.exists()) {
                storeFile.delete()
            }
            return
        }
        val parent = storeFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val root = JsonObject().apply {
            addProperty(FIELD_SCHEMA_VERSION, HookErrorRecord.SCHEMA_VERSION)
            add(FIELD_RECORDS, JsonArray().apply {
                recordsByKey.values.forEach { add(it.toJson()) }
            })
        }
        val serialized = root.toString()
        val tempFile = File(storeFile.parentFile, "${storeFile.name}.tmp")
        try {
            tempFile.writeText(serialized, Charsets.UTF_8)
            if (!tempFile.renameTo(storeFile)) {
                storeFile.writeText(serialized, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (_: Throwable) {
            try { tempFile.delete() } catch (_: Throwable) {}
        }
    }

    companion object {
        const val FILE_NAME = "hook_health_records.json"
        const val MAX_TOTAL_RECORDS = 512
        private const val FIELD_SCHEMA_VERSION = "schemaVersion"
        private const val FIELD_RECORDS = "records"
    }
}

/** Process-wide singleton accessor sharing one [HookHealthFileStore] across Provider and UI. */
object HookHealthStore {
    private val instanceLock = Any()

    @Volatile
    private var instance: HookHealthFileStore? = null

    fun getInstance(context: Context): HookHealthFileStore {
        return instance ?: synchronized(instanceLock) {
            instance ?: HookHealthFileStore(
                storeFile = File(context.applicationContext.noBackupFilesDir, HookHealthFileStore.FILE_NAME)
            ).also { instance = it }
        }
    }
}
