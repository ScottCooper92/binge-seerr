package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrWatchlistPageDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the watchlist's own list says of a title: its kind and name, and when the server's own list took it, which only that list's items carry. */
class OwnWatchlistTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun page(body: String) = json.decodeFromString(serializer<SeerrWatchlistPageDto>(), body)

    @Test
    fun anItemTheServerKeepsCarriesWhenItWasAdded() {
        val entry =
            page(
                """{"page":1,"totalPages":1,"totalResults":1,
                    "results":[{"tmdbId":603,"mediaType":"movie","title":"The Matrix","createdAt":"2024-05-01T10:00:00.000Z"}]}""",
            ).results.single().toEntry()

        assertEquals(TitleKind.Movie, entry.kind)
        assertEquals("The Matrix", entry.title)
        assertEquals(1_714_557_600_000L, entry.addedAtMillis)
        assertTrue(entry.removable)
    }

    /** A media server's item has no date, and Seerr cannot take it off that list. */
    @Test
    fun aMediaServerItemHasNoDateAndCannotBeRemoved() {
        val entry =
            page("""{"results":[{"tmdbId":1396,"mediaType":"tv","title":"Breaking Bad"}]}""").results.single().toEntry()

        assertEquals(TitleKind.Series, entry.kind)
        assertNull(entry.addedAtMillis)
        assertFalse(entry.removable)
    }

    @Test
    fun aDateThatCannotBeReadLeavesTheDateOut() {
        val entry =
            page("""{"results":[{"tmdbId":1,"mediaType":"movie","title":" ","createdAt":"yesterday"}]}""").results.single().toEntry()

        assertNull(entry.addedAtMillis)
        assertNull(entry.title)
    }
}
