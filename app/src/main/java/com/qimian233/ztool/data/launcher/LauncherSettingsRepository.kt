package com.qimian233.ztool.data.launcher

import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.LauncherSettingsUiState

class LauncherSettingsRepository(
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    fun loadState(): LauncherSettingsUiState {
        return LauncherSettingsUiState()
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)
}
