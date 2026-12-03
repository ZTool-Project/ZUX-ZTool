package com.qimian233.ztool.viewmodel

import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.pen.PenHapticRedirectRule
import com.qimian233.ztool.data.pen.PenHapticWaveformCatalog
import com.qimian233.ztool.data.systemframework.FrameworkSettingsRepository
import com.qimian233.ztool.hook.modules.systemframework.input.HalfWidthPunctRules
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FrameworkSettingsViewModel(
    private val repository: FrameworkSettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(FrameworkSettingsUiState())
    val uiState: StateFlow<FrameworkSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(
                showAiInputInfoDialog = current.showAiInputInfoDialog,
                restartState = current.restartState
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load framework settings", e)
        }
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.restartState.markDirty(*scopes)
        if (updated != current.restartState) {
            _uiState.value = current.copy(restartState = updated)
        }
    }

    fun setKeepRotation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(keepRotation = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveKeepRotation(enabled)
    }

    fun setForceImmersiveMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceImmersiveMode = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        repository.saveForceImmersiveMode(enabled)
    }

    fun setWorkModePortrait(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(workModePortrait = enabled)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
            markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI, ScopeKeys.DESKTOP_LAUNCHER)
        } else {
            markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        }
        repository.saveWorkModePortrait(enabled)
    }

    fun setAllowGetPackages(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowGetPackages = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAllowGetPackages(enabled)
    }

    fun setDisableFlagSecure(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableFlagSecure = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveDisableFlagSecure(enabled)
    }

    fun setBypassWeakBiometricTimeout(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bypassWeakBiometricTimeout = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveBypassWeakBiometricTimeout(enabled)
    }

    fun setForceOnOffAnimation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceOnOffAnimation = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveForceScreenOnOffAnimation(enabled)
    }

    fun setOnOffScreenAnimationDuration(value: Int) {
        val snappedValue = repository.normalizeScreenOnOffAnimationDuration(value)
        _uiState.value = _uiState.value.copy(forceOnOffAnimationDuration = snappedValue)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveScreenOnOffAnimationDuration(snappedValue)
    }

    fun setAiInputExpand(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(
            aiInputExpand = enabled,
            aiInputSignsError = if (enabled) _uiState.value.aiInputSignsError else null
        )
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAiInputExpand(enabled)
    }

    fun setAiInputSigns(value: String) {
        val input = value.trim()
        val error = repository.validateAiInputSigns(input)
        _uiState.value = _uiState.value.copy(
            aiInputSigns = value,
            aiInputSignsError = error
        )

        if (input.isEmpty()) {
            markDirty(ScopeKeys.SYSTEM_SERVER)
            repository.saveAiInputSigns("")
            return
        }

        if (error == null) {
            markDirty(ScopeKeys.SYSTEM_SERVER)
            repository.saveAiInputSigns(input)
        }
    }

    fun setHalfWidthPunct(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(halfWidthPunct = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveHalfWidthPunct(enabled)
    }

    fun setHalfWidthPunctSigns(value: String) {
        val compact = HalfWidthPunctRules.filterSignInput(value)
        _uiState.value = _uiState.value.copy(halfWidthPunctSigns = compact)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveHalfWidthPunctSigns(compact)
    }

    fun setAllowUntrustedTouch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowUntrustedTouch = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAllowUntrustedTouch(enabled)
    }

    fun setAllowAllRestrictedSettings(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowAllRestrictedSettings = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAllowAllRestrictedSettings(enabled)
    }

    fun setAllowRelativeAppLaunch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowRelativeAppLaunch = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAllowRelativeAppLaunch(enabled)
    }

    fun setForceRelativeAppFreeform(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceRelativeAppFreeform = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveForceRelativeAppFreeform(enabled)
    }

    fun setDisableHbmThermalLimit(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableHbmThermalLimit = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveDisableHbmThermalLimit(enabled)
    }

    fun setDisableVolumeWarn(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableSafeVolumeWarn = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveDisableVolumeWarn(enabled)
    }

    fun setDisableAlertWindowNotification(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAlertWindowNotification = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveDisableAlertWindowNotification(enabled)
    }

    fun setClipboardAccessToastSuppress(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(clipboardAccessToastSuppress = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveClipboardAccessToastSuppress(enabled)
    }

    fun setClipboardAccessToastPackages(packageNames: List<String>) {
        _uiState.value = _uiState.value.copy(clipboardAccessToastPackages = packageNames)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveClipboardAccessToastPackages(packageNames)
    }

    fun loadUserInstalledPackageNames(): List<String> =
        repository.loadUserInstalledPackageNames()

    fun setFineVolumeSteps(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(fineVolumeSteps = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI)
        repository.saveFineVolumeSteps(enabled)
    }

    fun setVolumeKeyNonlinear(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeKeyNonlinear = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveVolumeKeyNonlinear(enabled)
    }

    fun setPenHapticRedirectEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(penHapticRedirect = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePenHapticRedirect(enabled)
    }

    fun addPenHapticRedirectRule(sourceId: Int) {
        if (_uiState.value.penHapticRedirectRules.any { it.sourceId == sourceId }) return
        val targetId = PenHapticWaveformCatalog.defaultTarget(sourceId) ?: return
        savePenHapticRedirectRules(
            _uiState.value.penHapticRedirectRules + PenHapticRedirectRule(sourceId, targetId)
        )
    }

    fun setPenHapticRedirectTarget(sourceId: Int, targetId: Int) {
        savePenHapticRedirectRules(
            _uiState.value.penHapticRedirectRules.map { rule ->
                if (rule.sourceId == sourceId) rule.copy(targetId = targetId) else rule
            }
        )
    }

    fun removePenHapticRedirectRule(sourceId: Int) {
        savePenHapticRedirectRules(
            _uiState.value.penHapticRedirectRules.filterNot { it.sourceId == sourceId }
        )
    }

    private fun savePenHapticRedirectRules(rules: List<PenHapticRedirectRule>) {
        _uiState.value = _uiState.value.copy(penHapticRedirectRules = rules)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePenHapticRedirectRules(rules)
    }

    fun setPkgMgrAllowDowngrade(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrAllowDowngrade = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrAllowDowngrade(enabled)
    }

    fun setPkgMgrBypassVerification(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassVerification = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrBypassVerification(enabled)
    }

    fun setPkgMgrDisableVerificationAgent(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrDisableVerificationAgent = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrDisableVerificationAgent(enabled)
    }

    fun setPkgMgrBypassDigest(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassDigest = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrBypassDigest(enabled)
    }

    fun setPkgMgrUsePreviousSignatures(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrUsePreviousSignatures = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrUsePreviousSignatures(enabled)
    }

    fun setPkgMgrBypassExactSigMatch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassExactSigMatch = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrBypassExactSigMatch(enabled)
    }

    fun setPkgMgrBypassSharedUser(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassSharedUser = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrBypassSharedUser(enabled)
    }

    fun setPkgMgrAllowHiddenApisSystemApps(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrAllowHiddenApisSystemApps = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrAllowHiddenApisSystemApps(enabled)
    }

    fun setPkgMgrBypassArscRestriction(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassArscRestriction = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.savePkgMgrBypassArscRestriction(enabled)
    }

    fun showAiInputInfoDialog() {
        _uiState.value = _uiState.value.copy(showAiInputInfoDialog = true)
    }

    fun dismissAiInputInfoDialog() {
        _uiState.value = _uiState.value.copy(showAiInputInfoDialog = false)
    }

    fun showRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.openScopeDialog())
    }

    fun dismissRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissScopeDialog())
    }

    fun toggleRestartScope(scope: Scope) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.toggleScope(scope))
    }

    fun confirmRestartSelection(onResult: (ScopeUtils.RestartResult) -> Unit) {
        val current = _uiState.value.restartState
        if (current.isRestarting || current.selectedRestartScopes.isEmpty()) return

        when (val plan = ScopeUtils.planRestart(current.selectedRestartScopes)) {
            ScopeUtils.RestartPlan.RebootSystem -> {
                _uiState.value = _uiState.value.copy(restartState = current.openSystemDialog())
            }
            is ScopeUtils.RestartPlan.RestartApps -> {
                _uiState.value = _uiState.value.copy(restartState = current.beginAppRestart())
                viewModelScope.launch(Dispatchers.IO) {
                    val result = repository.restartScopes(plan.scopes)
                    withContext(Dispatchers.Main) {
                        val latest = _uiState.value
                        _uiState.value = latest.copy(
                            restartState = latest.restartState.finishAppRestart(plan.scopes, result)
                        )
                        onResult(result)
                    }
                }
            }
        }
    }

    fun dismissRestartSystemDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissSystemDialog())
    }

    fun restartSystem(onFailure: (String) -> Unit) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.dismissSystemDialog())
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restartSystem()
            if (!result.isSuccess) {
                withContext(Dispatchers.Main) {
                    onFailure(result.error.ifBlank { result.output })
                }
            }
        }
    }

    companion object {
        private const val TAG = "FrameworkSettingsViewModel"
    }
}

