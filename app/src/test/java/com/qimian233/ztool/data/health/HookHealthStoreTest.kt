package com.qimian233.ztool.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Unit tests for [HookErrorRecord], [HookHealthBatchPayload], and [HookHealthFileStore]. */
class HookHealthStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `batch payload round-trips upserts and clears and truncates oversized stackTrace`() {
        val hugeStack = "x".repeat(HookErrorRecord.MAX_STACK_TRACE_CHARS + 500)
        val record = sampleRecord(
            moduleKey = "force_immersive_mode",
            hookClass = "com.qimian233.ztool.hook.modules.systemui.misc.ForceImmersiveMode",
            processName = "com.android.systemui",
            stackTrace = hugeStack,
            installedHooks = 2,
            errorCount = 1,
            versionCode = 160
        )
        val clearKey = HookRecordKey(
            moduleKey = "disable_flag_secure",
            hookClass = "com.qimian233.ztool.hook.modules.systemframework.DisableFlagSecure",
            processName = "system_server"
        )
        val json = HookHealthBatchPayload(
            upserts = listOf(record),
            clears = listOf(clearKey)
        ).toJsonString()

        val decoded = HookHealthBatchPayload.fromJsonString(json)
        assertEquals(1, decoded.upserts.size)
        assertEquals(1, decoded.clears.size)
        assertEquals(clearKey, decoded.clears.single())

        val decodedRecord = decoded.upserts.single()
        assertEquals("ForceImmersiveMode", decodedRecord.shortHookClass)
        assertTrue(decodedRecord.isPartialFailure)
        assertTrue(decodedRecord.stackTrace.endsWith("...(truncated)"))
        assertTrue(decodedRecord.stackTrace.length < hugeStack.length)
    }

    @Test
    fun `sibling hook classes in same process do not clobber each other when one clears`() {
        val file = tempFolder.newFile("hook_health_records.json")
        val store = HookHealthFileStore(storeFile = file, currentVersionCode = 200)

        val classAFailure = sampleRecord(
            moduleKey = "work_mode_portrait",
            hookClass = "com.qimian233.ztool.hook.modules.desktoplauncher.WorkDesktopPortrait",
            processName = "com.zui.desktoplauncher",
            versionCode = 200
        )
        val classBHealthyKey = HookRecordKey(
            moduleKey = "work_mode_portrait",
            hookClass = "com.qimian233.ztool.hook.modules.desktoplauncher.PcAllAppsPortraitGrid",
            processName = "com.zui.desktoplauncher"
        )

        store.applyBatch(
            HookHealthBatchPayload(
                upserts = listOf(classAFailure),
                clears = listOf(classBHealthyKey)
            )
        )
        assertEquals(listOf(classAFailure), store.readAll())

        // Later pass where sibling B clears again must still keep A's failure intact.
        store.applyBatch(HookHealthBatchPayload(clears = listOf(classBHealthyKey)))
        assertEquals(listOf(classAFailure), store.readAll())

        // Once sibling A itself reports Healthy, the record clears and file is deleted.
        store.applyBatch(HookHealthBatchPayload(clears = listOf(classAFailure.key)))
        assertTrue(store.readAll().isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `stale versionCode records are filtered out on load and ignored on upsert`() {
        val file = tempFolder.newFile("hook_health_records.json")
        val oldStore = HookHealthFileStore(storeFile = file, currentVersionCode = 100)
        val oldRecord = sampleRecord(
            moduleKey = "keep_rotation",
            hookClass = "com.qimian233.ztool.hook.modules.systemframework.KeepRotation",
            processName = "system_server",
            versionCode = 100
        )
        oldStore.applyBatch(HookHealthBatchPayload(upserts = listOf(oldRecord)))
        assertEquals(1, oldStore.readAll().size)
        assertTrue(file.isFile)

        // Simulates upgrading ZTool to versionCode = 101.
        val upgradedStore = HookHealthFileStore(storeFile = file, currentVersionCode = 101)
        assertTrue(upgradedStore.readAll().isEmpty())
        assertFalse("Stale-only store file should be pruned on upgrade", file.exists())

        // Late incoming report carrying old versionCode 100 must be ignored.
        upgradedStore.applyBatch(HookHealthBatchPayload(upserts = listOf(oldRecord)))
        assertTrue(upgradedStore.readAll().isEmpty())
    }

    @Test
    fun `concurrent multi-thread applyBatch and clearRecord preserve store integrity`() {
        val file = tempFolder.newFile("hook_health_concurrent.json")
        val store = HookHealthFileStore(storeFile = file, currentVersionCode = 300)
        val pool = Executors.newFixedThreadPool(8)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(32)

        for (worker in 0 until 32) {
            pool.execute {
                try {
                    startGate.await(5, TimeUnit.SECONDS)
                    val rec = sampleRecord(
                        moduleKey = "mod_${worker % 8}",
                        hookClass = "com.example.Hook$worker",
                        processName = "proc_${worker % 4}",
                        timestamp = 1_000L + worker,
                        versionCode = 300
                    )
                    store.applyBatch(HookHealthBatchPayload(upserts = listOf(rec)))
                    if (worker % 3 == 0) {
                        store.clearRecord(rec.key)
                    }
                } finally {
                    doneGate.countDown()
                }
            }
        }
        startGate.countDown()
        assertTrue(doneGate.await(10, TimeUnit.SECONDS))
        pool.shutdown()

        val reloaded = HookHealthFileStore(storeFile = file, currentVersionCode = 300)
        assertEquals(store.readAll(), reloaded.readAll())
        assertTrue(reloaded.readAll().isNotEmpty())
        reloaded.clearAll()
        assertTrue(reloaded.readAll().isEmpty())
    }

    private fun sampleRecord(
        moduleKey: String,
        hookClass: String,
        processName: String,
        stackTrace: String = "java.lang.NoSuchMethodException: foo\n    at Hook.init(Hook.kt:42)",
        installedHooks: Int = 0,
        errorCount: Int = 1,
        timestamp: Long = 1_700_000_000_000L,
        versionCode: Int = 100
    ): HookErrorRecord = HookErrorRecord(
        moduleKey = moduleKey,
        hookClass = hookClass,
        processName = processName,
        packageName = processName,
        stage = HookErrorRecord.STAGE_INIT,
        timestamp = timestamp,
        exceptionClass = "java.lang.NoSuchMethodException",
        message = "Method foo not found",
        stackTrace = stackTrace,
        installedHooks = installedHooks,
        errorCount = errorCount,
        moduleVersionCode = versionCode
    )
}
