package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.ProvideZToolUiScale
import java.util.Locale
import kotlin.math.roundToInt

/** Renders one [SettingItem] in the 1998 Award CMOS Setup skin. */
@Composable
internal fun BiosSettingItem(
    item: SettingItem,
    supported: Boolean,
    effectiveEnabled: Boolean,
    unsupportedSummary: String?,
    modifier: Modifier = Modifier
) {
    val helpState = LocalBiosHelpState.current
    val enabledLabel = stringResource(R.string.common_bios_value_enabled)
    val disabledLabel = stringResource(R.string.common_bios_value_disabled)

    when (item) {
        is SettingItem.Switch -> BiosToggleRow(
            itemKey = item.key,
            title = item.title,
            summary = unsupportedSummary ?: item.summary,
            checked = if (supported) item.checked else false,
            onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
            enabled = effectiveEnabled,
            supported = supported,
            unsupportedHintText = unsupportedSummary,
            role = Role.Switch,
            enabledLabel = enabledLabel,
            disabledLabel = disabledLabel,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.SplitSwitch -> BiosSplitSwitchRow(
            itemKey = item.key,
            title = item.title,
            summary = unsupportedSummary ?: item.summary,
            checked = if (supported) item.checked else false,
            onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
            onClick = if (supported) item.onClick else { {} },
            enabled = effectiveEnabled,
            actionEnabled = effectiveEnabled && item.actionEnabled,
            supported = supported,
            unsupportedHintText = unsupportedSummary,
            enabledLabel = enabledLabel,
            disabledLabel = disabledLabel,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Checkbox -> BiosToggleRow(
            itemKey = item.key,
            title = item.title,
            summary = unsupportedSummary ?: item.summary,
            checked = if (supported) item.checked else false,
            onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
            enabled = effectiveEnabled,
            supported = supported,
            unsupportedHintText = unsupportedSummary,
            role = Role.Checkbox,
            enabledLabel = enabledLabel,
            disabledLabel = disabledLabel,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Dropdown<*> -> BiosDropdownRow(
            item = item,
            summary = unsupportedSummary ?: item.summary,
            enabled = effectiveEnabled,
            supported = supported,
            unsupportedHintText = unsupportedSummary,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Slider -> BiosSliderRow(
            item = item,
            summary = unsupportedSummary ?: item.summary,
            enabled = effectiveEnabled,
            supported = supported,
            unsupportedHintText = unsupportedSummary,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.TextInput -> BiosTextInputRow(
            item = item,
            summary = unsupportedSummary ?: item.summary,
            enabled = effectiveEnabled,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Entry -> BiosMenuRow(
            itemKey = item.key,
            title = item.title,
            summary = unsupportedSummary ?: item.summary,
            trailingMarker = "▶",
            enabled = effectiveEnabled,
            onClick = item.onClick,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Action -> BiosMenuRow(
            itemKey = item.key,
            title = item.title,
            summary = unsupportedSummary ?: item.summary,
            trailingMarker = null,
            enabled = effectiveEnabled,
            onClick = item.onClick,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.ColorPreview -> BiosColorPreviewRow(
            item = item,
            summary = unsupportedSummary ?: item.summary,
            enabled = effectiveEnabled,
            helpState = helpState,
            modifier = modifier
        )

        is SettingItem.Custom -> BiosDoubleBorderBox(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            containerColor = BiosColors.Blue,
            borderColor = BiosColors.LightGray,
            contentPadding = PaddingValues(8.dp)
        ) {
            item.content()
        }
    }
}

@Composable
private fun BiosToggleRow(
    itemKey: String,
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    supported: Boolean,
    unsupportedHintText: String?,
    role: Role,
    enabledLabel: String,
    disabledLabel: String,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val stateText = if (!supported && !unsupportedHintText.isNullOrBlank()) {
        unsupportedHintText
    } else if (checked) {
        enabledLabel
    } else {
        disabledLabel
    }

    BiosKeyValueRow(
        itemKey = itemKey,
        title = title,
        valueText = "[$stateText]",
        summary = summary,
        enabled = enabled,
        helpState = helpState,
        semanticsDescription = "$title: $stateText",
        role = role,
        onRowClick = {
            if (enabled) showMenu = true
        },
        modifier = modifier
    )

    if (showMenu) {
        BiosOptionDialog(
            title = title,
            options = listOf(true, false),
            selectedPredicate = { it == checked },
            optionLabel = { if (it) enabledLabel else disabledLabel },
            onOptionSelected = { selected ->
                showMenu = false
                if (selected != checked) onCheckedChange(selected)
            },
            onDismissRequest = { showMenu = false }
        )
    }
}

private enum class BiosSplitSwitchAction {
    Enable,
    Disable,
    Configure
}

@Composable
private fun BiosSplitSwitchRow(
    itemKey: String,
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    enabled: Boolean,
    actionEnabled: Boolean,
    supported: Boolean,
    unsupportedHintText: String?,
    enabledLabel: String,
    disabledLabel: String,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val configureLabel = stringResource(R.string.common_bios_configure_label)
    val stateText = if (!supported && !unsupportedHintText.isNullOrBlank()) {
        unsupportedHintText
    } else if (checked) {
        enabledLabel
    } else {
        disabledLabel
    }
    val valueDisplay = if (actionEnabled) "[$stateText ▶]" else "[$stateText]"

    BiosKeyValueRow(
        itemKey = itemKey,
        title = title,
        valueText = valueDisplay,
        summary = summary,
        enabled = enabled,
        helpState = helpState,
        semanticsDescription = "$title: $stateText",
        role = Role.Switch,
        onRowClick = {
            if (enabled) showMenu = true
        },
        modifier = modifier
    )

    if (showMenu) {
        val options = buildList {
            add(BiosSplitSwitchAction.Enable)
            add(BiosSplitSwitchAction.Disable)
            if (actionEnabled) add(BiosSplitSwitchAction.Configure)
        }
        BiosOptionDialog(
            title = title,
            options = options,
            selectedPredicate = { option ->
                when (option) {
                    BiosSplitSwitchAction.Enable -> checked
                    BiosSplitSwitchAction.Disable -> !checked
                    BiosSplitSwitchAction.Configure -> false
                }
            },
            optionLabel = { option ->
                when (option) {
                    BiosSplitSwitchAction.Enable -> enabledLabel
                    BiosSplitSwitchAction.Disable -> disabledLabel
                    BiosSplitSwitchAction.Configure -> configureLabel
                }
            },
            onOptionSelected = { selected ->
                showMenu = false
                when (selected) {
                    BiosSplitSwitchAction.Enable -> if (!checked) onCheckedChange(true)
                    BiosSplitSwitchAction.Disable -> if (checked) onCheckedChange(false)
                    BiosSplitSwitchAction.Configure -> onClick()
                }
            },
            onDismissRequest = { showMenu = false }
        )
    }
}

@Composable
private fun <T> BiosDropdownRow(
    item: SettingItem.Dropdown<T>,
    summary: String?,
    enabled: Boolean,
    supported: Boolean,
    unsupportedHintText: String?,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val canOpen = enabled && item.options.isNotEmpty()
    val displayValue = if (!supported && !unsupportedHintText.isNullOrBlank()) {
        unsupportedHintText
    } else {
        item.value
    }

    BiosKeyValueRow(
        itemKey = item.key,
        title = item.label,
        valueText = "[$displayValue]",
        summary = summary,
        enabled = enabled,
        helpState = helpState,
        semanticsDescription = "${item.label}: $displayValue",
        role = Role.DropdownList,
        onRowClick = {
            if (canOpen) showMenu = true
        },
        modifier = modifier
    )

    if (showMenu) {
        BiosOptionDialog(
            title = item.label,
            options = item.options,
            selectedPredicate = { item.optionLabel(it) == item.value },
            optionLabel = item.optionLabel,
            optionSupportingText = item.optionSupportingText,
            onOptionSelected = { selected ->
                showMenu = false
                item.onOptionSelected(selected)
            },
            onDismissRequest = { showMenu = false }
        )
    }
}

@Composable
private fun BiosKeyValueRow(
    itemKey: String,
    title: String,
    valueText: String?,
    summary: String?,
    enabled: Boolean,
    helpState: BiosHelpState?,
    semanticsDescription: String,
    role: Role? = null,
    onRowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    val isKeyboardMode = isKeyboardInputMode()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var hasFocus by remember { mutableStateOf(false) }
    val isHighlighted = isPressed || hasFocus || (!isKeyboardMode && helpState?.selectedKey == itemKey)
    val hasError = LocalSettingRowHasError.current
    val titleColor = when {
        !enabled -> BiosColors.LightGray
        isHighlighted -> BiosColors.Yellow
        hasError -> BiosColors.LightRed
        else -> BiosColors.White
    }
    val valueColor = if (enabled) BiosColors.Yellow else BiosColors.LightGray

    val rowModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 44.dp)
        .background(if (isHighlighted) BiosColors.Red else Color.Transparent)
        .onFocusChanged { state ->
            val nowFocused = state.hasFocus
            if (nowFocused && !hasFocus) {
                helpState?.select(itemKey, title, summary)
            }
            hasFocus = nowFocused
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            helpState?.select(itemKey, title, summary)
            onRowClick()
        }
        .semantics(mergeDescendants = true) {
            contentDescription = semanticsDescription
            if (role != null) this.role = role
            if (!enabled) disabled()
        }
        .padding(horizontal = 10.dp, vertical = 8.dp)

    if (valueText != null && (valueText.length > 22 || (isNarrow && valueText.length > 3))) {
        Column(modifier = rowModifier) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = valueColor,
                modifier = Modifier.align(Alignment.End)
            )
        }
    } else {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = Modifier.weight(1f)
            )
            if (valueText != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BiosMenuRow(
    itemKey: String,
    title: String,
    summary: String?,
    trailingMarker: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    BiosKeyValueRow(
        itemKey = itemKey,
        title = title,
        valueText = trailingMarker,
        summary = summary,
        enabled = enabled,
        helpState = helpState,
        semanticsDescription = title,
        role = Role.Button,
        onRowClick = { if (enabled) onClick() },
        modifier = modifier
    )
}

@Composable
private fun BiosColorPreviewRow(
    item: SettingItem.ColorPreview,
    summary: String?,
    enabled: Boolean,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    val isKeyboardMode = isKeyboardInputMode()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var hasFocus by remember { mutableStateOf(false) }
    val isHighlighted = isPressed || hasFocus || (!isKeyboardMode && helpState?.selectedKey == item.key)
    val hexText = formatBiosColorHex(item.color)
    val hasError = LocalSettingRowHasError.current
    val titleColor = when {
        !enabled -> BiosColors.LightGray
        isHighlighted -> BiosColors.Yellow
        hasError -> BiosColors.LightRed
        else -> BiosColors.White
    }
    val valueColor = if (enabled) BiosColors.Yellow else BiosColors.LightGray

    val rowModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 44.dp)
        .background(if (isHighlighted) BiosColors.Red else Color.Transparent)
        .onFocusChanged { state ->
            val nowFocused = state.hasFocus
            if (nowFocused && !hasFocus) {
                helpState?.select(item.key, item.title, summary)
            }
            hasFocus = nowFocused
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            helpState?.select(item.key, item.title, summary)
            if (enabled) item.onClick()
        }
        .semantics(mergeDescendants = true) {
            contentDescription = "${item.title}: $hexText"
            role = Role.Button
            if (!enabled) disabled()
        }
        .padding(horizontal = 10.dp, vertical = 8.dp)

    val swatchAndHex: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(item.color)
                    .border(1.dp, BiosColors.White)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = hexText,
                style = MaterialTheme.typography.bodyMedium,
                color = valueColor,
                maxLines = 1
            )
        }
    }

    if (isNarrow) {
        Column(modifier = rowModifier) {
            Text(text = item.title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            Spacer(modifier = Modifier.height(4.dp))
            Box(modifier = Modifier.align(Alignment.End)) { swatchAndHex() }
        }
    } else {
        Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            swatchAndHex()
        }
    }
}

@Composable
private fun BiosSliderRow(
    item: SettingItem.Slider,
    summary: String?,
    enabled: Boolean,
    supported: Boolean,
    unsupportedHintText: String?,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    val isKeyboardMode = isKeyboardInputMode()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var hasFocus by remember { mutableStateOf(false) }
    val isHighlighted = isPressed || hasFocus || (!isKeyboardMode && helpState?.selectedKey == item.key)
    val hasError = LocalSettingRowHasError.current
    val titleColor = when {
        !enabled -> BiosColors.LightGray
        isHighlighted -> BiosColors.Yellow
        hasError -> BiosColors.LightRed
        else -> BiosColors.White
    }
    val valueDisplay = item.valueText ?: formatBiosSliderValue(item.value)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isHighlighted) BiosColors.Red else Color.Transparent)
            .ztoolKeyboardSliderRow(
                value = item.value,
                valueRange = item.valueRange,
                steps = item.steps,
                enabled = enabled,
                onValueChange = { next ->
                    helpState?.select(item.key, item.title, summary)
                    item.onValueChange(next)
                },
                onValueChangeFinished = item.onValueChangeFinished,
                shape = RectangleShape,
                interactionSource = interactionSource,
                onFocused = { helpState?.select(item.key, item.title, summary) },
                onFocusStateChanged = { hasFocus = it }
            )
            .pointerInput(item.key, item.title, summary) {
                detectTapGestures { helpState?.select(item.key, item.title, summary) }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "${item.title}: $valueDisplay"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = item.value.coerceIn(item.valueRange.start, item.valueRange.endInclusive),
                    range = item.valueRange,
                    steps = item.steps
                )
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    val snapped = snapSliderValue(target, item.valueRange, item.steps)
                    item.onValueChange(snapped)
                    item.onValueChangeFinished?.invoke()
                    true
                }
                if (!enabled) disabled()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "[$valueDisplay]",
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BiosColors.Yellow else BiosColors.LightGray,
                maxLines = 1
            )
        }
        if (!supported && !unsupportedHintText.isNullOrBlank()) {
            Text(
                text = "[$unsupportedHintText]",
                style = MaterialTheme.typography.bodySmall,
                color = BiosColors.LightGray,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        BiosBlockSlider(
            value = item.value,
            onValueChange = { next ->
                helpState?.select(item.key, item.title, summary)
                item.onValueChange(next)
            },
            valueRange = item.valueRange,
            steps = item.steps,
            onValueChangeFinished = item.onValueChangeFinished,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .ztoolDisableChildFocus()
        )
    }
}

