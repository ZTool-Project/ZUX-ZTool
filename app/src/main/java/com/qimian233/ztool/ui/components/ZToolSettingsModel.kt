package com.qimian233.ztool.ui.components

import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private const val DEFAULT_ARGB_COLOR_TEXT = "00000000"

data class SettingSection(
    val title: String? = null,
    val items: List<SettingItem>
)

sealed interface SettingItem {
    val key: String
    val enabled: Boolean

    /** Minimum SDK API level, inclusive; null = unbounded. */
    val minSdkVersion: Int? get() = null

    /** Maximum SDK API level, inclusive; null = unbounded. */
    val maxSdkVersion: Int? get() = null

    /** Replaces `summary` when the current SDK level is outside the bounds. */
    val unsupportedHint: String? get() = null

    data class Switch(
        val title: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    /** Two-target row pairing a clickable detail area on the left with a switch on the right. */
    data class SplitSwitch(
        val title: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit,
        val onClick: () -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val actionEnabled: Boolean = true,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class Checkbox(
        val title: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class Entry(
        val title: String,
        val onClick: () -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val leadingContent: (@Composable RowScope.() -> Unit)? = null,
        val trailingContent: (@Composable RowScope.() -> Unit)? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class Dropdown<T>(
        val label: String,
        val value: String,
        val options: List<T>,
        val optionLabel: (T) -> String,
        val onOptionSelected: (T) -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String,
        val optionSupportingText: ((T) -> String?)? = null,
        val optionIcon: ((T) -> (@Composable () -> Unit)?)? = null
    ) : SettingItem

    data class Slider(
        val title: String,
        val value: Float,
        val onValueChange: (Float) -> Unit,
        val summary: String? = null,
        val valueText: String? = null,
        val valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
        val steps: Int = 0,
        val onValueChangeFinished: (() -> Unit)? = null,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class TextInput(
        val label: String,
        val value: String,
        val onValueChange: (String) -> Unit,
        val title: String? = null,
        val summary: String? = null,
        val placeholder: String? = null,
        val singleLine: Boolean = true,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class ColorPreview(
        val title: String,
        val color: Color,
        val onClick: () -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class Action(
        val title: String,
        val onClick: () -> Unit,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val leadingContent: (@Composable RowScope.() -> Unit)? = null,
        val trailingContent: (@Composable RowScope.() -> Unit)? = null,
        override val enabled: Boolean = true,
        override val minSdkVersion: Int? = null,
        override val maxSdkVersion: Int? = null,
        override val unsupportedHint: String? = null,
        override val key: String
    ) : SettingItem

    data class Custom(
        val content: @Composable () -> Unit,
        override val enabled: Boolean = true,
        override val key: String
    ) : SettingItem
}

@Composable
fun ZToolSettingsList(
    sections: List<SettingSection>,
    modifier: Modifier = Modifier,
    sectionSpacing: Dp = 16.dp,
    bottomPadding: Dp = 0.dp,
    highlightRegistry: HighlightAnchorRegistry? = null,

    gutter: Dp? = null
) {
    val isBios = LocalZToolThemeSpec.current.style == FrontendStyle.Bios
    val parentBiosHelp = LocalBiosHelpState.current
    val localBiosHelp = if (isBios && parentBiosHelp == null) {
        remember { BiosHelpState(hostedByScaffold = false) }
    } else {
        null
    }
    val effectiveBiosHelp = parentBiosHelp ?: localBiosHelp

    androidx.compose.runtime.CompositionLocalProvider(
        LocalHighlightRegistry provides highlightRegistry,
        LocalBiosHelpState provides effectiveBiosHelp
    ) {
        ZToolSettingsNavigationEventProvider {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isBios) 12.dp else sectionSpacing)
            ) {
                HighlightContainerMarker(registry = highlightRegistry)
                sections.forEach { section ->
                    ZToolSettingsSection(section = section, gutter = gutter)
                }
                if (localBiosHelp != null) {
                    BiosHelpBar(state = localBiosHelp, modifier = Modifier.fillMaxWidth())
                }
                if (bottomPadding > 0.dp) {
                    Spacer(modifier = Modifier.height(bottomPadding))
                }
            }
        }
    }
}

@Composable
fun ZToolSettingsNavigationEventProvider(content: @Composable () -> Unit) {
    val providedNavigationEventDispatcherOwner = LocalNavigationEventDispatcherOwner.current
    if (LocalZToolThemeSpec.current.style != FrontendStyle.Miuix ||
        providedNavigationEventDispatcherOwner != null
    ) {
        content()
        return
    }

    val navigationEventDispatcherOwner = rememberNavigationEventDispatcherOwner(parent = null)
    CompositionLocalProvider(
        LocalNavigationEventDispatcherOwner provides navigationEventDispatcherOwner,
        content = content
    )
}

internal fun resolveSettingsSectionHorizontalGutter(gutter: Dp?): Dp = gutter ?: 0.dp

@Composable
fun ZToolSettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    titlePadding: PaddingValues? = null
) {
    val rowPadding = LocalZToolLayoutSpec.current.rowHorizontalPadding
    when (LocalZToolThemeSpec.current.style) {
        FrontendStyle.Bios -> {
            Text(
                text = "╡ $title ╞",
                style = MaterialTheme.typography.titleSmall,
                color = BiosColors.Yellow,
                modifier = modifier.padding(titlePadding ?: PaddingValues(horizontal = rowPadding, vertical = 6.dp))
            )
        }
        FrontendStyle.Material3Expressive -> {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = LocalZToolColorScheme.current.onSurface,
                modifier = modifier.padding(titlePadding ?: PaddingValues(horizontal = rowPadding, vertical = 8.dp))
            )
        }
        FrontendStyle.Miuix -> {
            val miuixPadding = titlePadding ?: PaddingValues(start = rowPadding, bottom = 8.dp)
            Text(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = modifier.padding(miuixPadding)
            )
        }
    }
}

@Composable
fun ZToolSettingsSection(
    section: SettingSection,
    modifier: Modifier = Modifier,
    titlePadding: PaddingValues? = null,
    gutter: Dp? = null
) {
    val horizontalGutter = resolveSettingsSectionHorizontalGutter(gutter)
    val sectionModifier = if (horizontalGutter > 0.dp) {
        modifier.padding(horizontal = horizontalGutter)
    } else {
        modifier
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        BiosDoubleBorderBox(
            modifier = sectionModifier.fillMaxWidth(),
            title = section.title,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                section.items.forEach { item ->
                    HighlightableSettingRow(
                        highlightKey = item.key,
                        shape = RectangleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZToolSettingItem(
                            item = item,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Material3Expressive) {
        MaterialExpressiveSettingsSection(
            section = section,
            modifier = sectionModifier,
            titlePadding = titlePadding
        )
        return
    }

    Column(modifier = sectionModifier.fillMaxWidth()) {
        if (section.title != null) {
            ZToolSettingsSectionHeader(title = section.title, titlePadding = titlePadding)
        }
        ZToolCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(vertical = 4.dp)
            ) {
                section.items.forEachIndexed { index, item ->
                    if (index > 0) {
                        ZToolSettingsDivider()
                    }
                    HighlightableSettingRow(
                        highlightKey = item.key,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZToolSettingItem(
                            item = item,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialExpressiveSettingsSection(
    section: SettingSection,
    modifier: Modifier = Modifier,
    titlePadding: PaddingValues?
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        if (section.title != null) {
            ZToolSettingsSectionHeader(
                title = section.title,
                titlePadding = titlePadding
            )
        }

        ExpressiveSectionItems(items = section.items, itemSpacing = 4.dp)
    }
}

@Composable
fun ColumnScope.ExpressiveSectionItems(
    count: Int,
    shapeForIndex: ((index: Int, count: Int) -> Shape)? = null,
    content: @Composable ColumnScope.((Int) -> Modifier) -> Unit
) {
    val isMiuix = LocalZToolThemeSpec.current.style == FrontendStyle.Miuix
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isMiuix) 0.dp else 4.dp)
    ) {
        content { index ->
            if (isMiuix) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.fillMaxWidth().then(
                    ExpressiveListPosition(index, count, shapeForIndex?.invoke(index, count))
                )
            }
        }
    }
}

@Composable
fun ExpressiveSectionItems(
    items: List<SettingItem>,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 4.dp,
    shapeForIndex: ((index: Int, count: Int) -> Shape)? = null
) {
    val isMiuix = LocalZToolThemeSpec.current.style == FrontendStyle.Miuix
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isMiuix) 0.dp else itemSpacing)
    ) {
        items.forEachIndexed { index, item ->
            val shapes = if (isMiuix) null else ListItemDefaults.segmentedShapes(
                index = index,
                count = items.size,
                defaultShapes = ListItemDefaults.shapes(shape = shapeForIndex?.invoke(index, items.size))
            )
            HighlightableSettingRow(
                highlightKey = item.key,
                shape = shapes?.shape,
                modifier = Modifier.fillMaxWidth()
            ) {
                CompositionLocalProvider(LocalExpressiveListShapes provides shapes) {
                    ZToolSettingItem(item = item, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
fun ZToolSettingItem(
    item: SettingItem,
    modifier: Modifier = Modifier
) {
    val supported = isAndroidVersionSupported(
        sdkInt = Build.VERSION.SDK_INT,
        minSdkVersion = item.minSdkVersion,
        maxSdkVersion = item.maxSdkVersion
    )
    val effectiveEnabled = item.enabled && supported
    val unsupportedSummary = if (supported) {
        null
    } else {
        item.unsupportedHint?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.common_android_version_unsupported_hint)
    }

    val showLeadingIcon = LocalZToolLayoutSpec.current.showLeadingIcon

    if (item is SettingItem.Switch) {
        LaunchedEffect(item.key, supported, item.checked) {
            if (!supported && item.checked) item.onCheckedChange(false)
        }
    } else if (item is SettingItem.SplitSwitch) {
        LaunchedEffect(item.key, supported, item.checked) {
            if (!supported && item.checked) item.onCheckedChange(false)
        }
    } else if (item is SettingItem.Checkbox) {
        LaunchedEffect(item.key, supported, item.checked) {
            if (!supported && item.checked) item.onCheckedChange(false)
        }
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        BiosSettingItem(
            item = item,
            supported = supported,
            effectiveEnabled = effectiveEnabled,
            unsupportedSummary = unsupportedSummary,
            modifier = modifier
        )
        return
    }

    when (item) {
        is SettingItem.Switch -> {
            ZToolSwitchRow(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                checked = if (supported) item.checked else false,
                onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
                enabled = effectiveEnabled,
                rippleOnly = !supported,
                icon = item.icon,
                modifier = modifier
            )
        }

        is SettingItem.SplitSwitch -> {
            ZToolSplitSwitchRow(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                checked = if (supported) item.checked else false,
                onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
                onClick = if (supported) item.onClick else { {} },
                enabled = effectiveEnabled,
                actionEnabled = effectiveEnabled && item.actionEnabled,
                rippleOnly = !supported,
                icon = item.icon,
                modifier = modifier
            )
        }

        is SettingItem.Checkbox -> {
            ZToolCheckboxRow(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                checked = if (supported) item.checked else false,
                onCheckedChange = if (supported) item.onCheckedChange else { _ -> },
                enabled = effectiveEnabled,
                rippleOnly = !supported,
                icon = item.icon,
                modifier = modifier
            )
        }

        is SettingItem.Entry -> {
            ZListItem(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                enabled = effectiveEnabled,
                onClick = item.onClick,
                leadingContent = item.leadingContent ?: item.icon?.takeIf { showLeadingIcon }?.let { icon ->
                    { ZToolSettingLeadingIcon(icon = icon, enabled = effectiveEnabled) }
                },
                trailingContent = item.trailingContent,
                rippleOnly = !supported,
                modifier = modifier
            )
        }

        is SettingItem.Dropdown<*> -> {
            ZToolPopupMenuSettingItem(
                item = item,
                modifier = modifier,
                supported = supported,
                enabled = effectiveEnabled,
                summary = unsupportedSummary ?: item.summary
            )
        }

        is SettingItem.Slider -> {
            ZToolSliderRow(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                value = item.value,
                valueText = item.valueText,
                valueRange = item.valueRange,
                steps = item.steps,
                onValueChange = item.onValueChange,
                onValueChangeFinished = item.onValueChangeFinished,
                enabled = effectiveEnabled,
                icon = item.icon,
                modifier = modifier
            )
        }

        is SettingItem.TextInput -> {
            ZToolTextInputRow(
                label = item.label,
                value = item.value,
                onValueChange = item.onValueChange,
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                placeholder = item.placeholder,
                singleLine = item.singleLine,
                enabled = effectiveEnabled,
                icon = item.icon,
                modifier = modifier
            )
        }

        is SettingItem.ColorPreview -> {
            ZListItem(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                enabled = effectiveEnabled,
                onClick = item.onClick,
                leadingContent = item.icon?.takeIf { showLeadingIcon }?.let { icon ->
                    { ZToolSettingLeadingIcon(icon = icon, enabled = effectiveEnabled) }
                },
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(item.color, CircleShape)
                    )
                },
                rippleOnly = !supported,
                modifier = modifier
            )
        }

        is SettingItem.Action -> {
            ZListItem(
                title = item.title,
                summary = unsupportedSummary ?: item.summary,
                enabled = effectiveEnabled,
                onClick = item.onClick,
                leadingContent = item.leadingContent ?: item.icon?.takeIf { showLeadingIcon }?.let { icon ->
                    { ZToolSettingLeadingIcon(icon = icon, enabled = effectiveEnabled) }
                },
                trailingContent = item.trailingContent,
                rippleOnly = !supported,
                modifier = modifier
            )
        }

        is SettingItem.Custom -> {
            ZToolSegmentedSettingContainer(modifier = modifier.fillMaxWidth()) {
                item.content()
            }
        }
    }
}

@Composable
private fun <T> ZToolPopupMenuSettingItem(
    item: SettingItem.Dropdown<T>,
    modifier: Modifier = Modifier,
    supported: Boolean = true,
    enabled: Boolean = item.enabled,
    summary: String? = item.summary
) {
    ZToolPopupMenuSettingRow(
        title = item.label,
        value = item.value,
        options = item.options,
        optionLabel = item.optionLabel,
        optionSupportingText = item.optionSupportingText,
        optionIcon = item.optionIcon,
        onOptionSelected = item.onOptionSelected,
        summary = summary,
        enabled = enabled,
        rippleOnly = !supported,
        icon = item.icon,
        modifier = modifier
    )
}

@Composable
fun ZToolSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    valueText: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    horizontalPadding: Dp? = null,
    verticalPadding: Dp = 16.dp
) {
    val effectiveHorizontalPadding = horizontalPadding ?: LocalZToolLayoutSpec.current.rowHorizontalPadding
    val style = LocalZToolThemeSpec.current.style
    val rowShape = if (style == FrontendStyle.Miuix) {
        RoundedCornerShape(14.dp)
    } else {
        expressiveListShapes(modifier).shape
    }
    ZToolSegmentedSettingContainer(
        modifier = modifier.ztoolKeyboardSliderRow(
            value = value,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            shape = rowShape
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = effectiveHorizontalPadding, vertical = verticalPadding)
        ) {
            if (title != null) {
                SettingsTitleBlock(
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    icon = icon
                )
            }
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZToolSlider(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    valueRange = valueRange,
                    steps = steps,
                    onValueChangeFinished = onValueChangeFinished,
                    modifier = Modifier
                        .weight(1f)
                        .ztoolDisableChildFocus()
                )
                if (valueText != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalZToolColorScheme.current.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.widthIn(min = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ZToolSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    when (LocalZToolThemeSpec.current.style) {
        FrontendStyle.Bios -> BiosBlockSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished
        )
        FrontendStyle.Miuix -> MiuixSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished
        )
        FrontendStyle.Material3Expressive -> {
            val sliderState = remember(steps, valueRange) {
                SliderState(value = value, steps = steps, trackRange = valueRange)
            }
            sliderState.value = value
            Slider(
                state = sliderState,
                onValueChange = onValueChange,
                modifier = modifier,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished
            )
        }
    }
}

@Composable
fun ZToolOutlinedTextField(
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
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    twoStageKeyboardEdit: Boolean = true,
    showBrowseFocusRing: Boolean = true,
    onEditModeExited: (() -> Unit)? = null,
    onEditStateChanged: ((isEditing: Boolean, isBrowseFocused: Boolean) -> Unit)? = null
) {
    val style = LocalZToolThemeSpec.current.style
    val ringShape = if (style == FrontendStyle.Bios) RectangleShape else RoundedCornerShape(12.dp)
    ZToolTwoStageTextEditBox(
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        twoStageEnabled = twoStageKeyboardEdit,
        showBrowseRing = showBrowseFocusRing,
        browseRingShape = ringShape,
        onExitEditMode = onEditModeExited,
        onStateChanged = onEditStateChanged
    ) {
        when (style) {
            FrontendStyle.Bios -> BiosOutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = label,
                placeholder = placeholder,
                singleLine = singleLine,
                enabled = enabled,
                readOnly = readOnly,
                isError = isError,
                supportingText = supportingText,
                isBrowseHighlighted = showBrowseFocusRing && isBrowseFocused,
                highlightBackgroundOnBrowse = showBrowseFocusRing,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions
            )
            FrontendStyle.Miuix -> MiuixTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = label,
                useLabelAsPlaceholder = placeholder != null,
                singleLine = singleLine,
                enabled = enabled,
                readOnly = readOnly,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions
            )
            FrontendStyle.Material3Expressive -> OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                placeholder = placeholder?.let { { Text(it) } },
                singleLine = singleLine,
                enabled = enabled,
                readOnly = readOnly,
                isError = isError,
                supportingText = supportingText?.let { { Text(it) } },
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions
            )
        }
    }
}

@Composable
fun ZToolTextInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    horizontalPadding: Dp? = null,
    verticalPadding: Dp = 16.dp
) {
    val effectiveHorizontalPadding = horizontalPadding ?: LocalZToolLayoutSpec.current.rowHorizontalPadding
    val style = LocalZToolThemeSpec.current.style
    val isKeyboardMode = isKeyboardInputMode()
    var rowBrowseFocused by remember { mutableStateOf(false) }
    val rowShape = if (style == FrontendStyle.Miuix) {
        RoundedCornerShape(14.dp)
    } else {
        expressiveListShapes(modifier).shape
    }
    val showRowRing = enabled && shouldShowModernFocusRing(rowBrowseFocused, isKeyboardMode, style)

    ZToolSegmentedSettingContainer(
        modifier = modifier.ztoolExplicitFocusRing(visible = showRowRing, shape = rowShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = effectiveHorizontalPadding, vertical = verticalPadding)
        ) {
            if (title != null) {
                SettingsTitleBlock(
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    icon = icon
                )
            } else if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            ZToolOutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = label,
                placeholder = placeholder,
                singleLine = singleLine,
                enabled = enabled,
                showBrowseFocusRing = false,
                onEditStateChanged = { isEditing, isBrowseFocused ->
                    rowBrowseFocused = isBrowseFocused && !isEditing
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (title != null || summary != null) 12.dp else 0.dp)
            )
        }
    }
}

