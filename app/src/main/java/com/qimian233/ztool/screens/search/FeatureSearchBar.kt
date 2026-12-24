package com.qimian233.ztool.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.search.SearchEntry
import com.qimian233.ztool.search.SearchParentMode
import com.qimian233.ztool.search.SearchUiState
import com.qimian233.ztool.search.SearchViewModel
import com.qimian233.ztool.ui.components.BiosDoubleBorderBox
import com.qimian233.ztool.ui.components.LocalSearchOverlayState
import com.qimian233.ztool.ui.components.ZToolTwoStageTextEditBox
import com.qimian233.ztool.ui.components.searchOverlayCutout
import com.qimian233.ztool.ui.components.ztoolFocusIndicator
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.ZToolFontFamilyTextStyle

/** Docked feature search bar shared by the Features and Settings tabs. */
@Composable
fun FeatureSearchBar(
    visible: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onOpenEntry: (SearchEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val overlayState = LocalSearchOverlayState.current
    val owner = LocalViewModelStoreOwner.current
        ?: error("FeatureSearchBar requires a ViewModelStoreOwner")
    val viewModel: SearchViewModel = remember(owner) {
        ViewModelProvider(
            owner,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(SearchViewModel::class.java)) {
                        return SearchViewModel(context.applicationContext) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        )[SearchViewModel::class.java]
    }
    val uiState by viewModel.uiState.collectAsState()

    val isBios = LocalZToolThemeSpec.current.style == FrontendStyle.Bios
    AnimatedVisibility(
        visible = visible,
        enter = if (isBios) EnterTransition.None else fadeIn() + slideInVertically { -it / 4 },
        exit = if (isBios) ExitTransition.None else fadeOut() + slideOutVertically { -it / 4 }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    overlayState.bounds = coordinates.boundsInRoot()
                }
                .let { base ->
                    if (expanded) {
                        base.pointerInput(onExpandedChange) {
                            detectTapGestures { onExpandedChange(false) }
                        }
                    } else {
                        base
                    }
                }
        ) {
            when (LocalZToolThemeSpec.current.style) {
                FrontendStyle.Miuix -> MiuixFeatureSearchBar(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    uiState = uiState,
                    onQueryChanged = viewModel::setQuery,
                    onOpenEntry = onOpenEntry,
                    modifier = Modifier.fillMaxWidth()
                )
                FrontendStyle.Material3Expressive -> Material3FeatureSearchBar(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    uiState = uiState,
                    onQueryChanged = viewModel::setQuery,
                    onOpenEntry = onOpenEntry,
                    modifier = Modifier.fillMaxWidth()
                )
                FrontendStyle.Bios -> BiosFeatureSearchBar(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    uiState = uiState,
                    onQueryChanged = viewModel::setQuery,
                    onOpenEntry = onOpenEntry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun Material3FeatureSearchBar(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onOpenEntry: (SearchEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val searchBarState = rememberSearchBarState(
        initialValue = if (expanded) SearchBarValue.Expanded else SearchBarValue.Collapsed
    )
    val textFieldState = rememberTextFieldState(initialText = uiState.query)

    LaunchedEffect(uiState.query) {
        if (textFieldState.text.toString() != uiState.query) {
            textFieldState.setTextAndPlaceCursorAtEnd(uiState.query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { query ->
            onQueryChanged(query)
        }
    }

    LaunchedEffect(searchBarState.targetValue) {
        val targetExpanded = searchBarState.targetValue == SearchBarValue.Expanded
        if (targetExpanded != expanded) {
            onExpandedChange(targetExpanded)
        }
    }

    LaunchedEffect(expanded) {
        if (expanded && searchBarState.targetValue != SearchBarValue.Expanded) {
            searchBarState.animateToExpanded()
        } else if (!expanded && searchBarState.targetValue != SearchBarValue.Collapsed) {
            searchBarState.animateToCollapsed()
        }
    }

    val colors = SearchBarDefaults.colors()
    Surface(
        shape = SearchBarDefaults.dockedShape,
        color = colors.containerColor,
        contentColor = contentColorFor(colors.containerColor),
        tonalElevation = SearchBarDefaults.TonalElevation,
        shadowElevation = SearchBarDefaults.ShadowElevation,
        modifier = modifier
            .zIndex(1f)
            .searchOverlayCutout(shape = SearchBarDefaults.dockedShape)
            .pointerInput(Unit) { detectTapGestures {} }
    ) {
        Column {
            ZToolTwoStageTextEditBox(
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                moveDownExitsEdit = true,
                browseRingShape = SearchBarDefaults.dockedShape,
                onEnterEditMode = { if (!expanded) onExpandedChange(true) }
            ) {
                SearchBarDefaults.InputField(
                    // Stretch the tap/focus target to match the full-width bar around it.
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = textFieldState,
                    searchBarState = searchBarState,
                    onSearch = { onExpandedChange(false) },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = ZToolIcons.Search,
                            contentDescription = null
                        )
                    },
                    colors = colors.inputFieldColors
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = DockedEnterTransition,
                exit = DockedExitTransition
            ) {
                val windowContainerHeight = with(LocalDensity.current) {
                    LocalWindowInfo.current.containerSize.height.toDp()
                }
                val maxHeight = windowContainerHeight * DockedExpandedTableMaxHeightScreenRatio
                val minHeight = DockedExpandedTableMinHeight.coerceAtMost(maxHeight)

                Column(Modifier.heightIn(min = minHeight, max = maxHeight)) {
                    HorizontalDivider(color = colors.dividerColor)
                    ResultsContent(uiState, onOpenEntry)
                }
            }
        }
    }

    BackHandler(enabled = expanded) { onExpandedChange(false) }
}

private val DockedExpandedTableMinHeight = 240.dp
private const val DockedExpandedTableMaxHeightScreenRatio = 2f / 3f
private val DockedEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val DockedExitEasing = CubicBezierEasing(0.0f, 1.0f, 0.0f, 1.0f)
private val DockedEnterFloatSpec: FiniteAnimationSpec<Float> =
    tween(durationMillis = 600, delayMillis = 100, easing = DockedEnterEasing)
private val DockedExitFloatSpec: FiniteAnimationSpec<Float> =
    tween(durationMillis = 350, delayMillis = 100, easing = DockedExitEasing)
private val DockedEnterSizeSpec: FiniteAnimationSpec<IntSize> =
    tween(durationMillis = 600, delayMillis = 100, easing = DockedEnterEasing)
private val DockedExitSizeSpec: FiniteAnimationSpec<IntSize> =
    tween(durationMillis = 350, delayMillis = 100, easing = DockedExitEasing)
private val DockedEnterTransition: EnterTransition =
    fadeIn(DockedEnterFloatSpec) + expandVertically(DockedEnterSizeSpec)
private val DockedExitTransition: ExitTransition =
    fadeOut(DockedExitFloatSpec) + shrinkVertically(DockedExitSizeSpec)

@Composable
private fun MiuixFeatureSearchBar(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onOpenEntry: (SearchEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = LocalZToolColorScheme.current
    val resultCardShape = RoundedCornerShape(16.dp)
    top.yukonga.miuix.kmp.basic.SearchBar(
        inputField = {
            ZToolTwoStageTextEditBox(
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                moveDownExitsEdit = true,
                browseRingShape = CircleShape,
                onEnterEditMode = { if (!expanded) onExpandedChange(true) }
            ) {
                top.yukonga.miuix.kmp.basic.InputField(
                    query = uiState.query,
                    onQueryChange = onQueryChanged,
                    onSearch = { onExpandedChange(false) },
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    modifier = Modifier.searchOverlayCutout(shape = CircleShape),
                    label = stringResource(R.string.search_hint),
                    textStyle = ZToolFontFamilyTextStyle
                )
            }
        },
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
        content = {
            // Distinct result surface, inset 10dp per side (20dp narrower than the
            // input field) so it reads as an overlay card, not page content.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(top = 8.dp)
                    .searchOverlayCutout(shape = resultCardShape)
                    .clip(resultCardShape)
                    .pointerInput(Unit) { detectTapGestures {} }
                    .background(colorScheme.surfaceContainer)
                    .padding(vertical = 4.dp)
            ) {
                ResultsContent(uiState, onOpenEntry)
            }
        }
    )
}

@Composable
private fun BiosFeatureSearchBar(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onOpenEntry: (SearchEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val hintText = stringResource(R.string.search_hint)
    Column(
        modifier = modifier
            .zIndex(1f)
            .pointerInput(Unit) { detectTapGestures {} }
    ) {
        ZToolTwoStageTextEditBox(
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            moveDownExitsEdit = true,
            showBrowseRing = false,
            onEnterEditMode = { if (!expanded) onExpandedChange(true) }
        ) {
            val barHighlighted = isBrowseFocused && !isEditing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .searchOverlayCutout(shape = RectangleShape)
                    .background(if (barHighlighted) BiosColors.Red else BiosColors.Blue)
                    .border(
                        1.5.dp,
                        if (expanded || barHighlighted) BiosColors.Yellow else BiosColors.LightGray
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "[SEARCH]",
                    style = MaterialTheme.typography.labelLarge,
                    color = BiosColors.Yellow
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.query.isEmpty()) {
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (barHighlighted) BiosColors.White else BiosColors.LightGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = uiState.query,
                        onValueChange = {
                            onQueryChanged(it)
                            if (!expanded) onExpandedChange(true)
                        },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.merge(
                            MaterialTheme.typography.bodyMedium.copy(color = BiosColors.Yellow)
                        ),
                        cursorBrush = SolidColor(BiosColors.Yellow),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onExpandedChange(false) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused && !expanded) onExpandedChange(true) }
                    )
                }
                if (expanded || uiState.query.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.query.isNotEmpty()) "[CLR]" else "[ESC]",
                        style = MaterialTheme.typography.labelLarge,
                        color = BiosColors.Yellow,
                        modifier = Modifier.clickable {
                            if (uiState.query.isNotEmpty()) onQueryChanged("") else onExpandedChange(false)
                        }
                    )
                }
            }
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(6.dp))
            BiosDoubleBorderBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .searchOverlayCutout(shape = RectangleShape),
                containerColor = BiosColors.Blue,
                borderColor = BiosColors.White,
                dropShadow = true,
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                ResultsContent(uiState, onOpenEntry)
            }
        }
    }
    BackHandler(enabled = expanded) { onExpandedChange(false) }
}

