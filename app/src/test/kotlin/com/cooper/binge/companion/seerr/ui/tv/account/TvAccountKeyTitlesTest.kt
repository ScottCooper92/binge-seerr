package com.cooper.binge.companion.seerr.ui.tv.account

import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRowExtras
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private fun request(
    id: Int,
    tmdbId: Int,
    type: RequestMediaType = RequestMediaType.Movie,
) = RequestItem(
    id = id,
    tmdbId = tmdbId,
    mediaType = type,
    title = "Title",
    posterUrl = null,
    year = null,
    requestedBy = null,
    requestedById = null,
    requestedAtMillis = null,
    status = null,
    mediaStatus = null,
    download = null,
    seasonNumbers = emptyList(),
    is4k = false,
)

/** The account page keys its cards by request, so the details cache, which is keyed by kind and TMDB id, is reached through a map from the one to the other. */
class TvAccountKeyTitlesTest {
    @Test
    fun twoRequestsForOneTitleBothMapToThatTitle() {
        val keyTitles = accountKeyTitles(listOf(request(1, 5), request(2, 5)), emptyList(), emptyList())

        assertEquals(2, keyTitles.size)
        assertEquals(setOf(TitleKind.Movie to 5), keyTitles.values.toSet())
    }

    @Test
    fun aShowsRequestMapsToASeriesAndEachRowsCardsToTheirTitles() {
        val keyTitles =
            accountKeyTitles(
                requests = listOf(request(1, 7, RequestMediaType.Tv)),
                watchlist = listOf(TitleCardItem(603, RequestMediaType.Movie, "A", null)),
                recentlyWatched = listOf(TitleCardItem(603, RequestMediaType.Movie, "A", null)),
            )

        assertEquals(TitleKind.Series to 7, keyTitles["request-1"])
        assertEquals(TitleKind.Movie to 603, keyTitles["$KEY_WATCHLIST-Movie-603"])
        assertEquals("one title in two rows is two cards", TitleKind.Movie to 603, keyTitles["$KEY_RECENTLY_WATCHED-Movie-603"])
    }

    @Test
    fun bothRequestsAskForAndShowTheSameTitlesAnswer() {
        val asked = mutableListOf<String>()
        val answer = TvTitleExtras(logoUrl = null, certification = "PG", overview = "A synopsis.")
        val cache = TvRowExtras(extras = { if (it == "Movie-5") answer else null }, onNeed = { asked += it }, ratings = emptyMap())
        val extras = TvAccountExtras(accountKeyTitles(listOf(request(1, 5), request(2, 5)), emptyList(), emptyList()), cache)

        extras.need("request-1")
        extras.need("request-2")

        assertEquals(listOf("Movie-5", "Movie-5"), asked)
        assertEquals(answer, extras.extrasFor("request-1"))
        assertEquals(answer, extras.extrasFor("request-2"))
    }

    @Test
    fun aCardTheMapDoesNotKnowAsksForNothingAndHasNoAnswer() {
        val asked = mutableListOf<String>()
        val extras = TvAccountExtras(emptyMap(), TvRowExtras(extras = { null }, onNeed = { asked += it }, ratings = emptyMap()))

        extras.need("request-9")

        assertEquals(emptyList<String>(), asked)
        assertNull(extras.extrasFor("request-9"))
    }

    private val details =
        HubTitleExtras(
            overview = "The details' synopsis.",
            year = "2024",
            runtimeMinutes = null,
            seasons = null,
            certification = null,
            voteAverage = 7.1f,
            backdropUrl = "https://image.test/backdrop.jpg",
            genres = listOf("Drama"),
        )

    private fun extrasWith(
        requests: List<RequestItem>,
        watchlist: List<TitleCardItem>,
        recent: List<TitleCardItem>,
        answered: Map<String, HubTitleExtras?>,
    ) = TvAccountExtras(
        accountKeyTitles(requests, watchlist, recent),
        TvRowExtras(extras = { null }, onNeed = {}, ratings = emptyMap(), details = { answered[it] }),
    )

    @Test
    fun aRequestCardWithNoBackdropOrSynopsisGainsBothFromItsTitlesDetails() {
        val request = request(1, 5)
        val extras = extrasWith(listOf(request), emptyList(), emptyList(), mapOf("Movie-5" to details))

        val card = extras.filled("request-1", request.toHubItem())

        assertEquals("https://image.test/backdrop.jpg", card.backdropUrl)
        assertEquals("The details' synopsis.", card.overview)
        assertEquals(listOf("Drama"), card.genres)
    }

    @Test
    fun aRequestThatCarriesItsOwnBackdropAndSynopsisKeepsThem() {
        val own = request(1, 5).copy(backdropUrl = "https://image.test/own.jpg", overview = "Its own.")
        val extras = extrasWith(listOf(own), emptyList(), emptyList(), mapOf("Movie-5" to details))

        val card = extras.filled("request-1", own.toHubItem())

        assertEquals("https://image.test/own.jpg", card.backdropUrl)
        assertEquals("Its own.", card.overview)
    }

    @Test
    fun theWatchlistAndRecentlyWatchedCardsGainThemToo() {
        val watched = TitleCardItem(603, RequestMediaType.Movie, "A", null)
        val recent = TitleCardItem(604, RequestMediaType.Movie, "B", null)
        val extras =
            extrasWith(emptyList(), listOf(watched), listOf(recent), mapOf("Movie-603" to details, "Movie-604" to details))

        val onList = extras.filled(titleCardKey(KEY_WATCHLIST, watched), watched.toHubItem(KEY_WATCHLIST))
        val played = extras.filled(titleCardKey(KEY_RECENTLY_WATCHED, recent), recent.toHubItem(KEY_RECENTLY_WATCHED))

        assertEquals("https://image.test/backdrop.jpg", onList.backdropUrl)
        assertEquals("The details' synopsis.", onList.overview)
        assertEquals("https://image.test/backdrop.jpg", played.backdropUrl)
        assertEquals("The details' synopsis.", played.overview)
    }

    @Test
    fun aTitleWhoseDetailsHaveNotArrivedOrFailedLeavesTheCardAsItWas() {
        val request = request(1, 5)
        val extras = extrasWith(listOf(request), emptyList(), emptyList(), emptyMap())

        assertEquals(request.toHubItem(), extras.filled("request-1", request.toHubItem()))
        assertNull(extras.filled("request-1", request.toHubItem()).backdropUrl)
    }
}
