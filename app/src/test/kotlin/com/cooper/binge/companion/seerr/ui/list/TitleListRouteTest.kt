package com.cooper.binge.companion.seerr.ui.list

import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.TitleListRoute
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a saved back stack holds across an update that moved Trending and the watchlist off the Discover grid (#3221). */
@RunWith(RobolectricTestRunner::class)
class TitleListRouteTest {
    /** The shape the version before saved: its sealed preset with the three subtypes this one lacks, under the names it gave them. */
    @Serializable
    private sealed interface SavedPreset {
        @Serializable
        @SerialName("com.cooper.binge.companion.seerr.discover.grid.GridPreset.Trending")
        data object Trending : SavedPreset
    }

    @Serializable
    private data class SavedGrid(
        val kind: TitleKind,
        val preset: SavedPreset,
        val title: String? = null,
    )

    private val prefix = "com.cooper.binge.companion.seerr.discover.grid.GridPreset"

    @Test
    fun `a grid route saved on Trending, the watchlist or the account's own restores as the Discover grid`() {
        listOf("Trending", "Watchlist", "OwnWatchlist").forEach { old ->
            val saved = """{"kind":"Series","preset":{"type":"$prefix.$old"},"title":"Trending"}"""

            val route = Json.decodeFromString(serializer<DiscoverGridRoute>(), saved)

            assertEquals(DiscoverGridRoute(TitleKind.Series, GridPreset.Popular, "Trending"), route)
        }
    }

    /** The back stack is saved as saved state, not as JSON, and a version before has the old name in it. */
    @Test
    fun `a grid route saved as saved state on Trending restores as the Discover grid`() {
        val saved = encodeToSavedState(serializer<SavedGrid>(), SavedGrid(TitleKind.Series, SavedPreset.Trending, "Trending"))

        val route = decodeFromSavedState(serializer<DiscoverGridRoute>(), saved)

        assertEquals(DiscoverGridRoute(TitleKind.Series, GridPreset.Popular, "Trending"), route)
    }

    @Test
    fun `a grid route on a preset that remains is unchanged`() {
        val route = DiscoverGridRoute(TitleKind.Movie, GridPreset.Genre(18), "Drama")

        assertEquals(
            route,
            Json.decodeFromString(serializer<DiscoverGridRoute>(), Json.encodeToString(serializer<DiscoverGridRoute>(), route)),
        )
    }

    @Test
    fun `a list route is saved and restored whole`() {
        val routes = listOf(TitleListRoute(TitleListKind.Trending, TitleKind.Series, "Trending"), TitleListRoute(TitleListKind.Watchlist))
        routes.forEach { route ->
            assertEquals(
                route,
                Json.decodeFromString(serializer<TitleListRoute>(), Json.encodeToString(serializer<TitleListRoute>(), route)),
            )
        }
    }
}
