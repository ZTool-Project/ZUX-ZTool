package com.qimian233.ztool.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalUiScaleFactor
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.ProvideZToolUiScale
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.DropdownImpl as MiuixDropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem as MiuixDropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn as MiuixListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider as MiuixPopupPositionProvider
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup as MiuixWindowListPopup

// Trailing controls must not inflate an already clickable row beyond its minimum height.
@Composable
private fun trailingControlMinimumInteractiveSize(horizontalPadding: Dp): Dp {
    return (LocalMinimumInteractiveComponentSize.current.takeOrElse { 0.dp } - horizontalPadding)
        .coerceAtLeast(0.dp)
}

@Composable
internal fun materialRowTitleColor(enabled: Boolean): Color = when {
    !enabled -> LocalZToolColorScheme.current.onSurfaceVariant
    LocalSettingRowHasError.current -> LocalZToolColorScheme.current.error
    else -> LocalZToolColorScheme.current.onSurface
}

@Composable
private fun miuixRowTitleColor(enabled: Boolean) =
    if (!enabled) {
        val color = MiuixTheme.colorScheme.disabledOnSecondaryVariant
        BasicComponentDefaults.titleColor(color = color, disabledColor = color)
    } else if (LocalSettingRowHasError.current) {
        val errorColor = LocalZToolColorScheme.current.error
        BasicComponentDefaults.titleColor(color = errorColor, disabledColor = errorColor)
    } else {
        BasicComponentDefaults.titleColor()
    }

@Composable
private fun miuixRowSummaryColor(enabled: Boolean) =
    if (enabled) {
        BasicComponentDefaults.summaryColor()
    } else {
        val color = MiuixTheme.colorScheme.disabledOnSecondaryVariant
        BasicComponentDefaults.summaryColor(color = color, disabledColor = color)
    }

@Composable
fun ZListItem(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    leadingContent: @Composable (RowScope.() -> Unit)? = null,
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    rippleOnly: Boolean = false,
    padding: Dp? = null
) {
    val effectivePadding = padding ?: LocalZToolLayoutSpec.current.rowHorizontalPadding
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        MiuixBasicComponent(
            modifier = modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = RoundedCornerShape(14.dp),
                    enabled = enabled && onClick != null,
                    onActivate = onClick
                )
                .semantics { if (!enabled) disabled() },
            title = title,
            titleColor = miuixRowTitleColor(enabled),
            summary = summary,
            summaryColor = miuixRowSummaryColor(enabled),
            startAction = leadingContent?.let {
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        content = it
                    )
                }
            },
            endActions = trailingContent,
            insideMargin = PaddingValues(horizontal = effectivePadding, vertical = 16.dp),
            onClick = onClick?.let { action -> { if (enabled) action() } },
            enabled = enabled || rippleOnly
        )
        return
    }

    MaterialSettingListItem(
        title = title,
        summary = summary,
        modifier = modifier,
        enabled = enabled,
        rippleOnly = rippleOnly,
        onClick = onClick,
        horizontalPadding = effectivePadding,
        leadingContent = leadingContent?.let {
            { Row(verticalAlignment = Alignment.CenterVertically, content = it) }
        },
        trailingContent = trailingContent?.let {
            { Row(verticalAlignment = Alignment.CenterVertically, content = it) }
        }
    )
}

