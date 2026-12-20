package com.qimian233.ztool.screens.ztoolsettings.about

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import com.qimian233.ztool.BuildConfig
import com.qimian233.ztool.MainActivity
import com.qimian233.ztool.ModuleActivationProbe
import com.qimian233.ztool.R
import com.qimian233.ztool.data.home.AgreementRepository
import com.qimian233.ztool.data.home.HomeRepository
import com.qimian233.ztool.data.home.HomeTipRepository
import com.qimian233.ztool.data.home.ZToolSource
import com.qimian233.ztool.screens.home.HomeViewModelFactory
import com.qimian233.ztool.ui.components.BiosDoubleBorderBox
import com.qimian233.ztool.ui.components.ExpressiveSectionItems
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightContainerMarker
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.HighlightableSettingRow
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.ZListItem
import com.qimian233.ztool.ui.components.ZToolCard
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingItem
import com.qimian233.ztool.ui.components.ZToolSettingLeadingAvatar
import com.qimian233.ztool.ui.components.ZToolSettingLeadingIcon
import com.qimian233.ztool.ui.components.ZToolSettingsSectionHeader
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.firstrun.AgreementContentCard
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.expressiveListShapes
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalUseAlternativeIcon
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.appLogoRes
import com.qimian233.ztool.viewmodel.HomeViewModel
import com.qimian233.ztool.viewmodel.UpdateInfo
import com.qimian233.ztool.viewmodel.rememberSettingsViewModel
import com.qimian233.ztool.search.ScreenCatalog

/** Searchable setting rows for this screen. */
internal object SettingsAboutCatalog : ScreenCatalog(
    route = SettingsAboutRouteName,
    groupTitleRes = R.string.page_settings_about_ztool_title
) {
    val DEV_QIMIAN233 = row(
        id = "about_dev_qimian233",
        titleRes = R.string.about_dev_qimian233,
        summaryRes = R.string.page_settings_about_qimian233_summary
    )
    val DEV_WASD_DESTROY = row(
        id = "about_dev_wasd_destroy",
        titleRes = R.string.about_dev_wasd_destroy,
        summaryRes = R.string.page_settings_about_wasd_destroy_summary
    )
    val DEV_LINGJI2233 = row(
        id = "about_dev_lingji2233",
        titleRes = R.string.about_dev_lingji2233,
        summaryRes = R.string.page_settings_about_lingji2233_summary
    )
    val DEV_UUUDDDDL = row(
        id = "about_dev_uuuddddl",
        titleRes = R.string.about_dev_uuuddddl,
        summaryRes = R.string.page_settings_about_uuuddddl_summary
    )
    val ACKNOWLEDGEMENTS = row(
        id = "about_acknowledgements",
        titleRes = R.string.page_settings_about_acknowledgements_title,
        summaryRes = R.string.page_settings_about_acknowledgements_entry_summary
    )
    val VIEW_SOURCE = row(
        id = "about_view_source",
        titleRes = R.string.page_settings_about_view_source_title
    )
    val VIEW_ISSUES = row(
        id = "about_view_issues",
        titleRes = R.string.page_settings_about_view_issues_title,
        summaryRes = R.string.page_settings_about_view_issues_summary
    )
    val USER_AGREEMENT = row(
        id = "about_user_agreement",
        titleRes = R.string.page_settings_about_user_agreement_title,
        summaryRes = R.string.page_settings_about_user_agreement_summary
    )
    val PRIVACY_POLICY = row(
        id = "about_privacy_policy",
        titleRes = R.string.page_settings_about_privacy_policy_title,
        summaryRes = R.string.page_settings_about_privacy_policy_summary
    )
    val PRERELEASE_UPDATE = row(
        id = "about_prerelease_update",
        titleRes = R.string.page_settings_about_prerelease_update_title,
        summaryRes = R.string.page_settings_about_prerelease_update_summary
    )
    val CHECK_UPDATE = row(
        id = "about_check_update",
        titleRes = R.string.page_settings_about_app_update_title,
        summaryRes = R.string.page_settings_about_app_update_placeholder_summary
    )
    val CHANGELOG = row(
        id = "about_changelog",
        titleRes = R.string.page_settings_about_changelog_title,
        summaryRes = R.string.page_settings_about_changelog_summary
    )
}

