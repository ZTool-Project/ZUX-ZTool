package com.qimian233.ztool.data.health

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Composite identity key keeping sibling Hook classes in the same process isolated. */
data class HookRecordKey(
    val moduleKey: String,
    val hookClass: String,
    val processName: String
) {
    fun toJson(): JsonObject = JsonObject().apply {
        addProperty(FIELD_MODULE_KEY, moduleKey)
        addProperty(FIELD_HOOK_CLASS, hookClass)
        addProperty(FIELD_PROCESS_NAME, processName)
    }

    companion object {
        private const val FIELD_MODULE_KEY = "moduleKey"
        private const val FIELD_HOOK_CLASS = "hookClass"
        private const val FIELD_PROCESS_NAME = "processName"

        fun fromJson(obj: JsonObject): HookRecordKey? {
            val moduleKey = obj.optString(FIELD_MODULE_KEY).trim()
            val hookClass = obj.optString(FIELD_HOOK_CLASS).trim()
            val processName = obj.optString(FIELD_PROCESS_NAME).trim()
            if (moduleKey.isEmpty() || hookClass.isEmpty() || processName.isEmpty()) {
                return null
            }
            return HookRecordKey(
                moduleKey = moduleKey,
                hookClass = hookClass,
                processName = processName
            )
        }
    }
}

/** One initialization failure snapshot reported by a Hook module instance. */
data class HookErrorRecord(
    val moduleKey: String,
    val hookClass: String,
    val processName: String,
    val packageName: String,
    val stage: String,
    val timestamp: Long,
    val exceptionClass: String,
    val message: String,
    val stackTrace: String,
    val installedHooks: Int = 0,
    val errorCount: Int = 1,
    val moduleVersionCode: Int,
    val schemaVersion: Int = SCHEMA_VERSION
) {
    val key: HookRecordKey
        get() = HookRecordKey(
            moduleKey = moduleKey,
            hookClass = hookClass,
            processName = processName
        )

    val shortHookClass: String
        get() = hookClass.substringAfterLast('.')

    val isPartialFailure: Boolean
        get() = installedHooks > 0

    fun sanitized(): HookErrorRecord = copy(
        message = truncate(message, MAX_MESSAGE_CHARS),
        stackTrace = truncate(stackTrace, MAX_STACK_TRACE_CHARS)
    )

    fun toJson(): JsonObject = JsonObject().apply {
        addProperty(FIELD_MODULE_KEY, moduleKey)
        addProperty(FIELD_HOOK_CLASS, hookClass)
        addProperty(FIELD_PROCESS_NAME, processName)
        addProperty(FIELD_PACKAGE_NAME, packageName)
        addProperty(FIELD_STAGE, stage)
        addProperty(FIELD_TIMESTAMP, timestamp)
        addProperty(FIELD_EXCEPTION_CLASS, exceptionClass)
        addProperty(FIELD_MESSAGE, truncate(message, MAX_MESSAGE_CHARS))
        addProperty(FIELD_STACK_TRACE, truncate(stackTrace, MAX_STACK_TRACE_CHARS))
        addProperty(FIELD_INSTALLED_HOOKS, installedHooks)
        addProperty(FIELD_ERROR_COUNT, errorCount)
        addProperty(FIELD_MODULE_VERSION_CODE, moduleVersionCode)
        addProperty(FIELD_SCHEMA_VERSION, schemaVersion)
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val STAGE_INIT = "init"
        const val STAGE_SYSTEM_SERVER_INIT = "system_server_init"
        const val MAX_STACK_TRACE_CHARS = 16 * 1024
        const val MAX_MESSAGE_CHARS = 2 * 1024

        private const val FIELD_MODULE_KEY = "moduleKey"
        private const val FIELD_HOOK_CLASS = "hookClass"
        private const val FIELD_PROCESS_NAME = "processName"
        private const val FIELD_PACKAGE_NAME = "packageName"
        private const val FIELD_STAGE = "stage"
        private const val FIELD_TIMESTAMP = "timestamp"
        private const val FIELD_EXCEPTION_CLASS = "exceptionClass"
        private const val FIELD_MESSAGE = "message"
        private const val FIELD_STACK_TRACE = "stackTrace"
        private const val FIELD_INSTALLED_HOOKS = "installedHooks"
        private const val FIELD_ERROR_COUNT = "errorCount"
        private const val FIELD_MODULE_VERSION_CODE = "moduleVersionCode"
        private const val FIELD_SCHEMA_VERSION = "schemaVersion"

        fun truncate(text: String, maxChars: Int): String =
            if (text.length <= maxChars) text else text.substring(0, maxChars) + "\n...(truncated)"

        fun fromJson(obj: JsonObject): HookErrorRecord? {
            val moduleKey = obj.optString(FIELD_MODULE_KEY).trim()
            val hookClass = obj.optString(FIELD_HOOK_CLASS).trim()
            val processName = obj.optString(FIELD_PROCESS_NAME).trim()
            if (moduleKey.isEmpty() || hookClass.isEmpty() || processName.isEmpty()) {
                return null
            }
            val stage = obj.optString(FIELD_STAGE).ifBlank { STAGE_INIT }
            return HookErrorRecord(
                moduleKey = moduleKey,
                hookClass = hookClass,
                processName = processName,
                packageName = obj.optString(FIELD_PACKAGE_NAME).ifBlank { processName },
                stage = stage,
                timestamp = obj.optLong(FIELD_TIMESTAMP, 0L),
                exceptionClass = obj.optString(FIELD_EXCEPTION_CLASS),
                message = truncate(obj.optString(FIELD_MESSAGE), MAX_MESSAGE_CHARS),
                stackTrace = truncate(obj.optString(FIELD_STACK_TRACE), MAX_STACK_TRACE_CHARS),
                installedHooks = obj.optInt(FIELD_INSTALLED_HOOKS, 0).coerceAtLeast(0),
                errorCount = obj.optInt(FIELD_ERROR_COUNT, 1).coerceAtLeast(1),
                moduleVersionCode = obj.optInt(FIELD_MODULE_VERSION_CODE, 0),
                schemaVersion = obj.optInt(FIELD_SCHEMA_VERSION, SCHEMA_VERSION)
            )
        }
    }
}

