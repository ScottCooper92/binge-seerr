package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.title.TitleProvider
import com.cooper.binge.companion.seerr.discover.title.TitleProviders
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private fun provider(id: Int) = TitleProvider(id, "Provider $id", null)

/** Where to watch on the TV Details tab: the providers as plain rows in the server's order, then the credit, and nothing where there are none. */
@RunWith(RobolectricTestRunner::class)
class TvTitleProvidersTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.app.Application>().getString(id)

    private fun info(providers: TitleProviders?): List<TvInfoGroupRow> {
        lateinit var view: TvTitleView
        rule.setContent { view = TitlePageUiState.Ready(movieFixture().copy(providers = providers)).toTvView() }
        rule.waitForIdle()
        return view.info.map { TvInfoGroupRow(it.label, it.value) }
    }

    private data class TvInfoGroupRow(
        val label: String,
        val value: String,
    )

    @Test
    fun streamingAndBuyingProvidersAreRowsInTheServersOrderFollowedByTheCredit() {
        val rows = info(TitleProviders("GB", null, streaming = listOf(provider(2), provider(1)), buy = listOf(provider(3))))
        val separator = string(DiscoverR.string.series_season_separator)
        val kinds = setOf(string(DiscoverR.string.title_page_watch_stream), string(DiscoverR.string.title_page_watch_buy))
        val where = rows.filter { it.label in kinds }
        assertEquals(listOf("Provider 2${separator}Provider 1", "Provider 3"), where.map { it.value })
        assertEquals(string(DiscoverR.string.title_page_justwatch), rows.last().value)
        assertEquals(string(DiscoverR.string.title_page_where_to_watch), rows.last().label)
    }

    @Test
    fun aKindWithNoProvidersGetsNoRow() {
        val rows = info(TitleProviders("GB", null, streaming = listOf(provider(1)), buy = emptyList()))
        assertNull(rows.firstOrNull { it.label == string(DiscoverR.string.title_page_watch_buy) })
    }

    @Test
    fun aTitleTheServerKnowsNoProvidersOfAddsNothing() {
        val rows = info(null)
        assertNull(rows.firstOrNull { it.label == string(DiscoverR.string.title_page_where_to_watch) })
    }

    @Test
    fun anEmptyListOfProvidersAddsNothing() {
        val rows = info(TitleProviders("GB", null, streaming = emptyList(), buy = emptyList()))
        assertNull(rows.firstOrNull { it.label == string(DiscoverR.string.title_page_where_to_watch) })
    }
}
