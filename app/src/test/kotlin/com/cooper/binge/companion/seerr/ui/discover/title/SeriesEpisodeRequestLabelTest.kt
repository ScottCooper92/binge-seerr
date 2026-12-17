package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.onNodeWithText
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.discover.title.SeriesDetails
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeActions
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeScreen
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeUiState
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The episode page's main button says it is for 4K when only the 4K version of the season is still open (#3312). */
@RunWith(RobolectricTestRunner::class)
class SeriesEpisodeRequestLabelTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun show(
        series: SeriesDetails = seriesFixture(fourK = VersionState(TitleAvailability.None, mayRequest = true)),
        standard: TitleAvailability,
        fourK: TitleAvailability,
    ) {
        val state =
            SeriesEpisodeUiState.Ready(
                series = series,
                episode = SeasonEpisode(1, "Pilot", "Overview.", "2020-01-01", null, 8.0f),
                seasonNumber = 1,
                standard = SeasonChoice(1, "Season 1", 10, standard),
                fourK = SeasonChoice(1, "Season 1", 10, fourK),
            )
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) {
                Box {
                    SeriesEpisodeScreen(state, SnackbarHostState(), SeriesEpisodeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }))
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a season open only in 4K is requested in 4K`() {
        // The viewer may not ask for the standard version, so only 4K is open and the sheet starts there.
        val series =
            seriesFixture(
                standard = VersionState(TitleAvailability.None, mayRequest = false),
                fourK = VersionState(TitleAvailability.None, mayRequest = true),
            )
        show(series, standard = TitleAvailability.None, fourK = TitleAvailability.None)

        rule.onNodeWithText("Request Season 1 in 4K").assertExists()
    }

    @Test
    fun `a season open in the standard version keeps its plain label`() {
        show(standard = TitleAvailability.None, fourK = TitleAvailability.None)

        rule.onNodeWithText("Request Season 1").assertExists()
    }
}
