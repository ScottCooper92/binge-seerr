package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.binge.designsystem.tv.component.TvCompactButton
import com.binge.designsystem.tv.component.TvMethodList
import com.binge.designsystem.tv.component.TvMethodUi
import com.binge.designsystem.tv.component.TvTextField
import com.binge.designsystem.tv.focus.TvArrivalFocus
import com.binge.designsystem.tv.focus.TvArrivalFocusEffect
import com.binge.designsystem.tv.focus.rememberTvArrivalFocus
import com.binge.designsystem.tv.focus.tvArrivalTarget
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvSetupIdentity
import com.binge.designsystem.tv.template.TvSetupPage
import com.binge.designsystem.tv.template.TvSetupTone
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupNotice
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.SetupUiState
import com.cooper.binge.companion.seerr.ui.SignInForm
import com.cooper.binge.companion.seerr.ui.awaitingCleartextConsent
import com.cooper.binge.companion.seerr.ui.awaitingConfirm
import com.cooper.binge.companion.seerr.ui.editionLabel
import com.cooper.binge.companion.seerr.ui.label
import com.cooper.binge.companion.seerr.ui.messageRes
import com.cooper.binge.companion.seerr.ui.toSignInState
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** The control a preview seeds as focused; production passes null and the page lands where it lands. */
internal enum class TvSetupFocus { Address, Continue, Credential, Connect }

/**
 * The two steps to a connection, on a television: the address, then the sign-ins a remote can finish.
 * The same ViewModel and the same connect state ([SeerrConnectUi]) as the phone's setup. Quick Connect and Plex both
 * finish elsewhere rather than typed — a code approved in another Jellyfin app, or typed at
 * plex.tv/link — so the television only has to show the code and wait. [backStepsToAddress] is the first-run setup's: Back from a
 * sign-in method returns to the address.
 */
@Composable
internal fun TvSetupScreen(
    ui: SeerrConnectUi,
    actions: SetupActions,
    modifier: Modifier = Modifier,
    initialFocus: TvSetupFocus? = null,
    offerHandOff: Boolean = false,
    backStepsToAddress: Boolean = false,
    lanPrefix: String? = rememberTvLanPrefix(),
) {
    val step = ui.state
    // An address from a phone waits on this screen's form for the user to go on, not on the code page (#907, #1084).
    val awaitingTv =
        (step as? ConnectState.Address)?.let { it.awaitingConfirm(ui.received) || it.awaitingCleartextConsent(ui.received) } == true
    // The phone does the setup; typing with the remote is the fallback, chosen on purpose and left on purpose.
    var manual by rememberSaveable { mutableStateOf(!offerHandOff || awaitingTv) }
    LaunchedEffect(awaitingTv) { if (awaitingTv) manual = true }
    // Back steps back (#2628), in one press. First-run setup ([backStepsToAddress]) goes from sign-in to the address, as Change
    // server does; where it is off, this screen does not take Back, so the edit overlay's own handler closes the overlay and the
    // reconnect page, a root, leaves the app. The address is the first step, so Back leaves it.
    BackHandler(enabled = backStepsToAddress && step is ConnectState.SignIn && ui.link == null) { actions.onChangeServer() }
    when (step) {
        // The home swaps to the connected plate on the credentials landing; this is the frame in between.
        ConnectState.Loading, ConnectState.Connected -> TvLoadingPlate(modifier = modifier)
        is ConnectState.NotSetUp -> TvSetupNotSetUpPage(state = step, actions = actions, modifier = modifier)
        is ConnectState.SignIn ->
            TvSetupSignInStep(
                state = ui.toSignInState(step),
                actions = actions,
                modifier = modifier,
                initialFocus = initialFocus,
                scanSelected = offerHandOff && !manual,
                onScan = if (offerHandOff) ({ manual = false }) else null,
                onType = { manual = true },
                backStepsToAddress = backStepsToAddress,
            )
        is ConnectState.Address ->
            TvSetupAddressPage(
                state = step,
                ui = ui,
                actions = actions,
                modifier = modifier,
                initialFocus = initialFocus,
                scanSelected = offerHandOff && !manual,
                onScan = if (offerHandOff) ({ manual = false }) else null,
                onType = {
                    manual = true
                    actions.onCancelHandOff()
                },
                lanPrefix = lanPrefix,
            )
    }
}

