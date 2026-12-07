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
        assertNull(row(of = HubRow.Popular(1, null, HubTab.Movies)).toRowPages(loadMore = { asked += it }))
    }

    @Test
    fun aRowWithNoGridPagesAndCountsWhatHasLoaded() {
        val pages = checkNotNull(row(count = 10).toRowPages(loadMore = { asked += it }))

        assertEquals(10, pages.count)
        assertFalse(pages.endReached)
        assertNotNull(pages.at(0))
        assertNull(pages.at(10))
    }

    @Test
    fun readingNearTheEndAsksForMoreAndReadingNearTheStartDoesNot() {
        val pages = checkNotNull(row(count = 10).toRowPages(loadMore = { asked += it }))

        pages.at(0)
        pages.at(5)
        assertEquals(emptyList<HubRow>(), asked)

        pages.at(8)
        assertEquals(listOf<HubRow>(search), asked)
    }

    @Test
    fun aListThatHasEndedIsReachedAndAsksForNothing() {
        val pages = checkNotNull(row(hasMore = false).toRowPages(loadMore = { asked += it }))

        pages.at(9)

        assertTrue(pages.endReached)
        assertEquals(emptyList<HubRow>(), asked)
    }

    @Test
    fun aPageThatFailedIsNotAskedForAgainByReadingTheRow() {
        val pages = checkNotNull(row(failed = true).toRowPages(loadMore = { asked += it }))

        pages.at(9)

        assertEquals(emptyList<HubRow>(), asked)
    }

    /** A failed page is not the end of the list: the row says so and offers Try again, instead of reading as a list that has ended. */
    @Test
    fun aPageThatFailedIsAFailureAndNotTheEnd() {
        val pages = checkNotNull(row(failed = true).toRowPages(loadMore = { asked += it }))

        assertFalse(pages.endReached)
        assertNotNull(pages.failure)
        assertEquals(10, pages.count)
    }

    @Test
    fun tryAgainAsksForThatRowsPageThroughRetry() {
        val retried = mutableListOf<HubRow>()
        val pages = checkNotNull(row(failed = true).toRowPages(loadMore = { asked += it }, retry = { retried += it }))

        checkNotNull(pages.failure).onRetry()

        assertEquals(listOf<HubRow>(search), retried)
        assertEquals("the retry is not a read of the row", emptyList<HubRow>(), asked)
    }

    @Test
    fun aRowThatHasNotFailedHasNoFailure() {
        assertNull(checkNotNull(row().toRowPages(loadMore = { asked += it })).failure)
        assertNull(checkNotNull(row(hasMore = false).toRowPages(loadMore = { asked += it })).failure)
    }

    @Test
    fun onceTheRetryLandsTheRowPagesAgainFromWhereItWas() {
        val pages = checkNotNull(row(count = 14, failed = false).toRowPages(loadMore = { asked += it }))

        pages.at(12)

        assertNull(pages.failure)
        assertEquals(listOf<HubRow>(search), asked)
    }
}
