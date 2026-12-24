package com.qimian233.ztool.hook.base

import com.qimian233.ztool.hook.modules.documentsui.DocumentsUIBypass
import com.qimian233.ztool.hook.modules.systemframework.security.BypassWeakBiometricTimeout
import com.qimian233.ztool.hook.modules.freeformbar.SidebarDisableAutoHideHook
import com.qimian233.ztool.hook.modules.freeformbar.SidebarDrawerHook
import com.qimian233.ztool.hook.modules.gametool.AutoMistakeTouchHook
import com.qimian233.ztool.hook.modules.gametool.CpuFrequencyFix
import com.qimian233.ztool.hook.modules.gametool.DeviceModelDisguiseHook
import com.qimian233.ztool.hook.modules.gametool.DisableGameAudioApp
import com.qimian233.ztool.hook.modules.gametool.SocTemperatureFix
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherFreeformEntryHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherFreeformSwipeTriggerHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformFullscreenThresholdHook
import com.qimian233.ztool.hook.modules.systemui.misc.PcTaskbarCompactControls
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformBottomEdgeResizeHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformCornerHandleIndicatorHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformEdgeBubbleDragLimitHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformForeheadColorSampleHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformForeheadOverlayHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformHandleMenuAnimHook
import com.qimian233.ztool.hook.modules.systemui.freeform.FreeformNonlinearAnimationHook
import com.qimian233.ztool.hook.modules.launcher.dockbar.DisableDockBar
import com.qimian233.ztool.hook.modules.launcher.dockbar.DisableDockBackground
import com.qimian233.ztool.hook.modules.launcher.dockbar.DisableRecentAppsDisplay
import com.qimian233.ztool.hook.modules.launcher.dockbar.ZuiLauncherHotseatHook
import com.qimian233.ztool.hook.modules.launcher.grid.BluePointRemovalHook
import com.qimian233.ztool.hook.modules.launcher.grid.BigFolderAlignHook
import com.qimian233.ztool.hook.modules.launcher.grid.BigFolderDisableBackgroundHook
import com.qimian233.ztool.hook.modules.launcher.grid.SmallFolderDisableBackgroundHook
import com.qimian233.ztool.hook.modules.launcher.grid.BigFolderExternalTitleHook
import com.qimian233.ztool.hook.modules.launcher.grid.CustomGridSize
import com.qimian233.ztool.hook.modules.launcher.grid.DismissCloudFolderConfirmation
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherDrawerLabelTextScaleHook
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherDrawerNoLabelMode
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherLabelTextScaleHook
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherNoLabelMode
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherWideGridHook
import com.qimian233.ztool.hook.modules.launcher.grid.LauncherBigFolderBlurGuardHook
import com.qimian233.ztool.hook.modules.launcher.grid.IconScaleOverrideHook
import com.qimian233.ztool.hook.modules.launcher.misc.BatchUninstall
import com.qimian233.ztool.hook.modules.launcher.misc.CleanGlobalSearch
import com.qimian233.ztool.hook.modules.launcher.misc.DisableForceStop
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherInterruptSensitivityHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherLiquidGlassHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherPopupShortcutColumnsHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherQuickstepWallpaperZoomHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherShareAppApksHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherShareAppRenameHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherShareAppShortcutHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherAppIconUnmaskHook
import com.qimian233.ztool.hook.modules.launcher.misc.LauncherIconPackHook
import com.qimian233.ztool.hook.modules.launcher.misc.RecentTaskMemoryViewHook
import com.qimian233.ztool.hook.modules.desktoplauncher.PcAllAppsPortraitGrid
import com.qimian233.ztool.hook.modules.desktoplauncher.WorkDesktopPortrait
import com.qimian233.ztool.hook.modules.desktoplauncher.WorkspaceLabelTwoLine
import com.qimian233.ztool.hook.modules.lsfdevice.DisableLsfDeviceAppListReporting
import com.qimian233.ztool.hook.modules.lsfdevice.DisableLsfDeviceAutoInstall
import com.qimian233.ztool.hook.modules.lsfdevice.DisableLsfDevicePush
import com.qimian233.ztool.hook.modules.lsfdevice.DisableTabPushoutSdacRegister
import com.qimian233.ztool.hook.modules.mobiledesktop.AutoAcceptFileTransferHook
import com.qimian233.ztool.hook.modules.mobiledesktop.BypassShareWarningHook
import com.qimian233.ztool.hook.modules.mobiledesktop.DisableNearbyShareAutoOffHook
import com.qimian233.ztool.hook.modules.ota.BlockOtaInstallDialog
import com.qimian233.ztool.hook.modules.ota.DisableOtaCheck
import com.qimian233.ztool.hook.modules.ota.HideOtaNotifications
import com.qimian233.ztool.hook.modules.ota.LocalOtaSafPickerHook
import com.qimian233.ztool.hook.modules.ota.NoAutoOtaInstall
import com.qimian233.ztool.hook.modules.ota.OtaChangelogLineSpacingHook
import com.qimian233.ztool.hook.modules.tbengine.LenovoOTAHook
import com.qimian233.ztool.hook.modules.packageinstaller.LenovoPackageInstallerHook
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerAppDetailsHook
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerButtonSkinHook
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerOemDialogHook
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerStyleHook
import com.qimian233.ztool.hook.modules.packageinstaller.PackageInstallerV2DarkColorHook
import com.qimian233.ztool.hook.modules.penservice.PenServiceDirectFreewriteHook
import com.qimian233.ztool.hook.modules.pp.BlockGamePolicyUpdate
import com.qimian233.ztool.hook.modules.pp.BlockPowerPolicySync
import com.qimian233.ztool.hook.modules.resolver.ResolverMenuHook
import com.qimian233.ztool.hook.modules.resolver.ShareDeleteScreenshotResolverHook
import com.qimian233.ztool.hook.modules.safecenter.DisableAllVirusScans
import com.qimian233.ztool.hook.modules.safecenter.EnableAutorunByDefault
import com.qimian233.ztool.hook.modules.setting.AllowDisplayDolbyHook
import com.qimian233.ztool.hook.modules.tbengine.DisableTbEngineAppUpdate
import com.qimian233.ztool.hook.modules.tbengine.DisableTbEngineAutoDownload
import com.qimian233.ztool.hook.modules.tbengine.DisableTbEngineAutoInstall
import com.qimian233.ztool.hook.modules.tbengine.DisableTbEnginePush
import com.qimian233.ztool.hook.modules.tbengine.DisableTbEngineReporting
import com.qimian233.ztool.hook.modules.tbengine.LocalOtaSafInstallHook
import com.qimian233.ztool.hook.modules.tbengine.SignTbEngineLocalOta
import com.qimian233.ztool.hook.modules.setting.AppInfoHeaderDetailsHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceAndroidVersionHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceCpuHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceHeaderImageHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceModelHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceRamHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceRomHook
import com.qimian233.ztool.hook.modules.setting.aboutdevice.AboutDeviceSoftwareHook
import com.qimian233.ztool.hook.modules.setting.HideOtaUpdateHint
import com.qimian233.ztool.hook.modules.setting.KeyboardRepeatKeysHook
import com.qimian233.ztool.hook.modules.setting.LocaleListEditorHook
import com.qimian233.ztool.hook.modules.setting.OneVisionCompletion
import com.qimian233.ztool.hook.modules.setting.PermissionControllerHook
import com.qimian233.ztool.hook.modules.setting.SettingsAppIconUnmaskHook
import com.qimian233.ztool.hook.modules.setting.SplitScreenMandatory as SettingSplitScreenMandatory
import com.qimian233.ztool.hook.modules.setting.ZToolSettingsEntryHook
import com.qimian233.ztool.hook.modules.sogouime.SogouEnterKeyHook
import com.qimian233.ztool.hook.modules.systemframework.input.AiInputExpand
import com.qimian233.ztool.hook.modules.systemframework.input.DisableSoftKeyboardSuppressionHook
import com.qimian233.ztool.hook.modules.systemframework.input.HalfWidthPunctHook
import com.qimian233.ztool.hook.modules.systemframework.input.PreventFreewriteImeHijackHook
import com.qimian233.ztool.hook.modules.systemframework.security.AllowAllRestrictedSettings
import com.qimian233.ztool.hook.modules.systemframework.security.AllowGetPackages
import com.qimian233.ztool.hook.modules.systemframework.misc.AllowRelativeAppLaunch
import com.qimian233.ztool.hook.modules.systemframework.security.AllowUntrustedTouch
import com.qimian233.ztool.hook.modules.systemframework.security.ClipboardAccessToastHook
import com.qimian233.ztool.hook.modules.systemframework.security.DisableAlertWindowNotification
import com.qimian233.ztool.hook.modules.systemframework.security.DisableFlagSecure
import com.qimian233.ztool.hook.modules.systemframework.audio.DisableGameAudio
import com.qimian233.ztool.hook.modules.systemframework.misc.DisableHbmThermalLimit
import com.qimian233.ztool.hook.modules.systemframework.audio.DisableVolumeWarnDialog
import com.qimian233.ztool.hook.modules.systemframework.audio.FineVolumeSteps
import com.qimian233.ztool.hook.modules.systemframework.freeform.FreeformEdgeBubbleHook
import com.qimian233.ztool.hook.modules.systemframework.freeform.ForceRelativeAppFreeform
import com.qimian233.ztool.hook.modules.systemframework.misc.ForceScreenOnOffAnimation
import com.qimian233.ztool.hook.modules.systemframework.misc.KeepRotation
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerArscBypassHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerDigestBypassHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerDowngradeHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerExactSigMatchBypassHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerHiddenApiHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerSharedUserBypassHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerSignatureBypassHook
import com.qimian233.ztool.hook.modules.systemframework.packagemanager.PackageManagerVerificationAgentHook
import com.qimian233.ztool.hook.modules.systemframework.misc.PenHapticWaveformRedirectHook
import com.qimian233.ztool.hook.modules.systemframework.misc.ResolverSingleTargetHook
import com.qimian233.ztool.hook.modules.systemframework.misc.ShadeWallpaperZoomSystemHook
import com.qimian233.ztool.hook.modules.systemframework.misc.ShareDeleteScreenshotSystemHook
import com.qimian233.ztool.hook.modules.systemframework.freeform.UnlockOvCommonAppListHook
import com.qimian233.ztool.hook.modules.systemframework.audio.VolumeKeyNonlinearRamp
import com.qimian233.ztool.hook.modules.systemframework.misc.WorkModePortrait
import com.qimian233.ztool.hook.modules.systemframework.freeform.SplitScreenMandatory as SystemSplitScreenMandatory
import com.qimian233.ztool.hook.modules.systemui.keyguard.ChargeAnimationDurationHook
import com.qimian233.ztool.hook.modules.systemui.keyguard.BypassFaceAuthTimeout
import com.qimian233.ztool.hook.modules.systemui.keyguard.LockScreenClockColorHook
import com.qimian233.ztool.hook.modules.systemui.keyguard.ForceLenovoAOD
import com.qimian233.ztool.hook.modules.systemui.keyguard.ForceNativeAod
import com.qimian233.ztool.hook.modules.systemui.keyguard.SystemUIChargeWattsHook
import com.qimian233.ztool.hook.modules.systemui.keyguard.OwnerInfoSystemUiHook
import com.qimian233.ztool.hook.modules.systemui.keyguard.SystemUIRealWatts
import com.qimian233.ztool.hook.modules.systemui.misc.AospPowerMenuActionsHook
import com.qimian233.ztool.hook.modules.systemui.misc.AospPowerMenuHook
import com.qimian233.ztool.hook.modules.systemui.misc.AospScreenRecordHook
import com.qimian233.ztool.hook.modules.systemui.misc.AospScrollCaptureHook
import com.qimian233.ztool.hook.modules.systemui.misc.AutoBrightnessOffsetHook
import com.qimian233.ztool.hook.modules.systemui.misc.CustomChargeAnimation
import com.qimian233.ztool.hook.modules.systemui.misc.FineVolumeStepsSliderHook
import com.qimian233.ztool.hook.modules.systemui.misc.CustomControlCenterDate
import com.qimian233.ztool.hook.modules.systemui.misc.ForceImmersiveMode
import com.qimian233.ztool.hook.modules.systemframework.misc.ForceImmersiveModeSystemHook
import com.qimian233.ztool.hook.modules.systemui.misc.GuestModeController
import com.qimian233.ztool.hook.modules.systemui.misc.NoChargeAnimation
import com.qimian233.ztool.hook.modules.systemui.misc.NotificationCenterTransparency
import com.qimian233.ztool.hook.modules.systemui.misc.ScreenshotCropMinSizeHook
import com.qimian233.ztool.hook.modules.systemui.misc.ShadeReboundFix
import com.qimian233.ztool.hook.modules.systemui.misc.WindowCornerRadiusHook
import com.qimian233.ztool.hook.modules.systemui.misc.ZuiPhonePowerMenuHook
import com.qimian233.ztool.hook.modules.systemui.misc.ZuiScreenRecordEnhanceHook
import com.qimian233.ztool.hook.modules.systemui.qs.BrightnessSliderPercentageHook
import com.qimian233.ztool.hook.modules.systemui.qs.ControlCenterNoTileLabelsHook
import com.qimian233.ztool.hook.modules.systemui.qs.CustomHeadUpTilesHook
import com.qimian233.ztool.hook.modules.systemui.qs.MediaOutputDialogCenterHook
import com.qimian233.ztool.hook.modules.systemui.qs.MediaOutputDialogColorHook
import com.qimian233.ztool.hook.modules.systemui.qs.CustomQsColor
import com.qimian233.ztool.hook.modules.systemui.qs.CustomQsRoundCorner
import com.qimian233.ztool.hook.modules.systemui.qs.SliderColorHook
import com.qimian233.ztool.hook.modules.systemui.qs.SliderRoundCornerHook
import com.qimian233.ztool.hook.modules.systemui.qs.PortraitSplitShadeHook
import com.qimian233.ztool.hook.modules.systemui.qs.QsPanelWidthHook
import com.qimian233.ztool.hook.modules.systemui.qs.ControlCenterLongPressHook
import com.qimian233.ztool.hook.modules.systemui.qs.HideDetailIndicatorHook
import com.qimian233.ztool.hook.modules.systemui.qs.HideSmallTileDetailIndicatorHook
import com.qimian233.ztool.hook.modules.systemui.qs.SmallTileLongPressDetailHook
import com.qimian233.ztool.hook.modules.systemui.qs.SliderStyleHook
import com.qimian233.ztool.hook.modules.systemui.qs.SwapSlidersHook
import com.qimian233.ztool.hook.modules.systemui.qs.VolumeSliderFidelityHook
import com.qimian233.ztool.hook.modules.systemui.qs.VolumeSliderLongPressHook
import com.qimian233.ztool.hook.modules.systemui.qs.VolumeSliderPercentageHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.NativeNotificationIcon
import com.qimian233.ztool.hook.modules.systemui.statusbar.NotificationIconHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.NotificationOverflowDotHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.StatusBarChipsFilterHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.ZuiScreenRecordLiveChipHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.SystemUIBatteryHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.SystemUIClockHook
import com.qimian233.ztool.hook.modules.systemui.statusbar.SystemUINetworkSpeedHook
import com.qimian233.ztool.hook.modules.systemui.wallpaper.DesktopLiveWallpaperHook
import com.qimian233.ztool.hook.modules.systemui.wallpaper.ShadeWallpaperZoomFollowHook
import com.qimian233.ztool.hook.modules.wallpaper.ChargeAnimationFixModule
import com.qimian233.ztool.hook.modules.zuiui.ZuiDialogSkinHook
import com.qimian233.ztool.hook.modules.zuiui.ZuiLoadingIndicatorHook
import com.qimian233.ztool.hook.modules.zuiui.ZuiSwitchStyleHook

