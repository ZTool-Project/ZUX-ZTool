package com.qimian233.ztool.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.basic.ColorPicker
import top.yukonga.miuix.kmp.basic.ColorSpace
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import kotlin.math.ceil
import kotlin.math.min

private val CheckerLightColor = Color(0xFFE0E0E0)
private val CheckerDarkColor = Color(0xFFA0A0A0)

/** Draws a neutral checkerboard behind translucent color previews. */
internal fun Modifier.drawColorCheckerboard(cellSize: Dp = 6.dp): Modifier = drawWithCache {
    val cellPx = cellSize.toPx().coerceAtLeast(1f)
    val cols = ceil(size.width / cellPx).toInt()
    val rows = ceil(size.height / cellPx).toInt()
    onDrawBehind {
        drawRect(color = CheckerLightColor)
        for (row in 0 until rows) {
            val top = row * cellPx
            val cellH = min(cellPx, size.height - top)
            for (col in 0 until cols) {
                if ((row + col) % 2 == 1) {
                    val left = col * cellPx
                    val cellW = min(cellPx, size.width - left)
                    drawRect(
                        color = CheckerDarkColor,
                        topLeft = Offset(left, top),
                        size = Size(cellW, cellH)
                    )
                }
            }
        }
    }
}

/** Displays a rounded color swatch over a checkerboard background. */
@Composable
internal fun ZToolColorPreviewSwatch(
    color: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val shape = if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        RectangleShape
    } else {
        RoundedCornerShape(cornerRadius)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .drawColorCheckerboard()
            .background(color)
            .border(
                border = BorderStroke(1.dp, LocalZToolColorScheme.current.onSurfaceVariant),
                shape = shape
            )
    )
}

/**
 * Miuix dialog hosting ColorPalette and HSV ColorPicker with local draft state;
 * changes are emitted only when the user confirms.
 */
@Composable
internal fun ZToolMiuixColorPickerDialog(
    title: String,
    initialColor: Color,
    onConfirm: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    var draftColor by remember { mutableStateOf(initialColor) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        confirmButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_confirm),
                onClick = { onConfirm(draftColor) }
            )
        },
        dismissButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_cancel),
                onClick = onDismiss,
                isPrimary = false
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ZToolColorPreviewSwatch(
                        color = draftColor,
                        cornerRadius = 10.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                    )
                    Text(
                        text = "#%08X".format(draftColor.toArgb()),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = LocalZToolColorScheme.current.onSurface
                    )
                }
                TabRowWithContour(
                    tabs = listOf(
                        stringResource(R.string.common_color_picker_palette_label),
                        stringResource(R.string.common_color_picker_slider_label)
                    ),
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = { selectedTabIndex = it },
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedTabIndex == 0) {
                    ColorPalette(
                        color = draftColor,
                        onColorChanged = { draftColor = it },
                        showPreview = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    ColorPicker(
                        color = draftColor,
                        onColorChanged = { draftColor = it },
                        showPreview = false,
                        colorSpace = ColorSpace.HSV,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    )
}
