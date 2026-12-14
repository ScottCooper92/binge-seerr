package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.paging.testing.asSnapshot
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.title.MovieDetails
import com.cooper.binge.companion.seerr.discover.title.OwnWatchlistRepository
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.discover.title.SeriesDetails
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistPage
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFactsSource
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.awaitEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The watchlist screen's state: facts read once for each title, and a removal that goes through the title repositories and tells the screen once. */
@OptIn(ExperimentalCoroutinesApi::class)
class TvWatchlistViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val factReads = mutableListOf<Pair<TitleKind, Int>>()
    private val offList = mutableListOf<String>()
    private var failRemoval = false
    private var failFacts = false

    private val facts =
        WatchlistTitleFactsSource { kind, id ->
            factReads += kind to id
            if (failFacts) throw IOException("down")
            WatchlistTitleFacts(
                name = "Title $id",
                year = "2024",
                runtimeMinutes = 100,
                seasons = null,
                voteAverage = 7f,
                posterUrl = null,
                backdropUrl = null,
                overview = null,
                standard = VersionState(TitleAvailability.None, mayRequest = true),
                fourK = null,
                canRequest = true,
                seasonChoices = null,
                partialRequests = true,
            )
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
                if (failRemoval) throw IOException("down")
                offList += "movie-$tmdbId-$onList"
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
                offList += "tv-$tmdbId-$onList"
            }

            override suspend fun extras(tmdbId: Int): TitleExtras = error("unused")

            override suspend fun season(
                tmdbId: Int,
                seasonNumber: Int,
            ): List<SeasonEpisode> = error("unused")
        }

    private fun model() = TvWatchlistViewModel(OwnWatchlistRepository { WatchlistPage(emptyList(), 1, 1, 0) }, facts, movies, series)

    private fun own(
        id: Int,
        kind: TitleKind = TitleKind.Movie,
    ) = WatchlistEntry(kind, id, "Title $id", addedAtMillis = 1L)

    @Test
    fun aTitlesFactsAreReadOnceHoweverOftenItsCardIsSeen() =
        runTest {
            val model = model()

            model.onNeedFacts(own(1))
            model.onNeedFacts(own(1))
            runCurrent()

            assertEquals(listOf(TitleKind.Movie to 1), factReads)
            assertEquals(
                "Title 1",
                model.uiState.value.facts["Movie-1"]
                    ?.name,
            )
        }

    /** A read that failed leaves its card as the list drew it and is asked again the next time the card is seen. */
    @Test
    fun aFailedReadIsAskedAgainWhenTheCardIsSeenAgain() =
        runTest {
            val model = model()
            failFacts = true
            model.onNeedFacts(own(1))
            runCurrent()
            assertTrue(
                model.uiState.value.facts
                    .containsKey("Movie-1"),
            )
            assertNull(model.uiState.value.facts["Movie-1"])

            failFacts = false
            model.onNeedFacts(own(1))
            runCurrent()

            assertEquals(
                "Title 1",
                model.uiState.value.facts["Movie-1"]
                    ?.name,
            )
        }

    @Test
    fun removingATitleGoesThroughItsKindsRepositoryAndTellsTheScreenOnce() =
        runTest {
            val model = model()
            model.onNeedFacts(own(1))
            runCurrent()

            val event = awaitEvent(model.events)
            model.remove(own(1))
            runCurrent()
            model.remove(own(2, TitleKind.Series))
            runCurrent()

            assertEquals(TvWatchlistEvent.Removed("Movie-1"), event.await())
            assertEquals(listOf("movie-1-false", "tv-2-false"), offList)
            assertEquals(setOf("Movie-1", "Series-2"), model.uiState.value.removed)
            assertNull(model.uiState.value.removing)
        }

    @Test
    fun aRefusedRemovalIsKeptForTheSheetToSayAndTheTitleStays() =
        runTest {
            val model = model()
            failRemoval = true

            model.remove(own(1))
            runCurrent()

            assertEquals("Movie-1", model.uiState.value.removalFailed)
            assertTrue(
                model.uiState.value.removed
                    .isEmpty(),
            )
            assertNull(model.uiState.value.removing)

            failRemoval = false
            model.remove(own(1))
            runCurrent()

            assertNull(model.uiState.value.removalFailed)
            assertEquals(setOf("Movie-1"), model.uiState.value.removed)
        }

    /** A title the media server lists cannot be taken off by Seerr, so asking changes nothing. */
    @Test
    fun aMediaServerTitleIsNeverAskedToBeRemoved() =
        runTest {
            val model = model()

            model.remove(WatchlistEntry(TitleKind.Movie, 9, "Plex", addedAtMillis = null))
            runCurrent()

            assertTrue(offList.isEmpty())
            assertNull(model.uiState.value.removing)
        }

    /** Seerr pages by offset over the live list, so a removal moves every later title up: the one that crossed the boundary is not skipped. */
    @Test
    fun aRemovalDoesNotMakeTheNextPageSkipATitle() =
        runTest {
            val server = (1..60).toMutableList()
            val model =
                TvWatchlistViewModel(
                    OwnWatchlistRepository { page ->
                        val from = (page - 1) * 20
                        WatchlistPage(server.drop(from).take(20).map { own(it) }, page, (server.size + 19) / 20, server.size)
                    },
                    facts,
                    movies
                        .let { real ->
                            object : TitleDetailsRepository by real {
                                override suspend fun setWatchlist(
                                    tmdbId: Int,
                                    title: String,
                                    onList: Boolean,
                                ) {
                                    server.remove(tmdbId)
                                }
                            }
                        },
                    series,
                )

            val shown =
                model.entries.asSnapshot {
                    scrollTo(39)
                    model.remove(own(3))
                    runCurrent()
                    scrollTo(57)
                }

            assertEquals((1..60).filter { it != 3 }, shown.map { it.tmdbId })
        }

    /** A request changes what the server allows, so the title's facts are read again and the sheet stops offering what is done. */
    @Test
    fun aRequestMakesTheTitlesFactsBeReadAgain() =
        runTest {
            var requested = false
            val source =
                object : WatchlistTitleFactsSource {
                    override suspend fun load(
                        kind: TitleKind,
                        tmdbId: Int,
                    ) = facts.load(kind, tmdbId)

                    override suspend fun reload(
                        kind: TitleKind,
                        tmdbId: Int,
                    ) = facts.load(kind, tmdbId)?.let {
                        if (requested) it.copy(standard = VersionState(TitleAvailability.Pending, mayRequest = false)) else it
                    }
                }
            val model = TvWatchlistViewModel(OwnWatchlistRepository { WatchlistPage(emptyList(), 1, 1, 0) }, source, movies, series)
            val entry = own(1)
            model.onNeedFacts(entry)
            runCurrent()
            assertNotNull(entry.requestTarget(model.uiState.value.facts["Movie-1"]))

            requested = true
            model.requested(entry, RequestResult.Created)
            runCurrent()

            assertEquals(
                TitleAvailability.Pending,
                model.uiState.value.facts["Movie-1"]
                    ?.standard
                    ?.availability,
            )
            assertNull(entry.requestTarget(model.uiState.value.facts["Movie-1"]))
        }
}
