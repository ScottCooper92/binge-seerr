package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TITLE = "Hero Movie"
private const val META = "2001"
private const val SERVER = "Home Jellyseerr"

/** The sheet the primary button opens starts the same way whichever sheet it is: the server, the title and its meta line. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSheetHeaderTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val server = TvRequestServerState.Ready(SERVER, null)

    @Composable
    private fun Panel(content: @Composable ColumnScope.() -> Unit) {
        SeerrTvTheme {
            Box(Modifier.fillMaxSize()) { TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd), content = content) }
        }
    }

    private fun assertHeader() {
        rule.onNode(hasText(SERVER)).assertExists()
        rule.onNode(hasText(TITLE)).assertExists()
        rule.onNode(hasText(META)).assertExists()
    }

    @Test
    fun theRequestSheetDrawsTheHeaderForATitle() {
        val state = previewRequestState(title = TITLE, meta = META)
        rule.setContent {
            Panel {
                TvRequestSheetPages(state.target, state, server, REQUEST_PAGE_ROOT, TvSheetRows.None, {}, TvRequestSheetActions.None)
            }
        }

        assertHeader()
    }

    @Test
    fun theStatusSheetDrawsTheSameHeaderForTheSameTitleInEveryState() {
        var state by mutableStateOf(TitleState.Request)
        rule.setContent {
            Panel {
                TvTitleStatusSheet(
                    facts = TvStatusFacts(TITLE, state, canRequest = true, requestCount = 0, false, false, false, meta = META),
                    rows = TvSheetRows.None,
                    onRow = {},
                    onClose = {},
                    server = server,
                )
            }
        }

        TitleState.entries.forEach {
            state = it
            rule.waitForIdle()
            assertHeader()
        }
    }
}
