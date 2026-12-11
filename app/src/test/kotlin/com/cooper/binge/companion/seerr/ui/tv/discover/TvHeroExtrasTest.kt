package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the extras cache's answers hand the hub: the rating, so the hero and the title page agree, and an answer even where the read failed. */
class TvHeroExtrasTest {
    private fun extras(
        tagline: String? = null,
        voteAverage: Float? = null,
    ) = HubTitleExtras("Synopsis.", "2024", null, null, null, tagline, voteAverage)

    @Test
    fun theRatingTheDetailsCarriedIsHandedOnSoTheHeroAndThePageAgree() {
        val answers = mapOf("Movie-1" to extras(voteAverage = 6.5f), "Movie-2" to extras())

        assertEquals(mapOf("Movie-1" to 6.5f), answers.detailRatings())
    }

    @Test
    fun aReadThatFailedStillAnswersWithTheYearTheListGave() {
        val answers = mapOf<String, HubTitleExtras?>("Movie-1" to null)

        assertEquals("2024", answers.tvExtrasFor("Movie-1", listYear = "2024")?.year)
    }

    @Test
    fun aReadsOwnYearWinsOverTheLists() {
        assertEquals("2024", mapOf("Movie-1" to extras()).tvExtrasFor("Movie-1", listYear = "2020")?.year)
    }

    @Test
    fun aTitleWithNoAnswerYetHasNoExtrasSoTheHubAsksForThem() {
        assertNull(emptyMap<String, HubTitleExtras?>().tvExtrasFor("Movie-1", listYear = "2024"))
    }
}
