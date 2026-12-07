package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvCollectionDetail
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvPersonPageState
import com.binge.designsystem.tv.template.TvPersonProfile
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * One title shows one rating on every TV surface (#2964): a person's credits and a collection's parts read the title's details on focus, as
 * the hub does, and show the value its title page shows in place of the list's, which can differ.
 */
class TvDetailRatingsTest {
    private val listRating = 6.6f
    private val detailRating = 6.5f

    private fun card(
        key: String,
        rating: Float? = listRating,
    ) = TvHubItem(key = key, title = key, posterUrl = null, rating = rating)

    private val reads = mutableListOf<Pair<TitleKind, Int>>()
    private val load: LoadHubExtras = { kind, id ->
        reads += kind to id
        HubTitleExtras("Synopsis.", "2024", null, null, null, voteAverage = detailRating)
    }

    @Test
    fun aCardsKeyNamesItsKindAndTmdbIdAndAnyOtherKeyNamesNothing() {
        assertEquals(TitleKind.Movie to 12, parseTitleKey("Movie-12"))
        assertEquals(TitleKind.Series to 7, parseTitleKey("Series-7"))
        assertNull(parseTitleKey("slider-1"))
        assertNull(parseTitleKey("Movie-"))
    }

    @Test
    fun aFocusedCardReadsItsTitleAndTheDetailsRatingReplacesTheLists() =
        runTest {
            val ratings = mutableMapOf<String, Float>()

            load.forCards(ratings)(card("Movie-5"))

            assertEquals(listOf(TitleKind.Movie to 5), reads)
            assertEquals(detailRating, ratings["Movie-5"])
            assertEquals(detailRating, listOf(card("Movie-5")).withDetailRatings(ratings).single().rating)
        }

    @Test
    fun aCardNotYetReadKeepsTheListsRating() {
        val shown = listOf(card("Movie-5"), card("Series-5")).withDetailRatings(mapOf("Movie-5" to detailRating))

        assertEquals(listOf(detailRating, listRating), shown.map { it.rating })
    }

    @Test
    fun aKeyThatNamesNoTitleReadsNothing() =
        runTest {
            val ratings = mutableMapOf<String, Float>()

            val extras = load.forCards(ratings)(card("slider-1"))

            assertNull(extras)
            assertEquals(emptyList<Pair<TitleKind, Int>>(), reads)
            assertEquals(emptyMap<String, Float>(), ratings)
        }

    @Test
    fun aPersonsCreditsShowTheDetailsRating() {
        val state =
            TvPersonPageState.Ready(
                profile = TvPersonProfile(name = "Ada", portraitUrl = null, knownFor = null, biography = null),
                credits = listOf(TvHubRow("movies", "Movies", listOf(card("Movie-5")))),
                noCreditsMessage = "",
            )

        val shown = state.withDetailRatings(mapOf("Movie-5" to detailRating)) as TvPersonPageState.Ready

        val shownRow = shown.credits.single()
        val heldRow = state.credits.single()
        val shownCard = shownRow.items.single()
        val heldCard = heldRow.items.single()
        assertEquals(detailRating, shownCard.rating)
        assertEquals(listRating, heldCard.rating)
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
        val person = TvPersonPageState.Loading

        assertEquals(collection, collection.withDetailRatings(ratings))
        assertEquals(person, person.withDetailRatings(ratings))
    }
}
