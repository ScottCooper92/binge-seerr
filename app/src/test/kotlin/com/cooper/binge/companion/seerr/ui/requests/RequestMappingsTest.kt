package com.cooper.binge.companion.seerr.ui.requests

import com.binge.designsystem.component.MediaTypeTagType
import com.cooper.binge.companion.seerr.seerr.SeerrDownloadStatusDto
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.state.DownloadActivity
import com.cooper.binge.companion.seerr.ui.state.RequestStateTone
import com.cooper.binge.companion.seerr.util.requestItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val ADMIN = 2
private const val REQUEST = 32
private const val MANAGE_BLOCKLIST = 1 shl 28

class RequestMappingsTest {
    private fun item(
        status: SeerrRequestStatusCode? = null,
        mediaStatus: SeerrMediaStatusCode? = null,
        download: RequestDownload? = null,
    ) = requestItem(
        title = null,
        year = null,
        requestedBy = null,
        requestedById = null,
        status = status,
        mediaStatus = mediaStatus,
        download = download,
    )

    @Test
    fun `the Mark as sheet draws each state with the glyph its status chip draws`() {
        val approved = SeerrRequestStatusCode.Approved
        assertEquals(MediaStatusChoice.Available.icon(), item(approved, SeerrMediaStatusCode.Available).statusChip().icon)
        assertEquals(MediaStatusChoice.PartiallyAvailable.icon(), item(approved, SeerrMediaStatusCode.PartiallyAvailable).statusChip().icon)
        assertEquals(MediaStatusChoice.Pending.icon(), item(SeerrRequestStatusCode(1)).statusChip().icon)
    }

