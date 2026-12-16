package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.preview.BACKDROP_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.BACKDROP_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvLargestFontScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.cooper.binge.companion.seerr.ui.tv.tvWatchHandOff

/**
 * A title's page on television: at rest with every field, with only its name and nothing to request, loading, a show's seasons, and the
 * seasons' read failing in place. The name is drawn in each, as the design system draws it with no logo, so a frame shows it.
 */
class TvTitleScreenshotTest {
    private val moreSeasons = TvRequestAction("Request the remaining seasons", fourK = false)

    @Composable
    private fun Page(
        view: TvTitleView,
        expandedOn: String? = null,
        notice: TvPageNotice? = null,
    ) {
        WithPreviewArtwork(BACKDROP_WIDTH_PX, BACKDROP_HEIGHT_PX) {
            TvTitlePage(
                view = view,
                actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
                actionsFocus = remember { FocusRequester() },
                initialExpanded = expandedOn != null,
                initialTabKey = expandedOn,
                notice = notice,
            )
        }
    }

    private fun requested(facts: List<String> = listOf("Requested", "2024", "2h 11m")) =
        previewTitleView(request = null, status = TvStatusAction("Requested"), facts = facts)

    private fun openInJellyfin() = tvWatchHandOff(listOf(WatchChoice("Jellyfin", WatchVerb.Open, Intent("preview.OPEN")))) {}

    /** An available title with its app installed: Open leads, then what can still be requested, the status, the watchlist and Block. */
    private fun withEveryButton() =
        previewTitleView(
            request = TvRequestAction("Request remaining seasons", fourK = false),
            status = TvStatusAction("Partial"),
            watchlist = TvWatchlistAction(onList = false),
            canBlock = true,
            watch = openInJellyfin(),
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun OpenWithEveryButton() = Page(withEveryButton())

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun OpenWithEveryButtonLargestText() = Page(withEveryButton())

    /** Nothing left to request: Open leads and the status keeps its button. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun OpenWithNothingToRequest() =
        Page(
            previewTitleView(
                request = null,
                status = TvStatusAction("Available"),
                watch = openInJellyfin(),
                watchlist = TvWatchlistAction(false),
            ),
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AtRest() = Page(previewTitleView())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun AtRestLargeText() = Page(previewTitleView())

    /** The list gave only a name: no backdrop, synopsis, genres, score, certification, people or request. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun OnlyAName() = Page(previewBareTitleView())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun OnlyANameLargeText() = Page(previewBareTitleView())

    /** A request on file and another version still open: the request, then the status that reaches the one on file. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RequestWithStatus() =
        Page(previewTitleView(request = TvRequestAction("Request in 4K", fourK = true), requestStatus = TvStatusAction("Failed")))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RequestWithStatusLargeText() =
        Page(previewTitleView(request = TvRequestAction("Request in 4K", fourK = true), requestStatus = TvStatusAction("Failed")))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RequestMoreSeasons() = Page(previewTitleView(request = moreSeasons, seasons = previewSeasons()))

    /** Already requested: the primary is the state, and the meta line says it too. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun StateRequested() = Page(requested())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun StateRequestedLargeText() = Page(requested())

    /** The state with its meta line cut to the one fact the server gave, as a title with no year or runtime has it. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun StateRequestedOnlyAFact() = Page(requested(facts = listOf("Requested")))

    /** A read that failed after a request: said in the meta line, with Try again beside the state. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RefreshFailed() = Page(requested(), notice = TvPageNotice("Couldn't refresh this page") {})

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RefreshFailedLargeText() = Page(requested(), notice = TvPageNotice("Couldn't refresh this page") {})

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SeasonsTab() = Page(previewTitleView(seasons = previewSeasons()), expandedOn = "seasons")

    /** Each season's pill says where the server holds it, and the episodes' meta line says the same of theirs. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SeasonsTabWithStates() = Page(previewTitleView(seasons = previewSeasons(withStates = true)), expandedOn = "seasons")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SeasonsTabWithStatesLargeText() = Page(previewTitleView(seasons = previewSeasons(withStates = true)), expandedOn = "seasons")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SeasonsReadFailed() = Page(previewTitleView(seasons = previewSeasons(SeerrError.Unreachable)), expandedOn = "seasons")

    /** Related titles the server already holds say so under their names, since the poster has no mark. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun MoreLikeThisWithStates() = Page(previewTitleView(similarAvailability = TitleAvailability.Available), expandedOn = "more")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun MoreLikeThisWithStatesLargeText() = Page(previewTitleView(similarAvailability = TitleAvailability.Pending), expandedOn = "more")

    /**
     * The Details tab: the scores under the title, the genre and keyword chips, then the facts as plain text. The frame without ratings
     * leaves the scores out and keeps the chips.
     */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun DetailsTabWithRatings() = Page(detailsView(withRatings = true), expandedOn = "details")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun DetailsTabWithRatingsLargeText() = Page(detailsView(withRatings = true), expandedOn = "details")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun DetailsTabWithoutRatings() = Page(detailsView(withRatings = false), expandedOn = "details")

    /** The Crew tab: the same portrait cells as Cast, with each person's job as the caption. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CrewTab() = Page(previewTitleView(withCrew = true), expandedOn = "crew")

    /** The Where to watch tab: the Stream and Buy tiers as logo tiles, with the credit under them. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun WhereToWatchTab() = Page(previewTitleView(withProviders = true), expandedOn = "providers")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun WhereToWatchTabLargeText() = Page(previewTitleView(withProviders = true), expandedOn = "providers")

    /** One tier has no chips, so its name heads the section: tiles for sale are not read as streaming. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun WhereToWatchTabOneBuyTier() = Page(previewTitleView(withProviders = true, onlyBuy = true), expandedOn = "providers")

    /** The Studios tab: tiles with the name on the plate where there is no logo. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun StudiosTab() = Page(previewTitleView(studios = previewStudios()), expandedOn = "studios")

    /** A film's collection as the single expanding row, its first film open; the card at the end that opens the whole collection is further along. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CollectionTab() = Page(previewTitleView(collection = previewCollectionView()), expandedOn = "collection")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CastTab() = Page(previewTitleView(), expandedOn = "cast")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = TvTitleLoadingPage(remember { FocusRequester() })

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = TvSeerrErrorPage(SeerrError.Unreachable, onRetry = {})
}

private fun detailsView(withRatings: Boolean) =
    previewTitleView(
        genres = previewChips("Drama", "Thriller", "Crime", "Mystery", "Action", "Adventure", "Comedy", "Romance"),
        keywords = previewChips("neo-noir", "heist", "bounty hunter", "revenge", "road trip", "dystopia", "anti hero", "book burning"),
        withRatings = withRatings,
    )
