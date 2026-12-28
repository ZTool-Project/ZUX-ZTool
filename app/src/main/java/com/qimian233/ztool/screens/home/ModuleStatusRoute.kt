package com.qimian233.ztool.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.data.health.AbnormalHookFeature
import com.qimian233.ztool.data.health.HookHealthRepository
import com.qimian233.ztool.data.health.HookHealthState
import com.qimian233.ztool.data.health.HookRecordKey
import com.qimian233.ztool.search.SearchIndex
import com.qimian233.ztool.ui.components.HookErrorRecordDetailBlock
import com.qimian233.ztool.ui.components.LocalHookHealthUiController
import com.qimian233.ztool.ui.components.ZToolCard
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsSectionHeader
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec

/**
 * Module Status subpage opened from the Home status card when Hook errors are present.
 * Structured into standalone sections so System Brief diagnostics can attach directly below.
 */
@Composable
fun ModuleStatusRoute(
    onBack: () -> Unit,
    onNavigateToTargetRoute: (String) -> Unit
) {
    val rootController = LocalHookHealthUiController.current
    val context = LocalContext.current
    val fallbackRepository = remember(context) {
        if (rootController == null) HookHealthRepository(context.applicationContext) else null
    }
    val fallbackState = fallbackRepository?.stateFlow?.collectAsState()

    val state = rootController?.state ?: fallbackState?.value ?: HookHealthState()
    val onClearRecord: (HookRecordKey) -> Unit = remember(rootController, fallbackRepository) {
        if (rootController != null) {
            rootController.onClearRecord
        } else {
            { key ->
                fallbackRepository?.clearRecord(key)
                Unit
            }
        }
    }
    val onClearAll: () -> Unit = remember(rootController, fallbackRepository) {
        if (rootController != null) {
            rootController.onClearAll
        } else {
            {
                fallbackRepository?.clearAll()
                Unit
            }
        }
    }

    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = stringResource(R.string.page_home_module_status_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = ZToolIcons.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        ZToolPageSurface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            ModuleStatusContent(
                state = state,
                onClearRecord = onClearRecord,
                onClearAll = onClearAll,
                onNavigateToTargetRoute = onNavigateToTargetRoute
            )
        }
    }
}