/** Style-aware clickable, selectable row for grouped or lazy lists. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolSelectableListItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    trailingLabel: String? = null,
    padding: Dp? = null
) {
    val effectivePadding = padding ?: LocalZToolLayoutSpec.current.rowHorizontalPadding
    when (LocalZToolThemeSpec.current.style) {
        FrontendStyle.Bios -> {
            var isFocused by remember { mutableStateOf(false) }
            val highlighted = selected || isFocused
            val containerColor = if (highlighted) BiosColors.Red else BiosColors.Blue
            val titleColor = if (highlighted) BiosColors.Yellow else BiosColors.White
            val summaryColor = if (highlighted) BiosColors.White else BiosColors.LightGray
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = if (index > 0) 2.dp else 0.dp)
                    .onFocusChanged { isFocused = it.hasFocus }
                    .background(containerColor)
                    .border(1.dp, if (highlighted) BiosColors.Yellow else BiosColors.LightGray)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            onClick = onClick,
                            role = Role.RadioButton
                        )
                        .padding(horizontal = effectivePadding, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selected) {
                        Text(
                            text = "▶ ",
                            style = MaterialTheme.typography.titleSmall,
                            color = BiosColors.Yellow
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary != null) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = summaryColor,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (trailingLabel != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "[$trailingLabel]",
                            style = MaterialTheme.typography.labelSmall,
                            color = BiosColors.Yellow,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        FrontendStyle.Miuix -> {
            val colorScheme = LocalZToolColorScheme.current
            val topRadius = if (index == 0) 16.dp else 0.dp
            val bottomRadius = if (index == count - 1) 16.dp else 0.dp
            val shape = RoundedCornerShape(
                topStart = topRadius,
                topEnd = topRadius,
                bottomStart = bottomRadius,
                bottomEnd = bottomRadius
            )
            val containerColor = if (selected) {
                colorScheme.primaryContainer
            } else {
                colorScheme.surfaceContainer
            }
            val titleColor = if (selected) {
                colorScheme.onPrimaryContainer
            } else {
                colorScheme.onSurface
            }
            val summaryColor = if (selected) {
                colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            } else {
                colorScheme.onSurfaceVariant
            }
            val trailingColor = if (selected) {
                colorScheme.onPrimaryContainer
            } else {
                colorScheme.onSurfaceVariant
            }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .ztoolFocusIndicator(shape = shape)
                    .clip(shape)
                    .background(containerColor)
            ) {
                if (index > 0) {
                    ZToolSettingsDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            onClick = onClick,
                            role = Role.RadioButton
                        )
                        .padding(horizontal = effectivePadding, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary != null) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = summaryColor,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (trailingLabel != null || selected) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (trailingLabel != null) {
                                Text(
                                    text = trailingLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = trailingColor,
                                    maxLines = 1
                                )
                            }
                            if (selected) {
                                if (trailingLabel != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Icon(
                                    imageVector = ZToolIcons.Check,
                                    contentDescription = null,
                                    tint = trailingColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FrontendStyle.Material3Expressive -> {
            val colorScheme = LocalZToolColorScheme.current
            val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
            val colors = ListItemDefaults.segmentedColors(
                containerColor = colorScheme.surfaceContainerHigh,
                selectedContainerColor = colorScheme.secondaryContainer,
                selectedContentColor = colorScheme.onSecondaryContainer,
                selectedSupportingContentColor = colorScheme.onSecondaryContainer,
                selectedTrailingContentColor = colorScheme.onSecondaryContainer
            )
            SegmentedListItem(
                selected = selected,
                onClick = onClick,
                shapes = shapes,
                colors = colors,
                contentPadding = PaddingValues(horizontal = effectivePadding, vertical = 12.dp),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = if (index > 0) 4.dp else 0.dp)
                    .ztoolFocusIndicator(shape = shapes.shape),
                supportingContent = summary?.let {
                    {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                trailingContent = if (trailingLabel != null || selected) {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (trailingLabel != null) {
                                Text(
                                    text = trailingLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                            if (selected) {
                                if (trailingLabel != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Icon(
                                    imageVector = ZToolIcons.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    null
                },
                content = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
fun ZToolSettingLeadingIcon(
    icon: ImageVector,
    enabled: Boolean = true
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (enabled) {
            LocalZToolColorScheme.current.onSurfaceVariant
        } else {
            LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
        },
        modifier = Modifier.size(24.dp)
    )
}

@Composable
fun ZToolSettingLeadingAvatar(
    @DrawableRes resId: Int,
    enabled: Boolean = true
) {
    Image(
        painter = painterResource(resId),
        contentDescription = null,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.38f)
    )
}

@Composable
private fun MiuixFullWidthSummaryToggleRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    rippleOnly: Boolean,
    horizontalPadding: Dp,
    role: Role,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit
) {
    val titleColors = miuixRowTitleColor(enabled)
    val summaryColors = miuixRowSummaryColor(enabled)
    val resolvedTitleColor = if (enabled) titleColors.color else titleColors.disabledColor
    val resolvedSummaryColor = if (enabled) summaryColors.color else summaryColors.disabledColor
    val interactiveModifier = when {
        enabled -> Modifier.toggleable(
            value = checked,
            enabled = true,
            role = role,
            onValueChange = onCheckedChange
        )
        rippleOnly -> Modifier
            .clickable(onClick = {})
            .semantics(mergeDescendants = true) {
                this.role = role
                toggleableState = ToggleableState(checked)
                disabled()
            }
        else -> Modifier.semantics(mergeDescendants = true) {
            this.role = role
            toggleableState = ToggleableState(checked)
            disabled()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .ztoolFocusIndicator(shape = RoundedCornerShape(14.dp), enabled = enabled)
            .then(interactiveModifier)
            .padding(horizontal = horizontalPadding, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                color = resolvedTitleColor,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.ztoolDisableChildFocus()) {
                control()
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = summary,
            style = MiuixTheme.textStyles.body2,
            color = resolvedSummaryColor,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MaterialFullWidthSummaryToggleRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    rippleOnly: Boolean,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit
) {
    val shapes = expressiveListShapes(modifier)
    val settingShapes = shapes.copy(selectedShape = shapes.shape)
    val colors = materialSegmentedSettingColors()
    val rowModifier = modifier
        .fillMaxWidth()
        .ztoolFocusIndicator(shape = shapes.shape, enabled = enabled)
        .semantics { if (!enabled) disabled() }

    SegmentedListItem(
        checked = checked,
        onCheckedChange = { if (enabled) onCheckedChange(it) },
        shapes = settingShapes,
        modifier = rowModifier,
        enabled = enabled || rippleOnly,
        colors = colors,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = materialRowTitleColor(enabled),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides
                            trailingControlMinimumInteractiveSize(horizontalPadding)
                    ) {
                        Box(modifier = Modifier.ztoolDisableChildFocus()) {
                            control()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}

@Composable
private fun MaterialToggleSwitch(
    checked: Boolean,
    enabled: Boolean
) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            disabledCheckedThumbColor = LocalZToolColorScheme.current.primary.copy(alpha = 0.38f),
            disabledCheckedTrackColor = LocalZToolColorScheme.current.primary.copy(alpha = 0.12f),
            disabledCheckedIconColor = LocalZToolColorScheme.current.onPrimary.copy(alpha = 0.38f),
            disabledUncheckedThumbColor = LocalZToolColorScheme.current.onSurface.copy(alpha = 0.38f),
            disabledUncheckedTrackColor = LocalZToolColorScheme.current.surfaceContainerHighest.copy(alpha = 0.12f),
            disabledUncheckedBorderColor = LocalZToolColorScheme.current.outline.copy(alpha = 0.12f),
            disabledUncheckedIconColor = LocalZToolColorScheme.current.onSurface.copy(alpha = 0.38f)
        ),
        thumbContent = {
            Icon(
                imageVector = if (checked) ZToolIcons.SwitchCheck else ZToolIcons.SwitchClose,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

@Composable
fun ZToolSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    padding: Dp? = null,
    rippleOnly: Boolean = false
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    val effectivePadding = padding ?: layoutSpec.rowHorizontalPadding
    val effectiveIcon = icon?.takeIf { layoutSpec.showLeadingIcon }
    val useFullWidthSummary = layoutSpec.summaryFullWidth && !summary.isNullOrEmpty()

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        if (useFullWidthSummary) {
            MiuixFullWidthSummaryToggleRow(
                title = title,
                summary = summary,
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                rippleOnly = rippleOnly,
                horizontalPadding = effectivePadding,
                role = Role.Switch,
                modifier = modifier
            ) {
                MiuixSwitch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled
                )
            }
            return
        }
        MiuixBasicComponent(
            modifier = modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = RoundedCornerShape(14.dp),
                    enabled = enabled,
                    onActivate = { onCheckedChange(!checked) }
                )
                .semantics { if (!enabled) disabled() },
            title = title,
            titleColor = miuixRowTitleColor(enabled),
            summary = summary,
            summaryColor = miuixRowSummaryColor(enabled),
            startAction = effectiveIcon?.let { ic ->
                { ZToolSettingLeadingIcon(icon = ic, enabled = enabled) }
            },
            endActions = {
                Box(modifier = Modifier.ztoolDisableChildFocus()) {
                    MiuixSwitch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        enabled = enabled
                    )
                }
            },
            // A 14dp inset keeps single-line Miuix switch rows at 56dp.
            insideMargin = PaddingValues(
                horizontal = effectivePadding,
                vertical = if (summary == null) 14.dp else 16.dp
            ),
            onClick = { if (enabled) onCheckedChange(!checked) },
            enabled = enabled || rippleOnly
        )
        return
    }

    if (useFullWidthSummary) {
        MaterialFullWidthSummaryToggleRow(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            rippleOnly = rippleOnly,
            horizontalPadding = effectivePadding,
            modifier = modifier
        ) {
            MaterialToggleSwitch(checked = checked, enabled = enabled)
        }
        return
    }

    MaterialSettingListItem(
        title = title,
        summary = summary,
        modifier = modifier,
        enabled = enabled,
        rippleOnly = rippleOnly,
        checked = checked,
        onClick = { onCheckedChange(!checked) },
        horizontalPadding = effectivePadding,
        leadingContent = effectiveIcon?.let { { ZToolSettingLeadingIcon(it, enabled) } },
        trailingContent = {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides trailingControlMinimumInteractiveSize(effectivePadding)
            ) {
                MaterialToggleSwitch(checked = checked, enabled = enabled)
            }
        }
    )
}

/** Two-target setting row with a clickable detail region on the left and a switch on the right. */
@Composable
fun ZToolSplitSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    actionEnabled: Boolean = enabled,
    icon: ImageVector? = null,
    padding: Dp? = null,
    rippleOnly: Boolean = false
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    val effectivePadding = padding ?: layoutSpec.rowHorizontalPadding
    val effectiveIcon = icon?.takeIf { layoutSpec.showLeadingIcon }
    val effectiveActionEnabled = enabled && actionEnabled
    val isMiuix = LocalZToolThemeSpec.current.style == FrontendStyle.Miuix
    val colorScheme = LocalZToolColorScheme.current

    val switchZoneModifier = when {
        enabled -> Modifier.toggleable(
            value = checked,
            enabled = true,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
        rippleOnly -> Modifier
            .clickable(onClick = {})
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                disabled()
            }
        else -> Modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            disabled()
        }
    }

    if (isMiuix) {
        val titleColors = miuixRowTitleColor(enabled)
        val summaryColors = miuixRowSummaryColor(enabled)
        val resolvedTitleColor = if (enabled) titleColors.color else titleColors.disabledColor
        val resolvedSummaryColor = if (enabled) summaryColors.color else summaryColors.disabledColor
        val verticalPadding = if (summary == null) 14.dp else 16.dp
        val focusShape = RoundedCornerShape(14.dp)

        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 56.dp)
                    .ztoolFocusIndicator(
                        shape = focusShape,
                        enabled = effectiveActionEnabled,
                        onActivate = onClick
                    )
                    .clickable(
                        enabled = effectiveActionEnabled || rippleOnly,
                        role = Role.Button,
                        onClick = { if (effectiveActionEnabled) onClick() }
                    )
                    .semantics { if (!effectiveActionEnabled) disabled() }
                    .padding(
                        start = effectivePadding,
                        end = 12.dp,
                        top = verticalPadding,
                        bottom = verticalPadding
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (effectiveIcon != null) {
                    ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
                    Spacer(modifier = Modifier.width(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                        color = resolvedTitleColor
                    )
                    if (summary != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = summary,
                            style = MiuixTheme.textStyles.body2,
                            color = resolvedSummaryColor
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .defaultMinSize(minWidth = 64.dp, minHeight = 56.dp)
                    .ztoolFocusIndicator(
                        shape = focusShape,
                        enabled = enabled,
                        onActivate = { onCheckedChange(!checked) }
                    )
                    .then(switchZoneModifier)
                    .semantics { contentDescription = title }
                    .padding(start = 12.dp, end = effectivePadding),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.ztoolDisableChildFocus()) {
                    MiuixSwitch(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = enabled
                    )
                }
            }
        }
        return
    }

    val shapes = expressiveListShapes(modifier)
    val colors = materialSegmentedSettingColors()
    val containerColor = if (enabled || rippleOnly) colors.containerColor else colors.disabledContainerColor

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shapes.shape)
            .background(containerColor),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minHeight = 56.dp)
                .ztoolFocusIndicator(
                    shape = RectangleShape,
                    enabled = effectiveActionEnabled,
                    onActivate = onClick
                )
                .clickable(
                    enabled = effectiveActionEnabled || rippleOnly,
                    role = Role.Button,
                    onClick = { if (effectiveActionEnabled) onClick() }
                )
                .semantics { if (!effectiveActionEnabled) disabled() }
                .padding(
                    start = effectivePadding,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (effectiveIcon != null) {
                ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
                Spacer(modifier = Modifier.width(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = materialRowTitleColor(enabled)
                )
                if (summary != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(28.dp)
                .background(colorScheme.outlineVariant)
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .defaultMinSize(minWidth = 64.dp, minHeight = 56.dp)
                .ztoolFocusIndicator(
                    shape = RectangleShape,
                    enabled = enabled,
                    onActivate = { onCheckedChange(!checked) }
                )
                .then(switchZoneModifier)
                .semantics { contentDescription = title }
                .padding(start = 12.dp, end = effectivePadding),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides trailingControlMinimumInteractiveSize(effectivePadding)
            ) {
                Box(modifier = Modifier.ztoolDisableChildFocus()) {
                    MaterialToggleSwitch(checked = checked, enabled = enabled)
                }
            }
        }
    }
}