/** Interactive block-character slider bar (`[-] ██████░░░░ [+]`) for BIOS mode. */
@Composable
internal fun BiosBlockSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val currentValue by rememberUpdatedState(value)
    val stepDelta = sliderStepDelta(valueRange, steps)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BiosStepTextButton(
            label = "[-]",
            enabled = enabled && currentValue > valueRange.start + 1e-5f,
            onClick = {
                val next = snapSliderValue(currentValue - stepDelta, valueRange, steps)
                onValueChange(next)
                onValueChangeFinished?.invoke()
            }
        )
        Spacer(modifier = Modifier.width(8.dp))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 32.dp)
                .border(1.dp, if (enabled) BiosColors.LightGray else BiosColors.DarkGray)
                .background(BiosColors.Blue)
                .pointerInput(enabled, valueRange, steps) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val fraction = if (size.width > 0) (offset.x / size.width).coerceIn(0f, 1f) else 0f
                        val raw = valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
                        onValueChange(snapSliderValue(raw, valueRange, steps))
                        onValueChangeFinished?.invoke()
                    }
                }
                .pointerInput(enabled, valueRange, steps) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = { onValueChangeFinished?.invoke() },
                        onDragCancel = { onValueChangeFinished?.invoke() },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = if (size.width > 0) {
                                (change.position.x / size.width).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val raw = valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
                            onValueChange(snapSliderValue(raw, valueRange, steps))
                        }
                    )
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val blockCount = ((maxWidth / 14.dp).toInt()).coerceIn(10, 26)
            val barText = buildSliderBlocks(
                value = value,
                valueRange = valueRange,
                steps = steps,
                blockCount = blockCount
            )
            Text(
                text = barText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BiosColors.Yellow else BiosColors.LightGray,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        BiosStepTextButton(
            label = "[+]",
            enabled = enabled && currentValue < valueRange.endInclusive - 1e-5f,
            onClick = {
                val next = snapSliderValue(currentValue + stepDelta, valueRange, steps)
                onValueChange(next)
                onValueChangeFinished?.invoke()
            }
        )
    }
}

