package com.cooper.binge.companion.seerr.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.data.TitleKey
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.TitleStatuses
import com.cooper.binge.companion.seerr.data.TitleType
import com.cooper.binge.companion.seerr.discover.GenreTile
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitlePage
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.discover.TrendingWindow
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.title.MovieDetails
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.discover.title.SeriesDetails
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.testing.RecordingAnalytics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private fun title(
    id: Int,
    kind: TitleKind = TitleKind.Movie,
) = TitleResult(kind, id, "Title $id", "2020", "/p$id.jpg", null, null, null, TitleAvailability.None, null)

/** Trending and the watchlist as a plain list: the choice above it, the call each choice makes, and a title taken off a watchlist. */
@OptIn(ExperimentalCoroutinesApi::class)
class TitleListViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val statuses = TitleStatusStore()
    private val failRemoval = booleanArrayOf(false)
    private val removed = mutableListOf<String>()

    private class FakeTitles(
        var serverFilters: Boolean = true,
        var answer: (
            TitleSource,
            Int,
        ) -> TitlePage = { _, page -> TitlePage(listOf(title(page), title(page + 10, TitleKind.Series)), page, 3) },
    ) : TitleListRepository {
        val loads = mutableListOf<Pair<TitleSource, Int>>()

        override suspend fun supports(source: TitleSource) = if (source is TitleSource.TrendingOf) serverFilters else true

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            loads += source to page
            return answer(source, page)
        }

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()
    }

    private val titles = FakeTitles()

    private val media =
        object : HubMediaSource {
            override suspend fun serverUrl() = "https://server.example/"

            override suspend fun recentlyAdded() = emptyList<SeerrRequestMediaDto>()

            override suspend fun recentRequests() = emptyList<SeerrRequestMediaDto>()

            override suspend fun hydrate(
                mediaType: String,
                tmdbId: Int,
            ): HydratedTitle? = null
        }

    private val movies =
        object : TitleDetailsRepository {
            override suspend fun movie(tmdbId: Int): MovieDetails = error("unused")

            override suspend fun unblock(tmdbId: Int) = error("unused")

            override suspend fun block(
                tmdbId: Int,
                title: String,
            ) = error("unused")

            override suspend fun serverProfile(): SeerrServerProfile? = error("unused")

            override suspend fun setWatchlist(
                tmdbId: Int,
                title: String,
                onList: Boolean,
            ) {
                if (failRemoval[0]) throw IOException("down")
                removed += "movie-$tmdbId"
                statuses.confirm(TitleKey(TitleType.Movie, tmdbId), TitleStatuses(onWatchlist = onList))
            }

            override suspend fun collectionParts(collectionId: Int): List<TitleResult> = error("unused")

            override suspend fun extras(
                kind: TitleKind,
                tmdbId: Int,
            ): TitleExtras = error("unused")
        }

    private val series =
        object : SeriesDetailsRepository {
            override suspend fun series(tmdbId: Int): SeriesDetails = error("unused")

            override suspend fun unblock(tmdbId: Int) = error("unused")

            override suspend fun block(
                tmdbId: Int,
                title: String,
            ) = error("unused")

            override suspend fun serverProfile(): SeerrServerProfile? = error("unused")

            override suspend fun setWatchlist(
                tmdbId: Int,
                title: String,
                onList: Boolean,
            ) {
                removed += "tv-$tmdbId"
                statuses.confirm(TitleKey(TitleType.Tv, tmdbId), TitleStatuses(onWatchlist = onList))
            }

            override suspend fun extras(tmdbId: Int): TitleExtras = error("unused")

            override suspend fun season(
                tmdbId: Int,
                seasonNumber: Int,
            ): List<SeasonEpisode> = error("unused")
        }

    private fun runVm(
        list: TitleListKind,
        kind: TitleKind?,
        block: suspend TestScope.(TitleListViewModel) -> Unit,
    ) = runTest {
        val vm = TitleListViewModel(titles, media, movies, series, list, kind, statuses)
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        try {
            advanceUntilIdle()
            block(vm)
        } finally {
            collector.cancel()
        }
    }

    private fun TitleListViewModel.ready() = uiState.value as TitleListUiState.Ready

    @Test
    fun `trending of a kind starts on Today and asks the server for that kind`() =
        runVm(TitleListKind.Trending, TitleKind.Series) { vm ->
            assertEquals(ListChoices(listOf(ListChoice.Today, ListChoice.ThisWeek), ListChoice.Today), vm.uiState.value.choices)
            assertEquals(TitleSource.TrendingOf(TitleKind.Series, TrendingWindow.Day) to 1, titles.loads.single())
            assertEquals(
                listOf(TitleKind.Series),
                vm
                    .ready()
                    .cards
                    .map { it.kind }
                    .distinct(),
            )
        }

    @Test
    fun `a choice starts the list again from its first page`() =
        runVm(TitleListKind.Trending, TitleKind.Movie) { vm ->
            vm.onLoadMore()
            advanceUntilIdle()
            assertEquals(2, titles.loads.last().second)

            vm.onChoose(ListChoice.ThisWeek)
            advanceUntilIdle()

            assertEquals(TitleSource.TrendingOf(TitleKind.Movie, TrendingWindow.Week) to 1, titles.loads.last())
            assertEquals(ListChoice.ThisWeek, vm.uiState.value.choices.selected)
            assertEquals(listOf(1), vm.ready().cards.map { it.tmdbId })
        }

    @Test
    fun `an older server has no choice, and is asked for every kind of which the row's are kept`() {
        titles.serverFilters = false
        runVm(TitleListKind.Trending, TitleKind.Series) { vm ->
            assertEquals(ListChoices(), vm.uiState.value.choices)
            assertEquals(TitleSource.Trending, titles.loads.single().first)
            assertEquals(listOf(11), vm.ready().cards.map { it.tmdbId })
        }
    }

    @Test
    fun `a watchlist opened from a row starts on that kind, and All shows both`() =
        runVm(TitleListKind.Watchlist, TitleKind.Movie) { vm ->
            assertEquals(
                ListChoices(listOf(ListChoice.All, ListChoice.Movies, ListChoice.Shows), ListChoice.Movies),
                vm.uiState.value.choices,
            )
            assertEquals(listOf(TitleKind.Movie), vm.ready().cards.map { it.kind })

            vm.onChoose(ListChoice.All)
            advanceUntilIdle()
            assertEquals(listOf(TitleKind.Movie, TitleKind.Series), vm.ready().cards.map { it.kind })

            vm.onChoose(ListChoice.Shows)
            advanceUntilIdle()
            assertEquals(listOf(TitleKind.Series), vm.ready().cards.map { it.kind })
            assertTrue(titles.loads.all { it.first == TitleSource.Watchlist })
            assertEquals(1, titles.loads.last().second)
        }

    @Test
    fun `the account's own watchlist starts on All`() =
        runVm(TitleListKind.Watchlist, null) { vm ->
            assertEquals(ListChoice.All, vm.uiState.value.choices.selected)
            assertEquals(2, vm.ready().cards.size)
        }

    @Test
    fun `a title taken off the watchlist leaves the list at once`() =
        runVm(TitleListKind.Watchlist, null) { vm ->
            val card = vm.ready().cards.first { it.kind == TitleKind.Movie }

            vm.onRemove(card)
            advanceUntilIdle()

            assertEquals(listOf("movie-${card.tmdbId}"), removed)
            assertTrue(vm.ready().cards.none { it.tmdbId == card.tmdbId && it.kind == TitleKind.Movie })
        }

    @Test
    fun `a title that a refused removal could not take off stays, and says so`() =
        runVm(TitleListKind.Watchlist, null) { vm ->
            failRemoval[0] = true
            val failed = awaitEvent(vm.events)

            vm.onRemove(vm.ready().cards.first())
            advanceUntilIdle()

            assertTrue(failed.await() is TitleListEvent.RemoveFailed)
            assertEquals(2, vm.ready().cards.size)
        }

    @Test
    fun `a title removed elsewhere is dropped, as it was in the grid`() =
        runVm(TitleListKind.Watchlist, null) { vm ->
            statuses.confirm(TitleKey(TitleType.Tv, 11), TitleStatuses(onWatchlist = false))
            advanceUntilIdle()

            assertEquals(listOf(1), vm.ready().cards.map { it.tmdbId })
        }

    @Test
    fun `trending has nothing to remove`() =
        runVm(TitleListKind.Trending, TitleKind.Movie) { vm ->
            vm.onRemove(vm.ready().cards.first())
            advanceUntilIdle()

            assertTrue(removed.isEmpty())
        }

    @Test
    fun `a failed first page is an error that a retry reads again`() {
        titles.answer = { _, _ -> throw IOException("down") }
        runVm(TitleListKind.Watchlist, null) { vm ->
            assertTrue(vm.uiState.value is TitleListUiState.Error)
            titles.answer = { _, page -> TitlePage(listOf(title(page)), page, 1) }

            vm.onRetry()
            advanceUntilIdle()

            assertEquals(listOf(1), vm.ready().cards.map { it.tmdbId })
        }
    }

    @Test
    fun `an empty list is empty and keeps its choices`() {
        titles.answer = { _, page -> TitlePage(emptyList(), page, 1) }
        runVm(TitleListKind.Watchlist, null) { vm ->
            val state = vm.uiState.value
            assertTrue(state is TitleListUiState.Empty)
            assertEquals(3, state.choices.options.size)
        }
    }

    private fun visitVm(
        list: TitleListKind,
        kind: TitleKind?,
        analytics: RecordingAnalytics,
        store: ViewModelStore,
    ): TitleListViewModel =
        ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TitleListViewModel(titles, media, movies, series, list, kind, statuses, analytics) as T
            },
        )[TitleListViewModel::class.java]

    /** #3261: the list reports how deep the visit went, once, when it ends, as the grid does. */
    @Test
    fun `a visit reports once, when cleared, with the deepest point of every leave`() =
        runTest {
            val analytics = RecordingAnalytics()
            val store = ViewModelStore()
            val vm = visitVm(TitleListKind.Trending, null, analytics, store)
            val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            advanceUntilIdle()
            vm.onLoadMore()
            advanceUntilIdle()

            vm.onVisitEnded(deepestIndex = 1)
            assertTrue("leaving the page is not the end of the visit", analytics.events.isEmpty())
            vm.onVisitEnded(deepestIndex = 3)
            vm.onVisitEnded(deepestIndex = 2)
            store.clear()
            collector.cancel()

            val (name, params) = analytics.events.single()
            assertEquals(AnalyticsEvents.GRID_VISIT_ENDED, name)
            assertEquals(
                mapOf(
                    AnalyticsEvents.PARAM_TYPE to "all",
                    AnalyticsEvents.PARAM_PRESET to "trending",
                    AnalyticsEvents.PARAM_PAGES to 2,
                    AnalyticsEvents.PARAM_LOADED to 4,
                    AnalyticsEvents.PARAM_DEPTH to 4,
                ),
                params,
            )
        }

    @Test
    fun `a watchlist visit names its kind and sends no depth when none was reported`() =
        runTest {
            val analytics = RecordingAnalytics()
            val store = ViewModelStore()
            val vm = visitVm(TitleListKind.Watchlist, TitleKind.Movie, analytics, store)
            val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            advanceUntilIdle()

            store.clear()
            collector.cancel()

            val (_, params) = analytics.events.single()
            assertEquals("watchlist", params[AnalyticsEvents.PARAM_PRESET])
            assertEquals("movie", params[AnalyticsEvents.PARAM_TYPE])
            assertEquals(1, params[AnalyticsEvents.PARAM_PAGES])
            assertFalse(params.containsKey(AnalyticsEvents.PARAM_DEPTH))
        }

    @Test
    fun `a visit that loaded nothing reports nothing`() =
        runTest {
            titles.answer = { _, page -> TitlePage(emptyList(), page, 1) }
            val analytics = RecordingAnalytics()
            val store = ViewModelStore()
            val vm = visitVm(TitleListKind.Watchlist, null, analytics, store)
            val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            advanceUntilIdle()

            store.clear()
            collector.cancel()

            assertTrue(analytics.events.isEmpty())
        }
}
