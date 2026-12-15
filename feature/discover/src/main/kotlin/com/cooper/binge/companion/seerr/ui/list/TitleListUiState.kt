package com.cooper.binge.companion.seerr.ui.list

import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.seerr.SeerrError

/** One choice in the row above a list. [Today] and [ThisWeek] narrow trending in time; [All], [Movies] and [Shows] narrow a watchlist by kind. */
enum class ListChoice { Today, ThisWeek, All, Movies, Shows }

/** The row of choices above the list: [options] is empty where the server or the list has none to offer, and then no row is drawn. */
data class ListChoices(
    val options: List<ListChoice> = emptyList(),
    val selected: ListChoice? = null,
)

/** What a list screen asks its host to do. */
sealed interface TitleListEvent {
    /** A title could not be taken off the watchlist; it is back in the list. */
    data class RemoveFailed(
        val error: SeerrError,
    ) : TitleListEvent
}

/** A list someone has already made, as a plain paged grid. The choices stay in every state, so a choice that empties the list can be changed. */
sealed interface TitleListUiState {
    val choices: ListChoices

    data class Loading(
        override val choices: ListChoices,
    ) : TitleListUiState

    data class Ready(
        override val choices: ListChoices,
        val cards: List<HubCard>,
        val hasMore: Boolean,
        val appending: Boolean,
        val appendFailed: Boolean,
    ) : TitleListUiState

    data class Empty(
        override val choices: ListChoices,
    ) : TitleListUiState

    data class Error(
        override val choices: ListChoices,
        val error: SeerrError,
    ) : TitleListUiState
}
