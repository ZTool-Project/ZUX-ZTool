package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.ui.theme.BiosColors

/** Rectangular Award CMOS double-line bordered panel with optional centered title and drop shadow. */
@Composable
fun BiosDoubleBorderBox(
    modifier: Modifier = Modifier,
    title: String? = null,
    containerColor: Color = BiosColors.Blue,
    borderColor: Color = BiosColors.LightGray,
    titleColor: Color = BiosColors.Yellow,
    dropShadow: Boolean = false,
    fillMaxWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shadowOffset = if (dropShadow) 6.dp else 0.dp
    val topHeaderOffset = if (title != null) 10.dp else 0.dp

    Box(
        modifier = modifier
            .padding(end = shadowOffset, bottom = shadowOffset)
            .drawBehind {
                if (dropShadow) {
                    val offsetPx = 6.dp.toPx()
                    val topOffsetPx = topHeaderOffset.toPx()
                    drawRect(
                        color = BiosColors.Black,
                        topLeft = Offset(offsetPx, topOffsetPx + offsetPx),
                        size = Size(size.width, size.height - topOffsetPx)
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier
                .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
                .padding(top = topHeaderOffset)
                .background(containerColor)
                .drawBiosDoubleBorder(borderColor = borderColor)
                .padding(contentPadding),
            content = content
        )
        if (title != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp)
                    .background(containerColor)
                    .padding(horizontal = 8.dp)
            ) {
                Text(
                    text = "╡ $title ╞",
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Draws a crisp rectangular Award-style double-line border around the composable. */
internal fun Modifier.drawBiosDoubleBorder(
    borderColor: Color = BiosColors.LightGray,
    strokeWidth: Dp = 1.5.dp,
    gap: Dp = 3.dp
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx / 2f
    val innerInset = strokePx + gap.toPx() + halfStroke
    drawRect(
        color = borderColor,
        topLeft = Offset(halfStroke, halfStroke),
        size = Size(
            (size.width - strokePx).coerceAtLeast(0f),
            (size.height - strokePx).coerceAtLeast(0f)
        ),
        style = Stroke(width = strokePx)
    )
    if (size.width > innerInset * 2 && size.height > innerInset * 2) {
        drawRect(
            color = borderColor,
            topLeft = Offset(innerInset, innerInset),
            size = Size(
                size.width - innerInset * 2,
                size.height - innerInset * 2
            ),
            style = Stroke(width = strokePx)
        )
    }
}
