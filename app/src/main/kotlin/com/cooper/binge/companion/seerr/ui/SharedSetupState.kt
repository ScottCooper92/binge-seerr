package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.telemetry.reportSignIn
import com.cooper.homelab.core.presentation.connect.ConnectEvent
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.homelab.core.presentation.connect.LinkState
import com.cooper.homelab.core.presentation.connect.SignInMode
import com.cooper.homelab.core.telemetry.Analytics
import kotlin.time.Duration.Companion.seconds
import com.cooper.homelab.core.presentation.connect.SignInForm as ConnectForm

/**
 * What the shared setup keeps beside the machine: the television's hand-off, which the machine knows nothing of, and the few things
 * the old view model held that are the app's own (a notice, a password reset). Each is one more input to [toSetupUiState].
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

/** The form the screens read, from the machine's: the same four fields, under the mode the machine chose. */
internal fun ConnectForm.toSetupForm(): SignInForm =
    SignInForm(
        mode = (mode as? SeerrMode)?.mode ?: SeerrSignInMode.ApiKey,
        apiKey = value(FIELD_API_KEY),
        username = value(FIELD_USERNAME),
        email = value(FIELD_EMAIL),
        password = value(FIELD_PASSWORD),
    )

/** What the screen shows for [this] step, with [saved] the connection already stored and [app] what is the app's own. */
internal fun ConnectState<SetupServer>.toSetupUiState(
    saved: SeerrCredentials?,
    app: SharedSetupApp,
    link: LinkState? = null,
): SetupUiState =
    when (this) {
        ConnectState.Loading -> SetupUiState.Loading
        is ConnectState.Address ->
            SetupUiState.Address(
                serverUrl = address,
                insecure = insecure,
                isInspecting = isInspecting,
                error = error.toSetupError()?.forAddress(address, app.received),
                cleartextAllowed = cleartextAllowed,
                handOff = app.handOff,
                needsLocalNetwork = needsLocalNetwork,
                code = app.code,
                received = app.received,
                canTryDemo = canTryDemo && !app.received,
            )
        is ConnectState.NotSetUp -> SetupUiState.NotSetUp(server = server.preview, isChecking = isChecking, error = error.toSetupError())
        is ConnectState.SignIn ->
            SetupUiState.SignIn(
                server = server.preview,
                form = form.toSetupForm(),
                isConnecting = isConnecting || app.resetBusy,
                link = link?.toLinkFlow(form.mode),
                error = error.toSetupError() ?: app.resetError ?: SetupError.HandOffSessionRejected.takeIf { app.handOffRejected },
                notice = app.notice,
                code = app.code,
                resetCoolingDown = app.resetCoolingDown,
            )
        ConnectState.Connected -> saved?.let { SetupUiState.Connected(it) } ?: SetupUiState.Loading
    }

/** The ids of the sign-in form's fields, in the order the screens' form keeps them. */
internal val SIGN_IN_FIELD_IDS = listOf(FIELD_API_KEY, FIELD_USERNAME, FIELD_EMAIL, FIELD_PASSWORD)

/** [this] with field [id] set to [value]. */
internal fun SignInForm.withField(
    id: String,
    value: String,
): SignInForm =
    when (id) {
        FIELD_API_KEY -> copy(apiKey = value)
        FIELD_USERNAME -> copy(username = value)
        FIELD_EMAIL -> copy(email = value)
        else -> copy(password = value)
    }

/** What field [id] holds, as the screens' form keeps it. */
internal fun SignInForm.field(id: String): String =
    when (id) {
        FIELD_API_KEY -> apiKey
        FIELD_USERNAME -> username
        FIELD_EMAIL -> email
        else -> password
    }

/** The machine's sign-in finished: counted under the mode's name, or as the demo. Never an address, a host or a user. */
internal fun ConnectEvent.report(analytics: Analytics) {
    if (this !is ConnectEvent.SignedIn) return
    analytics.reportSignIn(mode, success)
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

/** The code waiting to be approved, as the screens that still read [LinkFlow] show it: Plex's carries the page to open. */
internal fun LinkState.toLinkFlow(mode: SignInMode?): LinkFlow =
    if ((mode as? SeerrMode)?.mode == SeerrSignInMode.Plex && openUrl != null) {
        LinkFlow.Plex(code, openUrl.orEmpty(), launchPending)
    } else {
        LinkFlow.QuickConnect(code)
    }

/** How long Forgot password? waits after a reset link went out before it will ask for another. */
internal val RESET_COOLDOWN = 60.seconds
