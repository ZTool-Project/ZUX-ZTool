package com.qimian233.ztool.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.ProvideZToolUiScale
import top.yukonga.miuix.kmp.basic.DropdownImpl as MiuixDropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem as MiuixDropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn as MiuixListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider as MiuixPopupPositionProvider
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup as MiuixWindowListPopup

/** Action entry displayed inside [ZToolFabPopupMenu]. */
data class ZToolFabPopupMenuItem(
    val label: String,
    val icon: ImageVector? = null,
    val supportingText: String? = null,
    val onClick: () -> Unit,
)

/**
 * Floating action button with an expandable action menu.
 * Uses Material 3 Expressive FloatingActionButtonMenu on Material style
 * and Miuix WindowListPopup + ListPopupColumn on Miuix style.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolFabPopupMenu(
    icon: ImageVector,
    items: List<ZToolFabPopupMenuItem>,
    modifier: Modifier = Modifier,
    expandedIcon: ImageVector = ZToolIcons.Close,
    contentDescription: String? = null,
    isPrimary: Boolean = true,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    var internalExpanded by rememberSaveable { mutableStateOf(false) }
    val isExpanded = expanded ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = onExpandedChange ?: { internalExpanded = it }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val triggerLabel = contentDescription ?: stringResource(R.string.common_bios_menu_title)
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var isFocused by remember { mutableStateOf(false) }
        Box(modifier = modifier) {
            BiosDoubleBorderBox(
                modifier = Modifier
                    .onFocusChanged { isFocused = it.hasFocus }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { setExpanded(!isExpanded) }
                    ),
                containerColor = if (isPressed || isFocused || isPrimary) BiosColors.Red else BiosColors.Blue,
                borderColor = if (isFocused) BiosColors.White else BiosColors.Yellow,
                dropShadow = true,
                fillMaxWidth = false,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "[ $triggerLabel ]",
                    style = MaterialTheme.typography.labelLarge,
                    color = BiosColors.Yellow
                )
            }
            if (isExpanded) {
                BiosOptionDialog(
                    title = triggerLabel,
                    options = items,
                    selectedPredicate = { false },
                    optionLabel = { it.label },
                    optionSupportingText = { it.supportingText },
                    onOptionSelected = { selected ->
                        setExpanded(false)
                        selected.onClick()
                    },
                    onDismissRequest = { setExpanded(false) }
                )
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        Box(modifier = modifier) {
            ZToolFloatingActionButton(
                onClick = { setExpanded(!isExpanded) },
                isPrimary = isPrimary,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                )
            }

            MiuixWindowListPopup(
                show = isExpanded,
                onDismissRequest = { setExpanded(false) },
                alignment = MiuixPopupPositionProvider.Align.TopEnd,
                maxHeight = 360.dp,
                minWidth = 0.dp,
            ) {
                ProvideZToolUiScale {
                    MiuixListPopupColumn {
                        items.forEachIndexed { index, item ->
                            MiuixDropdownImpl(
                                item = MiuixDropdownItem(
                                    text = item.label,
                                    icon = item.icon?.let { iconVector ->
                                        { iconModifier ->
                                            Box(
                                                modifier = iconModifier,
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = iconVector,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                    tint = MiuixTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    },
                                    summary = item.supportingText?.takeIf { it.isNotBlank() },
                                ),
                                optionSize = items.size,
                                isSelected = false,
                                index = index,
                                onSelectedIndexChange = {
                                    setExpanded(false)
                                    item.onClick()
                                },
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val colorScheme = LocalZToolColorScheme.current
    BackHandler(enabled = isExpanded) {
        setExpanded(false)
    }

    FloatingActionButtonMenu(
        expanded = isExpanded,
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        button = {
            ToggleFloatingActionButton(
                checked = isExpanded,
                onCheckedChange = setExpanded,
                containerSize = ToggleFloatingActionButtonDefaults.containerSizeMedium(),
                containerColor = if (isPrimary) {
                    ToggleFloatingActionButtonDefaults.containerColor()
                } else {
                    ToggleFloatingActionButtonDefaults.containerColor(
                        initialColor = colorScheme.secondaryContainer,
                        finalColor = colorScheme.secondary,
                    )
                },
            ) {
                val currentIcon by remember(icon, expandedIcon) {
                    derivedStateOf { if (checkedProgress > 0.5f) expandedIcon else icon }
                }
                Icon(
                    imageVector = currentIcon,
                    contentDescription = contentDescription,
                    modifier = Modifier.animateIcon(
                        checkedProgress = { checkedProgress },
                        color = if (isPrimary) {
                            ToggleFloatingActionButtonDefaults.iconColor()
                        } else {
                            ToggleFloatingActionButtonDefaults.iconColor(
                                initialColor = colorScheme.onSecondaryContainer,
                                finalColor = colorScheme.onSecondary,
                            )
                        },
                        size = ToggleFloatingActionButtonDefaults.iconSizeMedium(),
                    ),
                )
            }
        },
    ) {
        items.forEach { item ->
            FloatingActionButtonMenuItem(
                onClick = {
                    setExpanded(false)
                    item.onClick()
                },
                text = { Text(text = item.label) },
                icon = {
                    item.icon?.let { iconVector ->
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                        )
                    }
                },
            )
        }
    }
}