import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface

/** Registers and dispatches hooks by target scope. */
// See docs/research/network_speed_refactor_plan.md for lifecycle replay constraints.
object HookManager {

    private val hookModules: MutableList<BaseHookModule> = ArrayList()
    private var initialized = false
    @Volatile
    private var currentProcessName: String = ""

    private val savedPackageParams: MutableList<XposedModuleInterface.PackageLoadedParam> =
        ArrayList()
    private var savedSystemServerParam: XposedModuleInterface.SystemServerStartingParam? = null

    fun initialize(xposed: XposedInterface, processName: String = "") {
        if (processName.isNotBlank()) {
            currentProcessName = processName
        }
        if (initialized) return
        registerAllModules(xposed)
    }

    fun getProcessName(): String =
        currentProcessName.ifBlank { HookHealthReporter.resolveProcessName() }

    private fun registerAllModules(xposed: XposedInterface) {
        registerSystemServerModules()
        registerZuiWidgetModules()
        registerSystemUIModules()
        registerSettingsModules()
        registerPermissionControllerModules()
        registerPackageInstallerModules()
        registerLauncherModules()
        registerDesktopLauncherModules()
        registerGameServiceModules()
        registerOtaModules()
        registerWallpaperSettingsModules()
        registerDocumentsUIModules()
        registerFreeformSidebarModules()
        registerSafeCenterModules()
        registerMobileDesktopModules()
        registerTbEngineModules()
        registerLenovoDeviceServiceModules()
        registerTabPushoutModules()
        registerZuiPerformanceModules()
        registerSogouImeModules()
        registerResolverModules()
        registerPenServiceModules()

        for (module in hookModules) {
            module.setXposedInterface(xposed)
        }

        initialized = true
    }

