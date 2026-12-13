package com.cooper.binge.companion.seerr.ui.discover.collection

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** What the collection page says under its title and on each film, from what the collection answer already holds, with the clock injected. */
class CollectionMetaTest {
    private val today = LocalDate.of(2026, 6, 15)

    private fun film(
        id: Int,
        year: String? = null,
        rating: Double? = null,
        genres: List<Int> = emptyList(),
        releaseDate: String? = year?.let { "$it-01-01" },
    ) = TitleResult(TitleKind.Movie, id, "Film $id", year, null, null, null, rating, TitleAvailability.None, null, genres, releaseDate)

    @Test
    fun `the years are one year when they share it, a range across several, nothing when none is known`() {
        assertEquals("2021", listOf(film(1, "2021"), film(2, "2021")).yearsCovered())
        assertEquals("2021–2026", listOf(film(1, "2026"), film(2, "2021"), film(3, "2023")).yearsCovered())
        assertNull(listOf(film(1), film(2)).yearsCovered())
        assertEquals("2024", listOf(film(1), film(2, "2024")).yearsCovered())
    }

    @Test
    fun `the genres are none, one, the two most shared of many, and a name the source cannot give is left out`() {
        val names = mapOf(1 to "Action", 2 to "Drama", 3 to "Comedy")
        assertNull(listOf(film(1), film(2)).sharedGenres(names))
        assertEquals("Action", listOf(film(1, genres = listOf(1)), film(2)).sharedGenres(names))
        val many = listOf(film(1, genres = listOf(1, 2, 3)), film(2, genres = listOf(2, 3)), film(3, genres = listOf(3)))
        assertEquals("Comedy, Drama", many.sharedGenres(names))
        assertEquals("Action", listOf(film(1, genres = listOf(9, 1))).sharedGenres(names))
        assertNull(listOf(film(1, genres = listOf(9))).sharedGenres(names))
        assertNull(many.sharedGenres(emptyMap()))
    }

    @Test
    fun `a genre tie keeps the order the films gave them in`() {
        val names = mapOf(1 to "Action", 2 to "Drama", 3 to "Comedy")
        assertEquals("Drama, Action", listOf(film(1, genres = listOf(2, 1, 3))).sharedGenres(names))
    }

    @Test
    fun `the average leaves out films not out yet and films with no rating, to one decimal`() {
        val parts = listOf(film(1, "2021", 8.0), film(2, "2022", 7.0), film(3, "2027", 1.0), film(4, "2023"))
        assertEquals("★ 7.5", parts.averageRating(today, Locale.US))
        assertEquals("★ 7,5", parts.averageRating(today, Locale.GERMANY))
    }

    @Test
    fun `the average is left out when fewer than two released films have a rating`() {
        assertNull(listOf(film(1, "2021", 8.0), film(2, "2022")).averageRating(today, Locale.US))
        assertNull(listOf(film(1, "2021", 8.0), film(2, "2027", 7.0)).averageRating(today, Locale.US))
        assertNull(emptyList<TitleResult>().averageRating(today, Locale.US))
    }

    @Test
    fun `a film released today is out, one released tomorrow is not, and one with no date is taken as out`() {
        assertEquals(true, film(1, releaseDate = "2026-06-15").isReleased(today))
        assertEquals(false, film(2, releaseDate = "2026-06-16").isReleased(today))
        assertEquals(true, film(3).isReleased(today))
        assertEquals(true, film(4, releaseDate = "not a date").isReleased(today))
    }

    @Test
    fun `a film not out yet shows its full date in the user's locale, and one that is out shows none`() {
        assertEquals("Jun 16, 2026", film(1, releaseDate = "2026-06-16").upcomingDate(today, Locale.US))
        assertEquals("16.06.2026", film(1, releaseDate = "2026-06-16").upcomingDate(today, Locale.GERMANY))
        assertNull(film(2, releaseDate = "2026-06-15").upcomingDate(today, Locale.US))
        assertNull(film(3).upcomingDate(today, Locale.US))
    }

    @Test
    fun `a row for an upcoming film carries the date in place of the year and no rating, and a released one keeps both`() {
        val upcoming = film(1, rating = 7.0, releaseDate = "2026-12-25").copy(year = "2026").toResult(today, Locale.US)
        assertEquals("Dec 25, 2026", upcoming.meta)
        assertNull(upcoming.rating)

        val out = film(2, "2021", 7.0).toResult(today, Locale.US)
        assertEquals("2021", out.meta)
        assertEquals(7.0f, out.rating)

        assertEquals("2021", film(3, "2021").copy(releaseDate = null).toResult(today, Locale.US).meta)
    }

    @Test
    fun `the line joins the films, years, genres, average and what is left to request with dots, leaving out what is absent`() {
        assertEquals(
            "3 films · 2021–2026 · Science Fiction, Adventure · ★ 7.9 · 3 to request",
            CollectionMetaParts("3 films", "2021–2026", "Science Fiction, Adventure", "★ 7.9", "3 to request").line(),
        )
        assertEquals("3 films", CollectionMetaParts("3 films", null, null, null, null).line())
        assertEquals("1 film · 2021", CollectionMetaParts("1 film", "2021", null, null, null).line())
    }
}
