package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvPosterCell
import com.binge.designsystem.tv.focus.TvOverlayArrivalFocusEffect
import com.binge.designsystem.tv.template.TvFilterGridCopy
import com.binge.designsystem.tv.template.TvFilterGridPage
import com.binge.designsystem.tv.template.TvFilterPaneCopy
import com.binge.designsystem.tv.template.TvFilterSeed
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.FilterGroup
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.grid.ActiveFilterChip
import com.cooper.binge.companion.seerr.ui.grid.ChipKind
import com.cooper.binge.companion.seerr.ui.grid.DiscoverFilterSection
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.labelRes
import com.cooper.binge.companion.seerr.ui.grid.ratingLabel
import com.cooper.binge.companion.seerr.ui.grid.statusLabel
import com.cooper.binge.companion.seerr.ui.grid.summary
import com.cooper.binge.companion.seerr.ui.grid.voteLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What the grid page does with what the user does; the entry wires each to the view model. */
internal class TvDiscoverGridActions(
    val onApply: (DiscoverSort, DiscoverFilters) -> Unit,
    val onClearAll: () -> Unit,
    val onClearGroup: (FilterGroup) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpenTitle: (HubCard) -> Unit,
    val onVisitEnded: (deepestIndex: Int?) -> Unit = {},
)

/**
 * The "see all" grid on television: the design system's filter page, the pane of the order and every filter the phone's sheet offers
 * beside the server's filterable poster grid. Every pick applies at once and the grid starts again from its first page. The page claims first focus
 * for itself when it opens, since the overlay host does not move focus into a page. It draws no background: the host's surface is
 * opaque. [defaultSort] is what Clear returns the order to, and [today] is the day a release window is read against. [seed] is for a frame,
 * which draws the pane scrolled or a control focused; production leaves it empty.
 */
@Composable
internal fun TvDiscoverGridPage(
    kind: TitleKind,
    state: DiscoverGridUiState,
    defaultSort: DiscoverSort,
    actions: TvDiscoverGridActions,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    seed: TvFilterSeed = TvFilterSeed(),
    /** The page's heading where it has no filters to offer, such as the watchlist: the grid then takes the whole width under it. */
    heading: String? = null,
) {
    val controls = state.controls
    val sort = controls.sort ?: defaultSort
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val labels =
        GridCategoryLabels(
            sort = stringResource(DiscoverR.string.grid_filters_sort),
            section = { resources.getString(it.title) },
            sortName = { resources.getString(it.labelRes()) },
            matchAll = stringResource(R.string.tv_grid_match_all),
            statusName = { code -> statusLabel(code)?.let(resources::getString).orEmpty() },
        )
    val words =
        GridRangeWords(
            rating = { ratingLabel(it, locale) },
            date = { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(it) },
            minutes = { resources.getString(DiscoverR.string.grid_filter_minutes, it) },
            votes = { voteLabel(it, locale) },
        )
    val summaries = DiscoverFilterSection.entries.associateWith { it.summary(controls.filters, controls.vocabulary, today) }
    val results = state.toTvResults(actions.onLoadMore)
    val entry = remember { FocusRequester() }
    // Held back as a skeleton, the page has nothing to take focus, so the claim is made again when the pane is there.
    val shell = !controls.vocabulary.settled && state !is DiscoverGridUiState.Error
    TvOverlayArrivalFocusEffect(entry, key = shell)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .focusRequester(entry)
                .focusGroup(),
    ) {
        TvFilterGridPage(
            categories = gridCategories(kind, controls.sort, controls.filters, controls.vocabulary, labels) { summaries.getValue(it) },
            paneCopy = paneCopy(controls.chip),
            gridCopy =
                TvFilterGridCopy(
                    empty =
                        stringResource(
                            if (state.emptyIsFiltered()) DiscoverR.string.grid_empty_message else DiscoverR.string.grid_empty_plain_message,
                        ),
                    stale = stringResource(R.string.tv_grid_stale),
                    retry = stringResource(UiR.string.action_try_again),
                ),
            filterCount = controls.added.addedCount(),
            results = results,
            cell = { _, card -> card.toCell(actions.onOpenTitle) },
            listKey = controls.filters to sort,
            seed = seed,
            onClearAll = actions.onClearAll,
            onToggle = { category, value ->
                val (nextSort, nextFilters) = toggled(category, value, sort, controls.filters, kind, controls.vocabulary.defaultRegion)
                actions.onApply(nextSort, nextFilters)
            },
            onClearCategory = { category ->
                if (category == CATEGORY_SORT) {
                    actions.onApply(defaultSort, controls.filters)
                } else {
                    sectionOf(category)?.let { actions.onClearGroup(it.group) }
                }
            },
            onRetry = actions.onRetry,
            onVisitEnded = actions.onVisitEnded,
            ranges = gridRanges(controls.filters, controls.vocabulary, today, words) { actions.onApply(sort, it) },
            heading = heading,
            // The pane is drawn once, whole, when every list it is built from has settled. A first page that failed shows Try again, which
            // takes focus, and the lists settle behind it.
            loadingShell = shell,
        )
    }
}

/** A title as the grid's poster: its art and name, and OK opens it. */
private fun HubCard.toCell(onOpen: (HubCard) -> Unit): TvPosterCell =
    TvPosterCell(imageUrl = artworkUrl, title = name, onClick = { onOpen(this) })

/** What the pane says with no filter added: the list's own filter where it has one (a keyword's name, say), else that there is none. */
@Composable
private fun paneCopy(preset: ActiveFilterChip?): TvFilterPaneCopy {
    val noFilters = preset?.let { presetLine(it) } ?: stringResource(R.string.tv_grid_no_filters)
    val noneSelected = stringResource(R.string.tv_grid_none_selected)
    val clear = stringResource(DiscoverR.string.grid_filters_clear)
    val any = stringResource(DiscoverR.string.grid_filter_any)
    val excluded = stringResource(R.string.tv_grid_excluded)
    val minimum = stringResource(R.string.tv_grid_minimum)
    val maximum = stringResource(R.string.tv_grid_maximum)
    val resources = LocalResources.current
    val filterCounts = { count: Int -> resources.getQuantityString(R.plurals.tv_grid_filter_count, count, count) }
    val selectedCounts = { count: Int -> resources.getQuantityString(R.plurals.tv_grid_selected_count, count, count) }
    return remember(resources, noFilters, noneSelected, clear, any, excluded, minimum, maximum) {
        TvFilterPaneCopy(noFilters, filterCounts, noneSelected, selectedCounts, clear, any, excluded, minimum, maximum)
    }
}

/**
 * The list's own filter as one line: its kind and its name, or the kind alone for one that has no name. A studio or network is its name
 * alone, because a kind in front of a long name is what cuts the name off, and the name is the part that matters.
 */
@Composable
private fun presetLine(chip: ActiveFilterChip): String {
    val kind = stringResource(chip.kind.labelRes())
    val name = chip.label ?: return kind
    return if (chip.kind == ChipKind.Company) name else stringResource(R.string.tv_grid_preset_filter, kind, name)
}
