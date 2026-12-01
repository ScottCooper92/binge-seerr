package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvHubRowFailure
import com.binge.designsystem.tv.template.TvPersonPage
import com.binge.designsystem.tv.template.TvPersonPageState
import com.binge.designsystem.tv.template.TvPersonProfile
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.person.PersonCredits
import com.cooper.binge.companion.seerr.ui.discover.person.PersonCreditsState
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageUiState
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageViewModel
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import com.cooper.binge.companion.seerr.core.ui.R as UiR

private const val MOVIES_ROW = "movies"
private const val SERIES_ROW = "series"
private const val CREDITS_ROW = "credits"

/**
 * A person's page, over the phone's view model for them: loading, failed in place with a retry, or ready, with their credits as a row of
 * films and a row of shows. It is an entry on the overlay stack, so the view model is the entry's own and ends with it, and [closer],
 * the surface's, is what Back calls. A credit's OK opens that title through [onOpenTitle], above this page.
 */
@Composable
internal fun TvPersonEntry(
    ref: TvPersonRef,
    closer: TvOverlayCloser,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<PersonPageViewModel, PersonPageViewModel.Factory>(
            key = "tv-person-${ref.personId}",
            creationCallback = { it.create(ref.personId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val titles = ((state as? PersonPageUiState.Ready)?.credits as? PersonCreditsState.Ready)?.credits?.titles().orEmpty()
    // The rating a credit's own details carry, which its title page shows, in place of the list's once focus has read it.
    val ratings = remember { mutableStateMapOf<String, Float>() }
    val loadExtras: LoadHubExtras = viewModel::titleExtras
    TvPersonPage(
        state = state.toTvState(onRetry = viewModel::load, onRetryCredits = viewModel::retryCredits).withDetailRatings(ratings),
        titleExtras = loadExtras.forCards(ratings),
        closer = closer,
        onCreditClick = { _, _, item -> titles.firstOrNull { it.key == item.key }?.let { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) } },
        loadingDescription = stringResource(R.string.tv_person_loading),
    )
}

/** The page's credit cards with the ratings their titles' details gave; any other state is as it was. */
internal fun TvPersonPageState.withDetailRatings(ratings: Map<String, Float>): TvPersonPageState =
    if (this is TvPersonPageState.Ready) {
        TvPersonPageState.Ready(
            profile = profile,
            credits = credits.map { row -> row.copy(items = row.items.withDetailRatings(ratings)) },
            noCreditsMessage = noCreditsMessage,
        )
    } else {
        this
    }

/** Every title the person is in, once: a title they acted in and also made is one card. */
internal fun PersonCredits.titles(): List<PersonCredit> = (cast + crew).distinctBy { it.key }

/** The page's state as the design system draws it; a failure to read the credits is the credits row's own, with the profile kept. */
@Composable
internal fun PersonPageUiState.toTvState(
    onRetry: () -> Unit,
    onRetryCredits: () -> Unit,
): TvPersonPageState =
    when (this) {
        PersonPageUiState.Loading -> TvPersonPageState.Loading
        is PersonPageUiState.Error ->
            TvPersonPageState.Failed(
                failure = TvFailure(error.toErrorKind(), stringResource(error.titleRes()), stringResource(error.messageRes())),
                onRetry = onRetry,
            )
        is PersonPageUiState.Ready ->
            TvPersonPageState.Ready(
                profile =
                    TvPersonProfile(
                        name = person.name,
                        portraitUrl = person.photoUrl,
                        knownFor = person.knownFor,
                        biography = person.biography,
                    ),
                credits = credits.toRows(onRetryCredits),
                noCreditsMessage = stringResource(R.string.tv_person_no_credits),
            )
    }

@Composable
private fun PersonCreditsState.toRows(onRetry: () -> Unit): List<TvHubRow<TvHubItem>> {
    val heading = stringResource(R.string.tv_person_credits)
    return when (this) {
        PersonCreditsState.Loading -> listOf(TvHubRow(CREDITS_ROW, heading, emptyList(), isLoading = true))
        is PersonCreditsState.Error ->
            listOf(
                TvHubRow(
                    CREDITS_ROW,
                    heading,
                    emptyList(),
                    failure =
                        TvHubRowFailure(
                            stringResource(R.string.tv_person_credits_failed),
                            stringResource(UiR.string.action_try_again),
                            onRetry,
                        ),
                ),
            )
        is PersonCreditsState.Ready -> {
            val (movies, series) = credits.titles().partition { it.kind != TitleKind.Series }
            val moviesHeading = stringResource(R.string.tv_person_movies)
            val seriesHeading = stringResource(R.string.tv_person_series)
            listOfNotNull(
                creditRow(MOVIES_ROW, moviesHeading, movies),
                creditRow(SERIES_ROW, seriesHeading, series),
            )
        }
    }
}

private fun creditRow(
    key: String,
    heading: String,
    credits: List<PersonCredit>,
): TvHubRow<TvHubItem>? {
    if (credits.isEmpty()) return null
    return TvHubRow(key, heading, credits.map(PersonCredit::toHubItem), loops = false)
}

/** A credit as a card: the title, its poster and score, and the part they played as the line under it. */
internal fun PersonCredit.toHubItem(): TvHubItem =
    TvHubItem(
        key = key,
        title = title,
        posterUrl = posterUrl,
        rating = rating,
        overview = role,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
    )
