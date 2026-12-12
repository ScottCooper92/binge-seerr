package com.cooper.binge.companion.seerr.ui.tv

import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.ui.hub.HubOverview
import org.junit.Assert.assertEquals
import org.junit.Test

private val Discovery = listOf(TvTab.Search, TvTab.Movies, TvTab.Tv)

/**
 * Which tabs the bar offers: the discovery tabs always, Requests always, and Issues by its own rule over what the
 * server has said of the account.
 */
class TvOfferedTabsTest {
    private fun offered(
        overview: HubOverview?,
        resolved: Boolean = true,
    ) = offeredTabs(overview, resolved = resolved)

    @Test
    fun `before the server has answered every server-decided tab stands, to be hidden as pending`() {
        assertEquals(Discovery + listOf(TvTab.Requests, TvTab.Issues), offered(overview = null, resolved = false))
    }

    @Test
    fun `a server that answered without an account offers the discovery tabs and Requests`() {
        assertEquals(Discovery + TvTab.Requests, offered(overview = null))
    }

    @Test
    fun `an account the server lets see issues, on a server that has them, gets the Issues tab`() {
        val overview = HubOverview(hasIssues = true, permissions = SeerrPermissions(canViewIssues = true))

        assertEquals(Discovery + listOf(TvTab.Requests, TvTab.Issues), offered(overview))
    }

    @Test
    fun `an account the server will not let see issues gets no Issues tab`() {
        val overview = HubOverview(hasIssues = true, permissions = SeerrPermissions())

        assertEquals(Discovery + TvTab.Requests, offered(overview))
    }

    /** A lineage without issues offers no Issues tab, whatever the account may do. */
    @Test
    fun `a server without issues gets no Issues tab`() {
        val overview = HubOverview(hasIssues = false, permissions = SeerrPermissions(canViewIssues = true))

        assertEquals(Discovery + TvTab.Requests, offered(overview))
    }
}
