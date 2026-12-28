package com.qimian233.ztool.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ZToolButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val dialogModifier = LocalDialogButtonModifier.current
    val effectiveModifier = dialogModifier.then(modifier)

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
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
        Row(
            modifier = effectiveModifier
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
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    content()
                }
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val colors = if (isPrimary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors()
        MiuixButton(
            onClick = onClick,
            modifier = effectiveModifier.ztoolFocusIndicator(
                shape = RoundedCornerShape(16.dp),
                enabled = enabled,
                onActivate = onClick
            ),
            enabled = enabled,
            colors = colors
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (enabled) colors.contentColor else colors.disabledContentColor
            ) {
                ProvideTextStyle(MiuixTheme.textStyles.button) {
                    content()
                }
            }
        }
        return
    }

    val materialFocusModifier = effectiveModifier.ztoolFocusIndicator(
        shape = CircleShape,
        enabled = enabled
    )
    if (isPrimary) {
        Button(
            shapes = ButtonDefaults.shapes(),
            onClick = onClick,
            modifier = materialFocusModifier,
            enabled = enabled,
            content = content
        )
    } else {
        FilledTonalButton(
            shapes = ButtonDefaults.shapes(),
            onClick = onClick,
            modifier = materialFocusModifier,
            enabled = enabled,
            content = content
        )
    }
}

@Composable
fun ZToolTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true
) {
    val dialogModifier = LocalDialogButtonModifier.current
    val effectiveModifier = dialogModifier.then(modifier)

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val bracketed = if (text.trim().startsWith("[")) text else "[ $text ]"
        BiosSquareActionButton(
            text = bracketed,
            onClick = onClick,
            modifier = effectiveModifier,
            enabled = enabled,
            isPrimary = isPrimary
        )
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val colors = if (isPrimary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors()
        MiuixButton(
            onClick = onClick,
            modifier = effectiveModifier.ztoolFocusIndicator(
                shape = RoundedCornerShape(16.dp),
                enabled = enabled,
                onActivate = onClick
            ),
            enabled = enabled,
            colors = colors
        ) {
            Text(
                text = text,
                style = MiuixTheme.textStyles.button,
                color = if (enabled) colors.contentColor else colors.disabledContentColor
            )
        }
        return
    }

    TextButton(
        shapes = ButtonDefaults.shapes(),
        onClick = onClick,
        modifier = effectiveModifier.ztoolFocusIndicator(shape = CircleShape, enabled = enabled),
        enabled = enabled,
    ) {
        Text(text = text)
    }
}

@Composable
fun ZToolExtendedFloatingActionButton(
    text: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var isFocused by remember { mutableStateOf(false) }
        val fill = if (isPressed || isFocused || isPrimary) BiosColors.Red else BiosColors.Blue
        BiosDoubleBorderBox(
            modifier = modifier
                .onFocusChanged { isFocused = it.hasFocus }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            containerColor = fill,
            borderColor = if (isFocused) BiosColors.White else BiosColors.Yellow,
            dropShadow = true,
            fillMaxWidth = false,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides BiosColors.Yellow) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "[ ", color = BiosColors.Yellow)
                        text()
                        Text(text = " ]", color = BiosColors.Yellow)
                    }
                }
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val colors = if (isPrimary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors()
        MiuixButton(
            onClick = onClick,
            modifier = modifier.ztoolFocusIndicator(
                shape = RoundedCornerShape(20.dp),
                onActivate = onClick
            ),
            colors = colors,
            minHeight = 64.dp
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides colors.contentColor
            ) {
                ProvideTextStyle(MiuixTheme.textStyles.button) {
                    icon()
                    Spacer(modifier = Modifier.width(8.dp))
                    text()
                }
            }
        }
        return
    }

    SmallExtendedFloatingActionButton(
        text = text,
        icon = icon,
        onClick = onClick,
        modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(16.dp))
    )
}

@Composable
fun ZToolFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    content: @Composable () -> Unit
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var isFocused by remember { mutableStateOf(false) }
        val fill = if (isPressed || isFocused || isPrimary) BiosColors.Red else BiosColors.Blue
        BiosDoubleBorderBox(
            modifier = modifier
                .onFocusChanged { isFocused = it.hasFocus }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            containerColor = fill,
            borderColor = if (isFocused) BiosColors.White else BiosColors.Yellow,
            dropShadow = true,
            fillMaxWidth = false,
            contentPadding = PaddingValues(10.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides BiosColors.Yellow) {
                content()
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val colors = if (isPrimary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors()
        MiuixButton(
            onClick = onClick,
            modifier = modifier.ztoolFocusIndicator(
                shape = RoundedCornerShape(20.dp),
                onActivate = onClick
            ),
            colors = colors,
            minWidth = 64.dp,
            minHeight = 64.dp
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides colors.contentColor
            ) {
                content()
            }
        }
        return
    }

    MediumFloatingActionButton(
        onClick = onClick,
        modifier = modifier.ztoolFocusIndicator(shape = RoundedCornerShape(20.dp)),
        content = content
    )
}

@Composable
fun ZToolIconToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colorScheme = LocalZToolColorScheme.current
    val style = LocalZToolThemeSpec.current.style
    if (style == FrontendStyle.Bios) {
        var isFocused by remember { mutableStateOf(false) }
        val containerColor = when {
            !enabled -> BiosColors.DarkGray
            checked || isFocused -> BiosColors.Red
            else -> BiosColors.Blue
        }
        val contentColor = when {
            !enabled -> BiosColors.LightGray
            checked || isFocused -> BiosColors.Yellow
            else -> BiosColors.White
        }
        val borderColor = when {
            !enabled -> BiosColors.DarkGray
            checked || isFocused -> BiosColors.Yellow
            else -> BiosColors.LightGray
        }
        Box(
            modifier = modifier
                .size(48.dp)
                .onFocusChanged { isFocused = it.hasFocus }
                .background(containerColor)
                .border(1.dp, borderColor)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
        return
    }
    val shape = RoundedCornerShape(12.dp)

    val targetContainerColor = when {
        checked -> colorScheme.primary
        style == FrontendStyle.Miuix -> colorScheme.surfaceContainerHighest
        else -> colorScheme.surfaceContainerLowest
    }
    val targetContentColor = when {
        checked -> colorScheme.onPrimary
        style == FrontendStyle.Miuix -> colorScheme.onSurface
        else -> colorScheme.onSurfaceVariant
    }
    val containerColor by animateColorAsState(
        targetValue = when {
            enabled -> targetContainerColor
            checked -> colorScheme.onSurface.copy(alpha = 0.12f)
            else -> targetContainerColor.copy(alpha = 0.38f)
        },
        label = "iconToggleContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) targetContentColor else colorScheme.onSurface.copy(alpha = 0.38f),
        label = "iconToggleContent"
    )
    val effectiveContainerColor = LocalSettingHighlightTint.current.compositeOver(containerColor)

    Box(
        modifier = modifier
            .size(48.dp)
            .ztoolFocusIndicator(shape = shape, enabled = enabled)
            .clip(shape)
            .background(effectiveContainerColor)
            .then(
                if (!checked) {
                    Modifier.border(
                        width = 1.dp,
                        color = colorScheme.outlineVariant.copy(alpha = if (enabled) 1f else 0.38f),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
    }
}