/**
 * The sign-ins a remote can finish — which, now, is all of them. A key or an account typed on
 * screen; Quick Connect, whose code is approved in any Jellyfin app the user is already signed
 * into; and Plex, whose code is typed at plex.tv/link on another device rather than opened in a
 * browser this surface does not have. The television only has to show a code and wait either way.
 */
internal val SeerrSignInMode.finishableOnTv: Boolean
    get() =
        when (this) {
            SeerrSignInMode.ApiKey, SeerrSignInMode.Local, SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> true
            SeerrSignInMode.QuickConnect, SeerrSignInMode.Plex -> true
        }

@Composable
private fun TvSetupSignInStep(
    state: SetupUiState.SignIn,
    actions: SetupActions,
    modifier: Modifier,
    initialFocus: TvSetupFocus?,
    scanSelected: Boolean = false,
    onScan: (() -> Unit)? = null,
    onType: () -> Unit = {},
    backStepsToAddress: Boolean = false,
) {
    val offered = state.server.modes.filter { it.finishableOnTv }
    // The form opens on the server's first mode, which may be one this surface cannot finish.
    val modeOffered = state.form.mode in offered
    LaunchedEffect(modeOffered, offered) {
        if (!modeOffered && offered.isNotEmpty()) actions.onEditForm { copy(mode = offered.first()) }
    }
    val arrival = rememberTvArrivalFocus()
    TvArrivalFocusEffect(arrival)
    // Right from a method enters the card at its first control, not at whichever sits level with the method.
    val cardEntry = remember { FocusRequester() }
    val mintsCode = !scanSelected && state.form.mode in CodeModes
    var requested by remember(mintsCode, state.form.mode) { mutableStateOf(false) }
    // The code is asked for as the tab is settled on, with no timer: leaving the tab cancels whatever it asked for (below).
    LaunchedEffect(mintsCode, state.form.mode) {
        if (mintsCode) {
            requested = true
            actions.onConnect()
        }
    }
    WaitingCodeBackHandler(waiting = state.link != null, actions = actions, backStepsToAddress = backStepsToAddress)
    // Put up by the app itself when the server rejected the session (#810): it says so, then the same methods.
    val rejected = state.notice == SetupNotice.SessionRejected
    val methods = signInMethods(state, offered, offerScan = onScan != null)
    // Connecting while the request is pending or in flight; a code abandoned with Back is neither, so it gets the commit.
    val connecting = mintsCode && state.error == null && (!requested || state.isConnecting)
    val showsForm = state.link == null && !scanSelected && offered.isNotEmpty() && !connecting
    // A code, or a state that takes the form's place (signing in, no mode this TV can finish), is centred in the card.
    val codeShown = scanSelected || state.link != null || connecting || offered.isEmpty()
    TvSetupPage(
        eyebrow = stringResource(if (rejected) R.string.hub_unauthorized_headline else R.string.tv_setup_step_sign_in),
        tone = if (rejected) TvSetupTone.Attention else TvSetupTone.Step,
        headline = state.server.title,
        identity =
            TvSetupIdentity(detail = stringResource(R.string.tv_setup_server_identity, state.server.editionLabel(), state.server.baseUrl)),
        body = if (rejected) stringResource(SetupNotice.SessionRejected.messageRes()) else null,
        methodsLabel = stringResource(R.string.tv_setup_methods_label_sign_in),
        modifier = modifier,
        hosting = TvPageHosting.PreShell,
        cardEntry = cardEntry,
        // Where Change server is on every method, so the remote finds it without looking.
        footer = { TvSignInFooter(actions, leadArrival = arrival.takeIf { methods.isEmpty() }) },
        methods = {
            TvMethodList(
                methods = methods,
                selectedKey = if (scanSelected) SCAN_KEY else state.form.mode.name,
                onSelect = { key -> selectSignInMethod(key, state, actions, offered, onScan, onType) },
                arrival = arrival.takeIf { methods.isNotEmpty() },
            )
        },
        actions =
            if (showsForm) {
                // A code method has no field, so after a failure its Try again is where right enters the card.
                { TvSignInActions(state, actions, initialFocus, cardEntry.takeIf { state.form.mode in CodeModes }) }
            } else {
                null
            },
        messages = if (codeShown) null else ({ TvSignInMessages(state, showsForm = showsForm, rejected = rejected) }),
        centered = codeShown,
    ) {
        TvSignInBody(state, actions, offered, scanSelected, connecting, initialFocus, cardEntry)
    }
}

