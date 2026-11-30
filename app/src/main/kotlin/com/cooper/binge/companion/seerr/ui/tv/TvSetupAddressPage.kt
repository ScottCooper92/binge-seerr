package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.companion.sdk.attempt
import com.binge.designsystem.tv.component.TvButton
import com.binge.designsystem.tv.component.TvButtonShape
import com.binge.designsystem.tv.component.TvCheckboxRow
import com.binge.designsystem.tv.component.TvMethodList
import com.binge.designsystem.tv.component.TvMethodUi
import com.binge.designsystem.tv.component.TvPreviewImage
import com.binge.designsystem.tv.component.TvTextField
import com.binge.designsystem.tv.focus.TvArrivalFocus
import com.binge.designsystem.tv.focus.TvArrivalFocusEffect
import com.binge.designsystem.tv.focus.rememberTvArrivalFocus
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvSetupPage
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.awaitingConfirm
import com.cooper.binge.companion.seerr.ui.demoOffered
import com.cooper.binge.companion.seerr.ui.messageRes
import com.cooper.binge.companion.seerr.ui.setupError
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.homelab.core.uiandroid.connect.rememberAllowLocalNetwork
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The server step on a television: the ways to give the TV an address down the left, and what the chosen way shows in
 * the card. The code for the phone comes first, the address typed with the remote is the fallback for a network where
 * the phone can't reach the TV, and the demo is there for a viewer with no server. [onScan] is null when no code is on
 * offer, which leaves the typed address as the only way; [onType] leaves the code for the fallback.
 *
 * The page lands on the selected method, whatever the card holds, so the remote always starts in the same place.
 */
@Composable
internal fun TvSetupAddressPage(
    state: ConnectState.Address,
    ui: SeerrConnectUi,
    actions: SetupActions,
    modifier: Modifier,
    initialFocus: TvSetupFocus?,
    scanSelected: Boolean,
    onScan: (() -> Unit)?,
    onType: () -> Unit,
    lanPrefix: String?,
) {
    val arrival = rememberTvArrivalFocus()
    TvArrivalFocusEffect(arrival)
    // Right from a method enters the card at its first control, not at whichever sits level with the method.
    val cardEntry = remember { FocusRequester() }
    InspectionEndFocusEffect(state.isInspecting, arrival)
    // The demo has no state of the setup's own, so which method shows it is this page's to remember.
    var demoSelected by rememberSaveable { mutableStateOf(false) }
    val demoOffered = state.demoOffered(ui.received)
    val selected =
        when {
            demoSelected && demoOffered -> DEMO_KEY
            scanSelected -> SCAN_KEY
            else -> ADDRESS_KEY
        }
    // While the address waits on the local-network permission, asking for it is the way on: Continue could only fail (#1099).
    val allow = if (selected == ADDRESS_KEY && state.needsLocalNetwork) rememberAllowLocalNetwork(actions.onLocalNetworkChanged) else null
    TvSetupPage(
        eyebrow = stringResource(R.string.tv_setup_step_address),
        headline = stringResource(R.string.tv_setup_address_headline),
        body = stringResource(R.string.tv_setup_address_body),
        modifier = modifier,
        hosting = TvPageHosting.PreShell,
        cardEntry = cardEntry,
        methods = {
            TvMethodList(
                methods = addressMethods(offerScan = onScan != null, offerDemo = demoOffered),
                selectedKey = selected,
                onSelect = { key ->
                    demoSelected = key == DEMO_KEY
                    when (key) {
                        SCAN_KEY -> onScan?.invoke()
                        ADDRESS_KEY -> onType()
                        else -> actions.onCancelHandOff()
                    }
                },
                arrival = arrival,
            )
        },
        actions =
            when (selected) {
                ADDRESS_KEY -> {
                    { TvAddressWayOn(state, actions, initialFocus, allow?.let { it.shortLabel to it.run }) }
                }
                DEMO_KEY -> {
                    {
                        TvButton(
                            label = stringResource(R.string.setup_try_demo),
                            onClick = actions.onTryDemo,
                            style = TvButtonStyle.Primary,
                            enabled = !state.isInspecting,
                            shape = TvButtonShape.Rounded,
                            modifier = Modifier.focusRequester(cardEntry),
                        )
                    }
                }
                else -> null
            },
        messages = if (selected == ADDRESS_KEY) ({ TvSetupAddressNotes(state, ui) }) else null,
        // The code for the phone is centred in the card, with the whole card to grow into.
        centered = selected == SCAN_KEY || selected == DEMO_KEY,
    ) {
        when (selected) {
            DEMO_KEY -> TvDemoPreview()
            SCAN_KEY -> TvAddressCodeContent(state, ui, actions)
            else -> TvSetupAddressFields(state, actions, initialFocus, onDone = allow?.run, cardEntry, lanPrefix)
        }
    }
}

private const val SCAN_KEY = "scan"
private const val ADDRESS_KEY = "address"
private const val DEMO_KEY = "demo"

@Composable
private fun addressMethods(
    offerScan: Boolean,
    offerDemo: Boolean,
): List<TvMethodUi> =
    listOfNotNull(
        if (offerScan) {
            TvMethodUi(
                key = SCAN_KEY,
                label = stringResource(R.string.tv_setup_send_from_phone),
                icon = Icons.Filled.Smartphone,
                hint = stringResource(R.string.tv_setup_send_from_phone_hint),
            )
        } else {
            null
        },
        TvMethodUi(
            key = ADDRESS_KEY,
            label = stringResource(R.string.tv_setup_type_address),
            icon = Icons.Filled.Keyboard,
            hint = stringResource(R.string.tv_setup_type_address_hint),
        ),
        if (offerDemo) {
            TvMethodUi(
                key = DEMO_KEY,
                label = stringResource(R.string.setup_try_demo),
                icon = Icons.Filled.PlayCircle,
                hint = stringResource(R.string.tv_setup_try_demo_hint),
            )
        } else {
            null
        },
    )

