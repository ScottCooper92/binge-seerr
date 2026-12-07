package com.cooper.binge.companion.seerr.ui.tv

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.requests.opensDecision
import com.cooper.binge.companion.seerr.ui.tv.requests.titleRef
import com.cooper.binge.companion.seerr.util.requestItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a card on the Requests hub goes: a pending request to its decision sheet, every other to its title's page. */
class TvRequestRoutingTest {
    @Test
    fun aPendingRequestOpensItsDecision() {
        assertTrue(requestItem(status = SeerrRequestStatusCode.Pending).opensDecision())
    }

    @Test
    fun everyOtherRequestOpensItsTitle() {
        listOf(
            SeerrRequestStatusCode.Approved,
            SeerrRequestStatusCode.Declined,
            SeerrRequestStatusCode.Failed,
            SeerrRequestStatusCode.Completed,
            null,
        ).forEach { assertFalse("$it", requestItem(status = it).opensDecision()) }
    }

    @Test
    fun aMoviesTitleIsAMoviePageAndAShowsIsASeriesPage() {
        assertEquals(TvTitleRef(TitleKind.Movie, 7), requestItem(id = 1, tmdbId = 7).titleRef())
        assertEquals(TvTitleRef(TitleKind.Series, 8), requestItem(id = 2, tmdbId = 8, mediaType = RequestMediaType.Tv).titleRef())
    }

    @Test
    fun aLinkOpensTheTitleOnTheRequestItNames() {
        assertEquals(TvTitleRef(TitleKind.Movie, 7, openRequestId = 3), requestItem(id = 3, tmdbId = 7).titleRef(openRequest = true))
    }
}
