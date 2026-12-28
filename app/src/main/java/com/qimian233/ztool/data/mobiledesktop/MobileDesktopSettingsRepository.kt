package com.qimian233.ztool.data.mobiledesktop

import android.content.Context
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.MobileDesktopSettingsUiState

class MobileDesktopSettingsRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {

    private val prefs = ModulePreferencesUtils(context)
    fun restartScope(): MobileDesktopRestartResult {
        val scopes = ScopeUtils.getScopes(FeatureDestination.MobileDesktop)
        return when (val result = ScopeUtils.restartScope(scopes, shellExecutor)) {
            is ScopeUtils.RestartResult.Success -> MobileDesktopRestartResult.Success
            is ScopeUtils.RestartResult.PartialSuccess -> MobileDesktopRestartResult.Failure(
                "Partial failure: ${result.failed.joinToString()}"
            )
            is ScopeUtils.RestartResult.Failure -> MobileDesktopRestartResult.Failure(result.message)
        }
    }

    fun loadState(): MobileDesktopSettingsUiState {
        return MobileDesktopSettingsUiState(
            skipExposeWarn = prefs.loadBooleanSetting(KEY_SKIP_EXPOSE_WARN, false),
            autoAcceptFileTransfer = prefs.loadBooleanSetting(KEY_AUTO_ACCEPT_FILE_TRANSFER, false),
            disableNearbyShareAutoShutdown = prefs.loadBooleanSetting(KEY_DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN, false),
            nearbyShareAutoOffMinutes = prefs.loadIntegerSetting(
                KEY_NEARBY_SHARE_AUTO_OFF_MINUTES,
                PreferenceKeys.NEARBY_SHARE_AUTO_OFF_MINUTES.default
            ).coerceIn(AUTO_OFF_MINUTES_MIN, AUTO_OFF_MINUTES_MAX)
        )
    }

    fun saveSkipExposeWarn(enabled: Boolean) {
        prefs.saveBooleanSetting(KEY_SKIP_EXPOSE_WARN, enabled)
    }

    fun saveAutoAcceptFileTransfer(enabled: Boolean) {
        prefs.saveBooleanSetting(KEY_AUTO_ACCEPT_FILE_TRANSFER, enabled)
    }

    fun saveDisableNearbyShareAutoShutdown(enabled: Boolean) {
        prefs.saveBooleanSetting(KEY_DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN, enabled)
    }

    fun saveNearbyShareAutoOffMinutes(minutes: Int) {
        prefs.saveIntegerSetting(
            KEY_NEARBY_SHARE_AUTO_OFF_MINUTES,
            minutes.coerceIn(AUTO_OFF_MINUTES_MIN, AUTO_OFF_MINUTES_MAX)
        )
    }

    companion object {
        const val AUTO_OFF_MINUTES_MIN = 0
        const val AUTO_OFF_MAX_HOURS = 12
        const val AUTO_OFF_MINUTES_MAX = AUTO_OFF_MAX_HOURS * 60

        private val KEY_SKIP_EXPOSE_WARN = PreferenceKeys.BYPASS_SHARE_WARNING.name
        private val KEY_AUTO_ACCEPT_FILE_TRANSFER = PreferenceKeys.AUTO_ACCEPT_FILE_TRANSFER.name
        private val KEY_DISABLE_NEARBY_SHARE_AUTO_SHUTDOWN = PreferenceKeys.DISABLE_NEARBY_SHARE_COUNTDOWN.name
        private val KEY_NEARBY_SHARE_AUTO_OFF_MINUTES = PreferenceKeys.NEARBY_SHARE_AUTO_OFF_MINUTES.name
    }
}

sealed interface MobileDesktopRestartResult {
    data object Success : MobileDesktopRestartResult
    data class Failure(val error: String) : MobileDesktopRestartResult
}
