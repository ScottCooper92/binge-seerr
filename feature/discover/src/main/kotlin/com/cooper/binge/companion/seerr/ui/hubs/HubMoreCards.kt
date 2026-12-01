package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubCardPage
import com.cooper.binge.companion.seerr.discover.sliders.HubRow

/** What a row that pages in place has gained past its first page. */
internal data class MoreCards(
    val cards: List<HubCard> = emptyList(),
    val nextPage: Int = 2,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    fun after(page: HubCardPage) = copy(cards = cards + page.cards, nextPage = nextPage + 1, hasMore = page.hasMore, loading = false)
}

/** The state with each row that has gained pages showing them. A gain is the row's as it was defined: an edited slider starts again. */
internal fun DiscoverHubUiState.withMore(more: Map<HubRow, MoreCards>): DiscoverHubUiState =
    if (this !is DiscoverHubUiState.Ready || more.isEmpty()) {
        this
    } else {
        copy(rows = rows.map { row -> if (row is HubRowUi.Cards) row.withMore(more[row.row]) else row })
    }

/** A row with the pages it has gained, each title once, as a page can repeat the one before. */
private fun HubRowUi.Cards.withMore(gained: MoreCards?): HubRowUi.Cards =
    if (gained == null) {
        this
    } else {
        copy(cards = (cards + gained.cards).distinctBy { it.kind to it.tmdbId }, hasMore = gained.hasMore, appendFailed = gained.failed)
    }
