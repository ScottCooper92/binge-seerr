package com.cooper.binge.companion.seerr.ui.list

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.seerr.SeerrError

private fun card(
    id: Int,
    name: String,
    availability: TitleAvailability,
    kind: TitleKind = TitleKind.Movie,
    rating: Float? = null,
) = HubCard(kind, id, name, "2021", null, availability, "https://server.example/title/$id", rating)

private const val LONG_NAME = "The Extraordinarily Long and Winding Chronicle of a Very Patient Lighthouse Keeper"

/** Every status, and one name long enough to wrap at the largest font scale. */
private fun cards(kind: TitleKind = TitleKind.Movie): List<HubCard> =
    listOf(
        card(1, "Big Buck Bunny", TitleAvailability.Available, kind, 7.9f),
        card(2, LONG_NAME, TitleAvailability.PartiallyAvailable, kind, 8.4f),
        card(3, "Sintel", TitleAvailability.Pending, kind, 7.4f),
        card(4, "Tears of Steel", TitleAvailability.Processing, kind),
        card(5, "Metropolis", TitleAvailability.Blocklisted, kind, 8.1f),
        card(6, "Nosferatu", TitleAvailability.None, kind),
        card(7, "Parasite", TitleAvailability.None, kind, 8.5f),
        card(8, "Spirited Away", TitleAvailability.Available, kind),
    )

private val TRENDING = ListChoices(listOf(ListChoice.Today, ListChoice.ThisWeek), ListChoice.Today)
private val WATCHLIST = ListChoices(listOf(ListChoice.All, ListChoice.Movies, ListChoice.Shows), ListChoice.All)

internal fun trendingState() = TitleListUiState.Ready(TRENDING, cards(), hasMore = true, appending = false, appendFailed = false)

/** A server that does not take the choices: no row of chips. */
internal fun trendingOlderServerState() =
    TitleListUiState.Ready(ListChoices(), cards(), hasMore = true, appending = false, appendFailed = false)

internal fun trendingWeekState() =
    TitleListUiState.Ready(TRENDING.copy(selected = ListChoice.ThisWeek), cards(), hasMore = true, appending = false, appendFailed = false)

internal fun watchlistState() = TitleListUiState.Ready(WATCHLIST, cards(), hasMore = false, appending = false, appendFailed = false)

internal fun watchlistShowsState() =
    TitleListUiState.Ready(
        WATCHLIST.copy(selected = ListChoice.Shows),
        cards(TitleKind.Series),
        hasMore = false,
        appending = false,
        appendFailed = false,
    )

internal fun loadingState() = TitleListUiState.Loading(TRENDING)

internal fun watchlistLoadingState() = TitleListUiState.Loading(WATCHLIST)

internal fun emptyWatchlistState() = TitleListUiState.Empty(WATCHLIST)

internal fun emptyTrendingState() = TitleListUiState.Empty(TRENDING)

internal fun failedState() = TitleListUiState.Error(TRENDING, SeerrError.Unreachable)

internal fun appendFailedState() = TitleListUiState.Ready(TRENDING, cards().take(2), hasMore = true, appending = false, appendFailed = true)

internal val noListActions = TitleListActions(onBack = {}, onChoose = {}, onRetry = {}, onLoadMore = {}, onOpenTitle = {}, onRemove = {})
