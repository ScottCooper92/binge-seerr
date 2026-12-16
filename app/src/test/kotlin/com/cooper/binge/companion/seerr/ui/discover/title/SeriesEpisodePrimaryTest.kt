package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeActions
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeScreen
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeUiState
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Each row of the episode page's main button: its label, and where a tap goes (#3315). */
@RunWith(RobolectricTestRunner::class)
class SeriesEpisodePrimaryTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val taps = mutableListOf<String>()

    private val link = "https://jf.example/web/#/details?id=abc"

    private fun show(
        standard: TitleAvailability = TitleAvailability.None,
        fourK: TitleAvailability = TitleAvailability.None,
        mayRequest: Boolean = true,
        fourKOffered: Boolean = true,
        watchUrl: String? = null,
        statusSheetOpen: Boolean = false,
    ) {
        val series =
            seriesFixture(
                standard = VersionState(TitleAvailability.None, mayRequest = mayRequest),
                fourK = VersionState(TitleAvailability.None, mayRequest = true).takeIf { fourKOffered },
            ).copy(watchUrl = watchUrl)
        val state =
            SeriesEpisodeUiState.Ready(
                series = series,
                episode = SeasonEpisode(1, "Pilot", "Overview.", "2020-01-01", null, 8.0f),
                seasonNumber = 1,
                standard = SeasonChoice(1, "Season 1", 10, standard),
                fourK = SeasonChoice(1, "Season 1", 10, fourK),
                statusSheetOpen = statusSheetOpen,
            )
        val actions =
            SeriesEpisodeActions(
                onBack = {},
                onRetry = {},
                onRequest = { taps += "request:$it" },
                onRequestSheetClose = {},
                onRequested = {},
                onOpenStatus = { taps += "status" },
                onCloseStatus = {},
                onOpenUrl = { taps += "url:$it" },
                onOpenShow = { taps += "show" },
                onOpenEpisode = { _, _ -> },
            )
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) { Box { SeriesEpisodeScreen(state, SnackbarHostState(), actions) } }
        }
        rule.waitForIdle()
    }

    @Test
    fun `an open season is requested, and the tap opens the sheet in the standard version`() {
        show()

        rule.onNodeWithText("Request Season 1").performScrollTo().performClick()

        assertEquals(listOf("request:false"), taps)
    }

    @Test
    fun `a season that is requested shows its status and a tap opens the status sheet`() {
        show(standard = TitleAvailability.Pending)

        rule.onNodeWithText("Requested").performScrollTo().performClick()

        assertEquals(listOf("status"), taps)
    }

    @Test
    fun `a season in the library with a server link is Watch, and a tap opens the link`() {
        show(standard = TitleAvailability.Available, watchUrl = link)

        rule.onNodeWithText("Watch").performScrollTo().performClick()

        assertEquals(listOf("url:$link"), taps)
    }

    @Test
    fun `a season in the library with no link keeps its status and opens the status sheet`() {
        show(standard = TitleAvailability.Available)

        rule.onNodeWithText("Available").performScrollTo().performClick()

        assertEquals(listOf("status"), taps)
    }

    @Test
    fun `a season in the library with 4K still open is Watch, not Request in 4K`() {
        show(standard = TitleAvailability.Available, watchUrl = link)

        rule.onAllNodesWithText("Request Season 1 in 4K").assertCountEquals(0)
        rule.onAllNodesWithText("Request in 4K").assertCountEquals(0)
    }

    @Test
    fun `Request in 4K is in the status sheet of a season in the library`() {
        show(standard = TitleAvailability.Available, statusSheetOpen = true)

        rule.onNodeWithText("Request in 4K").performScrollTo().performClick()

        assertEquals(listOf("request:true"), taps)
    }

    @Test
    fun `a season with nothing held and nothing to ask for opens the show`() {
        show(mayRequest = false, fourKOffered = false)

        rule.onNodeWithText("View show").performScrollTo().performClick()

        assertEquals(listOf("show"), taps)
    }
}
