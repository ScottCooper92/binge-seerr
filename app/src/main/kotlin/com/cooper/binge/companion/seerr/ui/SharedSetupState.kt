package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.telemetry.NoLogger
import com.cooper.binge.companion.seerr.telemetry.logSignInFailed
import com.cooper.binge.companion.seerr.telemetry.reportSignIn
import com.cooper.binge.companion.seerr.telemetry.reportSignInFailed
import com.cooper.binge.companion.seerr.telemetry.signInFailureReason
import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.presentation.connect.ConnectEvent
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.homelab.core.presentation.connect.LinkState
import com.cooper.homelab.core.telemetry.Analytics
import kotlin.time.Duration.Companion.seconds

/**
 * What the shared setup keeps beside the machine: the television's hand-off, which the machine knows nothing of, and the few things
 * the old view model held that are the app's own (a notice, a password reset). Each is one more input to [SeerrConnectUi].
 */
internal data class SharedSetupApp(
    val handOff: AddressHandOff? = null,
    /** The hand-off's live code, kept through the sign-in step so a phone can carry on there. */
    val code: AddressHandOff.Listening? = null,
    /** Whether the address is the one a phone sent, untouched since. */
    val received: Boolean = false,
    /** The session a phone sent with the address, until the server it names has been read and has judged it. */
    val handedSession: String? = null,
    /** How many sets of credentials a phone has sent this TV, taken or not; the phone's way to tell which attempt an error is about. */
    val attempts: Int = 0,
    /** A phone's session was sent and the server turned it down, so the sign-in step says so. */
    val handOffRejected: Boolean = false,
    /** The first read of a phone's address failed on the local-network permission, so its session waits for the grant's read (#2428). */
    val awaitingPermission: Boolean = false,
    val notice: SetupNotice? = null,
    val resetBusy: Boolean = false,
    val resetError: SetupError? = null,
    val resetCoolingDown: Boolean = false,
)

/**
 * What the machine reports: a success from [ConnectEvent.SignedIn], a failure from [ConnectEvent.SignInFailed] with its reason. The
 * machine sends one [ConnectEvent.SignInFailed] after every failed [ConnectEvent.SignedIn], so a failed attempt is counted once, from
 * the event that says why. Never an address, a host or a user.
 */
internal fun ConnectEvent.report(
    analytics: Analytics,
    logger: Logger = NoLogger,
) {
    when (this) {
        is ConnectEvent.SignedIn -> if (success) analytics.reportSignIn(mode)
        is ConnectEvent.SignInFailed -> {
            val reason = error.signInFailureReason()
            logger.logSignInFailed(mode, reason)
            analytics.reportSignInFailed(mode, reason)
        }
        is ConnectEvent.LinkStarted -> Unit
    }
}

/** What the screens call: the phone's, or the television's, which also offers the hand-off and asks Plex for its short PIN. */
internal fun SharedSetupViewModel.actions(
    tv: Boolean,
    onDisconnect: (() -> Unit)?,
): SetupActions =
    SetupActions(
        onEditAddress = ::editAddress,
        onInspect = ::inspect,
        onChangeServer = ::changeServer,
        onCheckAgain = ::inspect,
        onSelectMode = ::selectMode,
        onEditField = ::editField,
        onConnect = { connect(tv) },
        onPlexLaunched = links::launched,
        onCancelLink = links::cancel,
        onRequestPasswordReset = ::requestPasswordReset,
        onAllowCleartext = ::allowCleartext,
        onStartHandOff = { if (tv) showHandOff(true) },
        onCancelHandOff = { if (tv) showHandOff(false) },
        onOfferSignInCode = { if (tv) showHandOff(true) },
        onLocalNetworkChanged = ::localNetworkResult,
        onDisconnect = onDisconnect,
        onTryDemo = tryDemo,
    )

/** The connect screen's input: the machine's step, and the notice and reset cooldown that sit beside it, with [received] for the address's error. */
internal data class SeerrConnectUi(
    val state: ConnectState<SetupServer>,
    val notice: SetupNotice? = null,
    val resetCoolingDown: Boolean = false,
    val received: Boolean = false,
    val resetBusy: Boolean = false,
    val resetError: SetupError? = null,
    val link: LinkState? = null,
    /** The television's hand-off plate and its live code, which the machine knows nothing of. */
    val handOff: AddressHandOff? = null,
    val code: AddressHandOff.Listening? = null,
    /** A phone's session was sent and the server turned it down, so the sign-in step says so. */
    val handOffRejected: Boolean = false,
)

/** The sign-in method the form shows, as Seerr names it. A mode this app did not make reads as the API key, as the form always has. */
internal val ConnectState.SignIn<SetupServer>.seerrMode: SeerrSignInMode
    get() = (form.mode as? SeerrMode)?.mode ?: SeerrSignInMode.ApiKey

/** The server this step signs in to, as the screens say it. */
internal val ConnectState.SignIn<SetupServer>.setupServer: SetupServer get() = server.preview

/** Whether the form has what its method needs: every field it asks for filled, and nothing to fill for Plex and Quick Connect. */
internal val ConnectState.SignIn<SetupServer>.canSubmit: Boolean
    get() {
        val method = seerrMode.formMode() ?: return true
        return method.fields.all { field -> form.value(field.id).isNotBlank() }
    }

/** Whether Forgot password? has an address to send to. */
internal val ConnectState.SignIn<SetupServer>.canRequestReset: Boolean get() = form.value(FIELD_EMAIL).isNotBlank()

/** A step held by an attempt, or by the reset email that is on its way. */
internal fun SeerrConnectUi.isSigningIn(step: ConnectState.SignIn<SetupServer>): Boolean = step.isConnecting || resetBusy

/** The sign-in step's error as the pages say it: the attempt's, then the reset email's, then a phone's session the server turned down. */
internal fun SeerrConnectUi.signInError(step: ConnectState.SignIn<SetupServer>): SetupError? =
    step.error.toSetupError() ?: resetError ?: SetupError.HandOffSessionRejected.takeIf { handOffRejected }

/** The address step's error as the pages say it: an address a phone sent that cannot be reached says so more usefully. */
internal fun ConnectState.Address.setupError(received: Boolean): SetupError? = error.toSetupError()?.forAddress(address, received)

/** Whether the demo is offered here: never when a phone sent the address. */
internal fun ConnectState.Address.demoOffered(received: Boolean): Boolean = canTryDemo && !received

/**
 * A phone sent an address, and the TV waits for its user to confirm it with the remote before reading it (#1084). The PIN and
 * token cross the network in the clear, so a peer that saw them could send an address of its own; the TV's screen is the one
 * place such a peer cannot write to.
 */
internal fun ConnectState.Address.awaitingConfirm(received: Boolean): Boolean = received && !isInspecting && error == null

/** A phone sent an address on plain HTTP to a public host, and the TV waits for the user to agree to it on screen (#907). */
internal fun ConnectState.Address.awaitingCleartextConsent(received: Boolean): Boolean =
    received && insecure && !cleartextAllowed && !isInspecting

/** How long Forgot password? waits after a reset link went out before it will ask for another. */
internal val RESET_COOLDOWN = 60.seconds
