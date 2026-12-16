package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.binge.designsystem.tv.component.TvInfoGroup
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.title.TitleCollection
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.discover.title.TitleGenre
import com.cooper.binge.companion.seerr.discover.title.TitleKeyword
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.discover.title.TitleRequest
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.ui.discover.title.seriesFixture
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val CRITICS = 91
private const val AUDIENCE = 84
private const val IMDB = 8.1
private const val RELATED_MOVIE_ID = 2
private const val RELATED_PERSON_ID = 3
private const val STUDIO_ID = 10
private const val DIRECTOR_ID = 20
private const val KEYWORD_ID = 30
private const val GENRE_ID = 28

private fun related(
    kind: TitleKind,
    id: Int,
) = TitleResult(kind, id, "Related $id", "2003", null, null, null, null, TitleAvailability.None, null)

private fun extras(
    ratings: TitleRatings? = null,
    recommendations: List<TitleResult> = emptyList(),
) = TitleExtras(ratings, recommendations, emptyList())

/**
 * The TV title page's view of a film and a show: the request's label and whether it asks about 4K, the state that stands in for it
 * where there is nothing to ask, the Details rows and More like this.
 */
@RunWith(RobolectricTestRunner::class)
class TvTitleViewTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.app.Application>().getString(id)

    /** Every state, composed once in one setContent: a test rule takes content only once. */
    private fun movieViews(vararg states: TitlePageUiState.Ready): List<TvTitleView> {
        var views = emptyList<TvTitleView>()
        rule.setContent { views = states.map { it.toTvView() } }
        rule.waitForIdle()
        return views
    }

    private fun seriesViews(vararg states: SeriesPageUiState.Ready): List<TvTitleView> {
        var views = emptyList<TvTitleView>()
        rule.setContent { views = states.map { it.toTvView() } }
        rule.waitForIdle()
        return views
    }

    private fun movieViewsWith(
        links: TvDetailLinks,
        vararg states: TitlePageUiState.Ready,
    ): List<TvTitleView> {
        var views = emptyList<TvTitleView>()
        rule.setContent { views = states.map { it.toTvView(links) } }
        rule.waitForIdle()
        return views
    }

    private fun fact(
        view: TvTitleView,
        label: Int,
    ): TvInfoGroup? = view.info.firstOrNull { it.label == string(label) }

    private fun movieView(state: TitlePageUiState.Ready) = movieViews(state).single()

    @Test
    fun aFilmThatMayBeRequestedAsksForTheStandardVersion() {
        val view = movieView(TitlePageUiState.Ready(movieFixture()))
        assertEquals(string(DiscoverR.string.request_sheet_submit), view.request?.label)
        assertFalse(view.request!!.fourK)
        assertNull(view.status)
    }

    @Test
    fun aFilmOnlyOpenInFourKAsksForFourK() {
        val standard = VersionState(TitleAvailability.Available, mayRequest = false)
        val fourK = VersionState(TitleAvailability.None, mayRequest = true)
        val view = movieView(TitlePageUiState.Ready(movieFixture(standard = standard, fourK = fourK)))
        assertEquals(string(DiscoverR.string.request_sheet_submit_4k), view.request?.label)
        assertTrue(view.request!!.fourK)
    }

    @Test
    fun aFailedStandardRequestWithFourKOpenKeepsTheRequestAndAddsAFailedStatus() {
        val standard = VersionState(TitleAvailability.Pending, mayRequest = false)
        val fourK = VersionState(TitleAvailability.None, mayRequest = true)
        val movie =
            movieFixture(standard = standard, fourK = fourK)
                .copy(requests = listOf(TitleRequest(7, false, SeerrRequestStatusCode.Failed, 5)))
        val view = movieView(TitlePageUiState.Ready(movie))
        assertEquals(string(DiscoverR.string.request_sheet_submit_4k), view.request?.label)
        assertNull(view.status)
        assertEquals(string(UiR.string.request_state_failed), view.requestStatus?.label)
    }

    @Test
    fun aProcessingRequestWithFourKOpenSaysWhereTheTitleStands() {
        val standard = VersionState(TitleAvailability.Processing, mayRequest = false)
        val fourK = VersionState(TitleAvailability.None, mayRequest = true)
        val movie =
            movieFixture(standard = standard, fourK = fourK)
                .copy(requests = listOf(TitleRequest(7, false, SeerrRequestStatusCode.Approved, 5)))
        assertEquals(string(DiscoverR.string.hubs_card_processing), movieView(TitlePageUiState.Ready(movie)).requestStatus?.label)
    }

    private fun failed() = listOf(TitleRequest(7, false, SeerrRequestStatusCode.Failed, 5))

    private val processing = VersionState(TitleAvailability.Processing, mayRequest = false)
    private val fourKOpen = VersionState(TitleAvailability.None, mayRequest = true)

    @Test
    fun aFilmWithAFailedRequestSaysFailedOnTheButtonAndInTheDetailsLine() {
        val view = movieView(TitlePageUiState.Ready(movieFixture(standard = processing, fourK = fourKOpen).copy(requests = failed())))
        assertEquals(string(UiR.string.request_state_failed), view.requestStatus?.label)
        assertEquals(string(UiR.string.request_state_failed), view.detail.facts.first())
    }

    @Test
    fun aShowWithAFailedRequestSaysFailedOnTheButtonAndInTheDetailsLine() {
        val view =
            seriesViews(
                SeriesPageUiState.Ready(seriesFixture(standard = processing, fourK = fourKOpen).copy(requests = failed())),
            ).single()
        assertEquals(string(UiR.string.request_state_failed), view.requestStatus?.label)
        assertEquals(string(UiR.string.request_state_failed), view.detail.facts.first())
    }

    @Test
    fun aProcessingTitleWithNoFailedRequestStillSaysProcessingInTheDetailsLine() {
        val movie =
            movieFixture(standard = processing, fourK = fourKOpen)
                .copy(requests = listOf(TitleRequest(7, false, SeerrRequestStatusCode.Approved, 5)))
        assertEquals(string(DiscoverR.string.hubs_card_processing), movieView(TitlePageUiState.Ready(movie)).detail.facts.first())
    }

    @Test
    fun anAvailableTitleStillSaysAvailableInTheDetailsLine() {
        val available = VersionState(TitleAvailability.Available, mayRequest = false)
        val view = movieView(TitlePageUiState.Ready(movieFixture(standard = available)))
        assertEquals(string(DiscoverR.string.hubs_card_available), view.detail.facts.first())
    }

    @Test
    fun aTitleWithNothingOnFileHasNoSecondStatus() {
        assertNull(movieView(TitlePageUiState.Ready(movieFixture())).requestStatus)
    }

    @Test
    fun aTitleWithNothingLeftToAskForHasNoSecondStatus() {
        val none = VersionState(TitleAvailability.Pending, mayRequest = false)
        val requested =
            movieFixture(standard = none).copy(requests = listOf(TitleRequest(7, false, SeerrRequestStatusCode.Failed, 5)))
        val view = movieView(TitlePageUiState.Ready(requested))
        assertNull(view.request)
        assertNull(view.requestStatus)
        assertEquals(string(DiscoverR.string.hubs_card_requested), view.status?.label)
    }

    @Test
    fun anAccountThatMayNotRequestGetsAStateThatSaysSo() {
        val view = movieView(TitlePageUiState.Ready(movieFixture().copy(canRequest = false)))
        assertNull(view.request)
        assertEquals(string(DiscoverR.string.title_page_cannot_request), view.status?.label)
    }

    @Test
    fun aTitleWithNothingLeftToRequestKeepsTheRequestStateWordsForAnAccountThatMay() {
        val none = VersionState(TitleAvailability.None, mayRequest = false)
        val view = movieView(TitlePageUiState.Ready(movieFixture(standard = none)))
        assertNull(view.request)
        assertEquals(string(DiscoverR.string.title_page_request), view.status?.label)
    }

    @Test
    fun aShowAsksTheSameWayAndSaysSoWhenTheAccountMayNot() {
        val (asks, barred) =
            seriesViews(SeriesPageUiState.Ready(seriesFixture()), SeriesPageUiState.Ready(seriesFixture().copy(canRequest = false)))
        assertEquals(string(DiscoverR.string.request_sheet_submit), asks.request?.label)
        assertNull(barred.request)
        assertEquals(string(DiscoverR.string.title_page_cannot_request), barred.status?.label)
    }

    @Test
    fun theScoresAreTheOnesTheServerGaveAndNoneItDidNot() {
        val (all, some, none, absent) =
            movieViews(
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(CRITICS, AUDIENCE, IMDB))),
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(null, AUDIENCE, null))),
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(null, null, null))),
                TitlePageUiState.Ready(movieFixture(), extras(ratings = null)),
            )
        assertEquals(3, all.scores.size)
        assertEquals(1, some.scores.size)
        assertTrue(none.scores.isEmpty())
        assertTrue(absent.scores.isEmpty())
    }

    @Test
    fun aFilmsHeroCarriesTheSameScoresAsTheDetailsHeader() {
        val movie = movieView(TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(CRITICS, AUDIENCE, IMDB))))

        assertEquals(movie.scores, movie.detail.scores)
        assertEquals(3, movie.detail.scores.size)
    }

    @Test
    fun aShowsHeroCarriesTheSameScoresAsTheDetailsHeader() {
        val series = seriesViews(SeriesPageUiState.Ready(seriesFixture(), extras(TitleRatings(CRITICS, null, IMDB)))).single()

        assertEquals(series.scores, series.detail.scores)
        assertEquals(2, series.detail.scores.size)
    }

    @Test
    fun aTitleWithNoScoresLeavesTheMetaLineAsItWas() {
        assertTrue(movieView(TitlePageUiState.Ready(movieFixture(), extras(ratings = null))).detail.scores.isEmpty())
    }

    @Test
    fun aShowHasItsScoresToo_andTheFactsHoldNoRatingLine() {
        val view = seriesViews(SeriesPageUiState.Ready(seriesFixture(), extras(TitleRatings(CRITICS, null, IMDB)))).single()
        assertEquals(2, view.scores.size)
        assertNull(fact(view, DiscoverR.string.title_page_stat_rating))
    }

    @Test
    fun theDetailsTabHasNoBlankRows() {
        val view = movieView(TitlePageUiState.Ready(movieFixture()))
        assertTrue(view.info.isNotEmpty())
        assertTrue(view.info.none { it.value.isBlank() })
    }

    @Test
    fun moreLikeThisLeavesOutAKindWithNoTvPage() {
        val recommendations = listOf(related(TitleKind.Movie, RELATED_MOVIE_ID), related(TitleKind.Person, RELATED_PERSON_ID))
        val view = movieView(TitlePageUiState.Ready(movieFixture(), extras(recommendations = recommendations)))
        assertEquals(listOf(RELATED_MOVIE_ID), view.similar.map { it.tmdbId })
    }

    @Test
    fun theFactsAreAllPlainTextWithNoLinkAndHoldNoStudios() {
        val movie =
            movieFixture().copy(
                studios = listOf(TitleCompany(STUDIO_ID, "Studio One"), TitleCompany(STUDIO_ID + 1, "Studio Two")),
                keyCrew = listOf(TitlePerson(DIRECTOR_ID, "Dana Director", "Director", null)),
                companiesOpen = true,
            )
        val links = TvDetailLinks(onOpenKeyword = {}, onOpenGenre = {}, onOpenCompany = {})
        val view = movieViewsWith(links, TitlePageUiState.Ready(movie)).single()

        assertEquals("Dana Director", fact(view, DiscoverR.string.title_page_fact_director)?.value)
        assertNull(fact(view, DiscoverR.string.title_page_fact_studios))
        assertTrue(view.info.all { it.onClick == null })
    }

    @Test
    fun aFilmsStudiosAreTilesThatOpenTheirGridWhereTheServerCanListThem() {
        var opened: TitleCompany? = null
        val studios = listOf(TitleCompany(STUDIO_ID, "Studio One"), TitleCompany(STUDIO_ID + 1, "Studio Two"))
        val links = TvDetailLinks(onOpenCompany = { opened = it })
        val (browsable, plain) =
            movieViewsWith(
                links,
                TitlePageUiState.Ready(movieFixture().copy(studios = studios, companiesOpen = true)),
                TitlePageUiState.Ready(movieFixture().copy(studios = studios, companiesOpen = false)),
            )

        assertEquals(listOf("Studio One", "Studio Two"), browsable.studios.map { it.company.name })
        val last = browsable.studios.last()
        last.onClick!!.invoke()
        assertEquals(STUDIO_ID + 1, opened?.id)
        assertTrue(plain.studios.all { it.onClick == null })
    }

    @Test
    fun aFilmWithNoStudiosHasNoStudiosTab() {
        assertTrue(movieView(TitlePageUiState.Ready(movieFixture().copy(studios = emptyList()))).studios.isEmpty())
    }

    @Test
    fun aShowsNetworksComeFirstAndOpenAndItsCompaniesFollowWithoutOpeningOrRepeatingANetwork() {
        val networks = listOf(TitleCompany(49, "HBO"), TitleCompany(2, "Showtime"))
        val companies = listOf(TitleCompany(3268, "hbo"), TitleCompany(7, "Some Production Co"))

        val tiles = studioTiles(networks, companies) { }

        assertEquals(listOf("HBO", "Showtime", "Some Production Co"), tiles.map { it.company.name })
        assertEquals(listOf(true, true, false), tiles.map { it.onClick != null })
    }

    @Test
    fun keywordsAreChipsThatOpenOnlyWhereTheServerCanBrowseThem() {
        var opened: TitleKeyword? = null
        val keywords = listOf(TitleKeyword(KEYWORD_ID, "cyberpunk"), TitleKeyword(KEYWORD_ID + 1, "dystopia"))
        val links = TvDetailLinks(onOpenKeyword = { opened = it })
        val (browsable, text) =
            movieViewsWith(
                links,
                TitlePageUiState.Ready(movieFixture().copy(keywords = keywords, keywordsOpen = true)),
                TitlePageUiState.Ready(movieFixture().copy(keywords = keywords, keywordsOpen = false)),
            )

        assertEquals(listOf("cyberpunk", "dystopia"), browsable.keywords.map { it.label })
        val last = browsable.keywords.last()
        last.onClick!!.invoke()
        assertEquals(KEYWORD_ID + 1, opened?.id)
        assertEquals(listOf("cyberpunk", "dystopia"), text.keywords.map { it.label })
        assertTrue(text.keywords.all { it.onClick == null })
        assertTrue(browsable.info.none { it.label == string(DiscoverR.string.title_page_keywords) })
    }

    @Test
    fun genresAreChipsThatOpenTheirGridWithTheirName() {
        var opened: TitleGenre? = null
        val genres = listOf(TitleGenre(GENRE_ID, "Action"), TitleGenre(GENRE_ID + 1, "Drama"))
        val links = TvDetailLinks(onOpenGenre = { opened = it })
        val view = movieViewsWith(links, TitlePageUiState.Ready(movieFixture().copy(genreTags = genres))).single()

        assertEquals(listOf("Action", "Drama"), view.genres.map { it.label })
        val first = view.genres.first()
        first.onClick!!.invoke()
        assertEquals(TitleGenre(GENRE_ID, "Action"), opened)
    }

    @Test
    fun aShowHasGenreAndKeywordChipsToo() {
        val series =
            seriesFixture().copy(
                genreTags = listOf(TitleGenre(GENRE_ID, "Drama")),
                keywords = listOf(TitleKeyword(KEYWORD_ID, "heist")),
            )
        val view = seriesViews(SeriesPageUiState.Ready(series)).single()

        assertEquals(listOf("Drama"), view.genres.map { it.label })
        assertEquals(listOf("heist"), view.keywords.map { it.label })
    }

    @Test
    fun theGridAGenreOrKeywordChipOpensCarriesItsName() {
        val opened = mutableListOf<DiscoverGridRoute>()
        val links = tvDetailLinks(TitleKind.Movie, opened::add)

        links.onOpenGenre!!(TitleGenre(GENRE_ID, "Action"))
        links.onOpenKeyword!!(TitleKeyword(KEYWORD_ID, "heist"))

        assertEquals(
            listOf(
                DiscoverGridRoute(TitleKind.Movie, GridPreset.Genre(GENRE_ID), "Action"),
                DiscoverGridRoute(TitleKind.Movie, GridPreset.Keyword(KEYWORD_ID), "heist"),
            ),
            opened,
        )
    }

    @Test
    fun theCollectionRowCountsTheWholeCollectionThoughItDrawsOnlyTheOtherFilms() {
        val others = listOf(related(TitleKind.Movie, RELATED_MOVIE_ID), related(TitleKind.Movie, RELATED_MOVIE_ID + 1))
        val movie = movieFixture().copy(collection = TitleCollection(2344, "The Collection", null))
        val state = TitlePageUiState.Ready(movie, collectionParts = others, collectionSize = others.size + 1)

        val collection = movieView(state).collection

        assertEquals(others.size, collection?.parts?.size)
        assertEquals(others.size + 1, collection?.total)
    }
}
