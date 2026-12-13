package com.cooper.binge.companion.seerr.seerr

import com.cooper.homelab.core.foundation.ServerVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MEDIA_SERVER_JELLYFIN = 2

class SeerrServerProfileTest {
    @Test
    fun `a release version parses with or without its prefix, and a development build has none`() {
        assertEquals(ServerVersion.of(2, 7, 3), ServerVersion.parse("2.7.3"))
        assertEquals(ServerVersion.of(1, 33, 0), ServerVersion.parse("v1.33.0"))
        assertEquals(ServerVersion.of(3, 4, 0), ServerVersion.parse("3.4"))
        assertTrue(ServerVersion.parse("develop-abc123") is ServerVersion.Unknown)
        assertTrue(ServerVersion.parse("local") is ServerVersion.Unknown)
        assertTrue(ServerVersion.parse(null) is ServerVersion.Unknown)
        assertTrue(ServerVersion.of(3, 0, 0) > ServerVersion.of(2, 7, 3))
    }

    @Test
    fun `overseerr has no blocklist and gates issues on its own releases`() {
        val old = profile("1.27.0")
        val current = profile("1.33.2")

        assertFalse(old.hasBlocklist)
        assertFalse(current.hasBlocklist)
        assertFalse(old.hasIssues)
        assertTrue(current.hasIssues)
        assertFalse(old.hasCounts)
        assertTrue(current.hasCounts)
        assertFalse(current.hasOverrideRules)
        assertFalse(current.hasQuickConnect)
        assertFalse(current.hasDeleteMediaFiles)
        assertFalse(profile("1.28.0").hasWatchData)
        assertTrue(current.hasWatchData)
        assertFalse(current.hasStreamingRegion)
    }

    /** Jellyseerr 1.0 to 1.3 have no discover routes: every call 404s (#1017). */
    @Test
    fun `discover sliders arrive with overseerr 1_32 and with jellyseerr 1_4`() {
        val jellyfin = SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN)

