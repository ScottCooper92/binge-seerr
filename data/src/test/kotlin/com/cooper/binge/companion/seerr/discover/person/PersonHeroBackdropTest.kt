package com.cooper.binge.companion.seerr.discover.person

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrPersonCreditDto
import com.cooper.binge.companion.seerr.seerr.SeerrPersonCreditsDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The backdrop at the top of a person's page is one of their titles' own: the best known, not the first the server lists. */
class PersonHeroBackdropTest {
    private fun credit(
        id: Int,
        backdrop: String?,
        votes: Int? = null,
        popularity: Double? = null,
        adult: Boolean = false,
        title: String = "Title $id",
    ) = PersonCredit(
        TitleKind.Movie,
        id,
        title,
        null,
        null,
        null,
        TitleAvailability.None,
        backdropUrl = backdrop,
        voteCount = votes,
        popularity = popularity,
        adult = adult,
    )

    @Test
    fun `a person known for acting takes the cast credit with the most votes that has a backdrop`() {
        val credits =
            PersonCredits(
                cast = listOf(credit(1, null, votes = 90_000), credit(2, "cast-2", votes = 900), credit(3, "cast-3", votes = 31_000)),
                crew = listOf(credit(4, "crew-4", votes = 99_999)),
            )

        assertEquals("cast-3", credits.heroBackdrop("Acting"))
    }

    @Test
    fun `the server's order does not decide the pick, and it breaks only a tie`() {
        val ordered = PersonCredits(cast = listOf(credit(1, "first", votes = 10), credit(2, "best", votes = 5_000)), crew = emptyList())
        val tied = PersonCredits(cast = listOf(credit(1, "first", votes = 10), credit(2, "second", votes = 10)), crew = emptyList())

        assertEquals("best", ordered.heroBackdrop("Acting"))
        assertEquals("first", tied.heroBackdrop("Acting"))
    }

    @Test
    fun `popularity decides between credits with the same votes, and a credit with votes beats one without`() {
        val credits =
            PersonCredits(
                cast =
                    listOf(
                        credit(1, "a", votes = 100, popularity = 5.0),
                        credit(2, "b", votes = 100, popularity = 50.0),
                        credit(3, "c"),
                    ),
                crew = emptyList(),
            )

        assertEquals("b", credits.heroBackdrop("Acting"))
    }

    @Test
    fun `adult titles and credits with no name are passed over`() {
        val credits =
            PersonCredits(
                cast =
                    listOf(
                        credit(1, "adult", votes = 99_000, adult = true),
                        credit(2, "unnamed", votes = 98_000, title = ""),
                        credit(3, "kept", votes = 10),
                    ),
                crew = emptyList(),
            )

        assertEquals("kept", credits.heroBackdrop("Acting"))
    }

    @Test
    fun `a person known for anything else takes the crew first, then the cast`() {
        val credits =
            PersonCredits(
                cast = listOf(credit(1, "cast-1", votes = 99_000)),
                crew = listOf(credit(2, null), credit(3, "crew-3", votes = 5)),
            )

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
                        SeerrPersonCreditDto(
                            id = 1,
                            mediaType = "movie",
                            title = "A",
                            backdropPath = "/a.jpg",
                            voteCount = 31_000,
                            popularity = 90.5,
                            adult = true,
                        ),
                        SeerrPersonCreditDto(id = 2, mediaType = "movie", title = "B", backdropPath = ""),
                        SeerrPersonCreditDto(id = 3, mediaType = "movie", title = "C"),
                    ),
            ).toPersonCredits()

        assertEquals(listOf(31_000, null, null), credits.cast.map { it.voteCount })
        assertEquals(listOf(90.5, null, null), credits.cast.map { it.popularity })
        assertEquals(listOf(true, false, false), credits.cast.map { it.adult })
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
