package com.cooper.binge.companion.seerr.discover.sliders

import com.cooper.binge.companion.seerr.di.HubsModule
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.MovieDetails
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.discover.title.SeriesDetails
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.ui.discover.title.seriesFixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import javax.inject.Singleton

/** What a television hub reads of a focused title: the mapping for each kind, that a read that worked is kept, and that one that failed is not. */
class SeerrHubTitleExtrasTest {
    private class Movies(
        var failing: Boolean = false,
        var tagline: String? = null,
    ) : TitleDetailsRepository {
        var reads = 0

        override suspend fun movie(tmdbId: Int): MovieDetails {
            reads++
            if (failing) throw IOException("down")
            return movieFixture().copy(tagline = tagline)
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

    private class Shows(
        var tagline: String? = null,
    ) : SeriesDetailsRepository {
        var reads = 0

        override suspend fun series(tmdbId: Int): SeriesDetails {
            reads++
            return seriesFixture().copy(tagline = tagline)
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

        override suspend fun extras(tmdbId: Int): TitleExtras = error("unused")

        override suspend fun season(
            tmdbId: Int,
            seasonNumber: Int,
        ): List<SeasonEpisode> = error("unused")
    }

    @Test
    fun `a film's extras are its synopsis, runtime and certification`() =
        runTest {
            val extras = SeerrHubTitleExtras(Movies(), Shows()).load(TitleKind.Movie, 603)

            assertEquals(
                HubTitleExtras(
                    "A hacker.",
                    "1999",
                    136,
                    null,
                    "R",
                    voteAverage = 8.2f,
                    backdropUrl = movieFixture().backdropUrl,
                    genres = movieFixture().genres,
                ),
                extras,
            )
        }

    @Test
    fun `a show's extras are its synopsis, seasons and certification, with no runtime`() =
        runTest {
            val extras = SeerrHubTitleExtras(Movies(), Shows()).load(TitleKind.Series, 1399)

            assertEquals("A story.", extras?.overview)
            assertEquals("2011", extras?.year)
            assertNull(extras?.runtimeMinutes)
            assertEquals(2, extras?.seasons)
            assertEquals("TV-MA", extras?.certification)
        }

    @Test
    fun `a film's tagline and a show's come with their extras`() =
        runTest {
            val source = SeerrHubTitleExtras(Movies(tagline = "Free your mind."), Shows(tagline = "Winter is coming."))

            assertEquals("Free your mind.", source.load(TitleKind.Movie, 603)?.tagline)
            assertEquals("Winter is coming.", source.load(TitleKind.Series, 1399)?.tagline)
        }

    @Test
    fun `a title's rating is the detail's, the value its page shows, whatever the list said`() =
        runTest {
            val source = SeerrHubTitleExtras(Movies(), Shows())

            assertEquals(movieFixture().voteAverage?.toFloat(), source.load(TitleKind.Movie, 603)?.voteAverage)
            assertEquals(seriesFixture().voteAverage?.toFloat(), source.load(TitleKind.Series, 1399)?.voteAverage)
        }

    @Test
    fun `a title the server gave no tagline has none`() =
        runTest {
            assertNull(SeerrHubTitleExtras(Movies(), Shows()).load(TitleKind.Movie, 603)?.tagline)
        }

    @Test
    fun `a title read once is not read again`() =
        runTest {
            val movies = Movies()
            val source = SeerrHubTitleExtras(movies, Shows())

            source.load(TitleKind.Movie, 603)
            source.load(TitleKind.Movie, 603)

            assertEquals(1, movies.reads)
        }

    @Test
    fun `what was kept is read again once the source is told the language changed`() =
        runTest {
            val movies = Movies()
            val source = SeerrHubTitleExtras(movies, Shows())

            source.load(TitleKind.Movie, 603)
            source.forget()
            source.load(TitleKind.Movie, 603)

            assertEquals(2, movies.reads)
        }

    @Test
    fun `a failed read answers null and is asked again rather than kept`() =
        runTest {
            val movies = Movies(failing = true)
            val source = SeerrHubTitleExtras(movies, Shows())

            assertNull(source.load(TitleKind.Movie, 603))
            movies.failing = false
            assertEquals("A hacker.", source.load(TitleKind.Movie, 603)?.overview)
            assertEquals(2, movies.reads)
        }

    @Test
    fun `two loaders do not share what they kept`() =
        runTest {
            val movies = Movies()

            SeerrHubTitleExtras(movies, Shows()).load(TitleKind.Movie, 603)
            SeerrHubTitleExtras(movies, Shows()).load(TitleKind.Movie, 603)

            assertEquals(2, movies.reads)
        }

    @Test
    fun `the module provides a loader per hub so nothing outlives the server it came from`() {
        val provider = HubsModule::class.java.declaredMethods.single { it.name == "hubTitleExtras" }

        assertFalse(provider.isAnnotationPresent(Singleton::class.java))
    }

    @Test
    fun `a title's backdrop and genre names come with its extras, for a card whose list had none`() =
        runTest {
            val source = SeerrHubTitleExtras(Movies(), Shows())

            assertEquals(movieFixture().backdropUrl, source.load(TitleKind.Movie, 603)?.backdropUrl)
            assertEquals(movieFixture().genres, source.load(TitleKind.Movie, 603)?.genres)
            assertEquals(seriesFixture().backdropUrl, source.load(TitleKind.Series, 1399)?.backdropUrl)
            assertEquals(seriesFixture().genres, source.load(TitleKind.Series, 1399)?.genres)
        }
}
