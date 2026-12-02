package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import org.junit.Assert.assertEquals
import org.junit.Test

/** The See all card fans at most three of the row's own posters, and only those the list gave art for. */
class TvSeeAllPeekTest {
    @Test
    fun aRowFansItsFirstThreePosters() {
        val cards = (1..6).map { card(HubTab.Movies, it) }

        assertEquals(3, cards.seeAllPeek().size)
    }

    @Test
    fun aTitleWithNoPosterTakesNoSlot() {
        val cards = listOf(card(HubTab.Movies, 1).copy(artworkUrl = null), card(HubTab.Movies, 2))

        assertEquals(1, cards.seeAllPeek().size)
    }

    @Test
    fun aRowWithNoCardsLeavesThePlainFill() {
        assertEquals(0, emptyList<HubCard>().seeAllPeek().size)
    }
}
