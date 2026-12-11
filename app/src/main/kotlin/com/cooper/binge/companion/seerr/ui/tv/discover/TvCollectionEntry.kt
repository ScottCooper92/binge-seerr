package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvCollectionDetail
import com.binge.designsystem.tv.template.TvCollectionPage
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.discover.collection.CollectionPageUiState
import com.cooper.binge.companion.seerr.ui.discover.collection.CollectionPageViewModel
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasViewModel
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind

/**
 * A collection's page, over the phone's view model for it: loading, failed in place with a retry, or ready, with its films in release
 * order. It is an entry on the overlay stack, so the view model is the entry's own and ends with it, and [closer], the surface's, is what
 * Back calls. A film's OK opens its page through [onOpenTitle], above this one. Requesting and blocking stay on the phone's page.
 */
@Composable
internal fun TvCollectionEntry(
    ref: TvCollectionRef,
    closer: TvOverlayCloser,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<CollectionPageViewModel, CollectionPageViewModel.Factory>(
            key = "tv-collection-${ref.collectionId}",
            creationCallback = { it.create(ref.collectionId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ready = state as? CollectionPageUiState.Ready
    val films = ready?.collection?.parts.orEmpty()
    val inOrder = films.inReleaseOrder()
    val extrasModel = hiltViewModel<TitleExtrasViewModel>(key = "tv-collection-extras-${ref.collectionId}")
    val extras by extrasModel.uiState.collectAsStateWithLifecycle()
    // The rating a film's own details carry, which its title page shows, in place of the list's once focus has read it.
    val ratings = remember(extras) { extras.answers.detailRatings() }
    val years = remember(films) { films.associate { it.toHubItem().key to it.year } }
    TvCollectionPage(
        state = state.toTvState(onRetry = viewModel::load).withDetailRatings(ratings),
        closer = closer,
        extras = { key -> extras.answers.tvExtrasFor(key, years[key]) },
        onNeedExtras = { key -> parseTitleKey(key)?.let { (kind, id) -> extrasModel.onNeedExtras(kind, id) } },
        onPartClick = { index, _ -> inOrder.getOrNull(index)?.let { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) } },
        loadingDescription = stringResource(R.string.tv_collection_loading),
    )
}

/** A collection's films oldest first, the order its row shows them in; a film with no year goes last, and ties keep the server's order. */
internal fun List<TitleResult>.inReleaseOrder(): List<TitleResult> = sortedBy { it.year?.toIntOrNull() ?: Int.MAX_VALUE }

/** The page's film cards with the ratings their titles' details gave; any other state is as it was. */
internal fun TvCollectionPageState.withDetailRatings(ratings: Map<String, Float>): TvCollectionPageState =
    if (this is TvCollectionPageState.Ready) {
        TvCollectionPageState.Ready(
            collection = collection.copy(parts = collection.parts.withDetailRatings(ratings)),
            noPartsMessage = noPartsMessage,
        )
    } else {
        this
    }

/** The page's state as the design system draws it. */
@Composable
internal fun CollectionPageUiState.toTvState(onRetry: () -> Unit): TvCollectionPageState =
    when (this) {
        CollectionPageUiState.Loading -> TvCollectionPageState.Loading
        is CollectionPageUiState.Error ->
            TvCollectionPageState.Failed(
                failure = TvFailure(error.toErrorKind(), stringResource(error.titleRes()), stringResource(error.messageRes())),
                onRetry = onRetry,
            )
        is CollectionPageUiState.Ready ->
            TvCollectionPageState.Ready(
                collection =
                    TvCollectionDetail(
                        name = collection.name,
                        backdropUrl = collection.backdropUrl,
                        posterUrl = collection.posterUrl,
                        overview = collection.overview,
                        partsHeading = stringResource(R.string.tv_collection_parts),
                        parts = collection.parts.inReleaseOrder().map(TitleResult::toHubItem),
                    ),
                noPartsMessage = stringResource(R.string.tv_collection_no_parts),
            )
    }

/** A film as a card: its poster, score and year. Its key names the kind, as a film and a show can share an id. */
internal fun TitleResult.toHubItem(): TvHubItem =
    TvHubItem(
        key = "${kind.name}-$tmdbId",
        title = name,
        posterUrl = artworkPath?.toTmdbPosterUrl(),
        rating = rating?.toFloat()?.takeIf { it > 0f },
        backdropUrl = backdropPath?.toTmdbBackdropUrl(),
        year = year,
        overview = overview,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
    )
