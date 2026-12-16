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

    private fun read(
        voteAverage: Float? = detailRating,
        runtimeMinutes: Int? = RUNTIME,
        genres: List<String> = listOf("Action", "Thriller"),
    ) = HubTitleExtras("Synopsis.", "2024", runtimeMinutes, null, null, voteAverage = voteAverage, genres = genres)

    @Test
    fun aCardsKeyedAnswerCarriesTheDetailsRatingOverTheLists() {
        val shown = listOf(card("Movie-5")).withDetails(mapOf("Movie-5" to read()))

        assertEquals(detailRating, shown.single().rating)
    }

    @Test
    fun aCardNotYetReadKeepsTheListsRating() {
        val shown = listOf(card("Movie-5"), card("Series-5")).withDetails(mapOf("Movie-5" to read()))

        assertEquals(listOf(detailRating, listRating), shown.map { it.rating })
    }

    @Test
    fun aCardGainsItsGenresAndRuntimeFromTheDetailsAndAFailedReadLeavesItAsItWas() {
        val shown = listOf(card("Movie-5"), card("Movie-6")).withDetails(mapOf("Movie-5" to read(), "Movie-6" to null))

        assertEquals(listOf("Action", "Thriller"), shown[0].genres)
        assertEquals(RUNTIME, shown[0].runtimeMinutes)
        assertEquals(card("Movie-6"), shown[1])
    }

    @Test
    fun aValueTheListGaveStaysAsItIs() {
        val own = card("Movie-5").copy(genres = listOf("Drama"), runtimeMinutes = 90)

        val shown = listOf(own).withDetails(mapOf("Movie-5" to read())).single()

        assertEquals(listOf("Drama"), shown.genres)
        assertEquals(90, shown.runtimeMinutes)
    }

    @Test
    fun theKeyAndSoTheFocusAndSizeOfACardDoNotChange() {
        val before = card("Movie-5")
        val after = listOf(before).withDetails(mapOf("Movie-5" to read())).single()

        assertEquals(before.key, after.key)
        assertEquals(before.posterKind, after.posterKind)
    }

    @Test
    fun aCollectionsPartsShowTheDetailsRating() {
        val state =
            TvCollectionPageState.Ready(
                collection = TvCollectionDetail(name = "Saga", parts = listOf(card("Movie-5"), card("Movie-6"))),
                noPartsMessage = "",
            )

        val shown = state.withDetails(mapOf("Movie-6" to read())) as TvCollectionPageState.Ready

        assertEquals(listOf(listRating, detailRating), shown.collection.parts.map { it.rating })
        assertEquals(listOf(emptyList(), listOf("Action", "Thriller")), shown.collection.parts.map { it.genres })
        assertEquals(listOf(null, RUNTIME), shown.collection.parts.map { it.runtimeMinutes })
    }

    @Test
    fun aPageThatIsNotReadyIsLeftAlone() {
        val collection = TvCollectionPageState.Loading

        assertEquals(collection, collection.withDetails(mapOf("Movie-5" to read())))
    }
}

private const val RUNTIME = 143
