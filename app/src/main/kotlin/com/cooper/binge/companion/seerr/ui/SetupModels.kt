package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.seerr.SeerrVariant

/** Why an attempt failed, as the setup form shows it. */
enum class SetupError {
    InvalidUrl,
    NotSeerr,
    Rejected,
    Unreachable,

    /** [Unreachable], for an address a phone sent that is an IP literal off the home network. */
    UnreachableNotLocal,
    LocalNetworkDenied,

    /** The server asked for a client certificate during the handshake, which the app cannot send; it did answer (#2150). */
    ClientCertificateNeeded,
    Unknown,
    LinkExpired,

    /** A phone sent its sign-in with the address, and the server didn't accept it here (#772); the TV signs in itself. */
    HandOffSessionRejected,
}

/** Something the form wants to say that is not an error in what was typed: the reset email went, or why the form is up. */
enum class SetupNotice {
    ResetEmailSent,

    /** The server rejected the saved sign-in, so the app has come back to the form on its own (#810). */
    SessionRejected,
}

/**
 * The server the address step found. The modes are the profile's, in the order the form offers
 * them: the media server's own sign-in first, the local account, and the API key last as the
 * admin path.
 */
data class SetupServer(
    val baseUrl: String,
    val title: String,
    val variant: SeerrVariant,
    /** Null for a development build. */
    val versionLabel: String?,
    /** The Jellyfin/Emby server's own name where the admin set one; the mode's label when present. */
    val mediaServerName: String?,
    val modes: List<SeerrSignInMode>,
    val canResetPassword: Boolean,
    val backdropUrl: String?,
    /** False when the server reports that it has not finished its first-run setup, so there is nothing to sign in to yet. */
    val setUp: Boolean = true,
    /** [com.cooper.binge.companion.seerr.seerr.SeerrServerProfile.instanceId]: what names this server whatever address reaches it. */
    val instanceId: String? = null,
)

/** Whether this server's address sends everything it carries in the clear, which a page marks beside the address. */
internal val SetupServer.notEncrypted: Boolean get() = baseUrl.startsWith("http://", ignoreCase = true)

/** The sign-in step's fields. Secrets live here only until the attempt finishes. */
data class SignInForm(
    val mode: SeerrSignInMode = SeerrSignInMode.ApiKey,
    val apiKey: String = "",
    val username: String = "",
    val email: String = "",
    val password: String = "",
) {
    val canSubmit: Boolean
        get() =
            when (mode) {
                SeerrSignInMode.ApiKey -> apiKey.isNotBlank()
                SeerrSignInMode.Local -> email.isNotBlank() && password.isNotBlank()
                SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> username.isNotBlank() && password.isNotBlank()
                SeerrSignInMode.Plex, SeerrSignInMode.QuickConnect -> true
            }

    val canRequestReset: Boolean get() = email.isNotBlank()
}

/**
 * The television's "send the address from your phone" plate (#323): the code a phone scans while the
 * TV listens for an address, or why it cannot listen at all.
 */
sealed interface AddressHandOff {
    /**
     * Listening. [url] is what the plate spells out under the code, for typing; [scanUrl] is what the code
     * carries, which is [url] and the key that seals credentials, in a fragment a browser never sends. [pin] is what
     * the plate shows beside the code for the phone to ask for (#803); null for a code with no key.
     */
    data class Listening(
        val url: String,
        val scanUrl: String = url,
        val pin: String? = null,
    ) : AddressHandOff

    data class Unavailable(
        val reason: Reason,
    ) : AddressHandOff

    enum class Reason {
        /** No private IPv4 address on Wi-Fi or Ethernet. */
        NoLocalNetwork,

        /** The listener could not be opened, or failed while open. */
        CouldNotListen,
    }
}
