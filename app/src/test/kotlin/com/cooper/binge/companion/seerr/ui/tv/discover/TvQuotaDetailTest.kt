package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.request.RequestQuota
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The quota line on the TV request sheet: what is left of the limit, with the window where the server names one. */
@RunWith(RobolectricTestRunner::class)
class TvQuotaDetailTest {
    private val resources = ApplicationProvider.getApplicationContext<android.app.Application>().resources

    @Test
    fun aQuotaWithAWindowSaysWhatIsLeftAndOverHowManyDays() {
        assertEquals("2 of 5 left · Every 7 days", quotaDetail(RequestQuota(limit = 5, remaining = 2, days = 7), resources))
    }

    @Test
    fun aQuotaWithNoWindowSaysOnlyWhatIsLeft() {
        assertEquals("3 of 10 left", quotaDetail(RequestQuota(limit = 10, remaining = 3, days = null), resources))
    }

    @Test
    fun aSpentQuotaSaysNoneAreLeftAndNeverGoesBelowZero() {
        assertEquals("0 of 5 left · Every 30 days", quotaDetail(RequestQuota(limit = 5, remaining = -1, days = 30), resources))
    }

    @Test
    fun oneLeftUsesTheSingularForms() {
        assertEquals("1 of 5 left · Every day", quotaDetail(RequestQuota(limit = 5, remaining = 1, days = 1), resources))
    }

    @Test
    fun anUnmeteredBucketSaysNothing() {
        assertNull(quotaDetail(RequestQuota(limit = 0, remaining = 0, days = null), resources))
    }
}
