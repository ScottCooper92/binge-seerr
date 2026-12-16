package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.ui.grid.ActiveFilterChip
import com.cooper.binge.companion.seerr.ui.grid.ChipKind
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The TV grid's pane says why a list is filtered when it opened on a studio, a keyword or another filter of its own. */
@RunWith(RobolectricTestRunner::class)
class TvDiscoverGridPresetPaneTest {
    @get:Rule
    val composeTestRule = createSeerrComposeRule()

    private fun show(chip: ActiveFilterChip?) {
        composeTestRule.setContent {
            BingeTvTheme {
                TvDiscoverGridPage(
                    kind = TitleKind.Movie,
                    state = gridReady(controls = gridControls().copy(chip = chip)),
                    defaultSort = DiscoverSort.PopularityDesc,
                    actions = TvDiscoverGridActions({ _, _ -> }, {}, {}, {}, {}, {}),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aKeywordGridNamesTheKeywordWhereItWouldSayNoFilters() {
        show(ActiveFilterChip(ChipKind.Keyword, "dragon"))

        val kind = string(DiscoverR.string.grid_chip_keyword)
        composeTestRule.onNodeWithText("$kind: dragon").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodes(hasText(string(R.string.tv_grid_no_filters))).fetchSemanticsNodes().size)
    }

    @Test
    fun aStudioGridIsItsNameAloneSoALongNameIsNotCutOffByAKind() {
        show(ActiveFilterChip(ChipKind.Company, "Twentieth Century Fox"))

        composeTestRule.onNodeWithText("Twentieth Century Fox").assertIsDisplayed()
        assertEquals(
            0,
            composeTestRule.onAllNodes(hasText(string(DiscoverR.string.grid_chip_company), substring = true)).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun aGridWithNoFilterOfItsOwnStillSaysNoFilters() {
        show(chip = null)

        composeTestRule.onNodeWithText(string(R.string.tv_grid_no_filters)).assertIsDisplayed()
    }
}
