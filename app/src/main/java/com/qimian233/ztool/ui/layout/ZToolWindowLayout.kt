package com.qimian233.ztool.ui.layout

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Window width tiers for adaptive freeform and tablet layouts. */
enum class Tier {
    Narrow,
    Compact,
    Medium,
    Expanded
}

/** Adaptive spacing and row-layout tokens resolved from the current window [tier]. */
@Immutable
data class ZToolLayoutSpec(
    val tier: Tier,
    val pageHorizontalPadding: Dp,
    val rowHorizontalPadding: Dp,
    val showLeadingIcon: Boolean,
    val summaryFullWidth: Boolean,
    val popupFieldStacked: Boolean,
    val contentMaxWidth: Dp
) {
    companion object {
        private val NarrowSpec = ZToolLayoutSpec(
            tier = Tier.Narrow,
            pageHorizontalPadding = 12.dp,
            rowHorizontalPadding = 16.dp,
            showLeadingIcon = false,
            summaryFullWidth = true,
            popupFieldStacked = true,
            contentMaxWidth = Dp.Unspecified
        )

        private val CompactSpec = ZToolLayoutSpec(
            tier = Tier.Compact,
            pageHorizontalPadding = 16.dp,
            rowHorizontalPadding = 16.dp,
            showLeadingIcon = true,
            summaryFullWidth = false,
            popupFieldStacked = true,
            contentMaxWidth = Dp.Unspecified
        )

        private val MediumSpec = ZToolLayoutSpec(
            tier = Tier.Medium,
            pageHorizontalPadding = 24.dp,
            rowHorizontalPadding = 24.dp,
            showLeadingIcon = true,
            summaryFullWidth = false,
            popupFieldStacked = false,
            contentMaxWidth = Dp.Unspecified
        )

        private val ExpandedSpec = ZToolLayoutSpec(
            tier = Tier.Expanded,
            pageHorizontalPadding = 32.dp,
            rowHorizontalPadding = 24.dp,
            showLeadingIcon = true,
            summaryFullWidth = false,
            popupFieldStacked = false,
            contentMaxWidth = 760.dp
        )

        fun forTier(tier: Tier): ZToolLayoutSpec = when (tier) {
            Tier.Narrow -> NarrowSpec
            Tier.Compact -> CompactSpec
            Tier.Medium -> MediumSpec
            Tier.Expanded -> ExpandedSpec
        }
    }
}

private val CompactBreakpoint = 400.dp
private val MediumBreakpoint = 600.dp
private val ExpandedBreakpoint = 840.dp

/** Maps an unbuffered window [width] to its layout [Tier]. */
fun resolveWindowTier(width: Dp): Tier = when {
    width < CompactBreakpoint -> Tier.Narrow
    width < MediumBreakpoint -> Tier.Compact
    width < ExpandedBreakpoint -> Tier.Medium
    else -> Tier.Expanded
}

/** Maps window [width] to [Tier] with a [hysteresis] deadband around breakpoints. */
fun resolveWindowTierWithHysteresis(
    width: Dp,
    previousTier: Tier?,
    hysteresis: Dp = 16.dp
): Tier {
    if (previousTier == null || hysteresis <= 0.dp) {
        return resolveWindowTier(width)
    }
    val half = hysteresis / 2
    return when (previousTier) {
        Tier.Narrow -> if (width >= CompactBreakpoint + half) resolveWindowTier(width) else Tier.Narrow
        Tier.Compact -> when {
            width < CompactBreakpoint - half -> resolveWindowTier(width)
            width >= MediumBreakpoint + half -> resolveWindowTier(width)
            else -> Tier.Compact
        }
        Tier.Medium -> when {
            width < MediumBreakpoint - half -> resolveWindowTier(width)
            width >= ExpandedBreakpoint + half -> resolveWindowTier(width)
            else -> Tier.Medium
        }
        Tier.Expanded -> if (width < ExpandedBreakpoint - half) resolveWindowTier(width) else Tier.Expanded
    }
}

val LocalZToolLayoutSpec = compositionLocalOf { ZToolLayoutSpec.forTier(Tier.Expanded) }

/** Measures the root container width and provides [LocalZToolLayoutSpec]. */
@Composable
fun ProvideZToolWindowLayout(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val tier = resolveWindowTier(maxWidth)
        val spec = remember(tier) { ZToolLayoutSpec.forTier(tier) }
        CompositionLocalProvider(LocalZToolLayoutSpec provides spec) {
            content()
        }
    }
}

/** Applies adaptive page-level horizontal and vertical padding from [LocalZToolLayoutSpec]. */
@Composable
fun Modifier.zToolPagePadding(vertical: Dp? = null): Modifier {
    val spec = LocalZToolLayoutSpec.current
    val resolvedVertical = vertical ?: if (spec.tier == Tier.Narrow) 16.dp else 24.dp
    return this.padding(horizontal = spec.pageHorizontalPadding, vertical = resolvedVertical)
}

/** Caps a centered page column to [ZToolLayoutSpec.contentMaxWidth] before `fillMaxWidth`. */
@Composable
fun Modifier.zToolContentWidthCap(fallbackMax: Dp = 960.dp): Modifier {
    val spec = LocalZToolLayoutSpec.current
    val maxOuterWidth = if (spec.contentMaxWidth != Dp.Unspecified) {
        spec.contentMaxWidth + spec.pageHorizontalPadding * 2
    } else {
        fallbackMax
    }
    return if (maxOuterWidth != Dp.Unspecified) {
        this.widthIn(max = maxOuterWidth).fillMaxWidth()
    } else {
        this.fillMaxWidth()
    }
}