/** Change server, and Sign out where the app put this page up for a session the server rejected. [leadArrival] is set when there is no method to land on. */
@Composable
private fun TvSignInFooter(
    actions: SetupActions,
    leadArrival: TvArrivalFocus?,
) {
    TvChangeServerButton(actions, leads = leadArrival != null, arrival = leadArrival)
    actions.onDisconnect?.let { disconnect ->
        TvCompactButton(label = stringResource(R.string.hub_disconnect), onClick = disconnect, style = TvButtonStyle.TextDestructive)
    }
}

/** Moving onto a method selects it. Leaving one leaves its code behind, whether it has come back yet or is still being asked for. */
private fun selectSignInMethod(
    key: String,
    state: SetupUiState.SignIn,
    actions: SetupActions,
    offered: List<SeerrSignInMode>,
    onScan: (() -> Unit)?,
    onType: () -> Unit,
) {
    if (state.link != null || state.form.mode in CodeModes) actions.onCancelLink()
    if (key == SCAN_KEY) {
        onScan?.invoke()
    } else {
        offered.firstOrNull { it.name == key }?.let { mode ->
            onType()
            actions.onEditForm { copy(mode = mode) }
        }
    }
}

/** The card's message area: the attempt's error under the form, and a notice other than the rejection the page already says. */
@Composable
private fun TvSignInMessages(
    state: SetupUiState.SignIn,
    showsForm: Boolean,
    rejected: Boolean,
) {
    val note = Modifier.fillMaxWidth()
    if (showsForm) state.error?.let { error -> TvFormNote(stringResource(error.messageRes()), note, TvFormNoteTone.Error) }
    state.notice?.takeUnless { rejected }?.let { notice -> TvFormNote(stringResource(notice.messageRes()), note, notice.tone) }
}

/**
 * Back abandons a code that is [waiting], as Cancel does, rather than leaving the app with the link still open. First-run setup
 * leaves the step in the same press: the code is cancelled as part of going back to the address.
 */
@Composable
private fun WaitingCodeBackHandler(
    waiting: Boolean,
    actions: SetupActions,
    backStepsToAddress: Boolean,
) {
    BackHandler(enabled = waiting) {
        actions.onCancelLink()
        if (backStepsToAddress) actions.onChangeServer()
    }
}

/** The step's methods: the phone first where a code is on offer, then each mode this TV can finish. */
@Composable
private fun signInMethods(
    state: SetupUiState.SignIn,
    offered: List<SeerrSignInMode>,
    offerScan: Boolean,
): List<TvMethodUi> =
    listOfNotNull(
        if (offerScan) {
            TvMethodUi(key = SCAN_KEY, label = stringResource(R.string.tv_setup_send_from_phone), icon = Icons.Filled.Smartphone)
        } else {
            null
        },
    ) + offered.map { mode -> TvMethodUi(key = mode.name, label = mode.label(state.server), icon = mode.tvIcon) }

/** What the chosen method shows in the card: its waiting code, the code for the phone, a busy state, or the fields it needs. */
@Composable
private fun ColumnScope.TvSignInBody(
    state: SetupUiState.SignIn,
    actions: SetupActions,
    offered: List<SeerrSignInMode>,
    scanSelected: Boolean,
    connecting: Boolean,
    initialFocus: TvSetupFocus?,
    cardEntry: FocusRequester,
) {
    when {
        state.link != null -> TvSetupLinkContent(state.link)
        scanSelected -> TvSignInCodeContent(state, actions)
        offered.isEmpty() -> TvFormNote(stringResource(R.string.tv_setup_no_modes_here), Modifier.fillMaxWidth(), centered = true)
        connecting -> TvFormNote(stringResource(R.string.tv_setup_connecting), Modifier.fillMaxWidth(), centered = true)
        else ->
            TvModeFields(
                form = state.form,
                server = state.server,
                onEdit = actions.onEditForm,
                credentialFocused = initialFocus == TvSetupFocus.Credential,
                onDone = actions.onConnect,
                entry = cardEntry,
            )
    }
}

