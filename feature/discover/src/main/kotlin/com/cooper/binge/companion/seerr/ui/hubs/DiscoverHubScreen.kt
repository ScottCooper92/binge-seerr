package com.cooper.binge.companion.seerr.ui.hubs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.binge.designsystem.component.BackdropTile
import com.binge.designsystem.component.BingePullToRefresh
import com.binge.designsystem.component.CarouselSkeleton
import com.binge.designsystem.component.DarkStatusBarEffect
import com.binge.designsystem.component.DiscoverEntryRow
import com.binge.designsystem.component.HeroCarousel
import com.binge.designsystem.component.LogoTile
import com.binge.designsystem.component.MediaCard
import com.binge.designsystem.component.MediaCarousel
import com.binge.designsystem.component.ScrollToTopOnTabReselect
import com.binge.designsystem.component.StatusBarScrim
import com.binge.designsystem.layout.LayoutAnchors
import com.binge.designsystem.layout.layoutAnchor
import com.binge.designsystem.modifier.skeleton
import com.binge.designsystem.navOverlayEnd
import com.binge.designsystem.navOverlayPadding
import com.binge.designsystem.navOverlayStart
import com.binge.designsystem.resolvedContentInset
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubGrid
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubList
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.discover.sliders.seeAll
import com.cooper.binge.companion.seerr.discover.sliders.seeAllList
import com.cooper.binge.companion.seerr.discover.sliders.tileGrid
import com.cooper.binge.companion.seerr.discover.sliders.titleKind
import com.cooper.binge.companion.seerr.discover.sliders.toCard
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.ui.discover.title.cardStatus
import com.cooper.binge.companion.seerr.ui.shell.showDiscoverTab
import com.cooper.binge.companion.seerr.ui.state.EmptyScreen
import com.cooper.binge.companion.seerr.ui.state.ErrorScreen
import com.binge.designsystem.R as DesR

private const val SKELETON_ROWS = 3
private const val BLANK = " "
private const val HERO_KEY = "hero"
private const val STATUS_BAR_KEY = "status_bar"
private const val BROWSE_ALL_KEY = "browse_all"

/**
 * One discovery hub, Movies or TV: the server's rows of posters, each loading on its own. [onOpenTitle] gets the card the user
 * tapped. The hub has no title bar. The hero runs edge to edge under the status bar, whose icons go light only over a real hero.
 * Its place is always there on a loaded hub, as Binge keeps it: an empty carousel while it loads and after it fails or comes back
 * empty, so the rows never move when it answers. The hub's name is its pane title, for a screen reader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverHubScreen(
    tab: HubTab,
    state: DiscoverHubUiState,
    onRefresh: () -> Unit,
    onOpenTitle: (HubCard) -> Unit,
    onOpenGrid: (HubGrid, String) -> Unit,
    onOpenRequests: () -> Unit,
    /** A row of a list someone already made (trending, the watchlist) opens it as a plain list, not a grid. */
    onOpenList: (HubList, String) -> Unit = { _, _ -> },
) {
    val title = stringResource(if (tab == HubTab.Movies) R.string.hubs_title_movies else R.string.hubs_title_tv)
    val hasHero = (state as? DiscoverHubUiState.Ready)?.hero?.isNotEmpty() == true
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val reservesHero = (state as? DiscoverHubUiState.Loading)?.heroPlace == true || (state as? DiscoverHubUiState.Ready)?.heroPlace == true
    val inner = navOverlayPadding(if (reservesHero) PaddingValues() else PaddingValues(top = statusBar))
    // The scrolling states leave Binge's 16dp below their last row, and run under the rail, padding their own first column.
    val scrolling =
        navOverlayPadding(
            if (reservesHero) {
                PaddingValues(
                    bottom = dimensionResource(DesR.dimen.padding_m),
                )
            } else {
                PaddingValues(top = statusBar, bottom = dimensionResource(DesR.dimen.padding_m))
            },
            bleedStart = true,
        )
    // The rows' padding never changes with the hero: where there is no hero place the status bar's room is an item at the top instead, so a
    // scrolled page does not move when the place arrives or goes.
    val rowsPadding = navOverlayPadding(PaddingValues(bottom = dimensionResource(DesR.dimen.padding_m)), bleedStart = true)
    Box(modifier = Modifier.fillMaxSize().semantics { paneTitle = title }) {
        when (state) {
            is DiscoverHubUiState.Loading -> HubSkeleton(state, scrolling)
            DiscoverHubUiState.Empty -> EmptyScreen(stringResource(R.string.hubs_empty_message), Modifier.padding(inner))
            is DiscoverHubUiState.Error -> ErrorScreen(state.error, Modifier.padding(inner), onRetry = onRefresh)
            is DiscoverHubUiState.Ready ->
                BingePullToRefresh(isRefreshing = state.refreshing, onRefresh = onRefresh, indicatorTopInset = statusBar) {
                    HubRows(tab, state, rowsPadding, statusBar, onOpenTitle, onOpenGrid, onOpenRequests, onOpenList)
                }
        }
        if (hasHero) {
            DarkStatusBarEffect()
            StatusBarScrim()
        }
    }
}

