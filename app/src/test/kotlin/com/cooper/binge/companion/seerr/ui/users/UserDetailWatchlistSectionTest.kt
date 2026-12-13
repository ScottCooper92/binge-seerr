package com.cooper.binge.companion.seerr.ui.users

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.PagingData
import com.cooper.binge.companion.seerr.seerr.ManageablePermission
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The viewer's own page has one Watchlist section whose header names the list's size and opens the grid; no other page opens it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class UserDetailWatchlistSectionTest {
    @get:Rule
    val rule: ComposeContentTestRule = createSeerrComposeRule()

    private var opened = 0

    private fun show(
        mayOpen: Boolean,
        count: Int?,
        offered: Boolean = true,
    ) = rule.setContent {
        SeerrTheme {
            UserDetailScreen(
                state = UserDetailUiState.Ready(detail = detail(mayOpen, count)),
                requests = flowOf(PagingData.from(emptyList())),
                events = emptyFlow(),
                actions =
                    UserDetailActions(
                        onBack = {},
                        onRetry = {},
                        onOpenRequest = {},
                        onOpenSettings = {},
                        onDeleteUser = {},
                        onOpenWatchlist = if (offered) ({ opened++ }) else null,
                    ),
            )
        }
    }

    @Test
    fun `the section names the list's size once and its header opens the grid`() {
        show(mayOpen = true, count = 12)

        rule.onNodeWithText("Watchlist · 12 titles").assertIsDisplayed()
        rule.onAllNodesWithText("Watchlist", substring = true).assertCountEquals(1)
        rule.onAllNodesWithText("See all")[0].performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `a single title reads in the singular`() {
        show(mayOpen = true, count = 1)

        rule.onNodeWithText("Watchlist · 1 title").assertIsDisplayed()
    }

    @Test
    fun `where the size is unknown the header has no count and still opens`() {
        show(mayOpen = true, count = null)

        rule.onNodeWithText("Watchlist").assertIsDisplayed()
        rule.onAllNodesWithText("See all")[0].performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `with the grid not on offer, which is the discovery flag off, the section is a plain carousel`() {
        show(mayOpen = true, count = 12, offered = false)

        rule.onNodeWithText("Watchlist").assertIsDisplayed()
        rule.onAllNodesWithText("See all").assertCountEquals(0)
    }

    @Test
    fun `a page that is not the viewer's own shows the carousel without a count or the grid`() {
        show(mayOpen = false, count = 12)

        rule.onNodeWithText("Watchlist").assertIsDisplayed()
        rule.onAllNodesWithText("See all").assertCountEquals(0)
    }

    private fun detail(
        mayOpen: Boolean,
        count: Int?,
    ): UserDetail =
        UserDetail(
            item =
                UserItem(
                    id = 7,
                    name = "Ada Lovelace",
                    email = "ada@example.com",
                    handle = "ada",
                    avatarUrl = null,
                    origin = UserOrigin.Plex,
                    permissions = ManageablePermission.Admin.bit,
                    requestCount = 1,
                    createdAtMillis = null,
                ),
            permissions = setOf(ManageablePermission.Admin),
            quota = null,
            watch = null,
            watchlist = listOf(TitleCardItem(603, RequestMediaType.Movie, "The Matrix", null)),
            isSelf = mayOpen,
            canEditSettings = false,
            canDelete = false,
            serverUrl = "https://seerr.example/",
            webUrl = "https://seerr.example/users/7",
            watchlistCount = count,
            mayOpenWatchlist = mayOpen,
        )
}