@Composable
fun SettingsAboutRoute(
    onBack: () -> Unit,
    onOpenAcknowledgements: () -> Unit,
    onOpenChangelog: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val homeViewModel = remember(activity) {
        val repository = HomeRepository(
            context = context.applicationContext,
            moduleActiveChecker = ModuleActivationProbe::isModuleActive
        )
        ViewModelProvider(
            activity,
            HomeViewModelFactory(
                repository = repository,
                tipRepository = HomeTipRepository()
            )
        )[HomeViewModel::class.java]
    }
    val homeState by homeViewModel.uiState.collectAsState()
    val settingsViewModel = rememberSettingsViewModel(activity)
    val settingsState by settingsViewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    LaunchedEffect(Unit) {
        homeViewModel.checkAppUpdate()
    }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SettingsAboutScreen(
            onBack = onBack,
            scrollState = scrollState,
            highlightRegistry = highlightRegistry,
            onOpenGithub = { openExternalLink(context, ZToolSource.GITHUB_URL) },
            onOpenGithubIssues = { openExternalLink(context, "${ZToolSource.GITHUB_URL}/issues") },
            onOpenAcknowledgements = onOpenAcknowledgements,
            onOpenChangelog = onOpenChangelog,
            onOpenSocialLink = { link ->
                openExternalLink(
                    context = context,
                    link = link.url,
                    shouldDeterminePackage = link.packageName != null,
                    packageName = link.packageName.orEmpty()
                )
            },
            onCheckUpdate = { homeViewModel.checkAppUpdate(force = true) },
            isCheckingUpdate = homeState.isCheckingAppUpdate,
            updateCheckCompleted = homeState.updateCheckCompleted,
            updateCheckError = homeState.updateCheckError,
            updateInfo = homeState.updateInfo,
            isPrereleaseUpdateEnabled = homeState.isPrereleaseUpdateEnabled,
            onTogglePrereleaseUpdate = { homeViewModel.setPrereleaseUpdateEnabled(it) },
            onOpenUpdate = { url -> openExternalLink(context, url) },
            isBiosStyleUnlocked = settingsState.isBiosStyleUnlocked,
            onUnlockBiosStyle = settingsViewModel::unlockBiosStyle
        )
    }
}

