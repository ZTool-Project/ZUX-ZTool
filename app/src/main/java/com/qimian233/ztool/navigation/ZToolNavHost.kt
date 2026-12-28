package com.qimian233.ztool.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.qimian233.ztool.BuildConfig
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.screens.features.FeaturesMainRoute
import com.qimian233.ztool.screens.freeform.FreeformHubSettingsRoute
import com.qimian233.ztool.screens.freeformbar.FreeformBarSettingsRoute
import com.qimian233.ztool.screens.gametool.GameToolSettingsRoute
import com.qimian233.ztool.screens.home.HomeCardPreviewRoute
import com.qimian233.ztool.screens.home.HomeMainRoute
import com.qimian233.ztool.screens.home.ModuleStatusRoute
import com.qimian233.ztool.screens.launcher.LauncherSettingsRoute
import com.qimian233.ztool.screens.launcher.bigfolder.LauncherBigFolderSettingsRoute
import com.qimian233.ztool.screens.launcher.dock.LauncherDockSettingsRoute
import com.qimian233.ztool.screens.launcher.grid.LauncherGridSettingsRoute
import com.qimian233.ztool.screens.launcher.icon.LauncherIconSettingsRoute
import com.qimian233.ztool.screens.launcher.misc.LauncherMiscSettingsRoute
import com.qimian233.ztool.screens.launcher.recents.LauncherRecentsSettingsRoute
import com.qimian233.ztool.screens.launcher.shortcuts.LauncherShortcutsSettingsRoute
import com.qimian233.ztool.screens.mobiledesktop.MobileDesktopSettingsRoute
import com.qimian233.ztool.screens.ota.OtaSettingsRoute
import com.qimian233.ztool.screens.packageinstaller.PackageInstallerSettingsRoute
import com.qimian233.ztool.screens.resolver.ResolverMenuSettingsRoute
import com.qimian233.ztool.screens.safecenter.SafeCenterSettingsRoute
import com.qimian233.ztool.screens.sogouime.SogouImeSettingsRoute
import com.qimian233.ztool.screens.pp.ZuiPerformanceSettingsRoute
import com.qimian233.ztool.screens.tbengine.TbEngineSettingsRoute
import com.qimian233.ztool.screens.lsfdevice.DeviceServiceSettingsRoute
import com.qimian233.ztool.screens.ztoolsettings.SettingsMainRoute
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAboutRoute
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAboutRouteName
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAcknowledgementsRoute
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsChangelogRoute
import com.qimian233.ztool.screens.ztoolsettings.advanced.EngineeringCodesRoute
import com.qimian233.ztool.screens.ztoolsettings.advanced.PreferenceEditorRoute
import com.qimian233.ztool.screens.ztoolsettings.advanced.SettingsAdvancedRoute
import com.qimian233.ztool.screens.ztoolsettings.misc.SettingsMiscRoute
import com.qimian233.ztool.screens.ztoolsettings.theme.ThemeSettingsRoute
import com.qimian233.ztool.screens.systemframework.FrameworkSettingsRoute
import com.qimian233.ztool.screens.systemui.SystemUiSettingsRoute
import com.qimian233.ztool.screens.systemui.animation.AnimationWallpaperSettingsRoute
import com.qimian233.ztool.screens.systemui.controlcenter.ControlCenterSettingsRoute
import com.qimian233.ztool.screens.systemui.controlcenter.portrait.ControlCenterPortraitSettingsRoute
import com.qimian233.ztool.screens.systemui.controlcenter.tiles.ControlCenterTilesSettingsRoute
import com.qimian233.ztool.screens.systemui.lockscreen.LockScreenSettingsRoute
import com.qimian233.ztool.screens.systemui.misc.SystemUiMiscSettingsRoute
import com.qimian233.ztool.screens.systemui.statusbar.StatusBarSettingsRoute
import com.qimian233.ztool.screens.zuisetting.AboutDeviceInfoRoute
import com.qimian233.ztool.screens.zuisetting.FontManagerRoute
import com.qimian233.ztool.screens.zuisetting.SettingsDetailRoute
import com.qimian233.ztool.screens.zuisetting.magicwindowsearch.SearchPageRoute
import com.qimian233.ztool.screens.zuiui.ZuiUiComponentsRoute
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec

