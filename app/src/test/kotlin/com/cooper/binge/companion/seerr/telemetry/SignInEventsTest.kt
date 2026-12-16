package com.cooper.binge.companion.seerr.telemetry

import com.cooper.binge.companion.seerr.ui.report
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.connect.ConnectError
import com.cooper.homelab.core.presentation.connect.ConnectEvent
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import com.cooper.homelab.core.telemetry.SharedAnalyticsEvents
import com.cooper.homelab.core.testing.RecordingAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A sign-in is reported in the shared library's events: a success under `sign_in`, a failure under `sign_in_failed`. */
class SignInEventsTest {
    private val analytics = RecordingAnalytics()

    @Test
    fun `a success is sign_in with its method and nothing else`() {
        analytics.reportSignIn("ApiKey")

        assertEquals(listOf(SharedAnalyticsEvents.SIGN_IN to mapOf(SharedAnalyticsEvents.PARAM_METHOD to "ApiKey")), analytics.events)
    }

    @Test
    fun `a failure is sign_in_failed with its method and one fixed reason`() {
        analytics.reportSignInFailed("Local", SignInFailureReason.Rejected)

        val params = mapOf(SharedAnalyticsEvents.PARAM_METHOD to "Local", SharedAnalyticsEvents.PARAM_REASON to "rejected")
        assertEquals(listOf(SharedAnalyticsEvents.SIGN_IN_FAILED to params), analytics.events)
    }

    @Test
    fun `the demo is the shared demo method`() {
        analytics.reportSignIn("demo")

        assertEquals(mapOf(SharedAnalyticsEvents.PARAM_METHOD to SharedAnalyticsEvents.METHOD_DEMO), analytics.events.single().second)
    }

    @Test
    fun `a hand-off session sign-in reports under its own mode name`() {
        analytics.reportSignIn("Session")

        assertEquals("Session", analytics.events.single().second[SharedAnalyticsEvents.PARAM_METHOD])
    }

    @Test
    fun `a failed attempt is one event, counted from the event that says why`() {
        val failed = ConnectEvent.SignedIn("Local", success = false)
        val why = ConnectEvent.SignInFailed("Local", ConnectError.Failed(ServerFailure.Refused("made-up words")))

        listOf(failed, why).forEach { it.report(analytics) }

        val params = mapOf(SharedAnalyticsEvents.PARAM_METHOD to "Local", SharedAnalyticsEvents.PARAM_REASON to "refused")
        assertEquals(listOf(SharedAnalyticsEvents.SIGN_IN_FAILED to params), analytics.events)
    }

    @Test
    fun `a failed sign-in with no reason of its own is not counted twice or at all by itself`() {
        ConnectEvent.SignedIn("Local", success = false).report(analytics)

        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `a success and a started link are each counted once or not at all`() {
        ConnectEvent.SignedIn("ApiKey", success = true).report(analytics)
        ConnectEvent.LinkStarted("Plex").report(analytics)

        assertEquals(listOf(SharedAnalyticsEvents.SIGN_IN to mapOf(SharedAnalyticsEvents.PARAM_METHOD to "ApiKey")), analytics.events)
    }

    private val entries = mutableListOf<String>()
    private val logger =
        com.cooper.homelab.core.foundation.Logger { level, tag, event, fields, error ->
            entries += "$level $tag $event ${fields.joinToString { it.toString() }} $error"
        }

    @Test
    fun `a failed sign-in is logged with its mode and reason whatever analytics does`() {
        val why = ConnectEvent.SignInFailed("Local", ConnectError.Failed(ServerFailure.Refused("made-up words for a user@example.com")))

        why.report(NoOpAnalytics, logger)

        assertEquals(listOf("Warn SignIn sign-in failed Text(name=mode, value=Local), Case(name=reason, case=Refused) null"), entries)
    }

    @Test
    fun `a success and a started link log nothing`() {
        ConnectEvent.SignedIn("ApiKey", success = true).report(analytics, logger)
        ConnectEvent.LinkStarted("Plex").report(analytics, logger)
        ConnectEvent.SignedIn("Local", success = false).report(analytics, logger)

        assertTrue(entries.isEmpty())
    }
}
