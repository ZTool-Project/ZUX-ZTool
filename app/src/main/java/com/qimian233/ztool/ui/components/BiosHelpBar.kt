package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.theme.BiosColors

/** Indicates whether a bottom navigation bar sits beneath the current BIOS scaffold. */
internal val LocalBiosBottomNavPresent = compositionLocalOf { false }

/** Indicates whether MainTabletShell hosts the top BIOS banner and navigation strip. */
internal val LocalBiosTopNavHosted = compositionLocalOf { false }

/** Tracks the active BIOS setting row and its summary for the bottom help bar. */
@Stable
class BiosHelpState(val hostedByScaffold: Boolean = false) {
    var selectedKey by mutableStateOf<String?>(null)
        private set
    var activeTitle by mutableStateOf<String?>(null)
        private set
    var activeSummary by mutableStateOf<String?>(null)
        private set

    fun select(key: String, title: String?, summary: String?) {
        selectedKey = key
        activeTitle = title
        activeSummary = summary?.takeIf { it.isNotBlank() }
    }

    fun clear() {
        selectedKey = null
        activeTitle = null
        activeSummary = null
    }
}

val LocalBiosHelpState = compositionLocalOf<BiosHelpState?> { null }

/** Bottom Award CMOS help bar showing the selected item's summary and key legend. */
@Composable
fun BiosHelpBar(
    state: BiosHelpState?,
    modifier: Modifier = Modifier
) {
    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    val summaryText = state?.activeSummary
        ?: stringResource(R.string.common_bios_help_default_summary)
    val legendRaw = stringResource(
        if (isNarrow) R.string.common_bios_help_keys_narrow else R.string.common_bios_help_keys_wide
    )

    val bottomNavPresent = LocalBiosBottomNavPresent.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BiosColors.Blue)
            .let { if (!bottomNavPresent) it.navigationBarsPadding() else it }
    ) {
        BiosDoubleHorizontalRule()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = if (state?.activeSummary != null) BiosColors.White else BiosColors.LightGray,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BiosColors.LightGray)
        )
        Text(
            text = formatBiosLegend(legendRaw),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
internal fun BiosDoubleHorizontalRule(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(BiosColors.LightGray)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(BiosColors.Blue)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(BiosColors.LightGray)
        )
    }
}

private fun formatBiosLegend(raw: String): AnnotatedString = buildAnnotatedString {
    val tokens = raw.split("  ").filter { it.isNotBlank() }
    tokens.forEachIndexed { index, token ->
        if (index > 0) append("  ")
        val colonIdx = token.indexOf(':')
        if (colonIdx > 0) {
            withStyle(SpanStyle(color = BiosColors.Yellow)) {
                append(token.substring(0, colonIdx + 1))
            }
            withStyle(SpanStyle(color = BiosColors.White)) {
                append(token.substring(colonIdx + 1))
            }
        } else {
            withStyle(SpanStyle(color = BiosColors.White)) {
                append(token)
            }
        }
    }
}