internal fun resolveArgbColorFallbackText(
    defaultColor: Color?,
    defaultText: String?
): String? = defaultColor?.let { String.format(Locale.US, "%08X", it.toArgb()) }
    ?: defaultText?.normalizeArgbColorTextOrNull()

internal fun resolveArgbColorResetText(
    defaultColor: Color?,
    defaultText: String?
): String = resolveArgbColorFallbackText(defaultColor, defaultText)
    ?: DEFAULT_ARGB_COLOR_TEXT

@Composable
fun ZToolArgbColorTextFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    defaultText: String? = null,
    defaultColor: Color? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    previewSize: Dp = 36.dp,
    onEditingFinished: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val isMiuix = LocalZToolThemeSpec.current.style == FrontendStyle.Miuix
    var showColorPickerDialog by remember { mutableStateOf(false) }
    var isTextFieldFocused by remember { mutableStateOf(false) }
    var suppressBlurFinish by remember { mutableStateOf(false) }
    val fallbackDefaultText = resolveArgbColorFallbackText(defaultColor, defaultText)
    val resetDefaultText = resolveArgbColorResetText(defaultColor, defaultText)
    val previewColor = value.parseArgbColorOrNull()
        ?: fallbackDefaultText?.parseArgbColorOrNull()
        ?: Color.Transparent
    val hasError = value.isNotEmpty() && value.parseArgbColorOrNull() == null
    val resetEnabled = enabled && value != resetDefaultText

    fun finishEditing() {
        val fixedValue = value.normalizeArgbColorTextOrNull()
            ?: fallbackDefaultText
        if (fixedValue != null && fixedValue != value) {
            onValueChange(fixedValue)
        }
        onEditingFinished?.invoke()
    }

    val layoutSpec = LocalZToolLayoutSpec.current
    val effectiveIcon = icon?.takeIf { layoutSpec.showLeadingIcon }
    val swatchGap = if (layoutSpec.tier == Tier.Narrow) 12.dp else 16.dp

    ZToolSegmentedSettingContainer(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = layoutSpec.rowHorizontalPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (effectiveIcon != null) {
                ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
                Spacer(modifier = Modifier.width(swatchGap))
            }
            ZToolColorPreviewSwatch(
                color = previewColor,
                cornerRadius = 8.dp,
                modifier = Modifier.size(previewSize)
            )
            Spacer(modifier = Modifier.width(swatchGap))
            ZToolOutlinedTextField(
                value = value,
                onValueChange = { onValueChange(it.sanitizeArgbColorText()) },
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focusState ->
                        val wasFocused = isTextFieldFocused
                        isTextFieldFocused = focusState.hasFocus
                        if (wasFocused && !focusState.hasFocus) {
                            if (suppressBlurFinish) {
                                suppressBlurFinish = false
                            } else {
                                finishEditing()
                            }
                        }
                    },
                label = label,
                placeholder = defaultText?.sanitizeArgbColorText() ?: fallbackDefaultText,
                isError = hasError,
                supportingText = if (hasError) errorText else summary,
                enabled = enabled,
                onEditModeExited = { finishEditing() },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        finishEditing()
                        focusManager.clearFocus()
                    }
                )
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = {
                    if (isTextFieldFocused) {
                        suppressBlurFinish = true
                        focusManager.clearFocus()
                        suppressBlurFinish = false
                    }
                    if (value != resetDefaultText) {
                        onValueChange(resetDefaultText)
                    }
                    onEditingFinished?.invoke()
                },
                enabled = resetEnabled,
                modifier = Modifier
                    .size(40.dp)
                    .ztoolFocusIndicator(shape = CircleShape, enabled = resetEnabled)
            ) {
                Icon(
                    imageVector = ZToolIcons.Restore,
                    contentDescription = stringResource(R.string.common_color_picker_reset_label),
                    tint = if (resetEnabled) {
                        LocalZToolColorScheme.current.onSurfaceVariant
                    } else {
                        LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
                    }
                )
            }
            if (isMiuix) {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        showColorPickerDialog = true
                    },
                    enabled = enabled,
                    modifier = Modifier
                        .size(40.dp)
                        .ztoolFocusIndicator(shape = CircleShape, enabled = enabled)
                ) {
                    Icon(
                        imageVector = ZToolIcons.ArrowForward,
                        contentDescription = stringResource(R.string.common_color_picker_open_label),
                        tint = if (enabled) {
                            LocalZToolColorScheme.current.onSurfaceVariant
                        } else {
                            LocalZToolColorScheme.current.onSurfaceVariant.copy(alpha = 0.38f)
                        }
                    )
                }
            }
        }
    }

    if (isMiuix && showColorPickerDialog) {
        ZToolMiuixColorPickerDialog(
            title = label.ifBlank { stringResource(R.string.common_color_picker_title) },
            initialColor = previewColor,
            onConfirm = { pickedColor ->
                showColorPickerDialog = false
                onValueChange(String.format(Locale.US, "%08X", pickedColor.toArgb()))
                onEditingFinished?.invoke()
            },
            onDismiss = { showColorPickerDialog = false }
        )
    }
}

fun String.sanitizeArgbColorText(): String {
    return trim()
        .removePrefix("#")
        .filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        .take(8)
        .uppercase()
}

fun String.normalizeArgbColorTextOrNull(): String? {
    val sanitized = sanitizeArgbColorText()
    return when (sanitized.length) {
        8 -> sanitized
        6 -> "FF$sanitized"
        else -> null
    }
}

fun String.parseArgbColorOrNull(): Color? {
    val normalized = normalizeArgbColorTextOrNull() ?: return null
    return normalized.toLongOrNull(16)?.let { Color(it) }
}

@Composable
private fun SettingsTitleBlock(
    title: String,
    summary: String?,
    enabled: Boolean,
    icon: ImageVector?
) {
    val effectiveIcon = icon?.takeIf { LocalZToolLayoutSpec.current.showLeadingIcon }
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (effectiveIcon != null) {
            ZToolSettingLeadingIcon(icon = effectiveIcon, enabled = enabled)
            Spacer(modifier = Modifier.padding(horizontal = 8.dp))
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) LocalZToolColorScheme.current.onSurface else LocalZToolColorScheme.current.onSurfaceVariant
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
