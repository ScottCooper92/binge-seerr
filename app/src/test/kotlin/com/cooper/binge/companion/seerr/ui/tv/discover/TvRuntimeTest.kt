package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.ui.platform.LocalConfiguration
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.ui.discover.title.titleStats
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A runtime reads the same on the phone's title page and the TV's: "8m" under an hour, "2h 32m" over it, never "0h 8m". */
@RunWith(RobolectricTestRunner::class)
class TvRuntimeTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun phoneRuntime(minutes: Int): String? {
        var stat: String? = null
        rule.setContent {
            val locale = LocalConfiguration.current.locales[0]
            stat =
                movieFixture()
                    .copy(runtimeMinutes = minutes)
                    .titleStats(locale)
                    .firstOrNull { it.label == "Runtime" }
                    ?.value
        }
        rule.waitForIdle()
        return stat
    }

    private fun tvFacts(minutes: Int): List<String> {
        var facts = emptyList<String>()
        rule.setContent {
            facts =
                TitlePageUiState
                    .Ready(movieFixture().copy(runtimeMinutes = minutes))
                    .toTvView()
                    .detail.facts
        }
        rule.waitForIdle()
        return facts
    }

    @Test
    fun aFilmUnderAnHourSaysMinutesOnThePhone() = assertEquals("8m", phoneRuntime(8))

    @Test
    fun aLongFilmSaysHoursAndMinutesOnThePhone() = assertEquals("2h 32m", phoneRuntime(152))

    @Test
    fun aFilmUnderAnHourSaysMinutesOnTheTv() = assertEquals(true, "8m" in tvFacts(8))

    @Test
    fun aLongFilmSaysHoursAndMinutesOnTheTv() = assertEquals(true, "2h 32m" in tvFacts(152))
}
