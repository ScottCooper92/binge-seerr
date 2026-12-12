package com.cooper.binge.companion.seerr.discover.person

import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.util.FakeRequest
import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

private val JSON = headersOf("Content-Type", "application/json")

/** A credit as a server's `combined_credits` sends it: with the fields this app does not read, and the title's `backdropPath`. */
private const val CREDITS =
    """{"id":3223,"cast":[
        {"adult":false,"backdropPath":"/nbk.jpg","id":3,"mediaType":"movie","title":"Natural Born Killers","voteCount":2400,"popularity":15.2,"character":"Wayne Gale","creditId":"c0"},
        {"adult":false,"backdropPath":null,"genreIds":[28],"id":1,"mediaType":"movie","title":"No Backdrop","posterPath":"/p1.jpg","voteAverage":7.1,"voteCount":900,"popularity":10.5,"character":"A","creditId":"c1","originalLanguage":"en","originalTitle":"No Backdrop","overview":"x","releaseDate":"2008-05-02","video":false,"order":0,"mediaInfo":null},
        {"adult":false,"backdropPath":"/avengers.jpg","genreIds":[28],"id":24428,"mediaType":"movie","title":"The Avengers","posterPath":"/p2.jpg","voteAverage":7.7,"voteCount":31000,"popularity":90.1,"character":"Tony Stark","creditId":"c2","originalLanguage":"en","originalTitle":"The Avengers","overview":"x","releaseDate":"2012-04-25","video":false,"order":1,"mediaInfo":null}
    ],"crew":[]}"""

/** The credits the person page reads, through the real client and repository: the backdrop reaches the page's model as an image URL. */
class SeerrPersonBackdropTest {
    private val seerr = FakeSeerrServer()
    private val factory = SeerrApiFactory(logRequests = false, testTransport = seerr::interceptor, testDispatcher = seerr::newDispatcher)

    @After
    fun tearDown() {
        seerr.awaitIdle()
        seerr.close()
    }

    private fun route(request: FakeRequest): FakeResponse =
        when (request.url.encodedPath) {
            "/api/v1/person/3223/combined_credits" -> FakeResponse(headers = JSON, body = CREDITS)
            else -> FakeResponse(code = 404)
        }

    @Test
    fun `a credits response carrying backdrop paths gives the page the best known title`() {
        seerr.dispatcher = ::route
        val credits =
            runBlocking {
                factory.anonymous(seerr.url()) { api ->
                    SeerrPersonRepository(
                        api = { api },
                        serverUrl = { "https://seerr.example/" },
                        io = Dispatchers.Unconfined,
                    ).credits(3223)
                }
            }

        assertEquals(
            listOf("https://image.tmdb.org/t/p/w1280/nbk.jpg", null, "https://image.tmdb.org/t/p/w1280/avengers.jpg"),
            credits.cast.map { it.backdropUrl },
        )
        assertEquals("https://image.tmdb.org/t/p/w1280/avengers.jpg", credits.heroBackdrop("Acting"))
    }

    @Test
    fun `a credit carries its year, synopsis and genres, and a bare one carries none`() {
        seerr.dispatcher = ::route
        val credits =
            runBlocking {
                factory.anonymous(seerr.url()) { api ->
                    SeerrPersonRepository(
                        api = { api },
                        serverUrl = { "https://seerr.example/" },
                        io = Dispatchers.Unconfined,
                    ).credits(3223)
                }
            }

        val avengers = credits.cast.single { it.tmdbId == 24428 }
        assertEquals("2012", avengers.year)
        assertEquals("x", avengers.overview)
        assertEquals(listOf(28), avengers.genreIds)
        val bare = credits.cast.single { it.tmdbId == 3 }
        assertEquals(null, bare.year)
        assertEquals(null, bare.overview)
        assertEquals(emptyList<Int>(), bare.genreIds)
    }
}
