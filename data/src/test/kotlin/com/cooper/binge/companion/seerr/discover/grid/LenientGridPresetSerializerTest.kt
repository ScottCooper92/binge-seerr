package com.cooper.binge.companion.seerr.discover.grid

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Test

/** A back stack saved before Trending and the watchlist left [GridPreset] still restores after an update (#3221). */
class LenientGridPresetSerializerTest {
    @Serializable
    private data class Holder(
        @Serializable(with = LenientGridPresetSerializer::class) val preset: GridPreset,
        val title: String? = null,
    )

    private val prefix = "com.cooper.binge.companion.seerr.discover.grid.GridPreset"

    private fun read(text: String) = Json.decodeFromString(serializer<Holder>(), text)

    @Test
    fun `a preset the version before had and this one lacks reads as Popular`() {
        listOf("Trending", "Watchlist", "OwnWatchlist").forEach { old ->
            assertEquals(Holder(GridPreset.Popular, "See all"), read("""{"preset":{"type":"$prefix.$old"},"title":"See all"}"""))
        }
    }

    @Test
    fun `a preset that exists is read as it was saved`() {
        val holder = Holder(GridPreset.Genre(18), "Drama")
        assertEquals(holder, read(Json.encodeToString(serializer<Holder>(), holder)))
        assertEquals(
            Holder(GridPreset.Provider(8, "GB")),
            read(Json.encodeToString(serializer<Holder>(), Holder(GridPreset.Provider(8, "GB")))),
        )
    }
}