/** Result area shared by both styles: hint / no-results / grouped results. */
@Composable
private fun ResultsContent(
    uiState: SearchUiState,
    onOpenEntry: (SearchEntry) -> Unit
) {
    when {
        uiState.groups.isNotEmpty() -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                uiState.groups.forEach { group ->
                    item(key = "header_${group.key.first}_${group.key.second}") {
                        SearchResultGroupHeader(groupTitleRes = group.key.first, groupSuffixRes = group.key.second)
                    }
                    items(items = group.entries, key = { it.id }) { entry ->
                        SearchResultRow(
                            entry = entry,
                            onClick = { onOpenEntry(entry) }
                        )
                    }
                }
            }
        }
        uiState.searched -> {
            Text(
                text = stringResource(R.string.search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            )
        }
        else -> {
            Text(
                text = stringResource(R.string.search_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            )
        }
    }
}

@Composable
private fun SearchResultGroupHeader(
    groupTitleRes: Int,
    groupSuffixRes: Int?
) {
    Text(
        text = stringResource(groupTitleRes) + (groupSuffixRes?.let { stringResource(it) } ?: ""),
        style = MaterialTheme.typography.titleSmall,
        color = LocalZToolColorScheme.current.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SearchResultRow(
    entry: SearchEntry,
    onClick: () -> Unit
) {
    val annotation = entry.parentTitleRes?.let { parentTitleRes ->
        val parentTitle = stringResource(parentTitleRes)
        if (entry.parentMode == SearchParentMode.REQUIRE_OFF) {
            stringResource(R.string.search_requires_parent_switch_off, parentTitle)
        } else {
            stringResource(R.string.search_requires_parent_switch, parentTitle)
        }
    } ?: entry.conditionNoteRes?.let { stringResource(it) }

    val isBios = LocalZToolThemeSpec.current.style == FrontendStyle.Bios
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }
    val biosHighlighted = isBios && (isPressed || isFocused)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isBios) {
                    Modifier
                        .onFocusChanged { isFocused = it.hasFocus }
                        .background(if (biosHighlighted) BiosColors.Red else Color.Transparent)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                        .ztoolFocusIndicator(shape = RoundedCornerShape(10.dp))
                        .clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(entry.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = if (biosHighlighted) BiosColors.Yellow else LocalZToolColorScheme.current.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            entry.summaryRes?.let { summaryRes ->
                Text(
                    text = stringResource(summaryRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            annotation?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBios) BiosColors.Yellow else LocalZToolColorScheme.current.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (isBios) {
            Text(
                text = "▶",
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.Yellow
            )
        } else {
            Icon(
                imageVector = ZToolIcons.ArrowForward,
                contentDescription = null,
                tint = LocalZToolColorScheme.current.onSurfaceVariant
            )
        }
    }
}
