package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import kotlinx.coroutines.flow.collectLatest
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationRailState
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixScrollBehaviorType
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar

private val LocalMiuixNavigationRowScope = staticCompositionLocalOf<RowScope?> { null }

private val LocalMaterialRailExpanded = staticCompositionLocalOf { false }

private val LocalMiuixTopAppBarScrollBehavior = staticCompositionLocalOf<MiuixScrollBehaviorType?> { null }

private val LocalBiosNavigationRowScope = staticCompositionLocalOf<RowScope?> { null }

enum class ZToolNavigationRailValue {
    Collapsed,
    Expanded
}

@Stable
class ZToolNavigationRailState(initialValue: ZToolNavigationRailValue) {
    var currentValue by mutableStateOf(initialValue)

    val expanded: Boolean
        get() = currentValue == ZToolNavigationRailValue.Expanded

    fun collapse() {
        currentValue = ZToolNavigationRailValue.Collapsed
    }

    fun expand() {
        currentValue = ZToolNavigationRailValue.Expanded
    }

    fun toggle() {
        currentValue = if (expanded) {
            ZToolNavigationRailValue.Collapsed
        } else {
            ZToolNavigationRailValue.Expanded
        }
    }
}

@Composable
fun rememberZToolNavigationRailState(
    initialValue: ZToolNavigationRailValue = ZToolNavigationRailValue.Collapsed
): ZToolNavigationRailState = remember {
    ZToolNavigationRailState(initialValue)
}

fun Modifier.collapseNavigationRailOnPointerDown(
    state: ZToolNavigationRailState
): Modifier = pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(
            requireUnconsumed = false,
            pass = PointerEventPass.Initial
        )
        state.collapse()
    }
}

@Composable
fun ZToolScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val style = LocalZToolThemeSpec.current.style
    if (style == FrontendStyle.Bios) {
        val biosHelpState = remember { BiosHelpState(hostedByScaffold = true) }
        val topNavHosted = LocalBiosTopNavHosted.current
        CompositionLocalProvider(LocalBiosHelpState provides biosHelpState) {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .ztoolEscapeToBack()
                    .background(BiosColors.Blue)
            ) {
                SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
                    val topPlaceables = subcompose("topBar", topBar).map { it.measure(constraints) }
                    val hasTopBar = topPlaceables.any { it.height > 0 && it.width > 0 }
                    val effectivePlaceables = if (hasTopBar || topNavHosted) {
                        topPlaceables
                    } else {
                        subcompose("defaultBanner") {
                            BiosDefaultTopBanner()
                        }.map { it.measure(constraints) }
                    }
                    val totalHeight = effectivePlaceables.maxOfOrNull { it.height } ?: 0
                    layout(constraints.maxWidth, totalHeight) {
                        effectivePlaceables.forEach { it.placeRelative(0, 0) }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    content(PaddingValues(0.dp))
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        floatingActionButton()
                    }
                }
                BiosHelpBar(state = biosHelpState, modifier = Modifier.fillMaxWidth())
            }
        }
        return
    }

    val useMiuix = style == FrontendStyle.Miuix
    val scrollBehavior = if (useMiuix) MiuixScrollBehavior() else null
    val scaffoldModifier = scrollBehavior?.let {
        modifier.nestedScroll(it.nestedScrollConnection)
    } ?: modifier

    CompositionLocalProvider(LocalMiuixTopAppBarScrollBehavior provides scrollBehavior) {
        if (useMiuix) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .ztoolEscapeToBack()
            ) {
                top.yukonga.miuix.kmp.basic.Scaffold(
                    modifier = scaffoldModifier,
                    topBar = topBar,
                    content = content
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp)
                ) {
                    floatingActionButton()
                }
            }
        } else {
            Scaffold(
                modifier = scaffoldModifier.ztoolEscapeToBack(),
                topBar = topBar,
                floatingActionButton = floatingActionButton,
                containerColor = LocalZToolColorScheme.current.background,
                content = content
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZToolTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    addNavIcon : Boolean = true
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val topNavHosted = LocalBiosTopNavHosted.current
        if (topNavHosted) {
            if (!addNavIcon) {
                SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
                    val probeConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                    val hasActions = subcompose("actionsProbe") {
                        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                    }.any { it.measure(probeConstraints).let { p -> p.width > 0 && p.height > 0 } }
                    if (!hasActions) {
                        layout(0, 0) {}
                    } else {
                        val barPlaceables = subcompose("hostedBar") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BiosColors.Blue)
                            ) {
                                BiosTopAppBarRow(
                                    title = title,
                                    navigationIcon = navigationIcon,
                                    actions = actions,
                                    addNavIcon = false
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(BiosColors.LightGray)
                                )
                            }
                        }.map { it.measure(constraints.copy(minHeight = 0)) }
                        val totalHeight = barPlaceables.maxOfOrNull { it.height } ?: 0
                        layout(constraints.maxWidth, totalHeight) {
                            barPlaceables.forEach { it.placeRelative(0, 0) }
                        }
                    }
                }
            } else {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .background(BiosColors.Blue)
                ) {
                    BiosTopAppBarRow(
                        title = title,
                        navigationIcon = navigationIcon,
                        actions = actions,
                        addNavIcon = true
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BiosColors.LightGray)
                    )
                }
            }
            return
        }

        val banner = stringResource(
            if (layoutSpec.tier == Tier.Narrow) R.string.common_bios_setup_banner_narrow
            else R.string.common_bios_setup_banner_wide
        )
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(BiosColors.Blue)
                .statusBarsPadding()
        ) {
            Text(
                text = banner,
                style = MaterialTheme.typography.labelSmall,
                color = BiosColors.Cyan,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
            BiosTopAppBarRow(
                title = title,
                navigationIcon = navigationIcon,
                actions = actions,
                addNavIcon = addNavIcon
            )
            BiosDoubleHorizontalRule()
        }
        return
    }
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val scrollBehavior = LocalMiuixTopAppBarScrollBehavior.current
        if (layoutSpec.tier == Tier.Narrow) {
            if (addNavIcon) {
                MiuixSmallTopAppBar(
                    title = title,
                    modifier = modifier,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            } else {
                MiuixSmallTopAppBar(
                    title = title,
                    modifier = modifier,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            }
        } else if (addNavIcon) {
            MiuixTopAppBar(
                title = title,
                modifier = modifier,
                titlePadding = layoutSpec.pageHorizontalPadding,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        } else {
            MiuixTopAppBar(
                title = title,
                modifier = modifier,
                titlePadding = layoutSpec.pageHorizontalPadding,
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        }

        return
    }

    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {},
        titleHorizontalAlignment = Alignment.Start,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = LocalZToolColorScheme.current.surface,
            scrolledContainerColor = LocalZToolColorScheme.current.surfaceContainer
        ),
        modifier = modifier
    )
}