private const val SCAN_KEY = "scan"

/**
 * The way back to the address, pinned at the foot of the page. A label alone, in the destructive colour: it drops the
 * server and what was set up on it. With no mode this TV can finish and no code tab it is the only way on, so it
 * [leads] and the page lands on it.
 */
@Composable
internal fun TvChangeServerButton(
    actions: SetupActions,
    leads: Boolean,
    arrival: TvArrivalFocus?,
) {
    TvCompactButton(
        label = stringResource(R.string.setup_change_server),
        onClick = actions.onChangeServer,
        style = if (leads) TvButtonStyle.Primary else TvButtonStyle.TextDestructive,
        modifier = arrival?.let { Modifier.tvArrivalTarget(it) } ?: Modifier,
    )
}

/** The fields the chosen mode needs, and only those: a key, or an identity and a password. */
@Composable
private fun TvModeFields(
    form: SignInForm,
    server: SetupServer,
    onEdit: (SignInForm.() -> SignInForm) -> Unit,
    credentialFocused: Boolean,
    onDone: () -> Unit = {},
    entry: FocusRequester? = null,
) {
    val first = entry?.let { Modifier.focusRequester(it) } ?: Modifier
    when (form.mode) {
        SeerrSignInMode.ApiKey -> {
            TvTextField(
                value = form.apiKey,
                onValueChange = { value -> onEdit { copy(apiKey = value) } },
                label = stringResource(R.string.setup_api_key),
                secret = true,
                keyboardType = KeyboardType.Password,
                // No content type: the key is the server's, not an account credential.
                initiallyFocused = credentialFocused,
                modifier = first,
                fillWidth = true,
                onImeAction = { if (form.canSubmit) onDone() },
            )
            // TvTextField has no supporting slot, and this has to stay readable while the user
            // fetches the key — so it is the note the page already uses for what it wants said.
            TvFormNote(stringResource(R.string.setup_api_key_hint), Modifier.fillMaxWidth())
            TvFormNote(stringResource(R.string.setup_api_key_admin_note), Modifier.fillMaxWidth())
        }
        SeerrSignInMode.Local -> {
            TvTextField(
                value = form.email,
                onValueChange = { value -> onEdit { copy(email = value) } },
                label = stringResource(AdminR.string.setup_email),
                placeholder = stringResource(AdminR.string.placeholder_email),
                keyboardType = KeyboardType.Email,
                // Both types: the local account is an email address and it is also the username the
                // saved login is filed under.
                contentType = ContentType.EmailAddress + ContentType.Username,
                initiallyFocused = credentialFocused,
                modifier = first,
                fillWidth = true,
            )
            TvPasswordField(form, onEdit, onDone)
        }
        SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> {
            TvTextField(
                value = form.username,
                onValueChange = { value -> onEdit { copy(username = value) } },
                label = stringResource(AdminR.string.setup_username),
                placeholder = stringResource(AdminR.string.setup_username_placeholder, form.mode.label(server)),
                autoCorrect = false,
                contentType = ContentType.Username,
                initiallyFocused = credentialFocused,
                modifier = first,
                fillWidth = true,
            )
            TvPasswordField(form, onEdit, onDone)
        }
        // Neither needs typed fields: pressing Connect below mints its code, and the plate above takes over.
        SeerrSignInMode.Plex, SeerrSignInMode.QuickConnect -> Unit
    }
}

@Composable
private fun TvPasswordField(
    form: SignInForm,
    onEdit: (SignInForm.() -> SignInForm) -> Unit,
    onDone: () -> Unit,
) {
    TvTextField(
        value = form.password,
        onValueChange = { value -> onEdit { copy(password = value) } },
        label = stringResource(AdminR.string.setup_password),
        secret = true,
        keyboardType = KeyboardType.Password,
        contentType = ContentType.Password,
        fillWidth = true,
        onImeAction = { if (form.canSubmit) onDone() },
    )
}

/** A reset email that went is good news; a session the server rejected is only the reason the form is up. */
private val SetupNotice.tone: TvFormNoteTone
    get() =
        when (this) {
            SetupNotice.ResetEmailSent -> TvFormNoteTone.Success
            SetupNotice.SessionRejected -> TvFormNoteTone.Neutral
        }
