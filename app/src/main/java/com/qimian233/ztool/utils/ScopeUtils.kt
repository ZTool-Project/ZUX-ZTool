package com.qimian233.ztool.utils

import android.util.Log
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.features.FeatureCatalog
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.HowToRestart
import com.qimian233.ztool.data.keys.Scope

/**
 * Scope utilities.
 *
 * Scope lists come from [FeatureCatalog]; package names and preferred restart
 * methods still come from `ScopeKeys`. [restartScope] implements the unified
 * restart logic shared by the frontend and the repositories.
 */
object ScopeUtils {

    private const val TAG = "ScopeUtils"
    private val ERE_META_CHARS = Regex("""[\\.\^$*+?()\[\]{}|]""")

    /**
     * Returns all scopes (package name + preferred restart method) involved in a
     * feature entry, as declared by [FeatureCatalog].
     */
    fun getScopes(destination: FeatureDestination): List<Scope> =
        FeatureCatalog.card(destination).scopes()

    /**
     * Returns all scope package names (including the primary package) for a feature entry.
     */
    fun getScopePackages(destination: FeatureDestination): List<String> =
        getScopes(destination).map { it.packageName }

    /**
     * Unified scope restart result.
     */
    sealed interface RestartResult {
        /** All succeeded */
        data object Success : RestartResult
        /** Partial success; [failed] holds the failed package names */
        data class PartialSuccess(val failed: List<String>) : RestartResult
        /** All failed */
        data class Failure(val message: String) : RestartResult
    }

    /** Execution plan derived from a set of scopes to restart. */
    sealed interface RestartPlan {
        /** Full system reboot; subsumes any co-selected app scopes. */
        data object RebootSystem : RestartPlan

        /** Per-package restart ordered with [HowToRestart.AmStop] before [HowToRestart.KillAll]. */
        data class RestartApps(val scopes: List<Scope>) : RestartPlan
    }

    /**
     * Plans how to restart [scopes]: any [HowToRestart.Reboot] scope promotes the plan to
     * [RestartPlan.RebootSystem]; otherwise deduplicates and orders `AmStop` before `KillAll`.
     */
    fun planRestart(scopes: Collection<Scope>): RestartPlan {
        val unique = scopes.distinct()
        if (unique.any { it.howToRestart == HowToRestart.Reboot }) {
            return RestartPlan.RebootSystem
        }
        val ordered = unique.sortedBy { scope ->
            when (scope.howToRestart) {
                HowToRestart.AmStop -> 0
                HowToRestart.KillAll -> 1
                HowToRestart.Reboot -> 2
            }
        }
        return RestartPlan.RestartApps(ordered)
    }

    /**
     * Restarts [scopes] using each entry's [HowToRestart] strategy (`am force-stop` with
     * process-kill fallback for `AmStop`, main + `:subprocess` kill for `KillAll`, skip for `Reboot`).
     */
    fun restartScope(
        scopes: List<Scope>,
        shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance(),
        timeoutSeconds: Int = 5
    ): RestartResult {
        if (scopes.isEmpty()) return RestartResult.Success

        val failed = mutableListOf<String>()
        for (scope in scopes) {
            when (scope.howToRestart) {
                HowToRestart.AmStop -> {
                    val result = shellExecutor.executeRootCommand(
                        "am force-stop ${scope.packageName}",
                        timeoutSeconds
                    )
                    if (result.isSuccess) {
                        Log.d(TAG, "Force stop ${scope.packageName}: success")
                        continue
                    }
                    Log.w(TAG, "am force-stop ${scope.packageName} failed, falling back to process kill")
                    if (!killPackage(scope.packageName, shellExecutor, timeoutSeconds)) {
                        failed.add(scope.packageName)
                    }
                }
                HowToRestart.KillAll -> {
                    if (!killPackage(scope.packageName, shellExecutor, timeoutSeconds)) {
                        failed.add(scope.packageName)
                    }
                }
                HowToRestart.Reboot -> {
                    Log.i(TAG, "${scope.packageName} requires system reboot, skipped")
                }
            }
        }

        val succeeded = scopes.filter {
            it.howToRestart != HowToRestart.Reboot && it.packageName !in failed
        }
        if (succeeded.isNotEmpty()) {
            DirtyScopeStore.clearScopes(succeeded)
        }

        return when {
            failed.isEmpty() -> RestartResult.Success
            failed.size == scopes.size -> RestartResult.Failure("All packages failed to restart")
            else -> RestartResult.PartialSuccess(failed)
        }
    }

    /**
     * Plans [scopes] via [planRestart] and restarts app scopes; rejects plans that require reboot.
     */
    fun restartSelectedScopes(
        scopes: Collection<Scope>,
        shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance(),
        timeoutSeconds: Int = 5
    ): RestartResult {
        return when (val plan = planRestart(scopes)) {
            RestartPlan.RebootSystem -> RestartResult.Failure("System reboot required")
            is RestartPlan.RestartApps -> restartScope(plan.scopes, shellExecutor, timeoutSeconds)
        }
    }

    /** Triggers a full device reboot for `SYSTEM_SERVER` / framework-level changes. */
    fun rebootSystem(
        shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance(),
        timeoutSeconds: Int = 5
    ): EnhancedShellExecutor.ShellResult =
        shellExecutor.executeRootCommand("reboot", timeoutSeconds)

    internal fun buildKillProcessPattern(packageName: String): String {
        val escaped = ERE_META_CHARS.replace(packageName) { "\\${it.value}" }
        return "^$escaped(:|$)"
    }

    internal fun buildKillProcessCommand(packageName: String): String {
        val pattern = buildKillProcessPattern(packageName)
        val singleQuoted = pattern.replace("'", "'\"'\"'")
        return "pkill -f '$singleQuoted'"
    }

    private fun killPackage(
        pkg: String,
        shellExecutor: EnhancedShellExecutor,
        timeoutSeconds: Int
    ): Boolean {
        val pkillCommand = buildKillProcessCommand(pkg)
        // executeRootCommand splits arguments on spaces, which breaks su -c regex quoting.
        val pkillResult = shellExecutor.executeRootScript(pkillCommand, timeoutSeconds)
        if (pkillResult.isSuccess) {
            Log.d(TAG, "$pkillCommand: success")
            return true
        }
        Log.w(TAG, "$pkillCommand: failed — ${pkillResult.error}, falling back to killall")

        val fallbackResult = shellExecutor.executeRootCommand("killall $pkg", timeoutSeconds)
        if (fallbackResult.isSuccess) {
            Log.d(TAG, "killall $pkg: success")
            return true
        }
        Log.e(TAG, "killall $pkg: failed — ${fallbackResult.error}")
        return false
    }
}
