package com.qimian233.ztool

import com.qimian233.ztool.hook.modules.packageinstaller.ApkMetrics
import com.qimian233.ztool.hook.modules.packageinstaller.AppDetailsLabels
import com.qimian233.ztool.hook.modules.packageinstaller.DETAILS_ARROW
import com.qimian233.ztool.hook.modules.packageinstaller.DeleteCheckBoxAction
import com.qimian233.ztool.hook.modules.packageinstaller.InstallFlowState
import com.qimian233.ztool.hook.modules.packageinstaller.OemExtraActivityRole
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerConstants
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerOptions
import com.qimian233.ztool.hook.modules.packageinstaller.ScanResultSnapshot
import com.qimian233.ztool.hook.modules.packageinstaller.V2ColorPalette
import com.qimian233.ztool.hook.modules.packageinstaller.clampCompactSpacingPx
import com.qimian233.ztool.hook.modules.packageinstaller.computeOemDialogBounds
import com.qimian233.ztool.hook.modules.packageinstaller.formatApkSize
import com.qimian233.ztool.hook.modules.packageinstaller.formatAppDetailsLines
import com.qimian233.ztool.hook.modules.packageinstaller.isExcludedStagingSidecar
import com.qimian233.ztool.hook.modules.packageinstaller.isOemDialogCardActivityClass
import com.qimian233.ztool.hook.modules.packageinstaller.isOemDialogStyleActive
import com.qimian233.ztool.hook.modules.packageinstaller.isOemExtraActivityClass
import com.qimian233.ztool.hook.modules.packageinstaller.isSessionStagingDirName
import com.qimian233.ztool.hook.modules.packageinstaller.isV2DarkColorFixActive
import com.qimian233.ztool.hook.modules.packageinstaller.remapV2ButtonTextColor
import com.qimian233.ztool.hook.modules.packageinstaller.remapV2TextColor
import com.qimian233.ztool.hook.modules.packageinstaller.resolveDeleteCheckBoxAction
import com.qimian233.ztool.hook.modules.packageinstaller.resolveOemExtraActivityRole
import com.qimian233.ztool.hook.modules.packageinstaller.resolvePermissionDialogId
import com.qimian233.ztool.hook.modules.packageinstaller.resolvePermsManageType
import com.qimian233.ztool.hook.modules.packageinstaller.shouldClearDialogChildBackground
import com.qimian233.ztool.hook.modules.packageinstaller.shouldEnqueueCompletionMessage
import com.qimian233.ztool.hook.modules.packageinstaller.shouldInsertDetailsBeforeCenterBranch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageInstallerPolicyTest {
    @Test
    fun nativeStyleDisablesUnifiedOemOwnerAndGroupsEvenWhenOemTogglesAreStored() {
        val allOff = PackageInstallerOptions()
        assertFalse(allOff.enabled)
        assertFalse(allOff.needsScanFlow)
        assertFalse(allOff.needsPermissions)
        assertFalse(allOff.needsAdBlock)
        assertFalse(allOff.needsNoDelete)

        val oemActive = PackageInstallerOptions(
            nativeStyle = false,
            disableInstallerAd = true,
            disableDeletePackage = true,
            disableScanApk = true,
            alwaysAllowPermission = true,
            skipWarnPage = true,
        )
        assertTrue(oemActive.enabled)
        assertTrue(oemActive.needsScanFlow)
        assertTrue(oemActive.needsPermissions)
        assertTrue(oemActive.needsAdBlock)
        assertTrue(oemActive.needsNoDelete)

        val nativeOverride = oemActive.copy(nativeStyle = true)
        assertFalse(nativeOverride.enabled)
        assertFalse(nativeOverride.needsScanFlow)
        assertFalse(nativeOverride.needsPermissions)
        assertFalse(nativeOverride.needsAdBlock)
        assertFalse(nativeOverride.needsNoDelete)
    }

    @Test
    fun eachOemToggleOnlyActivatesItsOwnGroupAndIntersectRespectsInstalledCapabilities() {
        val scanOnly = PackageInstallerOptions(disableScanApk = true)
        assertTrue(scanOnly.enabled)
        assertTrue(scanOnly.needsScanFlow)
        assertFalse(scanOnly.needsPermissions)
        assertFalse(scanOnly.needsAdBlock)
        assertFalse(scanOnly.needsNoDelete)

        val warnOnly = PackageInstallerOptions(skipWarnPage = true)
        assertTrue(warnOnly.enabled)
        assertTrue(warnOnly.needsScanFlow)

        val installed = PackageInstallerOptions(disableScanApk = true, disableInstallerAd = true)
        val current = PackageInstallerOptions(
            disableScanApk = true,
            skipWarnPage = true,
            disableInstallerAd = false,
        )
        val effective = current.intersect(installed)
        assertTrue(effective.disableScanApk)
        assertFalse(effective.skipWarnPage)
        assertFalse(effective.disableInstallerAd)
    }

    @Test
    fun completionMessageEnqueueDeduplicatesPendingScanAndSafeCheckMessages() {
        assertTrue(shouldEnqueueCompletionMessage(hasScanOkQueued = false, hasSafeCheckQueued = false))
        assertFalse(shouldEnqueueCompletionMessage(hasScanOkQueued = true, hasSafeCheckQueued = false))
        assertFalse(shouldEnqueueCompletionMessage(hasScanOkQueued = false, hasSafeCheckQueued = true))
        assertFalse(shouldEnqueueCompletionMessage(hasScanOkQueued = true, hasSafeCheckQueued = true))
    }

    @Test
    fun autoAdvanceRequiresCompletedSafeBarrierAndSkipsUnsafeOrNonStandardPaths() {
        val state = InstallFlowState()
        val warnEnabled = PackageInstallerOptions(skipWarnPage = true)
        val readySnapshot = ScanResultSnapshot(
            scanAppResult = PackageInstallerConstants.SCAN_APP_OK,
            checkSafeInstallResult = PackageInstallerConstants.CHECK_SAFEINSTALL_BAD,
            isNext = true,
            isClicked = false,
            forbidInstall = false,
            isFinishingOrDestroyed = false,
        )

        assertTrue(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot))
        assertFalse(state.shouldAutoAdvanceToConfirm(PackageInstallerOptions(skipWarnPage = false), readySnapshot))
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(scanAppResult = 0)))
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(checkSafeInstallResult = 0)))
        assertFalse(
            state.shouldAutoAdvanceToConfirm(
                warnEnabled,
                readySnapshot.copy(scanAppResult = PackageInstallerConstants.SCAN_APP_BAD),
            )
        )
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(forbidInstall = true)))
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(isNext = false)))
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(isClicked = true)))
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot.copy(isFinishingOrDestroyed = true)))

        state.markAdvancedToConfirm()
        assertFalse(state.shouldAutoAdvanceToConfirm(warnEnabled, readySnapshot))
        assertTrue(state.shouldSkipRedundantShowResult(warnEnabled))
    }

    @Test
    fun configurationChangeResetsFlowAdvanceGuardAndClickedState() {
        val state = InstallFlowState()
        val warnEnabled = PackageInstallerOptions(skipWarnPage = true)
        val warnDisabled = PackageInstallerOptions(skipWarnPage = false)

        state.markAdvancedToConfirm()
        assertTrue(state.shouldSkipRedundantShowResult(warnEnabled))
        assertFalse(state.shouldResetClickedOnConfigChange(warnEnabled, isConfigurationChanged = false))
        assertTrue(state.shouldResetClickedOnConfigChange(warnEnabled, isConfigurationChanged = true))
        assertFalse(state.shouldResetClickedOnConfigChange(warnDisabled, isConfigurationChanged = true))

        state.onShowScanApp()
        assertFalse(state.advancedToConfirm)
        assertFalse(state.shouldSkipRedundantShowResult(warnEnabled))
    }

    @Test
    fun permissionHelpersForceTrustModeAndAllAllowDialogOnlyWhenEnabled() {
        assertEquals(PackageInstallerConstants.PERMS_MANAGE_TYPE_TRUST, resolvePermsManageType(0, true))
        assertEquals(PackageInstallerConstants.PERMS_MANAGE_TYPE_TRUST, resolvePermsManageType(1, true))
        assertEquals(PackageInstallerConstants.PERMS_MANAGE_TYPE_TRUST, resolvePermsManageType(4, true))
        assertEquals(0, resolvePermsManageType(0, false))
        assertEquals(3, resolvePermsManageType(3, false))

        assertEquals(PackageInstallerConstants.DLG_PERMS_ALL_ALLOW, resolvePermissionDialogId(10, true))
        assertEquals(12, resolvePermissionDialogId(12, true))
        assertEquals(8, resolvePermissionDialogId(8, true))
        assertEquals(10, resolvePermissionDialogId(10, false))
    }

    @Test
    fun v2DarkColorFixRequiresBothNativeStyleAndDarkFixEnabled() {
        assertFalse(isV2DarkColorFixActive(nativeStyle = false, darkColorFix = false))
        assertFalse(isV2DarkColorFixActive(nativeStyle = false, darkColorFix = true))
        assertFalse(isV2DarkColorFixActive(nativeStyle = true, darkColorFix = false))
        assertTrue(isV2DarkColorFixActive(nativeStyle = true, darkColorFix = true))
    }

    @Test
    fun dialogChildBackgroundClearsOnlyUnfixedHostContainerColor() {
        val hostLight = 0xFFE7E7F1.toInt()
        val dark = 0xFF1D1F26.toInt()
        val divider = 0x1F000000

        assertTrue(shouldClearDialogChildBackground(hostLight, hostLight, dark))
        assertFalse(shouldClearDialogChildBackground(divider, hostLight, dark))
        assertFalse(shouldClearDialogChildBackground(dark, dark, dark))
    }

    @Test
    fun v2ColorRemappersReplaceOnlyMismatchedSemanticTokens() {
        val host = V2ColorPalette(
            surfaceContainerHigh = 0xFFE7E7F1.toInt(),
            primary = 0xFF4C5E8B.toInt(),
            onPrimary = 0xFFF9F8FF.toInt(),
            onSurface = 0xFF30323A.toInt(),
            onSurfaceVariant = 0xFF5D5F68.toInt(),
            outlineVariant = 0xFFB0B1BC.toInt(),
        )
        val dark = V2ColorPalette(
            surfaceContainerHigh = 0xFF1D1F26.toInt(),
            primary = 0xFFB8C6EE.toInt(),
            onPrimary = 0xFF323F60.toInt(),
            onSurface = 0xFFE4E5F0.toInt(),
            onSurfaceVariant = 0xFFA9AAB5.toInt(),
            outlineVariant = 0xFF454850.toInt(),
        )

        assertEquals(dark.onSurface, remapV2TextColor(host.onSurface, host, dark))
        assertEquals(dark.onSurfaceVariant, remapV2TextColor(host.onSurfaceVariant, host, dark))
        assertEquals(dark.primary, remapV2TextColor(host.primary, host, dark))
        assertEquals(0xFF123456.toInt(), remapV2TextColor(0xFF123456.toInt(), host, dark))
        assertEquals(dark.onSurface, remapV2TextColor(dark.onSurface, dark, dark))

        assertEquals(dark.onPrimary, remapV2ButtonTextColor(host.onPrimary, host, dark))
        assertEquals(dark.primary, remapV2ButtonTextColor(host.primary, host, dark))
        assertEquals(0xFF654321.toInt(), remapV2ButtonTextColor(0xFF654321.toInt(), host, dark))
        assertEquals(dark.primary, remapV2ButtonTextColor(dark.primary, dark, dark))
    }

    @Test
    fun lockDeleteCheckBoxAloneDoesNotActivateNoDeleteOrOemOwner() {
        val lockOnly = PackageInstallerOptions(lockDeleteCheckBox = true)
        assertFalse(lockOnly.enabled)
        assertFalse(lockOnly.needsNoDelete)
    }

    @Test
    fun intersectAllowsHotTogglingLockDeleteOnlyWhenNoDeleteIsInstalledAndActive() {
        val installedNoDeleteOnly = PackageInstallerOptions(
            disableDeletePackage = true,
            lockDeleteCheckBox = false,
        )
        val currentBothOn = PackageInstallerOptions(
            disableDeletePackage = true,
            lockDeleteCheckBox = true,
        )
        val effectiveBothOn = currentBothOn.intersect(installedNoDeleteOnly)
        assertTrue(effectiveBothOn.disableDeletePackage)
        assertTrue(effectiveBothOn.lockDeleteCheckBox)

        val currentNoDeleteOff = PackageInstallerOptions(
            disableDeletePackage = false,
            lockDeleteCheckBox = true,
        )
        val effectiveNoDeleteOff = currentNoDeleteOff.intersect(installedNoDeleteOnly)
        assertFalse(effectiveNoDeleteOff.disableDeletePackage)
        assertFalse(effectiveNoDeleteOff.lockDeleteCheckBox)

        val installedNotInstalled = PackageInstallerOptions(
            disableDeletePackage = false,
            lockDeleteCheckBox = false,
        )
        val effectiveNotInstalled = currentBothOn.intersect(installedNotInstalled)
        assertFalse(effectiveNotInstalled.disableDeletePackage)
        assertFalse(effectiveNotInstalled.lockDeleteCheckBox)
    }

    @Test
    fun resolveDeleteCheckBoxActionDistinguishesUncheckOnlyAndLockedModes() {
        val disabled = PackageInstallerOptions(disableDeletePackage = false, lockDeleteCheckBox = true)
        assertEquals(
            DeleteCheckBoxAction.NONE,
            resolveDeleteCheckBoxAction(disabled, isConfigurationChanged = false),
        )
        assertEquals(
            DeleteCheckBoxAction.NONE,
            resolveDeleteCheckBoxAction(disabled, isConfigurationChanged = true),
        )

        val nativeOverride = PackageInstallerOptions(
            nativeStyle = true,
            disableDeletePackage = true,
            lockDeleteCheckBox = true,
        )
        assertEquals(
            DeleteCheckBoxAction.NONE,
            resolveDeleteCheckBoxAction(nativeOverride, isConfigurationChanged = false),
        )

        val unlocked = PackageInstallerOptions(disableDeletePackage = true, lockDeleteCheckBox = false)
        assertEquals(
            DeleteCheckBoxAction.UNCHECK_ONLY,
            resolveDeleteCheckBoxAction(unlocked, isConfigurationChanged = false),
        )
        assertEquals(
            DeleteCheckBoxAction.NONE,
            resolveDeleteCheckBoxAction(unlocked, isConfigurationChanged = true),
        )

        val locked = PackageInstallerOptions(disableDeletePackage = true, lockDeleteCheckBox = true)
        assertEquals(
            DeleteCheckBoxAction.UNCHECK_AND_LOCK,
            resolveDeleteCheckBoxAction(locked, isConfigurationChanged = false),
        )
        assertEquals(
            DeleteCheckBoxAction.UNCHECK_AND_LOCK,
            resolveDeleteCheckBoxAction(locked, isConfigurationChanged = true),
        )
    }

    private val testLabels = AppDetailsLabels(
        versionName = "版本名称",
        versionCode = "版本代码",
        sdk = "支持 SDK",
        appSize = "应用大小",
    )

    @Test
    fun formatApkSizeFormatsBinaryUnitsWithTwoDecimalsAboveBytes() {
        assertEquals("512B", formatApkSize(512L))
        assertEquals("1.50KB", formatApkSize(1536L))
        assertEquals("121.00MB", formatApkSize(121L * 1024L * 1024L))
        assertEquals("178.46MB", formatApkSize((178.46 * 1024 * 1024).toLong()))
        assertEquals("2.00GB", formatApkSize(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun formatAppDetailsLinesFormatsUpdateMatchingScreenshot() {
        val oldMetrics = ApkMetrics(
            versionName = "17",
            versionCode = 37L,
            minSdk = 37,
            targetSdk = 37,
            sizeBytes = 121L * 1024L * 1024L,
        )
        val newMetrics = ApkMetrics(
            versionName = "16.0.0",
            versionCode = 16000000L,
            minSdk = 33,
            targetSdk = 36,
            sizeBytes = (178.46 * 1024 * 1024).toLong(),
        )

        val lines = formatAppDetailsLines(oldMetrics, newMetrics, testLabels)
        assertEquals(
            listOf(
                "版本名称: 17 $DETAILS_ARROW 16.0.0",
                "版本代码: 37 $DETAILS_ARROW 16000000",
                "支持 SDK: 37-37 $DETAILS_ARROW 33-36",
                "应用大小: 121.00MB $DETAILS_ARROW 178.46MB",
            ),
            lines,
        )
    }

    @Test
    fun formatAppDetailsLinesHandlesFreshInstallArchivedStubAndBlankVersions() {
        val incoming = ApkMetrics(
            versionName = "2.1.0",
            versionCode = 210L,
            minSdk = 28,
            targetSdk = 35,
            sizeBytes = 10L * 1024L * 1024L,
        )
        assertEquals(
            listOf(
                "版本名称: 2.1.0",
                "版本代码: 210",
                "支持 SDK: 28-35",
                "应用大小: 10.00MB",
            ),
            formatAppDetailsLines(installed = null, incoming = incoming, labels = testLabels),
        )

        val archivedInstalled = ApkMetrics(
            versionName = "1.0.0",
            versionCode = 100L,
            minSdk = 27,
            targetSdk = 34,
            sizeBytes = null,
        )
        assertEquals(
            listOf(
                "版本名称: 1.0.0 $DETAILS_ARROW 2.1.0",
                "版本代码: 100 $DETAILS_ARROW 210",
                "支持 SDK: 27-34 $DETAILS_ARROW 28-35",
                "应用大小: 10.00MB",
            ),
            formatAppDetailsLines(archivedInstalled, incoming, testLabels),
        )

        val stub = ApkMetrics(versionName = null, versionCode = 0L, minSdk = 0, targetSdk = 0, sizeBytes = null)
        assertEquals(emptyList<String>(), formatAppDetailsLines(archivedInstalled, stub, testLabels))

        val blankNewVer = incoming.copy(versionName = " ")
        assertEquals(
            "版本名称: 1.0.0 $DETAILS_ARROW -",
            formatAppDetailsLines(archivedInstalled, blankNewVer, testLabels).first(),
        )
    }

    @Test
    fun stagingDirAndSidecarFiltersIdentifySessionFilesAccurately() {
        assertTrue(isSessionStagingDirName("vmdl123456.tmp"))
        assertFalse(isSessionStagingDirName("Download"))
        assertFalse(isSessionStagingDirName("vmdl123456"))

        assertTrue(isExcludedStagingSidecar("base.apk.idsig"))
        assertTrue(isExcludedStagingSidecar("base.dm"))
        assertTrue(isExcludedStagingSidecar("base.fsv_sig"))
        assertTrue(isExcludedStagingSidecar(".tmp"))
        assertFalse(isExcludedStagingSidecar("PackageInstaller"))
        assertFalse(isExcludedStagingSidecar("split_config.arm64_v8a.apk"))
    }

    @Test
    fun oemDialogStyleRequiresNativeStyleOffAndDialogToggleOn() {
        assertFalse(isOemDialogStyleActive(nativeStyle = false, oemDialogStyle = false))
        assertFalse(isOemDialogStyleActive(nativeStyle = true, oemDialogStyle = false))
        assertFalse(isOemDialogStyleActive(nativeStyle = true, oemDialogStyle = true))
        assertTrue(isOemDialogStyleActive(nativeStyle = false, oemDialogStyle = true))
    }

    @Test
    fun computeOemDialogBoundsAdaptsAcrossPhoneTabletFreeformAndDegenerateSizes() {
        val density = 3f
        fun dp(v: Int): Int = (v * density).toInt()

        // Phone portrait: 412x915dp -> width = 412 - 48 = 364dp, height = min(867, 915*0.78=713.7, 780) = 713dp
        val phonePortrait = computeOemDialogBounds(dp(412), dp(915), density)
        assertEquals(dp(364), phonePortrait.cardWidthPx)
        assertEquals((dp(915) * 0.78f).toInt(), phonePortrait.maxCardHeightPx)

        // Tablet portrait: 533x853dp -> width capped at 420dp, height = min(805, 853*0.78=665.34, 780) = 665dp
        val tabletPortrait = computeOemDialogBounds(dp(533), dp(853), density)
        assertEquals(dp(420), tabletPortrait.cardWidthPx)
        assertEquals((dp(853) * 0.78f).toInt(), tabletPortrait.maxCardHeightPx)

        // Tablet landscape: 853x533dp -> width capped at 460dp, height = min(485, 533*0.86=458.38, 780) = 458dp
        val tabletLandscape = computeOemDialogBounds(dp(853), dp(533), density)
        assertEquals(dp(460), tabletLandscape.cardWidthPx)
        assertEquals((dp(533) * 0.86f).toInt(), tabletLandscape.maxCardHeightPx)

        // Large tablet landscape: 1100x680dp -> width capped at 460dp, height = min(632, 584.8, 780) = 584dp
        val largeTabletLandscape = computeOemDialogBounds(dp(1100), dp(680), density)
        assertEquals(dp(460), largeTabletLandscape.cardWidthPx)
        assertEquals((dp(680) * 0.86f).toInt(), largeTabletLandscape.maxCardHeightPx)

        // 13-inch tablet landscape: 1536x1024dp -> width capped at 460dp, height capped at 780dp
        val xlargeTabletLandscape = computeOemDialogBounds(dp(1536), dp(1024), density)
        assertEquals(dp(460), xlargeTabletLandscape.cardWidthPx)
        assertEquals(dp(780), xlargeTabletLandscape.maxCardHeightPx)

        // Compact freeform window: 340x440dp -> marginH=16, marginV=16 -> width=308dp, height=min(408, 440*0.78=343.2, 620)=343dp
        val compactFreeform = computeOemDialogBounds(dp(340), dp(440), density)
        assertEquals(dp(308), compactFreeform.cardWidthPx)
        assertEquals((dp(440) * 0.78f).toInt(), compactFreeform.maxCardHeightPx)

        // Degenerate tiny bounds never exceed available dimensions
        val zeroBounds = computeOemDialogBounds(0, 0, density)
        assertEquals(0, zeroBounds.cardWidthPx)
        assertEquals(0, zeroBounds.maxCardHeightPx)

        val tinyBounds = computeOemDialogBounds(100, 100, density)
        assertTrue(tinyBounds.cardWidthPx <= 100)
        assertTrue(tinyBounds.maxCardHeightPx <= 100)
    }

    @Test
    fun clampCompactSpacingPxClampsOnlyAboveMax() {
        assertEquals(12, clampCompactSpacingPx(12, 20))
        assertEquals(20, clampCompactSpacingPx(20, 20))
        assertEquals(20, clampCompactSpacingPx(180, 20))
    }

    @Test
    fun resolveOemExtraActivityRoleSeparatesTransparentHostsCardPagesAndUnrelatedScreens() {
        val transparentHosts = listOf(
            "com.android.packageinstaller.InstallStagingExtra",
            "com.android.packageinstaller.DeleteStagedFileOnResultExtra",
        )
        for (name in transparentHosts) {
            assertEquals(OemExtraActivityRole.TRANSPARENT_HOST, resolveOemExtraActivityRole(name))
            assertTrue(isOemExtraActivityClass(name))
            assertFalse(isOemDialogCardActivityClass(name))
        }

        val dismissibleCards = listOf(
            "com.android.packageinstaller.PackageInstallerActivityExtra",
            "com.android.packageinstaller.InstallSuccessExtra",
            "com.android.packageinstaller.InstallFailedExtra",
        )
        for (name in dismissibleCards) {
            assertEquals(OemExtraActivityRole.DIALOG_CARD_DISMISSIBLE, resolveOemExtraActivityRole(name))
            assertTrue(isOemExtraActivityClass(name))
            assertTrue(isOemDialogCardActivityClass(name))
        }

        val installing = "com.android.packageinstaller.InstallInstallingExtra"
        assertEquals(OemExtraActivityRole.DIALOG_CARD_NON_DISMISSIBLE, resolveOemExtraActivityRole(installing))
        assertTrue(isOemExtraActivityClass(installing))
        assertTrue(isOemDialogCardActivityClass(installing))

        val unrelated = listOf(
            "com.android.packageinstaller.SafeInstallSettingActivity",
            "com.android.packageinstaller.extra.SafeCenterIntroduceActivity",
            "com.android.packageinstaller.InstallStart",
            "com.android.packageinstaller.PackageInstallerActivity",
            null,
        )
        for (name in unrelated) {
            assertEquals(OemExtraActivityRole.NONE, resolveOemExtraActivityRole(name))
            assertFalse(isOemExtraActivityClass(name))
            assertFalse(isOemDialogCardActivityClass(name))
        }
    }

    @Test
    fun shouldInsertDetailsBeforeCenterBranchRequiresDistinctLaterCenterBranch() {
        assertTrue(shouldInsertDetailsBeforeCenterBranch(topBranchIndex = 0, centerBranchIndex = 1))
        assertFalse(shouldInsertDetailsBeforeCenterBranch(topBranchIndex = 0, centerBranchIndex = 0))
        assertFalse(shouldInsertDetailsBeforeCenterBranch(topBranchIndex = 1, centerBranchIndex = 0))
        assertFalse(shouldInsertDetailsBeforeCenterBranch(topBranchIndex = -1, centerBranchIndex = 0))
        assertFalse(shouldInsertDetailsBeforeCenterBranch(topBranchIndex = 0, centerBranchIndex = -1))
    }
}
