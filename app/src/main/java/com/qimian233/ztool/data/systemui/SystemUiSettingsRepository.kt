package com.qimian233.ztool.data.systemui

import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.SystemUiSettingsUiState

class SystemUiSettingsRepository(
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {

    fun loadState(): SystemUiSettingsUiState {
        return SystemUiSettingsUiState()
    }

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun restartSystem(): EnhancedShellExecutor.ShellResult =
        ScopeUtils.rebootSystem(shellExecutor)
}

data class ShellActionResult(
    val success: Boolean,
    val error: String,
    val exitCode: Int
)