    private fun registerSystemServerModules() {
        registerHookModule(ForceImmersiveModeSystemHook())
        registerHookModule(DisableFlagSecure())
        registerHookModule(BypassWeakBiometricTimeout())
        registerHookModule(AllowGetPackages())
        registerHookModule(AllowAllRestrictedSettings())
        registerHookModule(AllowUntrustedTouch())
        registerHookModule(ForceScreenOnOffAnimation())
        registerHookModule(DisableVolumeWarnDialog())
        registerHookModule(DisableAlertWindowNotification())
        registerHookModule(KeepRotation())
        registerHookModule(WorkModePortrait())
        registerHookModule(AllowRelativeAppLaunch())
        registerHookModule(ForceRelativeAppFreeform())
        registerHookModule(FreeformEdgeBubbleHook())
        registerHookModule(DisableHbmThermalLimit())
        registerHookModule(ClipboardAccessToastHook())
        registerHookModule(SystemSplitScreenMandatory())
        registerHookModule(UnlockOvCommonAppListHook())
        registerHookModule(FineVolumeSteps())
        registerHookModule(VolumeKeyNonlinearRamp())
        registerHookModule(PenHapticWaveformRedirectHook())
        registerHookModule(DisableGameAudio())
        registerHookModule(HalfWidthPunctHook())
        registerHookModule(AiInputExpand())
        registerHookModule(PreventFreewriteImeHijackHook())
        registerHookModule(DisableSoftKeyboardSuppressionHook())
        registerHookModule(ShadeWallpaperZoomSystemHook())
        registerHookModule(ResolverSingleTargetHook())
        registerHookModule(ShareDeleteScreenshotSystemHook())

        // Package manager core patches
        registerHookModule(PackageManagerDowngradeHook())
        registerHookModule(PackageManagerSignatureBypassHook())
        registerHookModule(PackageManagerVerificationAgentHook())
        registerHookModule(PackageManagerDigestBypassHook())
        registerHookModule(PackageManagerExactSigMatchBypassHook())
        registerHookModule(PackageManagerSharedUserBypassHook())
        registerHookModule(PackageManagerHiddenApiHook())
        registerHookModule(PackageManagerArscBypassHook())
    }

