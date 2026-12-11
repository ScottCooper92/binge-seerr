package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.template.TvExpandingRowsHub
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.discover.sliders.seeAll
import com.cooper.binge.companion.seerr.discover.sliders.titleKind
import com.cooper.binge.companion.seerr.discover.sliders.toCard
import com.cooper.binge.companion.seerr.ui.discover.title.cardStatus
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasState
import com.cooper.binge.companion.seerr.ui.hubs.title
import com.cooper.binge.companion.seerr.ui.hubs.titleExtrasKey
import com.cooper.binge.companion.seerr.ui.hubs.toHeroItems
import com.cooper.binge.companion.seerr.ui.tv.LocalTvHeroPaused
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** Row keys: a loaded row is its slider's id, which the server keeps; a placeholder for one still loading is its place in the queue. */
private const val PENDING_KEY = "pending-"
private const val SLIDER_KEY = "slider-"
private const val HERO_KEY = "hero_"

/**
 * One discovery hub on television, Movies or TV: a hero, then the server's rows of posters in the server's order, each loading
 * on its own. It is the design system's expanding-rows hub over the phone hub's state, and the hero is the shell's arrival target.
 *
 * A tile row (genres, studios, networks) is the design system's tile row, each tile a name over a backdrop or a logo on a plate, and a tile opens its
 * filtered grid through [onOpenTile]. A poster row whose list has a grid ends in the design system's See all card, which opens that grid through
 * [onSeeAll]. A row with no grid pages in place instead, asking [onLoadMore] as the row is read toward its end, and [onRetryMore] when a page failed and the row's Try again card is chosen. [extras] holds the synopsis, length and age rating the cache has read
 * for the titles asked for through [onNeedExtras], once per title. [onOpenTitle] opens a card's title page. [initialExtras] seeds the hub's extras by item key, for a frame, which runs no effect that loads them.
 */
@Composable
internal fun TvDiscoverHub(
    tab: HubTab,
    state: DiscoverHubUiState,
    onRetry: () -> Unit,
    onOpenTitle: (HubCard) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTile: (HubRow, HubTile) -> Unit = { _, _ -> },
    onSeeAll: (HubRow, String) -> Unit = { _, _ -> },
    onLoadMore: (HubRow) -> Unit = {},
    onRetryMore: (HubRow) -> Unit = {},
    extras: TitleExtrasState = TitleExtrasState(),
    onNeedExtras: (TitleKind, Int) -> Unit = { _, _ -> },
    initialFocusedKey: String? = null,
    initialExtras: Map<String, TvTitleExtras> = emptyMap(),
) {
    // Whether focus is anywhere in the page, read while it is still on the node a state change swaps, so the plate the state resolves
    // to takes focus only from a user who was already there.
    var holdsFocus by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize().onFocusChanged { holdsFocus = it.hasFocus }) {
        when (state) {
            is DiscoverHubUiState.Error ->
                TvSeerrErrorPage(
                    error = state.error,
                    onRetry = onRetry,
                    hosting = TvPageHosting.Destination,
                    replacedFocus = holdsFocus,
                )
            DiscoverHubUiState.Empty ->
                TvMessagePage(
                    body = stringResource(DiscoverR.string.hubs_empty_message),
                    icon = if (tab == HubTab.Movies) Icons.Filled.Movie else Icons.Filled.Tv,
                )
            else -> {
                val ready = state as? DiscoverHubUiState.Ready
                val rows = tvHubRows(tab, ready, onSeeAll)
                val pagedRows =
                    ready
                        ?.rows
                        .orEmpty()
                        .filterIsInstance<HubRowUi.Cards>()
                        .associateBy { SLIDER_KEY + it.row.sliderId }
                val heroes = ready?.hero.orEmpty()
                // The rating the title's own details carry, keyed as a card is: the title page shows that value, so the hero and a card show it
                // too once they have it, and the list's own until then.
                val ratings = remember(extras) { extras.answers.detailRatings() }
                val heroKind = tab.titleKind()
                val heroItems =
                    heroes.toHeroItems().map {
                        it.copy(rating = ratings[hubKey(heroKind, it.id)] ?: it.rating)
                    }
                val listYears = remember(ready) { listYears(ready) }
                val titleOf = { key: String -> heroTitleOf(key, heroKind) ?: parseTitleKey(key) }
                val resources = LocalResources.current
                TvExpandingRowsHub(
                    rows = rows,
                    item = { it.toHubItem(resources, ratings) },
                    onItemClick = { id -> ready?.hero?.firstOrNull { it.tmdbId == id }?.let { onOpenTitle(it.toCard()) } },
                    onRowItemClick = { _, title ->
                        when (title) {
                            is TvHubTitle.Card -> onOpenTitle(title.card)
                            is TvHubTitle.Tile -> onOpenTile(title.row, title.tile)
                        }
                    },
                    rowPages = { key -> pagedRows[key]?.toRowPages(onLoadMore, onRetryMore) },
                    extras = { key ->
                        initialExtras[key]
                            ?: titleOf(key)?.let { (kind, id) -> extras.answers.tvExtrasFor(titleExtrasKey(kind, id), listYears[key]) }
                    },
                    onNeedExtras = { key -> titleOf(key)?.let { (kind, id) -> onNeedExtras(kind, id) } },
                    heroKey = { "$HERO_KEY${it.id}" },
                    heroItems = heroItems,
                    loading = ready == null || ready.awaitsHero,
                    takeFocusOnEntry = holdsFocus,
                    heroPaused = LocalTvHeroPaused.current,
                    initialFocusedKey = initialFocusedKey,
                )
            }
        }
    }
}

