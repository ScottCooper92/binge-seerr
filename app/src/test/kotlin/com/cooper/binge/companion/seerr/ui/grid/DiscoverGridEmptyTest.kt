package com.cooper.binge.companion.seerr.ui.grid

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.homelab.core.presentation.paging.PagedListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val CONTROLS = GridControls(sort = null, chip = null)

/** An empty Discover grid says why and what to do, and never draws a blank page (#2454). */
@RunWith(RobolectricTestRunner::class)
class DiscoverGridEmptyTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private var reset = 0

    private fun show(reason: GridEmptyReason) {
        rule.setContent {
            SeerrTheme {
                DiscoverGridScreen(
                    kind = TitleKind.Movie,
                    title = null,
                    state = DiscoverGridUiState.Empty(CONTROLS, reason),
                    actions =
                        DiscoverGridActions(
                            {},
                            {},
                            {},
                            {},
                            {},
                            {},
                            { _, _ -> },
                            { _, _, _ -> },
                            FilterLoads({}, {}, {}),
                            onResetFilters = { reset++ },
                        ),
                )
            }
        }
    }

    @Test
    fun `filters that match nothing offer to clear them`() {
        show(GridEmptyReason.Filtered)

        rule.onNodeWithText("Clear filters").performClick()

        assertEquals(1, reset)
    }

    @Test
    fun `a list that is empty by itself says so`() {
        show(GridEmptyReason.Nothing)

        rule.onNodeWithText("There is nothing in this list yet.").assertIsDisplayed()
        rule.onNodeWithText("Clear filters").assertDoesNotExist()
    }

    @Test
    fun `a list that has lost its last title is empty, not a blank grid`() {
        val ready = PagedListState.Ready(items = emptyList<HubCard>(), hasMore = false)

        assertEquals(DiscoverGridUiState.Empty(CONTROLS, GridEmptyReason.Nothing), toUiState(ready, CONTROLS, GridEmptyReason.Nothing))
    }

    @Test
    fun `an empty page with more to load keeps loading rather than saying there is nothing`() {
        val ready = PagedListState.Ready(items = emptyList<HubCard>(), hasMore = true)

        assertTrue(toUiState(ready, CONTROLS, GridEmptyReason.Nothing) is DiscoverGridUiState.Ready)
    }
}
