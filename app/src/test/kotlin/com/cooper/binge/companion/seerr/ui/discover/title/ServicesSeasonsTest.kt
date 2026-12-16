package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.SeasonInfo
import com.cooper.binge.companion.seerr.ui.requests.RequestDestination
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.requestDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Services sheet of a show lists every season of the show with where the server has it, not only the newest request's (#3316). */
@RunWith(RobolectricTestRunner::class)
class ServicesSeasonsTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun season(
        number: Int,
        standard: TitleAvailability,
        fourK: TitleAvailability? = null,
    ) = SeasonInfo(number, "Season $number", 10, "2020", standard, fourK)

    private val withDestination = requestDetail(destination = RequestDestination("Sonarr", "HD", null, emptyList()))

    private val seasons =
        listOf(
            season(1, TitleAvailability.Available),
            season(2, TitleAvailability.Available),
            season(3, TitleAvailability.Pending),
            season(4, TitleAvailability.Pending),
            season(5, TitleAvailability.None),
        )

    private fun show(shown: List<SeasonInfo>) {
        val groups = servicesContent(listOf(withDestination), TitleKind.Series, 1399, shown) { false }
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) { TitleServicesSheet(groups, mediaServerName = null, onDismiss = {}) }
        }
        rule.waitForIdle()
    }

    @Test
    fun `every season of the show is listed in order, with its own status`() {
        val rows = servicesContent(listOf(withDestination), TitleKind.Series, 1399, seasons) { false }.single().rows

        assertEquals(listOf(1, 2, 3, 4, 5), rows.filterIsInstance<ServiceRow.Season>().map { it.season.number })
        show(seasons)
        rule.onAllNodesWithText("Available").assertCountEquals(2)
        rule.onAllNodesWithText("Requested").assertCountEquals(2)
    }

    @Test
    fun `a season nobody asked for reads Not requested`() {
        show(seasons)

        rule.onNodeWithText("Not requested").assertExists()
    }

    @Test
    fun `a season that differs between standard and 4K says both on its one line`() {
        show(listOf(season(1, TitleAvailability.Available, fourK = TitleAvailability.Pending)))

        rule.onNodeWithText("Available · 4K Requested").assertExists()
    }

    @Test
    fun `the season rows alone do not make the Services action appear`() {
        val groups = servicesContent(listOf(requestDetail()), TitleKind.Series, 1399, seasons) { false }

        assertTrue(groups.isEmpty())
    }
}
