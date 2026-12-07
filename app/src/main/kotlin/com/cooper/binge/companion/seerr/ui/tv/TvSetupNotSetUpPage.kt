package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvCompactButton
import com.binge.designsystem.tv.component.TvFormNote
import com.binge.designsystem.tv.component.TvFormNoteTone
import com.binge.designsystem.tv.component.TvQrCode
import com.binge.designsystem.tv.focus.TvArrivalFocusEffect
import com.binge.designsystem.tv.focus.rememberTvArrivalFocus
import com.binge.designsystem.tv.focus.tvArrivalTarget
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.messageRes
import com.cooper.binge.companion.seerr.ui.notEncrypted
import com.cooper.binge.companion.seerr.ui.toSetupError
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.binge.designsystem.R as DesR
import com.binge.designsystem.tv.R as TvR

/**
 * A server that has not finished its first-run setup, on a television: which server it is, the message in place of the
 * tabs and a focusable Check again that reads it once more, on the left, and a QR code to the server's own setup page for
 * a phone on the right. Nothing here times out, so the message stays until the user acts.
 */
@Composable
internal fun TvSetupNotSetUpPage(
    state: ConnectState.NotSetUp<SetupServer>,
    actions: SetupActions,
    modifier: Modifier = Modifier,
) {
    val arrival = rememberTvArrivalFocus()
    TvArrivalFocusEffect(arrival)
    TvSignInTabsPage(
        headline = state.server.preview.title,
        modifier = modifier,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m))) {
                TvChangeServerButton(actions, leads = false, arrival = null)
            }
        },
        tabs = {},
    ) {
        NotSetUpBody(state, actions, Modifier.tvArrivalTarget(arrival))
    }
}

@Composable
private fun NotSetUpBody(
    state: ConnectState.NotSetUp<SetupServer>,
    actions: SetupActions,
    checkModifier: Modifier,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = dimensionResource(TvR.dimen.tv_overscan_horizontal)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_l), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
        ) {
            MessagePane(state, actions, checkModifier)
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
        ) {
            TvFormNote(stringResource(R.string.setup_not_set_up_scan), centered = true)
            TvQrCode(
                content = state.server.preview.baseUrl,
                contentDescription = stringResource(R.string.setup_not_set_up_qr_description),
                modifier = Modifier.size(dimensionResource(R.dimen.tv_setup_qr_size)),
            )
        }
    }
}

@Composable
private fun ColumnScope.MessagePane(
    state: ConnectState.NotSetUp<SetupServer>,
    actions: SetupActions,
    checkModifier: Modifier,
) {
    TvFormNote(state.server.preview.baseUrl, centered = true)
    if (state.server.preview.notEncrypted) {
        TvFormNote(
            stringResource(R.string.setup_not_encrypted),
            tone = TvFormNoteTone.Error,
            centered = true,
        )
    }
    TvFormNote(stringResource(R.string.setup_not_set_up_message), centered = true)
    state.error.toSetupError()?.let { error ->
        TvFormNote(stringResource(error.messageRes()), tone = TvFormNoteTone.Error, centered = true, maxLines = NOTE_MAX_LINES)
    }
    TvCompactButton(
        label = stringResource(R.string.setup_check_again),
        onClick = actions.onCheckAgain,
        loading = state.isChecking,
        style = TvButtonStyle.Primary,
        modifier = checkModifier,
    )
}
