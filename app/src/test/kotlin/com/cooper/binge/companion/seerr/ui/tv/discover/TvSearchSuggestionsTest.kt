package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvSearchSuggestionSource.Recent
import com.binge.designsystem.tv.template.TvSearchSuggestionSource.Suggested
import org.junit.Assert.assertEquals
import org.junit.Test

class TvSearchSuggestionsTest {
    private fun texts(
        recents: List<String>,
        trending: List<String>,
        query: String,
        limit: Int = SUGGESTION_LIMIT,
    ) = tvSearchSuggestions(recents, trending, query, limit).map { it.text to it.source }

    @Test
    fun aBlankQueryShowsTheHistoryThenTheTrendingNames() {
        assertEquals(
            listOf("dune" to Recent, "alien" to Recent, "Oppenheimer" to Suggested),
            texts(listOf("dune", "alien"), listOf("Oppenheimer"), ""),
        )
        assertEquals(texts(listOf("dune"), listOf("Oppenheimer"), ""), texts(listOf("dune"), listOf("Oppenheimer"), "   "))
    }

    @Test
    fun aTypedQueryKeepsWhatContainsItIgnoringCase() {
        assertEquals(
            listOf("Alien" to Recent, "Space Aliens" to Suggested),
            texts(listOf("Alien", "dune"), listOf("Space Aliens", "Oppenheimer"), "ALIEN"),
        )
    }

    @Test
    fun whatStartsWithTheQueryComesBeforeWhatOnlyContainsIt() {
        assertEquals(
            listOf("Dune: Part Two" to Suggested, "Sand Dune" to Recent),
            texts(listOf("Sand Dune"), listOf("Dune: Part Two"), "dune"),
        )
    }

    @Test
    fun historyComesBeforeTrendingWithinTheSameRank() {
        assertEquals(
            listOf("dune" to Recent, "Dune: Part Two" to Suggested, "Sand dune" to Recent, "The dune sea" to Suggested),
            texts(listOf("dune", "Sand dune"), listOf("Dune: Part Two", "The dune sea"), "dune"),
        )
    }

    @Test
    fun theListIsCappedAtTheLimit() {
        val recents = (1..6).map { "recent $it" }
        val trending = (1..6).map { "trending $it" }
        assertEquals(SUGGESTION_LIMIT, texts(recents, trending, "").size)
        assertEquals(3, texts(recents, trending, "", limit = 3).size)
        assertEquals(listOf("recent 1" to Recent, "recent 2" to Recent), texts(recents, trending, "recent", limit = 2))
    }

    @Test
    fun aTrendingNameTheHistoryAlreadyHoldsIsShownOnceAsHistory() {
        assertEquals(
            listOf("Dune" to Recent, "Alien" to Suggested),
            texts(listOf("Dune"), listOf("dune", "Alien"), ""),
        )
    }

    @Test
    fun aTrendingNameRepeatedInTheTrendingIsShownOnce() {
        assertEquals(listOf("Dune" to Suggested), texts(emptyList(), listOf("Dune", "Dune"), ""))
    }

    @Test
    fun nothingMatchingGivesAnEmptyList() {
        assertEquals(emptyList<Pair<String, Any>>(), texts(listOf("dune"), listOf("Alien"), "zzz"))
    }
}