@Composable
private fun HubSkeleton(
    state: DiscoverHubUiState.Loading,
    contentPadding: PaddingValues,
) {
    val discoverTab = showDiscoverTab()
    LazyColumn(contentPadding = contentPadding) {
        if (state.heroPlace) {
            item {
                HeroCarousel(
                    items = emptyList(),
                    onItemClick = {},
                    modifier = Modifier.layoutAnchor(LayoutAnchors.section(LayoutAnchors.Hub.HERO)),
                )
            }
        }
        if (state.browseAll && !discoverTab) item { BrowseAllSkeleton() }
        items(SKELETON_ROWS) { index ->
            CarouselSkeleton(modifier = Modifier.firstCarouselAnchor(index), description = stringResource(R.string.hubs_loading_row))
        }
    }
}

/**
 * The Browse all row the loaded hub puts above its rails, drawn as the row itself with blank text under the skeleton plate, so its
 * height follows the font as the real row's does and the first rail lands where its plate stood.
 */
@Composable
private fun BrowseAllSkeleton() {
    Box(
        Modifier.padding(
            start = resolvedContentInset() + navOverlayStart(),
            end = resolvedContentInset() + navOverlayEnd(),
            bottom = dimensionResource(DesR.dimen.padding_m),
        ),
    ) {
        DiscoverEntryRow(
            title = BLANK,
            subtitle = BLANK,
            onClick = {},
            modifier =
                Modifier
                    .layoutAnchor(LayoutAnchors.section(LayoutAnchors.Hub.DISCOVER_ENTRY))
                    .skeleton(visible = true, shape = MaterialTheme.shapes.large)
                    .clearAndSetSemantics { },
            startPadding = Dp.Hairline,
            endPadding = Dp.Hairline,
        )
    }
}

/** Marks the leading carousel, skeleton or loaded, so the geometry test can check the first row lands where its plate stood. */
private fun Modifier.firstCarouselAnchor(index: Int): Modifier =
    if (index == 0) layoutAnchor(LayoutAnchors.section(LayoutAnchors.Hub.FIRST_CAROUSEL)) else this

@Composable
private fun HubRows(
    tab: HubTab,
    state: DiscoverHubUiState.Ready,
    contentPadding: PaddingValues,
    statusBar: Dp,
    onOpenTitle: (HubCard) -> Unit,
    onOpenGrid: (HubGrid, String) -> Unit,
    onOpenRequests: () -> Unit,
    onOpenList: (HubList, String) -> Unit,
) {
    val discoverTab = showDiscoverTab()
    val listState = rememberLazyListState()
    ScrollToTopOnTabReselect(tab.shellTab(), listState)
    val leading =
        when {
            state.heroPlace -> HERO_KEY
            statusBar > Dp.Hairline -> STATUS_BAR_KEY
            state.browseAll && !discoverTab -> BROWSE_ALL_KEY
            else -> firstRowId(state)
        }
    HoldTopWhenSomethingArrivesAbove(leading, listState)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        if (state.heroPlace) {
            item(key = HERO_KEY) { Hero(state.hero, onOpenTitle) }
        } else if (statusBar > Dp.Hairline) {
            item(key = STATUS_BAR_KEY) { Spacer(Modifier.height(statusBar)) }
        }
        // Where Discover is a tab of its own the card is a second way to the same grid, so it is left out, as in Binge.
        if (state.browseAll && !discoverTab) item(key = BROWSE_ALL_KEY) { BrowseAllRow(tab, onOpenGrid) }
        itemsIndexed(state.rows, key = { _, row -> row.row.sliderId }) { index, row ->
            val anchor = Modifier.firstCarouselAnchor(index)
            when (row) {
                is HubRowUi.Cards -> CardRow(tab, row, onOpenTitle, onOpenGrid, onOpenList, onOpenRequests, anchor)
                is HubRowUi.Tiles -> TileRow(tab, row, onOpenGrid, anchor)
            }
        }
        // A row still loading is a skeleton below the ones that landed, so the page does not jump when it arrives.
        items(state.pending) { CarouselSkeleton(description = stringResource(R.string.hubs_loading_row)) }
    }
}

/**
 * The hero's place, the status bar's room or a row arriving above rows that are already shown leaves a page nobody has touched scrolled past
 * it, because the list keeps the row that was first. So when the first item changes, a page still at its top is held there, and a scrolled
 * one keeps its place. The request is made after composition and before the list is measured, so no frame is drawn in the wrong place.
 */
@Composable
private fun HoldTopWhenSomethingArrivesAbove(
    leading: Any?,
    listState: LazyListState,
) {
    val last = remember { arrayOf(leading) }
    SideEffect {
        if (leading != last[0] && listState.isAtTop()) listState.requestScrollToItem(0)
        last[0] = leading
    }
}