@Composable
private fun BiosStepTextButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 36.dp, minHeight = 32.dp)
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
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) BiosColors.Yellow else BiosColors.LightGray,
            maxLines = 1
        )
    }
}

@Composable
private fun BiosTextInputRow(
    item: SettingItem.TextInput,
    summary: String?,
    enabled: Boolean,
    helpState: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    val isKeyboardMode = isKeyboardInputMode()
    var isEditing by remember { mutableStateOf(false) }
    var isBrowseFocused by remember { mutableStateOf(false) }
    val headerTitle = item.title ?: item.label
    val isHighlighted = isBrowseFocused || (!isKeyboardMode && !isEditing && helpState?.selectedKey == item.key)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isHighlighted) BiosColors.Red else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                !enabled -> BiosColors.LightGray
                isHighlighted || isEditing -> BiosColors.Yellow
                else -> BiosColors.White
            }
        )
        Spacer(modifier = Modifier.height(6.dp))
        ZToolTwoStageTextEditBox(
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = item.singleLine,
            showBrowseRing = false,
            onBrowseFocused = { helpState?.select(item.key, headerTitle, summary) },
            onEnterEditMode = { helpState?.select(item.key, headerTitle, summary) },
            onStateChanged = { editing, browseFocused ->
                isEditing = editing
                isBrowseFocused = browseFocused
            }
        ) {
            BiosOutlinedTextField(
                value = item.value,
                onValueChange = { next ->
                    helpState?.select(item.key, headerTitle, summary)
                    item.onValueChange(next)
                },
                label = if (item.title != null) item.label else "",
                placeholder = item.placeholder,
                singleLine = item.singleLine,
                enabled = enabled,
                isBrowseHighlighted = this.isBrowseFocused,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Rectangular bracketed pixel text input for BIOS mode. */
@Composable
internal fun BiosOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    isBrowseHighlighted: Boolean = false,
    highlightBackgroundOnBrowse: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        !enabled -> BiosColors.DarkGray
        isError -> BiosColors.Red
        focused || isBrowseHighlighted -> BiosColors.Yellow
        else -> BiosColors.LightGray
    }
    val boxBackground = if (isBrowseHighlighted && highlightBackgroundOnBrowse && !focused) {
        BiosColors.Red
    } else {
        BiosColors.Blue
    }
    val textColor = if (enabled) BiosColors.Yellow else BiosColors.LightGray

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = BiosColors.LightGray,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(boxBackground)
                .border(1.dp, borderColor)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[",
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BiosColors.White else BiosColors.LightGray
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BiosColors.LightGray,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    readOnly = readOnly,
                    singleLine = singleLine,
                    textStyle = LocalTextStyle.current.merge(
                        MaterialTheme.typography.bodyMedium.copy(color = textColor)
                    ),
                    cursorBrush = SolidColor(BiosColors.Yellow),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "]",
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BiosColors.White else BiosColors.LightGray
            )
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) BiosColors.Yellow else BiosColors.LightGray,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .let { if (isError) it.background(BiosColors.Red).padding(horizontal = 4.dp) else it }
            )
        }
    }
}

