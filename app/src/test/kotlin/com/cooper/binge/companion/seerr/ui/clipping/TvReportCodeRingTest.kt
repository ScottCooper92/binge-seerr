package com.cooper.binge.companion.seerr.ui.clipping

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.requests.TvReportOnPhoneStep
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The focused code's ring, which is drawn outside the code's bounds, lies inside the box that scrolls it, at 1.0 and at 2.0. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvReportCodeRingTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    @Test fun `the ring is inside the scroll at 1_0`() = check(1f)

    @Test fun `the ring is inside the scroll at 2_0`() = check(FONT_SCALE_20)

    private fun check(fontScale: Float) {
        var pixelsPerDp = 1f
        rule.setContent {
            val density = LocalDensity.current
            pixelsPerDp = density.density
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                SeerrTvTheme {
                    Box(Modifier.fillMaxSize()) {
                        TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
                            TvReportOnPhoneStep("https://seerr.example/tv/1", "Seerr", "Hero Movie", is4k = true, rows = TvSheetRows.None)
                        }
                    }
                }
            }
        }
        val code =
            rule
                .onAllNodes(
                    hasContentDescription(string(R.string.tv_detail_report_scan_hint), substring = true) and isFocusable(),
                ).onFirst()
        code.performScrollTo()
        code.requestFocus()
        code.assertIsFocused()
        rule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        rule.waitForIdle()

        val scrolls =
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()
        val scroll = scrolls.last().boundsInRoot
        val info = scrolls.map { "${it.boundsInRoot} at ${it.config[SemanticsProperties.VerticalScrollAxisRange].value()}" }
        val bounds = code.fetchSemanticsNode().boundsInRoot
        val ring = with(Density(pixelsPerDp)) { (RING_WIDTH + RING_GAP).dp.toPx() }
        assertTrue("ring top $bounds in $scroll", bounds.top - ring >= scroll.top)
        assertTrue("ring bottom $bounds in $scroll $info", bounds.bottom + ring <= scroll.bottom)
        assertTrue("ring start $bounds in $scroll", bounds.left - ring >= scroll.left)
        assertTrue("ring end $bounds in $scroll", bounds.right + ring <= scroll.right)
    }
}

private const val RING_WIDTH = 3
private const val RING_GAP = 4

private const val SETTLE_MILLIS = 1_000L
