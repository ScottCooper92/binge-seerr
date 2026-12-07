package com.cooper.binge.companion.seerr.ui.clipping

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Density
import com.binge.designsystem.component.BingeChoice
import com.binge.designsystem.component.BingeChoiceList
import com.binge.designsystem.component.BingeChoiceSheetContent
import com.binge.designsystem.testing.assertNoTextClipped
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.discover.title.TitleWatch
import com.cooper.binge.companion.seerr.ui.discover.title.WatchPrimary
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.rowLabel
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.TvWatchChoicePage
import com.cooper.binge.companion.seerr.ui.tv.tvWatchHandOff
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.cooper.binge.companion.seerr.core.ui.R as UiR

private val PLAY = WatchChoice("Ephyra for the Upstairs Living Room", WatchVerb.Play, Intent("test.PLAY"))
private val OPEN = WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN"))

/** The Watch button in each label and the sheet that asks which app, at font scales 1.3 and 2.0, with a long app name. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h12000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WatchClippingTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    @Test fun `the labels at 1_3`() = rule.assertNoClippingAt(FONT_SCALE_13) { Labels() }

    @Test fun `the labels at 2_0`() = rule.assertNoClippingAt(FONT_SCALE_20) { Labels() }

    @Test fun `the sheet at 1_3`() = rule.assertNoClippingAt(FONT_SCALE_13) { SheetRows() }

    @Test fun `the sheet at 2_0`() = rule.assertNoClippingAt(FONT_SCALE_20) { SheetRows() }

    @Composable
    private fun Labels() =
        Column {
            listOf(
                TitleWatch(listOf(PLAY), null),
                TitleWatch(listOf(OPEN, OPEN.copyNamed("Emby")), null),
                TitleWatch(listOf(PLAY, OPEN), null),
                TitleWatch(emptyList(), "https://jf.example/", serverName = "Jellyfin"),
            ).forEach { WatchPrimary(it, onClick = {}, modifier = Modifier) }
        }

    @Composable
    private fun SheetRows() =
        BingeChoiceSheetContent(
            title = stringResource(UiR.string.watch_watch),
            choices = BingeChoiceList.Ready(listOf(PLAY, OPEN).map { BingeChoice(it, it.rowLabel(), icon = it.verb.icon) }),
            selected = null,
            onSelect = {},
        )
}

private fun WatchChoice.copyNamed(name: String) = WatchChoice(name, verb, intent)

/** The TV's page that asks which app, at 1.3 and at 2.0, in the side sheet's panel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvWatchPageClippingTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    @Test fun `the page at 1_3`() = rule.assertNoTvClippingAt(FONT_SCALE_13) { Page() }

    @Test fun `the page at 2_0`() = rule.assertAtLargest { Page() }

    @Composable
    private fun Page() {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) { Rows() }
        }
    }

    @Composable
    private fun ColumnScope.Rows() {
        val handOff = tvWatchHandOff(listOf(PLAY, OPEN)) {}
        if (handOff != null) TvWatchChoicePage(handOff, TvSheetRows.None)
    }

    private fun ComposeContentTestRule.assertAtLargest(content: @Composable () -> Unit) {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = FONT_SCALE_20)) {
                SeerrTvTheme { Box(Modifier.fillMaxSize()) { content() } }
            }
        }
        waitForIdle()
        assertTrue("only a few text nodes were checked", assertNoTextClipped() >= 2)
    }
}
