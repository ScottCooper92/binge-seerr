package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A credit on the TV person page is a card that carries its title's backdrop, as a collection's film card does. */
class TvPersonCreditCardTest {
    private fun credit(backdropUrl: String?) =
        PersonCredit(
            kind = TitleKind.Movie,
            tmdbId = 603,
            title = "Heat",
            rating = 8.2f,
            posterUrl = "https://image.tmdb.org/t/p/w342/heat.jpg",
            role = "Neil McCauley",
            availability = TitleAvailability.None,
            backdropUrl = backdropUrl,
        )

    @Test
    fun aCreditCardCarriesItsBackdrop() {
        val item = credit("https://image.tmdb.org/t/p/w1280/heat-wide.jpg").toHubItem()

        assertEquals("https://image.tmdb.org/t/p/w1280/heat-wide.jpg", item.backdropUrl)
        assertEquals("https://image.tmdb.org/t/p/w342/heat.jpg", item.posterUrl)
        assertEquals("Neil McCauley", item.overview)
    }

    @Test
    fun aCreditWithNoBackdropHasNone() {
        assertNull(credit(null).toHubItem().backdropUrl)
    }
}
