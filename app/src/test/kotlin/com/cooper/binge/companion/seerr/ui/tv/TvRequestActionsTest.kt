package com.cooper.binge.companion.seerr.ui.tv

import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Approve
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Block
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Decline
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Edit
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.OpenInBinge
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.OpenInMediaServer
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Remove
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestAction.Report
import com.cooper.binge.companion.seerr.ui.tv.requests.availableRequestActions
import com.cooper.binge.companion.seerr.util.requestDetail
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which actions a request offers on TV, each through its own gate. */
class TvRequestActionsTest {
    @Test
    fun `each action is offered only through its own gate`() {
        val none = availableRequestActions(requestDetail(), canEdit = true, canOpenInMediaServer = false, canOpenInBinge = false)
        assertEquals(emptyList<TvRequestAction>(), none)

        val all =
            availableRequestActions(
                requestDetail(
                    actions = RequestActions(canApprove = true, canDecline = true, canRemove = true, canBlock = true),
                    canEdit = true,
                    canReportIssue = true,
                ),
                canEdit = true,
                canOpenInMediaServer = true,
                canOpenInBinge = true,
            )
        assertEquals(listOf(Approve, Decline, OpenInMediaServer, Edit, Report, OpenInBinge, Block, Remove), all)
    }

    @Test
    fun `an issue needs the title on the server`() {
        val actions =
            availableRequestActions(
                requestDetail(canReportIssue = true, mediaId = null),
                canEdit = false,
                canOpenInMediaServer = false,
                canOpenInBinge = false,
            )
        assertEquals(emptyList<TvRequestAction>(), actions)
    }
}
