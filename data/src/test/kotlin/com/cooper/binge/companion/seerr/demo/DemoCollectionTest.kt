package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FULL_ID = 9500
private const val QUIET_ID = 9501
private const val BARE_ID = 9502
private const val UPCOMING_ID = 9599

/** The demo serves a collection with all of its page, one with its films and poster only, and one with nothing but its films. */
class DemoCollectionTest {
    private val apis = SeerrApiFactory(logRequests = false)

    private fun demo(block: suspend (SeerrApi) -> Unit) = runTest { apis.anonymous(DEMO_ORIGIN, block) }

    @Test
    fun `the demo has a collection with an overview and artwork, one with artwork only and one with neither`() =
        demo { api ->
            val full = api.collection(FULL_ID)
            val quiet = api.collection(QUIET_ID)
            val bare = api.collection(BARE_ID)

            assertTrue(!full.overview.isNullOrBlank() && full.posterPath != null && full.backdropPath != null)
            assertTrue(quiet.overview == null && quiet.posterPath != null && quiet.backdropPath == null)
            assertTrue(bare.overview == null && bare.posterPath == null && bare.backdropPath == null)
            assertTrue(listOf(full, quiet, bare).all { it.parts.isNotEmpty() })
        }

    @Test
    fun `no film is in two collections`() =
        demo { api ->
            val ids = listOf(FULL_ID, QUIET_ID, BARE_ID).flatMap { id -> api.collection(id).parts.mapNotNull { it.id } }

            assertEquals(ids.size, ids.distinct().size)
            assertTrue(ids.isNotEmpty())
        }

    @Test
    fun `the upcoming film opens as itself with its release date`() =
        demo { api ->
            val film = api.movieDetails(UPCOMING_ID)

            assertEquals("The Demo Collection: Next Chapter", film.title)
            assertEquals("2099-01-01", film.releaseDate)
        }
}
