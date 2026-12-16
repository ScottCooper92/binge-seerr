package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvLargestFontScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.requests.TvReportOnPhoneStep

/**
 * A title's status sheet on the panel, as it stands in each state: nothing to do, more to ask for, and a blocklisted title that may be
 * unblocked. The sheet's scrim and focus trap are the modal half and are not framed.
 */
class TvTitleStatusSheetScreenshotTest {
    private fun facts(
        state: TitleState,
        requestCount: Int = 1,
        fourKOpen: Boolean = false,
        remainingOpen: Boolean = false,
        mayUnblock: Boolean = false,
        canRequest: Boolean = true,
        report: TvReportTarget? = null,
    ) = TvStatusFacts(
        "Hero Movie",
        state,
        canRequest,
        requestCount,
        fourKOpen,
        remainingOpen,
        mayUnblock,
        report = report,
        meta = "2001 · 2h 10m",
    )

    private val report = TvReportTarget("https://seerr.example/movie/900", "Jellyseerr", is4k = false)

    private fun moreToAsk() = facts(TitleState.PartiallyAvailable, requestCount = 2, fourKOpen = true, remainingOpen = true)

    @Composable
    private fun Sheet(facts: TvStatusFacts) {
        SheetFrame {
            TvTitleStatusSheet(facts, TvSheetRows.None, onRow = {}, onClose = {}, server = TvRequestServerState.Ready("Jellyseerr", null))
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Requested() = Sheet(facts(TitleState.Requested, requestCount = 0))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RequestedLargeText() = Sheet(facts(TitleState.Requested, requestCount = 0))

    /** A pending title with a request on file opens this sheet from the primary: the state, and no note about another user. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RequestedWithARequestOnFile() = Sheet(facts(TitleState.Requested, requestCount = 1))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Processing() = Sheet(facts(TitleState.Processing))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun InTheLibraryWithMoreToAsk() = Sheet(moreToAsk())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun InTheLibraryWithMoreToAskLargeText() = Sheet(moreToAsk())

    /** The one state with every action: more to ask for and a report. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun WithEveryAction() = Sheet(facts(TitleState.PartiallyAvailable, fourKOpen = true, remainingOpen = true, report = report))

    /** Report an issue opens the code the phone scans, from the title's own page. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ReportCode() = SheetFrame { ReportStep(is4k = false) }

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun ReportCodeLargestText() = SheetFrame { ReportStep(is4k = false) }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ReportCodeFourK() = SheetFrame { ReportStep(is4k = true) }

    /** The code focused: the whole ring is drawn, with room under the text and inside the scroll's edge. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ReportCodeFocused() = SheetFrame { ReportStep(is4k = false, focused = true) }

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun ReportCodeFocusedLargestText() = SheetFrame { ReportStep(is4k = false, focused = true) }

    @Composable
    private fun ColumnScope.ReportStep(
        is4k: Boolean,
        focused: Boolean? = null,
    ) = TvReportOnPhoneStep(report.code, report.serverName, "Hero Movie", is4k, TvSheetRows.None, codeFocused = focused)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Available() = Sheet(facts(TitleState.Available))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Blocklisted() = Sheet(facts(TitleState.Blocklisted, mayUnblock = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun BlocklistedWithoutTheRight() = Sheet(facts(TitleState.Blocklisted))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AccountMayNotRequest() = Sheet(facts(TitleState.Request, canRequest = false))
}

@Composable
private fun SheetFrame(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd), content = content)
    }
}