@Composable
fun ZToolNavigationRail(
    modifier: Modifier = Modifier,
    state: ZToolNavigationRailState? = null,
    content: @Composable () -> Unit,
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val menuHeader = stringResource(R.string.common_bios_menu_title)
        Row(
            modifier = modifier
                .width(128.dp)
                .fillMaxHeight()
                .background(BiosColors.Blue)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "╡ $menuHeader ╞",
                    style = MaterialTheme.typography.titleSmall,
                    color = BiosColors.Yellow,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                content()
            }
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(BiosColors.LightGray)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(BiosColors.Blue)
            )
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(BiosColors.LightGray)
            )
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val railState = state ?: rememberZToolNavigationRailState()
        val miuixRailState = rememberNavigationRailState(railState.currentValue.toMiuixValue())

        SyncMiuixNavigationRailState(
            zToolState = railState,
            miuixState = miuixRailState
        )

        MiuixNavigationRail(
            modifier = modifier,
            state = miuixRailState
        ) {
            content()
        }
        return
    }

    val railState = state ?: rememberZToolNavigationRailState()
    val materialState = rememberWideNavigationRailState(
        if (railState.expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed
    )
    LaunchedEffect(railState, materialState) {
        snapshotFlow { railState.expanded }.collectLatest { expanded ->
            if (expanded) materialState.expand() else materialState.collapse()
        }
    }
    CompositionLocalProvider(
        LocalMaterialRailExpanded provides (materialState.targetValue == WideNavigationRailValue.Expanded)
    ) {
        WideNavigationRail(
            state = materialState,
            colors = WideNavigationRailDefaults.colors(
                containerColor = LocalZToolColorScheme.current.surface,
                contentColor = LocalZToolColorScheme.current.onSurface
            ),
            arrangement = Arrangement.Center,
            modifier = modifier
        ) {
            content()
        }
    }
}