    private fun registerZuiWidgetModules() {
        registerHookModule(ZuiDialogSkinHook())
        registerHookModule(ZuiLoadingIndicatorHook())
        registerHookModule(ZuiSwitchStyleHook())
    }

    private fun registerSystemUIModules() {
        registerHookModule(OwnerInfoSystemUiHook())
        registerHookModule(SystemUIClockHook())
        registerHookModule(SystemUIChargeWattsHook())
        registerHookModule(SystemUIRealWatts())
        registerHookModule(NotificationIconHook())
        registerHookModule(NotificationOverflowDotHook())
        registerHookModule(StatusBarChipsFilterHook())
        registerHookModule(ZuiScreenRecordLiveChipHook())
        registerHookModule(CustomControlCenterDate())
        registerHookModule(ControlCenterNoTileLabelsHook())
        registerHookModule(CustomHeadUpTilesHook())
        registerHookModule(NoChargeAnimation())
        registerHookModule(NativeNotificationIcon())
        registerHookModule(SystemUINetworkSpeedHook())
        registerHookModule(SystemUIBatteryHook())
        registerHookModule(ForceImmersiveMode())
        registerHookModule(AospScrollCaptureHook())
        registerHookModule(AutoBrightnessOffsetHook())
        registerHookModule(ShadeReboundFix())
        registerHookModule(ScreenshotCropMinSizeHook())
        registerHookModule(AospPowerMenuHook())
        registerHookModule(AospPowerMenuActionsHook())
        registerHookModule(ZuiPhonePowerMenuHook())
        registerHookModule(AospScreenRecordHook())
        registerHookModule(ZuiScreenRecordEnhanceHook())
        registerHookModule(ChargeAnimationDurationHook())
        registerHookModule(ForceLenovoAOD())
        registerHookModule(ForceNativeAod())
        registerHookModule(BypassFaceAuthTimeout())
        registerHookModule(LockScreenClockColorHook())
        registerHookModule(CustomQsRoundCorner())
        registerHookModule(SliderRoundCornerHook())
        registerHookModule(SliderColorHook())
        registerHookModule(BrightnessSliderPercentageHook())
        registerHookModule(VolumeSliderPercentageHook())
        registerHookModule(VolumeSliderFidelityHook())
        registerHookModule(ControlCenterLongPressHook())
        registerHookModule(VolumeSliderLongPressHook())
        registerHookModule(HideDetailIndicatorHook())
        registerHookModule(HideSmallTileDetailIndicatorHook())
        registerHookModule(SmallTileLongPressDetailHook())
        registerHookModule(CustomQsColor())
        registerHookModule(NotificationCenterTransparency())
        registerHookModule(GuestModeController())
        registerHookModule(PortraitSplitShadeHook())
        registerHookModule(QsPanelWidthHook())
        registerHookModule(SliderStyleHook())
        registerHookModule(SwapSlidersHook())
        registerHookModule(CustomChargeAnimation())
        registerHookModule(FineVolumeStepsSliderHook())
        registerHookModule(MediaOutputDialogCenterHook())
        registerHookModule(MediaOutputDialogColorHook())
        registerHookModule(DesktopLiveWallpaperHook())
        registerHookModule(ShadeWallpaperZoomFollowHook())
        // Also targets ScopeKeys.LAUNCHER
        registerHookModule(WindowCornerRadiusHook())

        // Freeform window chrome
        registerHookModule(FreeformFullscreenThresholdHook())
        registerHookModule(FreeformBottomEdgeResizeHook())
        registerHookModule(FreeformCornerHandleIndicatorHook())
        registerHookModule(FreeformEdgeBubbleDragLimitHook())
        registerHookModule(FreeformForeheadOverlayHook())
        registerHookModule(FreeformForeheadColorSampleHook())
        registerHookModule(FreeformNonlinearAnimationHook())
        registerHookModule(FreeformHandleMenuAnimHook())
        registerHookModule(PcTaskbarCompactControls())
    }

