package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.template.TvAvatarGridPage
import com.binge.designsystem.tv.template.TvAvatarGridState
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews

/** The full crew page: the people under a heading for each department, a person in two departments listed in both. */
class TvCrewGridScreenshotTest {
    @Composable
    private fun Grid(focusedKey: String? = null) {
        val grid = crewGrid(previewCrewCredits(), listOf("Directing", "Writing", "Sound"))
        TvAvatarGridPage(
            heading = "Crew",
            state = TvAvatarGridState.Ready(grid.items),
            onItemClick = {},
            initialFocusedKey = focusedKey,
        )
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Sectioned() = Grid()

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun FocusedUnderAHeading() = Grid(focusedKey = "crew/1/2")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SectionedLargeText() = Grid()
}
