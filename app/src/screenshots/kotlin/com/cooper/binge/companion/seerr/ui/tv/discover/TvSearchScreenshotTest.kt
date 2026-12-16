package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.ui.search.title.Trending
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount

private val NoActions = TvTitleSearchActions({}, {}, {}, {}, {}, {})

private fun result(
    kind: TitleKind,
    id: Int,
    year: String? = "2024",
    rating: Double? = null,
) = TitleResult(kind, id, "Result $id", year, null, null, null, rating, TitleAvailability.None, null)

/** Rated titles, an unrated one and a person, who has no rating. */
private val Ratings = listOf(7.8, 8.4, null, null, 6.1, 9.0)

private fun ready(
    bare: Boolean = false,
    typed: String = "result",
    recents: List<String> = emptyList(),
    trending: Trending = Trending.Loading,
): TitleSearchUiState.Ready {
    val all =
        listOf(TitleKind.Movie, TitleKind.Series, TitleKind.Person, TitleKind.Movie, TitleKind.Series, TitleKind.Movie)
            .mapIndexed { i, kind -> result(kind, i + 1, year = "2024".takeUnless { bare }, rating = Ratings[i]) }
    return TitleSearchUiState.Ready(
        text = typed,
        results = all,
        loaded = all.size,
        type = SearchType.All,
        counts = emptyMap(),
        genreNames = emptyMap(),
        hasMore = false,
        appending = false,
        appendFailed = false,
        query = typed,
        recents = recents,
        trending = trending,
    )
}

/** The television Search tab under the top bar: idle with recents and trending, results, a result with only its name, loading, empty and failed. */
class TvSearchScreenshotTest {
    @Composable
    private fun Page(state: TitleSearchUiState) {
        PreviewTabShell(
            account = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null),
            tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests),
            tab = TvTab.Search,
        ) { TvTitleSearch(state = state, actions = NoActions) }
    }

    private fun idle() =
        TitleSearchUiState.Idle(
            "",
            listOf("Inception", "Dune"),
            Trending.Ready(listOf(result(TitleKind.Movie, 11, rating = 7.2)), listOf(result(TitleKind.Series, 12))),
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Idle() = Page(idle())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun IdleLargeText() = Page(idle())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Results() = Page(ready())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ResultsLargeText() = Page(ready())

    private fun typing() =
        ready(
            typed = "in",
            recents = listOf("Inception", "Interstellar", "Dune"),
            trending =
                Trending.Ready(
                    listOf(result(TitleKind.Movie, 21).copy(name = "Indiana Jones")),
                    listOf(result(TitleKind.Series, 22).copy(name = "Industry")),
                ),
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ResultsWithSuggestionsWhileTyping() = Page(typing())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ResultsWithSuggestionsWhileTypingLargeText() = Page(typing())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ResultsNoYear() = Page(ready(bare = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Page(TitleSearchUiState.Loading("result"))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoResults() = Page(TitleSearchUiState.NoResults("zzz", "zzz", SearchType.All))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Page(TitleSearchUiState.Error("result", SeerrError.Unreachable))
}