@Composable
private fun SettingsAboutScreen(
    scrollState: androidx.compose.foundation.ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
    onBack: () -> Unit,
    onOpenGithub: () -> Unit,
    onOpenGithubIssues: () -> Unit,
    onOpenAcknowledgements: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenSocialLink: (DeveloperSocialLink) -> Unit,
    onCheckUpdate: () -> Unit,
    isCheckingUpdate: Boolean,
    updateCheckCompleted: Boolean,
    updateCheckError: String?,
    updateInfo: UpdateInfo?,
    isPrereleaseUpdateEnabled: Boolean,
    onTogglePrereleaseUpdate: (Boolean) -> Unit,
    onOpenUpdate: (String) -> Unit,
    isBiosStyleUnlocked: Boolean,
    onUnlockBiosStyle: () -> Unit
) {
    val context = LocalContext.current
    val unknownString = stringResource(R.string.common_unknown)
    val versionName = remember(context) {
        runCatching {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName.orEmpty()
        }.getOrDefault(unknownString)
    }
    val commitCount = BuildConfig.GIT_COMMIT_COUNT
    val commitHash = BuildConfig.GIT_COMMIT_HASH
    val updateSummary = when {
        isCheckingUpdate -> stringResource(R.string.common_loading)
        updateInfo != null -> stringResource(
            R.string.page_settings_update_available_version_format,
            updateInfo.versionName,
            updateInfo.versionCode
        )
        updateCheckError != null -> stringResource(
            R.string.page_settings_about_app_update_failed_summary,
            updateCheckError
        )
        updateCheckCompleted -> stringResource(R.string.page_settings_about_app_update_latest_summary)
        else -> stringResource(R.string.page_settings_about_app_update_placeholder_summary)
    }
    val updateRowClick = {
        val available = updateInfo
        if (available != null) {
            onOpenUpdate(available.downloadUrl)
        } else {
            onCheckUpdate()
        }
    }
    val agreementRepository = remember(context) { AgreementRepository(context) }
    val agreementMarkdown = remember(agreementRepository) {
        agreementRepository.loadAgreementMarkdown()
    }
    val privacyPolicyMarkdown = remember(agreementRepository) {
        agreementRepository.loadPrivacyPolicyMarkdown()
    }
    var showAgreementDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var selectedDeveloper by remember { mutableStateOf<DeveloperProfile?>(null) }

    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = stringResource(R.string.page_settings_about_ztool_title),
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
            val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .zToolContentWidthCap()
                    .verticalScroll(scrollState)
                    .zToolPagePadding()
            ) {
                HighlightContainerMarker(registry = highlightRegistry)
                Spacer(modifier = Modifier.height(if (isNarrow) 8.dp else 24.dp))
                AboutHeaderCard(
                    versionName = versionName,
                    commitCount = commitCount,
                    commitHash = commitHash,
                    isBiosStyleUnlocked = isBiosStyleUnlocked,
                    onUnlockBiosStyle = onUnlockBiosStyle
                )
                Spacer(modifier = Modifier.height(16.dp))
                AboutSectionCard(stringResource(R.string.page_settings_about_developers_title), DEVELOPER_PROFILES.size) { getModifier ->
                    DEVELOPER_PROFILES.forEachIndexed { index, profile ->
                        AboutActionRow(
                            title = stringResource(profile.nameRes),
                            summary = stringResource(profile.roleRes),
                            onClick = { selectedDeveloper = profile },
                            highlightKey = profile.highlightKey,
                            modifier = getModifier(index),
                            leadingContent = { ZToolSettingLeadingAvatar(profile.avatarRes) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                AboutSectionCard(stringResource(R.string.page_settings_about_project_info_title), 6) { getModifier ->
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_view_source_title),
                        summary = null,
                        onClick = onOpenGithub,
                        highlightKey = SettingsAboutCatalog.VIEW_SOURCE.id,
                        modifier = getModifier(0),
                        icon = ZToolIcons.Code
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_view_issues_title),
                        summary = stringResource(R.string.page_settings_about_view_issues_summary),
                        onClick = onOpenGithubIssues,
                        highlightKey = SettingsAboutCatalog.VIEW_ISSUES.id,
                        modifier = getModifier(1),
                        icon = ZToolIcons.BugReport
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_license_title),
                        summary = stringResource(R.string.page_settings_about_license_summary),
                        onClick = {
                            openExternalLink(
                                context,
                                "${ZToolSource.GITHUB_URL}/blob/master/LICENSE"
                            )
                        },
                        modifier = getModifier(2),
                        icon = ZToolIcons.Gavel
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_acknowledgements_title),
                        summary = stringResource(R.string.page_settings_about_acknowledgements_entry_summary),
                        onClick = onOpenAcknowledgements,
                        highlightKey = SettingsAboutCatalog.ACKNOWLEDGEMENTS.id,
                        modifier = getModifier(3),
                        icon = ZToolIcons.Favorite
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_user_agreement_title),
                        summary = stringResource(R.string.page_settings_about_user_agreement_summary),
                        onClick = { showAgreementDialog = true },
                        highlightKey = SettingsAboutCatalog.USER_AGREEMENT.id,
                        modifier = getModifier(4),
                        icon = ZToolIcons.Article
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_privacy_policy_title),
                        summary = stringResource(R.string.page_settings_about_privacy_policy_summary),
                        onClick = { showPrivacyPolicyDialog = true },
                        highlightKey = SettingsAboutCatalog.PRIVACY_POLICY.id,
                        modifier = getModifier(5),
                        icon = ZToolIcons.Security
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                AboutSectionCard(stringResource(R.string.page_settings_about_app_update_section_title), 3) { getModifier ->
                    AboutSwitchRow(
                        title = stringResource(R.string.page_settings_about_prerelease_update_title),
                        summary = stringResource(R.string.page_settings_about_prerelease_update_summary),
                        checked = isPrereleaseUpdateEnabled,
                        onCheckedChange = onTogglePrereleaseUpdate,
                        highlightKey = SettingsAboutCatalog.PRERELEASE_UPDATE.id,
                        modifier = getModifier(0),
                        icon = ZToolIcons.Science
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_app_update_title),
                        summary = updateSummary,
                        onClick = updateRowClick,
                        highlightKey = SettingsAboutCatalog.CHECK_UPDATE.id,
                        modifier = getModifier(1),
                        icon = ZToolIcons.SystemUpdate,
                        showTrailingArrow = true
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_about_changelog_title),
                        summary = stringResource(R.string.page_settings_about_changelog_summary),
                        onClick = onOpenChangelog,
                        highlightKey = SettingsAboutCatalog.CHANGELOG.id,
                        modifier = getModifier(2),
                        icon = ZToolIcons.History
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showAgreementDialog) {
        ZToolDialog(
            onDismissRequest = { showAgreementDialog = false },
            title = { Text(stringResource(R.string.page_settings_about_user_agreement_title)) },
            text = {
                AgreementContentCard(markdownText = agreementMarkdown)
            },
            confirmButton = {
                ZToolTextButton(
                    text = stringResource(R.string.settings_close_button),
                    onClick = { showAgreementDialog = false }
                )
            }
        )
    }

    if (showPrivacyPolicyDialog) {
        ZToolDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            title = { Text(stringResource(R.string.page_settings_about_privacy_policy_title)) },
            text = {
                AgreementContentCard(markdownText = privacyPolicyMarkdown)
            },
            confirmButton = {
                ZToolTextButton(
                    text = stringResource(R.string.settings_close_button),
                    onClick = { showPrivacyPolicyDialog = false }
                )
            }
        )
    }

    selectedDeveloper?.let { profile ->
        DeveloperProfileDialog(
            profile = profile,
            onDismissRequest = { selectedDeveloper = null },
            onOpenSocialLink = { link ->
                selectedDeveloper = null
                onOpenSocialLink(link)
            }
        )
    }
}

