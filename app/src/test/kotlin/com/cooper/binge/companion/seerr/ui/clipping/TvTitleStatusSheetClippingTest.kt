package com.cooper.binge.companion.seerr.ui.clipping

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.binge.designsystem.testing.assertNoTextClipped
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.discover.TvReportTarget
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvStatusFacts
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleStatusSheet
import com.cooper.binge.companion.seerr.ui.tv.requests.TvReportOnPhoneStep
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val WORST_SERVER = "The Extended Home Media Server Of The Whole Family In The Upstairs Study"
private const val WORST_TITLE = "The Lord of the Rings: The Fellowship of the Ring (Extended Director's Cut Special Edition)"
private const val MIN_TEXTS = 4
private const val MIN_CODE_TEXTS = 2

/**
 * The status sheet's header and rows, and its report code page, at their worst: a long server name and title, a note, and every action. No text is cut off by the
 * box that holds it at 1.3 or at 2.0. A header's lines have a limit, so the bounds are checked and not overflow.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvTitleStatusSheetClippingTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    @Test fun `every action at 1_3`() = check(FONT_SCALE_13, everyAction())

    @Test fun `every action at 2_0`() = check(FONT_SCALE_20, everyAction())

    @Test fun `nothing to do at 1_3`() = check(FONT_SCALE_13, nothingToDo())

    @Test fun `nothing to do at 2_0`() = check(FONT_SCALE_20, nothingToDo())

    @Test fun `report code at 1_3`() = checkContent(FONT_SCALE_13, MIN_CODE_TEXTS) { ReportStep() }

    @Test fun `report code at 2_0`() = checkContent(FONT_SCALE_20, MIN_CODE_TEXTS) { ReportStep() }

    @Composable
    private fun ColumnScope.ReportStep() =
        TvReportOnPhoneStep("https://seerr.example/tv/1", WORST_SERVER, WORST_TITLE, is4k = true, rows = TvSheetRows.None)

    private fun facts(
        state: TitleState,
        fourKOpen: Boolean,
        report: TvReportTarget?,
    ) = TvStatusFacts(
        title = WORST_TITLE,
        state = state,
        canRequest = true,
        requestCount = 1,
        fourKOpen = fourKOpen,
        remainingOpen = fourKOpen,
        mayUnblock = false,
        report = report,
        meta = "2001 · 2h 58m",
    )

    private fun everyAction() =
        facts(TitleState.PartiallyAvailable, fourKOpen = true, report = TvReportTarget("https://seerr.example/tv/1", "Seerr", false))

    private fun nothingToDo() = facts(TitleState.Processing, fourKOpen = false, report = null)

    private fun check(
        fontScale: Float,
        facts: TvStatusFacts,
    ) = checkContent(fontScale, MIN_TEXTS) {
        TvTitleStatusSheet(
            facts = facts,
            rows = TvSheetRows.None,
            onRow = {},
            onClose = {},
            server = TvRequestServerState.Ready(WORST_SERVER, null),
        )
    }

    private fun checkContent(
        fontScale: Float,
        minTexts: Int,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                SeerrTvTheme { Sheet(content) }
            }
        }
        rule.waitForIdle()
        val checked = rule.assertNoTextClipped()
        assertTrue("only $checked text nodes were checked", checked >= minTexts)
    }

    @Composable
    private fun Sheet(content: @Composable ColumnScope.() -> Unit) {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd), content = content)
        }
    }
}
