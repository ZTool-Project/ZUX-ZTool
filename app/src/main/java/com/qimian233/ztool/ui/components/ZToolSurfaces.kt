package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalZToolColorScheme.current.primary
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val frames = remember { listOf("|", "/", "-", "\\") }
        var frameIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(120L)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
        Text(
            text = "[ ${frames[frameIndex]} ]",
            style = MaterialTheme.typography.titleMedium,
            color = color,
            modifier = modifier
        )
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        InfiniteProgressIndicator(
            modifier = modifier,
            color = color
        )
    } else {
        LoadingIndicator(
            modifier = modifier,
            color = color
        )
    }
}

@Composable
fun ZToolPageSurface(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(BiosColors.Blue),
            contentAlignment = contentAlignment,
            content = content
        )
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = contentAlignment,
            content = content
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalZToolColorScheme.current.background),
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
fun ZToolCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    defaultElevation: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val actualColor = if (containerColor == Color.Unspecified) BiosColors.Blue else containerColor
        val contentColor = when {
            actualColor == BiosColors.Red -> BiosColors.Yellow
            actualColor == BiosColors.Blue -> BiosColors.White
            actualColor.luminance() > 0.5f -> BiosColors.Black
            else -> BiosColors.White
        }
        val borderColor = if (actualColor == BiosColors.LightGray) BiosColors.Black else BiosColors.LightGray
        BiosDoubleBorderBox(
            modifier = modifier,
            containerColor = actualColor,
            borderColor = borderColor,
            contentPadding = PaddingValues(2.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        val colorScheme = LocalZToolColorScheme.current
        val actualColor = when (containerColor) {
            Color.Unspecified -> colorScheme.surfaceContainer
            else -> containerColor
        }
        val contentColor = resolveMiuixCardContentColor(
            colorScheme = colorScheme,
            containerColor = containerColor,
            fallbackContentColor = LocalContentColor.current
        )
        top.yukonga.miuix.kmp.basic.Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = actualColor,
            contentColor = contentColor
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
        return
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (containerColor == Color.Unspecified) Color.Transparent else containerColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = defaultElevation)
    ) {
        content()
    }
}

internal fun resolveMiuixCardContentColor(
    colorScheme: ColorScheme,
    containerColor: Color,
    fallbackContentColor: Color
): Color {
    val actualColor = if (containerColor == Color.Unspecified) {
        colorScheme.surfaceContainer
    } else {
        containerColor
    }
    return colorScheme.contentColorFor(actualColor).takeOrElse { fallbackContentColor }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        BoxWithConstraints(
            modifier = modifier
                .background(BiosColors.Blue)
                .border(1.dp, BiosColors.LightGray)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val blockCount = ((maxWidth / 14.dp).toInt()).coerceIn(10, 28)
            val clamped = progress().coerceIn(0f, 1f)
            val bar = buildSliderBlocks(
                value = clamped,
                valueRange = 0f..1f,
                steps = 0,
                blockCount = blockCount
            )
            Text(
                text = bar,
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.Yellow,
                maxLines = 1
            )
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        LinearProgressIndicator(progress = progress, modifier = modifier)
    } else {
        LinearWavyProgressIndicator(progress = progress, modifier = modifier)
    }
}
