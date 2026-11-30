package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.discover.SeerrTitleListRepository
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.seerr.TitleCache
import com.cooper.binge.companion.seerr.util.FakeTitleDao
import com.cooper.homelab.core.foundation.ServerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** A television hub card in the demo carries what a real server's list gives it: synopsis, backdrop and genre names. */
class DemoHubCardsTest {
    private val apis = SeerrApiFactory(logRequests = false)

    private class Media : HubMediaSource {
        override suspend fun serverUrl() = "https://demo.seerr.invalid/"

        override suspend fun recentlyAdded() = emptyList<SeerrRequestMediaDto>()

        override suspend fun recentRequests() = emptyList<SeerrRequestMediaDto>()

        override suspend fun hydrate(
            mediaType: String,
            tmdbId: Int,
        ): HydratedTitle? = null
    }

    private fun cards(tab: HubTab): List<HubCard> =
        runBlocking {
            apis.anonymous(DEMO_ORIGIN) { api ->
                val profile = SeerrServerProfile(variant = SeerrVariant.Seerr, version = ServerVersion.of(3, 2, 0))
                val cache = TitleCache(FakeTitleDao())
                val titles = SeerrTitleListRepository(api = { api }, profile = { profile }, io = Dispatchers.Unconfined, titles = cache)
                HubCardLoader(titles, Media()).load(HubRow.Popular(1, null, tab))
            }
        }

    @Test
    fun `the Movies hub's cards include ones with a synopsis, a backdrop and genres`() {
        val cards = cards(HubTab.Movies)

        assertTrue("cards: ${cards.size}", cards.isNotEmpty())
        assertTrue(cards.any { !it.overview.isNullOrBlank() })
        assertTrue(cards.any { it.backdropUrl?.endsWith(".jpg") == true })
        assertTrue(cards.any { it.genres.isNotEmpty() })
    }
}
