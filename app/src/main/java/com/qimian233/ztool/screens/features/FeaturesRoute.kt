package com.qimian233.ztool.screens.features

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.XposedServiceBridge
import com.qimian233.ztool.ZToolApplication
import com.qimian233.ztool.data.features.FeatureCard
import com.qimian233.ztool.data.features.FeatureCatalog
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.features.FeaturesScopePromptRepository
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.settings.SettingsRepository
import com.qimian233.ztool.screens.search.FeatureSearchBar
import com.qimian233.ztool.ui.components.LocalSearchOverlayState
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolCard
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import io.github.libxposed.service.XposedService

private sealed interface ScopeRequestTarget {
    data class SingleCard(val card: FeatureCard) : ScopeRequestTarget
    data class BatchMissing(val packages: List<String>) : ScopeRequestTarget
}

@Composable
fun FeaturesMainRoute(
    onFeatureDestinationSelected: (FeatureDestination) -> Unit = {},
    onOpenSearchResult: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val allCards = FeatureCatalog.cards
    val installedPackages = rememberInstalledPackages(context)
    val showAllApps = remember(context) {
        SettingsRepository(context.applicationContext).loadState().isShowAllAppsEnabled
    }
    val isModuleActivated by ZToolApplication.isModuleActivatedFlow.collectAsState()
    val isServiceConnected = isModuleActivated && XposedServiceBridge.getService() != null
    var scopeSet by remember { mutableStateOf(XposedServiceBridge.getScope().toSet()) }
    LaunchedEffect(isModuleActivated) {
        scopeSet = XposedServiceBridge.getScope().toSet()
    }
    val scopeRequestFailReason = stringResource(R.string.page_features_scope_request_fail_message)
    // "system" is the LSPosed system-server scope entry — not a real installed package
    val systemScopePackages = remember { setOf(ScopeKeys.SYSTEM_SERVER.packageName) }
    var scopeRequestTarget by remember { mutableStateOf<ScopeRequestTarget?>(null) }
    val scopePromptRepository = remember(context) {
        FeaturesScopePromptRepository(context.applicationContext)
    }
    var dismissedMissingPackages by remember(scopePromptRepository) {
        mutableStateOf(scopePromptRepository.loadDismissedPackages())
    }
    // PackageManager icon lookups survive grid item disposal during scrolling.
    val iconCache = remember { mutableStateMapOf<String, Drawable?>() }
    // Docked search is permanently docked under the top bar; only the expanded
    // result state toggles.
    var searchExpanded by remember { mutableStateOf(false) }

    val (visibleCards, warningMessageRes) = remember(allCards, installedPackages, scopeSet, showAllApps) {
        val scopedCards = allCards.map { card ->
            FeatureCardState(
                card = card,
                inScope = card.scopes()
                    .filter { it.packageName in installedPackages || it.packageName in systemScopePackages }
                    .all { it.packageName in scopeSet }
            )
        }
        val visible = scopedCards.filter { state ->
            FeaturesScopePromptRepository.isCardAvailable(state.card, installedPackages)
        }
        when {
            showAllApps -> scopedCards to null
            installedPackages.isEmpty() ->
                scopedCards to R.string.page_features_app_list_permission_warning
            visible.isEmpty() ->
                scopedCards to R.string.page_features_all_filtered_warning
            else -> visible to null
        }
    }

    val missingScopePackages = remember(
        visibleCards,
        installedPackages,
        systemScopePackages,
        scopeSet,
        isServiceConnected
    ) {
        FeaturesScopePromptRepository.computeMissingScopePackages(
            visibleCards = visibleCards.map { it.card },
            installedPackages = installedPackages,
            systemScopePackages = systemScopePackages,
            currentScope = scopeSet,
            isServiceConnected = isServiceConnected
        )
    }
    val missingScopeCount = remember(missingScopePackages, dismissedMissingPackages) {
        if (FeaturesScopePromptRepository.shouldShowMissingScopePrompt(
                missingPackages = missingScopePackages,
                dismissedPackages = dismissedMissingPackages
            )
        ) {
            missingScopePackages.size
        } else {
            0
        }
    }

    // Scope request dialog
    scopeRequestTarget?.let { target ->
        val dialogTitle = when (target) {
            is ScopeRequestTarget.SingleCard -> stringResource(target.card.nameRes)
            is ScopeRequestTarget.BatchMissing ->
                stringResource(R.string.page_features_missing_scope_dialog_title)
        }
        val targetPackages = when (target) {
            is ScopeRequestTarget.SingleCard -> target.card.scopes()
                .map { it.packageName }
                .filter { it in installedPackages || it in systemScopePackages }
            is ScopeRequestTarget.BatchMissing -> target.packages
        }
        ZToolDialog(
            onDismissRequest = { scopeRequestTarget = null },
            title = { Text(dialogTitle) },
            text = { Text(stringResource(R.string.page_features_scope_request_dialog_message)) },
            confirmButton = {
                ZToolTextButton(
                    onClick = {
                        if (targetPackages.isNotEmpty()) {
                            XposedServiceBridge.requestScope(
                                targetPackages,
                                object : XposedService.OnScopeEventListener {

                                    override fun onScopeRequestApproved(packages: List<String>) {
                                        Handler(Looper.getMainLooper()).post {
                                            scopeSet = scopeSet + packages
                                        }
                                    }

                                    override fun onScopeRequestFailed(reason: String) {
                                        Handler(Looper.getMainLooper()).post {
                                            Toast.makeText(
                                                context,
                                                String.format(scopeRequestFailReason, reason),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                        scopeRequestTarget = null
                    },
                    text = stringResource(R.string.common_confirm)
                )
            },
            dismissButton = {
                ZToolTextButton(
                    onClick = { scopeRequestTarget = null },
                    text = stringResource(R.string.common_cancel),
                    isPrimary = false
                )
            }
        )
    }

    FeaturesRoute(
        items = visibleCards,
        iconCache = iconCache,
        warningMessageRes = warningMessageRes,
        missingScopeCount = missingScopeCount,
        onAddAllMissingScope = {
            if (missingScopePackages.isNotEmpty()) {
                scopeRequestTarget = ScopeRequestTarget.BatchMissing(missingScopePackages)
            }
        },
        onDismissMissingScope = {
            scopePromptRepository.dismissMissingPackages(missingScopePackages)
            dismissedMissingPackages = missingScopePackages.toSet()
        },
        onFeatureClick = { state ->
            if (state.inScope) {
                searchExpanded = false
                onFeatureDestinationSelected(state.card.destination)
            } else {
                scopeRequestTarget = ScopeRequestTarget.SingleCard(state.card)
            }
        },
        searchExpanded = searchExpanded,
        onSearchExpandedChange = { expanded ->
            searchExpanded = expanded
        },
        onOpenEntry = { entry ->
            searchExpanded = false
            val destination = entry.featureDestination
            if (destination != null) {
                onFeatureDestinationSelected(destination)
            } else {
                onOpenSearchResult(com.qimian233.ztool.search.SearchIndex.targetRoute(entry))
            }
        }
    )
}

@Composable
private fun rememberInstalledPackages(context: Context): Set<String> {
    return remember(context) {
        try {
            context.packageManager.getInstalledApplications(0)
                .mapTo(mutableSetOf()) { it.packageName }
                .minus(context.packageName)
        } catch (_: Throwable) {
            emptySet()
        }
    }
}

@Composable
private fun FeaturesRoute(
    items: List<FeatureCardState>,
    iconCache: MutableMap<String, Drawable?>,
    warningMessageRes: Int?,
    missingScopeCount: Int,
    onAddAllMissingScope: () -> Unit,
    onDismissMissingScope: () -> Unit,
    onFeatureClick: (FeatureCardState) -> Unit,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    onOpenEntry: (com.qimian233.ztool.search.SearchEntry) -> Unit
) {
    // The dim layer lives in the app shell so it can cover the navigation rail too;
    // this screen only publishes where the search bar is and how to dismiss it.
    val searchOverlay = LocalSearchOverlayState.current
    SideEffect {
        searchOverlay.visible = searchExpanded
        searchOverlay.onDismiss = { onSearchExpandedChange(false) }
    }
    DisposableEffect(searchOverlay) {
        onDispose { searchOverlay.visible = false }
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        ZToolScaffold(
            topBar = {
                ZToolTopAppBar(
                    title = stringResource(R.string.page_features_title),
                    addNavIcon = false
                )
            }
        ) { innerPadding ->
            ZToolPageSurface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                val layoutSpec = LocalZToolLayoutSpec.current
                val isCompactOrNarrow = layoutSpec.tier <= Tier.Compact
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 1280.dp)
                        .fillMaxWidth()
                        .zToolPagePadding()
                ) {
                    FeatureSearchBar(
                        visible = true,
                        expanded = searchExpanded,
                        onExpandedChange = onSearchExpandedChange,
                        onOpenEntry = onOpenEntry,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(if (layoutSpec.tier == Tier.Narrow) 12.dp else 24.dp))
                    if (warningMessageRes != null) {
                        FeatureWarningCard(message = stringResource(warningMessageRes))
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    if (missingScopeCount > 0) {
                        MissingScopeCard(
                            missingCount = missingScopeCount,
                            onAddAll = onAddAllMissingScope,
                            onDismiss = onDismissMissingScope
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    if (items.isNotEmpty()) {
                        val gridSpacing = if (layoutSpec.tier == Tier.Narrow) 12.dp else 16.dp
                        LazyVerticalGrid(
                            columns = if (isCompactOrNarrow) {
                                GridCells.Fixed(1)
                            } else {
                                GridCells.Adaptive(minSize = 300.dp)
                            },
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 32.dp),
                            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                            verticalArrangement = Arrangement.spacedBy(gridSpacing)
                        ) {
                            // Destination is the stable unique key for every card.
                            items(items = items, key = { it.card.destination }) { state ->
                                FeatureCardItem(
                                    state = state,
                                    iconCache = iconCache,
                                    onClick = { onFeatureClick(state) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureWarningCard(message: String) {
    ZToolCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = LocalZToolColorScheme.current.errorContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = ZToolIcons.Warning,
                contentDescription = null,
                tint = LocalZToolColorScheme.current.onErrorContainer
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onErrorContainer
            )
        }
    }
}

@Composable
private fun MissingScopeCard(
    missingCount: Int,
    onAddAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalZToolColorScheme.current
    val isCompactOrNarrow = LocalZToolLayoutSpec.current.tier <= Tier.Compact
    ZToolCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.secondaryContainer
    ) {
        if (isCompactOrNarrow) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = ZToolIcons.Info,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = pluralStringResource(
                            R.plurals.page_features_missing_scope_message,
                            missingCount,
                            missingCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZToolTextButton(
                        onClick = onDismiss,
                        text = stringResource(R.string.common_do_not_show_again),
                        isPrimary = false
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ZToolButton(onClick = onAddAll, isPrimary = true) {
                        Text(stringResource(R.string.page_features_missing_scope_add_all_button))
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = ZToolIcons.Info,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.page_features_missing_scope_message,
                        missingCount,
                        missingCount
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                ZToolTextButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.common_do_not_show_again),
                    isPrimary = false
                )
                Spacer(modifier = Modifier.width(8.dp))
                ZToolButton(onClick = onAddAll, isPrimary = true) {
                    Text(stringResource(R.string.page_features_missing_scope_add_all_button))
                }
            }
        }
    }
}
