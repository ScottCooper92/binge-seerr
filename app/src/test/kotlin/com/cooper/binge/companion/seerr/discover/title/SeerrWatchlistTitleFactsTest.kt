package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.ui.discover.title.seriesFixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** What a watchlist card reads of a title: the page's own facts for each kind, what decides that it can be requested, and that only a read that worked is kept. */
class SeerrWatchlistTitleFactsTest {
    private class Movies(
        var failing: Boolean = false,
        var movie: MovieDetails = movieFixture(),
    ) : TitleDetailsRepository {
        var reads = 0

        override suspend fun movie(tmdbId: Int): MovieDetails {
            reads++
            if (failing) throw IOException("down")
            return movie
        }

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
        ) = error("unused")

        override suspend fun collectionParts(collectionId: Int): List<TitleResult> = error("unused")

        override suspend fun extras(
            kind: TitleKind,
            tmdbId: Int,
        ): TitleExtras = error("unused")
    }

    private class Shows : SeriesDetailsRepository {
        override suspend fun series(tmdbId: Int): SeriesDetails = seriesFixture()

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
        ) = error("unused")

        override suspend fun extras(tmdbId: Int): TitleExtras = error("unused")

        override suspend fun season(
            tmdbId: Int,
            seasonNumber: Int,
        ): List<SeasonEpisode> = error("unused")
    }

    @Test
    fun aFilmsFactsAreItsYearRuntimeAndRating() =
        runTest {
            val facts = SeerrWatchlistTitleFacts(Movies(), Shows()).load(TitleKind.Movie, 603)

            assertEquals(movieFixture().title, facts?.name)
            assertEquals(movieFixture().runtimeMinutes, facts?.runtimeMinutes)
            assertNull(facts?.seasons)
            assertEquals(movieFixture().voteAverage?.toFloat(), facts?.voteAverage)
        }

    @Test
    fun aShowsFactsAreItsSeasonsInPlaceOfARuntime() =
        runTest {
            val facts = SeerrWatchlistTitleFacts(Movies(), Shows()).load(TitleKind.Series, 1396)

            assertEquals(seriesFixture().seasonCount, facts?.seasons)
            assertNull(facts?.runtimeMinutes)
        }

    /** A title can be requested when the account may request that kind at all and a version is still open. */
    @Test
    fun aTitleIsRequestableOnlyWhereAVersionIsOpenAndTheAccountMay() {
        val open = VersionState(TitleAvailability.None, mayRequest = true)
        val held = VersionState(TitleAvailability.Available, mayRequest = false)
        val base = factsOf(standard = open)

        assertTrue(base.requestable)
        assertFalse(base.copy(canRequest = false).requestable)
        assertFalse(base.copy(standard = held).requestable)
        assertTrue(base.copy(standard = held, fourK = open).requestable)
    }

    /** The standard version's state is the card's status, and the 4K one's only while the standard has nothing. */
    @Test
    fun theStatusIsTheStandardVersionsThenThe4kOne() {
        val held = VersionState(TitleAvailability.Available, mayRequest = false)
        val pending = VersionState(TitleAvailability.Pending, mayRequest = false)
        val none = VersionState(TitleAvailability.None, mayRequest = true)

        assertEquals(TitleAvailability.Available, factsOf(standard = held, fourK = pending).availability)
        assertEquals(TitleAvailability.Pending, factsOf(standard = none, fourK = pending).availability)
        assertEquals(TitleAvailability.None, factsOf(standard = none).availability)
    }

    @Test
    fun aReadThatWorkedIsKeptAndOneThatFailedIsNot() =
        runTest {
            val movies = Movies(failing = true)
            val source = SeerrWatchlistTitleFacts(movies, Shows())

            assertNull(source.load(TitleKind.Movie, 603))
            movies.failing = false
            assertEquals(movieFixture().title, source.load(TitleKind.Movie, 603)?.name)
            source.load(TitleKind.Movie, 603)

            assertEquals(2, movies.reads)
        }

    private fun factsOf(
        standard: VersionState,
        fourK: VersionState? = null,
    ) = WatchlistTitleFacts(
        name = "Title",
        year = "2024",
        runtimeMinutes = 100,
        seasons = null,
        voteAverage = 7f,
        posterUrl = null,
        backdropUrl = null,
        overview = null,
        standard = standard,
        fourK = fourK,
        canRequest = true,
        seasonChoices = null,
        partialRequests = true,
    )
}
