package com.cooper.binge.companion.seerr.seerr

import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import com.cooper.binge.companion.seerr.util.FakeTitleDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val DAY = 24L * 60 * 60 * 1000

class TitleCacheTest {
    private val seerr = FakeSeerrServer()
    private val dao = FakeTitleDao()
    private var healthy = true
    private var now = 1_000_000_000_000L
    private var heldRead: CountDownLatch? = null
    private var name = "Heat"
    private val refreshJob = Job()
    private val refreshScope = CoroutineScope(refreshJob + Dispatchers.Default)

    init {
        seerr.dispatcher = {
            if (healthy) {
                heldRead?.await(10, TimeUnit.SECONDS)
                FakeResponse(body = """{"title":"$name","posterPath":"/heat.jpg","releaseDate":"1995-12-15"}""")
            } else {
                FakeResponse(code = 500)
            }
        }
    }

    private fun api() =
        SeerrApiFactory(logRequests = false, testTransport = seerr::interceptor, testDispatcher = seerr::newDispatcher)
            .cached(seerr.url(), SeerrAuth.ApiKey("k3y"))

    private fun cache(behind: Boolean = false) = TitleCache(dao, { now }, refreshScope.takeIf { behind })

    private suspend fun settled() = refreshJob.children.toList().joinAll()

    private fun waitForRequests(count: Int) {
        val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (seerr.requestCount < count && System.nanoTime() < limit) Thread.sleep(5)
    }

    @Test
    fun `a persisted title answers a cold start without the network`() =
        runTest {
            val first = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals("Heat", first?.title)
            assertEquals(1, seerr.requestCount)

            val restarted = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals(first, restarted)
            assertEquals(1, seerr.requestCount)
        }

    @Test
    fun `a failed lookup is not persisted and is retried`() =
        runTest {
            healthy = false
            val cache = cache()
            assertNull(cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100))
            assertTrue(dao.rows.isEmpty())

            healthy = true
            assertEquals("Heat", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
        }

    @Test
    fun `a persisted title past its age limit is fetched again`() =
        runTest {
            cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 31 * DAY
            cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals(2, seerr.requestCount)
        }

    @Test
    fun `clear empties both the memory and the persisted layer`() =
        runTest {
            val cache = cache()
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            cache.clear()
            assertTrue(dao.rows.isEmpty())

            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals(2, seerr.requestCount)
        }

    @Test
    fun `a persisted title keeps its backdrop, synopsis and age rating`() =
        runTest {
            seerr.dispatcher = {
                FakeResponse(
                    body =
                        """
                        {"title":"Heat","posterPath":"/heat.jpg","backdropPath":"/heat-wide.jpg","overview":"A crew, a cop.",
                        "releaseDate":"1995-12-15","releases":{"results":[{"iso_3166_1":"US","release_dates":[{"certification":"R"}]}]}}
                        """.trimIndent(),
                )
            }
            val first = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals("A crew, a cop.", first?.overview)
            assertEquals("R", first?.certification)
            assertTrue(first?.backdropUrl?.endsWith("/heat-wide.jpg") == true)

            // A fresh cache reads the persisted row, so what survives is what the entity stored.
            val restarted = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals(first, restarted)
            assertEquals(1, seerr.requestCount)
        }

    @Test
    fun `a persisted title keeps its score and first genre, and a title nobody voted on has no score`() =
        runTest {
            seerr.dispatcher = {
                FakeResponse(
                    body =
                        """
                        {"title":"Heat","releaseDate":"1995-12-15","voteAverage":7.9,
                        "genres":[{"id":28,"name":"Action"},{"id":80,"name":"Crime"}]}
                        """.trimIndent(),
                )
            }
            cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            val restarted = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            assertEquals(7.9f, restarted?.rating)
            assertEquals("Action", restarted?.genre)
            assertEquals(1, seerr.requestCount)

            seerr.dispatcher = { FakeResponse(body = """{"title":"New","voteAverage":0.0,"genres":[]}""") }
            val unrated = cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 101)
            assertNull(unrated?.rating)
            assertNull(unrated?.genre)
        }

    @Test
    fun `a lookup maps to the same hydrated title wherever it is read, score and genre included`() {
        val details = SeerrMediaDetailsDto(title = "Heat", voteAverage = 7.9, genres = listOf(SeerrNamedDto(28, "Action")))

        val hydrated = details.toHydratedTitle()

        assertEquals("Heat", hydrated.title)
        assertEquals(7.9f, hydrated.rating)
        assertEquals("Action", hydrated.genre)
    }

    @Test
    fun `a title stored under a day ago makes no request`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += DAY - 1

            assertEquals("Heat", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            settled()
            assertEquals(1, seerr.requestCount)
        }

    @Test
    fun `an older title is returned at once and the next ask returns the re-read value`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 2 * DAY
            name = "Hitze"

            assertEquals("Heat", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            settled()
            assertEquals(2, seerr.requestCount)
            assertEquals("Hitze", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            assertEquals("Hitze", dao.rows[SEERR_MEDIA_TYPE_MOVIE to 100]?.title)
            assertEquals(now, dao.rows[SEERR_MEDIA_TYPE_MOVIE to 100]?.fetchedAtMillis)
        }

    @Test
    fun `an older title persisted by an earlier process is refreshed the same way`() =
        runTest {
            cache().get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 2 * DAY
            name = "Hitze"
            val restarted = cache(behind = true)

            assertEquals("Heat", restarted.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            settled()
            assertEquals("Hitze", restarted.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
        }

    @Test
    fun `a failed refresh keeps the old title and is tried again on the next ask`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 2 * DAY
            healthy = false

            assertEquals("Heat", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            settled()
            assertEquals("Heat", dao.rows[SEERR_MEDIA_TYPE_MOVIE to 100]?.title)
            assertEquals(2, seerr.requestCount)

            healthy = true
            name = "Hitze"
            assertEquals("Heat", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            settled()
            assertEquals(3, seerr.requestCount)
            assertEquals("Hitze", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
        }

    @Test
    fun `two asks for the same older title make one request`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 2 * DAY
            val gate = CountDownLatch(1)
            heldRead = gate

            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            waitForRequests(2)
            gate.countDown()
            settled()

            assertEquals(2, seerr.requestCount)
        }

    @Test
    fun `no more than a few older titles are read at once`() =
        runTest {
            val cache = cache(behind = true)
            (100..109).forEach { cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, it) }
            now += 2 * DAY
            val before = seerr.requestCount
            val gate = CountDownLatch(1)
            heldRead = gate

            (100..109).forEach { cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, it) }
            waitForRequests(before + 3)
            Thread.sleep(200)
            assertEquals(before + 3, seerr.requestCount)
            gate.countDown()
            settled()

            assertEquals(before + 10, seerr.requestCount)
        }

    @Test
    fun `a title past thirty days is fetched before it is returned, as before, even from memory`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 31 * DAY
            name = "Hitze"

            assertEquals("Hitze", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
            assertEquals(2, seerr.requestCount)
        }

    @Test
    fun `a clear during a refresh does not let the old answer back in`() =
        runTest {
            val cache = cache(behind = true)
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            now += 2 * DAY
            val gate = CountDownLatch(1)
            heldRead = gate
            cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)
            waitForRequests(2)

            cache.clear()
            gate.countDown()
            settled()

            assertTrue(dao.rows.isEmpty())
            heldRead = null
            name = "Hitze"
            assertEquals("Hitze", cache.get(api(), SEERR_MEDIA_TYPE_MOVIE, 100)?.title)
        }
}
