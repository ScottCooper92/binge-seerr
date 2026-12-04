package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.binge.designsystem.tv.component.TvInfoGroup
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.discover.title.TitleKeyword
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.discover.title.VersionState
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
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val CRITICS = 91
private const val AUDIENCE = 84
private const val IMDB = 8.1
private const val RELATED_MOVIE_ID = 2
private const val RELATED_PERSON_ID = 3
private const val STUDIO_ID = 10
private const val DIRECTOR_ID = 20
private const val KEYWORD_ID = 30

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

    /** The groups of one fact: the one that carries its label, and the label-less groups of its run that follow. */
    private fun groups(
        view: TvTitleView,
        label: Int,
    ): List<TvInfoGroup> {
        val start = view.info.indexOfFirst { it.label == string(label) }
        if (start < 0) return emptyList()
        val rest = view.info.drop(start + 1).takeWhile { it.label.isEmpty() }
        return listOf(view.info[start]) + rest
    }

    private fun movieView(state: TitlePageUiState.Ready) = movieViews(state).single()

    private fun ratingRow(view: TvTitleView) = view.info.firstOrNull { it.label == string(DiscoverR.string.title_page_stat_rating) }

    private fun scoreCount(row: TvInfoGroup) = row.value.split(string(DiscoverR.string.series_season_separator)).size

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
    fun theRatingRowListsEveryScoreTheServerGaveAndNoneItDidNot() {
        val (all, some, none, absent) =
            movieViews(
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(CRITICS, AUDIENCE, IMDB))),
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(null, AUDIENCE, null))),
                TitlePageUiState.Ready(movieFixture(), extras(TitleRatings(null, null, null))),
                TitlePageUiState.Ready(movieFixture(), extras(ratings = null)),
            )
        assertEquals(3, scoreCount(ratingRow(all)!!))
        assertEquals(1, scoreCount(ratingRow(some)!!))
        assertNull(ratingRow(none))
        assertNull(ratingRow(absent))
    }

    @Test
    fun theRatingRowComesAfterTheServersFactsOnAShowToo() {
        val view = seriesViews(SeriesPageUiState.Ready(seriesFixture(), extras(TitleRatings(CRITICS, null, IMDB)))).single()
        assertEquals(string(DiscoverR.string.title_page_stat_rating), view.info.last().label)
        assertEquals(2, scoreCount(view.info.last()))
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
    fun aStudioAndADirectorOpenTheirPagesAndTheStatusStaysText() {
        var company: TitleCompany? = null
        var person: Int? = null
        val movie =
            movieFixture().copy(
                studios = listOf(TitleCompany(STUDIO_ID, "Studio One"), TitleCompany(STUDIO_ID + 1, "Studio Two")),
                keyCrew = listOf(TitlePerson(DIRECTOR_ID, "Dana Director", "Director", null)),
                companiesOpen = true,
            )
        val links = TvDetailLinks(onOpenCompany = { company = it }, onOpenPerson = { person = it })
        val view = movieViewsWith(links, TitlePageUiState.Ready(movie)).single()
        val studios = groups(view, DiscoverR.string.title_page_fact_studios)
        assertEquals(listOf("Studio One", "Studio Two"), studios.map { it.value })
        assertTrue(studios.all { it.onClick != null })
        studios.first().onClick!!.invoke()
        assertEquals(STUDIO_ID, company?.id)
        val director = groups(view, DiscoverR.string.title_page_fact_director).single()
        director.onClick!!.invoke()
        assertEquals(DIRECTOR_ID, person)
        assertNull(groups(view, DiscoverR.string.title_page_fact_status).single().onClick)
    }

    @Test
    fun keywordsOpenOneByOneOnlyWhereTheServerCanBrowseThem() {
        var opened: TitleKeyword? = null
        val keywords = listOf(TitleKeyword(KEYWORD_ID, "cyberpunk"), TitleKeyword(KEYWORD_ID + 1, "dystopia"))
        val links = TvDetailLinks(onOpenKeyword = { opened = it })
        val (browsable, text) =
            movieViewsWith(
                links,
                TitlePageUiState.Ready(movieFixture().copy(keywords = keywords, keywordsOpen = true)),
                TitlePageUiState.Ready(movieFixture().copy(keywords = keywords, keywordsOpen = false)),
            )
        val rows = groups(browsable, DiscoverR.string.title_page_keywords)
        assertEquals(listOf("cyberpunk", "dystopia"), rows.map { it.value })
        rows.last().onClick!!.invoke()
        assertEquals(KEYWORD_ID + 1, opened?.id)
        val line = groups(text, DiscoverR.string.title_page_keywords).single()
        assertEquals("cyberpunk, dystopia", line.value)
        assertNull(line.onClick)
    }

    @Test
    fun studiosStayTextOnAServerThatCannotBrowseByCompany() {
        val studios = listOf(TitleCompany(STUDIO_ID, "Studio One"), TitleCompany(STUDIO_ID + 1, "Studio Two"))
        val links = TvDetailLinks(onOpenCompany = { error("a studio must not open on this server") })
        val view = movieViewsWith(links, TitlePageUiState.Ready(movieFixture().copy(studios = studios, companiesOpen = false))).single()
        val row = groups(view, DiscoverR.string.title_page_fact_studios).single()
        assertEquals("Studio One, Studio Two", row.value)
        assertNull(row.onClick)
    }

    @Test
    fun aRunOfLinksDrawsItsLabelOnceOnTheFirst() {
        val studios = listOf(TitleCompany(STUDIO_ID, "Studio One"), TitleCompany(STUDIO_ID + 1, "Studio Two"))
        val keywords = listOf(TitleKeyword(KEYWORD_ID, "cyberpunk"), TitleKeyword(KEYWORD_ID + 1, "dystopia"))
        val links = TvDetailLinks(onOpenCompany = {}, onOpenKeyword = {})
        val movie = movieFixture().copy(studios = studios, companiesOpen = true, keywords = keywords, keywordsOpen = true)
        val view = movieViewsWith(links, TitlePageUiState.Ready(movie)).single()
        val studiosAt = view.info.indexOfFirst { it.value == "Studio One" }
        val keywordsAt = view.info.indexOfFirst { it.value == "cyberpunk" }
        assertEquals(string(DiscoverR.string.title_page_fact_studios), view.info[studiosAt].label)
        assertEquals("", view.info[studiosAt + 1].label)
        assertEquals(string(DiscoverR.string.title_page_keywords), view.info[keywordsAt].label)
        assertEquals("", view.info[keywordsAt + 1].label)
    }
}
