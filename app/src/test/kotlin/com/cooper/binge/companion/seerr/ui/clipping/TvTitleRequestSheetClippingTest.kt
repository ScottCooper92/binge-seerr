package com.cooper.binge.companion.seerr.ui.clipping

import androidx.compose.foundation.layout.Box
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
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.discover.PreviewDestination
import com.cooper.binge.companion.seerr.ui.tv.discover.REQUEST_PAGE_ROOT
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestSheetActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestSheetPages
import com.cooper.binge.companion.seerr.ui.tv.discover.previewRequestState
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

/**
 * The TV request sheet's header and rows at its worst: a long server name and title, versions, destinations and a show's seasons. No text
 * is cut off by the box that holds it at 1.3 or at 2.0. A header's lines have a limit, so the bounds are checked and not overflow.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvTitleRequestSheetClippingTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    @Test fun `a film with versions and destinations at 1_3`() = check(FONT_SCALE_13, film())

    @Test fun `a film with versions and destinations at 2_0`() = check(FONT_SCALE_20, film())

    @Test fun `a show with a locked season at 1_3`() = check(FONT_SCALE_13, show())

    @Test fun `a show with a locked season at 2_0`() = check(FONT_SCALE_20, show())

    @Test fun `a failed send at 2_0`() = check(FONT_SCALE_20, previewRequestState(failed = true, title = WORST_TITLE))

    private fun film() =
        previewRequestState(versions = true, destination = PreviewDestination.Ready, title = WORST_TITLE, meta = "2001 · 2h 58m")

    private fun show() = previewRequestState(show = true, versions = true, title = WORST_TITLE)

    private fun check(
        fontScale: Float,
        state: RequestSheetUiState.Ready,
    ) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                SeerrTvTheme { Sheet(state) }
            }
        }
        rule.waitForIdle()
        val checked = rule.assertNoTextClipped()
        assertTrue("only $checked text nodes were checked", checked >= MIN_TEXTS)
    }

    @Composable
    private fun Sheet(state: RequestSheetUiState.Ready) {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
                TvRequestSheetPages(
                    target = state.target,
                    state = state,
                    server = TvRequestServerState.Ready(WORST_SERVER, null),
                    page = REQUEST_PAGE_ROOT,
                    rows = TvSheetRows.None,
                    onOpen = {},
                    actions = TvRequestSheetActions.None,
                )
            }
        }
    }
}
