package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.homelab.core.server.demo.DemoCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * Every call [SeerrApi] makes has a route in the demo, so a screen the demo reaches never ends in a 501. A new endpoint without
 * one fails here, with its method and path, rather than in a reviewer's hands. What is left out is [NOT_SERVED], each for a reason.
 */
class DemoServesEveryEndpointTest {
    private val model = DemoModel()

    private class Endpoint(
        val method: String,
        val path: String,
    ) {
        override fun toString() = "$method $path"
    }

    private fun endpoints(): List<Endpoint> =
        SeerrApi::class.java.declaredMethods.mapNotNull { m ->
            m.getAnnotation(GET::class.java)?.let { Endpoint("GET", it.value) }
                ?: m.getAnnotation(POST::class.java)?.let { Endpoint("POST", it.value) }
                ?: m.getAnnotation(PUT::class.java)?.let { Endpoint("PUT", it.value) }
                ?: m.getAnnotation(PATCH::class.java)?.let { Endpoint("PATCH", it.value) }
                ?: m.getAnnotation(DELETE::class.java)?.let { Endpoint("DELETE", it.value) }
                ?: m.getAnnotation(HTTP::class.java)?.let { Endpoint(it.method, it.path) }
        }

    /**
     * Whether any way of filling the path's placeholders reaches a route. Most routes take any id, but a few name a segment the
     * placeholder stands for (`jellyfin`, `radarr`, `blocklist`), so each placeholder tries the values the real calls send.
     */
    private fun Endpoint.served(): Boolean = paths().any { path -> BODIES.any { body -> answers(path, body) } }

    private fun Endpoint.paths(): List<String> =
        Regex("\\{([^}]*)}")
            .findAll(path)
            .map {
                it.groupValues[1]
            }.distinct()
            .fold(listOf(path.removePrefix("api/v1/").substringBefore('?'))) { paths, name ->
                paths.flatMap { path -> (SAMPLES[name] ?: listOf("1")).map { path.replace("{$name}", it) } }
            }

    private fun Endpoint.answers(
        path: String,
        body: String,
    ): Boolean =
        try {
            model.answer(DemoCall(method, "/$path", { null }, { body })).code != NOT_IMPLEMENTED
        } catch (_: Exception) {
            // A route that took the call and could not read the body it was sent is a route.
            true
        }

    @Test
    fun `the walk finds the endpoints of the API`() {
        assertTrue(endpoints().size > 100)
    }

    @Test
    fun `every endpoint of the API has a demo route, but the ones named as left out`() {
        val missing = endpoints().filter { it.toString() !in NOT_SERVED && !it.served() }
        assertEquals("endpoints with no demo route; add one or name it in NOT_SERVED", emptyList<Endpoint>(), missing)
    }

    @Test
    fun `an endpoint named as left out really has no route, so the list does not grow stale`() {
        val served = endpoints().filter { it.toString() in NOT_SERVED && it.served() }
        assertEquals("endpoints named in NOT_SERVED that the demo serves now", emptyList<Endpoint>(), served)
        assertEquals(
            "names in NOT_SERVED that no endpoint has",
            emptySet<String>(),
            NOT_SERVED.keys - endpoints().map { it.toString() }.toSet(),
        )
    }

    private companion object {
        const val NOT_IMPLEMENTED = 501

        /** The bodies a route may need to see before it answers: an object, a list, or a toggle, which is what one checks for. */
        val BODIES = listOf("{}", "[]", """{"enabled":true}""")

        val SAMPLES =
            mapOf(
                "server" to listOf("jellyfin", "plex"),
                "service" to listOf("radarr", "sonarr"),
                "status" to listOf("available", "unavailable", "open", "resolved"),
                "path" to listOf("blocklist", "blacklist"),
            )

        /** The endpoints the demo leaves out, with why. */
        val NOT_SERVED: Map<String, String> =
            buildMap {
                val signIn = "a sign-in call: the demo starts signed in, and its Try the demo button never calls it"
                listOf(
                    "POST api/v1/auth/local",
                    "POST api/v1/auth/jellyfin",
                    "POST api/v1/auth/plex",
                    "POST api/v1/auth/reset-password",
                    "POST api/v1/auth/jellyfin/quickconnect/initiate",
                    "GET api/v1/auth/jellyfin/quickconnect/check",
                    "POST api/v1/auth/jellyfin/quickconnect/authenticate",
                ).forEach { put(it, signIn) }
                val plex = "the Plex settings page, which a demo server that is Jellyfin never opens"
                listOf(
                    "GET api/v1/settings/plex",
                    "POST api/v1/settings/plex",
                    "GET api/v1/settings/plex/devices/servers",
                ).forEach { put(it, plex) }
            }
    }
}