        assertFalse(profile("1.3.0", jellyfin).hasDiscoverSliders)
        assertTrue(profile("1.4.0", jellyfin).hasDiscoverSliders)
        assertFalse(profile("1.31.0").hasDiscoverSliders)
        assertTrue(profile("1.32.0").hasDiscoverSliders)
        assertFalse(profile("1.31.0").hasCompanySearch)
        assertTrue(profile("1.32.0").hasCompanySearch)
    }

    @Test
    fun `the jellyseerr lineage grows features by version, and the blocklist path renames at 3`() {
        val jellyseerr = profile("2.1.0")
        val later = profile("2.6.0")
        val seerr = profile("3.4.1")

        assertTrue(jellyseerr.hasBlocklist)
        assertEquals("blacklist", jellyseerr.blocklistPath)
        assertFalse(jellyseerr.hasOverrideRules)
        assertTrue(later.hasOverrideRules)
        assertTrue(later.hasNetworkSettings)
        assertFalse(later.hasQuickConnect)
        assertEquals("blocklist", seerr.blocklistPath)
        assertTrue(seerr.canBlockCollections)
        assertTrue(seerr.hasQuickConnect)
        assertTrue(seerr.hasIssues)
        assertFalse(profile("1.4.0").hasDeleteMediaFiles)
        assertTrue(jellyseerr.hasDeleteMediaFiles)
        assertTrue(jellyseerr.hasWatchData)
        // The one region split in two at 2.2, not at Jellyseerr's first release (#1012).
        assertFalse(jellyseerr.hasStreamingRegion)
        assertTrue(profile("2.2.0").hasStreamingRegion)
        assertTrue(seerr.hasStreamingRegion)
    }

    @Test
    fun `a development build takes its lineage from the public settings, at its latest`() {
        val jellyseerrDevelop =
            SeerrServerProfile.from(
                SeerrStatusDto(version = "develop-abc"),
                SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN),
            )
        val overseerrDevelop = SeerrServerProfile.from(SeerrStatusDto(version = "develop-abc"), SeerrPublicSettings())

        assertEquals(SeerrVariant.Seerr, jellyseerrDevelop.variant)
        assertNull(jellyseerrDevelop.versionLabel)
        assertTrue(jellyseerrDevelop.hasQuickConnect)
        assertEquals(SeerrVariant.Overseerr, overseerrDevelop.variant)
        assertTrue(overseerrDevelop.hasIssues)
        assertFalse(overseerrDevelop.hasBlocklist)
    }

    @Test
    fun `a 1x with a media server type is Jellyseerr at its version, and one without is Overseerr`() {
        val jellyseerr = profile("1.9.2", SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN))
        val overseerr = profile("1.33.2", SeerrPublicSettings())

        assertEquals(SeerrVariant.Jellyseerr, jellyseerr.variant)
        assertEquals(ServerVersion.of(1, 9, 2), jellyseerr.version)
        assertTrue(jellyseerr.complete)
        // Its own releases' features, which the old Overseerr reading made unreachable for any real 1.x.
        assertTrue(jellyseerr.hasDeleteMediaFiles)
        assertTrue(jellyseerr.hasPushoverSounds)
        assertTrue(jellyseerr.hasGotify)
        assertTrue(jellyseerr.hasWatchData)
        // What arrived in later majors stays hidden on it, and LunaSea is Overseerr's alone.
        assertFalse(jellyseerr.hasBlocklist)
        assertFalse(jellyseerr.hasOverrideRules)
        assertFalse(jellyseerr.hasNtfy)
        assertFalse(jellyseerr.hasLunaSea)
        assertEquals(SeerrMediaServer.Jellyfin, jellyseerr.mediaServer)

        assertEquals(SeerrVariant.Overseerr, overseerr.variant)
        assertFalse(overseerr.hasDeleteMediaFiles)
        assertTrue(overseerr.hasLunaSea)
        assertEquals(SeerrMediaServer.Plex, overseerr.mediaServer)
    }

    @Test
    fun `a 1x whose settings failed reads as Overseerr, and is incomplete so the next read tries again`() {
        val profile = SeerrServerProfile.from(SeerrStatusDto(version = "1.9.2"), settings = null)

        assertEquals(SeerrVariant.Overseerr, profile.variant)
        assertEquals(ServerVersion.of(1, 9, 2), profile.version)
        assertFalse(profile.complete)
    }

    @Test
    fun `sign-in modes follow the lineage, the media server and what the admin turned on`() {
        val overseerr = profile("1.33.0", SeerrPublicSettings(localLogin = false))
        val jellyfin = profile("3.4.0", SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN))
        val plexJellyseerr = profile("2.7.0", SeerrPublicSettings(mediaServerType = 1))
        val locked =
            profile("2.7.0", SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN, mediaServerLogin = false, localLogin = false))

        assertEquals(setOf(SeerrSignInMode.ApiKey, SeerrSignInMode.Plex), overseerr.signInModes)
        assertEquals(
            setOf(SeerrSignInMode.ApiKey, SeerrSignInMode.Local, SeerrSignInMode.Jellyfin, SeerrSignInMode.QuickConnect),
            jellyfin.signInModes,
        )
        assertEquals(setOf(SeerrSignInMode.ApiKey, SeerrSignInMode.Local, SeerrSignInMode.Plex), plexJellyseerr.signInModes)
        assertEquals(setOf(SeerrSignInMode.ApiKey), locked.signInModes)
    }

    @Test
    fun `a lineage that could not be read hides nothing and is not taken for Overseerr`() {
        val unknown = SeerrServerProfile.unknown(SeerrVariant.Unknown)

        assertFalse(unknown.complete)
        assertTrue(unknown.hasBlocklist)
        assertTrue(unknown.hasOverrideRules)
        assertTrue(unknown.hasQuickConnect)
        assertTrue(unknown.hasIssues)
        assertTrue(unknown.hasGotify)
        assertFalse(unknown.hasLunaSea)
    }

    @Test
    fun `a development build whose settings failed keeps the recorded lineage and is incomplete`() {
        val develop = SeerrStatusDto(version = "develop-abc")

        val recorded = SeerrServerProfile.from(develop, settings = null, fallback = SeerrVariant.Seerr)
        val unrecorded = SeerrServerProfile.from(develop, settings = null)

        assertEquals(SeerrVariant.Seerr, recorded.variant)
        assertFalse(recorded.complete)
        assertEquals(SeerrVariant.Unknown, unrecorded.variant)
        assertTrue(unrecorded.hasBlocklist)
        assertTrue(SeerrServerProfile.from(develop, SeerrPublicSettings()).complete)
    }

    @Test
    fun `a media server type that was not read is unknown, except on Overseerr where it is always Plex`() {
        assertEquals(SeerrMediaServer.Plex, profile("1.33.0").mediaServer)
        assertEquals(SeerrMediaServer.Unknown, profile("3.4.0").mediaServer)
        assertEquals(SeerrMediaServer.Unknown, SeerrServerProfile.unknown(SeerrVariant.Unknown).mediaServer)
        assertEquals(SeerrMediaServer.Jellyfin, profile("3.4.0", SeerrPublicSettings(mediaServerType = MEDIA_SERVER_JELLYFIN)).mediaServer)
        assertEquals(SeerrMediaServer.Unknown, SeerrMediaServer.fromCode(null))
    }

    @Test
    fun `the update fields ride along from status`() {
        val profile =
            SeerrServerProfile.from(
                SeerrStatusDto(version = "2.7.0", commitTag = "abc", updateAvailable = true, commitsBehind = 4),
                SeerrPublicSettings(),
            )

        assertEquals("abc", profile.commitTag)
        assertTrue(profile.updateAvailable)
        assertEquals(4, profile.commitsBehind)
    }

    @Test
    fun `the instance id is the one the server sends, and nothing where it sends none or a blank one`() {
        assertEquals("3f1c", profile("3.4.0", SeerrPublicSettings(instanceId = "3f1c")).instanceId)
        assertNull(profile("1.33.2").instanceId)
        assertNull(profile("3.4.0", SeerrPublicSettings(instanceId = " ")).instanceId)
    }

    @Test
    fun `a server that sends only its web-push key is named by a short hash of it, the same on every read`() {
        val settings = SeerrPublicSettings(vapidPublic = "BKey-123")

        val id = profile("2.7.3", settings).instanceId
        assertEquals(id, profile("2.7.3", settings).instanceId)
        assertEquals(17, id?.length)
        assertTrue(id!!.matches(Regex("v[0-9a-f]{16}")))
        assertTrue(id != profile("2.7.3", SeerrPublicSettings(vapidPublic = "BKey-124")).instanceId)
        assertEquals("3f1c", profile("3.4.0", SeerrPublicSettings(instanceId = "3f1c", vapidPublic = "BKey-123")).instanceId)
        assertNull(profile("2.7.3", SeerrPublicSettings(vapidPublic = "")).instanceId)
    }

    private fun profile(
        version: String,
        settings: SeerrPublicSettings = SeerrPublicSettings(),
    ): SeerrServerProfile = SeerrServerProfile.from(SeerrStatusDto(version = version), settings)

    @Test
    fun `the display title is the administrator's title where set, else the edition's name`() {
        assertEquals("Home", profile("1.33.2", SeerrPublicSettings(applicationTitle = "Home")).displayTitle)
        assertEquals("Overseerr", profile("1.33.2", SeerrPublicSettings(applicationTitle = "  ")).displayTitle)
        assertEquals("Overseerr", profile("1.33.2").displayTitle)
    }

    @Test
    fun `the watchlist can be edited from Jellyseerr 1_6 and never on Overseerr`() {
        fun on(
            variant: SeerrVariant,
            major: Int,
            minor: Int,
        ) = SeerrServerProfile(variant = variant, version = ServerVersion.of(major, minor)).hasWatchlistEdit

        assertFalse("Overseerr 1.33, which can read the list and never write it", on(SeerrVariant.Overseerr, 1, 33))
        assertFalse(on(SeerrVariant.Jellyseerr, 1, 5))
        assertTrue(on(SeerrVariant.Jellyseerr, 1, 6))
        assertTrue(on(SeerrVariant.Seerr, 3, 2))
    }

    @Test
    fun `only an explicit false means the server is not set up`() {
        fun profile(settings: SeerrPublicSettings) = SeerrServerProfile.unknown(SeerrVariant.Seerr).copy(settings = settings)
        assertFalse(profile(SeerrPublicSettings(initialized = false)).isSetUp)
        assertTrue(profile(SeerrPublicSettings(initialized = true)).isSetUp)
        assertTrue("an older server or a fork sends nothing", profile(SeerrPublicSettings()).isSetUp)
    }
}
