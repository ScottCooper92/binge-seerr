package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.ui.issues.IssueFilter
import com.cooper.binge.companion.seerr.ui.issues.IssueItem
import com.cooper.binge.companion.seerr.ui.issues.IssueListScope
import com.cooper.binge.companion.seerr.ui.issues.IssueSort
import com.cooper.binge.companion.seerr.ui.issues.IssueStatus
import com.cooper.binge.companion.seerr.ui.issues.IssuesUiState
import com.cooper.binge.companion.seerr.ui.requests.IssueType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.issues.TvIssuesActions
import com.cooper.binge.companion.seerr.ui.tv.issues.TvIssuesBoard
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The TV board counts replies, not the comments Seerr holds, the report being the first of those (#3305). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvIssueReplyCountTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardComposeRule()

    private fun mentions(text: String) = hasText(text, substring = true) or hasContentDescription(text, substring = true)

    private fun show(commentCount: Int) {
        val items = listOf(issue(commentCount))
        composeTestRule.setContent {
            val state =
                remember {
                    IssuesUiState.Ready(
                        filter = IssueFilter.Open,
                        sort = IssueSort.Added,
                        counts = null,
                        scope = IssueListScope(permissions = SeerrPermissions(canManageIssues = true), currentUserId = 7),
                    )
                }
            BingeTvTheme {
                TvIssuesBoard(
                    state = state,
                    rowsFor = { filter ->
                        val shown = items.takeIf { filter == IssueFilter.Open }.orEmpty()
                        TvPagedRows(count = shown.size, at = { shown.getOrNull(it) })
                    },
                    actions = TvIssuesActions(onOpenDetail = {}, onSeeAll = {}, onRetryLoad = {}, onRetryScope = {}),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun count(text: String) = composeTestRule.onAllNodes(mentions(text), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun `an issue with only the report shows no count`() {
        show(commentCount = 1)

        assertEquals(0, count("comment"))
    }

    @Test
    fun `one reply shows one comment`() {
        show(commentCount = 2)

        assertTrue(count("1 comment") > 0)
        assertEquals(0, count("2 comment"))
    }

    @Test
    fun `two replies show two comments`() {
        show(commentCount = 3)

        assertTrue(count("2 comments") > 0)
    }

    private fun issue(commentCount: Int) =
        IssueItem(
            id = 11,
            tmdbId = 11,
            mediaType = RequestMediaType.Tv,
            title = "Severance",
            posterUrl = null,
            year = "2022",
            type = IssueType.Subtitles,
            status = IssueStatus.Open,
            reportedBy = "ana",
            reportedById = 3,
            commentCount = commentCount,
            createdAtMillis = null,
            updatedAtMillis = null,
            problem = null,
            problemSeason = null,
            problemEpisode = null,
        )
}
