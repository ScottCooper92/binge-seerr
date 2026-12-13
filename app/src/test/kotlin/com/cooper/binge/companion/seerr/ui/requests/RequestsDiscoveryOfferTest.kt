package com.cooper.binge.companion.seerr.ui.requests

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** An empty list the pager has read to its end, which is what makes it the empty state rather than the skeleton. */
private val ALL_LOADED = LoadStates(LoadState.NotLoading(true), LoadState.NotLoading(true), LoadState.NotLoading(true))

/** The empty Requests list offers Turn on Discovery only where that would give the viewer something to do. */
@RunWith(RobolectricTestRunner::class)
class RequestsDiscoveryOfferTest {
    @get:Rule
    val composeTestRule = createSeerrComposeRule()

    private var turnedOn = 0
    private val owner = SeerrPermissions(canRequestMovie = true, canRequestSeries = true)
    private val button get() = string(AdminR.string.requests_turn_on_discovery)

    private fun show(
        permissions: SeerrPermissions,
        filter: RequestFilter = RequestFilter.All,
        discoveryOff: Boolean = true,
    ) {
        composeTestRule.setContent {
            BingeExpressiveTheme {
                RequestsScreen(
                    state =
                        RequestsUiState.Ready(
                            filter = filter,
                            sort = RequestSort.Added,
                            counts = null,
                            scope = ModerationScope(permissions = permissions),
                            listVersion = 1,
                        ),
                    requestsFor = { flowOf(PagingData.from(emptyList<RequestItem>(), sourceLoadStates = ALL_LOADED)) },
                    shouldRefresh = { _, _ -> false },
                    actions =
                        RequestsActions(
                            onBack = {},
                            onFilterChange = {},
                            onSortChange = {},
                            onOpen = {},
                            onRetryLoad = {},
                            onRefreshCounts = {},
                            onChanged = {},
                            detailSheet = {},
                            onTurnOnDiscovery = { turnedOn += 1 }.takeIf { discoveryOff },
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    /** None on screen: the pager composes the All page beside the selected one, and its button is off to the side. */
    private fun assertNoButton() =
        assertEquals(0, composeTestRule.onAllNodes(hasText(button)).fetchSemanticsNodes().count { it.boundsInRoot.right > 0f })

    @Test
    fun `a viewer of only their own requests, who may request, with none and Discovery off, is offered it, and a tap turns it on`() {
        show(owner)

        composeTestRule.onNodeWithText(string(UiR.string.requests_empty_own)).assertExists()
        composeTestRule.onNodeWithText(button).performClick()

        assertEquals(1, turnedOn)
    }

    @Test
    fun `nothing is offered when Discovery is already on`() {
        show(owner, discoveryOff = false)

        composeTestRule.onNodeWithText(string(UiR.string.requests_empty_own)).assertExists()
        assertNoButton()
    }

    @Test
    fun `nothing is offered where a filter found nothing`() {
        show(owner, filter = RequestFilter.Pending)

        assertNoButton()
    }

    @Test
    fun `nothing is offered to a viewer who sees everyone's requests`() {
        show(owner.copy(canViewRequests = true))

        composeTestRule.onNodeWithText(string(AdminR.string.requests_empty_all)).assertExists()
        assertNoButton()
    }

    @Test
    fun `nothing is offered to a viewer who may not request`() {
        show(SeerrPermissions())

        assertNoButton()
    }

    @Test
    fun `the rule reads the filter, the view permission and the right to request`() {
        assertTrue(offersDiscovery(RequestFilter.All, ModerationScope(permissions = SeerrPermissions(canRequestSeries = true))))
        assertFalse(offersDiscovery(RequestFilter.Failed, ModerationScope(permissions = owner)))
        assertFalse(offersDiscovery(RequestFilter.All, ModerationScope(permissions = owner.copy(canViewRequests = true))))
        assertFalse(offersDiscovery(RequestFilter.All, ModerationScope()))
    }
}
