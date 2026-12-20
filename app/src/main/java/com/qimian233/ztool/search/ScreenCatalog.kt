package com.qimian233.ztool.search

import androidx.annotation.StringRes
import com.qimian233.ztool.R
import com.qimian233.ztool.data.features.FeatureCard
import com.qimian233.ztool.data.keys.PreferenceKey

/** Base registry for one screen's searchable setting rows, co-located with the screen UI. */
abstract class ScreenCatalog(
    val route: String,
    @param:StringRes val groupTitleRes: Int,
    @param:StringRes val groupSuffixRes: Int? = null,
    val requiresPackage: String? = null
) {
    private val _entries = ArrayList<SearchEntry>()
    private val _ids = HashSet<String>()

    /** Ordered entries declared on this screen. */
    val entries: List<SearchEntry>
        get() = _entries

    protected fun row(
        id: String,
        @StringRes titleRes: Int,
        @StringRes summaryRes: Int? = null,
        parent: SearchEntry? = null,
        @StringRes parentTitleRes: Int? = parent?.titleRes,
        parentKey: String? = parent?.id,
        parentMode: SearchParentMode = SearchParentMode.REQUIRE_ON,
        @StringRes conditionNoteRes: Int? = null,
        keywords: List<String> = emptyList(),
        prefKey: PreferenceKey<*>? = null
    ): SearchEntry {
        require(_ids.add(id)) {
            "Duplicate SearchEntry id '$id' in ScreenCatalog($route)"
        }
        return SearchEntry(
            id = id,
            route = route,
            titleRes = titleRes,
            summaryRes = summaryRes,
            keywords = keywords,
            requiresPackage = requiresPackage,
            parentTitleRes = parentTitleRes,
            parentKey = parentKey,
            parentMode = parentMode,
            conditionNoteRes = conditionNoteRes,
            isFeatureCard = false,
            featureDestination = null,
            groupTitleRes = groupTitleRes,
            groupSuffixRes = groupSuffixRes,
            prefKey = prefKey
        ).also(_entries::add)
    }

    protected fun prefRow(
        pref: PreferenceKey<*>,
        @StringRes titleRes: Int,
        @StringRes summaryRes: Int? = null,
        id: String = pref.name,
        parent: SearchEntry? = null,
        parentMode: SearchParentMode = SearchParentMode.REQUIRE_ON,
        @StringRes conditionNoteRes: Int? = null,
        keywords: List<String> = emptyList()
    ): SearchEntry = row(
        id = id,
        titleRes = titleRes,
        summaryRes = summaryRes,
        parent = parent,
        parentMode = parentMode,
        conditionNoteRes = conditionNoteRes,
        keywords = keywords,
        prefKey = pref
    )
}

/** Projects a [FeatureCard] into its corresponding Features-grid [SearchEntry]. */
internal fun FeatureCard.toSearchEntry(): SearchEntry {
    val slug = destination.route.removePrefix("feature/").replace('-', '_')
    return SearchEntry(
        id = "feature_card_$slug",
        route = destination.route,
        titleRes = nameRes,
        summaryRes = descriptionRes,
        requiresPackage = requiredPackage(),
        isFeatureCard = true,
        featureDestination = destination,
        groupTitleRes = R.string.search_group_feature_cards
    )
}
