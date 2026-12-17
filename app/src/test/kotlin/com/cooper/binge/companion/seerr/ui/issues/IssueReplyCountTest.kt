package com.cooper.binge.companion.seerr.ui.issues

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.ui.requests.IssueType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Seerr stores the report as the issue's first comment, so a list counts replies, not comments (#3305): no replies shows nothing, and the
 * delete rule keeps reading the server's own count.
 */
@RunWith(RobolectricTestRunner::class)
class IssueReplyCountTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun item(commentCount: Int) =
        IssueItem(
            id = 9,
            tmdbId = 95_396,
            mediaType = RequestMediaType.Tv,
            title = "Severance",
            posterUrl = null,
            year = "2022",
            type = IssueType.Subtitles,
            status = IssueStatus.Open,
            reportedBy = "Scott",
            reportedById = 1,
            commentCount = commentCount,
            createdAtMillis = null,
            updatedAtMillis = null,
            problem = "The subtitles drift out of sync",
            problemSeason = null,
            problemEpisode = null,
        )

    private fun show(commentCount: Int) {
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) {
                IssueRow(item = item(commentCount), onClick = {}, now = 0L)
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `the report is not a reply, so an issue with only the report has none`() {
        assertEquals(listOf(0, 0, 1, 2), listOf(0, 1, 2, 3).map { item(it).replyCount })
    }

    @Test
    fun `an issue nobody has replied to shows no count in the phone list`() {
        show(commentCount = 1)

        rule.onNodeWithText("comment", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `one reply shows one comment and two replies show two in the phone list`() {
        show(commentCount = 2)
        rule.onNodeWithText("1 comment", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `two replies show two comments in the phone list`() {
        show(commentCount = 3)
        rule.onNodeWithText("2 comments", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the reporter may delete their own issue only while the server holds the report alone`() {
        val reporter = SeerrPermissions(canCreateIssues = true)

        assertTrue(mayDeleteIssue(reporter, isReporter = true, commentCount = item(1).commentCount))
        assertFalse(mayDeleteIssue(reporter, isReporter = true, commentCount = item(2).commentCount))
    }
}
