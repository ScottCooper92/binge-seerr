package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val RUNTIME = 152

/**
 * The expanding rows of a title's page and of a person's page fill their open cards from the fetched details through one path (#3304): the
 * Collection and More like this tabs, and the credits, each show the genres and runtime once the details have loaded, and are as the list drew
 * them when the read failed.
 */
@RunWith(RobolectricTestRunner::class)
class TvRowDetailsTest {
    private val resources = ApplicationProvider.getApplicationContext<android.app.Application>().resources
    private val read = HubTitleExtras("Synopsis.", "2012", RUNTIME, null, null, voteAverage = 8.1f, genres = listOf("Action", "Thriller"))

    private fun result(id: Int) = TitleResult(TitleKind.Movie, id, "Film $id", "2012", null, null, null, 7.5, TitleAvailability.None, null)

    private fun credit(id: Int) = PersonCredit(TitleKind.Movie, id, "Film $id", 7.5f, null, null, TitleAvailability.None)

    @Test
    fun theCollectionAndMoreLikeThisRowsShowGenresAndRuntimeOnceTheDetailsHaveLoaded() {
        val items = listOf(result(1), result(2)).toRowItems(resources, mapOf("Movie-1" to read))

        assertEquals(listOf("Action", "Thriller"), items[0].genres)
        assertEquals(RUNTIME, items[0].runtimeMinutes)
        assertEquals(8.1f, items[0].rating)
    }

    @Test
    fun aTitleRowIsAsTheListDrewItWhenTheReadFailedOrHasNotAnswered() {
        val before = listOf(result(1), result(2)).toRowItems(resources, emptyMap())
        val after = listOf(result(1), result(2)).toRowItems(resources, mapOf("Movie-1" to null))

        assertEquals(before, after)
    }

    @Test
    fun theCreditsRowShowsGenresAndRuntimeOnceTheDetailsHaveLoaded() {
        val items = listOf(credit(1), credit(2)).toCreditItems(resources, emptyMap(), mapOf("Movie-2" to read))

        assertEquals(emptyList<String>(), items[0].genres)
        assertEquals(listOf("Action", "Thriller"), items[1].genres)
        assertEquals(RUNTIME, items[1].runtimeMinutes)
    }

    @Test
    fun theCreditsRowIsAsTheListDrewItWhenTheReadFailed() {
        val before = listOf(credit(1)).toCreditItems(resources, emptyMap(), emptyMap())

        assertEquals(before, listOf(credit(1)).toCreditItems(resources, emptyMap(), mapOf("Movie-1" to null)))
    }
}
