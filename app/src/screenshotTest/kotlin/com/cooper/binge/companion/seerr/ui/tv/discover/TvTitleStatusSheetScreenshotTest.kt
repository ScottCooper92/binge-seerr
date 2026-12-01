package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState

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
    ) = TvStatusFacts("Hero Movie", state, canRequest, requestCount, fourKOpen, remainingOpen, mayUnblock)

    private fun moreToAsk() = facts(TitleState.PartiallyAvailable, requestCount = 2, fourKOpen = true, remainingOpen = true)

    @Composable
    private fun Sheet(facts: TvStatusFacts) {
        SheetFrame { TvTitleStatusSheet(facts, remember { FocusRequester() }, onRow = {}, onClose = {}) }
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
