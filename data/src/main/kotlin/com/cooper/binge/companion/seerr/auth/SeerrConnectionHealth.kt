package com.cooper.binge.companion.seerr.auth

import com.cooper.binge.companion.seerr.demo.isDemo
import com.cooper.binge.companion.seerr.seerr.SeerrCertificateRefusedInterceptor
import com.cooper.binge.companion.seerr.seerr.SeerrClientCertificateInterceptor
import com.cooper.binge.companion.seerr.seerr.isArrProxyRoute
import com.cooper.binge.companion.seerr.seerr.isSessionRejection
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.foundation.ServerId
import com.cooper.homelab.core.server.connection.ConnectionHealth
import com.cooper.homelab.core.server.connection.ConnectionHealthInterceptor
import com.cooper.homelab.core.server.connection.ConnectionHealthMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import okhttp3.HttpUrl
import okhttp3.Interceptor

/** What the last few calls to the saved server said about it. */
enum class SeerrConnectionHealth {
    /** Nothing is stored; there is no connection to check. */
    NotConnected,

    /**
     * A connection is stored but nothing has spoken to the server yet, which is where a cold start
     * begins. Distinct from [NotConnected]: there is something to check, and no verdict on it.
     */
    Unchecked,

    /** Server reachable and the credentials accepted. */
    Healthy,

    /** Server unreachable (offline, network, 5xx, rate-limited); retrying may recover. */
    Unreachable,

    /** Server reached but the credentials rejected; needs reconnecting. */
    Unauthorized,

    /**
     * Server unreachable the way [Unreachable] is, except that it answered the handshake by asking for a client certificate, which
     * the app cannot send (#2156). Only ever a refinement of [Unreachable]: it takes the same two failures to get here.
     */
    ClientCertificateNeeded,

    /**
     * Server unreachable the way [Unreachable] is, except that the device refused the server's own certificate. Not transient:
     * the same address will be refused again, so it is a refinement of [Unreachable] that offers no retry.
     */
    CertificateRefused,

    /**
     * Server unreachable the way [Unreachable] is, except that the last call never left the device: Android has not let this app onto the
     * local network, and the call raised that by name. A refinement of [Unreachable] that only the permission can clear.
     */
    LocalNetworkDenied,
}

/** A single transient failure can be a blip; only a run of them with no answer between reads as unreachable. */
private const val UNREACHABLE_AFTER = 2

/** The shared library's monitor with this app's rules: [SeerrAuthFailureClassifier], and two calls in a row with no answer is unreachable. */
fun seerrHealthMonitor(): ConnectionHealthMonitor =
    ConnectionHealthMonitor(SeerrAuthFailureClassifier(::isArrProxyRoute), UNREACHABLE_AFTER)

/**
 * Live health of the one saved server, fed by every call the cached client makes. Observe-only. What a call means is this app's rule
 * ([SeerrAuthFailureClassifier]); this keys it by [server], which is minted once and persisted. The client for the saved server
 * carries [interceptors], built for that id; the throwaway setup-probe client carries none, because its unvalidated candidate
 * credentials must never feed the saved server's health. It does not read the store: "not connected" is [SeerrConnection]'s call.
 */
class SeerrHealth(
    private val monitor: ConnectionHealthMonitor,
    private val server: suspend () -> ServerId,
) {
    @Volatile private var known: ServerId? = null

    /** The id the saved server is keyed by, minted once and persisted: read once, then kept, so a call does not touch the store. */
    suspend fun serverId(): ServerId = known ?: server().also { known = it }

    /**
     * What a client for [id] carries to report every call: the shared library's interceptor, with this app's session rule and the
     * demo as an address that is always reached, outside the one that says a client certificate was asked for, so that is known
     * before the failure's verdict is read.
     */
    fun interceptors(id: ServerId): List<Interceptor> =
        listOf(
            ConnectionHealthInterceptor(monitor, id, sessionRejected = ::isSessionRejection, alwaysReached = HttpUrl::isDemo),
            SeerrClientCertificateInterceptor(::reportClientCertificate),
            SeerrCertificateRefusedInterceptor(::reportCertificateRefused),
        )

    val health: Flow<ConnectionHealth> = flow { emitAll(monitor.health(serverId())) }

    /** Whether the last call with no answer was one the local-network permission refused, as the shared monitor names it. */
    val localNetworkDenied: Flow<Boolean> = flow { emitAll(monitor.failure(serverId()).map { it == ServerFailure.LocalNetworkDenied }) }

    private val clientCertificate = MutableStateFlow(false)

    /** Whether the failures that make the server read as unreachable were the server asking for a client certificate. */
    val clientCertificateNeeded: Flow<Boolean> = clientCertificate

    internal fun reportClientCertificate(needed: Boolean) {
        clientCertificate.value = needed
    }

    private val certificateRefusedState = MutableStateFlow(false)

    /** Whether the failures that make the server read as unreachable were the device refusing the server's certificate. */
    val certificateRefused: Flow<Boolean> = certificateRefusedState

    internal fun reportCertificateRefused(refused: Boolean) {
        certificateRefusedState.value = refused
    }

    /** A connection was just validated against the server: start clean at healthy. */
    suspend fun onConnected() {
        clientCertificate.value = false
        certificateRefusedState.value = false
        monitor.onConnected(serverId())
    }

    /** The credentials were cleared: whatever the last call said no longer describes anything. */
    suspend fun reset() {
        clientCertificate.value = false
        certificateRefusedState.value = false
        monitor.reset(serverId())
    }

    companion object {
        /** Health for a connection that has no saved identity to key it by, such as a test's: one server, named here. */
        fun standalone(): SeerrHealth = SeerrHealth(seerrHealthMonitor()) { ServerId("saved") }
    }
}

/** The app's enum for the shared library's verdict; [SeerrConnectionHealth.NotConnected] is the store's to say, not the monitor's. */
internal fun ConnectionHealth.toSeerr(): SeerrConnectionHealth =
    when (this) {
        ConnectionHealth.Unchecked -> SeerrConnectionHealth.Unchecked
        ConnectionHealth.Healthy -> SeerrConnectionHealth.Healthy
        ConnectionHealth.Unreachable -> SeerrConnectionHealth.Unreachable
        ConnectionHealth.Unauthorized -> SeerrConnectionHealth.Unauthorized
    }

/**
 * The monitor's verdict, with an unreachable server told apart when the local network was refused, when it refused its certificate or
 * when it asked for a client certificate. A refused local network comes first: that call never reached the server. A refused server
 * certificate comes next: it fails the handshake before a client certificate could be asked for.
 */
internal fun ConnectionHealth.toSeerr(
    clientCertificateNeeded: Boolean,
    certificateRefused: Boolean = false,
    localNetworkDenied: Boolean = false,
): SeerrConnectionHealth =
    when {
        this == ConnectionHealth.Unreachable && localNetworkDenied -> SeerrConnectionHealth.LocalNetworkDenied
        this == ConnectionHealth.Unreachable && certificateRefused -> SeerrConnectionHealth.CertificateRefused
        this == ConnectionHealth.Unreachable && clientCertificateNeeded -> SeerrConnectionHealth.ClientCertificateNeeded
        else -> toSeerr()
    }
