package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.handoff.TitleReportLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The code a title's status sheet writes for "Report an issue", and the title, type and version it reads back as. */
class TvReportTargetTest {
    private val server =
        TvRequestServerState.Ready(
            name = "Home",
            iconUrl = null,
            reportRoot = "https://seerr.example/",
            tvRoot = "http://192.168.1.10:5055/",
            instanceId = "abc-123",
            editionName = "Jellyseerr",
        )

    private fun held(availability: TitleAvailability) = VersionState(availability, mayRequest = false)

    @Test
    fun theCodeParsesBackToTheTitleItsTypeAndItsVersion() {
        val movie = reportTarget("movie", 603, is4k = false, server = server)
        val show = reportTarget("tv", 1399, is4k = true, server = server)

        val movieLink = TitleReportLinks.parse(movie?.code)
        val showLink = TitleReportLinks.parse(show?.code)

        assertEquals("movie", movieLink?.mediaType)
        assertEquals(603, movieLink?.tmdbId)
        assertFalse(movieLink?.is4k == true)
        assertEquals("tv", showLink?.mediaType)
        assertEquals(1399, showLink?.tmdbId)
        assertTrue(showLink?.is4k == true)
    }

    @Test
    fun theCodeNamesTheServerAndThisTvsOwnAddressAndNoCredential() {
        val link = TitleReportLinks.parse(reportTarget("movie", 603, is4k = false, server = server)?.code)

        assertEquals("https://seerr.example/", link?.server)
        assertEquals("abc-123", link?.serverId)
        assertEquals("http://192.168.1.10:5055/", link?.tvServer)
        assertEquals("Jellyseerr", reportTarget("movie", 603, false, server)?.serverName)
    }

    @Test
    fun aServerWithNoAddressToWriteACodeForOffersNoTarget() {
        assertNull(reportTarget("movie", 603, false, TvRequestServerState.Loading))
        assertNull(reportTarget("movie", 603, false, TvRequestServerState.Ready("Home", null)))
        assertNotNull(reportTarget("movie", 603, false, server))
    }

    @Test
    fun aTitleWithOnlyAFourKCopyIsReportedAsFourK() {
        assertTrue(reportsFourK(held(TitleAvailability.None), held(TitleAvailability.Available)))
        assertTrue(reportsFourK(held(TitleAvailability.Pending), held(TitleAvailability.PartiallyAvailable)))
    }

    @Test
    fun aTitleHeldInTheStandardVersionIsReportedAsThatOne() {
        assertFalse(reportsFourK(held(TitleAvailability.Available), held(TitleAvailability.Available)))
        assertFalse(reportsFourK(held(TitleAvailability.Available), null))
        assertFalse(reportsFourK(held(TitleAvailability.None), held(TitleAvailability.Pending)))
    }
}
