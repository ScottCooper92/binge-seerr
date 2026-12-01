package com.cooper.binge.companion.seerr.discover.sliders

import com.cooper.binge.companion.seerr.discover.GenreTile
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitlePage
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HubCardLoaderTest {
    private fun result(
        kind: TitleKind,
        id: Int,
    ) = TitleResult(kind, id, "t$id", "2020", "/p$id.jpg", null, null, null, TitleAvailability.Available, null)

    @Test
    fun `a title's score becomes the card's rating and an unrated title has none`() {
        val rated = result(TitleKind.Movie, 1).copy(rating = 7.74)
        val unrated = result(TitleKind.Movie, 2).copy(rating = 0.0)
        val unknown = result(TitleKind.Movie, 3).copy(rating = null)
        assertEquals(7.74f, rated.toCard("https://s/").rating)
        assertEquals(null, unrated.toCard("https://s/").rating)
        assertEquals(null, unknown.toCard("https://s/").rating)
    }

    private class FakeTitles(
        private val results: List<TitleResult>,
        private val supported: Boolean = true,
        private val names: Map<Int, String>? = emptyMap(),
        private val totalPages: Int = 1,
    ) : TitleListRepository {
        var loaded: TitleSource? = null
        var nameReads = 0
        val pagesAsked = mutableListOf<Int>()

        override suspend fun genreNames(kind: TitleKind): Map<Int, String> {
            nameReads++
            return names ?: error("no names")
        }

        override suspend fun supports(source: TitleSource) = supported

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage {
            loaded = source
            pagesAsked += page
            return TitlePage(results, page, totalPages)
        }

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()
    }

    @Test
    fun `a card carries the list's synopsis, backdrop and up to three genre names`() {
        val full =
            result(TitleKind.Movie, 1).copy(
                overview = "A story.",
                backdropPath = "/b1.jpg",
                genreIds = listOf(28, 18, 35, 16, 99),
            )
        val card = full.toCard("https://s/", mapOf(28 to "Action", 18 to "Drama", 35 to "Comedy", 16 to "Animation"))
        assertEquals("A story.", card.overview)
        assertEquals("https://image.tmdb.org/t/p/w1280/b1.jpg", card.backdropUrl)
        assertEquals(listOf("Action", "Drama", "Comedy"), card.genres)
    }

    @Test
    fun `a title with no synopsis, backdrop or genres gets none, and a blank synopsis is none`() {
        val bare = result(TitleKind.Movie, 1).copy(overview = "  ", backdropPath = "")
        val card = bare.toCard("https://s/")
        assertEquals(null, card.overview)
        assertEquals(null, card.backdropUrl)
        assertEquals(emptyList<String>(), card.genres)
    }

    @Test
    fun `the loader names a row's genres and reads the names once for the rows that follow`() =
        runTest {
            val titles = FakeTitles(listOf(result(TitleKind.Movie, 1).copy(genreIds = listOf(28))), names = mapOf(28 to "Action"))
            val loader = HubCardLoader(titles, FakeMedia())

            val first = loader.load(HubRow.Trending(1, null, HubTab.Movies))
            loader.load(HubRow.Popular(2, null, HubTab.Movies))

            assertEquals(listOf("Action"), first.single().genres)
            assertEquals(1, titles.nameReads)
        }

    @Test
    fun `a server that cannot name genres still gives the row, without a genre line`() =
        runTest {
            val titles = FakeTitles(listOf(result(TitleKind.Movie, 1).copy(genreIds = listOf(28))), names = null)

            val cards = HubCardLoader(titles, FakeMedia()).load(HubRow.Trending(1, null, HubTab.Movies))

            assertEquals(listOf(1), cards.map { it.tmdbId })
            assertEquals(emptyList<String>(), cards.single().genres)
        }

    private fun movies(count: Int) = List(count) { result(TitleKind.Movie, it + 1) }

    @Test
    fun `a row with a grid keeps ten titles for the page and a row without one keeps the whole page`() =
        runTest {
            val titles = FakeTitles(movies(20))
            val loader = HubCardLoader(titles, FakeMedia())

            assertEquals(10, loader.load(HubRow.Popular(1, null, HubTab.Movies)).size)
            assertEquals(20, loader.load(HubRow.Search(2, null, HubTab.Movies, "alien")).size)
        }

    @Test
    fun `a page of a row says whether its list goes on`() =
        runTest {
            val row = HubRow.Search(1, null, HubTab.Movies, "alien")
            val loader = HubCardLoader(FakeTitles(movies(3), totalPages = 2), FakeMedia())

            assertTrue(checkNotNull(loader.loadPage(row, 1)).hasMore)
            assertEquals(false, checkNotNull(loader.loadPage(row, 2)).hasMore)
        }

    @Test
    fun `a page asks for the page it was given and keeps only the hub's own kind`() =
        runTest {
            val titles =
                FakeTitles(listOf(result(TitleKind.Movie, 1), result(TitleKind.Series, 2), result(TitleKind.Person, 3)), totalPages = 3)

            val page = HubCardLoader(titles, FakeMedia()).loadPage(HubRow.Search(1, null, HubTab.Movies, "x"), 2)

            assertEquals(listOf(2), titles.pagesAsked)
            assertEquals(listOf(1), checkNotNull(page).cards.map { it.tmdbId })
        }

    @Test
    fun `a row with no list, or one the server cannot serve, has no page`() =
        runTest {
            assertEquals(null, HubCardLoader(FakeTitles(movies(3)), FakeMedia()).loadPage(HubRow.Genres(1, null, HubTab.Movies), 1))
            assertEquals(
                null,
                HubCardLoader(FakeTitles(movies(3), supported = false), FakeMedia()).loadPage(HubRow.Trending(1, null, HubTab.Movies), 1),
            )
        }

    @Test
    fun `only a row with a list and no grid pages in place`() {
        assertTrue(HubRow.Search(1, null, HubTab.Movies, "x").pagesInPlace())
        assertTrue(HubRow.Keywords(2, null, HubTab.Movies, listOf(1, 2)).pagesInPlace())
        assertTrue(HubRow.Streaming(3, null, HubTab.Movies, "GB", listOf(8, 9)).pagesInPlace())
        assertEquals(false, HubRow.Popular(4, null, HubTab.Movies).pagesInPlace())
        assertEquals(false, HubRow.Keywords(5, null, HubTab.Movies, listOf(1)).pagesInPlace())
        assertEquals(false, HubRow.RecentlyAdded(6, null, HubTab.Movies).pagesInPlace())
        assertEquals(false, HubRow.Genres(7, null, HubTab.Movies).pagesInPlace())
    }

    private class FakeMedia(
        val added: List<SeerrRequestMediaDto> = emptyList(),
        val requested: List<SeerrRequestMediaDto> = emptyList(),
        val missing: Set<Int> = emptySet(),
    ) : HubMediaSource {
        override suspend fun serverUrl() = "https://s/"

        override suspend fun recentlyAdded() = added

        override suspend fun recentRequests() = requested

        override suspend fun hydrate(
            mediaType: String,
            tmdbId: Int,
        ) = if (tmdbId in missing) null else HydratedTitle("n$tmdbId", "https://img/$tmdbId", "2021")
    }

    private fun ref(
        id: Int,
        type: String,
    ) = SeerrRequestMediaDto(tmdbId = id, mediaType = type)

    @Test
    fun `a title row keeps the hub's kind and builds a poster url`() =
        runTest {
            val titles = FakeTitles(listOf(result(TitleKind.Movie, 1), result(TitleKind.Series, 2)))
            val cards = HubCardLoader(titles, FakeMedia()).load(HubRow.Trending(1, null, HubTab.Movies))
            assertEquals(listOf(1), cards.map { it.tmdbId })
            assertTrue(
                cards
                    .single()
                    .artworkUrl
                    .orEmpty()
                    .endsWith("/p1.jpg"),
            )
            assertEquals("https://s/movie/1", cards.single().webUrl)
            assertEquals(TitleSource.Trending, titles.loaded)
        }

    @Test
    fun `a row the server lacks has no cards and asks for nothing`() =
        runTest {
            val titles = FakeTitles(listOf(result(TitleKind.Movie, 1)), supported = false)
            assertTrue(HubCardLoader(titles, FakeMedia()).load(HubRow.Trending(1, null, HubTab.Movies)).isEmpty())
            assertEquals(null, titles.loaded)
        }

    @Test
    fun `recently added keeps one kind once each and drops a title that did not hydrate`() =
        runTest {
            val media =
                FakeMedia(
                    added = listOf(ref(1, "movie"), ref(1, "movie"), ref(2, "tv"), ref(3, "movie"), ref(4, "movie")),
                    missing = setOf(3),
                )
            val cards = HubCardLoader(FakeTitles(emptyList()), media).load(HubRow.RecentlyAdded(1, null, HubTab.Movies))
            assertEquals(listOf(1, 4), cards.map { it.tmdbId })
            assertEquals("n1", cards.first().name)
            assertEquals("https://s/movie/4", cards.last().webUrl)
        }

    @Test
    fun `recent requests read the request list for the series hub`() =
        runTest {
            val media = FakeMedia(requested = listOf(ref(1, "movie"), ref(2, "tv")))
            val cards = HubCardLoader(FakeTitles(emptyList()), media).load(HubRow.RecentRequests(1, null, HubTab.Series))
            assertEquals(listOf(2), cards.map { it.tmdbId })
            assertEquals(TitleKind.Series, cards.single().kind)
        }

    @Test
    fun `a tile row has no cards`() =
        runTest {
            assertTrue(HubCardLoader(FakeTitles(emptyList()), FakeMedia()).load(HubRow.Genres(1, null, HubTab.Movies)).isEmpty())
        }

    @Test
    fun `a title that is only in 4K shows its 4K status on a recently added card`() =
        runTest {
            val only4k = SeerrRequestMediaDto(tmdbId = 1, mediaType = "movie", status4k = SeerrMediaStatusCode.Available)
            val media = FakeMedia(added = listOf(only4k))
            val cards = HubCardLoader(FakeTitles(emptyList()), media).load(HubRow.RecentlyAdded(1, null, HubTab.Movies))
            assertEquals(TitleAvailability.Available, cards.single().availability)
        }
}
