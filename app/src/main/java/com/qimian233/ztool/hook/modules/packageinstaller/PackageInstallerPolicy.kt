package com.qimian233.ztool.hook.modules.packageinstaller

internal object PackageInstallerConstants {
    const val SCAN_APP_BEGIN = 1
    const val SCAN_APP_OK = 2
    const val SCAN_APP_BAD = 3
    const val SCAN_APP_TIMEOUT = 4

    const val CHECK_SAFEINSTALL_FINISH = 7
    const val CHECK_SAFEINSTALL_BAD = -1
    const val CHECK_SAFEINSTALL_OK = 1

    const val GOTO_SEARCH_NONE = -1
    const val INTERCEPT_PROMPT_NONE = 0
    const val INSTALL_TYPE_NONE = 0

    const val VERIFY_TYPE_DIRECT_INSTALL = 1
    const val PERMS_MANAGE_TYPE_TRUST = 2

    const val DLG_PERMS = 10
    const val DLG_PERMS_ALL_ALLOW = 12
}

internal data class PackageInstallerOptions(
    val nativeStyle: Boolean = false,
    val disableInstallerAd: Boolean = false,
    val disableDeletePackage: Boolean = false,
    val lockDeleteCheckBox: Boolean = false,
    val disableScanApk: Boolean = false,
    val alwaysAllowPermission: Boolean = false,
    val skipWarnPage: Boolean = false,
) {
    val hasOemFeatures: Boolean
        get() = disableInstallerAd ||
            disableDeletePackage ||
            disableScanApk ||
            alwaysAllowPermission ||
            skipWarnPage

    val enabled: Boolean get() = !nativeStyle && hasOemFeatures
    val needsScanFlow: Boolean get() = !nativeStyle && (disableScanApk || skipWarnPage)
    val needsPermissions: Boolean get() = !nativeStyle && alwaysAllowPermission
    val needsAdBlock: Boolean get() = !nativeStyle && disableInstallerAd
    val needsNoDelete: Boolean get() = !nativeStyle && disableDeletePackage

    fun intersect(installed: PackageInstallerOptions): PackageInstallerOptions {
        val effectiveNoDelete = disableDeletePackage && installed.disableDeletePackage
        return copy(
            disableInstallerAd = disableInstallerAd && installed.disableInstallerAd,
            disableDeletePackage = effectiveNoDelete,
            lockDeleteCheckBox = effectiveNoDelete && lockDeleteCheckBox,
            disableScanApk = disableScanApk && installed.disableScanApk,
            alwaysAllowPermission = alwaysAllowPermission && installed.alwaysAllowPermission,
            skipWarnPage = skipWarnPage && installed.skipWarnPage,
        )
    }
}

internal enum class DeleteCheckBoxAction {
    NONE,
    UNCHECK_ONLY,
    UNCHECK_AND_LOCK,
}

internal fun resolveDeleteCheckBoxAction(
    options: PackageInstallerOptions,
    isConfigurationChanged: Boolean,
): DeleteCheckBoxAction = when {
    !options.needsNoDelete -> DeleteCheckBoxAction.NONE
    options.lockDeleteCheckBox -> DeleteCheckBoxAction.UNCHECK_AND_LOCK
    isConfigurationChanged -> DeleteCheckBoxAction.NONE
    else -> DeleteCheckBoxAction.UNCHECK_ONLY
}

internal data class ScanResultSnapshot(
    val scanAppResult: Int,
    val checkSafeInstallResult: Int,
    val isNext: Boolean,
    val isClicked: Boolean,
    val forbidInstall: Boolean,
    val isFinishingOrDestroyed: Boolean,
)

internal class InstallFlowState {
    var advancedToConfirm: Boolean = false
        private set

    fun onShowScanApp() {
        advancedToConfirm = false
    }

    fun markAdvancedToConfirm() {
        advancedToConfirm = true
    }

    fun shouldSkipRedundantShowResult(options: PackageInstallerOptions): Boolean =
        options.skipWarnPage && advancedToConfirm

    fun shouldResetClickedOnConfigChange(
        options: PackageInstallerOptions,
        isConfigurationChanged: Boolean,
    ): Boolean = options.skipWarnPage && isConfigurationChanged

    fun shouldAutoAdvanceToConfirm(
        options: PackageInstallerOptions,
        snapshot: ScanResultSnapshot,
    ): Boolean =
        options.skipWarnPage &&
            !advancedToConfirm &&
            !snapshot.isFinishingOrDestroyed &&
            snapshot.scanAppResult != 0 &&
            snapshot.checkSafeInstallResult != 0 &&
            snapshot.scanAppResult != PackageInstallerConstants.SCAN_APP_BAD &&
            !snapshot.forbidInstall &&
            snapshot.isNext &&
            !snapshot.isClicked
}

internal fun shouldEnqueueCompletionMessage(
    hasScanOkQueued: Boolean,
    hasSafeCheckQueued: Boolean,
): Boolean = !hasScanOkQueued && !hasSafeCheckQueued

internal fun resolvePermsManageType(requestedType: Int, alwaysAllow: Boolean): Int =
    if (alwaysAllow) PackageInstallerConstants.PERMS_MANAGE_TYPE_TRUST else requestedType

internal fun resolvePermissionDialogId(dialogId: Int, alwaysAllow: Boolean): Int =
    if (alwaysAllow && dialogId == PackageInstallerConstants.DLG_PERMS) {
        PackageInstallerConstants.DLG_PERMS_ALL_ALLOW
    } else {
        dialogId
    }

