package com.qimian233.ztool.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qimian233.ztool.data.freeform.LauncherFreeformTriggerConfig
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.WallpaperZoomModes
import com.qimian233.ztool.data.launcher.ExternalGridInputs
import com.qimian233.ztool.data.launcher.GridCounts
import com.qimian233.ztool.data.launcher.IconPackInfo
import com.qimian233.ztool.data.launcher.LauncherGridResolver
import com.qimian233.ztool.data.launcher.LauncherPreviewRepository
import com.qimian233.ztool.data.launcher.LauncherSettingsRepository
import com.qimian233.ztool.utils.ScopeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherSettingsViewModel(
    private val repository: LauncherSettingsRepository,
    private val previewRepository: LauncherPreviewRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LauncherSettingsUiState())
    val uiState: StateFlow<LauncherSettingsUiState> = _uiState.asStateFlow()

    private var externalGridInputs = ExternalGridInputs(
        systemLayoutName = null,
        providerLayouts = emptyList()
    )

    fun loadSettings() {
        try {
            val current = _uiState.value
            _uiState.value = repository.loadState().copy(restartState = current.restartState)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load launcher settings", e)
        }
        loadInstalledIconPacks()
        refreshExternalGridInputs()
    }

    private fun markDirty(vararg scopes: Scope) {
        val current = _uiState.value
        val updated = current.restartState.markDirty(*scopes)
        if (updated != current.restartState) {
            _uiState.value = current.copy(restartState = updated)
        }
    }

    /** PackageManager queries are off-main; the picker simply appears when done. */
    private fun loadInstalledIconPacks() {
        viewModelScope.launch(Dispatchers.IO) {
            val packs = try {
                repository.loadInstalledIconPacks()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load icon packs", e)
                emptyList()
            }
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(iconPacks = packs)
            }
        }
    }

    /** Reads the launcher-side layout facts, then re-resolves the preview grid. */
    private fun refreshExternalGridInputs() {
        viewModelScope.launch(Dispatchers.IO) {
            val inputs = try {
                previewRepository.readExternalInputs()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read launcher grid inputs", e)
                ExternalGridInputs(systemLayoutName = null, providerLayouts = emptyList())
            }
            withContext(Dispatchers.Main) {
                externalGridInputs = inputs
                applyPreviewGrid()
            }
        }
    }

    /** Cheap and main-thread safe: the resolver is pure and the external inputs are cached. */
    private fun applyPreviewGrid() {
        val state = _uiState.value
        val resolved = LauncherGridResolver.resolve(
            customGridEnabled = state.customGridSize,
            customColumns = state.customGridColumn,
            customRows = state.customGridRow,
            external = externalGridInputs
        )
        Log.d(TAG, "preview grid ${resolved.counts} from ${resolved.source}")
        _uiState.value = state.copy(previewGrid = resolved.counts)
    }

    fun setForceStopMode(mode: ForceStopMode) {
        _uiState.value = _uiState.value.copy(forceStopMode = mode)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveForceStopMode(mode)
    }

    fun setForceStopWhitelist(packageNames: List<String>) {
        packageNames.forEach {
            Log.d(TAG, "Selected protected app package: $it")
        }
        _uiState.value = _uiState.value.copy(forceStopWhitelist = packageNames)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveForceStopWhitelist(packageNames)
    }

    fun loadUserInstalledPackageNames(): List<String> {
        return repository.loadUserInstalledPackageNames()
    }

    fun setMoreBigDock(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(moreBigDock = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveMoreBigDock(enabled)
    }

    fun setForceFreeformEntry(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(forceFreeformEntry = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveForceFreeformEntry(enabled)
    }

    fun setCustomGridSize(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(customGridSize = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveCustomGridSize(enabled)
        applyPreviewGrid()
    }

    fun setCustomGridRow(value: Int) {
        val current = _uiState.value
        val row = value.coerceIn(LauncherSettingsRepository.GRID_MIN, LauncherSettingsRepository.GRID_MAX)
        _uiState.value = current.copy(customGridRow = row)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveGridValues(row, current.customGridColumn)
        applyPreviewGrid()
    }

    fun setCustomGridColumn(value: Int) {
        val current = _uiState.value
        val column = value.coerceIn(LauncherSettingsRepository.GRID_MIN, LauncherSettingsRepository.GRID_MAX)
        _uiState.value = current.copy(customGridColumn = column)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveGridValues(current.customGridRow, column)
        applyPreviewGrid()
    }

    fun setCleanSearch(value: Boolean) {
        _uiState.value = _uiState.value.copy(cleanGlobalSearch = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveCleanSearch(value)
    }

    fun setRemoveSearchRecommend(value: Boolean) {
        _uiState.value = _uiState.value.copy(removeSearchRecommend = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveRemoveSearchRecommend(value)
    }

    fun setRemoveHotWordView(value: Boolean) {
        _uiState.value = _uiState.value.copy(removeHotWordView = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveRemoveHotWordView(value)
    }

    fun setShowRamInfo(value: Boolean) {
        _uiState.value = _uiState.value.copy(showRamInfo = value)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveShowRamInfo(value)
    }

    fun setBeautifyRamInfo(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(beautifyRamInfo = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBeautifyRamInfo(enabled)
    }

    fun setLauncherNoLabelMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(noLabelMode = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveLauncherNoLabelMode(enabled)
    }

    fun setLauncherDrawerNoLabelMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(drawerNoLabelMode = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveLauncherDrawerNoLabelMode(enabled)
    }

    fun setCloudFolderAutoDismiss(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(cloudFolderDismiss = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveCloudFolderAutoDismiss(enabled)
    }

    fun setLauncherHideBluePoint(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hideBluePoint = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveLauncherHideBluePoint(enabled)
    }

    fun setDisableRecentAppDisplay(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableRecentAppDisplay = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveDisableRecentAppDisplay(enabled)
    }

    fun setLauncherBatchUninstall(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(launcherBatchUninstall = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveLauncherBatchUninstall(enabled)
    }

    fun setBigFolderAlign(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderAlign = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderAlign(enabled)
    }

    fun setBigFolderSquareStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderSquareStyle = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderSquareStyle(enabled)
    }

    fun setBigFolderStripStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderStripStyle = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderStripStyle(enabled)
    }

    fun setBigFolderWideStyle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderWideStyle = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderWideStyle(enabled)
    }

    fun setBigFolderExternalTitle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderExternalTitle = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderExternalTitle(enabled)
    }

    fun setAppIconUnmask(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appIconUnmask = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveAppIconUnmask(enabled)
    }

    fun setAppIconUnmaskDynamic(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(appIconUnmaskDynamic = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveAppIconUnmaskDynamic(enabled)
    }

    fun setWideGrid(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(wideGrid = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveWideGrid(enabled)
    }

    fun setWideGridSquare(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(wideGridSquare = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveWideGridSquare(enabled)
    }

    fun setWideGridSideInset(inset: Int) {
        _uiState.value = _uiState.value.copy(wideGridSideInset = inset)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveWideGridSideInset(inset)
    }

    /** Writes the ColorOS-like side inset for this screen; takes effect after a restart. */
    fun applyColorOsSideInsetPreset() {
        setWideGridSideInset(repository.paritySideInsetDp())
    }

    fun setBigFolderBlurGuard(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(bigFolderBlurGuard = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveBigFolderBlurGuard(enabled)
    }

    fun setIconScaleOverride(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(iconScaleOverride = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveIconScaleOverride(enabled)
    }

    fun setIconScaleValue(scale: Float) {
        _uiState.value = _uiState.value.copy(iconScaleValue = scale)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveIconScaleValue(scale)
    }

    fun setIconPackEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(iconPackEnabled = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveIconPackEnabled(enabled)
    }

    fun setIconPackPackage(packageName: String) {
        _uiState.value = _uiState.value.copy(iconPackPackage = packageName)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveIconPackPackage(packageName)
    }

    fun setQuickstepWallpaperZoom(enabled: Boolean) {
        val current = _uiState.value
        _uiState.value = current.copy(quickstepWallpaperZoom = enabled)
        if (WallpaperZoomModes.isContinuous(current.quickstepWallpaperZoomMode)) {
            markDirty(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_SERVER)
        } else {
            markDirty(ScopeKeys.LAUNCHER)
        }
        repository.saveQuickstepWallpaperZoom(enabled)
    }

    fun setQuickstepWallpaperZoomMode(mode: String) {
        val current = _uiState.value
        val previous = current.quickstepWallpaperZoomMode
        val normalized = WallpaperZoomModes.normalizeQuickstep(mode)
        _uiState.value = current.copy(quickstepWallpaperZoomMode = normalized)
        if (WallpaperZoomModes.isContinuous(previous) || WallpaperZoomModes.isContinuous(normalized)) {
            markDirty(ScopeKeys.LAUNCHER, ScopeKeys.SYSTEM_SERVER)
        } else {
            markDirty(ScopeKeys.LAUNCHER)
        }
        repository.saveQuickstepWallpaperZoomMode(normalized)
    }

    fun setDisableDockBar(enabled: Boolean) {
        val showWarning = repository.saveDisableDockBar(enabled)
        val current = _uiState.value
        _uiState.value = if (enabled) {
            current.copy(
                disableDockBar = true,
                moreBigDock = false,
                showDisableDockWarningDialog = showWarning
            )
        } else {
            current.copy(
                disableDockBar = false,
                moreBigDock = current.moreBigDock,
                showDisableDockWarningDialog = false
            )
        }
        markDirty(ScopeKeys.LAUNCHER)
    }

    fun setDisableDockBackground(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(disableDockBackground = enabled)
        markDirty(ScopeKeys.LAUNCHER)
        repository.saveDisableDockBackground(enabled)
    }

    fun dismissDisableDockWarningDialog() {
        _uiState.value = _uiState.value.copy(showDisableDockWarningDialog = false)
    }

    fun confirmDisableDockWarning() {
        repository.saveDisableDockWarningConfirmed()
        _uiState.value = _uiState.value.copy(showDisableDockWarningDialog = false)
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
        private const val TAG = "LauncherSettings"
    }
}

enum class ForceStopMode {
    Default,
    AllApps,
    Whitelist
}

data class LauncherSettingsUiState(
    val forceStopMode: ForceStopMode = ForceStopMode.Default,
    val forceStopWhitelist: List<String> = emptyList(),
    val moreBigDock: Boolean = false,
    val forceFreeformEntry: Boolean = false,
    val freeformSwipeTrigger: Boolean = false,
    val freeformSwipeTopPercent: Int = LauncherFreeformTriggerConfig.TOP_PERCENT_DEFAULT,
    val freeformSwipeLeftPercent: Int = LauncherFreeformTriggerConfig.LEFT_PERCENT_DEFAULT,
    val freeformSwipeRightPercent: Int = LauncherFreeformTriggerConfig.RIGHT_PERCENT_DEFAULT,
    val freeformSwipeRounded: Boolean = false,
    val freeformSwipeCornerRadiusDp: Int = LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_DEFAULT,
    val customGridSize: Boolean = false,
    val customGridRow: Int = 4,
    val customGridColumn: Int = 6,
    val cleanGlobalSearch: Boolean = false,
    val removeHotWordView: Boolean = false,
    val removeSearchRecommend: Boolean = false,
    val showRamInfo : Boolean = false,
    val beautifyRamInfo : Boolean = false,
    val disableDockBar: Boolean = false,
    val disableDockBackground: Boolean = false,
    val showDisableDockWarningDialog: Boolean = false,
    val restartState: ScopeRestartUiState = ScopeRestartUiState(),
    val noLabelMode: Boolean = false,
    val drawerNoLabelMode: Boolean = false,
    val hideBluePoint: Boolean = false,
    val cloudFolderDismiss: Boolean = false,
    val disableRecentAppDisplay: Boolean = false,
    val launcherBatchUninstall: Boolean = false,
    val bigFolderAlign: Boolean = false,
    val bigFolderSquareStyle: Boolean = false,
    val bigFolderStripStyle: Boolean = false,
    val bigFolderWideStyle: Boolean = false,
    val bigFolderExternalTitle: Boolean = false,
    /** Host big-folder blur crash guard; on by default (key launcher_big_folder_blur_guard). */
    val bigFolderBlurGuard: Boolean = true,
    val appIconUnmask: Boolean = false,
    val appIconUnmaskDynamic: Boolean = false,
    val wideGrid: Boolean = false,
    val wideGridSquare: Boolean = false,
    val wideGridSideInset: Int = 0,
    val iconScaleOverride: Boolean = false,
    val iconScaleValue: Float = 1.0f,
    val iconPackEnabled: Boolean = false,
    /** Selected icon pack package name; empty means "no icon pack". */
    val iconPackPackage: String = "",
    val iconPacks: List<IconPackInfo> = emptyList(),
    val quickstepWallpaperZoom: Boolean = false,
    val quickstepWallpaperZoomMode: String = WallpaperZoomModes.CONTINUOUS,
    /** Fallback until the launcher-side layout facts are read; see [LauncherGridResolver]. */
    val previewGrid: GridCounts = LauncherGridResolver.FALLBACK,
) {
    val forceStopWhitelistCount: Int
        get() = forceStopWhitelist.size

    /** Rendering model of the desktop preview, derived from the fields above. */
    val previewConfig: LauncherPreviewConfig
        get() = LauncherPreviewConfig(
            columns = previewGrid.columns,
            rows = previewGrid.rows,
            wideGrid = wideGrid,
            wideGridSideInset = wideGridSideInset,
            squareCells = wideGrid && wideGridSquare,
            // The icon-scale hook only applies while the override switch is on.
            iconScale = if (iconScaleOverride) iconScaleValue else 1f,
            noLabel = noLabelMode,
            bluePointVisible = !hideBluePoint,
            dockVisible = !disableDockBar,
            // The background hook leaves dock geometry alone, so only the plate changes.
            dockBackgroundVisible = !disableDockBackground,
            // Dock expansion forces 20 hotseat columns; 8 slots is the on-device dock.
            dockIconCount = if (moreBigDock) 8 else 5,
            bigFolderHooked = bigFolderAlign && bigFolderSquareStyle,
            bigFolderExternalTitle = bigFolderExternalTitle
        )
}

/** Everything the desktop preview draws; geometry only, no launcher-side pixel values. */
data class LauncherPreviewConfig(
    val columns: Int,
    val rows: Int,
    val wideGrid: Boolean,
    val wideGridSideInset: Int,
    val squareCells: Boolean,
    val iconScale: Float,
    val noLabel: Boolean,
    val bluePointVisible: Boolean,
    val dockVisible: Boolean,
    /** False while the dock-background hook is on: icons stay, plate and divider go. */
    val dockBackgroundVisible: Boolean,
    val dockIconCount: Int,
    /** True while the big-folder alignment hook is on, which rewrites the child grid. */
    val bigFolderHooked: Boolean,
    /** True when big folder titles are moved outside beneath the folder background. */
    val bigFolderExternalTitle: Boolean = false,
)
