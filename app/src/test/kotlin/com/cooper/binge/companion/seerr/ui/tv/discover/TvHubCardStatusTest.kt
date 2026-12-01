package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.discover.title.cardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Where a request stands, as a hub card carries it to the design system's row: the server's own states, worded as the phone's posters word them. */
@RunWith(RobolectricTestRunner::class)
class TvHubCardStatusTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    private fun status(availability: TitleAvailability) = card(HubTab.Movies, 1, availability).cardItem(resources).status

    @Test
    fun aTitleTheServerHoldsNothingOfShowsNoMark() {
        assertNull(status(TitleAvailability.None))
    }

    @Test
    fun everyOtherStateHasItsOwnMark() {
        val labels =
            listOf(
                TitleAvailability.Pending,
                TitleAvailability.Processing,
                TitleAvailability.PartiallyAvailable,
                TitleAvailability.Available,
                TitleAvailability.Blocklisted,
            ).map { checkNotNull(status(it)).label }

        assertEquals(labels.size, labels.toSet().size)
        assertEquals("Requested", labels.first())
    }

    @Test
    fun theMarkIsTheOneThePhoneDraws() {
        TitleAvailability.entries.forEach {
            assertEquals(it.name, it.cardStatus(resources), status(it))
        }
    }
}
