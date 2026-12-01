package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.homelab.core.presentation.connect.ConnectState
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull

/*
 * What the view model tests assert on: the connect machine's step as the screens read it, through the same helpers they use
 * (`setupError`, `signInError`, `canSubmit`, `awaitingConfirm`), so a test checks the real mapping and not a copy of it.
 */

/** The address step, with what sits beside it in [SeerrConnectUi]. */
internal class AddressRead(
    private val ui: SeerrConnectUi,
    private val step: ConnectState.Address,
) {
    val serverUrl: String get() = step.address
    val insecure: Boolean get() = step.insecure
    val cleartextAllowed: Boolean get() = step.cleartextAllowed
    val isInspecting: Boolean get() = step.isInspecting
    val needsLocalNetwork: Boolean get() = step.needsLocalNetwork
    val error: SetupError? get() = step.setupError(ui.received)
    val canTryDemo: Boolean get() = step.demoOffered(ui.received)
    val canContinue: Boolean get() = serverUrl.isNotBlank() && !isInspecting && (!insecure || cleartextAllowed)
    val received: Boolean get() = ui.received
    val handOff: AddressHandOff? get() = ui.handOff
    val code: AddressHandOff.Listening? get() = ui.code
    val awaitingConfirm: Boolean get() = step.awaitingConfirm(ui.received)
    val awaitingCleartextConsent: Boolean get() = step.awaitingCleartextConsent(ui.received)
}

/** The sign-in form's fields under the mode the machine chose. */
internal data class FormRead(
    val mode: SeerrSignInMode,
    val apiKey: String,
    val username: String,
    val email: String,
    val password: String,
    val canSubmit: Boolean,
)

/** The sign-in step, with what sits beside it in [SeerrConnectUi]. */
internal class SignInRead(
    private val ui: SeerrConnectUi,
    private val step: ConnectState.SignIn<SetupServer>,
) {
    val server: SetupServer get() = step.setupServer
    val form: FormRead
        get() =
            FormRead(
                mode = step.seerrMode,
                apiKey = step.form.value(FIELD_API_KEY),
                username = step.form.value(FIELD_USERNAME),
                email = step.form.value(FIELD_EMAIL),
                password = step.form.value(FIELD_PASSWORD),
                canSubmit = step.canSubmit,
            )
    val isConnecting: Boolean get() = ui.isSigningIn(step)
    val link: LinkFlow? get() = ui.link?.toLinkFlow(step.form.mode)
    val error: SetupError? get() = ui.signInError(step)
    val notice: SetupNotice? get() = ui.notice
    val code: AddressHandOff.Listening? get() = ui.code
    val resetCoolingDown: Boolean get() = ui.resetCoolingDown
}

/** A server that said it has not finished its first-run setup. */
internal class NotSetUpRead(
    val server: SetupServer,
    val isChecking: Boolean,
    val error: SetupError?,
)

internal fun SeerrConnectUi.addressRead(): AddressRead? =
    state.let { step -> if (step is ConnectState.Address) AddressRead(this, step) else null }

internal fun SeerrConnectUi.signInRead(): SignInRead? =
    state.let { step -> if (step is ConnectState.SignIn) SignInRead(this, step) else null }

internal fun SeerrConnectUi.notSetUpRead(): NotSetUpRead? =
    state.let { step ->
        if (step is ConnectState.NotSetUp) NotSetUpRead(step.server.preview, step.isChecking, step.error.toSetupError()) else null
    }

internal suspend fun SharedSetupViewModel.awaitAddress(match: (AddressRead) -> Boolean = { true }): AddressRead =
    connectUi.mapNotNull { it.addressRead() }.first(match)

internal suspend fun SharedSetupViewModel.awaitSignIn(match: (SignInRead) -> Boolean = { true }): SignInRead =
    connectUi.mapNotNull { it.signInRead() }.first(match)

internal suspend fun SharedSetupViewModel.awaitNotSetUp(match: (NotSetUpRead) -> Boolean = { true }): NotSetUpRead =
    connectUi.mapNotNull { it.notSetUpRead() }.first(match)

/** The machine reads connected once the credentials are saved: the connection's own, once it is stored. */
internal suspend fun SharedSetupViewModel.awaitConnected(connection: SeerrConnection): SeerrCredentials {
    connectUi.first { it.state is ConnectState.Connected }
    return connection.credentials.filterNotNull().first()
}

/** Fills the sign-in form: the method first, then each field given, as the screens do. */
internal fun SharedSetupViewModel.fill(
    mode: SeerrSignInMode? = null,
    apiKey: String? = null,
    username: String? = null,
    email: String? = null,
    password: String? = null,
) {
    mode?.let(::selectMode)
    apiKey?.let { editField(FIELD_API_KEY, it) }
    username?.let { editField(FIELD_USERNAME, it) }
    email?.let { editField(FIELD_EMAIL, it) }
    password?.let { editField(FIELD_PASSWORD, it) }
}
