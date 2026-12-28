package com.qimian233.ztool.utils

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.qimian233.ztool.EnhancedShellExecutor
import java.io.File

// Utility for upgrading config: removes the old module_enabled_ prefix from the
// previous configuration and saves the new one.
// Enable this utility only after other parts have finished stripping the PREFIX.
object ConfigUpgrade {
    /** Outcome of a manual migration from the old new XSharedPreferences directory. */
    enum class MigrationResult { SUCCESS, NO_OLD_DATA, FAILED }

    private const val TAG = "ConfigUpgrade"
    private const val LEGACY_IMPORT_PREFS_NAME = "xposed_module_config_legacy_import"
    @SuppressLint("StaticFieldLeak")
    private var mPreferencesUtils: ModulePreferencesUtils? = null
    private var mCachedXSharedPrefsDir: String? = null

    /**
     * Serializes every upgrade pass and remembers the automatic one's outcome.
     *
     * Startup used to reach [configUpgrader] from two places at once (the
     * Activity's unconditional auto-upgrade and the home screen's check). Both
     * reset and then mutate the scratch fields above, and on a legacy install
     * both ran the same `find` / `cp` / config-rewrite commands — the format
     * upgrade clears and rewrites the whole config, so an interleaved second
     * pass could drop settings. Running the automatic upgrade at most once per
     * process removes both the race and the duplicated root work.
     */
    private val lock = Any()
    private var autoUpgradeResult: Boolean? = null

    private fun getPreferencesUtils(context: Context): ModulePreferencesUtils {
        val appContext = context.applicationContext
        return mPreferencesUtils ?: ModulePreferencesUtils(appContext).also { mPreferencesUtils = it }
    }

    // Executor method group
    private fun upgradeConfigFormat(context: Context) {
        try {
            val prefs = getPreferencesUtils(context)
            val allSettings = prefs.getAllSettings()
            Log.d(TAG, "Successfully fetched all settings:\n$allSettings")
            prefs.clearAllSettings()
            Log.d(TAG, "All config wiped, start upgrading config")
            // writeConfigToSharedPrefs already strips the module_enabled_ prefix, so call it directly.
            prefs.writeConfigToSharedPrefs(allSettings)
            prefs.saveBooleanSetting("isConfigUpgraded", true)
            Log.d(TAG, "Config format upgraded successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upgrade config format: ", e)
        }
    }

