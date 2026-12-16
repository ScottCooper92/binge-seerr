package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.discover.title.noteRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the status sheet offers in each state of a title, as plain values: the rows are the phone's rules and the sheet adds only Close. */
class TvStatusRowsTest {
    private fun facts(
        state: TitleState,
        fourKOpen: Boolean = false,
        remainingOpen: Boolean = false,
        mayUnblock: Boolean = false,
    ) = TvStatusFacts("Title", state, canRequest = true, requestCount = 1, fourKOpen, remainingOpen, mayUnblock)

    @Test
    fun aTitleStillOnItsWayOffersNothing() {
        listOf(TitleState.Requested, TitleState.Processing, TitleState.Declined, TitleState.Request).forEach {
            assertTrue(facts(it, fourKOpen = true, remainingOpen = true, mayUnblock = true).rows().isEmpty())
        }
    }

    @Test
    fun aTitleInTheLibraryOffersFourKAndTheRemainingSeasons() {
        assertEquals(
            listOf(TvStatusRow.RequestRemaining, TvStatusRow.RequestFourK),
            facts(TitleState.PartiallyAvailable, fourKOpen = true, remainingOpen = true).rows(),
        )
        assertEquals(listOf(TvStatusRow.RequestFourK), facts(TitleState.Available, fourKOpen = true).rows())
        assertTrue(facts(TitleState.Available).rows().isEmpty())
    }

    @Test
    fun aBlocklistedTitleOffersUnblockOnlyToWhoMayUnblock() {
        assertEquals(listOf(TvStatusRow.Unblock), facts(TitleState.Blocklisted, mayUnblock = true).rows())
        assertTrue(facts(TitleState.Blocklisted).rows().isEmpty())
    }

    @Test
    fun reportIsTheLastRowAndOnlyWhereTheTitleCanBeReported() {
        val target = TvReportTarget("https://seerr.example/movie/603", "Seerr", is4k = false)
        val reportable =
            TvStatusFacts(
                title = "Title",
                state = TitleState.Available,
                canRequest = true,
                requestCount = 1,
                fourKOpen = true,
                remainingOpen = false,
                mayUnblock = false,
                report = target,
            )

        assertEquals(listOf(TvStatusRow.RequestFourK, TvStatusRow.Report), reportable.rows())
        assertTrue(TvStatusFacts("Title", TitleState.Available, canRequest = true, requestCount = 1, false, false, false).rows().isEmpty())
    }

    @Test
    fun aPendingTitleWithARequestOnFileSaysNothingOfAnotherUser() {
        assertNull(facts(TitleState.Requested).note())
    }

    @Test
    fun aPendingTitleWithNoRequestOnFileSaysSo() {
        val noRequest = TvStatusFacts("Title", TitleState.Requested, canRequest = true, requestCount = 0, false, false, false)

        assertEquals(TitleState.Requested.noteRes(canRequest = true), noRequest.note())
    }

    @Test
    fun everyOtherStateKeepsItsNote() {
        TitleState.entries.filter { it != TitleState.Requested }.forEach {
            assertEquals(it.noteRes(canRequest = true), facts(it).note())
        }
    }
}