internal data class V2ColorPalette(
    val surfaceContainerHigh: Int,
    val primary: Int,
    val onPrimary: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outlineVariant: Int,
)

internal fun isV2DarkColorFixActive(nativeStyle: Boolean, darkColorFix: Boolean): Boolean =
    nativeStyle && darkColorFix

internal fun shouldClearDialogChildBackground(
    backgroundColor: Int,
    hostSurfaceContainerHigh: Int,
    darkSurfaceContainerHigh: Int,
): Boolean =
    hostSurfaceContainerHigh != darkSurfaceContainerHigh &&
        backgroundColor == hostSurfaceContainerHigh

internal fun remapV2TextColor(
    currentColor: Int,
    host: V2ColorPalette,
    dark: V2ColorPalette,
): Int = when {
    currentColor == host.onSurface && host.onSurface != dark.onSurface -> dark.onSurface
    currentColor == host.onSurfaceVariant && host.onSurfaceVariant != dark.onSurfaceVariant ->
        dark.onSurfaceVariant
    currentColor == host.primary && host.primary != dark.primary -> dark.primary
    else -> currentColor
}

internal fun remapV2ButtonTextColor(
    currentColor: Int,
    host: V2ColorPalette,
    dark: V2ColorPalette,
): Int = when {
    currentColor == host.onPrimary && host.onPrimary != dark.onPrimary -> dark.onPrimary
    currentColor == host.primary && host.primary != dark.primary -> dark.primary
    else -> currentColor
}

internal data class OemDialogBounds(
    val cardWidthPx: Int,
    val maxCardHeightPx: Int,
)

internal fun isOemDialogStyleActive(nativeStyle: Boolean, oemDialogStyle: Boolean): Boolean =
    !nativeStyle && oemDialogStyle

internal fun computeOemDialogBounds(
    availableWidthPx: Int,
    availableHeightPx: Int,
    density: Float,
): OemDialogBounds {
    val safeDensity = density.coerceAtLeast(0.5f)
    val safeAvailW = availableWidthPx.coerceAtLeast(0)
    val safeAvailH = availableHeightPx.coerceAtLeast(0)
    val isLandscape = safeAvailW > safeAvailH
    val availWidthDp = safeAvailW / safeDensity
    val availHeightDp = safeAvailH / safeDensity

    val marginHDp = if (availWidthDp < 360f) 16f else 24f
    val marginVDp = if (availHeightDp < 480f) 16f else 24f
    val maxWidthDp = if (isLandscape) 460f else 420f
    val heightRatio = if (isLandscape) 0.86f else 0.78f
    val maxHeightCapDp = 620f

    val minCardWidthPx = (240f * safeDensity).toInt()
    val minCardHeightPx = (200f * safeDensity).toInt()
    val marginHPx = (marginHDp * safeDensity).toInt()
    val marginVPx = (marginVDp * safeDensity).toInt()
    val maxWidthPx = (maxWidthDp * safeDensity).toInt()
    val maxHeightCapPx = (maxHeightCapDp * safeDensity).toInt()

    val cardWidthPx = minOf(
        (safeAvailW - marginHPx * 2).coerceAtLeast(minCardWidthPx),
        maxWidthPx,
    ).coerceAtMost(safeAvailW)

    val ratioCapPx = (safeAvailH * heightRatio).toInt()
    val safeMaxH = (safeAvailH - marginVPx * 2).coerceAtLeast(minCardHeightPx)
    val maxCardHeightPx = minOf(safeMaxH, ratioCapPx, maxHeightCapPx)
        .coerceAtLeast(minOf(safeAvailH, minCardHeightPx))
        .coerceAtMost(safeAvailH)

    return OemDialogBounds(cardWidthPx = cardWidthPx, maxCardHeightPx = maxCardHeightPx)
}

internal fun clampCompactSpacingPx(currentPx: Int, maxAllowedPx: Int): Int =
    if (currentPx > maxAllowedPx) maxAllowedPx else currentPx

internal enum class OemExtraActivityRole {
    NONE,
    TRANSPARENT_HOST,
    DIALOG_CARD_DISMISSIBLE,
    DIALOG_CARD_NON_DISMISSIBLE,
}

internal fun resolveOemExtraActivityRole(className: String?): OemExtraActivityRole = when (className) {
    "com.android.packageinstaller.InstallStagingExtra",
    "com.android.packageinstaller.DeleteStagedFileOnResultExtra" ->
        OemExtraActivityRole.TRANSPARENT_HOST
    "com.android.packageinstaller.PackageInstallerActivityExtra",
    "com.android.packageinstaller.InstallSuccessExtra",
    "com.android.packageinstaller.InstallFailedExtra" ->
        OemExtraActivityRole.DIALOG_CARD_DISMISSIBLE
    "com.android.packageinstaller.InstallInstallingExtra" ->
        OemExtraActivityRole.DIALOG_CARD_NON_DISMISSIBLE
    else -> OemExtraActivityRole.NONE
}

internal fun isOemExtraActivityClass(className: String?): Boolean =
    resolveOemExtraActivityRole(className) != OemExtraActivityRole.NONE

internal fun isOemDialogCardActivityClass(className: String?): Boolean {
    val role = resolveOemExtraActivityRole(className)
    return role == OemExtraActivityRole.DIALOG_CARD_DISMISSIBLE ||
        role == OemExtraActivityRole.DIALOG_CARD_NON_DISMISSIBLE
}

internal fun shouldInsertDetailsBeforeCenterBranch(
    topBranchIndex: Int,
    centerBranchIndex: Int,
): Boolean = topBranchIndex >= 0 && centerBranchIndex > topBranchIndex