data class FrameworkSettingsUiState(
    val forceImmersiveMode: Boolean = false,
    val keepRotation: Boolean = false,
    val workModePortrait: Boolean = false,
    val allowGetPackages: Boolean = false,
    val disableFlagSecure: Boolean = false,
    val bypassWeakBiometricTimeout: Boolean = false,
    val aiInputExpand: Boolean = false,
    val aiInputSigns: String = "",
    val aiInputSignsError: String? = null,
    val halfWidthPunct: Boolean = false,
    val halfWidthPunctSigns: String = PreferenceKeys.HALF_WIDTH_PUNCT_SIGNS.default,
    val showAiInputInfoDialog: Boolean = false,
    val forceOnOffAnimation: Boolean = false,
    val forceOnOffAnimationDuration: Int = 400,
    val allowUntrustedTouch: Boolean = false,
    val allowAllRestrictedSettings: Boolean = false,
    val allowRelativeAppLaunch: Boolean = false,
    val forceRelativeAppFreeform: Boolean = false,
    val disableHbmThermalLimit: Boolean = false,
    val disableSafeVolumeWarn: Boolean = false,
    val disableAlertWindowNotification: Boolean = false,
    val fineVolumeSteps: Boolean = false,
    val volumeKeyNonlinear: Boolean = false,
    val pkgMgrAllowDowngrade: Boolean = false,
    val pkgMgrBypassVerification: Boolean = false,
    val pkgMgrDisableVerificationAgent: Boolean = false,
    val pkgMgrBypassDigest: Boolean = false,
    val pkgMgrUsePreviousSignatures: Boolean = false,
    val pkgMgrBypassExactSigMatch: Boolean = false,
    val pkgMgrBypassSharedUser: Boolean = false,
    val pkgMgrAllowHiddenApisSystemApps: Boolean = false,
    val pkgMgrBypassArscRestriction: Boolean = false,
    val penHapticRedirect: Boolean = false,
    val penHapticRedirectRules: List<PenHapticRedirectRule> = emptyList(),
    val clipboardAccessToastSuppress: Boolean = false,
    val clipboardAccessToastPackages: List<String> = emptyList(),
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
)
