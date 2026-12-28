package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.pen.PenHapticRedirectRule
import com.qimian233.ztool.data.pen.PenHapticWaveformIds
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

    fun setKeepRotation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(keepRotation = enabled)
        repository.saveKeepRotation(enabled)
    }

    fun setForceImmersiveMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceImmersiveMode = enabled)
        repository.saveForceImmersiveMode(enabled)
    }

    fun setWorkModePortrait(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(workModePortrait = enabled)
        repository.saveWorkModePortrait(enabled)
    }

    fun setAllowGetPackages(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowGetPackages = enabled)
        repository.saveAllowGetPackages(enabled)
    }

    fun setDisableFlagSecure(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableFlagSecure = enabled)
        repository.saveDisableFlagSecure(enabled)
    }

    fun setBypassWeakBiometricTimeout(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bypassWeakBiometricTimeout = enabled)
        repository.saveBypassWeakBiometricTimeout(enabled)
    }

    fun setPreventFreewriteImeHijack(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(preventFreewriteImeHijack = enabled)
        repository.savePreventFreewriteImeHijack(enabled)
    }

    fun setDisableSoftKeyboardSuppression(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableSoftKeyboardSuppression = enabled)
        repository.saveDisableSoftKeyboardSuppression(enabled)
    }

    fun setForceOnOffAnimation(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceOnOffAnimation = enabled)
        repository.saveForceScreenOnOffAnimation(enabled)
    }

    fun setOnOffScreenAnimationDuration(value: Int) {
        val snappedValue = repository.normalizeScreenOnOffAnimationDuration(value)
        _uiState.value = _uiState.value.copy(forceOnOffAnimationDuration = snappedValue)
        repository.saveScreenOnOffAnimationDuration(snappedValue)
    }

    fun setAiInputExpand(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(
            aiInputExpand = enabled,
            aiInputSignsError = if (enabled) _uiState.value.aiInputSignsError else null
        )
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
            repository.saveAiInputSigns("")
            return
        }

        if (error == null) {
            repository.saveAiInputSigns(input)
        }
    }

    fun setHalfWidthPunct(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(halfWidthPunct = enabled)
        repository.saveHalfWidthPunct(enabled)
    }

    fun setHalfWidthPunctSigns(value: String) {
        val compact = HalfWidthPunctRules.filterSignInput(value)
        _uiState.value = _uiState.value.copy(halfWidthPunctSigns = compact)
        repository.saveHalfWidthPunctSigns(compact)
    }

    fun setAllowUntrustedTouch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowUntrustedTouch = enabled)
        repository.saveAllowUntrustedTouch(enabled)
    }

    fun setAllowAllRestrictedSettings(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowAllRestrictedSettings = enabled)
        repository.saveAllowAllRestrictedSettings(enabled)
    }

    fun setAllowRelativeAppLaunch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(allowRelativeAppLaunch = enabled)
        repository.saveAllowRelativeAppLaunch(enabled)
    }

    fun setForceRelativeAppFreeform(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceRelativeAppFreeform = enabled)
        repository.saveForceRelativeAppFreeform(enabled)
    }

    fun setDisableHbmThermalLimit(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableHbmThermalLimit = enabled)
        repository.saveDisableHbmThermalLimit(enabled)
    }

    fun setDisableVolumeWarn(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableSafeVolumeWarn = enabled)
        repository.saveDisableVolumeWarn(enabled)
    }

    fun setDisableAlertWindowNotification(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableAlertWindowNotification = enabled)
        repository.saveDisableAlertWindowNotification(enabled)
    }

    fun setClipboardAccessToastSuppress(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(clipboardAccessToastSuppress = enabled)
        repository.saveClipboardAccessToastSuppress(enabled)
    }

    fun setClipboardAccessToastPackages(packageNames: List<String>) {
        _uiState.value = _uiState.value.copy(clipboardAccessToastPackages = packageNames)
        repository.saveClipboardAccessToastPackages(packageNames)
    }

    fun loadUserInstalledPackageNames(): List<String> =
        repository.loadUserInstalledPackageNames()

    fun setFineVolumeSteps(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(fineVolumeSteps = enabled)
        repository.saveFineVolumeSteps(enabled)
    }

    fun setVolumeKeyNonlinear(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(volumeKeyNonlinear = enabled)
        repository.saveVolumeKeyNonlinear(enabled)
    }

    fun setPenHapticRedirectEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(penHapticRedirect = enabled)
        repository.savePenHapticRedirect(enabled)
    }

    fun addPenHapticRedirectRule(sourceId: Int, targetId: Int) {
        val current = _uiState.value.penHapticRedirectRules
        if (!isValidPenHapticPair(sourceId, targetId)) return
        if (current.any { it.sourceId == sourceId }) return
        savePenHapticRedirectRules(current + PenHapticRedirectRule(sourceId, targetId))
    }

    fun updatePenHapticRedirectRule(originalSourceId: Int, newSourceId: Int, newTargetId: Int) {
        val current = _uiState.value.penHapticRedirectRules
        if (!isValidPenHapticPair(newSourceId, newTargetId)) return
        if (current.none { it.sourceId == originalSourceId }) return
        if (newSourceId != originalSourceId && current.any { it.sourceId == newSourceId }) return
        savePenHapticRedirectRules(
            current.map { rule ->
                if (rule.sourceId == originalSourceId) {
                    PenHapticRedirectRule(newSourceId, newTargetId)
                } else {
                    rule
                }
            }
        )
    }

    private fun isValidPenHapticPair(sourceId: Int, targetId: Int): Boolean {
        if (sourceId == targetId) return false
        val kind = PenHapticWaveformIds.kindOf(sourceId) ?: return false
        return kind == PenHapticWaveformIds.kindOf(targetId)
    }

    fun removePenHapticRedirectRule(sourceId: Int) {
        savePenHapticRedirectRules(
            _uiState.value.penHapticRedirectRules.filterNot { it.sourceId == sourceId }
        )
    }

    private fun savePenHapticRedirectRules(rules: List<PenHapticRedirectRule>) {
        _uiState.value = _uiState.value.copy(penHapticRedirectRules = rules)
        repository.savePenHapticRedirectRules(rules)
    }

    fun setPkgMgrAllowDowngrade(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrAllowDowngrade = enabled)
        repository.savePkgMgrAllowDowngrade(enabled)
    }

    fun setPkgMgrBypassVerification(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassVerification = enabled)
        repository.savePkgMgrBypassVerification(enabled)
    }

    fun setPkgMgrDisableVerificationAgent(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrDisableVerificationAgent = enabled)
        repository.savePkgMgrDisableVerificationAgent(enabled)
    }

    fun setPkgMgrBypassDigest(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassDigest = enabled)
        repository.savePkgMgrBypassDigest(enabled)
    }

    fun setPkgMgrUsePreviousSignatures(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrUsePreviousSignatures = enabled)
        repository.savePkgMgrUsePreviousSignatures(enabled)
    }

    fun setPkgMgrBypassExactSigMatch(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassExactSigMatch = enabled)
        repository.savePkgMgrBypassExactSigMatch(enabled)
    }

    fun setPkgMgrBypassSharedUser(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassSharedUser = enabled)
        repository.savePkgMgrBypassSharedUser(enabled)
    }

    fun setPkgMgrAllowHiddenApisSystemApps(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrAllowHiddenApisSystemApps = enabled)
        repository.savePkgMgrAllowHiddenApisSystemApps(enabled)
    }

    fun setPkgMgrBypassArscRestriction(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(pkgMgrBypassArscRestriction = enabled)
        repository.savePkgMgrBypassArscRestriction(enabled)
    }

    fun showAiInputInfoDialog() {
        _uiState.value = _uiState.value.copy(showAiInputInfoDialog = true)
    }

    fun dismissAiInputInfoDialog() {
        _uiState.value = _uiState.value.copy(showAiInputInfoDialog = false)
    }

    fun showRestartScopeDialog(availableScopes: List<Scope>) {
        val current = _uiState.value
        _uiState.value = current.copy(restartState = current.restartState.openScopeDialog(availableScopes))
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
                            restartState = latest.restartState.finishAppRestart()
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
    val preventFreewriteImeHijack: Boolean = false,
    val disableSoftKeyboardSuppression: Boolean = false,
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
