package com.qimian233.ztool.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.qimian233.ztool.search.SearchEntry

/** Builds a [SettingItem.Switch] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.switchItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.Switch = SettingItem.Switch(
    title = title,
    checked = checked,
    onCheckedChange = onCheckedChange,
    summary = summary,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.SplitSwitch] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.splitSwitchItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    actionEnabled: Boolean = true,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.SplitSwitch = SettingItem.SplitSwitch(
    title = title,
    checked = checked,
    onCheckedChange = onCheckedChange,
    onClick = onClick,
    summary = summary,
    icon = icon,
    actionEnabled = actionEnabled,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.Checkbox] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.checkboxItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.Checkbox = SettingItem.Checkbox(
    title = title,
    checked = checked,
    onCheckedChange = onCheckedChange,
    summary = summary,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.Entry] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.entryItem(
    onClick: () -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.Entry = SettingItem.Entry(
    title = title,
    onClick = onClick,
    summary = summary,
    icon = icon,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.Dropdown] bound to this [SearchEntry]'s id, label, and summary. */
@Composable
fun <T> SearchEntry.dropdownItem(
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    label: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null,
    optionSupportingText: ((T) -> String?)? = null,
    optionIcon: ((T) -> (@Composable () -> Unit)?)? = null
): SettingItem.Dropdown<T> = SettingItem.Dropdown(
    label = label,
    value = value,
    options = options,
    optionLabel = optionLabel,
    onOptionSelected = onOptionSelected,
    summary = summary,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id,
    optionSupportingText = optionSupportingText,
    optionIcon = optionIcon
)

/** Builds a [SettingItem.Slider] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.sliderItem(
    value: Float,
    onValueChange: (Float) -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    valueText: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.Slider = SettingItem.Slider(
    title = title,
    value = value,
    onValueChange = onValueChange,
    summary = summary,
    valueText = valueText,
    valueRange = valueRange,
    steps = steps,
    onValueChangeFinished = onValueChangeFinished,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.TextInput] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.textInputItem(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    title: String? = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    placeholder: String? = null,
    singleLine: Boolean = true,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.TextInput = SettingItem.TextInput(
    label = label,
    value = value,
    onValueChange = onValueChange,
    title = title,
    summary = summary,
    placeholder = placeholder,
    singleLine = singleLine,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.ColorPreview] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.colorPreviewItem(
    color: Color,
    onClick: () -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.ColorPreview = SettingItem.ColorPreview(
    title = title,
    color = color,
    onClick = onClick,
    summary = summary,
    icon = icon,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.Action] bound to this [SearchEntry]'s id, title, and summary. */
@Composable
fun SearchEntry.actionItem(
    onClick: () -> Unit,
    title: String = stringResource(titleRes),
    summary: String? = summaryRes?.let { stringResource(it) },
    icon: ImageVector? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null
): SettingItem.Action = SettingItem.Action(
    title = title,
    onClick = onClick,
    summary = summary,
    icon = icon,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    enabled = enabled,
    minSdkVersion = minSdkVersion,
    maxSdkVersion = maxSdkVersion,
    unsupportedHint = unsupportedHint,
    key = id
)

/** Builds a [SettingItem.Custom] bound to this [SearchEntry]'s id. */
fun SearchEntry.customItem(
    enabled: Boolean = true,
    content: @Composable () -> Unit
): SettingItem.Custom = SettingItem.Custom(
    content = content,
    enabled = enabled,
    key = id
)

/** Overload binding [HighlightableSettingRow] directly to [spec]'s id. */
@Composable
fun HighlightableSettingRow(
    spec: SearchEntry,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    fillMaxWidth: Boolean = true,
    content: @Composable () -> Unit
) {
    HighlightableSettingRow(
        highlightKey = spec.id,
        modifier = modifier,
        shape = shape,
        fillMaxWidth = fillMaxWidth,
        content = content
    )
}
