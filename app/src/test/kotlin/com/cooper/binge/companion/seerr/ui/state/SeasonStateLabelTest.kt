package com.cooper.binge.companion.seerr.ui.state

import com.cooper.binge.companion.seerr.core.ui.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.SeasonState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A requested season reads the request's own status as a request status, and the season's media status as a media status (#3316). */
class SeasonStateLabelTest {
    private fun season(
        request: SeerrRequestStatusCode? = null,
        media: SeerrMediaStatusCode? = null,
        download: DownloadActivity = DownloadActivity.Untracked,
    ) = SeasonState(1, "Season 1", 10, media, download, request)

    @Test
    fun `each request status reads as itself, the approved one as Approved`() {
        assertEquals(R.string.request_state_pending, season(SeerrRequestStatusCode.Pending).stateLabel()?.labelRes)
        assertEquals(R.string.request_state_approved, season(SeerrRequestStatusCode.Approved).stateLabel()?.labelRes)
        assertEquals(R.string.request_state_declined, season(SeerrRequestStatusCode.Declined).stateLabel()?.labelRes)
        assertEquals(R.string.request_state_failed, season(SeerrRequestStatusCode.Failed).stateLabel()?.labelRes)
        assertEquals(R.string.request_state_completed, season(SeerrRequestStatusCode.Completed).stateLabel()?.labelRes)
    }

    @Test
    fun `an approved season that is downloading says Downloading`() {
        val label = season(SeerrRequestStatusCode.Approved, download = DownloadActivity.Downloading).stateLabel()

        assertEquals(R.string.media_state_downloading, label?.labelRes)
    }

    @Test
    fun `a season the media lists as available reads Available though its request says approved`() {
        val label = season(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Available).stateLabel()

        assertEquals(R.string.media_state_available, label?.labelRes)
    }

    @Test
    fun `a media status of unknown stands aside for the request's`() {
        assertEquals(
            R.string.request_state_approved,
            season(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Unknown).stateLabel()?.labelRes,
        )
    }

    @Test
    fun `a season with neither has no label`() {
        assertNull(season().stateLabel())
    }
}