    private fun registerSettingsModules() {
        registerHookModule(OneVisionCompletion())
        registerHookModule(AllowDisplayDolbyHook())
        registerHookModule(SettingSplitScreenMandatory())
        registerHookModule(AppInfoHeaderDetailsHook())
        registerHookModule(AboutDeviceCpuHook())
        registerHookModule(AboutDeviceRamHook())
        registerHookModule(AboutDeviceRomHook())
        registerHookModule(AboutDeviceModelHook())
        registerHookModule(AboutDeviceSoftwareHook())
        registerHookModule(AboutDeviceAndroidVersionHook())
        registerHookModule(AboutDeviceHeaderImageHook())
        registerHookModule(ZToolSettingsEntryHook())
        registerHookModule(HideOtaUpdateHint())
        registerHookModule(KeyboardRepeatKeysHook())
        registerHookModule(LocaleListEditorHook())
        registerHookModule(SettingsAppIconUnmaskHook())
    }

    private fun registerPermissionControllerModules() {
        registerHookModule(PermissionControllerHook())
    }

    private fun registerPackageInstallerModules() {
        registerHookModule(PackageInstallerStyleHook())
        registerHookModule(PackageInstallerV2DarkColorHook())
        registerHookModule(PackageInstallerAppDetailsHook())
        registerHookModule(LenovoPackageInstallerHook())
        registerHookModule(PackageInstallerOemDialogHook())
        registerHookModule(PackageInstallerButtonSkinHook())
    }

