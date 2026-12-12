package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageUiState
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageViewModel
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasViewModel
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage

/**
 * A person's page, over the phone's view model for them: loading, failed in place with a retry, or ready, with their credits in a tab. It is
 * an entry on the overlay stack, so the view model is the entry's own and ends with it, and Back is the surface's. A credit's OK opens that
 * title through [onOpenTitle], above this page.
 */
@Composable
internal fun TvPersonEntry(
    ref: TvPersonRef,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<PersonPageViewModel, PersonPageViewModel.Factory>(
            key = "tv-person-${ref.personId}",
            creationCallback = { it.create(ref.personId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extrasModel = hiltViewModel<TitleExtrasViewModel>(key = "tv-person-extras-${ref.personId}")
    val extras by extrasModel.uiState.collectAsStateWithLifecycle()
    // The rating a credit's own details carry, which its title page shows, in place of the list's once focus has read it.
    val ratings = remember(extras) { extras.answers.detailRatings() }
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    when (val current = state) {
        PersonPageUiState.Loading -> TvPersonLoadingPage()
        is PersonPageUiState.Error -> TvSeerrErrorPage(current.error, viewModel::load, hosting = TvPageHosting.Overlay)
        is PersonPageUiState.Ready -> {
            val view = current.toTvView(resources, locale, onRetryCredits = viewModel::retryCredits)
            val titles = (view.credits as? TvPersonCredits.Ready)?.credits.orEmpty()
            TvPersonPage(
                view = view,
                onOpenCredit = { key -> titles.firstOrNull { it.key == key }?.let { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) } },
                extras = { key -> extras.answers.tvExtrasFor(key, listYear = null) },
                onNeedExtras = { key -> parseTitleKey(key)?.let { (kind, id) -> extrasModel.onNeedExtras(kind, id) } },
                ratings = ratings,
            )
        }
    }
}

/** A credit as a card: the title, its poster, backdrop and score, and the part they played as the line under it. */
internal fun PersonCredit.toHubItem(): TvHubItem =
    TvHubItem(
        key = key,
        title = title,
        posterUrl = posterUrl,
        rating = rating,
        backdropUrl = backdropUrl,
        overview = role,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
    )
