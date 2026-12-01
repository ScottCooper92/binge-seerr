package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestBody
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two states the television title page needs that the sheet states list does not hold: a quota spent and a send the server refuses. */
class DemoTvTitleStatesTest {
    private val apis = SeerrApiFactory(logRequests = false)

    private fun demo(block: suspend (SeerrApi) -> Unit) = runTest { apis.anonymous(DEMO_ORIGIN, block) }

    @Test
    fun `an administrator has no quota`() =
        demo { api ->
            val quota = api.userQuota(DEMO_USER_ID)

            assertNull(quota.movie)
            assertNull(quota.tv)
        }

    @Test
    fun `a requester has films left and no shows`() =
        demo { api ->
            apis.viewDemoAs(true)

            val quota = api.userQuota(DEMO_USER_ID)

            assertTrue(checkNotNull(quota.movie?.remaining) > 0)
            assertEquals(0, quota.tv?.remaining)
            assertNotNull(quota.tv?.limit)
            assertNotNull(quota.tv?.days)
        }

    @Test
    fun `the films a requester asks for use up the film quota`() =
        demo { api ->
            apis.viewDemoAs(true)
            val before = checkNotNull(api.userQuota(DEMO_USER_ID).movie?.remaining)

            api.requestMedia(SeerrRequestBody("movie", ELEPHANTS_DREAM))

            assertEquals(before - 1, api.userQuota(DEMO_USER_ID).movie?.remaining)
        }

    @Test
    fun `the refused title answers a bad gateway and holds no request after`() =
        demo { api ->
            val answer = api.requestMedia(SeerrRequestBody("movie", DEMO_REFUSED_TMDB_ID))

            assertEquals(502, answer.code())
            val held = api.movieDetails(DEMO_REFUSED_TMDB_ID).mediaInfo?.requests.orEmpty()
            assertTrue(held.isEmpty())
        }

    @Test
    fun `the spent quota show has nothing asked for and the placeholders are in the catalogue`() =
        demo { api ->
            val info = api.tvDetails(DEMO_QUOTA_TMDB_ID).mediaInfo

            assertEquals(SeerrMediaStatusCode.Unknown, info?.status ?: SeerrMediaStatusCode.Unknown)
            assertEquals(2, DEMO_TITLES.single { it.tmdbId == DEMO_QUOTA_TMDB_ID }.seasons)
            assertTrue(DEMO_TITLES.single { it.tmdbId == DEMO_REFUSED_TMDB_ID }.isMovie)
        }

    private companion object {
        const val ELEPHANTS_DREAM = 900_001
    }
}
