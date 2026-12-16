package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val RATING = 7.8

class TvSearchCellRatingTest {
    private fun result(
        kind: TitleKind,
        rating: Double?,
    ) = TitleResult(kind, 1, "Name", null, null, null, null, rating, TitleAvailability.None, null)

    @Test
    fun `a rated title's cell carries its rating`() {
        assertEquals(RATING.toFloat(), result(TitleKind.Movie, RATING).cellRating())
        assertEquals(RATING.toFloat(), result(TitleKind.Series, RATING).cellRating())
    }

    @Test
    fun `an unrated title and a person carry none`() {
        assertNull(result(TitleKind.Movie, null).cellRating())
        assertNull(result(TitleKind.Person, null).cellRating())
    }
}
