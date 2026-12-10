package com.cooper.binge.companion.seerr.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.cooper.homelab.core.telemetry.PostHogClient
import com.cooper.homelab.core.telemetry.postHogConfig
import com.posthog.PostHogInterface
import com.posthog.android.PostHogAndroid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Builds the config and the client the way `TelemetryModule` does, with a dummy key and a host that does not resolve. A build without
 * `POSTHOG_API_KEY` never reaches this code, so a PostHog major that changes it would pass CI and fail at injection.
 */
@RunWith(RobolectricTestRunner::class)
class PostHogClientBuildTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val config = postHogConfig("phc_dummy_key", "https://posthog.invalid")
    private var built: PostHogInterface? = null

    private fun client() = PostHogClient(create = { PostHogAndroid.with(context, config).also { built = it } })

    @Test
    fun `the config carries the key and the host it was given`() {
        assertEquals("phc_dummy_key", config.projectToken)
        assertEquals("https://posthog.invalid", config.host)
    }

    @Test
    fun `the SDK is not set up until the user agrees`() {
        client()

        assertEquals(null, built)
    }

    @Test
    fun `opting in sets the SDK up from the config and opts it in`() {
        val client = client()

        client.optIn()

        assertNotNull(built)
        assertFalse(built!!.isOptOut())
    }

    @Test
    fun `opting out afterwards closes the instance it built`() {
        val client = client()
        client.optIn()

        client.optOut()
        client.event("requests", emptyMap())

        assertTrue(built!!.isOptOut())
    }
}
