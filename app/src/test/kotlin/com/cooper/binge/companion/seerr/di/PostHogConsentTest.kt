package com.cooper.binge.companion.seerr.di

import com.cooper.homelab.core.telemetry.PostHogClient
import com.posthog.PostHogInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** `PostHogClient` given a factory does not set up the SDK until the user agrees. This does not test the app's own wiring. */
class PostHogConsentTest {
    private val calls = mutableListOf<String>()
    private var created = 0

    private fun fakePostHog(): PostHogInterface =
        Proxy.newProxyInstance(
            PostHogInterface::class.java.classLoader,
            arrayOf(PostHogInterface::class.java),
        ) { _, method, _ ->
            calls += method.name
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as PostHogInterface

    private fun client() =
        PostHogClient {
            created++
            fakePostHog()
        }

    @Test
    fun `nothing is created before consent`() {
        val client = client()

        client.event("requests", emptyMap())
        client.screen("home", emptyMap())

        assertEquals(0, created)
        assertTrue(calls.toString(), calls.isEmpty())
    }

    @Test
    fun `opting in creates the SDK once`() {
        val client = client()

        client.optIn()
        client.optIn()

        assertEquals(1, created)
    }

    @Test
    fun `opting out closes the SDK and a later event reaches nothing`() {
        val client = client()
        client.optIn()
        calls.clear()

        client.optOut()
        val afterOptOut = calls.toList()
        client.event("requests", emptyMap())

        assertTrue(afterOptOut.toString(), afterOptOut.contains("close"))
        assertEquals(afterOptOut, calls)
    }
}