    private fun registerLauncherModules() {
        registerHookModule(DisableForceStop())
        registerHookModule(ZuiLauncherHotseatHook())
        registerHookModule(LauncherFreeformEntryHook())
        registerHookModule(LauncherFreeformSwipeTriggerHook())
        registerHookModule(LauncherAppIconUnmaskHook())
        registerHookModule(LauncherIconPackHook())
        registerHookModule(CustomGridSize())
        registerHookModule(CleanGlobalSearch())
        registerHookModule(DisableDockBar())
        registerHookModule(DisableDockBackground())
        registerHookModule(RecentTaskMemoryViewHook())
        registerHookModule(LauncherNoLabelMode())
        registerHookModule(LauncherDrawerNoLabelMode())
        registerHookModule(LauncherLabelTextScaleHook())
        registerHookModule(LauncherDrawerLabelTextScaleHook())
        registerHookModule(BluePointRemovalHook())
        registerHookModule(DismissCloudFolderConfirmation())
        registerHookModule(BigFolderAlignHook())
        registerHookModule(BigFolderExternalTitleHook())
        registerHookModule(BigFolderDisableBackgroundHook())
        registerHookModule(SmallFolderDisableBackgroundHook())
        registerHookModule(LauncherBigFolderBlurGuardHook())
        registerHookModule(DisableRecentAppsDisplay())
        registerHookModule(BatchUninstall())
        registerHookModule(LauncherWideGridHook())
        registerHookModule(IconScaleOverrideHook())
        registerHookModule(LauncherQuickstepWallpaperZoomHook())
        registerHookModule(LauncherShareAppShortcutHook())
        registerHookModule(LauncherShareAppRenameHook())
        registerHookModule(LauncherShareAppApksHook())
        registerHookModule(LauncherPopupShortcutColumnsHook())
        registerHookModule(LauncherLiquidGlassHook())
        registerHookModule(LauncherInterruptSensitivityHook())
    }

