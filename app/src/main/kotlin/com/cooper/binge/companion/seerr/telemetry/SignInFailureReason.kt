package com.cooper.binge.companion.seerr.telemetry

import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.connect.ConnectError

/**
 * Why a sign-in failed, as the fixed name `sign_in_failed` carries. A name per case and nothing the case holds: never a message,
 * an address, a user or the server's own words ([ServerFailure.Refused] has a reason of those, and it stays out).
 */
internal enum class SignInFailureReason(
    val wire: String,
) {
    InvalidAddress("invalid_address"),
    NotSeerr("not_seerr"),
    LinkExpired("link_expired"),
    LinkNotOffered("link_not_offered"),
    NotConnected("not_connected"),
    Rejected("rejected"),
    NotPermitted("not_permitted"),
    NotFound("not_found"),
    Refused("refused"),
    ServerError("server_error"),
    Unreachable("unreachable"),
    LocalNetworkDenied("local_network_denied"),
    CleartextBlocked("cleartext_blocked"),
    UntrustedCertificate("untrusted_certificate"),
    CertificateRefused("certificate_refused"),
    ClientCertificateNeeded("client_certificate_needed"),
    Unreadable("unreadable"),
    Unknown("unknown"),
}

/** The reason for a connect error. Exhaustive, so a new case has to be named here. */
internal fun ConnectError.signInFailureReason(): SignInFailureReason =
    when (this) {
        ConnectError.InvalidAddress -> SignInFailureReason.InvalidAddress
        ConnectError.NotThisServer -> SignInFailureReason.NotSeerr
        ConnectError.LinkExpired -> SignInFailureReason.LinkExpired
        ConnectError.LinkNotOffered -> SignInFailureReason.LinkNotOffered
        is ConnectError.Failed -> failure.signInFailureReason()
    }

/** The reason for a failure of a call to the server. Exhaustive, so a new case has to be named here. */
internal fun ServerFailure.signInFailureReason(): SignInFailureReason =
    when (this) {
        ServerFailure.NotConnected -> SignInFailureReason.NotConnected
        ServerFailure.SessionRejected -> SignInFailureReason.Rejected
        ServerFailure.NotPermitted -> SignInFailureReason.NotPermitted
        ServerFailure.NotFound -> SignInFailureReason.NotFound
        is ServerFailure.Refused -> SignInFailureReason.Refused
        ServerFailure.ServerError -> SignInFailureReason.ServerError
        is ServerFailure.Unreachable -> SignInFailureReason.Unreachable
        ServerFailure.LocalNetworkDenied -> SignInFailureReason.LocalNetworkDenied
        ServerFailure.CleartextBlocked -> SignInFailureReason.CleartextBlocked
        is ServerFailure.UntrustedCertificate -> SignInFailureReason.UntrustedCertificate
        ServerFailure.CertificateRefused -> SignInFailureReason.CertificateRefused
        ServerFailure.ClientCertificateNeeded -> SignInFailureReason.ClientCertificateNeeded
        ServerFailure.Unreadable -> SignInFailureReason.Unreadable
        ServerFailure.Unknown -> SignInFailureReason.Unknown
    }
