package com.qimian233.ztool.viewmodel

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.R
import com.qimian233.ztool.data.misc.FirmwareFetchResult
import com.qimian233.ztool.data.misc.MiscSettingsRepository
import com.qimian233.ztool.data.misc.OtaChangelogImportResult
import com.qimian233.ztool.data.misc.OtaChangelogQueryResult
import com.qimian233.ztool.data.misc.OtaChangelogRecoveryRepository
import com.qimian233.ztool.data.misc.OtaDeviceQueryContext
import com.qimian233.ztool.data.misc.OtaRemoteChangelog
import com.qimian233.ztool.data.misc.PcFlashFirmwareRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MiscSettingsViewModel(
    private val context: Context,
    private val repository: MiscSettingsRepository = MiscSettingsRepository(),
    private val firmwareRepository: PcFlashFirmwareRepository = PcFlashFirmwareRepository(context.applicationContext),
    private val otaChangelogRepository: OtaChangelogRecoveryRepository = OtaChangelogRecoveryRepository(context.applicationContext)
) : ViewModel() {
    private val _uiState = MutableStateFlow(MiscSettingsUiState())
    val uiState: StateFlow<MiscSettingsUiState> = _uiState.asStateFlow()

    private val _firmwareUiState = MutableStateFlow(PcFlashFirmwareUiState())
    val firmwareUiState: StateFlow<PcFlashFirmwareUiState> = _firmwareUiState.asStateFlow()

    private val _otaChangelogUiState = MutableStateFlow(OtaChangelogRecoveryUiState())
    val otaChangelogUiState: StateFlow<OtaChangelogRecoveryUiState> = _otaChangelogUiState.asStateFlow()

    init {
        loadCurrentSn()
        loadOtaDeviceContext()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val apiVersion = repository.getApiVersion()
            _uiState.value = _uiState.value.copy(
                apiVersion = apiVersion,
                showDeleteOtaPackageDialog = _uiState.value.showDeleteOtaPackageDialog,
                deleteOtaPackageInProgress = _uiState.value.deleteOtaPackageInProgress,
                deleteOtaPackageStatus = _uiState.value.deleteOtaPackageStatus,
                deleteOtaPackageMessage = _uiState.value.deleteOtaPackageMessage,
                fixNightModeOverrideInProgress = _uiState.value.fixNightModeOverrideInProgress
            )
        }
    }

    fun showDeleteOtaPackageConfirmDialog() {
        _uiState.value = _uiState.value.copy(showDeleteOtaPackageDialog = true)
    }

    fun dismissDeleteOtaPackageDialog() {
        _uiState.value = _uiState.value.copy(showDeleteOtaPackageDialog = false)
    }

    fun performDeleteOtaPackage() {
        _uiState.value = _uiState.value.copy(
            showDeleteOtaPackageDialog = false,
            deleteOtaPackageInProgress = true
        )
        repository.deleteOtaPackage { status, message ->
            Log.i(TAG, "Delete /data/ota_package: [$status] $message")
            _uiState.value = _uiState.value.copy(
                deleteOtaPackageInProgress = false,
                deleteOtaPackageStatus = status,
                deleteOtaPackageMessage = message
            )
        }
    }

    fun consumeDeleteOtaPackageResult() {
        _uiState.value = _uiState.value.copy(
            deleteOtaPackageStatus = null,
            deleteOtaPackageMessage = null
        )
    }

    /**
     * One-shot root fix: clears the ZUI-persisted night-mode override
     * (ui_night_mode_override_on/off) and retunes uimode so dark theme
     * auto switching ("sunset to sunrise") takes effect immediately.
     */
    fun fixNightModeOverride() {
        if (_uiState.value.fixNightModeOverrideInProgress) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(fixNightModeOverrideInProgress = true)
            val result = repository.fixNightModeOverride(context.applicationContext)
            _uiState.value = _uiState.value.copy(fixNightModeOverrideInProgress = false)
            launch(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (result.success) result.output else result.error,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun loadCurrentSn() {
        viewModelScope.launch(Dispatchers.IO) {
            val sn = firmwareRepository.loadCurrentSn()
            _firmwareUiState.value = _firmwareUiState.value.copy(
                currentSn = sn.orEmpty(),
                snInput = if (_firmwareUiState.value.snInput.isEmpty() && !sn.isNullOrEmpty()) {
                    sn
                } else {
                    _firmwareUiState.value.snInput
                }
            )
        }
    }

    fun setFirmwareSnInput(value: String) {
        _firmwareUiState.value = _firmwareUiState.value.copy(snInput = value)
    }

    fun fetchFirmware(emptySnMessage: String) {
        val sn = _firmwareUiState.value.snInput.trim().ifEmpty { _firmwareUiState.value.currentSn }
        if (sn.isEmpty()) {
            _firmwareUiState.value = _firmwareUiState.value.copy(errorDialogMessage = emptySnMessage)
            return
        }

        _firmwareUiState.value = _firmwareUiState.value.copy(isFetching = true)
        viewModelScope.launch(Dispatchers.IO) {
            val result = firmwareRepository.fetchFirmware(sn)
            _firmwareUiState.value = when (result) {
                is FirmwareFetchResult.Failure -> _firmwareUiState.value.copy(
                    isFetching = false,
                    errorDialogMessage = result.message
                )
                is FirmwareFetchResult.Success -> _firmwareUiState.value.copy(
                    isFetching = false,
                    firmwareResult = result.firmware
                )
            }
        }
    }

    fun dismissFirmwareErrorDialog() {
        _firmwareUiState.value = _firmwareUiState.value.copy(errorDialogMessage = null)
    }

    private fun loadOtaDeviceContext() {
        viewModelScope.launch(Dispatchers.IO) {
            val deviceContext = otaChangelogRepository.loadDeviceContext()
            _otaChangelogUiState.value = _otaChangelogUiState.value.copy(deviceContext = deviceContext)
        }
    }

    fun setOldVersionInput(value: String) {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(oldVersionInput = value)
    }

    fun queryOnlineChangelog() {
        val current = _otaChangelogUiState.value
        if (current.isQuerying || current.isChainQuerying || current.isImporting) return
        val oldVersion = current.oldVersionInput.trim()
        if (oldVersion.isEmpty()) {
            _otaChangelogUiState.value = current.copy(
                errorDialogMessage = context.getString(R.string.page_settings_misc_ota_changelog_empty_old_version_error)
            )
            return
        }
        _otaChangelogUiState.value = current.copy(isQuerying = true)
        viewModelScope.launch(Dispatchers.IO) {
            val deviceContext = _otaChangelogUiState.value.deviceContext
                ?: otaChangelogRepository.loadDeviceContext().also { loaded ->
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(deviceContext = loaded)
                }
            when (val result = otaChangelogRepository.queryFromServer(oldVersion, deviceContext)) {
                is OtaChangelogQueryResult.Found -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isQuerying = false,
                        pendingOnlineConfirm = result.data
                    )
                }
                is OtaChangelogQueryResult.NoUpdate -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isQuerying = false,
                        toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_no_update_message)
                    )
                }
                is OtaChangelogQueryResult.Failure -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isQuerying = false,
                        errorDialogMessage = result.message
                    )
                }
            }
        }
    }

    fun chainQueryFromIntermediate() {
        val state = _otaChangelogUiState.value
        val current = state.pendingOnlineConfirm ?: return
        if (state.isChainQuerying || state.isImporting) return
        if (current.updateToVersion.isBlank()) {
            _otaChangelogUiState.value = state.copy(
                toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_chain_not_found_message)
            )
            return
        }
        _otaChangelogUiState.value = state.copy(
            isChainQuerying = true,
            oldVersionInput = current.updateToVersion
        )
        viewModelScope.launch(Dispatchers.IO) {
            val deviceContext = _otaChangelogUiState.value.deviceContext
                ?: otaChangelogRepository.loadDeviceContext().also { loaded ->
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(deviceContext = loaded)
                }
            val visited = mutableSetOf(current.queriedFromVersion, current.updateToVersion)
            var cursor = current.updateToVersion
            var lastFound: OtaRemoteChangelog? = null
            repeat(MAX_CHAIN_HOPS) {
                when (val result = otaChangelogRepository.queryFromServer(cursor, deviceContext)) {
                    is OtaChangelogQueryResult.Found -> {
                        val next = result.data
                        if (next.matchesCurrentVersion) {
                            _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                                isChainQuerying = false,
                                oldVersionInput = next.queriedFromVersion,
                                pendingOnlineConfirm = next
                            )
                            return@launch
                        }
                        if (next.updateToVersion.isBlank() || !visited.add(next.updateToVersion)) {
                            _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                                isChainQuerying = false,
                                pendingOnlineConfirm = next,
                                toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_chain_not_found_message)
                            )
                            return@launch
                        }
                        lastFound = next
                        cursor = next.updateToVersion
                        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(oldVersionInput = cursor)
                    }
                    is OtaChangelogQueryResult.NoUpdate -> {
                        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                            isChainQuerying = false,
                            pendingOnlineConfirm = lastFound ?: current,
                            toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_chain_not_found_message)
                        )
                        return@launch
                    }
                    is OtaChangelogQueryResult.Failure -> {
                        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                            isChainQuerying = false,
                            pendingOnlineConfirm = lastFound ?: current,
                            toastMessage = result.message
                        )
                        return@launch
                    }
                }
            }
            _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                isChainQuerying = false,
                pendingOnlineConfirm = lastFound ?: current,
                toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_chain_max_hops_message)
            )
        }
    }

    fun confirmOnlineImport() {
        val state = _otaChangelogUiState.value
        val data = state.pendingOnlineConfirm ?: return
        if (state.isImporting || state.isChainQuerying) return
        _otaChangelogUiState.value = state.copy(isImporting = true)
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = otaChangelogRepository.importOnlineChangelog(data)) {
                is OtaChangelogImportResult.Success -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isImporting = false,
                        pendingOnlineConfirm = null,
                        toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_import_success_message)
                    )
                }
                is OtaChangelogImportResult.Failure -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isImporting = false,
                        errorDialogMessage = result.message
                    )
                }
            }
        }
    }

    fun dismissOnlineConfirmDialog() {
        val state = _otaChangelogUiState.value
        if (state.isImporting || state.isChainQuerying) return
        _otaChangelogUiState.value = state.copy(pendingOnlineConfirm = null)
    }

    fun openManualImportDialog() {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(showManualImportDialog = true)
    }

    fun dismissManualImportDialog() {
        if (_otaChangelogUiState.value.isImporting) return
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(showManualImportDialog = false)
    }

    fun setManualVersionInput(value: String) {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(manualVersionInput = value)
    }

    fun setManualContentInput(value: String) {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(manualContentInput = value)
    }

    fun confirmManualImport() {
        val state = _otaChangelogUiState.value
        if (state.isImporting || state.manualContentInput.isBlank()) return
        _otaChangelogUiState.value = state.copy(isImporting = true)
        viewModelScope.launch(Dispatchers.IO) {
            when (
                val result = otaChangelogRepository.importManualChangelog(
                    versionNumber = state.manualVersionInput,
                    content = state.manualContentInput
                )
            ) {
                is OtaChangelogImportResult.Success -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isImporting = false,
                        showManualImportDialog = false,
                        manualVersionInput = "",
                        manualContentInput = "",
                        toastMessage = context.getString(R.string.page_settings_misc_ota_changelog_import_success_message)
                    )
                }
                is OtaChangelogImportResult.Failure -> {
                    _otaChangelogUiState.value = _otaChangelogUiState.value.copy(
                        isImporting = false,
                        errorDialogMessage = result.message
                    )
                }
            }
        }
    }

    fun dismissOtaChangelogErrorDialog() {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(errorDialogMessage = null)
    }

    fun consumeOtaChangelogToast() {
        _otaChangelogUiState.value = _otaChangelogUiState.value.copy(toastMessage = null)
    }

    companion object {
        private const val TAG = "MiscVM"
        private const val MAX_CHAIN_HOPS = 10
    }
}

data class MiscSettingsUiState(
    val apiVersion: Int = 0,
    val showDeleteOtaPackageDialog: Boolean = false,
    val deleteOtaPackageInProgress: Boolean = false,
    val deleteOtaPackageStatus: String? = null,
    val deleteOtaPackageMessage: String? = null,
    val fixNightModeOverrideInProgress: Boolean = false
)

data class PcFlashFirmwareUiState(
    val snInput: String = "",
    val currentSn: String = "",
    val isFetching: Boolean = false,
    val firmwareResult: com.qimian233.ztool.data.misc.FirmwareResult? = null,
    val errorDialogMessage: String? = null
)

data class OtaChangelogRecoveryUiState(
    val deviceContext: OtaDeviceQueryContext? = null,
    val oldVersionInput: String = "",
    val isQuerying: Boolean = false,
    val isChainQuerying: Boolean = false,
    val isImporting: Boolean = false,
    val pendingOnlineConfirm: OtaRemoteChangelog? = null,
    val showManualImportDialog: Boolean = false,
    val manualVersionInput: String = "",
    val manualContentInput: String = "",
    val errorDialogMessage: String? = null,
    val toastMessage: String? = null
)