internal const val SettingsAboutRouteName = "SettingsAbout"

private const val BIOS_UNLOCK_TAP_TARGET = 7
private const val BIOS_UNLOCK_PROGRESS_START = 4
private const val BIOS_UNLOCK_TAP_WINDOW_MS = 1500L

@Composable
private fun AboutHeaderCard(
    versionName: String,
    @Suppress("SameParameterValue") commitCount: Int,
    @Suppress("SameParameterValue") commitHash: String,
    isBiosStyleUnlocked: Boolean,
    onUnlockBiosStyle: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var activeToast by remember { mutableStateOf<Toast?>(null) }

    fun showSingleToast(text: String, duration: Int = Toast.LENGTH_SHORT) {
        activeToast?.cancel()
        activeToast = Toast.makeText(context, text, duration).also { it.show() }
    }

    AboutSectionContainer {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                bitmap = ImageBitmap.imageResource(
                    appLogoRes(LocalUseAlternativeIcon.current)
                ),
                contentDescription = stringResource(R.string.common_splash_logo_description),
                modifier = Modifier.height(88.dp)
            )
            Text(
                text = stringResource(R.string.page_settings_app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = LocalZToolColorScheme.current.onSurface
            )
            Text(
                text = "$versionName - $commitCount - $commitHash",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalZToolColorScheme.current.onSurfaceVariant,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    val now = System.currentTimeMillis()
                    tapCount = if (now - lastTapMs <= BIOS_UNLOCK_TAP_WINDOW_MS) {
                        tapCount + 1
                    } else {
                        1
                    }
                    lastTapMs = now
                    if (isBiosStyleUnlocked) {
                        if (tapCount >= BIOS_UNLOCK_TAP_TARGET) {
                            tapCount = 0
                            showSingleToast(
                                resources.getString(R.string.page_settings_about_bios_already_unlocked_message)
                            )
                        }
                    } else if (tapCount >= BIOS_UNLOCK_TAP_TARGET) {
                        tapCount = 0
                        onUnlockBiosStyle()
                        showSingleToast(
                            resources.getString(R.string.page_settings_about_bios_unlocked_message),
                            Toast.LENGTH_LONG
                        )
                    } else if (tapCount >= BIOS_UNLOCK_PROGRESS_START) {
                        val remaining = BIOS_UNLOCK_TAP_TARGET - tapCount
                        showSingleToast(
                            resources.getQuantityString(
                                R.plurals.page_settings_about_bios_unlock_progress_message,
                                remaining,
                                remaining
                            )
                        )
                    }
                }
            )
            Text(
                text = stringResource(R.string.common_splash_slogan),
                style = MaterialTheme.typography.bodyLarge,
                color = LocalZToolColorScheme.current.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AboutSectionContainer(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            ZToolSettingsSectionHeader(title = title)
        }
        ZToolCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
internal fun AboutSectionCard(
    title: String,
    @Suppress("SameParameterValue") itemCount: Int,
    content: @Composable ColumnScope.(getModifier: (Int) -> Modifier) -> Unit
) {
    val style = LocalZToolThemeSpec.current.style
    if (style == FrontendStyle.Bios) {
        BiosDoubleBorderBox(
            modifier = Modifier.fillMaxWidth(),
            title = title,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ExpressiveSectionItems(count = itemCount, content = content)
            }
        }
        return
    }
    val isExpressive = style == FrontendStyle.Material3Expressive
    Column(modifier = Modifier.fillMaxWidth()) {
        ZToolSettingsSectionHeader(title = title)
        if (isExpressive) {
            ExpressiveSectionItems(count = itemCount, content = content)
        } else {
            ZToolCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    ExpressiveSectionItems(count = itemCount, content = content)
                }
            }
        }
    }
}

