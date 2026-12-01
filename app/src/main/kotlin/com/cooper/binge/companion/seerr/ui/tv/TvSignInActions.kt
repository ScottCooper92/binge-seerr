package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.DISABLED_ALPHA
import com.binge.designsystem.tv.component.TvButton
import com.binge.designsystem.tv.component.TvButtonShape
import com.binge.designsystem.tv.focus.tvEntryFocusGroup
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.canRequestReset
import com.cooper.binge.companion.seerr.ui.canSubmit
import com.cooper.binge.companion.seerr.ui.isSigningIn
import com.cooper.binge.companion.seerr.ui.seerrMode
import com.cooper.binge.companion.seerr.ui.setupServer
import com.cooper.binge.companion.seerr.ui.submitLabelRes
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/** Whether the commit can be pressed: nothing is in flight, and the form has what the mode needs. */
private fun SeerrConnectUi.canCommit(step: ConnectState.SignIn<SetupServer>): Boolean = !isSigningIn(step) && link == null && step.canSubmit

internal val CodeModes = setOf(SeerrSignInMode.QuickConnect, SeerrSignInMode.Plex)

/**
 * The sign-in step's buttons, centred under the fields: the commit, and beside it Forgot password? on a local account of
 * a server that can mail a reset link (#1037). That one asks for the link at once for the email typed, as the phone's
 * button does.
 */
@Composable
internal fun TvSignInActions(
    step: ConnectState.SignIn<SetupServer>,
    ui: SeerrConnectUi,
    actions: SetupActions,
    initialFocus: TvSetupFocus?,
    entry: FocusRequester? = null,
) {
    // Down from the fields lands on the commit, not on whichever button sits nearer the middle of the field above.
    val commit = remember { FocusRequester() }
    Row(
        modifier = Modifier.tvEntryFocusGroup(commit),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
    ) {
        if (step.seerrMode == SeerrSignInMode.Local && step.setupServer.canResetPassword) {
            val canReset = step.canRequestReset && !ui.isSigningIn(step) && ui.link == null && !ui.resetCoolingDown
            TvButton(
                label = stringResource(R.string.setup_forgot_password),
                onClick = actions.onRequestPasswordReset,
                style = TvButtonStyle.Secondary,
                enabled = canReset,
                shape = TvButtonShape.Rounded,
                modifier = Modifier.alpha(if (canReset) 1f else DISABLED_ALPHA),
            )
        }
        TvSignInCommit(step, ui, actions, ui.canCommit(step), initialFocus, entry, commit)
    }
}

/** The sign-in step's commit: Sign in, or Try again on a code tab after a failure. */
@Composable
private fun TvSignInCommit(
    step: ConnectState.SignIn<SetupServer>,
    ui: SeerrConnectUi,
    actions: SetupActions,
    canCommit: Boolean,
    initialFocus: TvSetupFocus?,
    entry: FocusRequester?,
    commit: FocusRequester,
) {
    val label =
        when {
            ui.isSigningIn(step) -> R.string.tv_setup_connecting
            // The code tabs show this button only after a failure or a Back, when what it does is ask again.
            step.seerrMode in CodeModes -> UiR.string.action_try_again
            else -> step.seerrMode.submitLabelRes()
        }
    TvButton(
        label = stringResource(label),
        onClick = actions.onConnect,
        style = TvButtonStyle.Primary,
        enabled = canCommit,
        shape = TvButtonShape.Rounded,
        initiallyFocused = initialFocus == TvSetupFocus.Connect,
        // Dimmed as a whole, so it can't be read as the outlined button it replaces. Its label's width, so Forgot password?
        // beside it keeps room for its own in the card.
        modifier =
            (entry?.let { Modifier.focusRequester(it) } ?: Modifier)
                .focusRequester(commit)
                .alpha(if (canCommit) 1f else DISABLED_ALPHA),
    )
}