    @Test
    fun `the row's chip is the decision, then the media outcome, then the bare approval state`() {
        assertEquals(
            RequestRowChip(UiR.string.request_state_declined, RequestStateTone.Declined, StatusGlyphs.Declined),
            item(SeerrRequestStatusCode.Declined).statusChip(),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_failed, RequestStateTone.Declined, StatusGlyphs.Failed),
            item(SeerrRequestStatusCode.Failed).statusChip(),
        )
        assertEquals(
            RequestRowChip(UiR.string.media_state_available, RequestStateTone.Success, StatusGlyphs.Available),
            item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Available).statusChip(),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Success, StatusGlyphs.Approved),
            item(SeerrRequestStatusCode.Completed).statusChip(),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_pending, RequestStateTone.Pending, StatusGlyphs.Pending),
            item(SeerrRequestStatusCode(1)).statusChip(),
        )
    }

    @Test
    fun `every mediaStatus value against an approved request, independent of download`() {
        val activeDownload = RequestDownload(fraction = 0.5f, etaMinutes = 3, downloading = true)

        fun approved(
            mediaStatus: SeerrMediaStatusCode?,
            download: RequestDownload? = null,
        ) = item(SeerrRequestStatusCode.Approved, mediaStatus, download).statusChip()

        // Only a still-null or genuinely-unrecognised mediaStatus falls back to the bare "Approved" chip.
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Success, StatusGlyphs.Approved),
            approved(mediaStatus = null),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Success, StatusGlyphs.Approved),
            approved(SeerrMediaStatusCode.Unknown),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Success, StatusGlyphs.Approved),
            approved(null, activeDownload),
        )

        assertEquals(
            RequestRowChip(UiR.string.request_state_pending, RequestStateTone.Pending, StatusGlyphs.Pending),
            approved(SeerrMediaStatusCode.Pending),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Pending, StatusGlyphs.Approved),
            approved(SeerrMediaStatusCode.Processing),
        )
        assertEquals(
            RequestRowChip(UiR.string.media_state_partially_available, RequestStateTone.Success, StatusGlyphs.PartiallyAvailable),
            approved(SeerrMediaStatusCode.PartiallyAvailable),
        )
        assertEquals(
            RequestRowChip(UiR.string.media_state_available, RequestStateTone.Success, StatusGlyphs.Available),
            approved(SeerrMediaStatusCode.Available),
        )
        assertEquals(
            RequestRowChip(UiR.string.media_state_blocklisted, RequestStateTone.Blocked, StatusGlyphs.Blocked),
            approved(SeerrMediaStatusCode.Blocklisted),
        )
        assertEquals(
            RequestRowChip(UiR.string.media_state_deleted, RequestStateTone.Blocked, StatusGlyphs.Blocked),
            approved(SeerrMediaStatusCode.Deleted),
        )

        // download never overrides a media outcome that isn't Processing.
        assertEquals(
            RequestRowChip(UiR.string.media_state_blocklisted, RequestStateTone.Blocked, StatusGlyphs.Blocked),
            approved(SeerrMediaStatusCode.Blocklisted, activeDownload),
        )
    }

    @Test
    fun `download refines a Processing chip rather than standing in for mediaStatus`() {
        val activeDownload = RequestDownload(fraction = 0.5f, etaMinutes = 3, downloading = true)
        val queuedDownload = RequestDownload(fraction = 0f, etaMinutes = null, downloading = false)

        assertEquals(
            RequestRowChip(UiR.string.media_state_downloading, RequestStateTone.Active, StatusGlyphs.Processing),
            item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Processing, activeDownload).statusChip(),
        )
        assertEquals(
            RequestRowChip(UiR.string.request_state_queued, RequestStateTone.Pending, StatusGlyphs.Queued),
            item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Processing, queuedDownload).statusChip(),
        )
        // Processing with nothing in a queue known to be tracked: files deleted, or never grabbed (#1719).
        val tracked = item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Processing).copy(queueTracked = true)
        assertEquals(
            RequestRowChip(UiR.string.media_state_not_downloading, RequestStateTone.Pending, StatusGlyphs.Approved),
            tracked.statusChip(),
        )
        assertTrue(tracked.isProcessingWithoutDownload)
        // The same title where the queue may not be tracked says nothing about downloads, and gives no advice (#1733).
        val untracked = item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Processing)
        assertEquals(
            RequestRowChip(UiR.string.request_state_approved, RequestStateTone.Pending, StatusGlyphs.Approved),
            untracked.statusChip(),
        )
        assertFalse(untracked.isProcessingWithoutDownload)
        assertFalse(item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Processing, queuedDownload).isProcessingWithoutDownload)
        assertFalse(item(SeerrRequestStatusCode.Approved, SeerrMediaStatusCode.Available).isProcessingWithoutDownload)
    }

    @Test
    fun `a version's queue reads as nothing, queued or downloading`() {
        assertEquals(DownloadActivity.None, emptyList<SeerrDownloadStatusDto>().downloadActivity(queueTracked = true))
        assertEquals(DownloadActivity.Untracked, emptyList<SeerrDownloadStatusDto>().downloadActivity())
        assertEquals(
            DownloadActivity.Queued,
            listOf(SeerrDownloadStatusDto(size = 10.0, sizeLeft = 10.0, status = "queued")).downloadActivity(),
        )
        assertEquals(
            DownloadActivity.Downloading,
            listOf(SeerrDownloadStatusDto(size = 10.0, sizeLeft = 4.0, status = "downloading")).downloadActivity(),
        )
        assertEquals(DownloadActivity.Untracked, item().downloadActivity())
        assertEquals(DownloadActivity.None, item().copy(queueTracked = true).downloadActivity())
    }

    @Test
    fun `each request media type maps to its own design-system tag type`() {
        assertEquals(MediaTypeTagType.Movie, RequestMediaType.Movie.toTagType())
        assertEquals(MediaTypeTagType.Tv, RequestMediaType.Tv.toTagType())
    }

    @Test
    fun `only the filters with a server bucket carry a count`() {
        val counts = RequestCounts(total = 10, pending = 2, approved = 5, processing = 1, available = 4)

        assertEquals(10, counts.countFor(RequestFilter.All))
        assertEquals(2, counts.countFor(RequestFilter.Pending))
        assertEquals(1, counts.countFor(RequestFilter.Processing))
        assertNull(counts.countFor(RequestFilter.Failed))
        assertNull(counts.countFor(RequestFilter.Unavailable))
    }

    @Test
    fun `a moderator may decide a pending request and retry a failed one, while a requester may only remove their own pending one`() {
        val moderator = ModerationScope(SeerrPermissions.fromBits(ADMIN), currentUserId = 1, hasBlocklist = true)
        val requester = ModerationScope(SeerrPermissions.fromBits(REQUEST), currentUserId = 7, hasBlocklist = true)
        val pending = item(SeerrRequestStatusCode(1)).copy(requestedById = 7)
        val failed = item(SeerrRequestStatusCode.Failed).copy(requestedById = 7)

        assertEquals(
            RequestActions(canApprove = true, canDecline = true, canRetry = false, canRemove = true, canBlock = true),
            pending.actions(moderator),
        )
        assertEquals(
            RequestActions(canApprove = false, canDecline = false, canRetry = true, canRemove = true, canBlock = true),
            failed.actions(moderator),
        )
        assertEquals(RequestActions(canRemove = true), pending.actions(requester))
        assertFalse(failed.actions(requester).any)
        assertFalse(pending.copy(requestedById = 8).actions(requester).any)
    }

    @Test
    fun `a row offers review only for a pending request the viewer may approve`() {
        val moderator = ModerationScope(SeerrPermissions.fromBits(ADMIN), currentUserId = 1, hasBlocklist = true)
        val requester = ModerationScope(SeerrPermissions.fromBits(REQUEST), currentUserId = 7, hasBlocklist = true)
        val pending = item(SeerrRequestStatusCode(1)).copy(requestedById = 7)

        assertTrue(pending.reviewable(moderator))
        assertFalse(pending.copy(requestedById = 8).reviewable(requester))
        assertFalse(item(SeerrRequestStatusCode.Approved).reviewable(moderator))
        assertFalse(item(SeerrRequestStatusCode.Declined).reviewable(moderator))
        assertFalse(item(SeerrRequestStatusCode.Failed).reviewable(moderator))
        assertFalse(item(SeerrRequestStatusCode.Failed).reviewable(requester))
    }

    @Test
    fun `blocking needs the lineage's blocklist and the permission, and never a title already blocked`() {
        val blocker = ModerationScope(SeerrPermissions.fromBits(REQUEST or MANAGE_BLOCKLIST), currentUserId = 7, hasBlocklist = true)
        val pending = item(SeerrRequestStatusCode(1)).copy(requestedById = 7)

        assertTrue(pending.actions(blocker).canBlock)
        assertFalse(pending.actions(blocker.copy(hasBlocklist = false)).canBlock)
        assertFalse(pending.copy(mediaStatus = SeerrMediaStatusCode.Blocklisted).actions(blocker).canBlock)
        assertFalse(pending.actions(ModerationScope(SeerrPermissions.fromBits(ADMIN), 1, hasBlocklist = false)).canBlock)
    }

    @Test
    fun `an empty All list says the server has none for a viewer who sees every request`() {
        assertEquals(AdminR.string.requests_empty_all, RequestFilter.All.emptyMessageRes(seesEveryonesRequests = true))
        assertEquals(AdminR.string.requests_empty_all, RequestFilter.All.emptyMessageRes())
    }

    @Test
    fun `an empty All list says you have made none for a viewer whose list is their own`() {
        assertEquals(UiR.string.requests_empty_own, RequestFilter.All.emptyMessageRes(seesEveryonesRequests = false))
    }

    @Test
    fun `a status filter keeps its own wording whoever the viewer is`() {
        assertEquals(AdminR.string.requests_empty_pending, RequestFilter.Pending.emptyMessageRes(seesEveryonesRequests = false))
    }
}
