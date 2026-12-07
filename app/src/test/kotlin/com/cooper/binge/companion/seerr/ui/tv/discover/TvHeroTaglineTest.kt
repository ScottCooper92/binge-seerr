package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

/** The tagline a hero draws under its title is the one its own extras read carried, with no read of its own. */
class TvHeroTaglineTest {
    private fun extras(tagline: String?) = HubTitleExtras("Synopsis.", "2024", null, null, null, tagline)

    @Test
    fun aTaglineTheReadCarriedIsHandedOn() =
        runTest {
            val load: LoadHubExtras = { _, _ -> extras("A very old problem.") }
            val seen = mutableListOf<String>()

            load.forTitle(TitleKind.Movie, 1, "2024") { seen += it }

            assertEquals(listOf("A very old problem."), seen)
        }

    @Test
    fun theRatingTheDetailsCarriedIsHandedOnSoTheHeroAndThePageAgree() =
        runTest {
            val listRating = 6.6f
            val detailRating = 6.5f
            val load: LoadHubExtras = { _, _ -> HubTitleExtras("Synopsis.", "2024", null, null, null, voteAverage = detailRating) }
            var shown: Float? = listRating

            load.forTitle(TitleKind.Movie, 1, "2024", onRating = { shown = it })

            assertEquals(detailRating, shown)
        }

    @Test
    fun aReadWithNoRatingLeavesTheListsOneStanding() =
        runTest {
            val load: LoadHubExtras = { _, _ -> extras(null) }
            var shown: Float? = 6.6f

            load.forTitle(TitleKind.Movie, 1, "2024", onRating = { shown = it })

            assertEquals(6.6f, shown)
        }

    @Test
    fun aTitleTheServerGaveNoTaglineHandsOnNothing() =
        runTest {
            val load: LoadHubExtras = { _, _ -> extras(null) }
            val seen = mutableListOf<String>()

            load.forTitle(TitleKind.Movie, 1, "2024") { seen += it }

            assertEquals(emptyList<String>(), seen)
        }

    @Test
    fun aReadThatFailedOrThrewHandsOnNothingAndStillAnswers() =
        runTest {
            val seen = mutableListOf<String>()
            val failed: LoadHubExtras = { _, _ -> null }
            val threw: LoadHubExtras = { _, _ -> throw IOException("down") }

            assertEquals("2024", failed.forTitle(TitleKind.Movie, 1, "2024") { seen += it }.year)
            assertEquals("2024", threw.forTitle(TitleKind.Movie, 1, "2024") { seen += it }.year)
            assertEquals(emptyList<String>(), seen)
        }

    @Test
    fun theReadIsMadeOnce() =
        runTest {
            var reads = 0
            val load: LoadHubExtras = { _, _ ->
                reads++
                extras("Tagline")
            }

            load.forTitle(TitleKind.Series, 1, "2024") {}

            assertEquals(1, reads)
        }
}