@Composable
fun ZToolCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    rippleOnly: Boolean = false,
    padding: Dp? = null
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    val effectivePadding = padding ?: layoutSpec.rowHorizontalPadding
    val effectiveIcon = icon?.takeIf { layoutSpec.showLeadingIcon }
    val useFullWidthSummary = layoutSpec.summaryFullWidth && !summary.isNullOrEmpty()

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        if (useFullWidthSummary) {
            MiuixFullWidthSummaryToggleRow(
                title = title,
                summary = summary,
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                rippleOnly = rippleOnly,
                horizontalPadding = effectivePadding,
                role = Role.Checkbox,
                modifier = modifier
            ) {
                MiuixCheckbox(
                    state = if (checked) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    enabled = enabled
                )
            }
            return
        }
        MiuixBasicComponent(
            modifier = modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = RoundedCornerShape(14.dp),
                    enabled = enabled,
                    onActivate = { onCheckedChange(!checked) }
                )
                .semantics { if (!enabled) disabled() },
            title = title,
            titleColor = miuixRowTitleColor(enabled),
            summary = summary,
            summaryColor = miuixRowSummaryColor(enabled),
            startAction = effectiveIcon?.let { ic ->
                { ZToolSettingLeadingIcon(icon = ic, enabled = enabled) }
            },
            endActions = {
                Box(modifier = Modifier.ztoolDisableChildFocus()) {
                    MiuixCheckbox(
                        state = if (checked) ToggleableState.On else ToggleableState.Off,
                        onClick = { onCheckedChange(!checked) },
                        enabled = enabled
                    )
                }
            },
            insideMargin = PaddingValues(
                horizontal = effectivePadding,
                vertical = if (summary == null) 14.dp else 16.dp
            ),
            onClick = { if (enabled) onCheckedChange(!checked) },
            enabled = enabled || rippleOnly
        )
        return
    }

    if (useFullWidthSummary) {
        MaterialFullWidthSummaryToggleRow(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            rippleOnly = rippleOnly,
            horizontalPadding = effectivePadding,
            modifier = modifier
        ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        }
        return
    }

    MaterialSettingListItem(
        title = title,
        summary = summary,
        modifier = modifier,
        enabled = enabled,
        rippleOnly = rippleOnly,
        checked = checked,
        onClick = { onCheckedChange(!checked) },
        horizontalPadding = effectivePadding,
        leadingContent = effectiveIcon?.let { { ZToolSettingLeadingIcon(it, enabled) } },
        trailingContent = {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides trailingControlMinimumInteractiveSize(effectivePadding)
            ) {
                Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            }
        }
    )
}

