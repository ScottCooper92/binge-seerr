package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.discover.title.SeasonEpisode
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An episode under the season picker on the series page opens its own page, as a row of "View all episodes" does (#3312). */
@RunWith(RobolectricTestRunner::class)
class SeriesEpisodeTapTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val opened = mutableListOf<Triple<Int, Int, String>>()

    private fun show() {
        val episodes = (1..3).map { SeasonEpisode(it, "Episode name $it", "Overview.", "2020-01-0$it", null, 8.0f) }
        val state = SeriesPageUiState.Ready(seriesFixture(), null, selectedSeason = 2, episodes = mapOf(2 to EpisodesState.Ready(episodes)))
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) {
                SeriesPageScreen(
                    state,
                    emptyFlow(),
                    TitlePageActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
                    SeasonActions({}, {}, { _, _ -> }, { season, episode, name -> opened += Triple(season, episode, name) }),
                )
            }
        }
        rule.waitForIdle()
    }

    private fun episodeRow(name: String) = rule.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))

    @Test
    fun `a tap on an episode asks for that season and episode number`() {
        show()

        rule.onNodeWithText("Episode name 2", substring = true).performScrollTo().performClick()

        assertEquals(listOf(Triple(2, 2, "A Show")), opened)
    }

    @Test
    fun `an episode row is announced as a button`() {
        show()

        rule.onNodeWithText("Episode name 1", substring = true).performScrollTo()
        episodeRow("Episode name 1").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }
}