private const val SettingsNavigationAnimationMillis = 320

/**
 * Optional query arg carrying a [com.qimian233.ztool.search.SearchEntry] id; screens
 * scroll to and pulse-highlight the matching row after landing.
 */
private const val TargetArg = "target"

/** Route pattern accepting the optional highlight target. */
private fun routeWithTarget(base: String) = "$base?$TargetArg={$TargetArg}"

private val highlightTargetArguments = listOf(
    androidx.navigation.navArgument(TargetArg) {
        type = androidx.navigation.NavType.StringType
        nullable = true
        defaultValue = null
    }
)

internal fun NavBackStackEntry.highlightTarget(): String? =
    arguments?.getString(TargetArg)

@Composable
internal fun MainRouteNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController,
    predictiveBackGestureEnabled: Boolean,
    canShowHomeUpgradeNotice: Boolean = true,
    isFreshFirstRun: Boolean = false,
    onEnvironmentStateChanged: (Boolean) -> Unit,
    useHorizontalAnimation: Boolean = false
) {
    val isBiosState = rememberUpdatedState(LocalZToolThemeSpec.current.style == FrontendStyle.Bios)
    val mainForward = if (useHorizontalAnimation)
        AnimatedContentTransitionScope.SlideDirection.Left
    else
        AnimatedContentTransitionScope.SlideDirection.Up
    val mainBackward = if (useHorizontalAnimation)
        AnimatedContentTransitionScope.SlideDirection.Right
    else
        AnimatedContentTransitionScope.SlideDirection.Down
    val mainRouteEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? = {
        if (isBiosState.value) {
            EnterTransition.None
        } else {
            slideIntoContainer(
                towards = routeSlideDirection(
                    mainForwardDirection = mainForward,
                    mainBackwardDirection = mainBackward,
                    nestedForwardDirection = AnimatedContentTransitionScope.SlideDirection.Left,
                    nestedBackwardDirection = AnimatedContentTransitionScope.SlideDirection.Right
                ),
                animationSpec = tween(SettingsNavigationAnimationMillis)
            )
        }
    }
    val mainRouteExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? = {
        if (isBiosState.value) {
            ExitTransition.None
        } else {
            slideOutOfContainer(
                towards = routeSlideDirection(
                    mainForwardDirection = mainForward,
                    mainBackwardDirection = mainBackward,
                    nestedForwardDirection = AnimatedContentTransitionScope.SlideDirection.Left,
                    nestedBackwardDirection = AnimatedContentTransitionScope.SlideDirection.Right
                ),
                animationSpec = tween(SettingsNavigationAnimationMillis)
            )
        }
    }
    val mainRoutePopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? =
        {
            if (isBiosState.value) {
                EnterTransition.None
            } else {
                slideIntoContainer(
                    towards = routeSlideDirection(
                        mainForwardDirection = mainForward,
                        mainBackwardDirection = mainBackward,
                        nestedForwardDirection = AnimatedContentTransitionScope.SlideDirection.Left,
                        nestedBackwardDirection = AnimatedContentTransitionScope.SlideDirection.Right
                    ),
                    animationSpec = tween(SettingsNavigationAnimationMillis)
                )
            }
        }
    val mainRoutePopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? =
        {
            if (isBiosState.value) {
                ExitTransition.None
            } else {
                slideOutOfContainer(
                    towards = routeSlideDirection(
                        mainForwardDirection = mainForward,
                        mainBackwardDirection = mainBackward,
                        nestedForwardDirection = AnimatedContentTransitionScope.SlideDirection.Left,
                        nestedBackwardDirection = AnimatedContentTransitionScope.SlideDirection.Right
                    ),
                    animationSpec = tween(SettingsNavigationAnimationMillis)
                )
            }
        }
    val horizontalEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? =
        {
            if (isBiosState.value) {
                EnterTransition.None
            } else {
                slideIntoContainer(
                    if (isForwardNavigation()) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    },
                    animationSpec = tween(SettingsNavigationAnimationMillis)
                )
            }
        }
    val horizontalExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? = {
        if (isBiosState.value) {
            ExitTransition.None
        } else {
            slideOutOfContainer(
                if (isForwardNavigation()) {
                    AnimatedContentTransitionScope.SlideDirection.Left
                } else {
                    AnimatedContentTransitionScope.SlideDirection.Right
                },
                animationSpec = tween(SettingsNavigationAnimationMillis)
            )
        }
    }
    val horizontalPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? =
        {
            if (isBiosState.value) {
                EnterTransition.None
            } else {
                slideIntoContainer(
                    if (isForwardNavigation()) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    },
                    animationSpec = tween(SettingsNavigationAnimationMillis)
                )
            }
        }
    val horizontalPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? =
        {
            if (isBiosState.value) {
                ExitTransition.None
            } else {
                slideOutOfContainer(
                    if (isForwardNavigation()) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    },
                    animationSpec = tween(SettingsNavigationAnimationMillis)
                )
            }
        }
    val predictiveHorizontalPopEnter:
            AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition = {
        if (isBiosState.value) {
            EnterTransition.None
        } else {
            slideIntoContainer(
                if (isForwardNavigation()) {
                    AnimatedContentTransitionScope.SlideDirection.Left
                } else {
                    AnimatedContentTransitionScope.SlideDirection.Right
                },
                animationSpec = tween(SettingsNavigationAnimationMillis)
            )
        }
    }
    val predictiveHorizontalPopExit:
            AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition = {
        if (isBiosState.value) {
            ExitTransition.None
        } else {
            slideOutOfContainer(
                if (isForwardNavigation()) {
                    AnimatedContentTransitionScope.SlideDirection.Left
                } else {
                    AnimatedContentTransitionScope.SlideDirection.Right
                },
                animationSpec = tween(SettingsNavigationAnimationMillis)
            )
        }
    }

    val canShowHomeUpgradeNoticeState = rememberUpdatedState(canShowHomeUpgradeNotice)
    val isFreshFirstRunState = rememberUpdatedState(isFreshFirstRun)

    val mainNavGraph: androidx.navigation.NavGraphBuilder.() -> Unit = {
        composable(
            route = routeWithTarget(MainRoute.Home.name),
            enterTransition = mainRouteEnter,
            exitTransition = mainRouteExit,
            popEnterTransition = mainRoutePopEnter,
            popExitTransition = mainRoutePopExit,
            arguments = highlightTargetArguments
        ) {
            HomeMainRoute(
                canShowUpgradeNotice = canShowHomeUpgradeNoticeState.value,
                isFreshFirstRun = isFreshFirstRunState.value,
                onEnvironmentStateChanged = onEnvironmentStateChanged,
                onModuleStatusClick = {
                    navController.navigate(HiddenRoute.HOME_MODULE_STATUS) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = HiddenRoute.HOME_MODULE_STATUS,
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit
        ) {
            ModuleStatusRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Home.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onNavigateToTargetRoute = { targetRoute ->
                    navController.navigate(targetRoute) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = routeWithTarget(MainRoute.Features.name),
            enterTransition = mainRouteEnter,
            exitTransition = mainRouteExit,
            popEnterTransition = mainRoutePopEnter,
            popExitTransition = mainRoutePopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            FeaturesMainRoute(
                onFeatureDestinationSelected = { destination ->
                    navController.navigate(destination.route) {
                        launchSingleTop = true
                    }
                },
                onOpenSearchResult = { route ->
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = routeWithTarget(MainRoute.Settings.name),
            enterTransition = mainRouteEnter,
            exitTransition = mainRouteExit,
            popEnterTransition = mainRoutePopEnter,
            popExitTransition = mainRoutePopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsMainRoute(
                onOpenThemeSettings = {
                    navController.navigate(HiddenRoute.SETTINGS_THEME) {
                        launchSingleTop = true
                    }
                },
                onOpenAbout = {
                    navController.navigate(SettingsAboutRouteName) {
                        launchSingleTop = true
                    }
                },
                onOpenAdvanced = {
                    navController.navigate(HiddenRoute.SETTINGS_ADVANCED) {
                        launchSingleTop = true
                    }
                },
                onOpenMisc = {
                    navController.navigate(HiddenRoute.SETTINGS_MISC) {
                        launchSingleTop = true
                    }
                },
                onOpenSearchResult = { route ->
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_THEME),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ThemeSettingsRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Settings.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(SettingsAboutRouteName),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsAboutRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Settings.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenAcknowledgements = {
                    navController.navigate(HiddenRoute.SETTINGS_ACKNOWLEDGEMENTS) {
                        launchSingleTop = true
                    }
                },
                onOpenChangelog = {
                    navController.navigate(HiddenRoute.SETTINGS_CHANGELOG) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_ACKNOWLEDGEMENTS),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsAcknowledgementsRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HiddenRoute.SETTINGS_ABOUT) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_CHANGELOG),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) {
            SettingsChangelogRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HiddenRoute.SETTINGS_ABOUT) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_ADVANCED),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsAdvancedRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Settings.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenPreferenceEditor = {
                    navController.navigate(HiddenRoute.SETTINGS_PREFERENCE_EDITOR) {
                        launchSingleTop = true
                    }
                },
                onOpenHomeCardPreview = {
                    navController.navigate(HiddenRoute.SETTINGS_HOME_CARD_PREVIEW) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        // Dev-build-only home-card visual preview. Registration is skipped entirely
        // in official releases, matching the Settings → Advanced entry that opens it.
        if (BuildConfig.IS_DEV_BUILD) {
            composable(
                route = routeWithTarget(HiddenRoute.SETTINGS_HOME_CARD_PREVIEW),
                enterTransition = horizontalEnter,
                exitTransition = horizontalExit,
                popEnterTransition = horizontalPopEnter,
                popExitTransition = horizontalPopExit,
                arguments = highlightTargetArguments
            ) {
                HomeCardPreviewRoute(
                    onBack = {
                        if (!navController.popBackStack()) {
                            navController.navigate(HiddenRoute.SETTINGS_ADVANCED) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_MISC),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsMiscRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Settings.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenEngineeringCodes = {
                    navController.navigate(HiddenRoute.SETTINGS_ENGINEERING_CODES) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_ENGINEERING_CODES),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            EngineeringCodesRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Settings.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_PREFERENCE_EDITOR),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            PreferenceEditorRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HiddenRoute.SETTINGS_ADVANCED) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.PackageInstaller.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            PackageInstallerSettingsRoute(
                title = stringResource(R.string.package_installer_app_name),
                packageName = ScopeKeys.PACKAGE_INSTALLER.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.SettingsDetail.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SettingsDetailRoute(
                title = stringResource(R.string.settings_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenFontManager = {
                    navController.navigate(HiddenRoute.SETTINGS_DETAIL_FONT_MANAGER) {
                        launchSingleTop = true
                    }
                },
                onOpenAboutDeviceInfo = {
                    navController.navigate(HiddenRoute.SETTINGS_DETAIL_ABOUT_DEVICE_INFO) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_DETAIL_FONT_MANAGER),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            FontManagerRoute(
                title = stringResource(R.string.settings_font_manager_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SettingsDetail.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_DETAIL_ABOUT_DEVICE_INFO),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            AboutDeviceInfoRoute(
                title = stringResource(R.string.settings_about_device_info_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SettingsDetail.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SETTINGS_DETAIL_MAGIC_WINDOW_SEARCH),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SearchPageRoute(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SettingsDetail.route) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.GameTool.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            GameToolSettingsRoute(
                title = stringResource(R.string.game_tool_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.SystemUi.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SystemUiSettingsRoute(
                title = stringResource(R.string.system_ui_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenStatusBar = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_STATUS_BAR) {
                        launchSingleTop = true
                    }
                },
                onOpenLockScreen = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_LOCK_SCREEN) {
                        launchSingleTop = true
                    }
                },
                onOpenControlCenter = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_CONTROL_CENTER) {
                        launchSingleTop = true
                    }
                },
                onOpenAnimationWallpaper = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_ANIMATION_WALLPAPER) {
                        launchSingleTop = true
                    }
                },
                onOpenMisc = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_MISC) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_STATUS_BAR),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            StatusBarSettingsRoute(
                title = stringResource(R.string.system_ui_status_bar_page_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SystemUi.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_LOCK_SCREEN),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LockScreenSettingsRoute(
                title = stringResource(R.string.system_ui_lock_screen_page_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SystemUi.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_CONTROL_CENTER),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ControlCenterSettingsRoute(
                title = stringResource(R.string.system_ui_control_center_page_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SystemUi.route) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenTiles = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_CONTROL_CENTER_TILES) {
                        launchSingleTop = true
                    }
                },
                onOpenPortraitControlCenter = {
                    navController.navigate(HiddenRoute.SYSTEM_UI_CONTROL_CENTER_PORTRAIT) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_CONTROL_CENTER_TILES),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ControlCenterTilesSettingsRoute(
                title = stringResource(R.string.system_ui_control_center_tiles),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HiddenRoute.SYSTEM_UI_CONTROL_CENTER) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_CONTROL_CENTER_PORTRAIT),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ControlCenterPortraitSettingsRoute(
                title = stringResource(R.string.system_ui_control_center_portrait_page_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HiddenRoute.SYSTEM_UI_CONTROL_CENTER) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_ANIMATION_WALLPAPER),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            AnimationWallpaperSettingsRoute(
                title = stringResource(R.string.system_ui_animation_wallpaper_setting_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SystemUi.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.SYSTEM_UI_MISC),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SystemUiMiscSettingsRoute(
                title = stringResource(R.string.system_ui_common_misc),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.SystemUi.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.Ota.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            OtaSettingsRoute(
                title = stringResource(R.string.system_update_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.TbEngine.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            TbEngineSettingsRoute(
                title = stringResource(R.string.tb_engine_app_name),
                packageName = ScopeKeys.TB_ENGINE.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.ZuiPerformance.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ZuiPerformanceSettingsRoute(
                title = stringResource(R.string.zui_pp_app_name),
                packageName = ScopeKeys.ZUI_PERFORMANCE.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.DeviceService.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            DeviceServiceSettingsRoute(
                title = stringResource(R.string.device_service_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.FreeformBar.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            FreeformBarSettingsRoute(
                title = stringResource(R.string.freeform_sidebar_app_name),
                packageName = ScopeKeys.FREEFORM_SIDEBAR.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.UiComponents.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ZuiUiComponentsRoute(
                title = stringResource(R.string.ui_components_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.FreeformHub.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            FreeformHubSettingsRoute(
                title = stringResource(R.string.freeform_hub_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenStrategySearch = {
                    navController.navigate(HiddenRoute.SETTINGS_DETAIL_MAGIC_WINDOW_SEARCH) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.SogouIme.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SogouImeSettingsRoute(
                title = stringResource(R.string.sogou_ime_app_name),
                packageName = ScopeKeys.SOGOU_OEM_IME.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.Framework.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            FrameworkSettingsRoute(
                title = stringResource(R.string.system_framework_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.Launcher.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherSettingsRoute(
                title = stringResource(R.string.launcher_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenGrid = {
                    navController.navigate(HiddenRoute.LAUNCHER_GRID) {
                        launchSingleTop = true
                    }
                },
                onOpenIcon = {
                    navController.navigate(HiddenRoute.LAUNCHER_ICON) {
                        launchSingleTop = true
                    }
                },
                onOpenBigFolder = {
                    navController.navigate(HiddenRoute.LAUNCHER_BIG_FOLDER) {
                        launchSingleTop = true
                    }
                },
                onOpenDock = {
                    navController.navigate(HiddenRoute.LAUNCHER_DOCK) {
                        launchSingleTop = true
                    }
                },
                onOpenRecents = {
                    navController.navigate(HiddenRoute.LAUNCHER_RECENTS) {
                        launchSingleTop = true
                    }
                },
                onOpenShortcuts = {
                    navController.navigate(HiddenRoute.LAUNCHER_SHORTCUTS) {
                        launchSingleTop = true
                    }
                },
                onOpenMisc = {
                    navController.navigate(HiddenRoute.LAUNCHER_MISC) {
                        launchSingleTop = true
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_GRID),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherGridSettingsRoute(
                title = stringResource(R.string.launcher_grid_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_ICON),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherIconSettingsRoute(
                title = stringResource(R.string.launcher_icon_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_BIG_FOLDER),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherBigFolderSettingsRoute(
                title = stringResource(R.string.launcher_big_folder_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_DOCK),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherDockSettingsRoute(
                title = stringResource(R.string.launcher_dock_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_RECENTS),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherRecentsSettingsRoute(
                title = stringResource(R.string.launcher_recents_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_SHORTCUTS),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherShortcutsSettingsRoute(
                title = stringResource(R.string.launcher_shortcuts_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(HiddenRoute.LAUNCHER_MISC),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            LauncherMiscSettingsRoute(
                title = stringResource(R.string.launcher_misc_title),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(FeatureDestination.Launcher.route) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.MobileDesktop.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            MobileDesktopSettingsRoute(
                title = stringResource(R.string.mobile_desktop_app_name),
                packageName = ScopeKeys.MOBILE_DESKTOP.packageName,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.SafeCenter.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            SafeCenterSettingsRoute(
                title = stringResource(R.string.safe_center_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
        composable(
            route = routeWithTarget(FeatureDestination.ResolverMenu.route),
            enterTransition = horizontalEnter,
            exitTransition = horizontalExit,
            popEnterTransition = horizontalPopEnter,
            popExitTransition = horizontalPopExit,
            arguments = highlightTargetArguments
        ) { backStackEntry ->
            ResolverMenuSettingsRoute(
                title = stringResource(R.string.resolver_app_name),
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(MainRoute.Features.name) {
                            launchSingleTop = true
                        }
                    }
                },
                targetId = backStackEntry.highlightTarget(),
            )
        }
    }

    NavHost(
        navController = navController,
        startDestination = routeWithTarget(MainRoute.Home.name),
        modifier = modifier,
        enterTransition = { horizontalEnter() ?: EnterTransition.None },
        exitTransition = { horizontalExit() ?: ExitTransition.None },
        popEnterTransition = { horizontalPopEnter() ?: EnterTransition.None },
        popExitTransition = { horizontalPopExit() ?: ExitTransition.None },
        predictivePopEnterTransition = predictiveHorizontalPopEnter,
        predictivePopExitTransition = predictiveHorizontalPopExit,
        builder = mainNavGraph
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val interceptNonPredictiveBack = shouldInterceptNonPredictiveBack(
        predictiveBackGestureEnabled = resolveEffectivePredictiveBackEnabled(
            predictiveBackGestureEnabled = predictiveBackGestureEnabled,
            isBios = isBiosState.value
        ),
        hasCurrentBackStackEntry = backStackEntry != null,
        hasPreviousBackStackEntry = navController.previousBackStackEntry != null
    )
    // Placed after NavHost so it intercepts edge-swipe back without driving NavHost's
    // seekable transition; re-check previousBackStackEntry so rapid double-back cannot pop root.
    BackHandler(enabled = interceptNonPredictiveBack) {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }
}

internal fun canPopNavigationBackStack(
    hasCurrentBackStackEntry: Boolean,
    hasPreviousBackStackEntry: Boolean
): Boolean = hasCurrentBackStackEntry && hasPreviousBackStackEntry

internal fun resolveEffectivePredictiveBackEnabled(
    predictiveBackGestureEnabled: Boolean,
    isBios: Boolean
): Boolean = predictiveBackGestureEnabled && !isBios

internal fun shouldInterceptNonPredictiveBack(
    predictiveBackGestureEnabled: Boolean,
    hasCurrentBackStackEntry: Boolean,
    hasPreviousBackStackEntry: Boolean
): Boolean = !predictiveBackGestureEnabled && canPopNavigationBackStack(
    hasCurrentBackStackEntry = hasCurrentBackStackEntry,
    hasPreviousBackStackEntry = hasPreviousBackStackEntry
)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isForwardNavigation(): Boolean {
    return navigationRouteIndex(targetState.destination.route) >
            navigationRouteIndex(initialState.destination.route)
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.routeSlideDirection(
    mainForwardDirection: AnimatedContentTransitionScope.SlideDirection,
    mainBackwardDirection: AnimatedContentTransitionScope.SlideDirection,
    nestedForwardDirection: AnimatedContentTransitionScope.SlideDirection,
    nestedBackwardDirection: AnimatedContentTransitionScope.SlideDirection
): AnimatedContentTransitionScope.SlideDirection {
    return if (isNavigateBetweenMainRoutes()) {
        if (isForwardMainRouteNavigation()) mainForwardDirection else mainBackwardDirection
    } else if (isForwardNavigation()) {
        nestedForwardDirection
    } else {
        nestedBackwardDirection
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isForwardMainRouteNavigation(): Boolean {
    return mainRouteIndex(targetState.destination.route) >
            mainRouteIndex(initialState.destination.route)
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isNavigateBetweenMainRoutes(): Boolean {
    val targetIndex = mainRouteIndex(targetState.destination.route)
    val initialIndex = mainRouteIndex(initialState.destination.route)
    return targetIndex != initialIndex && targetIndex != -1 && initialIndex != -1
}

private fun mainRouteIndex(rawRoute: String?): Int {
    // Routes may carry the optional ?target= highlight arg; depth order cares
    // about the path only.
    val route = rawRoute?.substringBefore('?')
    if (route == null) return -1
    return when {
        route == MainRoute.Home.name || route == HiddenRoute.HOME_MODULE_STATUS -> 0
        route == MainRoute.Features.name || route.startsWith("feature/") -> 1
        route == MainRoute.Settings.name || route.startsWith("Settings") -> 2
        else -> -1
    }
}

private fun navigationRouteIndex(rawRoute: String?): Int {
    // Strip the optional ?target= highlight arg before depth lookup.
    val route = rawRoute?.substringBefore('?') ?: return -1
    return when (route) {
        MainRoute.Home.name -> 0
        HiddenRoute.HOME_MODULE_STATUS -> 1
        MainRoute.Features.name -> 1
        FeatureDestination.SettingsDetail.route -> 2
        FeatureDestination.GameTool.route -> 2
        FeatureDestination.Ota.route -> 2
        FeatureDestination.PackageInstaller.route -> 2
        FeatureDestination.SystemUi.route -> 2
        HiddenRoute.SYSTEM_UI_STATUS_BAR -> 3
        HiddenRoute.SYSTEM_UI_LOCK_SCREEN -> 3
        HiddenRoute.SYSTEM_UI_CONTROL_CENTER -> 3
        HiddenRoute.SYSTEM_UI_CONTROL_CENTER_TILES -> 4
        HiddenRoute.SYSTEM_UI_CONTROL_CENTER_PORTRAIT -> 4
        HiddenRoute.SYSTEM_UI_ANIMATION_WALLPAPER -> 3
        HiddenRoute.SYSTEM_UI_MISC -> 3
        HiddenRoute.SETTINGS_DETAIL_MAGIC_WINDOW_SEARCH -> 3
        HiddenRoute.SETTINGS_DETAIL_FONT_MANAGER -> 3
        HiddenRoute.SETTINGS_DETAIL_ABOUT_DEVICE_INFO -> 3
        FeatureDestination.Launcher.route -> 2
        HiddenRoute.LAUNCHER_GRID -> 3
        HiddenRoute.LAUNCHER_ICON -> 3
        HiddenRoute.LAUNCHER_BIG_FOLDER -> 3
        HiddenRoute.LAUNCHER_DOCK -> 3
        HiddenRoute.LAUNCHER_RECENTS -> 3
        HiddenRoute.LAUNCHER_SHORTCUTS -> 3
        HiddenRoute.LAUNCHER_MISC -> 3
        FeatureDestination.MobileDesktop.route -> 2
        FeatureDestination.Framework.route -> 2
        FeatureDestination.SafeCenter.route -> 2
        FeatureDestination.TbEngine.route -> 2
        FeatureDestination.ZuiPerformance.route -> 2
        FeatureDestination.SogouIme.route -> 2
        FeatureDestination.DeviceService.route -> 2
        FeatureDestination.FreeformBar.route -> 2
        FeatureDestination.UiComponents.route -> 2
        FeatureDestination.FreeformHub.route -> 2
        FeatureDestination.ResolverMenu.route -> 2
        MainRoute.Settings.name -> 3
        HiddenRoute.SETTINGS_THEME -> 4
        HiddenRoute.SETTINGS_ABOUT -> 4
        HiddenRoute.SETTINGS_ACKNOWLEDGEMENTS -> 5
        HiddenRoute.SETTINGS_CHANGELOG -> 5
        HiddenRoute.SETTINGS_ADVANCED -> 4
        HiddenRoute.SETTINGS_MISC -> 4
        HiddenRoute.SETTINGS_ENGINEERING_CODES -> 5
        HiddenRoute.SETTINGS_PREFERENCE_EDITOR -> 5
        HiddenRoute.SETTINGS_HOME_CARD_PREVIEW -> 5
        else -> 0
    }
}
