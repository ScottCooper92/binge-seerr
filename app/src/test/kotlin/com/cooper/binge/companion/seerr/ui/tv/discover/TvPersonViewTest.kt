package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.person.PersonCredits
import com.cooper.binge.companion.seerr.discover.person.PersonDetails
import com.cooper.binge.companion.seerr.discover.person.SeerrPersonRepository
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.person.PersonCreditsState
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageUiState
import com.cooper.binge.companion.seerr.util.FakeRequest
import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale

private val JSON = headersOf("Content-Type", "application/json")
private const val BACKDROP = "https://image.tmdb.org/t/p/w1280/avengers.jpg"

private const val CREDITS =
    """{"id":3223,"cast":[
        {"adult":false,"backdropPath":"/nbk.jpg","id":3,"mediaType":"movie","title":"Natural Born Killers","voteCount":2400,"popularity":15.2,"character":"Wayne Gale","creditId":"c0"},
        {"adult":false,"backdropPath":null,"id":1,"mediaType":"movie","title":"No Backdrop","character":"A","creditId":"c1"},
        {"adult":false,"backdropPath":"/avengers.jpg","id":24428,"mediaType":"movie","title":"The Avengers","voteCount":31000,"character":"Tony Stark","creditId":"c2"}
    ],"crew":[]}"""

/**
 * What the TV person page is given for a person whose credits come from a server's own response, through the real client and repository: the
 * hero gets the backdrop as an image URL, and the portrait steps aside for it, since its wash would paint over it (#3092).
 */
@RunWith(RobolectricTestRunner::class)
class TvPersonViewTest {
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

    private fun person() =
        PersonDetails(
            3223,
            "Robert Downey Jr.",
            "Acting",
            "A bio.",
            null,
            null,
            "New York City",
            emptyList(),
            null,
            null,
            null,
            null,
            "https://img/p.jpg",
            "https://seerr/person/3223",
        )

    private fun view(credits: (suspend () -> PersonCreditsState)): TvPersonView {
        seerr.dispatcher = ::route
        val state = runBlocking { PersonPageUiState.Ready(person(), credits()) }
        return state.toTvView(RuntimeEnvironment.getApplication().resources, Locale.US, onRetryCredits = {})
    }

    private suspend fun readCredits(): PersonCreditsState {
        seerr.dispatcher = ::route
        return factory.anonymous(seerr.url()) { api ->
            PersonCreditsState.Ready(
                SeerrPersonRepository(api = { api }, serverUrl = { "https://seerr.example/" }, io = Dispatchers.Unconfined).credits(3223),
            )
        }
    }

    @Test
    fun `credits that carry a backdrop path give the hero a backdrop URL and take the portrait off it`() {
        val shown = view { readCredits() }

        assertEquals(BACKDROP, shown.detail.backdropUrl)
        assertNull(shown.detail.portraitUrl)
        assertEquals("https://img/p.jpg", shown.detail.insetUrl)
    }

    @Test
    fun `while the credits load the hero holds back all art`() {
        val shown = view { PersonCreditsState.Loading }

        assertNull(shown.detail.backdropUrl)
        assertNull(shown.detail.portraitUrl)
        assertNull(shown.detail.insetUrl)
    }

    @Test
    fun `credits that failed leave the portrait`() {
        val shown = view { PersonCreditsState.Error(SeerrError.Unreachable) }

        assertNull(shown.detail.backdropUrl)
        assertEquals("https://img/p.jpg", shown.detail.portraitUrl)
        assertNull(shown.detail.insetUrl)
    }

    @Test
    fun `credits with no backdrop leave the portrait`() {
        val shown = view { PersonCreditsState.Ready(PersonCredits(emptyList(), emptyList())) }

        assertNull(shown.detail.backdropUrl)
        assertEquals("https://img/p.jpg", shown.detail.portraitUrl)
        assertNull(shown.detail.insetUrl)
    }
}