@Composable
private fun SyncMiuixNavigationRailState(
    zToolState: ZToolNavigationRailState,
    miuixState: NavigationRailState
) {
    LaunchedEffect(zToolState, miuixState) {
        snapshotFlow { zToolState.currentValue }
            .collectLatest { value ->
                val miuixValue = value.toMiuixValue()
                if (miuixState.currentValue != miuixValue) {
                    when (value) {
                        ZToolNavigationRailValue.Collapsed -> miuixState.collapse()
                        ZToolNavigationRailValue.Expanded -> miuixState.expand()
                    }
                }
            }
    }

    LaunchedEffect(zToolState, miuixState) {
        snapshotFlow { miuixState.currentValue }
            .collectLatest { value ->
                val zToolValue = value.toZToolValue()
                if (zToolState.currentValue != zToolValue) {
                    zToolState.currentValue = zToolValue
                }
            }
    }
}

private fun ZToolNavigationRailValue.toMiuixValue(): NavigationRailValue {
    return when (this) {
        ZToolNavigationRailValue.Collapsed -> NavigationRailValue.Collapsed
        ZToolNavigationRailValue.Expanded -> NavigationRailValue.Expanded
    }
}

private fun NavigationRailValue.toZToolValue(): ZToolNavigationRailValue {
    return when (this) {
        NavigationRailValue.Collapsed -> ZToolNavigationRailValue.Collapsed
        NavigationRailValue.Expanded -> ZToolNavigationRailValue.Expanded
    }
}

@Composable
fun ZToolNavigationRailItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var isFocused by remember { mutableStateOf(false) }
        val highlighted = selected || isPressed || isFocused
        Box(
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .onFocusChanged { isFocused = it.hasFocus }
                .background(if (highlighted) BiosColors.Red else Color.Transparent)
                .let { if (isFocused) it.border(1.dp, BiosColors.Yellow) else it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = if (selected) "▶ $label" else "  $label",
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    !enabled -> BiosColors.LightGray
                    highlighted -> BiosColors.Yellow
                    else -> BiosColors.White
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        Box(
            modifier = modifier.ztoolFocusIndicator(
                shape = RoundedCornerShape(14.dp),
                enabled = enabled,
                onActivate = onClick
            )
        ) {
            MiuixNavigationRailItem(
                selected = selected,
                onClick = onClick,
                icon = icon,
                label = label,
            )
        }
        return
    }

    WideNavigationRailItem(
        railExpanded = LocalMaterialRailExpanded.current,
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(28.dp)
            )
        },
        label = { Text(label) },
        enabled = enabled,
        colors = WideNavigationRailItemDefaults.colors(
            selectedIconColor = LocalZToolColorScheme.current.onSecondaryContainer,
            selectedTextColorTopIconPosition = LocalZToolColorScheme.current.onSurface,
            selectedTextColorStartIconPosition = LocalZToolColorScheme.current.onSurface,
            selectedIndicatorColor = LocalZToolColorScheme.current.secondaryContainer,
            unselectedIconColor = LocalZToolColorScheme.current.onSurfaceVariant,
            unselectedTextColor = LocalZToolColorScheme.current.onSurfaceVariant
        ),
        modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(16.dp), enabled = enabled)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZToolNavigationBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(BiosColors.Blue)
                .navigationBarsPadding()
        ) {
            BiosDoubleHorizontalRule()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusGroup()
            ) {
                CompositionLocalProvider(LocalBiosNavigationRowScope provides this) {
                    content()
                }
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.NavigationBar(
            modifier = modifier
                .navigationBarsPadding()
                .height(64.dp)
                .focusGroup(),
            color = LocalZToolColorScheme.current.surface,
        ) {
            CompositionLocalProvider(LocalMiuixNavigationRowScope provides this) { content() }
        }
        return
    }

    // ShortNavigationBar's MeasurePolicy constrains items against incoming minWidth;
    // Box resets min constraints so caller fillMaxWidth() cannot stretch every item to bar width.
    Box(modifier = modifier.focusGroup()) {
        ShortNavigationBar(
            containerColor = LocalZToolColorScheme.current.surface,
            contentColor = LocalZToolColorScheme.current.onSurface,
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZToolNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val rowScope = LocalBiosNavigationRowScope.current ?: return
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var isFocused by remember { mutableStateOf(false) }
        val highlighted = selected || isPressed || isFocused
        val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
        with(rowScope) {
            Box(
                modifier = modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .onFocusChanged { isFocused = it.hasFocus }
                    .background(if (highlighted) BiosColors.Red else Color.Transparent)
                    .let { if (isFocused) it.border(1.dp, BiosColors.Yellow) else it }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        onClick = onClick
                    )
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        selected && !isNarrow -> "► $label ◄"
                        selected -> "[$label]"
                        else -> label
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        !enabled -> BiosColors.LightGray
                        highlighted -> BiosColors.Yellow
                        else -> BiosColors.White
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val rowScope = LocalMiuixNavigationRowScope.current ?: return
        with(rowScope) {
            MiuixNavigationBarItem(
                selected = selected,
                onClick = onClick,
                icon = icon,
                label = label,
                modifier = modifier
                    .weight(1f)
                    .width(80.dp)
                    .height(72.dp)
                    .ztoolFocusIndicator(
                        shape = RoundedCornerShape(14.dp),
                        enabled = enabled,
                        onActivate = onClick
                    ),
                enabled = enabled
            )
        }
        return
    }

    ShortNavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(28.dp)
            )
        },
        label = { Text(label) },
        modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(16.dp), enabled = enabled),
        enabled = enabled,
        colors = ShortNavigationBarItemDefaults.colors(
            selectedIconColor = LocalZToolColorScheme.current.onSecondaryContainer,
            selectedTextColorTopIconPosition = LocalZToolColorScheme.current.onSurface,
            selectedTextColorStartIconPosition = LocalZToolColorScheme.current.onSurface,
            selectedIndicatorColor = LocalZToolColorScheme.current.secondaryContainer,
            unselectedIconColor = LocalZToolColorScheme.current.onSurfaceVariant,
            unselectedTextColor = LocalZToolColorScheme.current.onSurfaceVariant
        )
    )
}

