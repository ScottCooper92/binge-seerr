package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a hub row hands the design system to page in place: the loaded titles, whether the list has ended, and when it asks for more. */
class TvHubRowPagingTest {
    private val search = HubRow.Search(1, null, HubTab.Movies, "alien")
    private val asked = mutableListOf<HubRow>()

    private fun row(
        count: Int = 10,
        hasMore: Boolean = true,
        failed: Boolean = false,
        of: HubRow = search,
    ) = HubRowUi.Cards(of, List(count) { card(HubTab.Movies, it + 1) }, hasMore = hasMore, appendFailed = failed)

    @Test
    fun aRowWithAGridDoesNotPageBecauseItEndsInSeeAll() {
        assertNull(row(of = HubRow.Popular(1, null, HubTab.Movies)).toRowPages { asked += it })
    }

    @Test
    fun aRowWithNoGridPagesAndCountsWhatHasLoaded() {
        val pages = checkNotNull(row(count = 10).toRowPages { asked += it })

        assertEquals(10, pages.count)
        assertFalse(pages.endReached)
        assertNotNull(pages.at(0))
        assertNull(pages.at(10))
    }

    @Test
    fun readingNearTheEndAsksForMoreAndReadingNearTheStartDoesNot() {
        val pages = checkNotNull(row(count = 10).toRowPages { asked += it })

        pages.at(0)
        pages.at(5)
        assertEquals(emptyList<HubRow>(), asked)

        pages.at(8)
        assertEquals(listOf<HubRow>(search), asked)
    }

    @Test
    fun aListThatHasEndedIsReachedAndAsksForNothing() {
        val pages = checkNotNull(row(hasMore = false).toRowPages { asked += it })

        pages.at(9)

        assertTrue(pages.endReached)
        assertEquals(emptyList<HubRow>(), asked)
    }

    @Test
    fun aPageThatFailedIsNotAskedForAgain() {
        val pages = checkNotNull(row(failed = true).toRowPages { asked += it })

        pages.at(9)

        assertEquals(emptyList<HubRow>(), asked)
    }
}
