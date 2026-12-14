package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvCollectionDetail
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.hubs.parseTitleKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * One title shows one rating on every TV surface (#2964): a person's credits and a collection's parts ask for the title's details on focus, as
 * the hub does, and show the value its title page shows in place of the list's, which can differ.
 */
class TvDetailRatingsTest {
    private val listRating = 6.6f
    private val detailRating = 6.5f

    private fun card(
        key: String,
        rating: Float? = listRating,
    ) = TvHubItem(key = key, title = key, posterUrl = null, rating = rating)

    @Test
    fun aCardsKeyNamesItsKindAndTmdbIdAndAnyOtherKeyNamesNothing() {
        assertEquals(TitleKind.Movie to 12, parseTitleKey("Movie-12"))
        assertEquals(TitleKind.Series to 7, parseTitleKey("Series-7"))
        assertNull(parseTitleKey("slider-1"))
        assertNull(parseTitleKey("Movie-"))
    }

    @Test
    fun aCardsKeyedAnswerCarriesTheDetailsRatingOverTheLists() {
        val ratings = mapOf("Movie-5" to HubTitleExtras("Synopsis.", "2024", null, null, null, voteAverage = detailRating)).detailRatings()

        assertEquals(detailRating, listOf(card("Movie-5")).withDetailRatings(ratings).single().rating)
    }

    @Test
    fun aCardNotYetReadKeepsTheListsRating() {
        val shown = listOf(card("Movie-5"), card("Series-5")).withDetailRatings(mapOf("Movie-5" to detailRating))

        assertEquals(listOf(detailRating, listRating), shown.map { it.rating })
    }

    @Test
    fun aCollectionsPartsShowTheDetailsRating() {
        val state =
            TvCollectionPageState.Ready(
                collection = TvCollectionDetail(name = "Saga", parts = listOf(card("Movie-5"), card("Movie-6"))),
                noPartsMessage = "",
            )

        val shown = state.withDetailRatings(mapOf("Movie-6" to detailRating)) as TvCollectionPageState.Ready

        assertEquals(listOf(listRating, detailRating), shown.collection.parts.map { it.rating })
    }

    @Test
    fun aPageThatIsNotReadyIsLeftAlone() {
        val ratings = mapOf("Movie-5" to detailRating)
        val collection = TvCollectionPageState.Loading

        assertEquals(collection, collection.withDetailRatings(ratings))
    }
}
