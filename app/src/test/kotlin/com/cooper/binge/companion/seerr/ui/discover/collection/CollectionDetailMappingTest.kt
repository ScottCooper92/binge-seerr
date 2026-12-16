package com.cooper.binge.companion.seerr.ui.discover.collection

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.binge.designsystem.ErrorKind
import com.binge.designsystem.template.CollectionDetailState
import com.binge.designsystem.template.ScreenAction
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.SeerrError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class CollectionDetailMappingTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    private fun content(
        state: CollectionPageUiState,
        genres: Map<Int, String> = emptyMap(),
    ) = (
        state.toDetailState(
            resources,
            genreNames = genres,
            locale = Locale.US,
            today = LocalDate.of(2026, 6, 15),
        ) as CollectionDetailState.Content
    ).collection

    @Test
    fun `loading and failure map to the template's states with the failure's kind and a retry`() {
        assertTrue(CollectionPageUiState.Loading.toDetailState(resources) is CollectionDetailState.Loading)

        val failed = CollectionPageUiState.Error(SeerrError.Unreachable).toDetailState(resources) as CollectionDetailState.Failed
        assertEquals(ErrorKind.Network, failed.kind)
        assertTrue(failed.retryable)
    }

    @Test
    fun `a blocked local network offers Allow in place of Try again`() {
        var allowed = false
        val allow = ScreenAction("Allow", onClick = { allowed = true })
        val failed =
            CollectionPageUiState.Error(SeerrError.LocalNetworkDenied).toDetailState(resources, allow) as CollectionDetailState.Failed

        assertFalse(failed.retryable)
        failed.secondary!!.onClick()
        assertTrue(allowed)

        val other = CollectionPageUiState.Error(SeerrError.Unreachable).toDetailState(resources, allow) as CollectionDetailState.Failed
        assertTrue(other.retryable)
        assertNull(other.secondary)
    }

    @Test
    fun `a collection keeps its films in order and says what it has in its facts, not in a line under the title`() {
        val detail = content(CollectionPageUiState.Ready(collectionFixture(), mayRequest = true))

        assertEquals("The Collection", detail.title)
        assertEquals("", detail.metaText)
        assertEquals(
            listOf("7.5" to "Average", "2001\u20132002" to "Released", "2" to "Films"),
            detail.stats.map { it.value to it.label },
        )
        assertEquals(listOf("1", "2"), detail.parts.map { it.key })
    }

    @Test
    fun `a fact the films cannot give is left out`() {
        val films = listOf(partFixture(1).copy(year = null, rating = null), partFixture(2).copy(year = null, rating = null))

        assertEquals(
            listOf("2" to "Films"),
            content(CollectionPageUiState.Ready(collectionFixture(films))).stats.map { it.value to it.label },
        )
    }

    @Test
    fun `the loading page says what the loaded page will have`() {
        val loading = CollectionPageUiState.Loading.toDetailState(resources) as CollectionDetailState.Loading

        assertTrue(loading.hasPoster)
        assertTrue(loading.hasPartsHeading)
        assertTrue(loading.genres)
        assertEquals(3, loading.stats)
    }

    @Test
    fun `a film carries its rating its year and the start of its synopsis`() {
        val film = TitleResult(TitleKind.Movie, 603, "The Matrix", "1999", "/p.jpg", null, "A hacker.", 8.2, TitleAvailability.None, null)
        val result = film.toResult()

        assertEquals("603", result.key)
        assertEquals(8.2f, result.rating)
        assertEquals("1999", result.meta)
        assertEquals("A hacker.", result.blurb)
        assertNull(film.copy(rating = 0.0, overview = " ").toResult().rating)
        assertNull(film.copy(overview = " ").toResult().blurb)
    }

    @Test
    fun `the genres the films share are listed under the title when the names are known, and left off when they are not`() {
        val films = listOf(partFixture(1).copy(genreIds = listOf(878, 12)), partFixture(2).copy(genreIds = listOf(878)))
        val state = CollectionPageUiState.Ready(collectionFixture(films))

        assertEquals(listOf("Science Fiction", "Adventure"), content(state, mapOf(878 to "Science Fiction", 12 to "Adventure")).genres)
        assertEquals(emptyList<String>(), content(state).genres)
    }

    @Test
    fun `a film carries its backdrop for the card, and the collection its poster for the wide header`() {
        val film = partFixture(1).copy(backdropPath = "/b.jpg")

        assertEquals("https://image.tmdb.org/t/p/w1280/b.jpg", film.toResult().backdropUrl)
        assertNull(partFixture(2).copy(backdropPath = null).toResult().backdropUrl)
        assertEquals(
            "https://p/c.jpg",
            content(CollectionPageUiState.Ready(collectionFixture().copy(posterUrl = "https://p/c.jpg"))).posterUrl,
        )
    }
}
