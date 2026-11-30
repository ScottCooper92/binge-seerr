package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.FilterOption
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridControls
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi

internal const val HERO_ID = 900
internal const val POPULAR_FIRST = 1
internal const val UPCOMING_FIRST = 101
private const val CARDS = 4

internal fun movieCard(id: Int) =
    HubCard(
        TitleKind.Movie,
        id,
        "Movie $id",
        "2024",
        null,
        TitleAvailability.None,
        "https://server.example/movie/$id",
        7.4f,
        overview = "A washed-up bounty hunter takes one last job, and the job takes the rest of what he had left to lose.",
        backdropUrl = "https://preview.invalid/backdrop-$id.jpg",
        genres = listOf("Adventure", "Action"),
    )

/** A card whose list gave nothing but its name: no year, score, synopsis, backdrop or genres. */
internal fun bareCard(id: Int) =
    HubCard(TitleKind.Movie, id, "Movie $id", null, null, TitleAvailability.None, "https://server.example/movie/$id")

internal fun hero() =
    HubHero(
        TitleKind.Movie,
        HERO_ID,
        "Hero Movie",
        "https://preview.invalid/backdrop.jpg",
        "2024",
        TitleAvailability.None,
        "https://server.example/movie/$HERO_ID",
        genres = listOf("Drama"),
        rank = 1,
        rating = 8.1f,
    )

/** A hero the trending list gave only a name and a backdrop for. */
internal fun bareHero() =
    HubHero(
        TitleKind.Movie,
        HERO_ID,
        "Hero Movie",
        "https://preview.invalid/backdrop.jpg",
        null,
        TitleAvailability.None,
        "https://server.example/movie/$HERO_ID",
    )

/** The server's rows in its order: popular, a genre tile row , then upcoming. [bare] gives every title only its name. */
internal fun readyState(
    hero: List<HubHero> = listOf(hero()),
    pending: Int = 0,
    bare: Boolean = false,
): DiscoverHubUiState.Ready {
    val card: (Int) -> HubCard = if (bare) ::bareCard else ::movieCard
    return DiscoverHubUiState.Ready(
        rows =
            listOf(
                HubRowUi.Cards(HubRow.Popular(1, null, HubTab.Movies), List(CARDS) { card(POPULAR_FIRST + it) }),
                HubRowUi.Tiles(HubRow.Genres(2, null, HubTab.Movies), listOf(HubTile(1, "Drama", null))),
                HubRowUi.Cards(HubRow.Upcoming(3, "Coming soon", HubTab.Movies), List(CARDS) { card(UPCOMING_FIRST + it) }),
            ),
        pending = pending,
        refreshing = false,
        hero = hero,
    )
}

/** The genres and languages the grid's pane offers in a frame and a test. */
internal fun gridVocabulary() =
    FilterVocabulary(
        genres = listOf(FilterOption("28", "Action"), FilterOption("35", "Comedy"), FilterOption("18", "Drama")),
        languages = listOf(FilterOption("en", "English"), FilterOption("es", "Spanish")),
    )

internal fun gridControls(
    filters: DiscoverFilters = DiscoverFilters(genres = setOf(18)),
    added: DiscoverFilters = DiscoverFilters(),
) = GridControls(sort = DiscoverSort.PopularityDesc, chip = null, filters = filters, vocabulary = gridVocabulary(), added = added)

internal fun gridReady(
    cards: Int = GRID_CARDS,
    hasMore: Boolean = false,
    appendFailed: Boolean = false,
    controls: GridControls = gridControls(),
) = DiscoverGridUiState.Ready(controls, List(cards) { movieCard(GRID_FIRST + it) }, hasMore, appending = false, appendFailed = appendFailed)

internal const val GRID_FIRST = 200
private const val GRID_CARDS = 15
