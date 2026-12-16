package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvChoiceRow
import com.binge.designsystem.tv.component.TvChoiceUi
import com.binge.designsystem.tv.focus.tvEntryFocusGroup
import com.binge.designsystem.tv.nav.tvContentGutterStart
import com.binge.designsystem.tv.template.TV_DETAIL_LOADING_TITLE
import com.binge.designsystem.tv.template.TvDetailLoading
import com.binge.designsystem.tv.template.TvDetailOverview
import com.binge.designsystem.tv.template.TvDetailTab
import com.binge.designsystem.tv.template.TvExpandingSingleRow
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvTitleDetailPage
import com.binge.designsystem.tv.template.TvTitleExtras
import com.binge.designsystem.tv.template.tvDetailLoadingTabs
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val BIOGRAPHY = "biography"
private const val CREDITS = "credits"

/**
 * A person's page on the design system's detail page, the one the title page uses: the photo as the portrait beside the copy, the name and
 * the department and birthplace as its meta line, and the tabs along the foot. There is no action row, so focus rests on the tabs. Biography
 * opens the facts over the biography, and Credits the person's titles, narrowed by chips when they have both films and shows. The server gives
 * no more pictures of a person than their portrait, so there is no Gallery tab.
 *
 * A credit's card shows what its title's details carry (the rating, and the genres, runtime and synopsis the list lacked) once
 * [onNeedExtras] has had it read, which [details] holds by the card's key.
 */
@Composable
internal fun TvPersonPage(
    view: TvPersonView,
    onOpenCredit: (key: String) -> Unit,
    modifier: Modifier = Modifier,
    extras: (key: String) -> TvTitleExtras? = { null },
    onNeedExtras: (key: String) -> Unit = {},
    details: Map<String, HubTitleExtras?> = emptyMap(),
    initialExpanded: Boolean = false,
    initialTabKey: String? = null,
    initialFilter: TvCreditsFilter = TvCreditsFilter.All,
) {
    val biographyLabel = stringResource(DiscoverR.string.person_page_biography)
    val creditsLabel = stringResource(R.string.tv_person_tab_credits)
    // The chosen chip is the page's, not the tab's: folding the page or leaving the tab drops the tab's own state, and the chip should stay.
    var filterKey by rememberSaveable { mutableStateOf(initialFilter.key) }
    // The Credits tab arrives once the credits do, and is not there for a person with none; a failed read keeps it, for its Retry.
    val credits = view.credits.takeUnless { it is TvPersonCredits.Loading || (it as? TvPersonCredits.Ready)?.credits?.isEmpty() == true }
    val tabs =
        listOfNotNull(
            TvDetailTab(BIOGRAPHY, biographyLabel) { TvDetailOverview(view.detail, view.info) },
            credits?.let { credits ->
                TvDetailTab(CREDITS, creditsLabel) {
                    TvCreditsTab(credits, filterKey, { filterKey = it }, extras, onNeedExtras, details, onOpenCredit)
                }
            },
        )
    TvTitleDetailPage(
        title = view.detail,
        tabs = tabs,
        actionsFocus = remember { FocusRequester() },
        hasActions = false,
        modifier = modifier,
        initialExpanded = initialExpanded,
        initialTabKey = initialTabKey,
        loadingHasActions = false,
    ) {}
}

/** The page while the person loads: the design system's loading page over the Biography tab, which stays focusable and is the node the loaded one reuses. */
@Composable
internal fun TvPersonLoadingPage(modifier: Modifier = Modifier) {
    TvTitleDetailPage(
        title = TV_DETAIL_LOADING_TITLE,
        tabs = tvDetailLoadingTabs(BIOGRAPHY to stringResource(DiscoverR.string.person_page_biography)),
        actionsFocus = remember { FocusRequester() },
        hasActions = false,
        modifier = modifier,
        loading = TvDetailLoading,
        loadingHasActions = false,
    ) {}
}