@Composable
fun ZToolCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        var isFocused by remember { mutableStateOf(false) }
        val textColor = when {
            !enabled -> BiosColors.LightGray
            checked || isFocused -> BiosColors.Yellow
            else -> BiosColors.White
        }
        Text(
            text = if (checked) "[X]" else "[ ]",
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
            modifier = modifier
                .onFocusChanged { isFocused = it.hasFocus }
                .background(if (isFocused && enabled) BiosColors.Red else Color.Transparent)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange
                )
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        MiuixCheckbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = { onCheckedChange(!checked) },
            modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(6.dp), enabled = enabled),
            enabled = enabled
        )
    } else {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(6.dp), enabled = enabled),
            enabled = enabled
        )
    }
}

@Composable
fun ZToolSettingsDivider(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    addDefaultPadding: Boolean = true
) {
    val effectiveModifier = if (addDefaultPadding) {
        val horizontalPadding = LocalZToolLayoutSpec.current.rowHorizontalPadding
        modifier.padding(start = horizontalPadding, end = horizontalPadding)
    } else {
        modifier
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val miuixModifier = if (color == Color.Unspecified) effectiveModifier else effectiveModifier
        top.yukonga.miuix.kmp.basic.HorizontalDivider(
            modifier = miuixModifier,
            color = if (color != Color.Unspecified) color else Color.Unspecified
        )
        return
    }

    HorizontalDivider(
        modifier = effectiveModifier,
        color = if (color == Color.Unspecified) LocalZToolColorScheme.current.outlineVariant else color
    )
}

@Composable
fun <T> ZToolPopupMenuField(
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    externalExpanded: Boolean? = null,
    onExternalExpandedChange: ((Boolean) -> Unit)? = null,
    optionSupportingText: ((T) -> String?)? = null,
    optionIcon: ((T) -> (@Composable () -> Unit)?)? = null,
    stacked: Boolean = false
) {
    ZToolSettingsNavigationEventProvider {
        if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
            ZToolMiuixPopupMenuField(
                value = value,
                options = options,
                optionLabel = optionLabel,
                optionSupportingText = optionSupportingText,
                optionIcon = optionIcon,
                onOptionSelected = onOptionSelected,
                modifier = modifier,
                enabled = enabled,
                icon = icon,
                externalExpanded = externalExpanded,
                onExternalExpandedChange = onExternalExpandedChange,
                stacked = stacked
            )
            return@ZToolSettingsNavigationEventProvider
        }

        ZToolMaterialPopupMenuField(
            value = value,
            options = options,
            optionLabel = optionLabel,
            optionSupportingText = optionSupportingText,
            optionIcon = optionIcon,
            onOptionSelected = onOptionSelected,
            modifier = modifier,
            enabled = enabled,
            icon = icon,
            externalExpanded = externalExpanded,
            onExternalExpandedChange = onExternalExpandedChange,
            stacked = stacked
        )
    }
}

