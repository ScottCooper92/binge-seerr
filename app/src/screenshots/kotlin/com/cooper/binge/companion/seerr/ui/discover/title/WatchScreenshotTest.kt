package com.cooper.binge.companion.seerr.ui.discover.title

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.preview.SeerrComponentPreviews
import com.cooper.binge.companion.seerr.preview.SeerrFontScale13ComponentPreviews
import com.cooper.binge.companion.seerr.preview.SeerrFontScale20ComponentPreviews
import com.cooper.binge.companion.seerr.preview.SheetFrame
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb

/**
 * The Watch button for each thing it can say, and the sheet that asks which app. The sheet is a modal window, which does
 * not capture, so its content renders on the sheet's container colour as the other sheets' frames do.
 */
class WatchScreenshotTest {
    /** Every label: one app's verb and name, a verb the apps share, the mix, and the web page where no app answers. */
    @PreviewTest
    @SeerrComponentPreviews
    @Composable
    fun labels() = Labels()

    @PreviewTest
    @SeerrFontScale13ComponentPreviews
    @Composable
    fun labelsLargeText() = Labels()

    @PreviewTest
    @SeerrFontScale20ComponentPreviews
    @Composable
    fun labelsLargestText() = Labels()

    /** The sheet with an Ephyra that plays and the phone app that opens: plays first. */
    @PreviewTest
    @SeerrComponentPreviews
    @Composable
    fun sheet() = Sheet()

    @PreviewTest
    @SeerrFontScale20ComponentPreviews
    @Composable
    fun sheetLargestText() = Sheet()
}

private val PLAY = WatchChoice("Ephyra", WatchVerb.Play, Intent("preview.PLAY"))
private val OPEN = WatchChoice("Jellyfin", WatchVerb.Open, Intent("preview.OPEN"))
private val OPEN_TOO = WatchChoice("Emby", WatchVerb.Open, Intent("preview.OPEN_TOO"))

@Composable
private fun Labels() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            TitleWatch(listOf(PLAY), null),
            TitleWatch(listOf(OPEN), null),
            TitleWatch(listOf(PLAY, PLAY), null),
            TitleWatch(listOf(OPEN, OPEN_TOO), null),
            TitleWatch(listOf(OPEN, PLAY), null),
            TitleWatch(emptyList(), "https://jellyfin.example.com/web/", serverName = "Jellyfin"),
        ).forEach { WatchPrimary(it, onClick = {}, modifier = Modifier) }
    }
}

@Composable
private fun Sheet() =
    SheetFrame {
        WatchChoiceContent(choices = listOf(PLAY, OPEN), onPick = {})
    }
