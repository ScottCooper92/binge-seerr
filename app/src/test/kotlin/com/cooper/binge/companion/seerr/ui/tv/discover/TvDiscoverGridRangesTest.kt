package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

private val Today = LocalDate.of(2026, 6, 1)
private val Words = GridRangeWords(rating = { "r$it" }, date = { "d$it" }, minutes = { "${it}m" }, votes = { "${it}v" })

class TvDiscoverGridRangesTest {
    private val changes = mutableListOf<DiscoverFilters>()

    private fun ranges(
        filters: DiscoverFilters = DiscoverFilters(),
        vocabulary: FilterVocabulary = fullGridVocabulary(),
    ) = gridRanges(filters, vocabulary, Today, Words) { changes += it }

    @Test
    fun theReleaseScaleIsYearsNewestFirstAndAYearIsItsWholeSpan() {
        val spec = ranges(DiscoverFilters(releaseFrom = "2020-01-01", releaseTo = "2022-12-31")).getValue(CATEGORY_RELEASE)

        assertEquals("2036", spec.steps.first().key)
        assertEquals("1874", spec.steps.last().key)
        assertEquals("2020", spec.from)
        assertEquals("2022", spec.to)
    }

    @Test
    fun aReleasePickSetsTheEdgeOfTheYearAndADateOffTheScaleStaysAsItIs() {
        val spec = ranges(DiscoverFilters(releaseFrom = "2026-06-02")).getValue(CATEGORY_RELEASE)

        assertEquals("a window a preset set stands off the scale", "2026-06-02", spec.from)
        assertEquals("d2026-06-02", spec.offScaleLabel("2026-06-02"))
        spec.onChange("2024" to "2025")
        assertEquals(DiscoverFilters(releaseFrom = "2024-01-01", releaseTo = "2025-12-31"), changes.single())
    }

    @Test
    fun aReleaseBoundOrdersByItsYearThenItsMonth() {
        val rank = ranges().getValue(CATEGORY_RELEASE).rank!!

        assertEquals(true, rank("2024") < rank("2025"))
        assertEquals(true, rank("2024-03-01") > rank("2024"))
        assertEquals(true, rank("2024-03-01") < rank("2025"))
    }

    @Test
    fun theRatingScaleIsHalfPointsAndABoundOffItKeepsItsNumber() {
        val spec = ranges(DiscoverFilters(ratingMin = 7.0, ratingMax = 8.3)).getValue(CATEGORY_RATING)

        assertEquals(listOf("0.5", "1.0"), spec.steps.take(2).map { it.key })
        assertEquals("9.5", spec.steps.last().key)
        assertEquals("7.0", spec.from)
        assertEquals("8.3", spec.to)
        assertEquals(8.3f, spec.rank!!("8.3"), 0f)
        spec.onChange("7.5" to null)
        assertEquals(DiscoverFilters(ratingMin = 7.5, ratingMax = null), changes.single())
    }

    @Test
    fun theRuntimeScaleIsQuarterHoursAndTheLastStopOfThePhonesSliderIsAny() {
        val spec = ranges(DiscoverFilters(runtimeMin = 90, runtimeMax = 100)).getValue(CATEGORY_RUNTIME)

        assertEquals(listOf("15", "30"), spec.steps.take(2).map { it.key })
        assertEquals("225", spec.steps.last().key)
        assertEquals("90", spec.from)
        assertEquals("100m", spec.offScaleLabel("100"))
        spec.onChange("60" to null)
        assertEquals(DiscoverFilters(runtimeMin = 60), changes.single())
    }

    @Test
    fun theVoteScaleIsTheSlidersNamedStopsBetweenItsEnds() {
        val spec = ranges(DiscoverFilters(voteCountMin = 300)).getValue(CATEGORY_VOTES)

        assertEquals(listOf("10", "100", "1000", "10000"), spec.steps.map { it.key })
        assertEquals("300v", spec.offScaleLabel("300"))
        spec.onChange("1000" to "10000")
        assertEquals(DiscoverFilters(voteCountMin = 1000, voteCountMax = 10000), changes.single())
    }

    @Test
    fun theContentRatingScaleIsTheRegionsRatingsInTheServersOrder() {
        val spec = ranges(DiscoverFilters(certificationGte = "PG", certificationLte = "15")).getValue(CATEGORY_CERTIFICATION)

        assertEquals(listOf("U", "PG", "12A", "15", "18"), spec.steps.map { it.key })
        assertEquals("PG", spec.from)
        assertEquals("15", spec.to)
        spec.onChange("12A" to null)
        assertEquals(
            "the region the ratings were read in goes with them",
            DiscoverFilters(certificationCountry = "GB", certificationGte = "12A"),
            changes.single(),
        )
        spec.onChange(null to null)
        assertEquals(DiscoverFilters(), changes.last())
    }

    @Test
    fun noContentRatingScaleWhileTheServerListsNone() {
        assertEquals(false, ranges(vocabulary = FilterVocabulary()).containsKey(CATEGORY_CERTIFICATION))
    }
}