/** Award CMOS rectangular option-picker modal used by toggles, dropdowns, and FAB menus. */
@Composable
internal fun <T> BiosOptionDialog(
    title: String,
    options: List<T>,
    selectedPredicate: (T) -> Boolean,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    onDismissRequest: () -> Unit,
    optionSupportingText: ((T) -> String?)? = null
) {
    val initialIndex = remember(options) {
        options.indexOfFirst(selectedPredicate).coerceAtLeast(0)
    }
    val focusRequesters = remember(options.size) {
        List(options.size) { FocusRequester() }
    }
    var focusedOptionIndex by remember(options.size) { mutableIntStateOf(-1) }

    LaunchedEffect(options.size) {
        if (options.isNotEmpty()) {
            try { focusRequesters[initialIndex].requestFocus() } catch (_: Throwable) {}
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideZToolUiScale {
            BiosDoubleBorderBox(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    .widthIn(max = 520.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.Escape -> {
                                onDismissRequest()
                                true
                            }
                            Key.DirectionUp -> {
                                if (options.isNotEmpty()) {
                                    val base = if (focusedOptionIndex >= 0) focusedOptionIndex else initialIndex
                                    val next = cycleMenuHighlightIndex(base, options.size, -1)
                                    try { focusRequesters[next].requestFocus() } catch (_: Throwable) {}
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionDown -> {
                                if (options.isNotEmpty()) {
                                    val base = if (focusedOptionIndex >= 0) focusedOptionIndex else initialIndex
                                    val next = cycleMenuHighlightIndex(base, options.size, 1)
                                    try { focusRequesters[next].requestFocus() } catch (_: Throwable) {}
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    },
                title = title,
                containerColor = BiosColors.Blue,
                borderColor = BiosColors.White,
                titleColor = BiosColors.Yellow,
                dropShadow = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
            ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    options.forEachIndexed { index, option ->
                        val isSelected = selectedPredicate(option)
                        val label = optionLabel(option)
                        val supporting = optionSupportingText?.invoke(option)?.takeIf { it.isNotBlank() }
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        var isItemFocused by remember { mutableStateOf(false) }
                        val highlighted = isPressed || isItemFocused || (focusedOptionIndex < 0 && isSelected)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequesters[index])
                                .onFocusChanged { state ->
                                    isItemFocused = state.hasFocus
                                    if (state.hasFocus) {
                                        focusedOptionIndex = index
                                    } else if (focusedOptionIndex == index) {
                                        focusedOptionIndex = -1
                                    }
                                }
                                .background(if (highlighted) BiosColors.Red else Color.Transparent)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null
                                ) { onOptionSelected(option) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = (if (isSelected) "▶ " else "  ") + label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (highlighted) BiosColors.Yellow else BiosColors.White
                            )
                            if (supporting != null) {
                                Text(
                                    text = "  $supporting",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (highlighted) BiosColors.White else BiosColors.LightGray,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(BiosColors.LightGray)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    BiosSquareActionButton(
                        text = stringResource(R.string.common_bios_esc_button),
                        isPrimary = false,
                        onClick = onDismissRequest
                    )
                }
            }
        }
        }
    }
}

@Composable
internal fun BiosSquareActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }
    val highlighted = isPressed || isFocused
    val containerColor = when {
        !enabled -> BiosColors.DarkGray
        highlighted -> BiosColors.Red
        else -> BiosColors.Blue
    }
    val contentColor = when {
        !enabled -> BiosColors.LightGray
        isPrimary || highlighted -> BiosColors.Yellow
        else -> BiosColors.White
    }
    val borderColor = when {
        !enabled -> BiosColors.DarkGray
        isPrimary || highlighted -> BiosColors.Yellow
        else -> BiosColors.White
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .onFocusChanged { isFocused = it.hasFocus }
            .background(containerColor)
            .border(1.dp, borderColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun snapSliderValue(
    raw: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int
): Float {
    val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f || steps <= 0) return clamped
    val intervals = steps + 1
    val stepIndex = (((clamped - valueRange.start) / span) * intervals).roundToInt()
        .coerceIn(0, intervals)
    return (valueRange.start + (stepIndex.toFloat() / intervals) * span)
        .coerceIn(valueRange.start, valueRange.endInclusive)
}

internal fun sliderStepDelta(
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int
): Float {
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f) return 0f
    return if (steps > 0) span / (steps + 1) else span / 20f
}

internal fun buildSliderBlocks(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    blockCount: Int = 16
): String {
    val span = valueRange.endInclusive - valueRange.start
    val snapped = snapSliderValue(value, valueRange, steps)
    val ratio = if (span > 0f) ((snapped - valueRange.start) / span).coerceIn(0f, 1f) else 0f
    val filled = (ratio * blockCount).roundToInt().coerceIn(0, blockCount)
    return "█".repeat(filled) + "░".repeat(blockCount - filled)
}

internal fun formatBiosColorHex(color: Color): String {
    return String.format(Locale.US, "#%08X", color.toArgb())
}

private fun formatBiosSliderValue(value: Float): String {
    return if (value % 1f == 0f) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}
