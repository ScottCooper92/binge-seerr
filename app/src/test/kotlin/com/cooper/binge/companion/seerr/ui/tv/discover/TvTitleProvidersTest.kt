package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.discover.title.TitleProvider
import com.cooper.binge.companion.seerr.discover.title.TitleProviders
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.movieFixture
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private fun provider(
    id: Int,
    logo: String? = null,
) = TitleProvider(id, "Provider $id", logo)

/** Where to watch on the TV page: a tab of tiers in the server's order with the credit, none of it left in Details, and no tab where there are none. */
@RunWith(RobolectricTestRunner::class)
class TvTitleProvidersTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.app.Application>().getString(id)

    private fun view(providers: TitleProviders?): TvTitleView {
        lateinit var view: TvTitleView
        rule.setContent { view = TitlePageUiState.Ready(movieFixture().copy(providers = providers)).toTvView() }
        rule.waitForIdle()
        return view
    }

    @Test
    fun theTiersAreStreamThenBuyEachInTheServersOrder() {
        val tabs = view(TitleProviders("GB", null, streaming = listOf(provider(2), provider(1)), buy = listOf(provider(3)))).providers

        val labels = listOf(string(DiscoverR.string.title_page_watch_stream), string(DiscoverR.string.title_page_watch_buy))
        assertEquals(labels, tabs.map { it.label })
        assertEquals(listOf(2, 1), tabs[0].providers.map { it.id })
        assertEquals(listOf(3), tabs[1].providers.map { it.id })
    }

    @Test
    fun aProviderWithNoLogoPassesAnEmptyOneSoTheTileDrawsItsName() {
        val listed = listOf(provider(1, "https://image.test/1.png"), provider(2))
        val tab = view(TitleProviders("GB", null, listed, emptyList())).providers.single()

        assertEquals(listOf("https://image.test/1.png", ""), tab.providers.map { it.logoUrl })
        assertEquals(listOf("Provider 1", "Provider 2"), tab.providers.map { it.name })
    }

    @Test
    fun aProviderTheServerListsTwiceInATierIsOneTile() {
        val tab = view(TitleProviders("GB", null, listOf(provider(1), provider(1), provider(2)), emptyList())).providers.single()

        assertEquals(listOf(1, 2), tab.providers.map { it.id })
    }

    @Test
    fun aKindWithNoProvidersIsLeftOut() {
        val tabs = view(TitleProviders("GB", null, emptyList(), listOf(provider(3)))).providers

        assertEquals(listOf(string(DiscoverR.string.title_page_watch_buy)), tabs.map { it.label })
    }

    @Test
    fun theCreditNamesJustWatchAndTravelsWithTheProviders() {
        val view = view(TitleProviders("GB", null, listOf(provider(1)), emptyList()))

        assertEquals(string(DiscoverR.string.title_page_justwatch), view.providersCredit)
    }

    @Test
    fun nothingOfItRemainsInTheDetailsFacts() {
        val view = view(TitleProviders("GB", null, listOf(provider(1)), listOf(provider(2))))
        val gone =
            setOf(
                string(DiscoverR.string.title_page_watch_stream),
                string(DiscoverR.string.title_page_watch_buy),
                string(DiscoverR.string.title_page_where_to_watch),
            )

        assertTrue(view.info.none { it.label in gone })
    }

    @Test
    fun aTitleTheServerKnowsNoProvidersOfHasNoTabAndNoCredit() {
        val view = view(null)

        assertTrue(view.providers.isEmpty())
        assertNull(view.providersCredit)
    }

    @Test
    fun anEmptyListOfProvidersHasNoTabAndNoCredit() {
        val view = view(TitleProviders("GB", null, emptyList(), emptyList()))

        assertTrue(view.providers.isEmpty())
        assertNull(view.providersCredit)
    }
}