private fun firstRowId(state: DiscoverHubUiState.Ready): Int? = state.rows.firstOrNull()?.let { it.row.sliderId }

private fun LazyListState.isAtTop() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

/** The way into the unfiltered grid, under the hero as Binge puts it: the popular list, with the grid's filters. */
@Composable
private fun BrowseAllRow(
    tab: HubTab,
    onOpenGrid: (HubGrid, String) -> Unit,
) {
    val movies = tab == HubTab.Movies
    val grid = HubGrid(tab.titleKind(), GridPreset.Popular)
    val gridTitle = stringResource(if (movies) R.string.hubs_row_popular_movies else R.string.hubs_row_popular_tv)
    DiscoverEntryRow(
        title = stringResource(if (movies) R.string.hubs_browse_all_movies else R.string.hubs_browse_all_tv),
        subtitle = stringResource(if (movies) R.string.hubs_browse_subtitle_movies else R.string.hubs_browse_subtitle_tv),
        onClick = { onOpenGrid(grid, gridTitle) },
        modifier =
            Modifier
                .padding(bottom = dimensionResource(DesR.dimen.padding_m))
                .layoutAnchor(LayoutAnchors.section(LayoutAnchors.Hub.DISCOVER_ENTRY)),
    )
}

@Composable
private fun CardRow(
    tab: HubTab,
    row: HubRowUi.Cards,
    onOpenTitle: (HubCard) -> Unit,
    onOpenGrid: (HubGrid, String) -> Unit,
    onOpenList: (HubList, String) -> Unit,
    onOpenRequests: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = row.row.title(tab)
    val grid = row.row.seeAll()
    val list = row.row.seeAllList()
    MediaCarousel(
        title = title,
        modifier = modifier,
        onMoreClick =
            when {
                grid != null -> ({ onOpenGrid(grid, title) })
                list != null -> ({ onOpenList(list, title) })
                row.row is HubRow.RecentRequests -> onOpenRequests
                else -> null
            },
        items = row.cards,
        itemKey = { it.kind.name + it.tmdbId },
    ) { _, card ->
        MediaCard(
            posterUrl = card.artworkUrl,
            title = card.name,
            rating = card.rating,
            onClick = { onOpenTitle(card) },
            modifier = Modifier.width(dimensionResource(DesR.dimen.card_width)),
            status = card.availability.cardStatus(LocalResources.current),
        )
    }
}

/** Genres show their backdrop under the name; studios and networks show their logo, as the web client does. */
@Composable
private fun TileRow(
    tab: HubTab,
    row: HubRowUi.Tiles,
    onOpenGrid: (HubGrid, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun open(tile: HubTile) = row.row.tileGrid(tile)?.let { onOpenGrid(it, tile.name) }
    MediaCarousel(
        title = row.row.title(tab),
        modifier = modifier,
        items = row.tiles,
        itemKey = { it.id },
    ) { _, tile ->
        if (row.row is HubRow.Genres) {
            BackdropTile(title = tile.name, imageUrl = tile.imageUrl, onClick = { open(tile) })
        } else {
            LogoTile(name = tile.name, logoUrl = tile.imageUrl, onClick = { open(tile) })
        }
    }
}

@Composable
private fun Hero(
    hero: List<HubHero>,
    onOpenTitle: (HubCard) -> Unit,
) {
    val items = hero.toHeroItems()
    HeroCarousel(
        items = items,
        modifier = Modifier.layoutAnchor(LayoutAnchors.section(LayoutAnchors.Hub.HERO)),
        onItemClick = { id -> hero.firstOrNull { it.tmdbId == id }?.let { onOpenTitle(it.toCard()) } },
    )
}

/** A custom slider's own title, else the built-in row's name in the user's language. The phone and the television hubs title rows alike. */
@Composable
fun HubRow.title(tab: HubTab): String =
    this.title?.takeIf { it.isNotBlank() } ?: stringResource(
        when (this) {
            is HubRow.Trending -> R.string.hubs_row_trending
            is HubRow.RecentlyAdded -> R.string.hubs_row_recently_added
            is HubRow.RecentRequests -> R.string.hubs_row_recent_requests
            is HubRow.Watchlist -> R.string.hubs_row_watchlist
            is HubRow.Popular -> if (tab == HubTab.Movies) R.string.hubs_row_popular_movies else R.string.hubs_row_popular_tv
            is HubRow.Genres -> R.string.hubs_row_genres
            is HubRow.Studios -> R.string.hubs_row_studios
            is HubRow.Networks -> R.string.hubs_row_networks
            is HubRow.Upcoming -> if (tab == HubTab.Movies) R.string.hubs_row_upcoming_movies else R.string.hubs_row_upcoming_tv
            else -> R.string.hubs_row_custom
        },
    )
