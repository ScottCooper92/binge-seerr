package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.seerr.SeerrError

/** What a hub shows. */
sealed interface DiscoverHubUiState {
    /** The skeleton. It keeps the hero's place and the Browse all plate unless the cached server profile says they will not be there. */
    data class Loading(
        val heroPlace: Boolean = true,
        val browseAll: Boolean = true,
    ) : DiscoverHubUiState

    /** [pending] rows are still loading and fill in below; [refreshing] is a pull to refresh in flight. */
    data class Ready(
        val rows: List<HubRowUi>,
        val pending: Int,
        val refreshing: Boolean,
        /** The carousel above the rows; empty where the server has no trending list, it failed or has not answered yet. */
        val hero: List<HubHero> = emptyList(),
        /** Whether the hero's place is kept above the rows: while the hero loads, and with it; not once the answer is that there is none. */
        val heroPlace: Boolean = true,
        /** Whether the "Browse all" row shows: it promises filters, which the grid only has on a server that takes them. */
        val browseAll: Boolean = true,
        /** Some of what the server answers did not load because it could not be reached; what did load is kept, and a recovery reads the rest. */
        val unreachable: Boolean = false,
    ) : DiscoverHubUiState

    /** No row has anything to show: every slider is off, or the library is empty. */
    data object Empty : DiscoverHubUiState

    data class Error(
        val error: SeerrError,
    ) : DiscoverHubUiState
}

/** One row of a hub. [row] says which slider it is, so the screen can title a built-in one in the user's language. */
sealed interface HubRowUi {
    val row: HubRow

    /**
     * A row of posters. [hasMore] and [appendFailed] are for a row that pages in place ([pagesInPlace]): whether its list goes on past
     * [cards], and whether the last page asked for failed, after which it is not asked for again until the hub is refreshed.
     */
    data class Cards(
        override val row: HubRow,
        val cards: List<HubCard>,
        val hasMore: Boolean = false,
        val appendFailed: Boolean = false,
    ) : HubRowUi

    /** A row of category tiles: genres, studios or networks. */
    data class Tiles(
        override val row: HubRow,
        val tiles: List<HubTile>,
    ) : HubRowUi
}
