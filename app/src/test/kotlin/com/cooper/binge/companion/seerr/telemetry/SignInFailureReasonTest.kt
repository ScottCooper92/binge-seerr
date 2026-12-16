package com.cooper.binge.companion.seerr.telemetry

import com.cooper.homelab.core.foundation.CertificateDetails
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.connect.ConnectError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every connect error and every server failure has its own fixed name, and nothing a case holds reaches it. */
class SignInFailureReasonTest {
    private val certificate =
        CertificateDetails(sha256 = "made-up-fingerprint", subject = "made-up-subject", issuer = null, notBefore = null, notAfter = null)

    private val failures: Map<ServerFailure, String> =
        mapOf(
            ServerFailure.NotConnected to "not_connected",
            ServerFailure.SessionRejected to "rejected",
            ServerFailure.NotPermitted to "not_permitted",
            ServerFailure.NotFound to "not_found",
            ServerFailure.Refused("made-up words from a server") to "refused",
            ServerFailure.ServerError to "server_error",
            ServerFailure.Unreachable(timedOut = true) to "unreachable",
            ServerFailure.LocalNetworkDenied to "local_network_denied",
            ServerFailure.CleartextBlocked to "cleartext_blocked",
            ServerFailure.UntrustedCertificate(certificate) to "untrusted_certificate",
            ServerFailure.CertificateRefused to "certificate_refused",
            ServerFailure.ClientCertificateNeeded to "client_certificate_needed",
            ServerFailure.Unreadable to "unreadable",
            ServerFailure.Unknown to "unknown",
        )

    @Test
    fun `each server failure reports its own name`() {
        failures.forEach { (failure, name) ->
            assertEquals(name, failure.signInFailureReason().wire)
            assertEquals(name, ConnectError.Failed(failure).signInFailureReason().wire)
        }
    }

    @Test
    fun `each connect error reports its own name`() {
        assertEquals("invalid_address", ConnectError.InvalidAddress.signInFailureReason().wire)
        assertEquals("not_seerr", ConnectError.NotThisServer.signInFailureReason().wire)
        assertEquals("link_expired", ConnectError.LinkExpired.signInFailureReason().wire)
        assertEquals("link_not_offered", ConnectError.LinkNotOffered.signInFailureReason().wire)
    }

    @Test
    fun `every name is distinct, lower case and free of anything a case holds`() {
        val names = SignInFailureReason.entries.map { it.wire }

        assertEquals(names.size, names.toSet().size)
        assertTrue(names.all { name -> name.matches(Regex("[a-z_]+")) })
        assertTrue(names.none { "made-up" in it })
    }

    @Test
    fun `a failure with words, an address or a certificate reports only its name`() {
        val reported = ServerFailure.Refused("made-up words from a server").signInFailureReason().wire

        assertEquals("refused", reported)
    }
}