@Composable
private fun resolveAboutHighlightShape(modifier: Modifier): Shape? =
    when (LocalZToolThemeSpec.current.style) {
        FrontendStyle.Material3Expressive -> expressiveListShapes(modifier).shape
        FrontendStyle.Bios -> RectangleShape
        FrontendStyle.Miuix -> null
    }

@Composable
internal fun AboutActionRow(
    title: String,
    summary: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    showTrailingArrow: Boolean = true,
    trailingLabel: String? = null,
    highlightKey: String? = null
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val rowKey = highlightKey ?: title
        val displayTitle = if (trailingLabel != null) "$title [$trailingLabel]" else title
        HighlightableSettingRow(
            highlightKey = highlightKey,
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            ZToolSettingItem(
                item = if (showTrailingArrow) {
                    SettingItem.Entry(
                        key = rowKey,
                        title = displayTitle,
                        summary = summary,
                        onClick = { onClick?.invoke() },
                        enabled = onClick != null
                    )
                } else {
                    SettingItem.Action(
                        key = rowKey,
                        title = displayTitle,
                        summary = summary,
                        onClick = { onClick?.invoke() },
                        enabled = onClick != null
                    )
                },
                modifier = modifier
            )
        }
        return
    }

    HighlightableSettingRow(
        highlightKey = highlightKey,
        shape = resolveAboutHighlightShape(modifier),
        modifier = Modifier.fillMaxWidth()
    ) {
        ZListItem(
            title = title,
            summary = summary,
            onClick = onClick,
            modifier = modifier,
            leadingContent = if (leadingContent != null) {
                { leadingContent() }
            } else if (icon != null && LocalZToolLayoutSpec.current.showLeadingIcon) {
                { ZToolSettingLeadingIcon(icon = icon) }
            } else {
                null
            },
            trailingContent = if (showTrailingArrow || trailingLabel != null) {
                {
                    if (trailingLabel != null) {
                        Text(
                            text = trailingLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                        if (showTrailingArrow) {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                    if (showTrailingArrow) {
                        Icon(
                            imageVector = ZToolIcons.ArrowForward,
                            contentDescription = null,
                            tint = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                }
            } else null
        )
    }
}

@Composable
private fun AboutSwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    highlightKey: String? = null
) {
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        val rowKey = highlightKey ?: title
        HighlightableSettingRow(
            highlightKey = highlightKey,
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            ZToolSettingItem(
                item = SettingItem.Switch(
                    key = rowKey,
                    title = title,
                    summary = summary,
                    checked = checked,
                    onCheckedChange = onCheckedChange
                ),
                modifier = modifier
            )
        }
        return
    }

    HighlightableSettingRow(
        highlightKey = highlightKey,
        shape = resolveAboutHighlightShape(modifier),
        modifier = Modifier.fillMaxWidth()
    ) {
        ZToolSwitchRow(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            icon = icon
        )
    }
}

internal fun openExternalLink(
    context: Context,
    link: String,
    shouldDeterminePackage: Boolean = false,
    packageName: String = ""
) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, link.toUri()).apply {
                if (shouldDeterminePackage) setPackage(packageName)
            }
        )
    } catch (_: Exception) {
        Toast.makeText(context, context.getString(R.string.common_open_web_link_failed), Toast.LENGTH_SHORT).show()
    }
}
