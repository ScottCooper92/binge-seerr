package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Every row of title cards on television builds its cards through one mapping, so the same title is the same card from any of them: the
 * hub's cards, a collection's films and a person's credits. A source that drops a field, or fills one in differently, fails here.
 */
@RunWith(RobolectricTestRunner::class)
class TvTitleCardTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val names = mapOf(TitleKind.Movie to mapOf(28 to "Action", 18 to "Drama"))
    private val poster = "/heat.jpg".toTmdbPosterUrl()
    private val backdrop = "/heat-wide.jpg".toTmdbBackdropUrl()

    private fun hubCard() =
        HubCard(
            kind = TitleKind.Movie,
            tmdbId = 603,
            name = "Heat",
            year = "1995",
            artworkUrl = poster,
            availability = TitleAvailability.Pending,
            webUrl = "https://seerr.invalid/movie/603",
            rating = 8.2f,
            overview = "A crew and the cop who hunts it.",
            backdropUrl = backdrop,
            genres = listOf("Action", "Drama"),
        )

    private fun collectionFilm() =
        TitleResult(
            kind = TitleKind.Movie,
            tmdbId = 603,
            name = "Heat",
            year = "1995",
            artworkPath = "/heat.jpg",
            backdropPath = "/heat-wide.jpg",
            overview = "A crew and the cop who hunts it.",
            rating = 8.2,
            availability = TitleAvailability.Pending,
            mediaId = 7,
            genreIds = listOf(28, 18),
        )

    private fun credit() =
        PersonCredit(
            kind = TitleKind.Movie,
            tmdbId = 603,
            title = "Heat",
            rating = 8.2f,
            posterUrl = poster,
            role = "Neil McCauley",
            availability = TitleAvailability.Pending,
            backdropUrl = backdrop,
            year = "1995",
            overview = "A crew and the cop who hunts it.",
            genreIds = listOf(28, 18),
        )

    @Test
    fun theSameTitleIsTheSameCardFromEverySource() {
        val fromHub = hubCard().toTitleCard().toHubItem(resources)
        val fromCollection = collectionFilm().toTitleCard(names).toHubItem(resources)
        val fromPerson = credit().toTitleCard(resources, names).toHubItem(resources)

        assertEquals(fromHub, fromCollection)
        // A credit adds its role line and changes nothing else.
        assertEquals(fromHub, fromPerson.copy(role = null))
        assertEquals("as Neil McCauley", fromPerson.role)
    }

    @Test
    fun everyFieldACardHasIsFilledIn() {
        val card = collectionFilm().toTitleCard(names).toHubItem(resources)

        assertEquals("Movie-603", card.key)
        assertEquals(poster, card.posterUrl)
        assertEquals(backdrop, card.backdropUrl)
        assertEquals(8.2f, card.rating)
        assertEquals("1995", card.year)
        assertEquals(listOf("Action", "Drama"), card.genres)
        assertEquals("A crew and the cop who hunts it.", card.overview)
        assertNotNull(card.status)
    }

    @Test
    fun aCreditKeepsTheTitlesSynopsisAndMetaLineAndHasItsRoleOnItsOwnLine() {
        val card = credit().toTitleCard(resources, names).toHubItem(resources)

        assertEquals("A crew and the cop who hunts it.", card.overview)
        assertEquals("1995", card.year)
        assertEquals(listOf("Action", "Drama"), card.genres)
        assertEquals("as Neil McCauley", card.role)
    }

    @Test
    fun aCrewCreditShowsItsJobAsItIsAndACreditWithNoPartHoldsTheLineBlank() {
        assertEquals(
            "Director",
            credit()
                .copy(role = "Director", crew = true)
                .toTitleCard(resources)
                .toHubItem(resources)
                .role,
        )
        assertEquals(
            "",
            credit()
                .copy(role = null)
                .toTitleCard(resources)
                .toHubItem(resources)
                .role,
        )
        assertEquals(
            "",
            credit()
                .copy(role = " ", crew = true)
                .toTitleCard(resources)
                .toHubItem(resources)
                .role,
        )
    }

    @Test
    fun aRowThatIsNotAPersonsHasNoRoleLine() {
        assertNull(hubCard().toTitleCard().toHubItem(resources).role)
        assertNull(collectionFilm().toTitleCard(names).toHubItem(resources).role)
    }

    @Test
    fun whatASourceDoesNotHaveStaysEmptyOnEverySource() {
        val bareHub = hubCard().copy(year = null, backdropUrl = null, rating = null, overview = null, genres = emptyList())
        val bareFilm = collectionFilm().copy(year = null, backdropPath = null, rating = null, overview = null, genreIds = emptyList())
        val bareCredit = credit().copy(year = null, backdropUrl = null, rating = null, overview = null, genreIds = emptyList(), role = null)

        val cards =
            listOf(
                bareHub.toTitleCard(),
                bareFilm.toTitleCard(names),
                bareCredit.toTitleCard(resources, names),
            ).map { it.toHubItem(resources) }

        assertEquals(1, cards.map { it.copy(role = null) }.toSet().size)
        assertNull(cards.first().backdropUrl)
        assertNull(cards.first().year)
        assertEquals(emptyList<String>(), cards.first().genres)
    }

    @Test
    fun aGenreTheServerDidNotNameIsLeftOutAndAtMostThreeShow() {
        val film = collectionFilm().copy(genreIds = listOf(28, 99, 18, 28, 18))

        assertEquals(listOf("Action", "Drama", "Action"), film.toTitleCard(names).genres)
        assertEquals(emptyList<String>(), film.toTitleCard().genres)
    }
}
