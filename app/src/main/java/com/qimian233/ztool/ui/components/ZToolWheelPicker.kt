package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollField
import androidx.compose.material3.ScrollFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberScrollFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.NumberPickerDefaults

/**
 * Style-aware vertical wheel picker backed by Material 3 `ScrollField` and Miuix `NumberPicker`.
 *
 * @param items Non-empty display labels; recreating or resizing the list resets the wheel cleanly.
 * @param selectedIndex Currently selected index in [items].
 * @param onSelectedIndexChange Invoked when the wheel settles on a different index.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolWheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    visibleItemCount: Int = 5,
    itemHeight: Dp = 40.dp
) {
    if (items.isEmpty()) return
    val coercedIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val style = LocalZToolThemeSpec.current.style
    val colorScheme = LocalZToolColorScheme.current

    when (style) {
        FrontendStyle.Bios -> {
            BiosWheelPicker(
                items = items,
                selectedIndex = coercedIndex,
                onSelectedIndexChange = onSelectedIndexChange,
                enabled = enabled,
                modifier = modifier
            )
        }

        FrontendStyle.Miuix -> {
            if (items.size == 1) {
                SingleItemWheelPlaceholder(
                    label = items.first(),
                    height = itemHeight * visibleItemCount,
                    enabled = enabled,
                    modifier = modifier
                )
            } else {
                key(items) {
                    NumberPicker(
                        value = coercedIndex,
                        onValueChange = { next ->
                            if (next != coercedIndex && next in items.indices) {
                                onSelectedIndexChange(next)
                            }
                        },
                        modifier = modifier,
                        enabled = enabled,
                        range = 0..items.lastIndex,
                        label = { index -> items.getOrElse(index) { "" } },
                        visibleItemCount = visibleItemCount,
                        wrapAround = false,
                        colors = NumberPickerDefaults.colors(
                            selectedTextColor = colorScheme.onSurface,
                            unselectedTextColor = colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        ),
                        textStyle = MaterialTheme.typography.titleSmall,
                        itemHeight = itemHeight
                    )
                }
            }
        }

        FrontendStyle.Material3Expressive -> {
            val wheelHeight = itemHeight * visibleItemCount
            if (items.size == 1) {
                SingleItemWheelPlaceholder(
                    label = items.first(),
                    height = wheelHeight,
                    enabled = enabled,
                    modifier = modifier
                )
            } else {
                key(items) {
                    val state = rememberScrollFieldState(
                        itemCount = items.size,
                        index = coercedIndex
                    )
                    val latestOnChange by rememberUpdatedState(onSelectedIndexChange)
                    val latestSelected by rememberUpdatedState(coercedIndex)

                    LaunchedEffect(state) {
                        snapshotFlow { state.selectedOption }
                            .distinctUntilChanged()
                            .collect { index ->
                                if (index != latestSelected && index in items.indices) {
                                    latestOnChange(index)
                                }
                            }
                    }

                    LaunchedEffect(state, coercedIndex) {
                        if (!state.isScrollInProgress && state.selectedOption != coercedIndex) {
                            state.scrollToOption(coercedIndex)
                        }
                    }

                    ScrollField(
                        state = state,
                        contentDescription = contentDescription,
                        modifier = modifier.height(wheelHeight),
                        enabled = enabled,
                        colors = ScrollFieldDefaults.colors(
                            containerColor = colorScheme.surfaceContainerHighest,
                            contentColor = colorScheme.onSurfaceVariant,
                            selectedContentColor = colorScheme.onSurface
                        ),
                        fieldAccessibilityDescription = { index -> items.getOrElse(index) { "" } },
                        field = { index, selected, itemEnabled ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = items.getOrElse(index) { "" },
                                    style = if (selected) {
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    } else {
                                        MaterialTheme.typography.bodySmall
                                    },
                                    color = when {
                                        !itemEnabled -> colorScheme.onSurface.copy(alpha = 0.38f)
                                        selected -> colorScheme.onSurface
                                        else -> colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleItemWheelPlaceholder(
    label: String,
    height: Dp,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = LocalZToolColorScheme.current
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(colorScheme.surfaceContainerHighest)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.38f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BiosWheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val canStepUp = enabled && selectedIndex > 0
    val canStepDown = enabled && selectedIndex < items.lastIndex
    val prevLabel = items.getOrNull(selectedIndex - 1).orEmpty()
    val currentLabel = items[selectedIndex]
    val nextLabel = items.getOrNull(selectedIndex + 1).orEmpty()

    Column(
        modifier = modifier
            .border(1.dp, if (enabled) BiosColors.Black else BiosColors.DarkGray)
            .background(BiosColors.Blue)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BiosWheelStepButton(
            label = "▲",
            enabled = canStepUp,
            onClick = { onSelectedIndexChange(selectedIndex - 1) }
        )
        Text(
            text = prevLabel.ifEmpty { " " },
            style = MaterialTheme.typography.bodySmall,
            color = BiosColors.LightGray,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BiosColors.Red)
                .border(1.dp, BiosColors.Yellow)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.titleSmall,
                color = BiosColors.Yellow,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = nextLabel.ifEmpty { " " },
            style = MaterialTheme.typography.bodySmall,
            color = BiosColors.LightGray,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        BiosWheelStepButton(
            label = "▼",
            enabled = canStepDown,
            onClick = { onSelectedIndexChange(selectedIndex + 1) }
        )
    }
}

@Composable
private fun BiosWheelStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 28.dp)
            .background(
                when {
                    !enabled -> BiosColors.DarkGray
                    isPressed -> BiosColors.Red
                    else -> BiosColors.Blue
                }
            )
            .border(1.dp, if (enabled) BiosColors.LightGray else BiosColors.DarkGray)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) BiosColors.Yellow else BiosColors.LightGray
        )
    }
}

/** Style-aware wrap row of quick preset chips paired with wheel pickers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ZToolWheelPresetChips(
    presets: List<Pair<T, String>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalZToolThemeSpec.current.style
    val colorScheme = LocalZToolColorScheme.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (value, label) ->
            val isSelected = value == selectedValue
            if (style == FrontendStyle.Bios) {
                var isFocused by remember { mutableStateOf(false) }
                val highlighted = isSelected || isFocused
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 32.dp)
                        .onFocusChanged { isFocused = it.hasFocus }
                        .background(if (highlighted) BiosColors.Red else BiosColors.Blue)
                        .border(1.dp, if (highlighted) BiosColors.Yellow else BiosColors.LightGray)
                        .clickable { onSelect(value) }
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSelected) "[$label]" else label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (highlighted) BiosColors.Yellow else BiosColors.White,
                        maxLines = 1
                    )
                }
            } else {
                val shape = RoundedCornerShape(10.dp)
                val containerColor = if (isSelected) {
                    colorScheme.primaryContainer
                } else {
                    colorScheme.surfaceContainerHighest
                }
                val contentColor = if (isSelected) {
                    colorScheme.onPrimaryContainer
                } else {
                    colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 32.dp)
                        .ztoolFocusIndicator(shape = shape, onActivate = { onSelect(value) })
                        .clip(shape)
                        .background(containerColor)
                        .clickable { onSelect(value) }
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