    private fun registerDesktopLauncherModules() {
        registerHookModule(WorkDesktopPortrait())
        registerHookModule(PcAllAppsPortraitGrid())
        registerHookModule(WorkspaceLabelTwoLine())
    }

    private fun registerGameServiceModules() {
        registerHookModule(AutoMistakeTouchHook())
        registerHookModule(DisableGameAudioApp())
        registerHookModule(DeviceModelDisguiseHook())
        registerHookModule(CpuFrequencyFix())
        registerHookModule(SocTemperatureFix())
    }

    private fun registerOtaModules() {
        registerHookModule(DisableOtaCheck())
        registerHookModule(LocalOtaSafPickerHook())
        registerHookModule(NoAutoOtaInstall())
        registerHookModule(BlockOtaInstallDialog())
        registerHookModule(HideOtaNotifications())
        registerHookModule(OtaChangelogLineSpacingHook())
    }

    private fun registerWallpaperSettingsModules() {
        registerHookModule(ChargeAnimationFixModule())
    }

    private fun registerDocumentsUIModules() {
        registerHookModule(DocumentsUIBypass())
    }

    private fun registerFreeformSidebarModules() {
        registerHookModule(SidebarDrawerHook())
        registerHookModule(SidebarDisableAutoHideHook())
    }

    private fun registerSafeCenterModules() {
        registerHookModule(DisableAllVirusScans())
        registerHookModule(EnableAutorunByDefault())
    }

    private fun registerMobileDesktopModules() {
        registerHookModule(AutoAcceptFileTransferHook())
        registerHookModule(BypassShareWarningHook())
        registerHookModule(DisableNearbyShareAutoOffHook())
    }

    private fun registerTbEngineModules() {
        registerHookModule(DisableTbEngineAutoDownload())
        registerHookModule(DisableTbEngineAutoInstall())
        registerHookModule(DisableTbEngineAppUpdate())
        registerHookModule(DisableTbEnginePush())
        registerHookModule(DisableTbEngineReporting())
        registerHookModule(LocalOtaSafInstallHook())
        registerHookModule(SignTbEngineLocalOta())
        registerHookModule(LenovoOTAHook())
    }

