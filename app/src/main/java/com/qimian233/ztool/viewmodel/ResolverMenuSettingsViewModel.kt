package com.qimian233.ztool.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.resolver.ResolverCandidate
import com.qimian233.ztool.data.resolver.ResolverRestartResult
import com.qimian233.ztool.data.resolver.ResolverRuleBucket
import com.qimian233.ztool.data.resolver.ResolverRules
import com.qimian233.ztool.data.resolver.ResolverSettingsRepository
import com.qimian233.ztool.data.resolver.ResolverSettingsSnapshot
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ResolverDialogKind {
    OpenPinned,
    OpenBlocked,
    SharePinned,
    ShareBlocked,
    DirectSharePinned,
    DirectShareBlocked
}

data class ResolverMenuSettingsUiState(
    val enabled: Boolean = false,
    val autoLaunchSingleOpen: Boolean = false,
    val hideAllDirectShare: Boolean = false,
    val shareDeleteScreenshotEnabled: Boolean = false,
    val shareDeleteScreenshotRemember: Boolean = false,
    val openPinned: List<String> = emptyList(),
    val openBlocked: List<String> = emptyList(),
    val sharePinned: List<String> = emptyList(),
    val shareBlocked: List<String> = emptyList(),
    val directSharePinned: List<String> = emptyList(),
    val directShareBlocked: List<String> = emptyList(),
    val openCandidates: List<ResolverCandidate> = emptyList(),
    val shareCandidates: List<ResolverCandidate> = emptyList(),
    val directShareCandidates: List<ResolverCandidate> = emptyList(),
    val observedOpenCount: Int = 0,
    val observedShareCount: Int = 0,
    val observedDirectShareCount: Int = 0,
    val isScanning: Boolean = false,
    val activeDialog: ResolverDialogKind? = null,
    val dirtyScopes: Set<Scope> = emptySet(),
    val selectedRestartScopes: Set<Scope> = emptySet(),
    val showRestartScopeDialog: Boolean = false,
    val showRestartSystemDialog: Boolean = false,
    val isRestarting: Boolean = false
)

