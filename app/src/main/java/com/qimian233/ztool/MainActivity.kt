package com.qimian233.ztool

import android.content.res.Configuration
import android.os.Bundle
import android.view.Window
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.qimian233.ztool.service.EdgeBubbleService
import com.qimian233.ztool.data.health.HookHealthRepository
import com.qimian233.ztool.data.home.AgreementRepository
import com.qimian233.ztool.data.home.FirstrunPageSchema
import com.qimian233.ztool.data.home.FirstrunSchemaRepository
import com.qimian233.ztool.data.settings.SettingsRepository
import com.qimian233.ztool.navigation.MainRouteNavHost
import com.qimian233.ztool.data.theme.ThemePreferencesRepository
import com.qimian233.ztool.navigation.MainRoute
import com.qimian233.ztool.screens.home.EnvironmentStateListener
import com.qimian233.ztool.service.LogServiceManager
import com.qimian233.ztool.ui.components.BiosTopNavigationBar
import com.qimian233.ztool.ui.components.FloatingBottomBar
import com.qimian233.ztool.ui.components.FloatingBottomBarItem
import com.qimian233.ztool.ui.components.LocalBiosBottomNavPresent
import com.qimian233.ztool.ui.components.LocalBiosTopNavHosted
import com.qimian233.ztool.ui.components.HookHealthUiController
import com.qimian233.ztool.ui.components.LocalHookHealthUiController
import com.qimian233.ztool.ui.components.LocalSearchOverlayState
import com.qimian233.ztool.ui.components.SearchOverlayState
import com.qimian233.ztool.ui.components.SearchScrim
import com.qimian233.ztool.ui.components.ZToolNavigationBar
import com.qimian233.ztool.ui.components.ZToolNavigationBarItem
import com.qimian233.ztool.ui.components.ZToolNavigationRail
import com.qimian233.ztool.ui.components.ZToolNavigationRailItem
import com.qimian233.ztool.ui.components.ZToolNavigationRailState
import com.qimian233.ztool.ui.components.collapseNavigationRailOnPointerDown
import com.qimian233.ztool.ui.components.rememberZToolNavigationRailState
import com.qimian233.ztool.ui.components.ztoolFocusIndicator
import com.qimian233.ztool.ui.firstrun.FirstrunDisplayMode
import com.qimian233.ztool.ui.firstrun.FirstrunAgreementRoute
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.ProvideZToolWindowLayout
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.BiosPostOverlay
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalEnableFloatingBottomBar
import com.qimian233.ztool.ui.theme.LocalEnableFloatingBottomBarBlur
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolTheme
import com.qimian233.ztool.ui.theme.ZToolThemeSettings
import com.qimian233.ztool.ui.theme.ztoolRevealCoverColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity(),
    EnvironmentStateListener,
    LogServiceManager.ServiceStatusListener {

    private var isEnvironmentReady by mutableStateOf(false)
    private var currentRoute by mutableStateOf(MainRoute.Home)
    private var themeSettings by mutableStateOf(ZToolThemeSettings())
    private var firstrunDisplayMode by mutableStateOf<FirstrunDisplayMode?>(null)
    private var startedAsFirstRun by mutableStateOf(false)
    private var firstrunIntroRevealPending by mutableStateOf(false)
    private var lastClickTime = 0L
    private var unregisterThemeSettingsObserver: (() -> Unit)? = null
    private val agreementRepository by lazy { AgreementRepository(this) }
    private val firstrunSchemaRepository by lazy { FirstrunSchemaRepository(this, agreementRepository) }

    private val clickInterval = 300L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (savedInstanceState != null) {
            currentRoute = savedInstanceState.getString(KEY_CURRENT_ROUTE)
                ?.let(MainRoute::fromName)
                ?: MainRoute.Home
            isEnvironmentReady = savedInstanceState.getBoolean(KEY_ENVIRONMENT_READY, false)
            firstrunDisplayMode = savedInstanceState.getString(KEY_FIRSTRUN_DISPLAY_MODE)
                ?.let(FirstrunDisplayMode::valueOf)
            startedAsFirstRun = savedInstanceState.getBoolean(KEY_STARTED_AS_FIRST_RUN, false)
        }
        if (firstrunDisplayMode == null) {
            firstrunDisplayMode = resolveFirstrunDisplayMode()
            if (savedInstanceState == null) {
                startedAsFirstRun = firstrunDisplayMode == FirstrunDisplayMode.FirstRun
            }
        }
        firstrunIntroRevealPending = savedInstanceState == null && firstrunDisplayMode != null

        val themeRepository = ThemePreferencesRepository(applicationContext)
        themeSettings = themeRepository.loadSettings()
        unregisterThemeSettingsObserver = themeRepository.observeSettings { updatedSettings ->
            runOnUiThread {
                themeSettings = updatedSettings
                setupSystemBars(updatedSettings)
            }
        }
        setupSystemBars(themeSettings)
        LogServiceManager.setServiceStatusListener(this)

        setContent {
            ZToolTheme(settings = themeSettings) {
                com.qimian233.ztool.ui.theme.ThemeRevealProvider(
                    initialCoverColor = if (firstrunIntroRevealPending) {
                        ztoolRevealCoverColor()
                    } else {
                        null
                    }
                ) {
                    ProvideZToolWindowLayout {
                        val searchOverlay = remember { SearchOverlayState() }
                        val hookHealthRepository = remember { HookHealthRepository(applicationContext) }
                        val hookHealthState by hookHealthRepository.stateFlow.collectAsState()
                        val hookHealthController = remember(hookHealthState, hookHealthRepository) {
                            HookHealthUiController(
                                state = hookHealthState,
                                onClearRecord = hookHealthRepository::clearRecord,
                                onClearAll = hookHealthRepository::clearAll
                            )
                        }
                        var biosPostCompletedInSession by rememberSaveable { mutableStateOf(false) }
                        val canShowHomeUpgradeNotice = firstrunDisplayMode == null &&
                            (themeSettings.frontendStyle != FrontendStyle.Bios || biosPostCompletedInSession)
                        CompositionLocalProvider(
                            LocalSearchOverlayState provides searchOverlay,
                            LocalHookHealthUiController provides hookHealthController
                        ) {
                            MainTabletShell(
                                environmentReady = isEnvironmentReady,
                                selectedRoute = currentRoute,
                                themeSettings = themeSettings,
                                canShowHomeUpgradeNotice = canShowHomeUpgradeNotice,
                                isFreshFirstRun = startedAsFirstRun,
                                onDestinationSelected = ::navigateFromRail,
                                onEnvironmentStateChanged = ::onEnvironmentStateChanged,
                                onRouteChanged = ::setCurrentRouteFromHost
                            )
                            firstrunDisplayMode?.let { currentFirstrunMode ->
                                FirstrunAgreementRoute(
                                    agreementDisplayMode = currentFirstrunMode,
                                    playIntroReveal = firstrunIntroRevealPending,
                                    onIntroRevealPlayed = { firstrunIntroRevealPending = false },
                                    onAgreementAccepted = {
                                        firstrunDisplayMode = null
                                        startLsposedLogSyncIfNeeded()
                                    },
                                    onAgreementDeclined = { finishAffinity() }
                                )
                            }
                            if (themeSettings.frontendStyle == FrontendStyle.Bios &&
                                !biosPostCompletedInSession &&
                                firstrunDisplayMode == null
                            ) {
                                BiosPostOverlay(
                                    onFinished = { biosPostCompletedInSession = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        LogServiceManager.restartServiceIfNeeded(this)

        lifecycleScope.launch(Dispatchers.IO) {
            EdgeBubbleService.maybeStart(this@MainActivity.applicationContext)
        }

        val settingsRepo = SettingsRepository(applicationContext)
        settingsRepo.applyHideFromRecents()

        // Use the process scope so Activity recreation cannot cancel claimed startup work.
        if (maintenanceStarted.compareAndSet(false, true)) {
            val startupScope = ZToolApplication.startupScope

            startupScope.launch(Dispatchers.IO) {
                settingsRepo.healLauncherAliasState()
            }

            startupScope.launch(Dispatchers.IO) {
                settingsRepo.cleanupAppLogsIfNeeded()
            }
        }

        if (firstrunDisplayMode == null) {
            startLsposedLogSyncIfNeeded(settingsRepo)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        setupSystemBars(themeSettings)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CURRENT_ROUTE, currentRoute.name)
        outState.putBoolean(KEY_ENVIRONMENT_READY, isEnvironmentReady)
        firstrunDisplayMode?.let { outState.putString(KEY_FIRSTRUN_DISPLAY_MODE, it.name) }
        outState.putBoolean(KEY_STARTED_AS_FIRST_RUN, startedAsFirstRun)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterThemeSettingsObserver?.invoke()
        unregisterThemeSettingsObserver = null
        LogServiceManager.clearCallbacks()
    }

    private fun resolveFirstrunDisplayMode(): FirstrunDisplayMode? {
        val status = firstrunSchemaRepository.loadStatus()
        if (!status.everAcceptedAny) return FirstrunDisplayMode.FirstRun
        val hasStalePage = FirstrunPageSchema.entries.any { page ->
            status.acceptedVersions[page] != page.schemaVersion
        }
        return if (hasStalePage) FirstrunDisplayMode.UpdateOnly else null
    }

    fun reopenFirstrun() {
        firstrunDisplayMode = FirstrunDisplayMode.FirstRun
    }

    private fun startLsposedLogSyncIfNeeded(
        settingsRepo: SettingsRepository = SettingsRepository(applicationContext)
    ) {
        if (lsposedLogSyncStarted.compareAndSet(false, true)) {
            ZToolApplication.startupScope.launch(EnhancedShellExecutor.shellWorkDispatcher) {
                settingsRepo.syncLsposedLogs()
            }
        }
    }

    override fun onServiceStarted() {
    }

    override fun onServiceStopped() {
    }

    override fun onServiceRestartFailed() {
        runOnUiThread {
            Toast.makeText(
                this,
                getString(R.string.common_log_service_require_manual_restart),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onEnvironmentStateChanged(environmentReady: Boolean) {
        isEnvironmentReady
        isEnvironmentReady = environmentReady

        if (!environmentReady && currentRoute != MainRoute.Home) {
            currentRoute = MainRoute.Home
        }
    }

    private fun navigateFromRail(route: MainRoute) {
        if (!isEnvironmentReady && route != MainRoute.Home) return
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime < clickInterval) return
        lastClickTime = currentTime

        if (currentRoute != route) {
            currentRoute = route
        }
    }

    private fun setCurrentRouteFromHost(route: MainRoute) {
        if (!isEnvironmentReady && route != MainRoute.Home) {
            currentRoute = MainRoute.Home
            return
        }
        if (currentRoute != route) {
            currentRoute = route
        }
    }

    private fun setupSystemBars(settings: ZToolThemeSettings) {
        val window: Window = window
        val isDarkTheme = resolveDarkTheme(settings)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    private fun resolveDarkTheme(settings: ZToolThemeSettings): Boolean {
        return when {
            settings.frontendStyle == FrontendStyle.Bios -> true
            settings.themeMode == ThemeMode.FollowSystem -> (
                    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    ) == Configuration.UI_MODE_NIGHT_YES

            settings.themeMode == ThemeMode.Light -> false
            else -> true
        }
    }

    companion object {
        private const val KEY_CURRENT_ROUTE = "current_route"
        private const val KEY_ENVIRONMENT_READY = "environment_ready"
        private const val KEY_FIRSTRUN_DISPLAY_MODE = "firstrun_display_mode"
        private const val KEY_STARTED_AS_FIRST_RUN = "started_as_first_run"

        private val maintenanceStarted = AtomicBoolean(false)
        private val lsposedLogSyncStarted = AtomicBoolean(false)
    }
}

@Composable
private fun MainTabletShell(
    environmentReady: Boolean,
    selectedRoute: MainRoute,
    themeSettings: ZToolThemeSettings,
    canShowHomeUpgradeNotice: Boolean,
    isFreshFirstRun: Boolean,
    onDestinationSelected: (MainRoute) -> Unit,
    onEnvironmentStateChanged: (Boolean) -> Unit,
    onRouteChanged: (MainRoute) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selectedRouteState = rememberUpdatedState(selectedRoute)
    val onDestinationSelectedState = rememberUpdatedState(onDestinationSelected)

    LaunchedEffect(backStackEntry?.destination?.route) {
        backStackEntry?.destination?.route
            ?.let(MainRoute::fromName)
            ?.let(onRouteChanged)
    }

    // Scaffold subcomposition may install the graph after this effect; wait for a destination.
    val backStackReady = backStackEntry != null
    LaunchedEffect(environmentReady, selectedRoute, backStackReady) {
        val targetRoute = if (environmentReady) selectedRoute else MainRoute.Home

        val currentRoute = navController.currentDestination?.route?.substringBefore('?')
        if (currentRoute != null && currentRoute != targetRoute.name) {
            navController.navigate(targetRoute.name) {
                launchSingleTop = true
                restoreState = true
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val ztoolThemeSpec = LocalZToolThemeSpec.current
    val layoutSpec = LocalZToolLayoutSpec.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val useNavigationRail = isLandscape
            && layoutSpec.tier >= Tier.Medium
            && !(ztoolThemeSpec.style == FrontendStyle.Miuix && enableFloatingBottomBar)

    val bottomBarBackdrop: LayerBackdrop? =
        if (ztoolThemeSpec.style == FrontendStyle.Miuix && enableFloatingBottomBar) {
            val surfaceColor = LocalZToolColorScheme.current.surface
            rememberLayerBackdrop {
                drawRect(surfaceColor)
                drawContent()
            }
        } else {
            null
        }

    val predictiveBackGestureEnabledState = rememberUpdatedState(themeSettings.predictiveBackGestureEnabled)
    val canShowHomeUpgradeNoticeState = rememberUpdatedState(canShowHomeUpgradeNotice)
    val isFreshFirstRunState = rememberUpdatedState(isFreshFirstRun)
    val onEnvironmentStateChangedState = rememberUpdatedState(onEnvironmentStateChanged)
    // Hoist the NavHost across rail/bottom-bar branches so resizing preserves scroll and back stack.
    val routeNavHost = remember(navController) {
        movableContentOf<Modifier, Boolean> { hostModifier, useHorizontalAnimation ->
            MainRouteNavHost(
                useHorizontalAnimation = useHorizontalAnimation,
                modifier = hostModifier,
                navController = navController,
                predictiveBackGestureEnabled = predictiveBackGestureEnabledState.value,
                canShowHomeUpgradeNotice = canShowHomeUpgradeNoticeState.value,
                isFreshFirstRun = isFreshFirstRunState.value,
                onEnvironmentStateChanged = onEnvironmentStateChangedState.value
            )
        }
    }

    val searchOverlay = LocalSearchOverlayState.current
    if (ztoolThemeSpec.style == FrontendStyle.Bios) {
        Box(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalBiosTopNavHosted provides true,
                LocalBiosBottomNavPresent provides false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BiosColors.Blue)
                ) {
                    BiosTopNavigationBar(showNavigation = environmentReady) {
                        MainRoute.entriesInOrder.forEach { destination ->
                            MainNavigationBarItem(
                                destination = destination,
                                selectedRouteState = selectedRouteState,
                                onDestinationSelectedState = onDestinationSelectedState
                            )
                        }
                    }
                    routeNavHost(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        true
                    )
                }
            }
            SearchScrim(state = searchOverlay, modifier = Modifier.fillMaxSize())
        }
    } else if (useNavigationRail) {

        val navigationRailState = rememberZToolNavigationRailState()
        val density = LocalDensity.current
        // AndroidX uses a 96dp collapsed rail; subsequent layout reports its actual width.
        var materialRailWidth by remember(ztoolThemeSpec.style, density) {
            mutableStateOf(if (ztoolThemeSpec.style == FrontendStyle.Bios) 128.dp else 96.dp)
        }
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            val contentModifier = if (environmentReady) {
                Modifier.padding(start = if (ztoolThemeSpec.style == FrontendStyle.Miuix) MainNavigationRailWidth else materialRailWidth)
            } else {
                Modifier
            }

            routeNavHost(
                contentModifier
                    .fillMaxSize()
                    .collapseNavigationRailOnPointerDown(navigationRailState),
                false
            )
            if (environmentReady) {
                key(MainNavigationRailKey) {
                    MainNavigationRail(
                        selectedRouteState = selectedRouteState,
                        onDestinationSelectedState = onDestinationSelectedState,
                        navigationRailState = navigationRailState,
                        modifier = Modifier.onSizeChanged { size ->
                            materialRailWidth = with(density) { size.width.toDp() }
                        }
                    )
                }
            }
            SearchScrim(state = searchOverlay, modifier = Modifier.fillMaxSize())
        }
    } else {

        val useFloating = (ztoolThemeSpec.style == FrontendStyle.Miuix
                && enableFloatingBottomBar)

        if (useFloating) {

            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                when (ztoolThemeSpec.style) {
                    FrontendStyle.Miuix -> {
                        top.yukonga.miuix.kmp.basic.Scaffold(
                            contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
                        ) { innerPadding ->
                            routeNavHost(
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .let { if (bottomBarBackdrop != null) it.layerBackdrop(bottomBarBackdrop) else it },
                                true
                            )
                        }
                    }
                    FrontendStyle.Material3Expressive,
                    FrontendStyle.Bios -> Unit
                }

                if (environmentReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        MainNavigationBar(
                            selectedRouteState = selectedRouteState,
                            onDestinationSelectedState = onDestinationSelectedState,
                            bottomBarBackdrop = bottomBarBackdrop
                        )
                    }
                }
                SearchScrim(state = searchOverlay, modifier = Modifier.fillMaxSize())
            }
        } else {

            val bottomBar: @Composable () -> Unit = {
                if (environmentReady) {
                    MainNavigationBar(
                        selectedRouteState = selectedRouteState,
                        onDestinationSelectedState = onDestinationSelectedState,
                        bottomBarBackdrop = null
                    )
                }
            }

            val contentModifier = Modifier.fillMaxSize()

            Box(modifier = Modifier.fillMaxSize()) {
                when (ztoolThemeSpec.style) {
                    FrontendStyle.Miuix -> {
                        top.yukonga.miuix.kmp.basic.Scaffold(
                            bottomBar = bottomBar,
                            contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
                        ) { innerPadding ->
                            routeNavHost(contentModifier.padding(innerPadding), true)
                        }
                    }
                    FrontendStyle.Material3Expressive,
                    FrontendStyle.Bios -> {
                        CompositionLocalProvider(LocalBiosBottomNavPresent provides environmentReady) {
                            Scaffold(
                                bottomBar = bottomBar,
                                containerColor = LocalZToolColorScheme.current.background,
                                contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
                            ) { innerPadding ->
                                routeNavHost(contentModifier.padding(innerPadding), true)
                            }
                        }
                    }
                }
                SearchScrim(state = searchOverlay, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun MainNavigationRail(
    selectedRouteState: State<MainRoute>,
    onDestinationSelectedState: State<(MainRoute) -> Unit>,
    navigationRailState: ZToolNavigationRailState,
    modifier: Modifier = Modifier
) {
    ZToolNavigationRail(
        modifier = modifier
            .fillMaxHeight(),
        state = navigationRailState
    ) {
        MainRoute.entriesInOrder.forEach { destination ->
            MainNavigationRailItem(
                destination = destination,
                selectedRouteState = selectedRouteState,
                onDestinationSelectedState = onDestinationSelectedState
            )
        }
    }
}

@Composable
private fun MainNavigationRailItem(
    destination: MainRoute,
    selectedRouteState: State<MainRoute>,
    onDestinationSelectedState: State<(MainRoute) -> Unit>
) {
    ZToolNavigationRailItem(
        selected = selectedRouteState.value == destination,
        onClick = { onDestinationSelectedState.value(destination) },
        icon = ImageVector.vectorResource(destination.iconRes),
        label = stringResource(destination.labelRes)
    )
}

@Composable
private fun MainNavigationBar(
    selectedRouteState: State<MainRoute>,
    onDestinationSelectedState: State<(MainRoute) -> Unit>,
    bottomBarBackdrop: Backdrop? = null
) {
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val ztoolThemeSpec = LocalZToolThemeSpec.current
    val useFloating = ztoolThemeSpec.style == FrontendStyle.Miuix
            && enableFloatingBottomBar
            && bottomBarBackdrop != null

    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    if (useFloating) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            FloatingBottomBar(
                modifier = Modifier
                    .padding(bottom = if (isNarrow) 16.dp else 24.dp)
                    .focusGroup(),
                selectedIndex = { MainRoute.entriesInOrder.indexOf(selectedRouteState.value) },
                onSelected = { index ->
                    MainRoute.entriesInOrder.getOrNull(index)
                        ?.let { onDestinationSelectedState.value(it) }
                },
                backdrop = bottomBarBackdrop,
                tabsCount = MainRoute.entriesInOrder.size,
                isBlurEnabled = enableFloatingBottomBarBlur,
                compact = isNarrow,
            ) {
                MainRoute.entriesInOrder.forEach { destination ->
                    FloatingBottomBarItem(
                        onClick = { onDestinationSelectedState.value(destination) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = if (isNarrow) 56.dp else 96.dp)
                            .ztoolFocusIndicator(
                                shape = CircleShape,
                                onActivate = { onDestinationSelectedState.value(destination) }
                            )
                    ) {
                        MiuixIcon(
                            imageVector = ImageVector.vectorResource(destination.iconRes),
                            contentDescription = stringResource(destination.labelRes),
                            tint = LocalZToolColorScheme.current.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                        if (!isNarrow) {
                            MiuixText(
                                text = stringResource(destination.labelRes),
                                style = MiuixTheme.textStyles.footnote1,
                                color = LocalZToolColorScheme.current.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        return
    }

    ZToolNavigationBar(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        MainRoute.entriesInOrder.forEach { destination ->
            MainNavigationBarItem(
                destination = destination,
                selectedRouteState = selectedRouteState,
                onDestinationSelectedState = onDestinationSelectedState
            )
        }
    }
}

@Composable
private fun MainNavigationBarItem(
    destination: MainRoute,
    selectedRouteState: State<MainRoute>,
    onDestinationSelectedState: State<(MainRoute) -> Unit>
) {
    ZToolNavigationBarItem(
        selected = selectedRouteState.value == destination,
        onClick = { onDestinationSelectedState.value(destination) },
        icon = ImageVector.vectorResource(destination.iconRes),
        label = stringResource(destination.labelRes),
        modifier = Modifier
    )
}

private const val MainNavigationRailKey = "main_navigation_rail"
private val MainNavigationRailWidth = 80.dp
