package com.qimian233.ztool.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.data.health.HookErrorRecord
import com.qimian233.ztool.data.health.HookHealthState
import com.qimian233.ztool.data.health.HookRecordKey
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** App-level controller exposing evaluated [HookHealthState] and clear actions to setting rows. */
class HookHealthUiController(
    val state: HookHealthState,
    val onClearRecord: (HookRecordKey) -> Unit,
    val onClearAll: () -> Unit
)

/** Root-scoped CompositionLocal supplying [HookHealthUiController] to [HighlightableSettingRow]. */
val LocalHookHealthUiController = compositionLocalOf<HookHealthUiController?> { null }

/** True inside a setting row that currently carries active Hook initialization errors. */
val LocalSettingRowHasError = compositionLocalOf { false }

/** Inline error banner and expandable stack-trace detail panel attached below an errored row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HookRowErrorAttachment(
    rowKey: String,
    records: List<HookErrorRecord>,
    onClearRecord: (HookRecordKey) -> Unit,
    onClearAll: () -> Unit
) {
    if (records.isEmpty()) return

    var expanded by rememberSaveable(rowKey) { mutableStateOf(false) }
    val style = LocalZToolThemeSpec.current.style
    val isBios = style == FrontendStyle.Bios
    val isMiuix = style == FrontendStyle.Miuix
    val colorScheme = LocalZToolColorScheme.current
    val horizontalInset = if (isBios) 10.dp else LocalZToolLayoutSpec.current.rowHorizontalPadding

    val containerShape = when {
        isBios -> RoundedCornerShape(0.dp)
        isMiuix -> RoundedCornerShape(8.dp)
        else -> RoundedCornerShape(12.dp)
    }
    val containerColor = when {
        isBios -> BiosColors.Red
        else -> colorScheme.errorContainer.copy(alpha = if (isMiuix) 0.5f else 0.7f)
    }
    val primaryErrorText = if (isBios) BiosColors.Yellow else colorScheme.onErrorContainer
    val accentErrorColor = if (isBios) BiosColors.Yellow else colorScheme.error

    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "hookErrorChevron"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isMiuix) horizontalInset else 0.dp,
                end = if (isMiuix) horizontalInset else 0.dp,
                top = if (isMiuix) 0.dp else 2.dp,
                bottom = if (isMiuix) 8.dp else 2.dp
            )
            .clip(containerShape)
            .background(containerColor)
            .then(
                if (isBios) Modifier.border(1.dp, BiosColors.Yellow)
                else Modifier
            )
    ) {
        val bannerLabel = stringResource(
            if (expanded) {
                R.string.common_hook_health_banner_expanded_label
            } else {
                R.string.common_hook_health_banner_collapsed_label
            }
        )
        val bannerText = if (records.size > 1) "$bannerLabel (${records.size})" else bannerLabel

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(
                    horizontal = if (isMiuix) 12.dp else horizontalInset,
                    vertical = 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = ZToolIcons.Warning,
                contentDescription = null,
                tint = accentErrorColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = bannerText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accentErrorColor,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = ZToolIcons.ExpandMore,
                contentDescription = null,
                tint = accentErrorColor,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(if (isBios) 0f else chevronAngle)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (isBios) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (isBios) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (isMiuix) 12.dp else horizontalInset,
                        end = if (isMiuix) 12.dp else horizontalInset,
                        bottom = 10.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                records.forEachIndexed { index, record ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = primaryErrorText.copy(alpha = 0.2f)
                        )
                    }
                    HookErrorRecordDetailBlock(
                        record = record,
                        isBios = isBios,
                        textColor = primaryErrorText,
                        onClear = { onClearRecord(record.key) }
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ZToolTextButton(
                        onClick = onClearAll,
                        text = stringResource(R.string.common_hook_health_clear_all_button),
                        isPrimary = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HookErrorRecordDetailBlock(
    record: HookErrorRecord,
    isBios: Boolean,
    textColor: androidx.compose.ui.graphics.Color,
    onClear: () -> Unit
) {
    val colorScheme = LocalZToolColorScheme.current
    val formattedTime = remember(record.timestamp) { formatTimestamp(record.timestamp) }
    val stageText = stringResource(
        if (record.stage == HookErrorRecord.STAGE_SYSTEM_SERVER_INIT) {
            R.string.common_hook_health_stage_system_label
        } else {
            R.string.common_hook_health_stage_init_label
        }
    )
    val processDisplay = "${record.processName} (${record.shortHookClass})"
    val shortEx = record.exceptionClass.substringAfterLast('.')
    val summaryHeader = if (shortEx.isNotBlank() && !record.message.startsWith(shortEx)) {
        "$shortEx: ${record.message}"
    } else {
        record.message.ifBlank { shortEx }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.common_hook_health_time_label, formattedTime),
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.85f)
            )
            Text(
                text = stringResource(R.string.common_hook_health_process_label, processDisplay),
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.85f)
            )
            Text(
                text = stageText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.85f)
            )
        }

        if (record.isPartialFailure) {
            Text(
                text = stringResource(
                    R.string.common_hook_health_partial_summary,
                    record.installedHooks,
                    record.errorCount
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = textColor
            )
        }

        if (summaryHeader.isNotBlank()) {
            Text(
                text = summaryHeader,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }

        if (record.stackTrace.isNotBlank()) {
            val codeBg = if (isBios) {
                BiosColors.Black
            } else {
                colorScheme.surface.copy(alpha = 0.72f)
            }
            val codeFg = if (isBios) BiosColors.White else colorScheme.onSurface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .clip(RoundedCornerShape(if (isBios) 0.dp else 8.dp))
                    .background(codeBg)
                    .padding(8.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
            ) {
                SelectionContainer {
                    Text(
                        text = record.stackTrace,
                        style = MaterialTheme.typography.labelSmall,
                        color = codeFg
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            ZToolTextButton(
                onClick = onClear,
                text = stringResource(R.string.common_hook_health_clear_single_button)
            )
        }
    }
}

private fun formatTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return "-"
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
    }.getOrDefault(epochMillis.toString())
}
