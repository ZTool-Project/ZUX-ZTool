package com.qimian233.ztool.search

import androidx.annotation.StringRes
import com.qimian233.ztool.data.features.FeatureCatalog
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKey
import com.qimian233.ztool.screens.freeform.FreeformHubCatalog
import com.qimian233.ztool.screens.freeformbar.FreeformBarCatalog
import com.qimian233.ztool.screens.gametool.GameToolCatalog
import com.qimian233.ztool.screens.launcher.LauncherHubCatalog
import com.qimian233.ztool.screens.launcher.bigfolder.LauncherBigFolderCatalog
import com.qimian233.ztool.screens.launcher.dock.LauncherDockCatalog
import com.qimian233.ztool.screens.launcher.grid.LauncherGridCatalog
import com.qimian233.ztool.screens.launcher.icon.LauncherIconCatalog
import com.qimian233.ztool.screens.launcher.misc.LauncherMiscCatalog
import com.qimian233.ztool.screens.launcher.recents.LauncherRecentsCatalog
import com.qimian233.ztool.screens.launcher.shortcuts.LauncherShortcutsCatalog
import com.qimian233.ztool.screens.lsfdevice.DeviceServiceCatalog
import com.qimian233.ztool.screens.mobiledesktop.MobileDesktopCatalog
import com.qimian233.ztool.screens.ota.OtaCatalog
import com.qimian233.ztool.screens.packageinstaller.PackageInstallerCatalog
import com.qimian233.ztool.screens.pp.ZuiPerformanceCatalog
import com.qimian233.ztool.screens.resolver.ResolverMenuCatalog
import com.qimian233.ztool.screens.safecenter.SafeCenterCatalog
import com.qimian233.ztool.screens.sogouime.SogouImeCatalog
import com.qimian233.ztool.screens.systemframework.FrameworkCatalog
import com.qimian233.ztool.screens.systemui.SystemUiHubCatalog
import com.qimian233.ztool.screens.systemui.animation.AnimationWallpaperCatalog
import com.qimian233.ztool.screens.systemui.controlcenter.ControlCenterCatalog
import com.qimian233.ztool.screens.systemui.controlcenter.portrait.ControlCenterPortraitCatalog
import com.qimian233.ztool.screens.systemui.controlcenter.tiles.ControlCenterTilesCatalog
import com.qimian233.ztool.screens.systemui.lockscreen.LockScreenCatalog
import com.qimian233.ztool.screens.systemui.misc.SystemUiMiscCatalog
import com.qimian233.ztool.screens.systemui.statusbar.StatusBarCatalog
import com.qimian233.ztool.screens.tbengine.TbEngineCatalog
import com.qimian233.ztool.screens.ztoolsettings.AppSettingsCatalog
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAboutCatalog
import com.qimian233.ztool.screens.ztoolsettings.about.SettingsAcknowledgementsCatalog
import com.qimian233.ztool.screens.ztoolsettings.advanced.SettingsAdvancedCatalog
import com.qimian233.ztool.screens.ztoolsettings.misc.SettingsMiscCatalog
import com.qimian233.ztool.screens.zuisetting.AboutDeviceInfoCatalog
import com.qimian233.ztool.screens.zuisetting.FontManagerCatalog
import com.qimian233.ztool.screens.zuisetting.ZuiSettingsDetailCatalog
import com.qimian233.ztool.screens.zuiui.ZuiUiComponentsCatalog
import com.qimian233.ztool.ui.components.theme.ThemeSettingsCatalog
import com.qimian233.ztool.ui.components.SearchHighlightIndexBridge
import java.net.URLEncoder

/** The required state of a searchable row's parent switch. */
enum class SearchParentMode { REQUIRE_ON, REQUIRE_OFF }

