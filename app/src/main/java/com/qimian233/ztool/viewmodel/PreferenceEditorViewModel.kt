package com.qimian233.ztool.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.preferences.PreferenceEditOutcome
import com.qimian233.ztool.data.preferences.PreferenceEditorDataSource
import com.qimian233.ztool.data.preferences.PreferenceEditorFailureReason
import com.qimian233.ztool.data.preferences.PreferenceEditorRepository
import com.qimian233.ztool.data.preferences.PreferenceEditorTarget
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Confirmation the editor raised before executing a write/delete; rendered as
 * a dialog by the screen and resolved via [confirmPending] / [dismissPending].
 */
sealed interface PreferenceEditorPendingConfirm {
    data class UnregisteredWrite(val key: String, val rawValue: String) :
        PreferenceEditorPendingConfirm

    data class DeleteRegisteredKey(val key: String) : PreferenceEditorPendingConfirm
}

/** One stored preference row shown in the editor list. */
data class PreferenceEditorEntry(
    val key: String,
    val value: Any?,
    val typeName: String
)

data class PreferenceEditorUiState(
    val target: PreferenceEditorTarget = PreferenceEditorTarget.XPOSED_MODULE_CONFIG,
    val keyText: String = "",
    val valueText: String = "",
    val outcome: PreferenceEditOutcome? = null,
    val entries: List<PreferenceEditorEntry> = emptyList(),
    val pendingConfirm: PreferenceEditorPendingConfirm? = null
) {
    val selectedKey: String?
        get() = keyText.trim().takeIf { it.isNotEmpty() }
}

/**
 * ViewModel for the SharedPreference Editor screen. All preference I/O runs on
 * [ioDispatcher] through [PreferenceEditorDataSource].
 */
class PreferenceEditorViewModel internal constructor(
    private val repository: PreferenceEditorDataSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scopeOverride: CoroutineScope? = null
) : ViewModel() {

    constructor(context: Context) : this(
        repository = PreferenceEditorRepository(context.applicationContext)
    )

    private val workScope: CoroutineScope
        get() = scopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow(PreferenceEditorUiState())
    val uiState: StateFlow<PreferenceEditorUiState> = _uiState.asStateFlow()

    init {
        refreshEntries()
    }

    fun selectTarget(target: PreferenceEditorTarget) {
        _uiState.update {
            it.copy(target = target, outcome = null, entries = emptyList())
        }
        refreshEntries()
    }

    fun updateKeyText(text: String) = _uiState.update { it.copy(keyText = text) }

    fun selectEntry(key: String) = _uiState.update { it.copy(keyText = key) }

    fun updateValueText(text: String) = _uiState.update { it.copy(valueText = text) }

    fun refreshEntries() {
        val target = _uiState.value.target
        workScope.launch(ioDispatcher) {
            val result = repository.listAll(target)
            if (result is PreferenceEditOutcome.ListAll) {
                val mapped = result.entries.toEditorEntries()
                _uiState.update { current ->
                    if (current.target == target) current.copy(entries = mapped) else current
                }
            }
        }
    }

    fun read() {
        val key = currentKey() ?: return
        runOperation { target -> repository.read(target, key) }
    }

    fun write() {
        val state = _uiState.value
        val key = currentKey() ?: return
        if (!repository.isRegisteredKey(state.target, key)) {
            _uiState.update {
                it.copy(
                    pendingConfirm = PreferenceEditorPendingConfirm.UnregisteredWrite(
                        key, state.valueText
                    )
                )
            }
            return
        }
        performWrite(key, state.valueText)
    }

    fun delete() {
        val state = _uiState.value
        val key = currentKey() ?: return
        if (repository.isRegisteredKey(state.target, key)) {
            _uiState.update {
                it.copy(pendingConfirm = PreferenceEditorPendingConfirm.DeleteRegisteredKey(key))
            }
            return
        }
        performDelete(key)
    }

    fun listAll() {
        val target = _uiState.value.target
        workScope.launch(ioDispatcher) {
            val result = repository.listAll(target)
            _uiState.update { current ->
                if (current.target != target) return@update current
                when (result) {
                    is PreferenceEditOutcome.ListAll -> current.copy(
                        entries = result.entries.toEditorEntries(),
                        outcome = null
                    )
                    else -> current.copy(outcome = result)
                }
            }
        }
    }

    fun confirmPending() {
        val pending = _uiState.value.pendingConfirm ?: return
        _uiState.update { it.copy(pendingConfirm = null) }
        when (pending) {
            is PreferenceEditorPendingConfirm.UnregisteredWrite ->
                performWrite(pending.key, pending.rawValue, allowUnregistered = true)
            is PreferenceEditorPendingConfirm.DeleteRegisteredKey ->
                performDelete(pending.key)
        }
    }

    fun dismissPending() = _uiState.update { it.copy(pendingConfirm = null) }

    private fun performWrite(
        key: String,
        rawValue: String,
        allowUnregistered: Boolean = false
    ) {
        runMutation { target -> repository.write(target, key, rawValue, allowUnregistered) }
    }

    private fun performDelete(key: String) {
        runMutation { target -> repository.delete(target, key) }
    }

    private fun currentKey(): String? {
        val key = _uiState.value.keyText.trim()
        if (key.isEmpty()) {
            _uiState.update {
                it.copy(
                    outcome = PreferenceEditOutcome.Failure(
                        PreferenceEditorFailureReason.KEY_NOT_FOUND,
                        "key is blank"
                    )
                )
            }
            return null
        }
        return key
    }

    private fun runOperation(operation: (PreferenceEditorTarget) -> PreferenceEditOutcome) {
        val target = _uiState.value.target
        workScope.launch(ioDispatcher) {
            val outcome = operation(target)
            _uiState.update { current ->
                if (current.target == target) current.copy(outcome = outcome) else current
            }
        }
    }

    private fun runMutation(operation: (PreferenceEditorTarget) -> PreferenceEditOutcome) {
        val target = _uiState.value.target
        workScope.launch(ioDispatcher) {
            val outcome = operation(target)
            val refreshed = if (
                outcome is PreferenceEditOutcome.Write || outcome is PreferenceEditOutcome.Delete
            ) {
                (repository.listAll(target) as? PreferenceEditOutcome.ListAll)
                    ?.entries
                    ?.toEditorEntries()
            } else {
                null
            }
            _uiState.update { current ->
                if (current.target == target) {
                    current.copy(
                        outcome = outcome,
                        entries = refreshed ?: current.entries
                    )
                } else {
                    current
                }
            }
        }
    }
}

private fun Map<String, Any>.toEditorEntries(): List<PreferenceEditorEntry> =
    entries.map { (key, value) ->
        PreferenceEditorEntry(
            key = key,
            value = value,
            typeName = value.javaClass.simpleName
        )
    }
