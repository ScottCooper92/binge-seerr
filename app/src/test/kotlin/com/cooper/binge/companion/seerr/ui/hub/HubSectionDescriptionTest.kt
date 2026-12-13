package com.cooper.binge.companion.seerr.ui.hub

import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Requests row promises approving only to a viewer who can approve. */
class HubSectionDescriptionTest {
    private fun descriptionFor(permissions: SeerrPermissions) = HubSection.Requests.description(HubOverview(permissions = permissions))

    @Test
    fun `a viewer who can manage requests is told they can approve`() {
        assertEquals(R.string.hub_section_requests_desc, descriptionFor(SeerrPermissions(canManageRequests = true, canViewRequests = true)))
    }

    @Test
    fun `a viewer who can only view everyone's requests is told to track`() {
        assertEquals(R.string.hub_section_requests_desc_own, descriptionFor(SeerrPermissions(canViewRequests = true)))
    }

    @Test
    fun `a viewer who sees only their own requests is told to track`() {
        assertEquals(R.string.hub_section_requests_desc_own, descriptionFor(SeerrPermissions(canRequestMovie = true)))
    }

    @Test
    fun `the other rows keep their one description`() {
        assertEquals(R.string.hub_section_issues_desc, HubSection.Issues.description(HubOverview()))
    }
}