/** Wire payload carrying batched error upserts and healthy clears in a single IPC call. */
data class HookHealthBatchPayload(
    val upserts: List<HookErrorRecord> = emptyList(),
    val clears: List<HookRecordKey> = emptyList()
) {
    val isEmpty: Boolean
        get() = upserts.isEmpty() && clears.isEmpty()

    fun toJsonString(): String {
        val root = JsonObject()
        root.addProperty(FIELD_SCHEMA_VERSION, HookErrorRecord.SCHEMA_VERSION)
        root.add(FIELD_UPSERTS, JsonArray().apply {
            upserts.forEach { add(it.sanitized().toJson()) }
        })
        root.add(FIELD_CLEARS, JsonArray().apply {
            clears.forEach { add(it.toJson()) }
        })
        return root.toString()
    }

    companion object {
        const val MAX_BATCH_ITEMS = 256
        private const val FIELD_SCHEMA_VERSION = "schemaVersion"
        private const val FIELD_UPSERTS = "upserts"
        private const val FIELD_CLEARS = "clears"

        fun fromJsonString(raw: String): HookHealthBatchPayload {
            if (raw.isBlank()) return HookHealthBatchPayload()
            return try {
                val root = JsonParser.parseString(raw).asJsonObject
                val upsertsArr = root.getAsJsonArray(FIELD_UPSERTS)
                val clearsArr = root.getAsJsonArray(FIELD_CLEARS)
                val upserts = buildList {
                    if (upsertsArr != null) {
                        val limit = minOf(upsertsArr.size(), MAX_BATCH_ITEMS)
                        for (i in 0 until limit) {
                            val item = upsertsArr[i]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                            HookErrorRecord.fromJson(item)?.let(::add)
                        }
                    }
                }
                val clears = buildList {
                    if (clearsArr != null) {
                        val limit = minOf(clearsArr.size(), MAX_BATCH_ITEMS)
                        for (i in 0 until limit) {
                            val item = clearsArr[i]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                            HookRecordKey.fromJson(item)?.let(::add)
                        }
                    }
                }
                HookHealthBatchPayload(upserts = upserts, clears = clears)
            } catch (_: Throwable) {
                HookHealthBatchPayload()
            }
        }
    }
}

private fun JsonObject.optString(member: String, fallback: String = ""): String {
    val el = get(member) ?: return fallback
    return if (el.isJsonPrimitive) runCatching { el.asString }.getOrDefault(fallback) else fallback
}

private fun JsonObject.optInt(member: String, fallback: Int): Int {
    val el = get(member) ?: return fallback
    return if (el.isJsonPrimitive) runCatching { el.asInt }.getOrDefault(fallback) else fallback
}

private fun JsonObject.optLong(member: String, fallback: Long): Long {
    val el = get(member) ?: return fallback
    return if (el.isJsonPrimitive) runCatching { el.asLong }.getOrDefault(fallback) else fallback
}