/** A searchable destination with a stable id, navigation route, and optional [PreferenceKey]. */
data class SearchEntry(
    val id: String,
    val route: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val summaryRes: Int? = null,
    /** Extra literal match terms (both languages welcome), e.g. English aliases. */
    val keywords: List<String> = emptyList(),
    /** Hide the entry when this package is not installed. Null = always visible. */
    val requiresPackage: String? = null,
    /** Title of the switch this row depends on, for the "requires …" annotation. */
    @param:StringRes val parentTitleRes: Int? = null,
    /** SearchEntry id of that parent switch; drives the highlight fallback. */
    val parentKey: String? = null,
    val parentMode: SearchParentMode = SearchParentMode.REQUIRE_ON,
    /** Free-form visibility note (e.g. style-gated theme rows). */
    @param:StringRes val conditionNoteRes: Int? = null,
    /** True for the Features-route cards; they navigate via the Features tab. */
    val isFeatureCard: Boolean = false,
    val featureDestination: FeatureDestination? = null,
    @param:StringRes val groupTitleRes: Int,
    @param:StringRes val groupSuffixRes: Int? = null,
    /** Backing preference key when this row directly controls a registered setting. */
    val prefKey: PreferenceKey<*>? = null
)

/** Central search index aggregating [FeatureCatalog] cards and co-located [ScreenCatalog]s. */
// See docs/hook/add_frontend_item.md for index and highlight contracts.
object SearchIndex {

    internal val catalogs: List<ScreenCatalog> = listOf(
        SystemUiHubCatalog,
        StatusBarCatalog,
        LockScreenCatalog,
        ControlCenterCatalog,
        ControlCenterTilesCatalog,
        ControlCenterPortraitCatalog,
        AnimationWallpaperCatalog,
        SystemUiMiscCatalog,
        FrameworkCatalog,
        ZuiSettingsDetailCatalog,
        FontManagerCatalog,
        AboutDeviceInfoCatalog,
        GameToolCatalog,
        OtaCatalog,
        TbEngineCatalog,
        PackageInstallerCatalog,
        LauncherHubCatalog,
        LauncherGridCatalog,
        LauncherIconCatalog,
        LauncherBigFolderCatalog,
        LauncherDockCatalog,
        LauncherRecentsCatalog,
        LauncherShortcutsCatalog,
        LauncherMiscCatalog,
        MobileDesktopCatalog,
        SafeCenterCatalog,
        ZuiPerformanceCatalog,
        SogouImeCatalog,
        DeviceServiceCatalog,
        FreeformBarCatalog,
        ZuiUiComponentsCatalog,
        FreeformHubCatalog,
        ResolverMenuCatalog,
        AppSettingsCatalog,
        ThemeSettingsCatalog,
        SettingsAdvancedCatalog,
        SettingsMiscCatalog,
        SettingsAboutCatalog,
        SettingsAcknowledgementsCatalog
    )

    val all: List<SearchEntry> by lazy {
        buildList {
            FeatureCatalog.cards.forEach { add(it.toSearchEntry()) }
            catalogs.forEach { addAll(it.entries) }
        }
    }

    private val byIdMap: Map<String, SearchEntry> by lazy {
        val map = LinkedHashMap<String, SearchEntry>(all.size)
        for (entry in all) {
            val previous = map.put(entry.id, entry)
            require(previous == null) {
                "Duplicate SearchEntry id '${entry.id}' across '${previous?.route}' and '${entry.route}'"
            }
        }
        map
    }

    fun byId(id: String): SearchEntry? = byIdMap[id]

    /** Returns the destination route with a highlight target for setting rows. */
    fun targetRoute(entry: SearchEntry): String {
        if (entry.isFeatureCard) return entry.route
        return "${entry.route}?target=${URLEncoder.encode(entry.id, "UTF-8")}"
    }

    init {
        SearchHighlightIndexBridge.parentKeyOf = { id -> byId(id)?.parentKey }
        SearchHighlightIndexBridge.routeOfId = { id -> byId(id)?.route }
    }
}
