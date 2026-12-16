package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.data.TitleKey
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.TitleStatuses
import com.cooper.binge.companion.seerr.data.TitleType
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.ContentLanguageKey
import com.cooper.binge.companion.seerr.discover.GenreTile
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitlePage
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.discover.grid.DiscoverGridRepository
import com.cooper.binge.companion.seerr.discover.grid.FilterOption
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.grid.GridRequest
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrame
import com.cooper.binge.companion.seerr.discover.sliders.HubHeroLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubScoreSource
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTileLoader
import com.cooper.binge.companion.seerr.discover.sliders.SliderListState
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import com.cooper.binge.companion.seerr.ui.discover.title.HERO_SETTLE_MS
import com.cooper.binge.companion.seerr.ui.settings.server.DiscoverSlider
import com.cooper.binge.companion.seerr.ui.settings.server.SliderForm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HubViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeSliders(
        initial: SliderListState,
    ) : DiscoverSliderRepository {
        val state = MutableStateFlow(initial)
        var refreshes = 0
        override val sliders: StateFlow<SliderListState> = state

        override suspend fun refresh(): List<DiscoverSlider> {
            refreshes++
            return emptyList()
        }

        override suspend fun save(draft: List<DiscoverSlider>) = error("unused")

        override suspend fun add(form: SliderForm) = error("unused")

        override suspend fun update(
            id: Int,
            form: SliderForm,
        ) = error("unused")

        override suspend fun delete(id: Int) = error("unused")

        override suspend fun reset() = error("unused")
    }

    private class Titles(
        private val fail: Boolean = false,
        private val canDiscoverByCompany: Boolean = true,
        private val gate: CompletableDeferred<Unit>? = null,
        private val trendingSupported: Boolean = true,
        private val trendingEmpty: Boolean = false,
    ) : TitleListRepository {
        override suspend fun supports(source: TitleSource) =
            when (source) {
                is TitleSource.ByCompany -> canDiscoverByCompany
                TitleSource.Trending -> trendingSupported
                else -> true
            }

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            if (fail) error("down")
            gate?.await()
            if (trendingEmpty) return TitlePage(emptyList(), 1, 1)
            val movie = TitleResult(TitleKind.Movie, 1, "One", "2020", null, "/b.jpg", null, null, TitleAvailability.None, null)
            return TitlePage(listOf(movie), 1, 1)
        }

        override suspend fun genres(kind: TitleKind): List<GenreTile> = listOf(GenreTile(28, "Action", "/g.jpg"))
    }

    /** A list of [pages] pages of [perPage] movies each, a title one more than the last page's first on a repeat; a page can be made to fail or wait. */
    private class PagedTitles(
        private val pages: Int = 3,
        private val perPage: Int = 4,
        var failPage: Int? = null,
        private val repeatLast: Boolean = false,
        private val repeatPage: Int? = null,
    ) : TitleListRepository {
        val asked = mutableListOf<Int>()
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun supports(source: TitleSource) = true

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            asked += page
            gate?.await()
            if (page == failPage) error("down")
            val first = if (page == repeatPage) 1 else (page - 1) * perPage + 1 - if (repeatLast && page > 1) 1 else 0
            val movies =
                List(
                    perPage,
                ) {
                    TitleResult(
                        TitleKind.Movie,
                        first + it,
                        "T${first + it}",
                        "2020",
                        null,
                        null,
                        null,
                        null,
                        TitleAvailability.None,
                        null,
                    )
                }
            return TitlePage(movies, page, pages)
        }

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()
    }

    private object NoMedia : HubMediaSource {
        override suspend fun serverUrl() = "https://s/"

        override suspend fun recentlyAdded() = emptyList<SeerrRequestMediaDto>()

        override suspend fun recentRequests() = emptyList<SeerrRequestMediaDto>()

        override suspend fun hydrate(
            mediaType: String,
            tmdbId: Int,
        ): HydratedTitle? = null
    }

    private fun slider(
        id: Int,
        typeCode: Int,
        enabled: Boolean = true,
    ) = DiscoverSlider(id, typeCode, null, true, enabled, null)

    private class FakeGrid(
        private val canRefine: Boolean = true,
        private val fail: Boolean = false,
        /** When set, the server answers only once this does. */
        private val answer: CompletableDeferred<Boolean>? = null,
    ) : DiscoverGridRepository {
        override suspend fun canRefine(preset: GridPreset): Boolean = if (fail) error("down") else answer?.await() ?: canRefine

        override suspend fun genres(kind: TitleKind): List<FilterOption> = emptyList()

        override suspend fun languages(): List<FilterOption> = emptyList()

        override suspend fun load(
            request: GridRequest,
            page: Int,
        ): TitlePage = error("unused")
    }

    private fun vm(
        sliders: FakeSliders,
        titles: TitleListRepository = Titles(),
        grid: DiscoverGridRepository = FakeGrid(),
        statuses: TitleStatusStore = TitleStatusStore(),
        contentLanguage: ContentLanguage = ContentLanguage(),
    ) = HubViewModel(
        sliders,
        HubCardLoader(titles, NoMedia),
        HubTileLoader(titles),
        HubHeroLoader(titles, NoMedia),
        grid,
        dispatcher,
        HubTab.Movies,
        statuses,
        contentLanguage = contentLanguage,
    )

    private fun searchRow() = FakeSliders(SliderListState.Ready(listOf(DiscoverSlider(1, SEARCH, null, false, true, "alien"))))

    private suspend fun HubViewModel.searchRowUi() = (settled() as DiscoverHubUiState.Ready).rows.single() as HubRowUi.Cards

    private suspend fun HubViewModel.titlesOf(rowAt: Int = 0) =
        ((uiState.value as DiscoverHubUiState.Ready).rows[rowAt] as HubRowUi.Cards).cards.map {
            it.tmdbId
        }

    private suspend fun HubViewModel.loadMoreAndWait(
        row: HubRow,
        expected: Int,
    ) {
        loadMore(row)
        uiState.first { state -> ((state as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.cards?.size == expected }
    }

    private suspend fun HubViewModel.settled() = uiState.first { it !is DiscoverHubUiState.Loading }

    @Test
    fun `a genre row shows tiles with the genres backdrop`() =
        runTest {
            val ready = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, MOVIE_GENRES))))).settled() as DiscoverHubUiState.Ready
            val tile = (ready.rows.single() as HubRowUi.Tiles).tiles.single()
            assertEquals("Action", tile.name)
            assertEquals(28, tile.id)
            assertTrue(tile.imageUrl.orEmpty().endsWith("/g.jpg"))
        }

    @Test
    fun `a row with no grid keeps the whole first page and says its list goes on`() =
        runTest {
            val row = vm(searchRow(), PagedTitles()).searchRowUi()

            assertEquals(listOf(1, 2, 3, 4), row.cards.map { it.tmdbId })
            assertTrue(row.hasMore)
        }

    @Test
    fun `a row with a grid keeps its first page's ten and never pages`() =
        runTest {
            val titles = PagedTitles(perPage = 15)
            val model = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))), titles)

            val row = (model.settled() as DiscoverHubUiState.Ready).rows.single() as HubRowUi.Cards
            model.loadMore(row.row)
            advanceUntilIdle()

            assertEquals(10, row.cards.size)
            assertEquals(false, row.hasMore)
            assertEquals("no page past the first is asked for", emptyList<Int>(), titles.asked.filter { it > 1 })
        }

    @Test
    fun `loading more adds the next page to the row and the last page ends it`() =
        runTest {
            val model = vm(searchRow(), PagedTitles(pages = 2))
            val row = model.searchRowUi().row

            model.loadMoreAndWait(row, expected = 8)
            val last = (model.uiState.value as DiscoverHubUiState.Ready).rows.single() as HubRowUi.Cards

            assertEquals((1..8).toList(), last.cards.map { it.tmdbId })
            assertEquals(false, last.hasMore)
        }

    @Test
    fun `a page that repeats a title shows it once`() =
        runTest {
            val model = vm(searchRow(), PagedTitles(pages = 2, repeatLast = true))
            val row = model.searchRowUi().row

            model.loadMoreAndWait(row, expected = 7)

            assertEquals((1..7).toList(), model.titlesOf())
        }

    @Test
    fun `a page that adds no title asks for the page after it`() =
        runTest {
            val titles = PagedTitles(pages = 3, repeatPage = 2)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row

            model.loadMoreAndWait(row, expected = 8)

            assertEquals(listOf(1, 2, 3, 4, 9, 10, 11, 12), model.titlesOf())
            assertEquals(listOf(1, 2, 3), titles.asked.distinct())
        }

    @Test
    fun `a page in flight, a list that has ended and a page that failed are not asked for again`() =
        runTest {
            val titles = PagedTitles(pages = 2)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row
            titles.gate = CompletableDeferred()

            model.loadMore(row)
            model.loadMore(row)
            titles.gate?.complete(Unit)
            advanceUntilIdle()
            model.loadMore(row)
            advanceUntilIdle()

            assertEquals("page 2 once, whatever the calls", listOf(2), titles.asked.filter { it > 1 })
        }

    @Test
    fun `a page that fails stops the row asking and says so`() =
        runTest {
            val titles = PagedTitles(pages = 3, failPage = 2)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row

            model.loadMore(row)
            model.uiState.first { ((it as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.appendFailed == true }
            model.loadMore(row)
            advanceUntilIdle()

            assertEquals("page 2 once, then no more", listOf(2), titles.asked.filter { it > 1 })
            assertEquals(listOf(1, 2, 3, 4), model.titlesOf())
        }

    @Test
    fun `retrying a page that failed asks for it again and the row carries on from there`() =
        runTest {
            val titles = PagedTitles(pages = 3, failPage = 2)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row
            model.loadMore(row)
            model.uiState.first { ((it as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.appendFailed == true }

            titles.failPage = null
            model.retryMore(row)
            model.uiState.first { state ->
                val cards = (state as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards
                cards != null && cards.cards.size == 8 && !cards.appendFailed
            }

            assertEquals("page 2 failed once and was asked for again", listOf(2, 2), titles.asked.filter { it > 1 })
            assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8), model.titlesOf())
        }

    @Test
    fun `retrying a page that fails again says so again and is not asked for by the row on its own`() =
        runTest {
            val titles = PagedTitles(pages = 3, failPage = 2)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row
            model.loadMore(row)
            model.uiState.first { ((it as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.appendFailed == true }

            model.retryMore(row)
            advanceUntilIdle()
            model.loadMore(row)
            advanceUntilIdle()

            assertEquals(listOf(2, 2), titles.asked.filter { it > 1 })
            assertTrue((model.searchRowUi()).appendFailed)
        }

    @Test
    fun `a page asked for before a refresh does not land on the rows read after it`() =
        runTest {
            val titles = PagedTitles(pages = 3)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row
            titles.gate = CompletableDeferred()

            model.loadMore(row)
            model.refresh()
            titles.gate?.complete(Unit)
            advanceUntilIdle()
            titles.gate = null
            model.uiState.first { state ->
                ((state as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.cards?.size == 4
            }

            assertEquals("only the first page, as read again", listOf(1, 2, 3, 4), model.titlesOf())
            model.loadMoreAndWait(row, expected = 8)
            assertEquals("and the next page asked for is page 2, not 3", (1..8).toList(), model.titlesOf())
        }

    @Test
    fun `a refresh reads the first page again and forgets the pages gained`() =
        runTest {
            val titles = PagedTitles(pages = 3)
            val model = vm(searchRow(), titles)
            val row = model.searchRowUi().row
            model.loadMoreAndWait(row, expected = 8)

            model.refresh()
            model.uiState.first { state ->
                ((state as? DiscoverHubUiState.Ready)?.rows?.firstOrNull() as? HubRowUi.Cards)?.cards?.size == 4
            }

            assertEquals(listOf(1, 2, 3, 4), model.titlesOf())
        }

    private val english = ContentLanguageKey(locale = "en", region = "GB", streamingRegion = "GB", originalLanguage = "")
    private val german = english.copy(locale = "de")

    /** The hero and every row are read in the account's language: a change reads them again once the user has left the settings, and not before. */
    @Test
    fun `a change of language reads the hero and the rows again, once the settings are left`() =
        runTest {
            val titles = PagedTitles(pages = 1)
            val language = ContentLanguage()
            language.read(english)
            val model = vm(searchRow(), titles, contentLanguage = language)
            model.settled()
            val before = titles.asked.size

            language.saved(german)
            advanceUntilIdle()
            assertEquals("nothing is read while the settings are open", before, titles.asked.size)

            language.settled()
            advanceUntilIdle()
            val afterLeaving = titles.asked.size
            assertTrue("leaving reads the hub again", afterLeaving > before)

            language.settled()
            advanceUntilIdle()
            assertEquals("leaving again, with no change, reads nothing", afterLeaving, titles.asked.size)
        }

    @Test
    fun `a change put back, or none, reads nothing`() =
        runTest {
            val titles = PagedTitles(pages = 1)
            val language = ContentLanguage()
            language.read(english)
            val model = vm(searchRow(), titles, contentLanguage = language)
            model.settled()
            val before = titles.asked.size

            language.saved(german)
            language.saved(english)
            language.settled()
            advanceUntilIdle()

            assertEquals(before, titles.asked.size)
        }

    @Test
    fun `three changes made in the settings read the hub once`() =
        runTest {
            val titles = PagedTitles(pages = 1)
            val language = ContentLanguage()
            language.read(english)
            val model = vm(searchRow(), titles, contentLanguage = language)
            model.settled()
            val before = titles.asked.size

            language.saved(german)
            language.saved(german.copy(region = "DE"))
            language.saved(german.copy(region = "DE", originalLanguage = "de"))
            language.settled()
            advanceUntilIdle()
            val once = titles.asked.size - before
            language.settled()
            advanceUntilIdle()

            assertTrue(once > 0)
            assertEquals(before + once, titles.asked.size)
            assertEquals("a second reading is not another", once, titles.asked.size - before)
        }

    @Test
    fun `a studio row shows the fixed studios where the server can discover by company`() =
        runTest {
            val ready = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, STUDIOS))))).settled() as DiscoverHubUiState.Ready
            assertTrue((ready.rows.single() as HubRowUi.Tiles).tiles.any { it.name == "Disney" })
        }

    @Test
    fun `a studio row is left out where the server cannot discover by company`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, STUDIOS), slider(2, TRENDING))))
            val ready = vm(sliders, Titles(canDiscoverByCompany = false)).settled() as DiscoverHubUiState.Ready
            assertEquals(listOf(2), ready.rows.map { it.row.sliderId })
        }

    @Test
    fun `the hub shows the rows of the servers sliders that have titles`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING), slider(2, TRENDING, enabled = false))))
            val state = vm(sliders).settled()
            val ready = state as DiscoverHubUiState.Ready
            assertEquals(listOf(1), ready.rows.map { it.row.sliderId })
            assertEquals(
                "One",
                (ready.rows.single() as HubRowUi.Cards)
                    .cards
                    .single()
                    .name,
            )
        }

    @Test
    fun `a status written anywhere shows on the hub's cards and its hero, and a change shows again`() =
        runTest {
            val statuses = TitleStatusStore()
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))
            val model = vm(sliders, statuses = statuses)
            assertEquals(TitleAvailability.None, model.settled().cardStatus())

            statuses.confirm(TitleKey(TitleType.Movie, 1), TitleStatuses(SeerrMediaStatusCode.Pending))

            val pending = model.uiState.first { it.cardStatus() == TitleAvailability.Pending }
            assertTrue((pending as DiscoverHubUiState.Ready).hero.all { it.availability == TitleAvailability.Pending })

            statuses.confirm(TitleKey(TitleType.Movie, 1), TitleStatuses(SeerrMediaStatusCode.Available))

            model.uiState.first { it.cardStatus() == TitleAvailability.Available }
        }

    private fun DiscoverHubUiState.cardStatus(): TitleAvailability? =
        ((this as? DiscoverHubUiState.Ready)?.rows?.singleOrNull() as? HubRowUi.Cards)?.cards?.singleOrNull()?.availability

    @Test
    fun `it reads the slider list once on opening and again on a refresh`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))
            val model = vm(sliders)
            assertEquals(1, sliders.refreshes)
            model.refresh()
            assertEquals(2, sliders.refreshes)
        }

    @Test
    fun `a hub showing its failure reads again when the server has answered again, once for each answer`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Failed(IllegalStateException("x")))
            val model = vm(sliders)
            assertTrue(model.settled() is DiscoverHubUiState.Error)

            model.recovered(1)
            model.recovered(1)
            assertEquals(2, sliders.refreshes)

            model.recovered(2)
            assertEquals(3, sliders.refreshes)
        }

    @Test
    fun `a hub that fails after a recovery it had not acted on reads again once, and no more`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Loading)
            val model = vm(sliders)
            assertEquals(1, sliders.refreshes)

            model.recovered(1)
            assertEquals("nothing failed yet, so nothing is read again", 1, sliders.refreshes)

            sliders.state.value = SliderListState.Failed(IllegalStateException("x"))
            assertTrue(model.settled() is DiscoverHubUiState.Error)
            assertEquals(2, sliders.refreshes)

            model.recovered(1)
            sliders.state.value = SliderListState.Failed(IllegalStateException("y"))
            assertEquals("a failing server is not read in a loop", 2, sliders.refreshes)
        }

    @Test
    fun `a recovery seen while the first read was running does not read a hub again that then loaded`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Loading)
            val model = vm(sliders)
            model.recovered(1)

            sliders.state.value = SliderListState.Ready(listOf(slider(1, TRENDING)))
            assertTrue(model.settled() is DiscoverHubUiState.Ready)
            sliders.state.value = SliderListState.Failed(IllegalStateException("x"))
            assertTrue(model.settled() is DiscoverHubUiState.Error)

            assertEquals(1, sliders.refreshes)
        }

    @Test
    fun `a hub that has rows sees a recovery and then fails, and is not read again`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))
            val model = vm(sliders)
            assertTrue(model.settled() is DiscoverHubUiState.Ready)

            model.recovered(1)
            sliders.state.value = SliderListState.Failed(IllegalStateException("x"))
            assertTrue(model.settled() is DiscoverHubUiState.Error)

            assertEquals("a recovery it needed nothing from is not saved for a later failure", 1, sliders.refreshes)
        }

    @Test
    fun `a hub that has its rows is not read again when the server has answered again`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))
            val model = vm(sliders)
            assertTrue(model.settled() is DiscoverHubUiState.Ready)

            model.recovered(1)

            assertEquals(1, sliders.refreshes)
        }

    @Test
    fun `a list that failed to load is an error`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Failed(IllegalStateException("x")))
            assertTrue(vm(sliders).settled() is DiscoverHubUiState.Error)
        }

    @Test
    fun `every row failing is an error and no rows at all is empty`() =
        runTest {
            val failing = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))), Titles(fail = true))
            assertTrue(failing.settled() is DiscoverHubUiState.Error)
            val none = vm(FakeSliders(SliderListState.Ready(emptyList())))
            assertEquals(DiscoverHubUiState.Empty, none.settled())
        }

    @Test
    fun `a change to the list reaches an open hub`() =
        runTest {
            val sliders = FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))
            val model = vm(sliders)
            model.settled()
            sliders.state.value = SliderListState.Ready(listOf(slider(1, TRENDING), slider(3, WATCHLIST)))
            val ready = model.uiState.first { it is DiscoverHubUiState.Ready && it.rows.size == 2 } as DiscoverHubUiState.Ready
            assertEquals(listOf(1, 3), ready.rows.map { it.row.sliderId })
        }

    @Test
    fun `browse all shows where the server can filter and is left out where it cannot`() =
        runTest {
            val sliders = { FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))) }
            assertTrue((vm(sliders()).settled() as DiscoverHubUiState.Ready).browseAll)
            assertFalse((vm(sliders(), grid = FakeGrid(canRefine = false)).settled() as DiscoverHubUiState.Ready).browseAll)
        }

    @Test
    fun `a failed read of the servers filters leaves browse all showing`() =
        runTest {
            val ready = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))), grid = FakeGrid(fail = true)).settled()
            assertTrue((ready as DiscoverHubUiState.Ready).browseAll)
        }

    @Test
    fun `the hero rides with the rows and a failing hero never holds them`() =
        runTest {
            val ready = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING))))).settled() as DiscoverHubUiState.Ready
            assertEquals(listOf(1), ready.hero.map { it.tmdbId })
            val titles = Titles()
            val failingHero =
                HubViewModel(
                    FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))),
                    HubCardLoader(titles, NoMedia),
                    HubTileLoader(titles),
                    HubHeroLoader(Titles(fail = true), NoMedia),
                    FakeGrid(),
                    dispatcher,
                    HubTab.Movies,
                )
            val state = failingHero.uiState.first { it !is DiscoverHubUiState.Loading }
            assertTrue((state as DiscoverHubUiState.Ready).hero.isEmpty())
            assertEquals(listOf(1), state.rows.map { it.row.sliderId })
        }

    @Test
    fun `the skeleton leaves out Browse all where the cached profile says the server cannot filter`() =
        runTest {
            val titles = Titles()
            val model =
                HubViewModel(
                    FakeSliders(SliderListState.Loading),
                    HubCardLoader(titles, NoMedia),
                    HubTileLoader(titles),
                    HubHeroLoader(titles, NoMedia),
                    FakeGrid(),
                    dispatcher,
                    HubTab.Movies,
                    firstFrames = { HubFirstFrame(heroPlace = true, browseAll = false) },
                )
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }

            assertEquals(DiscoverHubUiState.Loading(heroPlace = true, browseAll = false), seen.first())
            assertEquals(DiscoverHubUiState.Loading(heroPlace = true, browseAll = false), seen.last())
        }

    @Test
    fun `a first connection with no cached profile keeps the hero's place and Browse all in the skeleton`() =
        runTest {
            val model = vm(FakeSliders(SliderListState.Loading))
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }

            assertEquals(DiscoverHubUiState.Loading(), seen.first())
        }

    @Test
    fun `a cold launch stays a skeleton until the rows above a fast row land, and no row ever moves`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val titles = Titles(gate = gate)
            val sliders = FakeSliders(SliderListState.Loading)
            val model =
                HubViewModel(
                    sliders,
                    HubCardLoader(titles, NoMedia),
                    HubTileLoader(titles),
                    HubHeroLoader(titles, NoMedia),
                    FakeGrid(),
                    dispatcher,
                    HubTab.Movies,
                )
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
            assertEquals("the slider list has not answered", DiscoverHubUiState.Loading(), seen.last())

            sliders.state.value = SliderListState.Ready(listOf(slider(1, TRENDING), slider(2, STUDIOS)))
            assertEquals("the fast studios row is held behind the slow trending row", DiscoverHubUiState.Loading(), seen.last())

            gate.complete(Unit)
            val ready = seen.last() as DiscoverHubUiState.Ready
            assertEquals(listOf(1, 2), ready.rows.map { it.row.sliderId })
            assertEquals(listOf(1), ready.hero.map { it.tmdbId })
            assertTrue(
                "no state showed the studios row on its own",
                seen.filterIsInstance<DiscoverHubUiState.Ready>().all {
                    it.rows
                        .first()
                        .row.sliderId ==
                        1
                },
            )
        }

    @Test
    fun `the hub waits for the answer on filtering, so Browse all is never shown and then taken away`() =
        runTest {
            val answer = CompletableDeferred<Boolean>()
            val model = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))), grid = FakeGrid(answer = answer))
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
            testScheduler.advanceTimeBy(BROWSE_ALL_WAIT - 1)
            assertEquals("rows are ready but the answer is not", DiscoverHubUiState.Loading(), seen.last())

            answer.complete(false)
            val ready = seen.last() as DiscoverHubUiState.Ready
            assertFalse(ready.browseAll)
            assertTrue("no state showed Browse all", seen.filterIsInstance<DiscoverHubUiState.Ready>().none { it.browseAll })
        }

    @Test
    fun `a server that does not answer in time is shown Browse all after the wait`() =
        runTest {
            val model = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, TRENDING)))), grid = FakeGrid(answer = CompletableDeferred()))
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
            testScheduler.advanceTimeBy(BROWSE_ALL_WAIT - 1)
            assertEquals(DiscoverHubUiState.Loading(), seen.last())

            testScheduler.advanceTimeBy(2)
            assertTrue((seen.last() as DiscoverHubUiState.Ready).browseAll)
        }

    private fun TestScope.heroStates(titles: Titles): List<DiscoverHubUiState> {
        val model =
            HubViewModel(
                FakeSliders(SliderListState.Ready(listOf(slider(1, STUDIOS)))),
                HubCardLoader(titles, NoMedia),
                HubTileLoader(titles),
                HubHeroLoader(titles, NoMedia),
                FakeGrid(),
                dispatcher,
                HubTab.Movies,
            )
        val seen = mutableListOf<DiscoverHubUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
        return seen
    }

    private fun List<DiscoverHubUiState>.ready() = filterIsInstance<DiscoverHubUiState.Ready>()

    /** A server that is down for the first read and then answers: every read fails while [down]. */
    private class Flaky(
        private val inner: TitleListRepository = Titles(),
    ) : TitleListRepository by inner {
        var down = true

        /** The reads of the trending list, which the hero and a Trending row each make. */
        var trendingReads = 0

        /** When set, the trending list that feeds the hero answers only once this does, as it does behind the scores' wait. */
        var heroGate: CompletableDeferred<Unit>? = null

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            if (source == TitleSource.Trending) trendingReads++
            if (down) error("down")
            if (source == TitleSource.Trending) heroGate?.await()
            return inner.load(source, page)
        }
    }

    /** The hero's place is held from the first state after a recovery, or the hero is inserted above rows that are already in view. */
    @Test
    fun `a hub that failed keeps the hero's place from its first state once the server answers`() =
        runTest {
            val titles = Flaky()
            val model =
                HubViewModel(
                    searchRow(),
                    HubCardLoader(titles, NoMedia),
                    HubTileLoader(titles),
                    HubHeroLoader(titles, NoMedia),
                    FakeGrid(),
                    dispatcher,
                    HubTab.Movies,
                )
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
            assertTrue(model.settled() is DiscoverHubUiState.Error)

            val heroGate = CompletableDeferred<Unit>().also { titles.heroGate = it }
            titles.down = false
            model.refresh()
            model.uiState.first { it is DiscoverHubUiState.Ready }
            heroGate.complete(Unit)
            model.uiState.first { it is DiscoverHubUiState.Ready && it.hero.isNotEmpty() }

            val afterRecovery = seen.dropWhile { it is DiscoverHubUiState.Error }.ready()
            assertTrue("the first rows came with the hero's place held: $afterRecovery", afterRecovery.all { it.heroPlace })
        }

    /** Each read of the trending list that feeds the hero waits for the test to answer it, so the order they land in is the test's. */
    private class ScriptedTrending(
        private val inner: TitleListRepository = Titles(),
    ) : TitleListRepository by inner {
        val calls = mutableListOf<CompletableDeferred<Unit>>()

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            if (source != TitleSource.Trending) return inner.load(source, page)
            val answer = CompletableDeferred<Unit>().also { calls += it }
            answer.await()
            return inner.load(source, page)
        }
    }

    /**
     * A hero read that was still running when the hub was read again, and fails after it, ends the slot the newer read holds: the hub
     * drops the hero's place and shows its rows alone, and the hero that then arrives is inserted above rows in view.
     */
    @Test
    fun `an older hero read that fails after a refresh began does not take away the place the newer read holds`() =
        runTest {
            val titles = ScriptedTrending()
            val model = vm(FakeSliders(SliderListState.Ready(listOf(slider(1, STUDIOS)))), titles)
            val seen = mutableListOf<DiscoverHubUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
            model.refresh()
            assertEquals("the first read and the refresh each asked", 2, titles.calls.size)

            titles.calls[0].completeExceptionally(IllegalStateException("down"))
            advanceUntilIdle()
            assertTrue("the place is still held for the newer read", seen.ready().isEmpty() || seen.ready().all { it.heroPlace })
            assertTrue(seen.last() is DiscoverHubUiState.Loading || (seen.last() as DiscoverHubUiState.Ready).heroPlace)

            titles.calls[1].complete(Unit)
            val shown = model.uiState.first { it is DiscoverHubUiState.Ready && it.hero.isNotEmpty() } as DiscoverHubUiState.Ready
            assertEquals(listOf(1), shown.hero.map { it.tmdbId })
        }

    /** The list the hub shows read again from outside it, as the app does on return, after the hero's read failed with it. */
    private suspend fun TestScope.listRecoversFromOutside(
        recoveredFirst: Boolean?,
    ): Triple<Flaky, HubViewModel, List<DiscoverHubUiState>> {
        val titles = Flaky()
        val sliders = FakeSliders(SliderListState.Failed(IllegalStateException("x")))
        val model = vm(sliders, titles)
        val seen = mutableListOf<DiscoverHubUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
        assertTrue(model.settled() is DiscoverHubUiState.Error)
        val before = titles.trendingReads
        titles.down = false
        if (recoveredFirst == true) model.recovered(1)
        sliders.state.value = SliderListState.Ready(listOf(slider(1, STUDIOS), slider(2, TRENDING)))
        if (recoveredFirst == false) model.recovered(1)
        model.uiState.first { it is DiscoverHubUiState.Ready && it.hero.isNotEmpty() }
        advanceUntilIdle()
        // The Trending row reads the list once; the hero reads it once more.
        assertEquals("the hero was asked for once", 2, titles.trendingReads - before)
        return Triple(titles, model, seen)
    }

    @Test
    fun `a list that comes back from outside the hub reads the hero again, with its place held from the first rows`() =
        runTest {
            val (_, _, seen) = listRecoversFromOutside(recoveredFirst = null)
            val afterRecovery = seen.dropWhile { it is DiscoverHubUiState.Error }.ready()
            assertTrue("the first rows came with the hero's place held: $afterRecovery", afterRecovery.all { it.heroPlace })
        }

    @Test
    fun `a recovery just before the list comes back does not read the hero twice`() =
        runTest { listRecoversFromOutside(recoveredFirst = true) }

    @Test
    fun `a recovery just after the list comes back does not read the hero twice`() =
        runTest { listRecoversFromOutside(recoveredFirst = false) }

    /** A server that answers some lists and not others: a read of a source in [failing] throws [error], and every read is counted by source. */
    private class Partial(
        private val inner: TitleListRepository = Titles(),
        var failing: Set<TitleSource> = emptySet(),
        var error: Throwable = java.net.ConnectException("refused"),
    ) : TitleListRepository by inner {
        val reads = mutableListOf<TitleSource>()

        /** When set, every read waits for it after it is counted, and before it answers. */
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            reads += source
            gate?.await()
            if (source in failing) throw error
            return inner.load(source, page)
        }
    }

    private fun alienSlider(id: Int) = DiscoverSlider(id, SEARCH, null, false, true, "alien")

    private fun TestScope.reachModel(
        vararg rows: DiscoverSlider,
        titles: Partial,
    ): Pair<HubViewModel, MutableList<DiscoverHubUiState>> {
        val model = vm(FakeSliders(SliderListState.Ready(rows.toList())), titles)
        val seen = mutableListOf<DiscoverHubUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
        return model to seen
    }

    /**
     * The slider list is already Ready from the other tab, so a lost connection fails each server row and leaves the studios, which ask
     * nothing: the hub has rows, but none of them came from the server. It is the failure page, as if every row had failed.
     */
    @Test
    fun `a hub whose only rows are the ones that need no server shows the failure page when the rest were unreachable`() =
        runTest {
            val titles = Partial(failing = setOf(TitleSource.Trending, TitleSource.Search("alien")))
            val (model, seen) = reachModel(slider(1, TRENDING), slider(2, STUDIOS), titles = titles)
            advanceUntilIdle()
            assertEquals(DiscoverHubUiState.Error(SeerrError.Unreachable), model.uiState.value)

            titles.failing = emptySet()
            model.recovered(1)
            advanceUntilIdle()

            val ready = model.uiState.value as DiscoverHubUiState.Ready
            assertEquals(2, ready.rows.size)
            assertFalse(ready.unreachable)
            assertTrue(seen.isNotEmpty())
        }

    @Test
    fun `a hub that kept some server rows is incomplete, and the next recovery reads the rest once with what loaded kept`() =
        runTest {
            val titles = Partial(failing = setOf(TitleSource.Trending))
            val (model, seen) = reachModel(alienSlider(1), slider(2, TRENDING), slider(3, STUDIOS), titles = titles)
            advanceUntilIdle()
            val incomplete = model.uiState.value as DiscoverHubUiState.Ready
            assertTrue(incomplete.unreachable)
            assertTrue(incomplete.couldNotReachServer())
            val before = seen.size

            titles.failing = emptySet()
            model.recovered(1)
            advanceUntilIdle()

            val complete = model.uiState.value as DiscoverHubUiState.Ready
            assertFalse(complete.unreachable)
            assertEquals("the row that failed came back", 3, complete.rows.size)
            assertTrue("what loaded stayed on screen: ${seen.drop(before)}", seen.drop(before).all { it is DiscoverHubUiState.Ready })
            assertTrue(
                "and no skeleton held the place of the hero",
                seen.drop(before).filterIsInstance<DiscoverHubUiState.Ready>().all {
                    it.rows.isNotEmpty()
                },
            )

            val reads = titles.reads.size
            model.recovered(2)
            advanceUntilIdle()
            assertEquals("a complete hub reads nothing on a later recovery", reads, titles.reads.size)
        }

    @Test
    fun `a hub whose hero alone was unreachable says so, and a recovery reads the hero without a skeleton`() =
        runTest {
            val titles = Partial(failing = setOf(TitleSource.Trending))
            val (model, seen) = reachModel(alienSlider(1), titles = titles)
            advanceUntilIdle()
            assertTrue((model.uiState.value as DiscoverHubUiState.Ready).unreachable)
            val before = seen.size

            titles.failing = emptySet()
            model.recovered(1)
            advanceUntilIdle()

            val ready = model.uiState.value as DiscoverHubUiState.Ready
            assertFalse(ready.unreachable)
            assertEquals(listOf(1), ready.hero.map { it.tmdbId })
            assertTrue(seen.drop(before).all { it is DiscoverHubUiState.Ready })
        }

    @Test
    fun `coming back reads again exactly the rows and the hero that failed, whatever they failed with, and leaves the rest`() =
        runTest {
            val server = retrofit2.HttpException(retrofit2.Response.error<Any>(500, okhttp3.ResponseBody.create(null, "")))
            val titles = Partial(failing = setOf(TitleSource.Trending, TitleSource.Search("alien")), error = server)
            val bravo = DiscoverSlider(2, SEARCH, null, false, true, "bravo")
            val (model, seen) = reachModel(alienSlider(1), bravo, slider(3, STUDIOS), titles = titles)
            advanceUntilIdle()
            val partial = model.uiState.value as DiscoverHubUiState.Ready
            assertEquals("the rows that answered", listOf(2, 3), partial.rows.map { it.row.sliderId })
            assertTrue("and no hero", partial.hero.isEmpty())
            titles.failing = emptySet()
            titles.reads.clear()
            val before = seen.size

            model.returned()
            advanceUntilIdle()

            val ready = model.uiState.value as DiscoverHubUiState.Ready
            assertEquals("every row in its place", listOf(1, 2, 3), ready.rows.map { it.row.sliderId })
            assertEquals(listOf(1), ready.hero.map { it.tmdbId })
            assertEquals(
                "exactly the failed reads, once each, and not the row that loaded",
                setOf(TitleSource.Trending, TitleSource.Search("alien")),
                titles.reads.toSet(),
            )
            assertEquals(2, titles.reads.size)
            assertTrue("no skeleton on the way: ${seen.drop(before)}", seen.drop(before).all { it is DiscoverHubUiState.Ready })

            titles.reads.clear()
            model.returned()
            advanceUntilIdle()
            assertEquals("nothing failed, so nothing is read", emptyList<TitleSource>(), titles.reads)
        }

    @Test
    fun `while a return reads again what failed nothing on screen changes, and what comes back goes in only when it has titles`() =
        runTest {
            val server = retrofit2.HttpException(retrofit2.Response.error<Any>(500, okhttp3.ResponseBody.create(null, "")))
            val titles = Partial(failing = setOf(TitleSource.Trending, TitleSource.Search("alien")), error = server)
            val bravo = DiscoverSlider(2, SEARCH, null, false, true, "bravo")
            val (model, seen) = reachModel(alienSlider(1), bravo, slider(3, STUDIOS), titles = titles)
            advanceUntilIdle()
            val shown = model.uiState.value as DiscoverHubUiState.Ready
            assertFalse("no place is held for a hero that failed", shown.heroPlace)
            titles.failing = emptySet()
            titles.reads.clear()
            val gate = CompletableDeferred<Unit>()
            titles.gate = gate
            val before = seen.size

            model.returned()
            advanceUntilIdle()

            assertEquals("both failed reads are out", 2, titles.reads.size)
            assertEquals("the shown rows, and everything else, are exactly as they were", shown, model.uiState.value)
            assertTrue("and nothing was emitted that differs: ${seen.drop(before)}", seen.drop(before).all { it == shown })

            gate.complete(Unit)
            advanceUntilIdle()

            val back = model.uiState.value as DiscoverHubUiState.Ready
            assertEquals(listOf(1, 2, 3), back.rows.map { it.row.sliderId })
            assertEquals(listOf(1), back.hero.map { it.tmdbId })
            assertTrue("the hero is there with its slides", back.heroPlace)
        }

    @Test
    fun `a row that fails again on a return changes nothing on screen`() =
        runTest {
            val server = retrofit2.HttpException(retrofit2.Response.error<Any>(500, okhttp3.ResponseBody.create(null, "")))
            val titles = Partial(failing = setOf(TitleSource.Trending, TitleSource.Search("alien")), error = server)
            val bravo = DiscoverSlider(2, SEARCH, null, false, true, "bravo")
            val (model, seen) = reachModel(alienSlider(1), bravo, slider(3, STUDIOS), titles = titles)
            advanceUntilIdle()
            val shown = model.uiState.value
            val before = seen.size

            model.returned()
            advanceUntilIdle()
            model.returned()
            advanceUntilIdle()

            assertEquals(shown, model.uiState.value)
            assertTrue("no skeleton flashed in and out: ${seen.drop(before)}", seen.drop(before).all { it == shown })
        }

    @Test
    fun `a row brought back by a return gains its later pages`() =
        runTest {
            val paged = PagedTitles(pages = 2)
            val titles = Partial(inner = paged, failing = setOf(TitleSource.Search("alien")))
            val (model, _) = reachModel(alienSlider(1), slider(2, TRENDING), titles = titles)
            advanceUntilIdle()
            titles.failing = emptySet()
            model.returned()
            advanceUntilIdle()
            val row = (model.uiState.value as DiscoverHubUiState.Ready).rows.first { it.row.sliderId == 1 }

            model.loadMore(row.row)
            advanceUntilIdle()

            val back = (model.uiState.value as DiscoverHubUiState.Ready).rows.first { it.row.sliderId == 1 } as HubRowUi.Cards
            assertEquals((1..8).toList(), back.cards.map { it.tmdbId })
            assertFalse(back.hasMore)
        }

    @Test
    fun `a failure the server answered, a 500 from one list, changes nothing and starts no reads`() =
        runTest {
            val server = retrofit2.HttpException(retrofit2.Response.error<Any>(500, okhttp3.ResponseBody.create(null, "")))
            val titles = Partial(failing = setOf(TitleSource.Trending), error = server)
            val (model, _) = reachModel(alienSlider(1), slider(2, TRENDING), slider(3, STUDIOS), titles = titles)
            advanceUntilIdle()
            val ready = model.uiState.value as DiscoverHubUiState.Ready
            assertFalse(ready.unreachable)
            assertFalse(ready.couldNotReachServer())
            val reads = titles.reads.size

            model.recovered(1)
            advanceUntilIdle()

            assertEquals(reads, titles.reads.size)
        }

    @Test
    fun `a server with no trending list never has a hero place`() =
        runTest {
            val seen = heroStates(Titles(trendingSupported = false))

            assertTrue("the rows show", seen.ready().isNotEmpty())
            assertTrue("and no state kept a place for a hero", seen.ready().none { it.heroPlace })
        }

    @Test
    fun `the hero's place is kept while it loads and filled when it answers`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val seen = heroStates(Titles(gate = gate))
            assertTrue("rows are ready with the hero still on its way", seen.ready().last().heroPlace)
            assertTrue(
                seen
                    .ready()
                    .last()
                    .hero
                    .isEmpty(),
            )

            gate.complete(Unit)
            assertEquals(
                listOf(1),
                seen
                    .ready()
                    .last()
                    .hero
                    .map { it.tmdbId },
            )
            assertTrue("the place was never taken away", seen.ready().all { it.heroPlace })
        }

    @Test
    fun `an empty answer takes the hero's place away once, and the rows stay`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val seen = heroStates(Titles(gate = gate, trendingEmpty = true))
            assertTrue(seen.ready().last().heroPlace)

            gate.complete(Unit)
            assertFalse(seen.ready().last().heroPlace)
            assertEquals(
                listOf(1),
                seen
                    .ready()
                    .last()
                    .rows
                    .map { it.row.sliderId },
            )
        }

    private fun TestScope.heroModel(scoresDelayMs: Long): Pair<HubViewModel, MutableList<DiscoverHubUiState>> {
        val titles = Titles()
        val model =
            HubViewModel(
                FakeSliders(SliderListState.Ready(listOf(slider(1, STUDIOS)))),
                HubCardLoader(titles, NoMedia),
                HubTileLoader(titles),
                HubHeroLoader(
                    titles,
                    NoMedia,
                    HubScoreSource { _, _ ->
                        delay(scoresDelayMs)
                        TitleRatings(97, 91, 7.9)
                    },
                ),
                FakeGrid(),
                dispatcher,
                HubTab.Movies,
            )
        val seen = mutableListOf<DiscoverHubUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect { seen += it } }
        return model to seen
    }

    private fun List<DiscoverHubUiState>.heroes() = filterIsInstance<DiscoverHubUiState.Ready>().last().hero

    @Test
    fun `the scores that arrive inside the wait are in the hero's first frame`() =
        runTest {
            val (_, seen) = heroModel(scoresDelayMs = HERO_SETTLE_MS - 100)

            advanceTimeBy(HERO_SETTLE_MS)
            runCurrent()

            assertEquals(listOf<TitleRatings?>(TitleRatings(97, 91, 7.9)), seen.heroes().map { it.ratings })
        }

    @Test
    fun `scores that miss the wait never move the hero that is already showing`() =
        runTest {
            val (_, seen) = heroModel(scoresDelayMs = HERO_SETTLE_MS * 2)

            advanceTimeBy(HERO_SETTLE_MS + 1)
            runCurrent()
            assertEquals("the hero shows without them", listOf(1), seen.heroes().map { it.tmdbId })
            assertEquals(listOf<TitleRatings?>(null), seen.heroes().map { it.ratings })

            advanceTimeBy(HERO_SETTLE_MS * 2)
            runCurrent()
            assertEquals("and they are not added later", listOf<TitleRatings?>(null), seen.heroes().map { it.ratings })
        }
}

private const val BROWSE_ALL_WAIT = 1_000L
private const val TRENDING = 4
private const val MOVIE_GENRES = 6
private const val STUDIOS = 8
private const val WATCHLIST = 3
private const val SEARCH = 19
