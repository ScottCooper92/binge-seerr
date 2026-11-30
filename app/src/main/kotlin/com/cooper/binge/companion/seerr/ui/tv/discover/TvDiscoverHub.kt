package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.template.TvExpandingRowsHub
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.titleKind
import com.cooper.binge.companion.seerr.discover.sliders.toCard
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi
import com.cooper.binge.companion.seerr.ui.hubs.title
import com.cooper.binge.companion.seerr.ui.hubs.toHeroItems
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** Row keys: a loaded row is its slider's id, which the server keeps; a placeholder for one still loading is its place in the queue. */
private const val PENDING_KEY = "pending-"
private const val SLIDER_KEY = "slider-"

/**
 * One discovery hub on television, Movies or TV: a hero, then the server's rows of posters in the server's order, each loading
 * on its own. It is the design system's expanding-rows hub over the phone hub's state, and the hero is the shell's arrival target.
 *
 * Tile rows (genres, studios, networks) are left out: a tile opens a grid television has no page for yet. [loadExtras] reads a focused
 * title's synopsis, length and age rating, once per title. [onOpenTitle] may do nothing until there is a title page.
 */
@Composable
internal fun TvDiscoverHub(
    tab: HubTab,
    state: DiscoverHubUiState,
    onRetry: () -> Unit,
    onOpenTitle: (HubCard) -> Unit,
    modifier: Modifier = Modifier,
    loadExtras: LoadHubExtras = NoHubExtras,
    initialFocusedKey: String? = null,
) {
    // Whether focus is anywhere in the page, read while it is still on the node a state change swaps, so the plate the state resolves
    // to takes focus only from a user who was already there.
    var holdsFocus by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize().onFocusChanged { holdsFocus = it.hasFocus }) {
        when (state) {
            is DiscoverHubUiState.Error -> TvSeerrErrorPage(state.error, onRetry, hosting = TvPageHosting.Destination)
            DiscoverHubUiState.Empty ->
                TvMessagePage(
                    body = stringResource(DiscoverR.string.hubs_empty_message),
                    icon = if (tab == HubTab.Movies) Icons.Filled.Movie else Icons.Filled.Tv,
                )
            else -> {
                val ready = state as? DiscoverHubUiState.Ready
                val rows = tvHubRows(tab, ready)
                TvExpandingRowsHub(
                    rows = rows,
                    item = HubCard::toHubItem,
                    onItemClick = { id -> ready?.hero?.firstOrNull { it.tmdbId == id }?.let { onOpenTitle(it.toCard()) } },
                    onRowItemClick = { _, card -> onOpenTitle(card) },
                    titleExtras = { card -> loadExtras.forTitle(card.kind, card.tmdbId, card.year) },
                    heroExtras = { hero -> loadExtras.forTitle(tab.titleKind(), hero.id, hero.year) },
                    heroItems = ready?.hero.orEmpty().toHeroItems(),
                    loading = ready == null,
                    takeFocusOnEntry = holdsFocus,
                    initialFocusedKey = initialFocusedKey,
                )
            }
        }
    }
}

/**
 * The hub's rows: the server's card rows in its order, then one placeholder for each still loading so a row that lands does not push in
 * above the user. Nothing while the hub itself loads, which the hub draws as its own skeleton.
 */
@Composable
private fun tvHubRows(
    tab: HubTab,
    ready: DiscoverHubUiState.Ready?,
): List<TvHubRow<HubCard>> {
    if (ready == null) return emptyList()
    val cards =
        ready.rows.filterIsInstance<HubRowUi.Cards>().map { row ->
            TvHubRow(key = SLIDER_KEY + row.row.sliderId, title = row.row.title(tab), items = row.cards)
        }
    val pending = List(ready.pending) { TvHubRow<HubCard>(key = PENDING_KEY + it, title = "", items = emptyList(), isLoading = true) }
    return cards + pending
}

/** A card as the hub draws it. Its key names the kind, since a movie and a series can share a TMDB id. */
private fun HubCard.toHubItem(): TvHubItem =
    TvHubItem(
        key = "${kind.name}-$tmdbId",
        title = name,
        posterUrl = artworkUrl,
        rating = rating,
        backdropUrl = backdropUrl,
        genres = genres,
        year = year,
        overview = overview,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
    )
