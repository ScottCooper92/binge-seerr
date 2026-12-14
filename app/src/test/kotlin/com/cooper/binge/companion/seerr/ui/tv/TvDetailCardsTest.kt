package com.cooper.binge.companion.seerr.ui.tv

import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.ui.requests.RequestDestination
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.state.DownloadActivity
import com.cooper.binge.companion.seerr.ui.tv.requests.requestInfoGroups
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.requestDetail
import com.cooper.binge.companion.seerr.util.requestItem
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val TITLE = "Heat.1995.2160p"

/**
 * The TV detail and account cards' own rules (#1054): which facts a request page lists, a season and a download
 * with less to say.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDetailCardsTest {
    @get:Rule
    val composeTestRule = createSeerrComposeRule()

    /** A destination the server named nothing for has no server, profile or folder groups, but its tags still get theirs. */
    @Test
    fun aDestinationWithNoNamesIsDroppedAndItsTagsKept() {
        val destination = RequestDestination(serverName = null, profileName = null, rootFolder = null, tags = listOf("4k", "kids"))
        val groups = infoGroups(detail(destination))

        assertNull(groups.labelled(AdminR.string.request_server))
        assertNull(groups.labelled(AdminR.string.request_profile))
        assertNull(groups.labelled(AdminR.string.request_root_folder))
        assertEquals("4k, kids", groups.labelled(UiR.string.request_tags)?.value)
    }

    @Test
    fun aNamedDestinationGetsAGroupPerName() {
        val destination = RequestDestination(serverName = "Radarr", profileName = "Ultra-HD", rootFolder = null, tags = emptyList())
        val groups = infoGroups(detail(destination))

        assertEquals("Radarr", groups.labelled(AdminR.string.request_server)?.value)
        assertEquals("Ultra-HD", groups.labelled(AdminR.string.request_profile)?.value)
        assertNull(groups.labelled(AdminR.string.request_root_folder))
        assertNull(groups.labelled(UiR.string.request_tags))
    }

    /** Each version the server keeps reads as its own group, and a version it has no status for is left out. */
    @Test
    fun eachVersionTheServerKeepsGetsItsStatus() {
        val media =
            MediaRecord(
                mediaId = 9,
                isTv = false,
                instances =
                    listOf(
                        instance(is4k = false, status = SeerrMediaStatusCode.Available),
                        instance(is4k = true, status = null),
                    ),
                canSetStatus = false,
                canClearData = false,
                canDeleteFiles = false,
            )
        val groups = infoGroups(requestDetail(media = media))

        assertEquals(string(UiR.string.media_state_available), groups.labelled(AdminR.string.media_instance_standard)?.value)
        assertNull(groups.labelled(UiR.string.settings_service_4k))
    }

    /** A processing version reads Downloading only while its queue transfers (#1719). */
    @Test
    fun aProcessingVersionWithNothingQueuedIsNotDownloading() {
        val media =
            MediaRecord(
                mediaId = 9,
                isTv = false,
                instances =
                    listOf(
                        instance(is4k = false, status = SeerrMediaStatusCode.Processing).copy(download = DownloadActivity.None),
                        instance(is4k = true, status = SeerrMediaStatusCode.Processing).copy(download = DownloadActivity.Downloading),
                    ),
                canSetStatus = false,
                canClearData = false,
                canDeleteFiles = false,
            )
        val groups = infoGroups(requestDetail(media = media))

        assertEquals(string(UiR.string.media_state_not_downloading), groups.labelled(AdminR.string.media_instance_standard)?.value)
        assertEquals(string(UiR.string.media_state_downloading), groups.labelled(UiR.string.settings_service_4k)?.value)
    }

    @Test
    fun aFailedRequestSaysFailedForItsOwnVersionAndTheTitleSaysTheRestOfItsVersions() {
        val media =
            MediaRecord(
                mediaId = 9,
                isTv = false,
                instances =
                    listOf(
                        instance(is4k = false, status = SeerrMediaStatusCode.Available),
                        instance(is4k = true, status = SeerrMediaStatusCode.Processing),
                    ),
                canSetStatus = false,
                canClearData = false,
                canDeleteFiles = false,
            )
        val item = requestItem(status = SeerrRequestStatusCode.Failed, is4k = true)
        val groups = infoGroups(requestDetail(item = item, media = media))

        assertEquals(string(UiR.string.request_state_failed), groups.labelled(UiR.string.settings_service_4k)?.value)
        assertEquals(string(UiR.string.request_state_failed), groups.labelled(R.string.tv_detail_info_status)?.value)
        assertEquals(string(UiR.string.media_state_available), groups.labelled(AdminR.string.media_instance_standard)?.value)
    }

    private fun infoGroups(detail: RequestDetail): List<TvInfoGroup> {
        var groups = emptyList<TvInfoGroup>()
        composeTestRule.setContent { BingeTvTheme { groups = requestInfoGroups(detail, now = 0L) } }
        composeTestRule.waitForIdle()
        return groups
    }

    private fun instance(
        is4k: Boolean,
        status: SeerrMediaStatusCode?,
    ) = MediaInstance(is4k = is4k, status = status, serviceUrl = null, mediaServerUrl = null, watch = null)

    private fun List<TvInfoGroup>.labelled(id: Int): TvInfoGroup? = firstOrNull { it.label == string(id) }

    private fun detail(destination: RequestDestination) = requestDetail(destination = destination, mediaId = null)
}
