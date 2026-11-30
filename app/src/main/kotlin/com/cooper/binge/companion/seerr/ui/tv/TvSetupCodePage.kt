package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.handoff.HandOffSignInModes
import com.cooper.binge.companion.seerr.ui.AddressHandOff
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupError
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.isSigningIn
import com.cooper.binge.companion.seerr.ui.messageRes
import com.cooper.binge.companion.seerr.ui.setupError
import com.cooper.binge.companion.seerr.ui.setupServer
import com.cooper.binge.companion.seerr.ui.signInError
import com.cooper.homelab.core.presentation.connect.ConnectState

/** Lines the status under the code always takes, so a longer message never moves what is above it. */
private const val STATUS_LINES = 2

/**
 * The server step's code tab: the code for the phone, and a line under it saying where things are. The server
 * address and the sign-in both happen on the phone, in the Seerr app or the page the code opens; the TV only shows the
 * code and follows along.
 */
@Composable
internal fun ColumnScope.TvAddressCodeContent(
    state: ConnectState.Address,
    ui: SeerrConnectUi,
    actions: SetupActions,
) {
    // The code ends when the app goes to the background; bring one back when the page is shown again.
    val needsCode = ui.code == null && ui.handOff !is AddressHandOff.Unavailable && !state.isInspecting
    LaunchedEffect(needsCode) { if (needsCode) actions.onStartHandOff() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { actions.onCancelHandOff() }
    val unavailable = ui.handOff as? AddressHandOff.Unavailable
    val (status, isError) = codeStatus(AddressStatus(state, ui), null, hasCode = ui.code != null)
    TvHandOffContent(handOff = unavailable ?: ui.code, preparing = needsCode) {
        Text(
            text = status,
            style = MaterialTheme.typography.titleMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = STATUS_LINES,
            maxLines = STATUS_LINES,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** What the code tab's status line reads off the address step: the step, the hand-off beside it and the error as the page says it. */
private class AddressStatus(
    val state: ConnectState.Address,
    ui: SeerrConnectUi,
) {
    val handOff: AddressHandOff? = ui.handOff
    val error: SetupError? = state.setupError(ui.received)
}

/** What the code tab's status line reads off the sign-in step: the server, whether an attempt is running, and the error as the page says it. */
private class SignInStatus(
    step: ConnectState.SignIn<SetupServer>,
    ui: SeerrConnectUi,
) {
    val server: SetupServer = step.setupServer
    val isConnecting: Boolean = ui.isSigningIn(step)
    val error: SetupError? = ui.signInError(step)
}

/** What the line under the code says, and whether it is a problem. */
@Composable
private fun codeStatus(
    address: AddressStatus?,
    signIn: SignInStatus?,
    hasCode: Boolean,
): Pair<String, Boolean> =
    when {
        signIn != null -> {
            val server = signIn.server.title
            when {
                signIn.isConnecting -> stringResource(R.string.tv_setup_status_signing_in, server) to false
                signIn.error != null -> stringResource(signIn.error.messageRes()) to true
                signIn.server.modes.none { it in HandOffSignInModes } ->
                    stringResource(R.string.tv_setup_status_found_on_tv, server) to false
                else -> stringResource(R.string.tv_setup_status_found, server) to false
            }
        }
        address == null -> "" to false
        address.handOff is AddressHandOff.Unavailable -> "" to false
        address.state.isInspecting -> stringResource(R.string.tv_setup_status_checking) to false
        address.error != null -> stringResource(address.error.messageRes()) to true
        // The card says it is getting a code ready, in the code's place.
        !hasCode -> "" to false
        else -> stringResource(R.string.tv_setup_status_waiting) to false
    }

/** The sign-in step's code tab: the code for the phone and the line under it, with no page around them. */
@Composable
internal fun ColumnScope.TvSignInCodeContent(
    step: ConnectState.SignIn<SetupServer>,
    ui: SeerrConnectUi,
    actions: SetupActions,
) {
    // The sign-in step keeps the address's code, or opens one if the address was typed.
    LaunchedEffect(Unit) { actions.onOfferSignInCode() }
    val (status, isError) = codeStatus(address = null, signIn = SignInStatus(step, ui), hasCode = ui.code != null)
    TvHandOffContent(handOff = ui.code, preparing = false) {
        Text(
            text = status,
            style = MaterialTheme.typography.titleMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = STATUS_LINES,
            maxLines = STATUS_LINES,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
