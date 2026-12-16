package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val LIST_RATING = 6.6f
private const val DETAIL_RATING = 6.5f
private const val BACKDROP = "https://image.test/backdrop.jpg"

private fun read() =
    HubTitleExtras(
        overview = "The details' synopsis.",
        year = "2024",
        runtimeMinutes = null,
        seasons = null,
        certification = null,
        voteAverage = DETAIL_RATING,
        backdropUrl = BACKDROP,
        genres = listOf("Drama", "Crime"),
    )

private fun bare() = TvHubItem(key = "Movie-5", title = "A film", posterUrl = "https://image.test/poster.jpg", rating = LIST_RATING)

/**
 * An open card from Seerr's own lists (Recently added, Recent requests, the watchlist) has no backdrop, synopsis or genres, though the title's
 * details have them (#3156): they fill the card once the cache holds them, beside the rating, and what the list gave stays.
 */
class TvHubCardDetailsTest {
    @Test
    fun aCardWithNoBackdropOrSynopsisGainsBothAndItsGenresFromTheDetails() {
        val filled = bare().withDetailsOf(read())

        assertEquals(BACKDROP, filled.backdropUrl)
        assertEquals("The details' synopsis.", filled.overview)
        assertEquals(listOf("Drama", "Crime"), filled.genres)
        assertEquals(DETAIL_RATING, filled.rating)
    }

    @Test
    fun aCardThatHasThemKeepsItsOwnAndTakesOnlyTheRating() {
        val own = bare().copy(backdropUrl = "https://image.test/own.jpg", overview = "Its own.", genres = listOf("Comedy"))

        val shown = own.withDetailsOf(read())

        assertEquals("https://image.test/own.jpg", shown.backdropUrl)
        assertEquals("Its own.", shown.overview)
        assertEquals(listOf("Comedy"), shown.genres)
        assertEquals(DETAIL_RATING, shown.rating)
    }

    @Test
    fun aBlankBackdropOrSynopsisIsFilledToo() {
        val shown = bare().copy(backdropUrl = " ", overview = "").withDetailsOf(read())

        assertEquals(BACKDROP, shown.backdropUrl)
        assertEquals("The details' synopsis.", shown.overview)
    }

    @Test
    fun aFailedReadLeavesTheCardAsTheListDrewIt() {
        val card = bare()

        assertEquals(card, card.withDetailsOf(null))
        assertNull(card.withDetailsOf(null).backdropUrl)
    }

    @Test
    fun theKeyIsUntouchedSoFocusAndSizeDoNotChange() {
        val filled = bare().withDetailsOf(read())

        assertEquals("Movie-5", filled.key)
        assertEquals("https://image.test/poster.jpg", filled.posterUrl)
    }

    @Test
    fun detailsWithNoBackdropLeaveThePosterAlone() {
        val shown = bare().withDetailsOf(read().copy(backdropUrl = null, overview = null, genres = emptyList()))

        assertNull(shown.backdropUrl)
        assertNull(shown.overview)
        assertEquals("https://image.test/poster.jpg", shown.posterUrl)
    }

    @Test
    fun aFilmsCardGainsItsRuntimeFromTheDetails() {
        assertEquals(RUNTIME, bare().withDetailsOf(read().copy(runtimeMinutes = RUNTIME)).runtimeMinutes)
    }

    @Test
    fun aCardWithoutARuntimeInTheDetailsShowsNone() {
        assertNull(bare().withDetailsOf(read().copy(runtimeMinutes = null)).runtimeMinutes)
    }

    @Test
    fun aSeriesCardStaysAsItIsWithNoRuntime() {
        val series = bare().copy(key = "Series-5", posterKind = TvImageKind.TvShow)

        assertNull(series.withDetailsOf(read().copy(runtimeMinutes = null, seasons = 3)).runtimeMinutes)
    }
}

private const val RUNTIME = 152
