package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The design system holds an open card without a backdrop on its plain plate until its extras answer, so a title whose read failed must
 * still answer: a null here would leave such a card blank for good.
 */
class TvExtrasAnswerTest {
    private val read = HubTitleExtras("Synopsis.", "2012", 120, null, null)

    @Test
    fun `a title with no answer yet has no extras, which is what makes the design system ask`() {
        assertNull(emptyMap<String, HubTitleExtras?>().tvExtrasFor("Movie-1", listYear = "2011"))
    }

    @Test
    fun `a read that failed still answers, with the year the list gave`() {
        val extras = mapOf<String, HubTitleExtras?>("Movie-1" to null).tvExtrasFor("Movie-1", listYear = "2011")

        assertNotNull(extras)
        assertEquals("2011", extras?.year)
        assertNull(extras?.overview)
    }

    @Test
    fun `a read that answered gives its own extras`() {
        val extras = mapOf<String, HubTitleExtras?>("Movie-1" to read).tvExtrasFor("Movie-1", listYear = "2011")

        assertEquals("Synopsis.", extras?.overview)
        assertEquals("2012", extras?.year)
    }
}