@Composable
internal fun ModuleStatusContent(
    state: HookHealthState,
    onClearRecord: (HookRecordKey) -> Unit,
    onClearAll: () -> Unit,
    onNavigateToTargetRoute: (String) -> Unit
) {
    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .zToolContentWidthCap()
            .verticalScroll(rememberScrollState())
            .zToolPagePadding()
    ) {
        Spacer(modifier = Modifier.height(if (isNarrow) 8.dp else 16.dp))

        ModuleHealthOverviewSection(
            state = state,
            onClearAll = onClearAll
        )

        Spacer(modifier = Modifier.height(16.dp))

        ModuleAbnormalItemsSection(
            abnormalFeatures = state.abnormalFeatures,
            onClearRecord = onClearRecord,
            onNavigateToTargetRoute = onNavigateToTargetRoute
        )

        // Reserved section slot for upcoming System Brief diagnostics.
        Spacer(modifier = Modifier.height(96.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleHealthOverviewSection(
    state: HookHealthState,
    onClearAll: () -> Unit
) {
    val style = LocalZToolThemeSpec.current.style
    val isBios = style == FrontendStyle.Bios
    val colorScheme = LocalZToolColorScheme.current
    val hasErrors = state.abnormalFeatures.isNotEmpty()

    val cardColor = when {
        isBios -> if (hasErrors) BiosColors.Red else BiosColors.Blue
        hasErrors -> colorScheme.errorContainer
        style == FrontendStyle.Miuix -> colorScheme.surfaceContainer
        else -> colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isBios -> if (hasErrors) BiosColors.Yellow else BiosColors.Green
        hasErrors -> colorScheme.onErrorContainer
        else -> colorScheme.onSurface
    }
    val iconColor = when {
        isBios -> contentColor
        hasErrors -> colorScheme.error
        else -> colorScheme.primary
    }

    ZToolSettingsSectionHeader(
        title = stringResource(R.string.page_home_module_status_overview_title)
    )
    ZToolCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = cardColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (hasErrors) ZToolIcons.Warning else ZToolIcons.CheckCircle,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(
                        R.string.page_home_module_health_summary,
                        state.summary.totalCount,
                        state.summary.enabledCount,
                        state.summary.errorCount
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    modifier = Modifier.weight(1f)
                )
            }
            if (hasErrors) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    ZToolTextButton(
                        onClick = onClearAll,
                        text = stringResource(R.string.common_hook_health_clear_all_button)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleAbnormalItemsSection(
    abnormalFeatures: List<AbnormalHookFeature>,
    onClearRecord: (HookRecordKey) -> Unit,
    onNavigateToTargetRoute: (String) -> Unit
) {
    val style = LocalZToolThemeSpec.current.style
    val isBios = style == FrontendStyle.Bios
    val colorScheme = LocalZToolColorScheme.current

    ZToolSettingsSectionHeader(
        title = stringResource(R.string.page_home_module_status_abnormal_title)
    )

    if (abnormalFeatures.isEmpty()) {
        val emptyContainer = when {
            isBios -> BiosColors.Blue
            style == FrontendStyle.Miuix -> colorScheme.surfaceContainer
            else -> colorScheme.surfaceContainerHigh
        }
        val emptyText = if (isBios) BiosColors.White else colorScheme.onSurfaceVariant
        ZToolCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = emptyContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = ZToolIcons.CheckCircle,
                    contentDescription = null,
                    tint = if (isBios) BiosColors.Green else colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.page_home_module_status_healthy_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = emptyText
                )
            }
        }
        return
    }

    val defaultExpanded = abnormalFeatures.size <= 3
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        abnormalFeatures.forEach { feature ->
            AbnormalFeatureCard(
                feature = feature,
                defaultExpanded = defaultExpanded,
                onClearRecord = onClearRecord,
                onNavigateToTargetRoute = onNavigateToTargetRoute
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbnormalFeatureCard(
    feature: AbnormalHookFeature,
    defaultExpanded: Boolean,
    onClearRecord: (HookRecordKey) -> Unit,
    onNavigateToTargetRoute: (String) -> Unit
) {
    var expanded by rememberSaveable(feature.featureId) { mutableStateOf(defaultExpanded) }
    val style = LocalZToolThemeSpec.current.style
    val isBios = style == FrontendStyle.Bios
    val colorScheme = LocalZToolColorScheme.current

    val entries = remember(feature.activeRowIds) {
        feature.activeRowIds.mapNotNull(SearchIndex::byId)
    }
    val displayTitle = if (entries.isNotEmpty()) {
        entries.map { stringResource(it.titleRes) }.distinct().joinToString(" / ")
    } else {
        feature.featureId
    }
    val breadcrumb = entries.firstOrNull()?.let { firstEntry ->
        val group = stringResource(firstEntry.groupTitleRes)
        val suffix = firstEntry.groupSuffixRes?.let { stringResource(it) }
        if (!suffix.isNullOrBlank()) "$group · $suffix" else group
    }
    val targetRoute = remember(entries) {
        entries.firstOrNull()?.let(SearchIndex::targetRoute)
    }

    val cardContainer = when {
        isBios -> BiosColors.Blue
        style == FrontendStyle.Miuix -> colorScheme.surfaceContainer
        else -> colorScheme.surfaceContainerHigh
    }
    val titleColor: Color = if (isBios) BiosColors.LightRed else colorScheme.error
    val bodyColor: Color = if (isBios) BiosColors.White else colorScheme.onSurface
    val mutedColor: Color = if (isBios) BiosColors.Cyan else colorScheme.onSurfaceVariant

    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "abnormalItemChevron"
    )

    ZToolCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = cardContainer
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!breadcrumb.isNullOrBlank()) {
                        Text(
                            text = breadcrumb,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = if (feature.records.size > 1) {
                            "$displayTitle (${feature.records.size})"
                        } else {
                            displayTitle
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor
                    )
                    if (!expanded) {
                        val previewMsg = feature.records.firstOrNull()?.message.orEmpty()
                        if (previewMsg.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = previewMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = bodyColor.copy(alpha = 0.8f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = ZToolIcons.ExpandMore,
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (isBios) 0f else chevronAngle)
                )
            }

            if (targetRoute != null) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = if (expanded) 4.dp else 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    ZToolTextButton(
                        onClick = { onNavigateToTargetRoute(targetRoute) },
                        text = stringResource(R.string.page_home_module_status_open_setting_button)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (isBios) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (isBios) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = bodyColor.copy(alpha = 0.14f))
                    feature.records.forEachIndexed { index, record ->
                        if (index > 0) {
                            HorizontalDivider(color = bodyColor.copy(alpha = 0.14f))
                        }
                        HookErrorRecordDetailBlock(
                            record = record,
                            isBios = isBios,
                            textColor = bodyColor,
                            onClear = { onClearRecord(record.key) }
                        )
                    }
                }
            }
        }
    }
}