@Composable
fun <T> ZToolPopupMenuSettingRow(
    title: String,
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    fieldMinWidth: Dp = 132.dp,
    fieldMaxWidth: Dp = 180.dp,
    rippleOnly: Boolean = false,
    optionSupportingText: ((T) -> String?)? = null,
    optionIcon: ((T) -> (@Composable () -> Unit)?)? = null,
    padding: Dp? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val layoutSpec = LocalZToolLayoutSpec.current
    val effectivePadding = padding ?: layoutSpec.rowHorizontalPadding
    val effectiveIcon = icon?.takeIf { layoutSpec.showLeadingIcon }
    val canOpen = enabled && options.isNotEmpty()

    if (layoutSpec.popupFieldStacked) {
        if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
            val titleColors = miuixRowTitleColor(enabled)
            val summaryColors = miuixRowSummaryColor(enabled)
            val resolvedTitleColor = if (enabled) titleColors.color else titleColors.disabledColor
            val resolvedSummaryColor = if (enabled) summaryColors.color else summaryColors.disabledColor

            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .ztoolFocusIndicator(shape = RoundedCornerShape(14.dp), enabled = canOpen)
                    .semantics { if (!enabled) disabled() }
                    .clickable(enabled = canOpen || rippleOnly) {
                        if (canOpen) expanded = true
                    }
                    .padding(horizontal = effectivePadding, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (effectiveIcon != null) {
                        ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                            color = resolvedTitleColor
                        )
                        if (summary != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = summary,
                                style = MiuixTheme.textStyles.body2,
                                color = resolvedSummaryColor
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                ZToolPopupMenuField(
                    value = value,
                    options = options,
                    optionLabel = optionLabel,
                    optionSupportingText = optionSupportingText,
                    optionIcon = optionIcon,
                    onOptionSelected = onOptionSelected,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .ztoolDisableChildFocus(),
                    externalExpanded = expanded,
                    onExternalExpandedChange = { expanded = it },
                    stacked = true
                )
            }
            return
        }

        val shapes = expressiveListShapes(modifier)
        val colors = materialSegmentedSettingColors()
        SegmentedListItem(
            onClick = { if (canOpen) expanded = true },
            shapes = shapes,
            modifier = modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(shape = shapes.shape, enabled = canOpen)
                .semantics { if (!enabled) disabled() },
            enabled = canOpen || rippleOnly,
            colors = colors,
            contentPadding = PaddingValues(horizontal = effectivePadding, vertical = 12.dp),
            content = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (effectiveIcon != null) {
                            ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
                            Spacer(modifier = Modifier.width(16.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = materialRowTitleColor(enabled)
                            )
                            if (summary != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LocalZToolColorScheme.current.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ZToolPopupMenuField(
                        value = value,
                        options = options,
                        optionLabel = optionLabel,
                        optionSupportingText = optionSupportingText,
                        optionIcon = optionIcon,
                        onOptionSelected = onOptionSelected,
                        enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .ztoolDisableChildFocus(),
                        externalExpanded = expanded,
                        onExternalExpandedChange = { expanded = it },
                        stacked = true
                    )
                }
            }
        )
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        MiuixBasicComponent(
            modifier = modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = RoundedCornerShape(14.dp),
                    enabled = canOpen,
                    onActivate = { if (canOpen) expanded = true }
                )
                .semantics { if (!enabled) disabled() },
            title = title,
            titleColor = miuixRowTitleColor(enabled),
            summary = summary,
            summaryColor = miuixRowSummaryColor(enabled),
            startAction = effectiveIcon?.let { ic ->
                { ZToolSettingLeadingIcon(icon = ic, enabled = enabled) }
            },
            endActions = {
                ZToolPopupMenuField(
                    value = value,
                    options = options,
                    optionLabel = optionLabel,
                    optionSupportingText = optionSupportingText,
                    optionIcon = optionIcon,
                    onOptionSelected = onOptionSelected,
                    enabled = enabled,
                    modifier = Modifier
                        .widthIn(min = fieldMinWidth, max = fieldMaxWidth)
                        .ztoolDisableChildFocus(),
                    externalExpanded = expanded,
                    onExternalExpandedChange = { expanded = it }
                )
            },
            insideMargin = PaddingValues(
                horizontal = effectivePadding,
                // A 12dp inset keeps single-line Miuix popup rows at 56dp.
                vertical = if (summary == null) 12.dp else 16.dp
            ),
            onClick = {
                if (canOpen) {
                    expanded = true
                }
            },
            enabled = enabled || rippleOnly
        )
        return
    }

    MaterialSettingListItem(
        title = title,
        summary = summary,
        modifier = modifier,
        enabled = canOpen,
        rippleOnly = rippleOnly,
        onClick = { expanded = true },
        horizontalPadding = effectivePadding,
        leadingContent = effectiveIcon?.let { { ZToolSettingLeadingIcon(it, enabled) } },
        trailingContent = {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides trailingControlMinimumInteractiveSize(effectivePadding)
            ) {
                ZToolPopupMenuField(
                    value = value,
                    options = options,
                    optionLabel = optionLabel,
                    optionSupportingText = optionSupportingText,
                    optionIcon = optionIcon,
                    onOptionSelected = onOptionSelected,
                    enabled = enabled,
                    modifier = Modifier
                        .widthIn(min = fieldMinWidth, max = fieldMaxWidth)
                        .ztoolDisableChildFocus(),
                    externalExpanded = expanded,
                    onExternalExpandedChange = { expanded = it }
                )
            }
        }
    )
}

