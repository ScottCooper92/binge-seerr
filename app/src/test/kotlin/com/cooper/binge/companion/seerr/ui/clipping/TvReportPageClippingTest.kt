package com.cooper.binge.companion.seerr.ui.clipping

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.binge.designsystem.testing.assertNoTextClipped
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.handoff.ReportTitleUiState
import com.cooper.binge.companion.seerr.ui.requests.IssueReport
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.discover.TvReportPageContent
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * The TV title page's report page in its failed and sending states, with no text cropped by its parent (bounds against size), at 1.3
 * and at 2.0. The report page is held to 2.0 here, past the 1.3 the other TV pages stop at, because its failed state once lost the
 * cause and its retry off the bottom of the sheet there (#3014).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvReportPageClippingTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    @Test fun `a failed send at 1_3`() = rule.assertNoTvClippingAt(FONT_SCALE_13, settle = { failureIsOnScreen() }) { Page(failed) }

    @Test fun `a failed send at 2_0`() = rule.assertNoClippingAtLargest(settle = { failureIsOnScreen() }) { Page(failed) }

    @Test fun `the send row of a form is on screen at 2_0`() =
        rule.assertNoClippingAtLargest(settle = { sendIsOnScreen() }) { Page(ready(IssueReport.Idle)) }

    @Test fun `a send in flight at 1_3`() = rule.assertNoTvClippingAt(FONT_SCALE_13) { Page(sending) }

    @Test fun `a send in flight at 2_0`() = rule.assertNoClippingAtLargest(settle = { sendIsOnScreen() }) { Page(sending) }

    private val failed = ready(IssueReport.Failed(SeerrError.Unreachable))
    private val sending = ready(IssueReport.Sending)

    private fun ready(report: IssueReport) = ReportTitleUiState.Ready(title = "Hero Movie", is4k = false, mediaId = 5, report = report)

    @Composable
    private fun Page(state: ReportTitleUiState) {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) { Report(state) }
        }
    }

    @Composable
    private fun ColumnScope.Report(state: ReportTitleUiState) =
        TvReportPageContent(state = state, rows = TvSheetRows.None, onSend = { _, _ -> }, onRetry = {}, onClose = {})

    /** The Send row (its label is Send report or Sending…) lies wholly inside the screen: it is pinned under the scrolling rows. */
    private fun ComposeContentTestRule.sendIsOnScreen() {
        assertOnScreen(hasText(string(UiR.string.issue_report_send)) or hasText(string(UiR.string.issue_report_sending)))
    }

    /** A failed send's heading and its cause lie wholly inside the screen with Send: they are pinned, not scrolled out of sight. */
    private fun ComposeContentTestRule.failureIsOnScreen() {
        assertOnScreen(hasText(string(UiR.string.issue_report_send_failed)))
        assertOnScreen(hasText(string(SeerrError.Unreachable.messageRes())))
        sendIsOnScreen()
    }

    private fun ComposeContentTestRule.assertOnScreen(matcher: SemanticsMatcher) {
        val bounds = onNode(matcher).fetchSemanticsNode().boundsInRoot
        val screen = onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("$bounds is not inside the screen $screen", bounds.top >= screen.top && bounds.bottom <= screen.bottom)
    }

    /** [assertNoTvClippingAt] stops at 1.3, so the check at 2.0 sets the same TV theme and viewport itself. */
    private fun ComposeContentTestRule.assertNoClippingAtLargest(
        settle: ComposeContentTestRule.() -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = FONT_SCALE_20)) {
                SeerrTvTheme { Box(Modifier.fillMaxSize()) { content() } }
            }
        }
        waitForIdle()
        settle()
        assertTrue("only a few text nodes were checked", assertNoTextClipped() >= 3)
    }
}