/** ViewModel backing Share, Open-With, and Direct Share rule customization and discovery. */
class ResolverMenuSettingsViewModel(
    private val repository: ResolverSettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResolverMenuSettingsUiState())
    val uiState: StateFlow<ResolverMenuSettingsUiState> = _uiState.asStateFlow()

    fun loadSettings() {
        val snapshot = repository.loadSettings()
        applySnapshot(snapshot)
        scanTargets(forceRootEnrichment = false, snapshotOverride = snapshot)
    }

    fun refreshTargetsWithRoot() {
        val snapshot = repository.loadSettings()
        applySnapshot(snapshot)
        scanTargets(forceRootEnrichment = true, snapshotOverride = snapshot)
    }

    private fun applySnapshot(snapshot: ResolverSettingsSnapshot) {
        _uiState.value = _uiState.value.copy(
            enabled = snapshot.enabled,
            autoLaunchSingleOpen = snapshot.autoLaunchSingleOpen,
            hideAllDirectShare = snapshot.hideAllDirectShare,
            shareDeleteScreenshotEnabled = snapshot.shareDeleteScreenshotEnabled,
            shareDeleteScreenshotRemember = snapshot.shareDeleteScreenshotRemember,
            openPinned = snapshot.openPinned,
            openBlocked = snapshot.openBlocked,
            sharePinned = snapshot.sharePinned,
            shareBlocked = snapshot.shareBlocked,
            directSharePinned = snapshot.directSharePinned,
            directShareBlocked = snapshot.directShareBlocked,
            observedOpenCount = snapshot.observedOpenCount,
            observedShareCount = snapshot.observedShareCount,
            observedDirectShareCount = snapshot.observedDirectShareCount
        )
    }

    private fun scanTargets(
        forceRootEnrichment: Boolean,
        snapshotOverride: ResolverSettingsSnapshot? = null
    ) {
        _uiState.value = _uiState.value.copy(isScanning = true)
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = snapshotOverride ?: repository.loadSettings()
            val result = repository.scanTargets(snapshot, forceRootEnrichment)
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    openCandidates = result.openTargets,
                    shareCandidates = result.shareTargets,
                    directShareCandidates = result.directShareTargets,
                    observedOpenCount = snapshot.observedOpenCount,
                    observedShareCount = snapshot.observedShareCount,
                    observedDirectShareCount = snapshot.observedDirectShareCount,
                    isScanning = false
                )
            }
        }
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.dirtyScopes + scopes
        if (updated != current.dirtyScopes) {
            _uiState.value = current.copy(dirtyScopes = updated)
        }
    }

    fun setEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(enabled = enabled)
        markDirty(ScopeKeys.ZUI_RESOLVER, ScopeKeys.SYSTEM_SERVER)
        repository.saveEnabled(enabled)
    }

    fun setAutoLaunchSingleOpen(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoLaunchSingleOpen = enabled)
        markDirty(ScopeKeys.SYSTEM_SERVER)
        repository.saveAutoLaunchSingleOpen(enabled)
    }

    fun setHideAllDirectShare(hidden: Boolean) {
        _uiState.value = _uiState.value.copy(hideAllDirectShare = hidden)
        markDirty(ScopeKeys.ZUI_RESOLVER)
        repository.saveHideAllDirectShare(hidden)
    }

    fun setShareDeleteScreenshotEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(shareDeleteScreenshotEnabled = enabled)
        markDirty(ScopeKeys.ZUI_RESOLVER, ScopeKeys.SYSTEM_SERVER)
        repository.saveShareDeleteScreenshotEnabled(enabled)
    }

    fun setShareDeleteScreenshotRemember(remember: Boolean) {
        _uiState.value = _uiState.value.copy(shareDeleteScreenshotRemember = remember)
        markDirty(ScopeKeys.ZUI_RESOLVER)
        repository.saveShareDeleteScreenshotRemember(remember)
    }

    fun openDialog(kind: ResolverDialogKind) {
        _uiState.value = _uiState.value.copy(activeDialog = kind)
    }

    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(activeDialog = null)
    }

    fun toggleBlockedKey(kind: ResolverDialogKind, key: String) {
        val normalized = key.trim()
        if (normalized.isEmpty()) return
        when (kind) {
            ResolverDialogKind.OpenBlocked -> {
                val updated = toggleInList(_uiState.value.openBlocked, normalized)
                val cleanedPinned = _uiState.value.openPinned.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(openBlocked = updated, openPinned = cleanedPinned)
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.OpenBlocked, updated)
                repository.saveRuleList(ResolverRuleBucket.OpenPinned, cleanedPinned)
            }
            ResolverDialogKind.ShareBlocked -> {
                val updated = toggleInList(_uiState.value.shareBlocked, normalized)
                val cleanedPinned = _uiState.value.sharePinned.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(shareBlocked = updated, sharePinned = cleanedPinned)
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.ShareBlocked, updated)
                repository.saveRuleList(ResolverRuleBucket.SharePinned, cleanedPinned)
            }
            ResolverDialogKind.DirectShareBlocked -> {
                val updated = toggleInList(_uiState.value.directShareBlocked, normalized)
                val cleanedPinned = _uiState.value.directSharePinned.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(
                    directShareBlocked = updated,
                    directSharePinned = cleanedPinned
                )
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.DirectShareBlocked, updated)
                repository.saveRuleList(ResolverRuleBucket.DirectSharePinned, cleanedPinned)
            }
            else -> Unit
        }
    }

    fun addPinnedKey(kind: ResolverDialogKind, key: String) {
        val normalized = key.trim()
        if (normalized.isEmpty()) return
        when (kind) {
            ResolverDialogKind.OpenPinned -> {
                val current = _uiState.value.openPinned
                if (normalized in current) return
                val updated = current + normalized
                val cleanedBlocked = _uiState.value.openBlocked.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(openPinned = updated, openBlocked = cleanedBlocked)
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.OpenPinned, updated)
                repository.saveRuleList(ResolverRuleBucket.OpenBlocked, cleanedBlocked)
            }
            ResolverDialogKind.SharePinned -> {
                val current = _uiState.value.sharePinned
                if (normalized in current) return
                val updated = current + normalized
                val cleanedBlocked = _uiState.value.shareBlocked.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(sharePinned = updated, shareBlocked = cleanedBlocked)
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.SharePinned, updated)
                repository.saveRuleList(ResolverRuleBucket.ShareBlocked, cleanedBlocked)
            }
            ResolverDialogKind.DirectSharePinned -> {
                val current = _uiState.value.directSharePinned
                if (normalized in current) return
                val updated = current + normalized
                val cleanedBlocked = _uiState.value.directShareBlocked.filterNot { it == normalized }
                _uiState.value = _uiState.value.copy(
                    directSharePinned = updated,
                    directShareBlocked = cleanedBlocked
                )
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.DirectSharePinned, updated)
                repository.saveRuleList(ResolverRuleBucket.DirectShareBlocked, cleanedBlocked)
            }
            else -> Unit
        }
    }

    fun removePinnedKey(kind: ResolverDialogKind, key: String) {
        updatePinnedList(kind) { list -> list.filterNot { it == key } }
    }

    fun movePinnedKey(kind: ResolverDialogKind, index: Int, delta: Int) {
        updatePinnedList(kind) { list ->
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@updatePinnedList list
            list.toMutableList().apply {
                val item = removeAt(index)
                add(target, item)
            }
        }
    }

    fun clearRuleList(kind: ResolverDialogKind) {
        when (kind) {
            ResolverDialogKind.OpenPinned -> {
                if (_uiState.value.openPinned.isEmpty()) return
                _uiState.value = _uiState.value.copy(openPinned = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.OpenPinned, emptyList())
            }
            ResolverDialogKind.OpenBlocked -> {
                if (_uiState.value.openBlocked.isEmpty()) return
                _uiState.value = _uiState.value.copy(openBlocked = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.OpenBlocked, emptyList())
            }
            ResolverDialogKind.SharePinned -> {
                if (_uiState.value.sharePinned.isEmpty()) return
                _uiState.value = _uiState.value.copy(sharePinned = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.SharePinned, emptyList())
            }
            ResolverDialogKind.ShareBlocked -> {
                if (_uiState.value.shareBlocked.isEmpty()) return
                _uiState.value = _uiState.value.copy(shareBlocked = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.ShareBlocked, emptyList())
            }
            ResolverDialogKind.DirectSharePinned -> {
                if (_uiState.value.directSharePinned.isEmpty()) return
                _uiState.value = _uiState.value.copy(directSharePinned = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.DirectSharePinned, emptyList())
            }
            ResolverDialogKind.DirectShareBlocked -> {
                if (_uiState.value.directShareBlocked.isEmpty()) return
                _uiState.value = _uiState.value.copy(directShareBlocked = emptyList())
                markDirty(ScopeKeys.ZUI_RESOLVER)
                repository.saveRuleList(ResolverRuleBucket.DirectShareBlocked, emptyList())
            }
        }
    }

    fun clearObservedCache() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearObservedCache()
            val snapshot = repository.loadSettings()
            withContext(Dispatchers.Main) {
                applySnapshot(snapshot)
            }
            scanTargets(forceRootEnrichment = false, snapshotOverride = snapshot)
        }
    }

    fun showRestartScopeDialog() {
        val current = _uiState.value
        _uiState.value = current.copy(
            selectedRestartScopes = current.dirtyScopes,
            showRestartScopeDialog = true
        )
    }

    fun dismissRestartScopeDialog() {
        _uiState.value = _uiState.value.copy(showRestartScopeDialog = false)
    }

    fun toggleRestartScope(scope: Scope) {
        val current = _uiState.value
        val updated = if (scope in current.selectedRestartScopes) {
            current.selectedRestartScopes - scope
        } else {
            current.selectedRestartScopes + scope
        }
        _uiState.value = current.copy(selectedRestartScopes = updated)
    }

    fun confirmRestartSelection(onResult: (ResolverRestartResult) -> Unit) {
        val selected = _uiState.value.selectedRestartScopes
        if (selected.isEmpty()) return

        when (val plan = ScopeUtils.planRestart(selected)) {
            ScopeUtils.RestartPlan.RebootSystem -> {
                _uiState.value = _uiState.value.copy(
                    showRestartScopeDialog = false,
                    showRestartSystemDialog = true
                )
            }
            is ScopeUtils.RestartPlan.RestartApps -> {
                _uiState.value = _uiState.value.copy(
                    showRestartScopeDialog = false,
                    isRestarting = true
                )
                viewModelScope.launch(Dispatchers.IO) {
                    val result = repository.restartScopes(plan.scopes)
                    withContext(Dispatchers.Main) {
                        val succeededScopes = when (result) {
                            ResolverRestartResult.Success -> plan.scopes.toSet()
                            is ResolverRestartResult.PartialSuccess ->
                                plan.scopes.filterNot { it.packageName in result.failed }.toSet()
                            is ResolverRestartResult.Failure -> emptySet()
                        }
                        val current = _uiState.value
                        _uiState.value = current.copy(
                            isRestarting = false,
                            dirtyScopes = current.dirtyScopes - succeededScopes
                        )
                        onResult(result)
                    }
                }
            }
        }
    }

    fun dismissRestartSystemDialog() {
        _uiState.value = _uiState.value.copy(showRestartSystemDialog = false)
    }

    fun restartSystem(onFailure: (String) -> Unit) {
        _uiState.value = _uiState.value.copy(showRestartSystemDialog = false)
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.restartSystem()
            if (!result.isSuccess) {
                withContext(Dispatchers.Main) {
                    onFailure(result.error.ifBlank { result.output })
                }
            }
        }
    }

    private inline fun updatePinnedList(
        kind: ResolverDialogKind,
        transform: (List<String>) -> List<String>
    ) {
        when (kind) {
            ResolverDialogKind.OpenPinned -> {
                val previous = _uiState.value.openPinned
                val updated = transform(previous)
                if (updated != previous) {
                    _uiState.value = _uiState.value.copy(openPinned = updated)
                    markDirty(ScopeKeys.ZUI_RESOLVER)
                    repository.saveRuleList(ResolverRuleBucket.OpenPinned, updated)
                }
            }
            ResolverDialogKind.SharePinned -> {
                val previous = _uiState.value.sharePinned
                val updated = transform(previous)
                if (updated != previous) {
                    _uiState.value = _uiState.value.copy(sharePinned = updated)
                    markDirty(ScopeKeys.ZUI_RESOLVER)
                    repository.saveRuleList(ResolverRuleBucket.SharePinned, updated)
                }
            }
            ResolverDialogKind.DirectSharePinned -> {
                val previous = _uiState.value.directSharePinned
                val updated = transform(previous)
                if (updated != previous) {
                    _uiState.value = _uiState.value.copy(directSharePinned = updated)
                    markDirty(ScopeKeys.ZUI_RESOLVER)
                    repository.saveRuleList(ResolverRuleBucket.DirectSharePinned, updated)
                }
            }
            else -> Unit
        }
    }

    private fun toggleInList(list: List<String>, item: String): List<String> =
        if (item in list) list.filterNot { it == item } else list + item

    companion object {
        fun packageRuleKey(packageName: String, isDirectShare: Boolean): String =
            if (isDirectShare) {
                ResolverRules.directSharePackageWildcard(packageName)
            } else {
                ResolverRules.packageWildcardKey(packageName)
            }
    }
}
