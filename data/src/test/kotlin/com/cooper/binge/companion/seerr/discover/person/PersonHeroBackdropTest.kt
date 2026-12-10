package com.cooper.binge.companion.seerr.discover.person

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrPersonCreditDto
import com.cooper.binge.companion.seerr.seerr.SeerrPersonCreditsDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The backdrop at the top of a person's page is one of their titles' own, picked by a rule that does not depend on the order of the lists' ends. */
class PersonHeroBackdropTest {
    private fun credit(
        id: Int,
        backdrop: String?,
    ) = PersonCredit(TitleKind.Movie, id, "Title $id", null, null, null, TitleAvailability.None, backdropUrl = backdrop)

    @Test
    fun `a person known for acting takes the first cast credit that has a backdrop`() {
        val credits =
            PersonCredits(cast = listOf(credit(1, null), credit(2, "cast-2"), credit(3, "cast-3")), crew = listOf(credit(4, "crew-4")))

        assertEquals("cast-2", credits.heroBackdrop("Acting"))
    }

    @Test
    fun `a person known for anything else takes the crew first, then the cast`() {
        val credits = PersonCredits(cast = listOf(credit(1, "cast-1")), crew = listOf(credit(2, null), credit(3, "crew-3")))

        assertEquals("crew-3", credits.heroBackdrop("Directing"))
        assertEquals("cast-1", PersonCredits(cast = credits.cast, crew = listOf(credit(2, null))).heroBackdrop("Directing"))
    }

    @Test
    fun `a person with no known department is treated as an actor`() {
        val credits = PersonCredits(cast = listOf(credit(1, "cast-1")), crew = listOf(credit(2, "crew-2")))

        assertEquals("cast-1", credits.heroBackdrop(null))
        assertEquals("cast-1", credits.heroBackdrop(" "))
    }

    @Test
    fun `no credit with a backdrop gives none`() {
        assertNull(PersonCredits(cast = listOf(credit(1, null)), crew = emptyList()).heroBackdrop("Acting"))
        assertNull(PersonCredits(emptyList(), emptyList()).heroBackdrop("Acting"))
    }

    @Test
    fun `a credit's backdrop is the server's backdrop path as a TMDB image, and none for a blank one`() {
        val credits =
            SeerrPersonCreditsDto(
                cast =
                    listOf(
                        SeerrPersonCreditDto(id = 1, mediaType = "movie", title = "A", backdropPath = "/a.jpg"),
                        SeerrPersonCreditDto(id = 2, mediaType = "movie", title = "B", backdropPath = ""),
                        SeerrPersonCreditDto(id = 3, mediaType = "movie", title = "C"),
                    ),
            ).toPersonCredits()

        assertEquals(
            listOf("/a.jpg", null, null),
            credits.cast.map {
                it.backdropUrl
                    ?.substringAfter("/t/p/")
                    ?.substringAfter('/')
                    ?.let { p -> "/$p" }
            },
        )
    }
}
