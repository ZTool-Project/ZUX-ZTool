package com.qimian233.ztool.hook.modules.systemframework.audio

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam

/**
 * Raises `STREAM_MUSIC` max volume steps from stock (e.g. 15) to [TARGET_STEPS].
 * Persisted `volume_music*` values are rescaled once and restored when disabled.
 */
// See docs/research/fine_volume_steps_and_hbm.md
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
class FineVolumeSteps : SystemHookModule() {

    override fun getModuleName(): String = PreferenceKeys.FINE_VOLUME_STEPS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_SERVER.packageName)

    override fun handleSystemServerStarting(param: SystemServerStartingParam) {
        val classLoader = param.classLoader
        try {
            val audioServiceClass = classLoader.loadClass("com.android.server.audio.AudioService")
            val createStreamStates = findMethod(audioServiceClass, "createStreamStates")
            hookWithId(createStreamStates, "fine_volume_steps_create_stream_states") { chain ->
                try {
                    applyFineVolumeSteps(audioServiceClass, chain.thisObject)
                } catch (t: Throwable) {
                    logger.error("Failed to apply fine volume steps, falling back to stock", t)
                }
                chain.proceed()
            }
            logger.info("Successfully hooked AudioService.createStreamStates")
        } catch (t: Throwable) {
            logger.error("Failed to hook AudioService.createStreamStates", t)
        }
    }

    /**
     * Raises MAX_STREAM_VOLUME[STREAM_MUSIC] to [TARGET_STEPS] and performs the
     * one-time persisted-value migration. Only array *elements* are mutated, so
     * no static-final field writes are involved.
     */
    private fun applyFineVolumeSteps(audioServiceClass: Class<*>, audioService: Any?) {
        val maxField = findField(audioServiceClass, "MAX_STREAM_VOLUME")
        maxField.isAccessible = true
        val maxVolumes = maxField.get(null) as? IntArray ?: run {
            logger.error("MAX_STREAM_VOLUME is not an IntArray, aborting")
            return
        }
        val stockMax = maxVolumes[STREAM_MUSIC]
        if (stockMax <= 0 || stockMax >= TARGET_STEPS) {
            logger.info("Stock music steps already >= $TARGET_STEPS (=$stockMax), nothing to do")
            return
        }

        val contentResolver = audioService?.let {
            val crField = findField(audioServiceClass, "mContentResolver")
            crField.isAccessible = true
            crField.get(it) as? ContentResolver
        }

        if (contentResolver != null &&
            Settings.Global.getInt(contentResolver, MIGRATION_MARKER, 0) == 0
        ) {
            migratePersistedMusicVolume(contentResolver, stockMax)
            Settings.Global.putInt(contentResolver, MIGRATION_MARKER, 1)
        }

        maxVolumes[STREAM_MUSIC] = TARGET_STEPS

        // Keep the fallback loudness identical when no persisted value exists.
        try {
            val audioSystemClass = Class.forName("android.media.AudioSystem")
            val defField = findField(audioSystemClass, "DEFAULT_STREAM_VOLUME")
            defField.isAccessible = true
            (defField.get(null) as? IntArray)?.let { defaults ->
                defaults[STREAM_MUSIC] = defaults[STREAM_MUSIC] * TARGET_STEPS / stockMax
            }
        } catch (t: Throwable) {
            logger.warn("Failed to rescale DEFAULT_STREAM_VOLUME fallback: $t")
        }

        logger.info(
            "Fine volume steps applied: music stream max $stockMax -> $TARGET_STEPS " +
                "(migration ${if (contentResolver != null) "checked" else "skipped, no resolver"})"
        )
    }

    /**
     * Rescales all persisted Settings.System rows named `volume_music*` from the
     * stock scale to the 150-step scale. Values are stored in index tenths.
     */
    private fun migratePersistedMusicVolume(contentResolver: ContentResolver, stockMax: Int) {
        try {
            contentResolver.query(
                Settings.System.CONTENT_URI,
                arrayOf(NAME_COLUMN, "value"),
                "$NAME_COLUMN LIKE 'volume_music%'",
                null,
                null
            )?.use { cursor ->
                val updates = ArrayList<Pair<String, Int>>()
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)
                    val rawValue = cursor.getString(1)?.toIntOrNull() ?: continue
                    val scaled = rawValue * TARGET_STEPS / stockMax
                    updates.add(name to scaled.coerceIn(0, TARGET_STEPS * 10))
                }
                for ((name, value) in updates) {
                    Settings.System.putInt(contentResolver, name, value)
                }
                if (updates.isNotEmpty()) {
                    logger.info("Migrated ${updates.size} persisted music volume rows to 150-step scale")
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to migrate persisted music volume values", t)
        }
    }

    companion object {

        /** android.media.AudioManager.STREAM_MUSIC */
        private const val STREAM_MUSIC = 3

        /** Target step count (fine scale, pairs with VolumeKeyNonlinearRamp). */
        private const val TARGET_STEPS = 150

        private const val NAME_COLUMN = "name"
        private const val MIGRATION_MARKER = "ztool_fine_volume_steps_migrated"
    }
}