    private fun registerLenovoDeviceServiceModules() {
        registerHookModule(DisableLsfDevicePush())
        registerHookModule(DisableLsfDeviceAutoInstall())
        registerHookModule(DisableLsfDeviceAppListReporting())
    }

    private fun registerTabPushoutModules() {
        registerHookModule(DisableTabPushoutSdacRegister())
    }

    private fun registerZuiPerformanceModules() {
        registerHookModule(BlockPowerPolicySync())
        registerHookModule(BlockGamePolicyUpdate())
    }

    private fun registerSogouImeModules() {
        registerHookModule(SogouEnterKeyHook())
    }

    private fun registerResolverModules() {
        registerHookModule(ResolverMenuHook())
        registerHookModule(ShareDeleteScreenshotResolverHook())
    }

    private fun registerPenServiceModules() {
        registerHookModule(PenServiceDirectFreewriteHook())
    }

    fun registerHookModule(module: BaseHookModule) {
        if (!hookModules.contains(module)) {
            hookModules.add(module)
        }
    }

    fun handlePackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        savedPackageParams.add(param)
        val processName = getProcessName().ifBlank { param.packageName }
        val outcomes = ArrayList<HookInitOutcome>(16)
        for (module in hookModules) {
            val outcome = module.safeHandleLoadPackage(param, processName)
            if (outcome !== HookInitOutcome.Skipped) {
                outcomes.add(outcome)
            }
        }
        if (outcomes.isNotEmpty()) {
            HookHealthReporter.enqueue(outcomes, isSystemServer = false)
        }
    }

    fun handleSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) {
        savedSystemServerParam = param
        val processName = getProcessName().ifBlank { "system_server" }
        val outcomes = ArrayList<HookInitOutcome>(36)
        for (module in hookModules) {
            val outcome = module.safeHandleSystemServerStarting(param, processName)
            if (outcome !== HookInitOutcome.Skipped) {
                outcomes.add(outcome)
            }
        }
        if (outcomes.isNotEmpty()) {
            HookHealthReporter.enqueue(outcomes, isSystemServer = true)
        }
    }

    /** Returns saved package-load parameters for hot reload. */
    fun getSavedPackageParams(): List<XposedModuleInterface.PackageLoadedParam> =
        savedPackageParams

    /** Returns saved system-server parameters for hot reload. */
    fun getSavedSystemServerParam(): XposedModuleInterface.SystemServerStartingParam? =
        savedSystemServerParam

    /** Restores lifecycle parameters from the previous module generation. */
    fun restoreLifecycleParams(
        packageParams: List<XposedModuleInterface.PackageLoadedParam>?,
        systemServerParam: XposedModuleInterface.SystemServerStartingParam?,
        processName: String? = null
    ) {
        savedPackageParams.clear()
        if (packageParams != null) {
            savedPackageParams.addAll(packageParams)
        }
        savedSystemServerParam = systemServerParam
        if (!processName.isNullOrBlank()) {
            currentProcessName = processName
        }
    }

    /** Registers the new generation of Hook modules. */
    fun reinitializeForHotReload(xposed: XposedInterface) {
        hookModules.clear()
        registerAllModules(xposed)
    }

    /** Replays saved lifecycle events for the current Hook modules. */
    fun replayAllHooks() {
        val systemServer = savedSystemServerParam
        val resolvedProcess = getProcessName()
        val outcomes = ArrayList<HookInitOutcome>(32)
        for (module in hookModules) {
            if (systemServer != null) {
                try {
                    val outcome = module.safeHandleSystemServerStarting(
                        systemServer,
                        resolvedProcess.ifBlank { "system_server" }
                    )
                    if (outcome !== HookInitOutcome.Skipped) {
                        outcomes.add(outcome)
                    }
                } catch (_: Throwable) {
                }
            }
            for (param in savedPackageParams) {
                try {
                    val outcome = module.safeHandleLoadPackage(
                        param,
                        resolvedProcess.ifBlank { param.packageName }
                    )
                    if (outcome !== HookInitOutcome.Skipped) {
                        outcomes.add(outcome)
                    }
                } catch (_: Throwable) {
                }
            }
        }
        if (outcomes.isNotEmpty()) {
            HookHealthReporter.enqueue(outcomes, isSystemServer = systemServer != null)
        }
    }
}
