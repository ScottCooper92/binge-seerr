package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.ui.discover.title.requestMeta
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The line under a film's title in the TV request and status sheets is the phone's own, so the two cannot differ. */
@RunWith(RobolectricTestRunner::class)
class TvSheetMetaTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun meta(
        year: String?,
        runtimeMinutes: Int?,
    ): String? {
        var line: String? = null
        rule.setContent { line = movieFixture().copy(year = year, runtimeMinutes = runtimeMinutes).requestMeta() }
        rule.waitForIdle()
        return line
    }

    @Test
    fun aFilmWithBothShowsTheYearAndTheRuntime() {
        val runtime = string(DesR.string.hero_meta_runtime, 2, 32)
        assertEquals("2008${string(DiscoverR.string.request_sheet_meta_separator)}$runtime", meta("2008", 152))
    }

    @Test
    fun aFilmWithOnlyAYearShowsTheYear() {
        assertEquals("2008", meta("2008", null))
    }

    @Test
    fun aFilmWithNeitherHasNoLine() {
        assertNull(meta(null, null))
    }
}