@Composable
fun <T> ZToolPopupDialogField(
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    dialogTitle: String? = null,
    externalShowDialog: Boolean? = null,
    onExternalShowDialogChange: ((Boolean) -> Unit)? = null
) {
    val internalShowDialog = remember { mutableStateOf(false) }
    val showDialog = externalShowDialog ?: internalShowDialog.value
    val setShowDialog: (Boolean) -> Unit = onExternalShowDialogChange ?: { internalShowDialog.value = it }
    fun selectedIndex(): Int = options.indexOfFirst { optionLabel(it) == value }.coerceAtLeast(0)
    var pendingIndex by remember(value, options) {
        mutableIntStateOf(selectedIndex())
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .ztoolFocusIndicator(
                shape = RoundedCornerShape(10.dp),
                enabled = enabled && options.isNotEmpty()
            )
            .clickable(enabled = enabled && options.isNotEmpty()) {
                pendingIndex = selectedIndex()
                setShowDialog(true)
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            ZToolSettingLeadingIcon(icon = icon, enabled = enabled)
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
        }
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) {
                LocalZToolColorScheme.current.primary
            } else {
                LocalZToolColorScheme.current.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        IconButton(
            shapes = if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
                IconButtonDefaults.shapes(pressedShape = IconButtonDefaults.standardShape)
            } else {
                IconButtonDefaults.shapes()
            },
            enabled = enabled && options.isNotEmpty(),
            onClick = {
                pendingIndex = selectedIndex()
                setShowDialog(true)
            },
            modifier = Modifier
                .size(40.dp)
                .ztoolDisableChildFocus()
        ) {
            Icon(
                imageVector = ZToolIcons.ArrowForward,
                contentDescription = null,
                tint = if (enabled && options.isNotEmpty()) {
                    LocalZToolColorScheme.current.onSurfaceVariant
                } else {
                    LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
                }
            )
        }
    }

    if (showDialog) {
        ZToolDialog(
            onDismissRequest = { setShowDialog(false) },
            title = dialogTitle?.let { titleText ->
                { Text(titleText) }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    options.forEachIndexed { index, option ->
                        val selected = index == pendingIndex
                        val style = LocalZToolThemeSpec.current.style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .ztoolFocusIndicator(shape = RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    color = if (selected && style == FrontendStyle.Material3Expressive) {
                                        LocalZToolColorScheme.current.secondaryContainer
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { pendingIndex = index }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.ztoolDisableChildFocus()) {
                                if (style == FrontendStyle.Miuix) {
                                    ZToolCheckbox(
                                        checked = selected,
                                        onCheckedChange = { pendingIndex = index }
                                    )
                                } else {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { pendingIndex = index }
                                    )
                                }
                            }
                            Text(
                                text = optionLabel(option),
                                style = MaterialTheme.typography.bodyLarge,
                                color = LocalZToolColorScheme.current.onSurface,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        options.getOrNull(pendingIndex)?.let(onOptionSelected)
                        setShowDialog(false)
                    }
                ) {
                    Text(androidx.compose.ui.res.stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { setShowDialog(false) }) {
                    Text(androidx.compose.ui.res.stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun <T> ZToolMiuixPopupMenuField(
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    externalExpanded: Boolean? = null,
    onExternalExpandedChange: ((Boolean) -> Unit)? = null,
    optionSupportingText: ((T) -> String?)? = null,
    optionIcon: ((T) -> (@Composable () -> Unit)?)? = null,
    stacked: Boolean = false
) {
    val internalExpanded = remember { mutableStateOf(false) }
    val expanded = externalExpanded ?: internalExpanded.value
    val setExpanded: (Boolean) -> Unit = onExternalExpandedChange ?: { internalExpanded.value = it }
    val maxPopupWidth = (
        (LocalConfiguration.current.screenWidthDp / LocalUiScaleFactor.current).dp - 24.dp
        ).coerceAtLeast(180.dp)
    val fieldShape = RoundedCornerShape(10.dp)
    val isKeyboardMode = isKeyboardInputMode()
    val popupFocusRequester = remember { FocusRequester() }
    var highlightedIndex by remember(expanded, value, options) {
        mutableIntStateOf(options.indexOfFirst { optionLabel(it) == value }.coerceAtLeast(0))
    }

    LaunchedEffect(expanded) {
        if (expanded && options.isNotEmpty()) {
            try { popupFocusRequester.requestFocus() } catch (_: Throwable) {}
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = fieldShape,
                    enabled = enabled && options.isNotEmpty()
                )
                .let { base ->
                    if (stacked) {
                        base
                            .clip(fieldShape)
                            .background(LocalZToolColorScheme.current.surfaceContainerHighest.copy(alpha = 0.55f))
                            .clickable(enabled = enabled && options.isNotEmpty()) {
                                setExpanded(true)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    } else {
                        base
                            .clickable(enabled = enabled && options.isNotEmpty()) {
                                setExpanded(true)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                ZToolSettingLeadingIcon(icon = icon, enabled = enabled)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            }
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (stacked) TextAlign.Start else TextAlign.End,
                style = MiuixTheme.textStyles.body2,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                shapes = if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
                    IconButtonDefaults.shapes(pressedShape = IconButtonDefaults.standardShape)
                } else {
                    IconButtonDefaults.shapes()
                },
                enabled = enabled && options.isNotEmpty(),
                onClick = { setExpanded(true) },
                modifier = Modifier
                    .size(24.dp)
                    .ztoolDisableChildFocus()
            ) {
                Icon(
                    imageVector = ZToolIcons.DropdownIndicator,
                    contentDescription = null,
                    tint = if (enabled && options.isNotEmpty()) {
                        LocalZToolColorScheme.current.onSurfaceVariant
                    } else {
                        LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
                    }
                )
            }
        }

        MiuixWindowListPopup(
            show = expanded,
            popupModifier = Modifier.widthIn(max = maxPopupWidth),
            onDismissRequest = { setExpanded(false) },
            alignment = MiuixPopupPositionProvider.Align.End,
            maxHeight = 360.dp,
            minWidth = 0.dp
        ) {
            ProvideZToolUiScale {
                Box(
                    modifier = Modifier
                        .focusRequester(popupFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                event.key == Key.Escape -> {
                                    setExpanded(false)
                                    true
                                }
                                event.key == Key.DirectionUp -> {
                                    highlightedIndex = cycleMenuHighlightIndex(highlightedIndex, options.size, -1)
                                    true
                                }
                                event.key == Key.DirectionDown -> {
                                    highlightedIndex = cycleMenuHighlightIndex(highlightedIndex, options.size, 1)
                                    true
                                }
                                isKeyboardActivateKey(event.key) -> {
                                    options.getOrNull(highlightedIndex)?.let(onOptionSelected)
                                    setExpanded(false)
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusable()
                ) {
                    MiuixListPopupColumn {
                        options.forEachIndexed { index, option ->
                            val label = optionLabel(option)
                            val previewIcon = optionIcon?.invoke(option)
                            Box(
                                modifier = Modifier.ztoolExplicitFocusRing(
                                    visible = isKeyboardMode && index == highlightedIndex,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            ) {
                                MiuixDropdownImpl(
                                    item = MiuixDropdownItem(
                                        text = label,
                                        icon = previewIcon?.let { iconContent ->
                                            { iconModifier ->
                                                // Miuix IconCellModifier enforces sizeIn(minHeight = 26.dp); center shorter icons cleanly.
                                                Box(
                                                    modifier = iconModifier,
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    iconContent()
                                                }
                                            }
                                        },
                                        summary = optionSupportingText?.invoke(option)?.takeIf { it.isNotBlank() }
                                    ),
                                    optionSize = options.size,
                                    isSelected = label == value,
                                    index = index,
                                    onSelectedIndexChange = {
                                        onOptionSelected(option)
                                        setExpanded(false)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ZToolMaterialPopupMenuField(
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    externalExpanded: Boolean? = null,
    onExternalExpandedChange: ((Boolean) -> Unit)? = null,
    optionSupportingText: ((T) -> String?)? = null,
    optionIcon: ((T) -> (@Composable () -> Unit)?)? = null,
    stacked: Boolean = false
) {
    val internalExpanded = remember { mutableStateOf(false) }
    val expanded = externalExpanded ?: internalExpanded.value
    val setExpanded: (Boolean) -> Unit = onExternalExpandedChange ?: { internalExpanded.value = it }
    val maxPopupWidth = (
        (LocalConfiguration.current.screenWidthDp / LocalUiScaleFactor.current).dp - 24.dp
        ).coerceAtLeast(180.dp)
    val fieldShape = RoundedCornerShape(10.dp)
    val initialSelectedIndex = remember(value, options) {
        options.indexOfFirst { optionLabel(it) == value }.coerceAtLeast(0)
    }
    val itemFocusRequesters = remember(options.size) {
        List(options.size) { FocusRequester() }
    }
    var focusedIndex by remember(expanded, options.size) { mutableIntStateOf(-1) }

    LaunchedEffect(expanded, options.size) {
        if (expanded && options.isNotEmpty()) {
            try { itemFocusRequesters[initialSelectedIndex].requestFocus() } catch (_: Throwable) {}
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .ztoolFocusIndicator(
                    shape = fieldShape,
                    enabled = enabled && options.isNotEmpty()
                )
                .let { base ->
                    if (stacked) {
                        base
                            .clip(fieldShape)
                            .background(LocalZToolColorScheme.current.surfaceContainerHighest.copy(alpha = 0.55f))
                            .clickable(enabled = enabled && options.isNotEmpty()) {
                                setExpanded(true)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    } else {
                        base
                            .clickable(enabled = enabled && options.isNotEmpty()) {
                                setExpanded(true)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                ZToolSettingLeadingIcon(icon = icon, enabled = enabled)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            }
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (stacked) TextAlign.Start else TextAlign.End,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) {
                    LocalZToolColorScheme.current.primary
                } else {
                    LocalZToolColorScheme.current.onSurfaceVariant
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                shapes = if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
                    IconButtonDefaults.shapes(pressedShape = IconButtonDefaults.standardShape)
                } else {
                    IconButtonDefaults.shapes()
                },
                enabled = enabled && options.isNotEmpty(),
                onClick = { setExpanded(true) },
                modifier = Modifier
                    .size(24.dp)
                    .ztoolDisableChildFocus()
            ) {
                Icon(
                    imageVector = ZToolIcons.DropdownIndicator,
                    contentDescription = null,
                    tint = if (enabled && options.isNotEmpty()) {
                        LocalZToolColorScheme.current.onSurfaceVariant
                    } else {
                        LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
                    }
                )
            }
        }

        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = { setExpanded(false) }
        ) {
            ProvideZToolUiScale {
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(index = 0, count = 1),
                    containerColor = LocalZToolColorScheme.current.surfaceContainerHigh,
                    modifier = Modifier
                        .widthIn(max = maxPopupWidth)
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.Escape -> {
                                    setExpanded(false)
                                    true
                                }
                                Key.DirectionUp -> {
                                    if (options.isNotEmpty()) {
                                        val base = if (focusedIndex >= 0) focusedIndex else initialSelectedIndex
                                        val next = cycleMenuHighlightIndex(base, options.size, -1)
                                        try { itemFocusRequesters[next].requestFocus() } catch (_: Throwable) {}
                                        true
                                    } else {
                                        false
                                    }
                                }
                                Key.DirectionDown -> {
                                    if (options.isNotEmpty()) {
                                        val base = if (focusedIndex >= 0) focusedIndex else initialSelectedIndex
                                        val next = cycleMenuHighlightIndex(base, options.size, 1)
                                        try { itemFocusRequesters[next].requestFocus() } catch (_: Throwable) {}
                                        true
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                        }
                ) {
                    val colorScheme = LocalZToolColorScheme.current
                    val itemColors = MenuDefaults.selectableItemColors(
                        selectedContainerColor = colorScheme.primaryContainer,
                        selectedTextColor = colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = colorScheme.onPrimaryContainer,
                        selectedTrailingContentColor = colorScheme.onPrimaryContainer
                    )
                    options.forEachIndexed { index, option ->
                        val label = optionLabel(option)
                        val supportingText = optionSupportingText?.invoke(option)?.takeIf { it.isNotBlank() }
                        val previewIcon = optionIcon?.invoke(option)
                        val itemShapes = MenuDefaults.itemShape(index = index, count = options.size)
                        SelectableDropdownMenuItem(
                            selected = label == value,
                            shapes = itemShapes,
                            colors = itemColors,
                            text = { Text(label) },
                            supportingText = supportingText?.let { { Text(it) } },
                            trailingContent = previewIcon,
                            onClick = {
                                onOptionSelected(option)
                                setExpanded(false)
                            },
                            modifier = Modifier
                                .focusRequester(itemFocusRequesters[index])
                                .onFocusChanged { state ->
                                    if (state.hasFocus) {
                                        focusedIndex = index
                                    } else if (focusedIndex == index) {
                                        focusedIndex = -1
                                    }
                                }
                                .ztoolFocusIndicator(shape = itemShapes.shape),
                            selectedLeadingIcon = {
                                Icon(ZToolIcons.Check, contentDescription = null)
                            }
                        )
                    }
                }
            }
        }
    }
}

internal val LocalExpressiveListShapes = staticCompositionLocalOf<ListItemShapes?> { null }

internal data class ExpressiveListPosition(
    val index: Int,
    val count: Int,
    val shape: androidx.compose.ui.graphics.Shape?
) : Modifier.Element

@Composable
private fun materialSegmentedSettingColors(): ListItemColors {
    val baseColors = ListItemDefaults.segmentedColors(
        containerColor = LocalZToolColorScheme.current.surfaceContainerHigh
    )
    val tint = LocalSettingHighlightTint.current
    return baseColors.copy(
        containerColor = tint.compositeOver(baseColors.containerColor),
        selectedContainerColor = tint.compositeOver(baseColors.selectedContainerColor),
        disabledContainerColor = tint.compositeOver(baseColors.disabledContainerColor)
    )
}

@Composable
private fun MaterialSettingListItem(
    title: String,
    summary: String?,
    modifier: Modifier,
    enabled: Boolean,
    rippleOnly: Boolean,
    onClick: (() -> Unit)?,
    checked: Boolean? = null,
    horizontalPadding: Dp = 24.dp,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val shapes = expressiveListShapes(modifier)
    val colors = materialSegmentedSettingColors()
    val rowModifier = modifier
        .fillMaxWidth()
        .ztoolFocusIndicator(
            shape = shapes.shape,
            enabled = enabled && (checked != null || onClick != null)
        )
        .semantics { if (!enabled) disabled() }
    val content: @Composable () -> Unit = {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = materialRowTitleColor(enabled)
        )
    }
    val supportingContent: @Composable (() -> Unit)? = summary?.let {
        { Text(it, style = MaterialTheme.typography.bodyMedium, color = LocalZToolColorScheme.current.onSurfaceVariant) }
    }
    val padding = PaddingValues(horizontal = horizontalPadding, vertical = 8.dp)
    if (checked != null) {
        val settingShapes = shapes.copy(selectedShape = shapes.shape)
        SegmentedListItem(
            checked = checked,
            onCheckedChange = { if (enabled) onClick?.invoke() },
            shapes = settingShapes,
            modifier = rowModifier,
            enabled = enabled || rippleOnly,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = colors,
            contentPadding = padding,
            content = content
        )
    } else if (onClick != null) {
        SegmentedListItem(
            onClick = { if (enabled) onClick() },
            shapes = shapes,
            modifier = rowModifier,
            enabled = enabled || rippleOnly,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = colors,
            contentPadding = padding,
            content = content
        )
    } else {
        SegmentedListItem(
            shapes = shapes,
            modifier = rowModifier,
            enabled = enabled,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = colors,
            contentPadding = padding,
            content = content
        )
    }
}

@Composable
internal fun expressiveListShapes(modifier: Modifier): ListItemShapes {
    val position = modifier.foldIn<ExpressiveListPosition?>(null) { result, element ->
        if (element is ExpressiveListPosition) element else result
    }
    return position?.let {
        if (it.shape != null) ListItemDefaults.shapes(shape = it.shape)
        else ListItemDefaults.segmentedShapes(index = it.index, count = it.count)
    } ?: LocalExpressiveListShapes.current ?: ListItemDefaults.segmentedShapes(index = 0, count = 1)
}

@Composable
internal fun ZToolSegmentedSettingContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        Column(modifier = modifier.fillMaxWidth(), content = { content() })
    } else {
        val baseColor = LocalZToolColorScheme.current.surfaceContainerHigh
        SegmentedListItem(
            shapes = expressiveListShapes(modifier),
            modifier = modifier.fillMaxWidth(),
            colors = ListItemDefaults.segmentedColors(
                containerColor = LocalSettingHighlightTint.current.compositeOver(baseColor)
            ),
            contentPadding = PaddingValues(0.dp),
            // The Material content slot measures one root; custom rows may emit several.
            content = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    content()
                }
            }
        )
    }
}
