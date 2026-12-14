package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.TitleStatusMap
import com.cooper.binge.companion.seerr.discover.overlaid
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrame
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTileLoader
import com.cooper.binge.companion.seerr.discover.sliders.SliderListState
import com.cooper.binge.companion.seerr.discover.sliders.isTileRow
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.discover.withoutOffWatchlist
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.homelab.core.presentation.hub.HubState

/** The rows a return read again and got, among the rows the loader has, in the order of the slider list; one the list no longer wants, or the loader has since, is left out. */
internal fun DiscoverHubUiState.withReturned(
    back: Map<HubRow, HubRowUi>,
    order: List<HubRow>,
): DiscoverHubUiState {
    if (this !is DiscoverHubUiState.Ready || back.isEmpty()) return this
    val shown = rows.mapTo(HashSet()) { it.row }
    val added = back.filter { (row, _) -> row in order && row !in shown }.values
    return if (added.isEmpty()) this else copy(rows = (rows + added).sortedBy { order.indexOf(it.row) })
}

internal fun HubFirstFrame.loading() = DiscoverHubUiState.Loading(heroPlace, browseAll)

internal fun toUiState(
    list: SliderListState,
    rows: HubState<HubRow, HubRowUi>,
    refreshing: Boolean,
    hero: HeroSlot?,
    browseAll: Boolean?,
    firstFrame: HubFirstFrame,
): DiscoverHubUiState =
    when (list) {
        SliderListState.Loading -> firstFrame.loading()
        is SliderListState.Failed -> DiscoverHubUiState.Error(list.error.toSeerrError())
        is SliderListState.Ready ->
            when (rows) {
                HubState.Loading -> firstFrame.loading()
                HubState.Empty -> DiscoverHubUiState.Empty
                is HubState.Failed -> DiscoverHubUiState.Error(rows.failure.toSeerrError())
                is HubState.Ready ->
                    if (browseAll == null || hero == null) {
                        firstFrame.loading()
                    } else {
                        val titles = (hero as? HeroSlot.Shown)?.titles.orEmpty()
                        DiscoverHubUiState.Ready(
                            rows.rows.flatMap { it.items },
                            rows.pending,
                            refreshing,
                            titles,
                            hero == HeroSlot.Loading || hero is HeroSlot.Shown,
                            browseAll,
                        )
                    }
            }
    }

/** The row as the screen shows it, or null when it has nothing to show. */
internal suspend fun rowUi(
    row: HubRow,
    cards: HubCardLoader,
    tiles: HubTileLoader,
): HubRowUi? =
    if (row.isTileRow()) {
        tiles.load(row).takeIf { it.isNotEmpty() }?.let { HubRowUi.Tiles(row, it) }
    } else {
        loadCards(row, cards)
    }

/** A row of posters; one that pages in place also learns, from its first page, whether its list goes on. */
private suspend fun loadCards(
    row: HubRow,
    cards: HubCardLoader,
): HubRowUi.Cards? =
    if (row.pagesInPlace()) {
        cards.loadPage(row, 1)?.takeIf { it.cards.isNotEmpty() }?.let { HubRowUi.Cards(row, it.cards, hasMore = it.hasMore) }
    } else {
        cards.load(row).takeIf { it.isNotEmpty() }?.let { HubRowUi.Cards(row, it) }
    }

/** The cards and the hero with the latest status the store holds, so a request made on a title page shows here on Back (#2354). */
internal fun DiscoverHubUiState.overlaid(held: TitleStatusMap): DiscoverHubUiState =
    if (this !is DiscoverHubUiState.Ready || held.isEmpty()) {
        this
    } else {
        copy(
            rows = rows.mapNotNull { row -> if (row is HubRowUi.Cards) row.overlaid(held) else row },
            hero = hero.map { it.overlaid(held) },
        )
    }

/** A row's cards with the latest status; a watchlist row also loses the titles taken off it, and goes when none is left. */
private fun HubRowUi.Cards.overlaid(held: TitleStatusMap): HubRowUi.Cards? {
    val cards = cards.map { it.overlaid(held) }.let { if (row is HubRow.Watchlist) it.withoutOffWatchlist(held) else it }
    return if (cards.isEmpty()) null else copy(cards = cards)
}
