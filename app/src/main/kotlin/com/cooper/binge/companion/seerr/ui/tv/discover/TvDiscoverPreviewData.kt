package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvTitleExtras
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
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridControls
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi

/** Where the preview data's artwork URLs live. A frame draws a URL here as a known picture and any other model as no image. */
internal const val PREVIEW_ARTWORK_HOST = "https://preview.invalid/"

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
    availability: TitleAvailability = TitleAvailability.None,
) = HubCard(
    tab.kind(),
    id,
    "${tab.noun()} $id",
    "2024",
    "${PREVIEW_ARTWORK_HOST}poster-$id.jpg",
    availability,
    "https://server.example/${tab.path()}/$id",
    7.4f,
    overview = "A washed-up bounty hunter takes one last job, and the job takes the rest of what he had left to lose.",
    backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop-$id.jpg",
    genres = listOf("Adventure", "Action"),
)

/** A card whose list gave nothing but its name: no year, score, synopsis, backdrop or genres. */
internal fun bareCard(
    tab: HubTab,
    id: Int,
) = HubCard(tab.kind(), id, "${tab.noun()} $id", null, null, TitleAvailability.None, "https://server.example/${tab.path()}/$id")

internal fun hero(
    tab: HubTab = HubTab.Movies,
    availability: TitleAvailability = TitleAvailability.None,
    ratings: TitleRatings? = null,
) = HubHero(
    tab.kind(),
    HERO_ID,
    "Hero ${tab.noun()}",
    "${PREVIEW_ARTWORK_HOST}backdrop.jpg",
    "2024",
    availability,
    "https://server.example/${tab.path()}/$HERO_ID",
    genres = listOf("Drama"),
    rank = 1,
    rating = 8.1f,
    ratings = ratings,
)

/**
 * What each hero's own read would have loaded, keyed as the hub keys a hero slide, so a frame draws the hero's title: the hub draws it only
 * once its extras are in, and a frame runs no effect that loads them. [bare] seeds none of the optional facts, for a title with only a name.
 */
internal fun previewHeroExtras(
    state: DiscoverHubUiState,
    tab: HubTab = HubTab.Movies,
    bare: Boolean = false,
): Map<String, TvTitleExtras> {
    val extras =
        if (bare) {
            TvTitleExtras(logoUrl = null, certification = null)
        } else {
            TvTitleExtras(
                logoUrl = null,
                certification = "PG-13",
                overview = "A washed-up bounty hunter takes one last job.",
                year = "2024",
                runtimeMinutes = if (tab == HubTab.Movies) PREVIEW_RUNTIME_MINUTES else null,
                seasons = if (tab == HubTab.Movies) null else PREVIEW_SEASONS,
            )
        }
    return (state as? DiscoverHubUiState.Ready)?.hero.orEmpty().associate { "hero_${it.tmdbId}" to extras }
}

/** What a card's own title details hold that its list lacked: a backdrop, a synopsis, genres and the title page's rating. */
internal fun previewCardDetails() =
    HubTitleExtras(
        overview = "A washed-up bounty hunter takes one last job.",
        year = "2024",
        runtimeMinutes = PREVIEW_RUNTIME_MINUTES,
        seasons = null,
        certification = "PG-13",
        voteAverage = 7.4f,
        backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop.jpg",
        genres = listOf("Drama", "Thriller"),
    )

private const val PREVIEW_RUNTIME_MINUTES = 112
private const val PREVIEW_SEASONS = 3

/** A hero the trending list gave only a name and a backdrop for. */
internal fun bareHero(tab: HubTab = HubTab.Movies) =
    HubHero(
        tab.kind(),
        HERO_ID,
        "Hero ${tab.noun()}",
        "${PREVIEW_ARTWORK_HOST}backdrop.jpg",
        null,
        TitleAvailability.None,
        "https://server.example/${tab.path()}/$HERO_ID",
    )

/** What the server holds of each title in a row of [CARDS], so a frame shows every mark and a card with none. */
private val MARKED =
    listOf(TitleAvailability.Pending, TitleAvailability.Processing, TitleAvailability.PartiallyAvailable, TitleAvailability.Available)

/**
 * The server's rows in its order: popular, a genre tile row, then upcoming. [bare] gives every title only its name, and [marked] gives the
 * popular row one title in each state a request can be in, as the server's list says. [heroPlace] is whether the hero is still on its way, which keeps
 * the hub on its skeleton. It defaults to whether [hero] has any, so an empty hero is "there is none".
 */
internal fun readyState(
    hero: List<HubHero> = listOf(hero()),
    pending: Int = 0,
    bare: Boolean = false,
    tab: HubTab = HubTab.Movies,
    manyTiles: Boolean = false,
    marked: Boolean = false,
    heroPlace: Boolean = hero.isNotEmpty(),
): DiscoverHubUiState.Ready {
    val titleCard: (Int) -> HubCard = {
        when {
            bare -> bareCard(tab, it)
            marked && it - POPULAR_FIRST in MARKED.indices -> card(tab, it, MARKED[it - POPULAR_FIRST])
            else -> card(tab, it)
        }
    }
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
        heroPlace = heroPlace,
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

/** Studio tiles with no logo, which draw their name on the plate. A logo the preview cannot load would leave the plate blank. */
private fun studioTiles() =
    listOf("Studio One", "Studio Two", "Studio Three", "Studio Four").mapIndexed {
        index,
        name,
        ->
        HubTile(index + 1, name, null)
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
