package com.cooper.binge.companion.seerr.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.discover.TrendingWindow
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.discover.onSettled
import com.cooper.binge.companion.seerr.discover.overlaid
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.toCard
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.withoutOffWatchlist
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.seerr.toServerFailure
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.homelab.core.presentation.paging.GridState
import com.cooper.homelab.core.presentation.paging.PagedList
import com.cooper.homelab.core.presentation.paging.ResultPage
import com.cooper.homelab.core.presentation.paging.numberedPage
import com.cooper.homelab.core.presentation.paging.toGridState
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/** Seerr counts its pages from one. */
private const val FIRST_PAGE = 1

/**
 * Trending or a watchlist as a plain list: a row of choices over a paged poster grid, read straight from the list's own call.
 * Trending's choice is Today or This week, sent to a server that takes them; an older one has no choice and is asked for every
 * kind together, of which the ones of [kind] are kept. A watchlist's is All, Movies or TV shows, kept on the device, and a title taken
 * off it is gone from the list at once. A choice starts the list again from its first page. Keyed on its route, so the state is shared `Lazily`.
 */
@HiltViewModel(assistedFactory = TitleListViewModel.Factory::class)
class TitleListViewModel
    @AssistedInject
    constructor(
        private val titles: TitleListRepository,
        private val media: HubMediaSource,
        private val movies: TitleDetailsRepository,
        private val series: SeriesDetailsRepository,
        @Assisted private val list: TitleListKind,
        @Assisted private val kind: TitleKind?,
        statuses: TitleStatusStore = TitleStatusStore(),
        private val analytics: Analytics = NoOpAnalytics,
        contentLanguage: ContentLanguage = ContentLanguage(),
    ) : ViewModel() {
        private val choice = MutableStateFlow(startingChoice())

        /** Whether the server takes trending's `mediaType` and `timeWindow`: null until it has said, so the first read asks the right call. */
        private val serverFilters = MutableStateFlow<Boolean?>(if (list == TitleListKind.Trending) null else false)
        private val pagesLoaded = AtomicInteger()
        private var deepest: Int? = null
        private val eventFlow = MutableSharedFlow<TitleListEvent>(extraBufferCapacity = 1)
        val events: SharedFlow<TitleListEvent> = eventFlow.asSharedFlow()

        private val pageList =
            PagedList(
                scope = viewModelScope,
                query = combine(choice, serverFilters.filterNotNull()) { picked, filtered -> ListQuery(picked, filtered) },
                first = FIRST_PAGE,
                fetch = ::fetch,
                classify = { it.toServerFailure() },
                keyOf = { it.kind to it.tmdbId },
            )

        val uiState: StateFlow<TitleListUiState> =
            combine(
                pageList.state.combine(statuses.statuses) { page, held ->
                    val overlaid = page.overlaid(held)
                    if (list == TitleListKind.Watchlist) overlaid.withoutOffWatchlist(held) else overlaid
                },
                choice,
                serverFilters,
            ) { page, picked, filtered ->
                val choices = choices(picked, filtered)
                when (val grid = page.toGridState(choices)) {
                    is GridState.Loading -> TitleListUiState.Loading(choices)
                    is GridState.Empty -> TitleListUiState.Empty(choices)
                    is GridState.Error -> TitleListUiState.Error(choices, grid.failure.toSeerrError())
                    is GridState.Ready -> TitleListUiState.Ready(choices, grid.items, grid.hasMore, grid.appending, grid.appendFailed)
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, TitleListUiState.Loading(choices(choice.value, serverFilters.value)))

        init {
            // The titles are listed in the account's language: a change to it reads the list again, from the same choice.
            contentLanguage.onSettled(viewModelScope) { pageList.refresh() }
            if (list == TitleListKind.Trending) {
                viewModelScope.launch {
                    serverFilters.value =
                        attempt { titles.supports(TitleSource.TrendingOf(trendingKind(), TrendingWindow.Day)) }.getOrDefault(false)
                }
            }
        }

        private fun trendingKind() = kind ?: TitleKind.Movie

        private fun startingChoice(): ListChoice =
            when (list) {
                TitleListKind.Trending -> ListChoice.Today
                TitleListKind.Watchlist ->
                    when (kind) {
                        TitleKind.Movie -> ListChoice.Movies
                        TitleKind.Series -> ListChoice.Shows
                        else -> ListChoice.All
                    }
            }

        private fun choices(
            picked: ListChoice,
            filtered: Boolean?,
        ): ListChoices =
            when {
                list == TitleListKind.Watchlist -> ListChoices(listOf(ListChoice.All, ListChoice.Movies, ListChoice.Shows), picked)
                filtered == true -> ListChoices(listOf(ListChoice.Today, ListChoice.ThisWeek), picked)
                else -> ListChoices()
            }

        private suspend fun fetch(
            query: ListQuery,
            page: Int,
        ): ResultPage<HubCard, Int> {
            val source =
                when {
                    list == TitleListKind.Watchlist -> TitleSource.Watchlist
                    query.serverFilters ->
                        TitleSource.TrendingOf(
                            trendingKind(),
                            if (query.choice ==
                                ListChoice.ThisWeek
                            ) {
                                TrendingWindow.Week
                            } else {
                                TrendingWindow.Day
                            },
                        )
                    else -> TitleSource.Trending
                }
            val loaded = titles.load(source, page)
            pagesLoaded.incrementAndGet()
            val serverUrl = media.serverUrl()
            val wanted = query.choice.kindOrNull() ?: kind.takeIf { list == TitleListKind.Trending }
            val cards = loaded.results.filter { wanted == null || it.kind == wanted }.map { it.toCard(serverUrl) }
            return numberedPage(cards, loaded.page, loaded.totalPages)
        }

        /** Starts the list again, from its first page, on [picked]. */
        fun onChoose(picked: ListChoice) {
            choice.value = picked
        }

        fun onRetry() = pageList.retry()

        /**
         * A page leave: records how far it got, keeping the deepest across leaves, since opening a title leaves the page and the visit
         * goes on when it returns. The one event is sent when the view model is cleared, as the grid's is (#3261).
         */
        fun onVisitEnded(deepestIndex: Int?) {
            if (deepestIndex != null) deepest = maxOf(deepest ?: deepestIndex, deepestIndex)
        }

        override fun onCleared() {
            val loaded = (uiState.value as? TitleListUiState.Ready)?.cards?.size ?: 0
            if (loaded > 0) {
                val params =
                    mutableMapOf<String, Any>(
                        AnalyticsEvents.PARAM_TYPE to (kind?.name?.lowercase() ?: "all"),
                        AnalyticsEvents.PARAM_PRESET to if (list == TitleListKind.Watchlist) "watchlist" else "trending",
                        AnalyticsEvents.PARAM_PAGES to pagesLoaded.get(),
                        AnalyticsEvents.PARAM_LOADED to loaded,
                    )
                deepest?.let { params[AnalyticsEvents.PARAM_DEPTH] = (it + 1).coerceIn(1, loaded) }
                analytics.event(AnalyticsEvents.GRID_VISIT_ENDED, params)
            }
            super.onCleared()
        }

        fun onLoadMore() = pageList.loadMore()

        /** Takes [card] off the watchlist: it leaves the list at once, and comes back with a message if the server refuses. */
        fun onRemove(card: HubCard) {
            if (list != TitleListKind.Watchlist) return
            viewModelScope.launch {
                attempt {
                    if (card.kind ==
                        TitleKind.Series
                    ) {
                        series.setWatchlist(card.tmdbId, card.name, false)
                    } else {
                        movies.setWatchlist(card.tmdbId, card.name, false)
                    }
                }.fold(
                    onSuccess = {
                        analytics.event(
                            AnalyticsEvents.WATCHLIST_CHANGED,
                            mapOf(
                                AnalyticsEvents.PARAM_ACTION to "removed",
                                AnalyticsEvents.PARAM_TYPE to if (card.kind == TitleKind.Series) "tv" else "movie",
                            ),
                        )
                    },
                    onFailure = { failure -> eventFlow.emit(TitleListEvent.RemoveFailed(failure.toSeerrError())) },
                )
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(
                list: TitleListKind,
                kind: TitleKind?,
            ): TitleListViewModel
        }
    }

/** What the list is read for: the choice, and whether the server filters trending itself. */
private data class ListQuery(
    val choice: ListChoice,
    val serverFilters: Boolean,
)

private fun ListChoice.kindOrNull(): TitleKind? =
    when (this) {
        ListChoice.Movies -> TitleKind.Movie
        ListChoice.Shows -> TitleKind.Series
        else -> null
    }
