package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi

internal const val HERO_ID = 900
internal const val POPULAR_FIRST = 1
internal const val UPCOMING_FIRST = 101
private const val CARDS = 4

internal fun movieCard(id: Int) =
    HubCard(TitleKind.Movie, id, "Movie $id", "2024", null, TitleAvailability.None, "https://server.example/movie/$id", 7.4f)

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

/** The server's rows in its order: popular, a genre tile row the television leaves out, then upcoming. */
internal fun readyState(
    hero: List<HubHero> = listOf(hero()),
    pending: Int = 0,
) = DiscoverHubUiState.Ready(
    rows =
        listOf(
            HubRowUi.Cards(HubRow.Popular(1, null, HubTab.Movies), List(CARDS) { movieCard(POPULAR_FIRST + it) }),
            HubRowUi.Tiles(HubRow.Genres(2, null, HubTab.Movies), listOf(HubTile(1, "Drama", null))),
            HubRowUi.Cards(HubRow.Upcoming(3, "Coming soon", HubTab.Movies), List(CARDS) { movieCard(UPCOMING_FIRST + it) }),
        ),
    pending = pending,
    refreshing = false,
    hero = hero,
)
