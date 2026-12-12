package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Every row of title cards on television carries its title's backdrop into the focused card: the hub's cards, a collection's films
 * and a person's credits. A mapping that drops it fails here.
 */
@RunWith(RobolectricTestRunner::class)
class TvHubItemBackdropTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    private val backdrop = "https://image.tmdb.org/t/p/w1280/heat-wide.jpg"

    private fun hubCard(backdropUrl: String?) =
        HubCard(
            kind = TitleKind.Movie,
            tmdbId = 603,
            name = "Heat",
            year = "1995",
            artworkUrl = null,
            availability = TitleAvailability.None,
            webUrl = "https://seerr.invalid/movie/603",
            backdropUrl = backdropUrl,
        )

    private fun collectionFilm(backdropPath: String?) =
        TitleResult(
            kind = TitleKind.Movie,
            tmdbId = 603,
            name = "Heat",
            year = "1995",
            artworkPath = null,
            backdropPath = backdropPath,
            overview = null,
            rating = null,
            availability = TitleAvailability.None,
            mediaId = null,
        )

    private fun credit(backdropUrl: String?) =
        PersonCredit(
            kind = TitleKind.Movie,
            tmdbId = 603,
            title = "Heat",
            rating = 8.2f,
            posterUrl = null,
            role = "Neil McCauley",
            availability = TitleAvailability.None,
            backdropUrl = backdropUrl,
        )

    @Test
    fun aHubCardCarriesItsBackdrop() {
        assertEquals(backdrop, hubCard(backdrop).cardItem(resources).backdropUrl)
        assertNull(hubCard(null).cardItem(resources).backdropUrl)
    }

    @Test
    fun aCollectionFilmCarriesItsBackdrop() {
        assertEquals(backdrop, collectionFilm("/heat-wide.jpg").toHubItem().backdropUrl)
        assertNull(collectionFilm(null).toHubItem().backdropUrl)
    }

    @Test
    fun aPersonCreditCarriesItsBackdrop() {
        val item = credit(backdrop).toHubItem()

        assertEquals(backdrop, item.backdropUrl)
        assertEquals("Neil McCauley", item.overview)
        assertNull(credit(null).toHubItem().backdropUrl)
    }
}