@Composable
private fun TvCreditsTab(
    credits: TvPersonCredits,
    filterKey: String,
    onFilterChange: (String) -> Unit,
    extras: (String) -> TvTitleExtras?,
    onNeedExtras: (String) -> Unit,
    details: Map<String, HubTitleExtras?>,
    onOpenCredit: (String) -> Unit,
) {
    when (credits) {
        TvPersonCredits.Loading -> Unit
        // A failed read stands in the tab with its own Retry and keeps the profile, so the tab is never an empty, unexplained row.
        is TvPersonCredits.Failed -> TvSeerrErrorPage(credits.error, credits.onRetry, hosting = TvPageHosting.Overlay)
        is TvPersonCredits.Ready -> {
            val filters = creditsFilters(credits.credits)
            val filter = filters.firstOrNull { it.key == filterKey } ?: TvCreditsFilter.All
            val resources = LocalResources.current
            val shown =
                remember(credits, filter, resources, details) {
                    credits.credits.filter(filter::keeps).toCreditItems(resources, credits.genreNames, details)
                }
            TvCreditsList(credits, filters, filter, shown, onFilterChange, extras, onNeedExtras, onOpenCredit)
        }
    }
}

/** The cards of a credits row: the one card mapping, then filled from the details the cache holds. */
internal fun List<PersonCredit>.toCreditItems(
    resources: Resources,
    genreNames: GenreNames,
    details: Map<String, HubTitleExtras?>,
): List<TvHubItem> = map { it.toTitleCard(resources, genreNames).toHubItem(resources) }.withDetails(details)

/** The chips over one list of credits. The chips are the first stop when there are any, and Up from the list returns to the chosen one. */
@Composable
private fun TvCreditsList(
    credits: TvPersonCredits.Ready,
    filters: List<TvCreditsFilter>,
    filter: TvCreditsFilter,
    items: List<TvHubItem>,
    onFilterChange: (String) -> Unit,
    extras: (String) -> TvTitleExtras?,
    onNeedExtras: (String) -> Unit,
    onOpenCredit: (String) -> Unit,
) {
    val listEntry = remember { FocusRequester() }
    val chipsEntry = remember { FocusRequester() }
    // Saved with the page, so coming back from a credit's page lands on the list rather than the chips above it; a tab folded away loses it.
    var lastInList by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.tvEntryFocusGroup(if (filters.isEmpty() || lastInList) listEntry else chipsEntry)) {
        if (filters.isNotEmpty()) {
            TvChoiceRow(
                choices = filters.map { TvChoiceUi(it.key, it.label(credits.credits)) },
                selectedKey = filter.key,
                onSelect = onFilterChange,
                modifier =
                    Modifier
                        .focusProperties { down = listEntry }
                        .onFocusChanged { if (it.hasFocus) lastInList = false }
                        .padding(start = tvContentGutterStart(), bottom = dimensionResource(DesR.dimen.padding_s)),
                entryFocusRequester = chipsEntry,
            )
        }
        // Keyed by the filter: the row keeps its place by its own key, so each list needs its own and opens on its first credit.
        key(filter) {
            TvExpandingSingleRow(
                title = "",
                items = items,
                item = { it },
                onItemClick = { _, item -> onOpenCredit(item.key) },
                modifier = Modifier.focusRequester(listEntry).onFocusChanged { if (it.hasFocus) lastInList = true },
                extras = extras,
                onNeedExtras = onNeedExtras,
            )
        }
    }
}

@Composable
private fun TvCreditsFilter.label(credits: List<PersonCredit>): String {
    val name =
        when (this) {
            TvCreditsFilter.All -> stringResource(R.string.tv_person_filter_all)
            TvCreditsFilter.Movies -> stringResource(R.string.tv_person_movies)
            TvCreditsFilter.Series -> stringResource(R.string.tv_person_series)
        }
    return stringResource(R.string.tv_person_chip_count, name, credits.count(::keeps))
}
