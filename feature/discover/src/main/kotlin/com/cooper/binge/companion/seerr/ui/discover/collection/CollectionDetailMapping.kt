package com.cooper.binge.companion.seerr.ui.discover.collection

import android.content.res.Resources
import com.binge.designsystem.component.MediaResult
import com.binge.designsystem.component.MediaResultKind
import com.binge.designsystem.template.CollectionDetail
import com.binge.designsystem.template.CollectionDetailState
import com.binge.designsystem.template.ScreenAction
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.collection.CollectionDetails
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import java.time.LocalDate
import java.util.Locale

/**
 * The collection page's state as the shared template takes it: plain values, with every word already in the user's language.
 * [allowLocalNetwork] is the action a blocked local server needs; Try again cannot fix that, so it replaces it.
 */
fun CollectionPageUiState.toDetailState(
    resources: Resources,
    allowLocalNetwork: ScreenAction? = null,
    /** TMDB's genre names by id, for the genres line; empty where they could not be read, and the line is then left off. */
    genreNames: Map<Int, String> = emptyMap(),
    locale: Locale = Locale.getDefault(),
    today: LocalDate = LocalDate.now(),
): CollectionDetailState =
    when (this) {
        CollectionPageUiState.Loading -> CollectionDetailState.Loading()
        is CollectionPageUiState.Error ->
            CollectionDetailState.Failed(
                kind = error.toErrorKind(),
                title = resources.getString(error.titleRes()),
                message = resources.getString(error.messageRes()),
                retryable = !(error == SeerrError.LocalNetworkDenied && allowLocalNetwork != null),
                secondary = allowLocalNetwork.takeIf { error == SeerrError.LocalNetworkDenied },
            )
        is CollectionPageUiState.Ready ->
            CollectionDetailState.Content(
                collection.toDetail(mayRequest, resources, genreNames, locale, today),
            )
    }

private fun CollectionDetails.toDetail(
    mayRequest: Boolean,
    resources: Resources,
    genreNames: Map<Int, String>,
    locale: Locale,
    today: LocalDate,
): CollectionDetail {
    val films = resources.getQuantityString(R.plurals.collection_page_films, parts.size, parts.size)
    return CollectionDetail(
        title = name,
        backdropUrl = backdropUrl,
        metaText =
            CollectionMetaParts(
                films = films,
                years = parts.yearsCovered(),
                genres = parts.sharedGenres(genreNames),
                rating = parts.averageRating(today, locale),
                toRequest = resources.getString(R.string.collection_page_to_request, toRequest).takeIf { mayRequest && toRequest > 0 },
            ).line(),
        overview = overview,
        overviewHeading = resources.getString(R.string.title_page_overview),
        partsHeading = resources.getString(R.string.collection_page_parts_heading),
        parts = parts.map { it.toResult(today, locale) },
        emptyMessage = resources.getString(R.string.collection_page_empty),
    )
}

/**
 * The rating and the year go in the row's own fields, so they follow the status chip and wrap with it. A film not out as of [today] has its
 * full release date in place of the year and no rating, since a score before release means nothing.
 */
fun TitleResult.toResult(
    today: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): MediaResult {
    val upcoming = upcomingDate(today, locale)
    return MediaResult(
        key = partKey(tmdbId),
        kind = MediaResultKind.Poster,
        imageUrl = artworkPath?.toTmdbPosterUrl(),
        name = name,
        rating = if (upcoming == null) rating?.takeIf { it > 0.0 }?.toFloat() else null,
        meta = upcoming ?: year,
        blurb = overview?.takeIf { it.isNotBlank() },
    )
}

fun partKey(tmdbId: Int) = tmdbId.toString()