/** Hosts the top BIOS copyright banner and optional horizontal navigation strip. */
@Composable
internal fun BiosTopNavigationBar(
    showNavigation: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val banner = stringResource(
        if (LocalZToolLayoutSpec.current.tier == Tier.Narrow) R.string.common_bios_setup_banner_narrow
        else R.string.common_bios_setup_banner_wide
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BiosColors.Blue)
            .statusBarsPadding()
    ) {
        Text(
            text = banner,
            style = MaterialTheme.typography.labelSmall,
            color = BiosColors.Cyan,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
        if (showNavigation) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(BiosColors.LightGray)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusGroup()
            ) {
                CompositionLocalProvider(LocalBiosNavigationRowScope provides this) {
                    content()
                }
            }
        }
        BiosDoubleHorizontalRule()
    }
}

@Composable
private fun BiosTopAppBarRow(
    title: String,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    addNavIcon: Boolean
) {
    val escLabel = stringResource(R.string.common_bios_esc_button)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (addNavIcon) {
            var navFocused by remember { mutableStateOf(false) }
            SubcomposeLayout(
                modifier = Modifier.onFocusChanged { navFocused = it.hasFocus }
            ) { constraints ->
                val navPlaceables = subcompose("navIcon", navigationIcon).map {
                    it.measure(constraints.copy(minWidth = 0, minHeight = 0))
                }
                val hasNav = navPlaceables.any { it.width > 0 && it.height > 0 }
                if (!hasNav) {
                    layout(0, 0) {}
                } else {
                    val badgePlaceables = subcompose("escBadge") {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 32.dp)
                                .background(if (navFocused) BiosColors.Red else BiosColors.Blue)
                                .border(1.dp, if (navFocused) BiosColors.Yellow else BiosColors.LightGray)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = escLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = BiosColors.Yellow,
                                maxLines = 1
                            )
                        }
                    }.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
                    val w = maxOf(
                        navPlaceables.maxOf { it.width },
                        badgePlaceables.maxOf { it.width }
                    )
                    val h = maxOf(
                        navPlaceables.maxOf { it.height },
                        badgePlaceables.maxOf { it.height }
                    )
                    val hiddenNav = subcompose("hiddenNav") {
                        Box(
                            modifier = Modifier
                                .size(w.toDp(), h.toDp())
                                .alpha(0f),
                            contentAlignment = Alignment.Center
                        ) {
                            navigationIcon()
                        }
                    }.map { it.measure(constraints.copy(minWidth = w, minHeight = h, maxWidth = w, maxHeight = h)) }
                    layout(w, h) {
                        badgePlaceables.forEach {
                            it.placeRelative((w - it.width) / 2, (h - it.height) / 2)
                        }
                        hiddenNav.forEach { it.placeRelative(0, 0) }
                    }
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = BiosColors.Yellow,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        CompositionLocalProvider(LocalContentColor provides BiosColors.Yellow) {
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

@Composable
private fun BiosDefaultTopBanner() {
    val banner = stringResource(
        if (LocalZToolLayoutSpec.current.tier == Tier.Narrow) R.string.common_bios_setup_banner_narrow
        else R.string.common_bios_setup_banner_wide
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BiosColors.Blue)
            .statusBarsPadding()
    ) {
        Text(
            text = banner,
            style = MaterialTheme.typography.titleSmall,
            color = BiosColors.Yellow,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
        BiosDoubleHorizontalRule()
    }
}
