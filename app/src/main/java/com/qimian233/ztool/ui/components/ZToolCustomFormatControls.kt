package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import kotlin.math.abs

/** State and highlight anchor metadata for a single format style toggle button. */
data class ZToolFormatStyleToggle(
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
    val contentDescription: String,
    val highlightKey: String,
    val enabled: Boolean = true
)

/** Shared custom date/clock format editor with live styled preview and style toggle row. */
@Composable
fun ZToolFormatStyleEditor(
    format: String,
    onFormatChanged: (String) -> Unit,
    formatLabel: String,
    onSaveFormat: () -> Unit,
    onShowFormatHelp: () -> Unit,
    previewFallbackText: String,
    previewFormattedText: String?,
    bold: ZToolFormatStyleToggle,
    italic: ZToolFormatStyleToggle,
    letterSpacing: ZToolFormatStyleToggle,
    textColor: ZToolFormatStyleToggle,
    textSize: ZToolFormatStyleToggle,
    letterSpacingValue: Float,
    textColorValue: Int,
    textColorText: String,
    textSizeValue: Float,
    modifier: Modifier = Modifier,
    styleNotice: String? = null
) {
    val layoutSpec = LocalZToolLayoutSpec.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = layoutSpec.rowHorizontalPadding, vertical = 8.dp)
    ) {
        if (layoutSpec.tier == Tier.Narrow) {
            ZToolOutlinedTextField(
                value = format,
                onValueChange = onFormatChanged,
                modifier = Modifier.fillMaxWidth(),
                label = formatLabel,
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZToolButton(
                    onClick = onShowFormatHelp,
                    isPrimary = false
                ) {
                    Text(stringResource(R.string.system_ui_common_tooltip_content_description))
                }
                ZToolButton(onClick = onSaveFormat) {
                    Text(stringResource(R.string.system_ui_common_save))
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZToolOutlinedTextField(
                    value = format,
                    onValueChange = onFormatChanged,
                    modifier = Modifier.weight(1f),
                    label = formatLabel,
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                ZToolButton(onClick = onSaveFormat) {
                    Text(stringResource(R.string.system_ui_common_save))
                }
                Spacer(modifier = Modifier.width(12.dp))
                ZToolButton(
                    onClick = onShowFormatHelp,
                    isPrimary = false
                ) {
                    Text(stringResource(R.string.system_ui_common_tooltip_content_description))
                }
            }
        }
        if (previewFormattedText != null) {
            val effectiveBold = bold.checked && bold.enabled
            val effectiveItalic = italic.checked && italic.enabled
            val effectiveLetterSpacing = letterSpacing.checked && letterSpacing.enabled
            val effectiveTextColor = textColor.checked && textColor.enabled
            val effectiveTextSize = textSize.checked && textSize.enabled

            val previewColor = if (effectiveTextColor) {
                textColorText.parseArgbColorOrNull() ?: Color(textColorValue)
            } else {
                LocalZToolColorScheme.current.onSurface
            }
            val surfaceColor = if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
                LocalZToolColorScheme.current.surfaceContainer
            } else {
                LocalZToolColorScheme.current.surfaceContainerHigh
            }
            val needsBackdrop = effectiveTextColor &&
                abs(previewColor.luminance() - surfaceColor.luminance()) < 0.25f

            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.system_ui_preview_display, ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalZToolColorScheme.current.onSurfaceVariant
                )
                Box(
                    modifier = if (needsBackdrop) {
                        Modifier
                            .background(
                                color = if (previewColor.luminance() > 0.5f) {
                                    Color(0xCC1E1E1E)
                                } else {
                                    Color(0xCCF2F2F2)
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    } else {
                        Modifier
                    }
                ) {
                    Text(
                        text = previewFormattedText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (effectiveBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (effectiveItalic) FontStyle.Italic else FontStyle.Normal,
                            fontSize = if (effectiveTextSize) {
                                textSizeValue.sp
                            } else {
                                MaterialTheme.typography.bodyMedium.fontSize
                            },
                            letterSpacing = if (effectiveLetterSpacing) {
                                (letterSpacingValue * 0.1f).em
                            } else {
                                TextUnit.Unspecified
                            },
                            color = previewColor
                        )
                    )
                }
            }
        } else {
            Text(
                text = previewFallbackText,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        val toggleEntries = listOf(
            ZToolIcons.FormatBold to bold,
            ZToolIcons.FormatItalic to italic,
            ZToolIcons.FormatLetterSpacing to letterSpacing,
            ZToolIcons.Colorize to textColor,
            ZToolIcons.FormatSize to textSize
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            toggleEntries.forEach { (icon, option) ->
                HighlightableSettingRow(
                    highlightKey = option.highlightKey,
                    fillMaxWidth = false,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    ZToolIconToggleButton(
                        checked = option.checked,
                        onCheckedChange = option.onCheckedChange,
                        icon = icon,
                        contentDescription = option.contentDescription,
                        enabled = option.enabled
                    )
                }
            }
        }
        if (!styleNotice.isNullOrBlank()) {
            Text(
                text = styleNotice,
                style = MaterialTheme.typography.bodySmall,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** Builds only the active parameter rows (letter spacing, text color, text size) in button order. */
@Composable
fun customFormatStyleDetailItems(
    enabled: Boolean,
    letterSpacingActive: Boolean,
    letterSpacing: Float,
    onLetterSpacingChanged: (Float) -> Unit,
    letterSpacingSliderKey: String,
    textColorActive: Boolean,
    textColorText: String,
    onTextColorTextChanged: (String) -> Unit,
    onTextColorEditingFinished: () -> Unit,
    textColorPickerKey: String,
    textSizeActive: Boolean,
    textSize: Float,
    onTextSizeChanged: (Float) -> Unit,
    textSizeSliderKey: String
): List<SettingItem> {
    if (!enabled) return emptyList()
    return buildList {
        if (letterSpacingActive) {
            add(
                SettingItem.Slider(
                    title = stringResource(R.string.system_ui_common_letter_spacing_label),
                    value = letterSpacing,
                    valueText = "%.1f".format(letterSpacing),
                    valueRange = 0f..2f,
                    steps = 19,
                    onValueChange = onLetterSpacingChanged,
                    key = letterSpacingSliderKey
                )
            )
        }
        if (textColorActive) {
            add(
                SettingItem.Custom(
                    key = textColorPickerKey,
                    content = {
                        ZToolArgbColorTextFieldRow(
                            label = stringResource(R.string.system_ui_common_select_font_color_title),
                            value = textColorText,
                            onValueChange = onTextColorTextChanged,
                            defaultText = "FFFFFFFF",
                            summary = stringResource(
                                R.string.system_ui_common_custom_qs_active_color_summary
                            ),
                            errorText = stringResource(
                                R.string.system_ui_common_argb_color_input_error
                            ),
                            onEditingFinished = onTextColorEditingFinished
                        )
                    }
                )
            )
        }
        if (textSizeActive) {
            add(
                SettingItem.Slider(
                    title = stringResource(R.string.system_ui_common_text_size_label),
                    value = textSize,
                    valueText = stringResource(R.string.system_ui_common_sp_unit, textSize),
                    valueRange = 10f..30f,
                    steps = 39,
                    onValueChange = onTextSizeChanged,
                    key = textSizeSliderKey
                )
            )
        }
    }
}
