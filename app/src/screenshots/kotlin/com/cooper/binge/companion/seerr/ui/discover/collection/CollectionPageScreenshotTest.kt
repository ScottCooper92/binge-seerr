package com.cooper.binge.companion.seerr.ui.discover.collection

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.preview.SeerrFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrNarrowTabletPreview
import com.cooper.binge.companion.seerr.preview.SeerrScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenStatePreview
import com.cooper.binge.companion.seerr.preview.SeerrSpanishPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTabletPanesPreview
import com.cooper.binge.companion.seerr.preview.SheetFrame
import com.cooper.binge.companion.seerr.seerr.SeerrError
import kotlinx.coroutines.flow.emptyFlow

private val NO_ACTIONS = CollectionPageActions({}, {}, {}, {}, {}, {}, {}, {}, {})

@Composable
private fun Frame(
    state: CollectionPageUiState,
    genreNames: Map<Int, String> = emptyMap(),
) = CollectionPageScreen(state, emptyFlow(), NO_ACTIONS, genreNames = genreNames, today = FRAME_TODAY)

/** The collection page: the layout once across the device matrix, then each state of it on the phone. */
class CollectionPageScreenshotTest {
    /** A film in each state the server can hold it in, so one is still left to request. */
    @PreviewTest
    @SeerrScreenPreviews
    @Composable
    fun mixed() = Frame(CollectionPageUiState.Ready(mixedCollection()))

    /** An 800dp portrait window: wider than the reading column, narrower than the expanded layout, so the page sits in a column. */
    @PreviewTest
    @SeerrNarrowTabletPreview
    @Composable
    fun narrowTablet() = Frame(CollectionPageUiState.Ready(mixedCollection(), mayRequest = true))

    /** A tablet in landscape, from w840dp: the template keeps its reading column and the pinned request button stays on it. */
    @PreviewTest
    @SeerrTabletPanesPreview
    @Composable
    fun wideTablet() = Frame(CollectionPageUiState.Ready(mixedCollection(), mayRequest = true))

    /** A viewer who may request: the pinned button names how many films it would ask for. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun requestable() = Frame(CollectionPageUiState.Ready(mixedCollection(), mayRequest = true))

    /** A viewer who may block collections: the overflow sits beside back. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun blockable() = Frame(CollectionPageUiState.Ready(mixedCollection(), mayBlock = true))

    /** Every film blocklisted, so the collection reads as blocked. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun blocked() = Frame(CollectionPageUiState.Ready(blockedCollection(), mayBlock = true))

    /** Every film already on the server: the count says no more to request. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun allAvailable() = Frame(CollectionPageUiState.Ready(allAvailableCollection()))

    /** The server gave no story and no synopses: the sections it left empty are left out. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun sparse() = Frame(CollectionPageUiState.Ready(sparseCollection()))

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun loading() = Frame(CollectionPageUiState.Loading)

    /** The skeleton at font scale 2, where a film's row is taller than its poster. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun loadingLargeFonts() = Frame(CollectionPageUiState.Loading)

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun error() = Frame(CollectionPageUiState.Error(SeerrError.Unreachable))

    /** The longest names at font scale 2. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun longLargeFonts() = Frame(CollectionPageUiState.Ready(longCollection()))

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun longSpanish() = Frame(CollectionPageUiState.Ready(longCollection()))

    /** A film not out yet shows its full release date and no rating; the years, the shared genres and the average sit under the title. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun upcomingFilm() = Frame(CollectionPageUiState.Ready(upcomingCollection(), mayRequest = true), FRAME_GENRES)

    /** The same at font scale 2: the line under the title wraps to the design system's two lines, and its end is cut there. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun upcomingFilmLargeFonts() = Frame(CollectionPageUiState.Ready(upcomingCollection(), mayRequest = true), FRAME_GENRES)

    /** The wide layout, where the films sit beside the title: the one not out yet shows its full date and no rating. */
    @PreviewTest
    @SeerrTabletPanesPreview
    @Composable
    fun upcomingFilmWide() = Frame(CollectionPageUiState.Ready(upcomingCollection(), mayRequest = true), FRAME_GENRES)

    /** The overflow's sheet for a collection that can be blocked: one destructive row. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun moreSheetBlock() = SheetFrame { CollectionMoreContent(blocked = false) }

    /** The overflow's sheet for a blocked collection: a plain Unblock row. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun moreSheetUnblock() = SheetFrame { CollectionMoreContent(blocked = true) }
}