/** The demo's home as a picture, and one line on what it is; Try the demo is centred under them. */
@Composable
private fun TvDemoPreview() {
    TvPreviewImage(
        painter = painterResource(R.drawable.tv_setup_demo_preview),
        contentDescription = stringResource(R.string.tv_setup_demo_preview_description),
    )
    Text(
        text = stringResource(R.string.setup_try_demo_note),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Puts the remote back where the page lands once an inspection ends on this page, as a failure does (#1044). The field
 * can't hold focus while it is disabled, and a disabled button that picks focus up keeps it when it is enabled again.
 */
@Composable
private fun InspectionEndFocusEffect(
    isInspecting: Boolean,
    arrival: TvArrivalFocus,
) {
    var inspected by remember { mutableStateOf(false) }
    LaunchedEffect(isInspecting) {
        if (isInspecting) {
            inspected = true
        } else if (inspected) {
            inspected = false
            attempt { arrival.requester.requestFocus() }
        }
    }
}

/** The field, and the opt-in that qualifies it directly under it for a plain-HTTP address (#907, #915). */
@Composable
private fun ColumnScope.TvSetupAddressFields(
    state: ConnectState.Address,
    actions: SetupActions,
    initialFocus: TvSetupFocus?,
    onDone: (() -> Unit)?,
    entry: FocusRequester,
    lanPrefix: String?,
) {
    // Above the field, for someone who doesn't know the address: where to find it, and this TV's own network to compare.
    Column(verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_xs))) {
        TvFormNote(stringResource(R.string.tv_setup_address_where), Modifier.fillMaxWidth())
        lanPrefix?.let { TvFormNote(stringResource(R.string.tv_setup_address_network, it), Modifier.fillMaxWidth()) }
    }
    TvTextField(
        value = state.address,
        onValueChange = actions.onEditAddress,
        label = stringResource(R.string.setup_server_url),
        enabled = !state.isInspecting,
        keyboardType = KeyboardType.Uri,
        fillWidth = true,
        // An empty field offers this TV's network as a start, as a hint rather than a value.
        placeholder = lanPrefix?.let { "http://$it." } ?: stringResource(AdminR.string.placeholder_server_url),
        initiallyFocused = initialFocus == TvSetupFocus.Address,
        modifier = Modifier.focusRequester(entry),
        onImeAction = {
            if (onDone != null) {
                onDone()
            } else if (state.canContinue) {
                actions.onInspect()
            }
        },
    )
    // A checkbox, not an action: Continue is what goes on once it is ticked (#915). An address a phone sent goes on by
    // itself once it is ticked, since the phone is already waiting (#907).
    if (state.insecure) {
        TvCheckboxRow(
            label = stringResource(R.string.setup_allow_cleartext),
            checked = state.cleartextAllowed,
            onCheckedChange = actions.onAllowCleartext,
            enabled = !state.isInspecting,
        )
    }
}

/** The way on under the field: Allow local network while the permission is wanted, else Continue (Checking… while it runs). */
@Composable
private fun RowScope.TvAddressWayOn(
    state: ConnectState.Address,
    actions: SetupActions,
    initialFocus: TvSetupFocus?,
    allow: Pair<Int, () -> Unit>?,
) {
    if (allow != null) {
        TvButton(
            label = stringResource(allow.first),
            onClick = allow.second,
            style = TvButtonStyle.Primary,
            initiallyFocused = initialFocus == TvSetupFocus.Continue,
            shape = TvButtonShape.Rounded,
        )
    } else {
        TvButton(
            label = stringResource(if (state.isInspecting) R.string.tv_setup_checking else R.string.setup_continue),
            onClick = actions.onInspect,
            style = TvButtonStyle.Primary,
            enabled = state.canContinue,
            initiallyFocused = initialFocus == TvSetupFocus.Continue,
            shape = TvButtonShape.Rounded,
            // Disabled, it is not a stop: the remote skips it until there is an address to continue with.
            modifier = Modifier.focusProperties { canFocus = state.canContinue },
        )
    }
}

/** What the card's message area says about the address: why it waits, its warning, a failed check, the permission's reason. */
@Composable
private fun TvSetupAddressNotes(
    state: ConnectState.Address,
    ui: SeerrConnectUi,
) {
    val note = Modifier.fillMaxWidth()
    // A plain-HTTP address has the opt-in to answer instead, and ticking it is the user going on (#907).
    if (state.awaitingConfirm(ui.received) && !state.insecure) {
        TvFormNote(stringResource(R.string.tv_setup_confirm_sent_address), modifier = note)
    }
    if (state.insecure) TvFormNote(stringResource(R.string.setup_insecure_warning), modifier = note, tone = TvFormNoteTone.Error)
    state.setupError(ui.received)?.let { error ->
        TvFormNote(stringResource(error.messageRes()), modifier = note, tone = TvFormNoteTone.Error)
    }
    // Said before the system prompt, so a permission dialog is never the first the user hears of it.
    if (state.needsLocalNetwork) TvFormNote(stringResource(R.string.setup_local_network_explanation), modifier = note)
}