/** The hero slide a [key] names, as the title it is the hero of; null for any other key. */
private fun heroTitleOf(
    key: String,
    heroKind: TitleKind,
): Pair<TitleKind, Int>? =
    key
        .takeIf { it.startsWith(HERO_KEY) }
        ?.removePrefix(HERO_KEY)
        ?.toIntOrNull()
        ?.let { heroKind to it }

/** The year the list gave each title, by the key its card or hero slide has, for a title whose read did not answer with one. */
private fun listYears(ready: DiscoverHubUiState.Ready?): Map<String, String?> {
    val cards =
        ready?.rows.orEmpty().filterIsInstance<HubRowUi.Cards>().flatMap { it.cards }.associate {
            hubKey(it.kind, it.tmdbId) to
                it.year
        }
    val heroes = ready?.hero.orEmpty().associate { "$HERO_KEY${it.tmdbId}" to it.year }
    return cards + heroes
}

/**
 * Whether the hub is still waiting for its hero: the rows are in and the hero's list has not answered. The hub stays on its skeleton
 * until it does, then shows the hero and the rows together, so the hero does not drop in above rows already on the screen. A server with no trending list
 * clears [DiscoverHubUiState.Ready.heroPlace], and the hub shows its rows alone.
 */
internal val DiscoverHubUiState.Ready.awaitsHero: Boolean get() = heroPlace && hero.isEmpty()

/**
 * The hub's rows: the server's card rows in its order, then one placeholder for each still loading so a row that lands does not push in
 * above the user. Nothing while the hub itself loads, which the hub draws as its own skeleton.
 */
@Composable
internal fun tvHubRows(
    tab: HubTab,
    ready: DiscoverHubUiState.Ready?,
    onSeeAll: (HubRow, String) -> Unit,
): List<TvHubRow<TvHubTitle>> {
    if (ready == null) return emptyList()
    val loaded =
        ready.rows.map { row ->
            val items =
                when (row) {
                    is HubRowUi.Cards -> row.cards.map { TvHubTitle.Card(it) }
                    is HubRowUi.Tiles -> row.tiles.map { TvHubTitle.Tile(row.row, it) }
                }
            val title = row.row.title(tab)
            // A poster row that has a grid ends in See all; a tile row's tiles are its grids, and the server's own lists have none.
            val seeAll = (row as? HubRowUi.Cards)?.takeIf { row.row.seeAll() != null }?.let { { onSeeAll(row.row, title) } }
            TvHubRow(key = SLIDER_KEY + row.row.sliderId, title = title, items = items, onSeeAll = seeAll, tiles = row is HubRowUi.Tiles)
        }
    val pending = List(ready.pending) { TvHubRow<TvHubTitle>(key = PENDING_KEY + it, title = "", items = emptyList(), isLoading = true) }
    return loaded + pending
}

/** What a hub row holds: a poster, or a category tile whose OK opens its grid. */
internal sealed interface TvHubTitle {
    data class Card(
        val card: HubCard,
    ) : TvHubTitle

    data class Tile(
        val row: HubRow,
        val tile: HubTile,
    ) : TvHubTitle
}

/**
 * A tile as the hub draws it: a genre's name over its backdrop, or a studio's or network's logo whole on its plate. The key names the row,
 * as ids repeat across kinds.
 */
internal fun TvHubTitle.Tile.tileItem(): TvHubItem {
    val isGenre = row is HubRow.Genres
    return TvHubItem(
        key = "tile-${row.sliderId}-${tile.id}",
        title = tile.name,
        posterUrl = null,
        rating = null,
        backdropUrl = tile.imageUrl.takeIf { isGenre },
        tileLogoUrl = tile.imageUrl.takeUnless { isGenre },
    )
}

private fun TvHubTitle.toHubItem(
    resources: Resources,
    ratings: Map<String, Float>,
): TvHubItem =
    when (this) {
        is TvHubTitle.Card -> card.cardItem(resources, ratings[hubKey(card.kind, card.tmdbId)] ?: card.rating)
        is TvHubTitle.Tile -> tileItem()
    }

/** A card as the hub draws it, with where a request for it stands. Its key names the kind, since a movie and a series can share a TMDB id. */
internal fun HubCard.cardItem(
    resources: Resources,
    rating: Float? = this.rating,
): TvHubItem =
    TvHubItem(
        key = hubKey(kind, tmdbId),
        title = name,
        posterUrl = artworkUrl,
        rating = rating,
        backdropUrl = backdropUrl,
        genres = genres,
        year = year,
        overview = overview,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
        status = availability.cardStatus(resources),
    )

/** A title's key in the hub: its kind and TMDB id, since a movie and a series can share an id. */
private fun hubKey(
    kind: TitleKind,
    tmdbId: Int,
) = titleExtrasKey(kind, tmdbId)
