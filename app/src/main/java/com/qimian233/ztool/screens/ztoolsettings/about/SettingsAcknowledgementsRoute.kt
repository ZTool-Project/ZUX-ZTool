package com.qimian233.ztool.screens.ztoolsettings.about

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightContainerMarker
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.ZToolPageSurface
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingLeadingAvatar
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog

/** Searchable setting rows for this screen. */
internal object SettingsAcknowledgementsCatalog : ScreenCatalog(
    route = HiddenRoute.SETTINGS_ACKNOWLEDGEMENTS,
    groupTitleRes = R.string.page_settings_about_acknowledgements_title
) {
    val UNFUCK_ZUI = row(
        id = "about_credit_unfuck_zui",
        titleRes = R.string.page_settings_credits_unfuck_zui,
        summaryRes = R.string.page_settings_about_unfuckzui_summary
    )
    val ZUXOS_PLUS = row(
        id = "about_credit_zuxos_plus",
        titleRes = R.string.page_settings_credits_zuxos_plus,
        summaryRes = R.string.page_settings_about_zuxos_plus_summary
    )
    val ZUOMENGSHU = row(
        id = "about_credit_zuomengshu",
        titleRes = R.string.page_settings_credits_zuomengshu,
        summaryRes = R.string.page_settings_about_zuomengshu_summary
    )
}

private data class OpenSourceProject(
    @StringRes val nameRes: Int,
    @StringRes val licenseRes: Int,
    @StringRes val summaryRes: Int,
    val url: String
)

private const val UNFUCK_ZUI_URL = "https://github.com/dantmnf/UnfuckZUI"
private const val ZUXOS_PLUS_URL = "https://github.com/morannlx/me.inkdye.zuxos"
private const val ZUOMENGSHU_URL = "https://www.coolapk.com/u/2451811"

// hunshcn/gh-proxy is the upstream project; gh-proxy.com is one of its deployments.
private const val GH_PROXY_URL = "https://github.com/hunshcn/gh-proxy"

// xygengcn/koa-api is the upstream project; api.xygeng.cn/one is its deployment and the default
// lock-screen quote API, so the credited source is the repository rather than the API domain.
private const val KOA_API_URL = "https://github.com/xygengcn/koa-api"

private val openSourceProjects = listOf(
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_androidx_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_androidx_summary,
        url = "https://github.com/androidx/androidx"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_kotlin_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_kotlin_summary,
        url = "https://github.com/JetBrains/kotlin"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_miuix_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_miuix_summary,
        url = "https://github.com/YuKongA/miuix"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_material_color_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_material_color_summary,
        url = "https://github.com/material-foundation/material-color-utilities"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_libxposed_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_libxposed_summary,
        url = "https://github.com/libxposed/api"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_dexkit_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_dexkit_summary,
        url = "https://github.com/LuckyPray/DexKit"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_gson_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_gson_summary,
        url = "https://github.com/google/gson"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_commonmark_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_bsd_2_clause,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_commonmark_summary,
        url = "https://github.com/commonmark/commonmark-java"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_lunar_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_mit,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_lunar_summary,
        url = "https://github.com/6tail/lunar-java"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_tinypinyin_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_tinypinyin_summary,
        url = "https://github.com/promeg/TinyPinyin"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_hidden_api_bypass_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_hidden_api_bypass_summary,
        url = "https://github.com/LSPosed/AndroidHiddenApiBypass"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_gh_proxy_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_mit,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_gh_proxy_summary,
        url = GH_PROXY_URL
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_koa_api_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_isc,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_koa_api_summary,
        url = KOA_API_URL
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_leakcanary_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_apache_2_0,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_leakcanary_summary,
        url = "https://github.com/square/leakcanary"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_blockzone_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_ofl_1_1,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_blockzone_summary,
        url = "https://github.com/ansilove/BlockZone"
    ),
    OpenSourceProject(
        nameRes = R.string.page_settings_about_acknowledgements_oss_fusion_pixel_name,
        licenseRes = R.string.page_settings_about_acknowledgements_license_ofl_1_1,
        summaryRes = R.string.page_settings_about_acknowledgements_oss_fusion_pixel_summary,
        url = "https://github.com/TakWolf/fusion-pixel-font"
    )
)

@Composable
fun SettingsAcknowledgementsRoute(
    onBack: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        SettingsAcknowledgementsScreen(
            scrollState = scrollState,
            highlightRegistry = highlightRegistry,
            onBack = onBack,
            onOpenUrl = { url -> openExternalLink(context, url) }
        )
    }
}

@Composable
private fun SettingsAcknowledgementsScreen(
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = stringResource(R.string.page_settings_about_acknowledgements_title),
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
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .zToolContentWidthCap()
                    .verticalScroll(scrollState)
                    .zToolPagePadding()
            ) {
                HighlightContainerMarker(registry = highlightRegistry)
                Spacer(modifier = Modifier.height(24.dp))
                AboutSectionCard(
                    title = stringResource(R.string.page_settings_about_acknowledgements_special_thanks_title),
                    itemCount = 3
                ) { getModifier ->
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_credits_unfuck_zui),
                        summary = stringResource(R.string.page_settings_about_unfuckzui_summary),
                        trailingLabel = stringResource(R.string.page_settings_about_acknowledgements_license_apache_2_0),
                        onClick = { onOpenUrl(UNFUCK_ZUI_URL) },
                        highlightKey = SettingsAcknowledgementsCatalog.UNFUCK_ZUI.id,
                        modifier = getModifier(0)
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_credits_zuxos_plus),
                        summary = stringResource(R.string.page_settings_about_zuxos_plus_summary),
                        trailingLabel = stringResource(R.string.page_settings_about_acknowledgements_license_unstated_label),
                        onClick = { onOpenUrl(ZUXOS_PLUS_URL) },
                        highlightKey = SettingsAcknowledgementsCatalog.ZUXOS_PLUS.id,
                        modifier = getModifier(1)
                    )
                    AboutActionRow(
                        title = stringResource(R.string.page_settings_credits_zuomengshu),
                        summary = stringResource(R.string.page_settings_about_zuomengshu_summary),
                        trailingLabel = stringResource(R.string.page_settings_about_social_coolapk_label),
                        leadingContent = { ZToolSettingLeadingAvatar(R.drawable.about_avatar_zuomengshu) },
                        onClick = { onOpenUrl(ZUOMENGSHU_URL) },
                        highlightKey = SettingsAcknowledgementsCatalog.ZUOMENGSHU.id,
                        modifier = getModifier(2)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                AboutSectionCard(
                    title = stringResource(R.string.page_settings_about_acknowledgements_open_source_title),
                    itemCount = openSourceProjects.size
                ) { getModifier ->
                    openSourceProjects.forEachIndexed { index, project ->
                        AboutActionRow(
                            title = stringResource(project.nameRes),
                            summary = stringResource(project.summaryRes),
                            trailingLabel = stringResource(project.licenseRes),
                            onClick = { onOpenUrl(project.url) },
                            modifier = getModifier(index)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
