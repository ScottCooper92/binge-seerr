package com.cooper.binge.companion.seerr.seerr

import com.cooper.binge.companion.seerr.auth.SeerrAuthFailureClassifier
import com.cooper.binge.companion.seerr.auth.SeerrConnectionHealth
import com.cooper.binge.companion.seerr.auth.SeerrHealth
import com.cooper.binge.companion.seerr.auth.toSeerr
import com.cooper.homelab.core.foundation.ServerId
import com.cooper.homelab.core.server.connection.ConnectionHealth
import com.cooper.homelab.core.server.connection.ConnectionHealthMonitor
import com.cooper.homelab.core.server.network.LocalNetworkInterceptor
import com.cooper.homelab.core.server.network.LocalNetworkPermission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

/** What the saved client's health says when the platform's local-network permission refused the call, read from what the call raised (#3216). */
class SeerrHealthLocalNetworkTest {
    private val id = ServerId("server-1")
    private val health = SeerrHealth(ConnectionHealthMonitor(SeerrAuthFailureClassifier(::isArrProxyRoute), 1)) { id }

    private fun clientBehind(inner: Interceptor): OkHttpClient =
        OkHttpClient
            .Builder()
            .apply { health.interceptors(id).forEach(::addInterceptor) }
            .addInterceptor(inner)
            .build()

    private fun OkHttpClient.callOnce(url: String) {
        runCatching { newCall(Request.Builder().url(url).build()).execute().close() }
    }

    private fun verdict(): SeerrConnectionHealth =
        runBlocking { health.health.first().toSeerr(false, false, health.localNetworkDenied.first()) }

    @Test
    fun `a call the permission refused reads as the permission, not as an unreachable server`() {
        clientBehind(LocalNetworkInterceptor { false }).callOnce("http://192.168.1.10:5055/api/v1/status")

        assertEquals(SeerrConnectionHealth.LocalNetworkDenied, verdict())
    }

    @Test
    fun `an unreachable local server with the permission granted stays unreachable`() {
        clientBehind(
            Interceptor { chain ->
                LocalNetworkInterceptor(LocalNetworkPermission.AlwaysGranted).intercept(chain)
                throw IOException("Connection refused")
            },
        ).callOnce("http://192.168.1.10:5055/api/v1/status")

        assertEquals(SeerrConnectionHealth.Unreachable, verdict())
    }

    @Test
    fun `an unreachable public server is unreachable, whatever the permission says`() {
        clientBehind(Interceptor { throw IOException("Connection refused") }).callOnce("https://seerr.example.com/api/v1/status")

        assertEquals(SeerrConnectionHealth.Unreachable, verdict())
    }

    @Test
    fun `the permission refusal clears once a call is answered`() {
        clientBehind(LocalNetworkInterceptor { false }).callOnce("http://192.168.1.10:5055/api/v1/status")
        OkHttpClient
            .Builder()
            .apply { health.interceptors(id).forEach(::addInterceptor) }
            .addInterceptor(
                Interceptor { chain ->
                    okhttp3.Response
                        .Builder()
                        .request(chain.request())
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(okhttp3.ResponseBody.create(null, "{}"))
                        .build()
                },
            ).build()
            .callOnce("http://192.168.1.10:5055/api/v1/status")

        assertEquals(SeerrConnectionHealth.Healthy, verdict())
    }

    @Test
    fun `only an unreachable server is refined by the refusal`() {
        assertEquals(SeerrConnectionHealth.LocalNetworkDenied, ConnectionHealth.Unreachable.toSeerr(false, false, true))
        assertEquals(SeerrConnectionHealth.LocalNetworkDenied, ConnectionHealth.Unreachable.toSeerr(true, true, true))
        assertEquals(SeerrConnectionHealth.Healthy, ConnectionHealth.Healthy.toSeerr(false, false, true))
    }
}