    private fun upgradeRemotePrefs(context: Context): MigrationResult {
        val appContext = context.applicationContext ?: context
        try {
            var oldDir = getXSharedPreferenceDirectory()
            if (oldDir == null || oldDir.trim().isEmpty()) {
                Log.i(TAG, "No old XSharedPreferences directory found, skipping remote prefs upgrade.")
                return MigrationResult.NO_OLD_DATA
            }
            oldDir = oldDir.trim()
            if (oldDir.contains("\n")) {
                oldDir = oldDir.substring(0, oldDir.indexOf("\n")).trim()
            }
            Log.d(TAG, "Old XSharedPreferences directory: $oldDir")

            val sharedPrefsDir = File(appContext.filesDir.parentFile, "shared_prefs")
            sharedPrefsDir.mkdirs()
            val tempPrefsFile = File(sharedPrefsDir, "$LEGACY_IMPORT_PREFS_NAME.xml")
            val srcFilePath = "$oldDir/xposed_module_config.xml"
            val dstFilePath = tempPrefsFile.absolutePath
            val appUid = android.os.Process.myUid()
            val executor = EnhancedShellExecutor.getInstance()

            val copyResult = executor.executeRootCommand(
                "if [ -f '$srcFilePath' ]; then " +
                    "cp '$srcFilePath' '$dstFilePath' 2>/dev/null && " +
                    "chown $appUid '$dstFilePath' 2>/dev/null && " +
                    "chmod 660 '$dstFilePath' 2>/dev/null && " +
                    "echo DONE; " +
                "else echo NO_FILE; fi",
                10
            )
            if (copyResult.isSuccess && copyResult.output.contains("NO_FILE")) {
                Log.i(TAG, "No legacy xposed_module_config.xml found in $oldDir, skipping.")
                return MigrationResult.NO_OLD_DATA
            }
            if (!copyResult.isSuccess || !copyResult.output.contains("DONE")) {
                Log.e(TAG, "Failed to copy old prefs file: " + copyResult.output)
                return MigrationResult.FAILED
            }
            Log.d(TAG, "Copied old config file to temporary import prefs")

            val oldSettings: Map<String, Any> = try {
                val tempPrefs = appContext.getSharedPreferences(
                    LEGACY_IMPORT_PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                @Suppress("UNCHECKED_CAST")
                tempPrefs.all.filterValues { it != null } as Map<String, Any>
            } finally {
                try { appContext.deleteSharedPreferences(LEGACY_IMPORT_PREFS_NAME) } catch (_: Throwable) {}
            }

            if (oldSettings.isEmpty()) {
                Log.i(TAG, "No settings found in old config, skipping sync.")
                return MigrationResult.NO_OLD_DATA
            }
            Log.d(TAG, "Read ${oldSettings.size} settings from old config, syncing to SSOT...")
            val prefs = getPreferencesUtils(appContext)
            prefs.writeConfigToSharedPrefs(oldSettings)

            val newSettings = prefs.getAllSettings()
            if (newSettings.isNotEmpty()) {
                Log.d(TAG, "Sync verified: ${newSettings.size} settings in module preferences.")
                executor.executeRootCommand("rm -rf '$oldDir'", 5)
                Log.d(TAG, "Legacy XSharedPreferences migration completed successfully.")
                return MigrationResult.SUCCESS
            } else {
                Log.e(TAG, "Legacy migration verification failed, keeping old files.")
                return MigrationResult.FAILED
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upgrade remote prefs: ", e)
            return MigrationResult.FAILED
        }
    }

    // Methods for individual detection vectors
    private fun isConfigEmpty(prefs: ModulePreferencesUtils): Boolean {
        return prefs.getAllSettings().isEmpty()
    }

    private fun isUpgradedFlagExists(prefs: ModulePreferencesUtils): Boolean {
        return prefs.loadBooleanSetting("isConfigUpgraded", false)
    }

    private fun isConfigItemStartsWithOldPrefix(prefs: ModulePreferencesUtils): Boolean {
        for (key in prefs.getAllSettings().keys) {
            if (key.startsWith("module_enabled_")) {
                Log.d(TAG, "Old config format detected, need to upgrade config.")
                return true
            }
        }
        return false
    }

    private fun getXSharedPreferenceDirectory(): String? {
        if (mCachedXSharedPrefsDir != null) {
            return mCachedXSharedPrefsDir
        }
        val executor = EnhancedShellExecutor.getInstance()
        val result = executor.executeRootCommand(
            "find /data/misc -type d -name 'com.qimian233.ztool' 2>/dev/null | grep -E '[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}/prefs/com.qimian233.ztool$'", 5
        )
        if (!result.isSuccess) {
            Log.i(TAG, "Unable to find New XSharedPreferences directory, command failed!")
            return null
        }
        mCachedXSharedPrefsDir = result.output
        return mCachedXSharedPrefsDir
    }

    // Combined detection gate for the two config upgrade checkpoints.
    // Private: it touches the scratch fields above, so it must only run under [lock].
    private fun isConfigFormatUpgradeRequired(context: Context): Boolean {
        val prefs = getPreferencesUtils(context)
        // If the config is empty, no upgrade is needed (user may have tapped "clear config"
        // or this is a fresh install). In that case, set the upgrade flag along the way
        // to avoid running the upgrade repeatedly.
        if (isConfigEmpty(prefs)) {
            Log.d(TAG, "Config is empty, maybe user performed reset or this is a fresh install, skipping upgrade.")
            prefs.saveBooleanSetting("isConfigUpgraded", true)
            return false
        }
        // First try to read the new config-upgraded flag; if absent, the config needs upgrading.
        if (!isUpgradedFlagExists(prefs)) {
            Log.d(TAG, "Upgraded flag not detected, try alternative method to detect config version.")
            return isConfigItemStartsWithOldPrefix(prefs)
        }
        Log.d(TAG, "Config is already upgraded.")
        return false
    }

    private fun isRemotePrefsUpgradeRequired(context: Context): Boolean {
        val prefs = ModulePreferencesUtils(context)
        val isUpgradeNeeded = isConfigEmpty(prefs) && getXSharedPreferenceDirectory() != null
        if (isUpgradeNeeded) Log.w(TAG, "Please upgrade to RemotePreferences!") else Log.i(TAG, "No need to upgrade from XSharedPreferences.")
        return isUpgradeNeeded
    }

    // Entry point for external callers
    // Checks RemotePrefs and Prefs format upgrades in order and upgrades when needed.
    // The return value decides whether the frontend shows the config upgrade dialog.
    // Is the "New" prefix considered old config too... a bit confusing.
    //
    // Runs at most once per process: startup reaches this from more than one place,
    // and the first run already writes the isConfigUpgraded flag, so a second run
    // could only observe a half-migrated config. Later callers get the first
    // outcome instead of re-running the migration (see [lock]).
    fun configUpgrader(context: Context): Boolean = synchronized(lock) {
        val lastResult = autoUpgradeResult
        if (lastResult != null) {
            Log.d(TAG, "Config upgrade already ran in this process, reusing result: $lastResult")
            lastResult
        } else {
            // The Java version created a new instance per call; reset instance state to keep behavior consistent
            mPreferencesUtils = null
            mCachedXSharedPrefsDir = null

            if (isRemotePrefsUpgradeRequired(context)) { // upgrading to RemotePrefs needs no dialog
                upgradeRemotePrefs(context)
            }

            val result = if (isConfigFormatUpgradeRequired(context)) {
                upgradeConfigFormat(context)
                true
            } else {
                false
            }
            autoUpgradeResult = result
            result
        }
    }

    // Manual migration entry triggered by the advanced settings screen. Unlike
    // configUpgrader, the remote prefs migration runs unconditionally (the auto
    // path skips it once the user has already modified settings), the format
    // upgrade still runs afterwards, and the isConfigUpgraded flag is always set.
    fun manualMigrate(context: Context): MigrationResult = synchronized(lock) {
        mPreferencesUtils = null
        mCachedXSharedPrefsDir = null

        val result = upgradeRemotePrefs(context)
        if (result == MigrationResult.SUCCESS) {
            if (isConfigFormatUpgradeRequired(context)) {
                upgradeConfigFormat(context)
            }
            getPreferencesUtils(context).saveBooleanSetting("isConfigUpgraded", true)
            // The migration just completed, so a later automatic check has nothing
            // left to do — pin the cached outcome instead of letting it re-run.
            autoUpgradeResult = false
        }
        result
    }
}
