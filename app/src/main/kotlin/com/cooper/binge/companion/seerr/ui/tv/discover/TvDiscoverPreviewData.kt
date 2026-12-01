package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.FilterCapabilities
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

/** How many titles each card row of the preview hub holds. */
internal const val CARDS_IN_A_ROW = 4

private fun HubTab.kind() = if (this == HubTab.Movies) TitleKind.Movie else TitleKind.Series

private fun HubTab.noun() = if (this == HubTab.Movies) "Movie" else "Show"

private fun HubTab.path() = if (this == HubTab.Movies) "movie" else "tv"

internal fun card(
    tab: HubTab,
    id: Int,
) = HubCard(
    tab.kind(),
    id,
    "${tab.noun()} $id",
    "2024",
    null,
    TitleAvailability.None,
    "https://server.example/${tab.path()}/$id",
    7.4f,
    overview = "A washed-up bounty hunter takes one last job, and the job takes the rest of what he had left to lose.",
    backdropUrl = "https://preview.invalid/backdrop-$id.jpg",
    genres = listOf("Adventure", "Action"),
)

/** A card whose list gave nothing but its name: no year, score, synopsis, backdrop or genres. */
internal fun bareCard(
    tab: HubTab,
    id: Int,
) = HubCard(tab.kind(), id, "${tab.noun()} $id", null, null, TitleAvailability.None, "https://server.example/${tab.path()}/$id")

internal fun hero(tab: HubTab = HubTab.Movies) =
    HubHero(
        tab.kind(),
        HERO_ID,
        "Hero ${tab.noun()}",
        "https://preview.invalid/backdrop.jpg",
        "2024",
        TitleAvailability.None,
        "https://server.example/${tab.path()}/$HERO_ID",
        genres = listOf("Drama"),
        rank = 1,
        rating = 8.1f,
    )

/** A hero the trending list gave only a name and a backdrop for. */
internal fun bareHero(tab: HubTab = HubTab.Movies) =
    HubHero(
        tab.kind(),
        HERO_ID,
        "Hero ${tab.noun()}",
        "https://preview.invalid/backdrop.jpg",
        null,
        TitleAvailability.None,
        "https://server.example/${tab.path()}/$HERO_ID",
    )

/** The server's rows in its order: popular, a genre tile row, then upcoming. [bare] gives every title only its name. */
internal fun readyState(
    hero: List<HubHero> = listOf(hero()),
    pending: Int = 0,
    bare: Boolean = false,
    tab: HubTab = HubTab.Movies,
    manyTiles: Boolean = false,
): DiscoverHubUiState.Ready {
    val titleCard: (Int) -> HubCard = { if (bare) bareCard(tab, it) else card(tab, it) }
    return DiscoverHubUiState.Ready(
        rows =
            listOf(
                HubRowUi.Cards(HubRow.Popular(1, null, tab), List(CARDS_IN_A_ROW) { titleCard(POPULAR_FIRST + it) }),
                HubRowUi.Tiles(HubRow.Genres(2, null, tab), genreTiles(manyTiles)),
                HubRowUi.Cards(HubRow.Upcoming(3, "Coming soon", tab), List(CARDS_IN_A_ROW) { titleCard(UPCOMING_FIRST + it) }),
            ) + if (manyTiles) listOf(HubRowUi.Tiles(HubRow.Studios(4, null), studioTiles())) else emptyList(),
        pending = pending,
        refreshing = false,
        hero = hero,
    )
}

/** The genre tiles of the preview hub: one, or with [many] enough to run off the row, as a server's genre list does. */
private fun genreTiles(many: Boolean) =
    if (many) {
        listOf("Drama", "Comedy", "Thriller", "Animation", "Documentary", "Horror").mapIndexed {
            index,
            name,
            ->
            HubTile(index + 1, name, null)
        }
    } else {
        listOf(HubTile(1, "Drama", null))
    }

/** Studio tiles, each with a logo the preview cannot load, so the plate shows as it does while a logo is on its way. */
private fun studioTiles() =
    listOf("Studio One", "Studio Two", "Studio Three", "Studio Four").mapIndexed {
        index,
        name,
        ->
        HubTile(index + 1, name, "https://preview.invalid/logo-$index.png")
    }

/** The genres and languages the grid's pane offers in a frame and a test. */
internal fun gridVocabulary() =
    FilterVocabulary(
        genres = listOf(FilterOption("28", "Action"), FilterOption("35", "Comedy"), FilterOption("18", "Drama")),
        languages = listOf(FilterOption("en", "English"), FilterOption("es", "Spanish")),
    )

/** What a server that takes every filter lists: the genres and languages, the services and content ratings of one region. */
internal fun fullGridVocabulary() =
    gridVocabulary().copy(
        capabilities = FilterCapabilities(watch = true, certification = true, keywords = true, excludeKeywords = true, status = true),
        defaultRegion = "GB",
        providers =
            mapOf("GB" to listOf(FilterOption("8", "Netflix"), FilterOption("9", "Prime Video"), FilterOption("337", "Disney Plus"))),
        certifications = mapOf("GB" to listOf("U", "PG", "12A", "15", "18")),
        keywordNames = mapOf(7 to "Heist", 9 to "Dystopia"),
    )

internal fun gridControls(
    filters: DiscoverFilters = DiscoverFilters(genres = setOf(18)),
    added: DiscoverFilters = DiscoverFilters(),
    vocabulary: FilterVocabulary = gridVocabulary(),
) = GridControls(sort = DiscoverSort.PopularityDesc, chip = null, filters = filters, vocabulary = vocabulary, added = added)

internal fun gridReady(
    cards: Int = GRID_CARDS,
    hasMore: Boolean = false,
    appendFailed: Boolean = false,
    controls: GridControls = gridControls(),
) = DiscoverGridUiState.Ready(
    controls,
    List(cards) {
        card(HubTab.Movies, GRID_FIRST + it)
    },
    hasMore,
    appending = false,
    appendFailed = appendFailed,
)

internal const val GRID_FIRST = 200
private const val GRID_CARDS = 15
