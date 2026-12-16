package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.binge.designsystem.DISABLED_ALPHA
import com.binge.designsystem.component.BingeAdaptiveSheet
import com.binge.designsystem.component.BingeConfirmDialog
import com.binge.designsystem.component.BingeFilledButton
import com.binge.designsystem.component.BingeOutlinedButton
import com.binge.designsystem.component.BingeSheetKind
import com.binge.designsystem.component.BingeTextField
import com.binge.designsystem.component.ExpressiveIconButton
import com.binge.designsystem.component.ItemGroup
import com.binge.designsystem.component.ListItem
import com.binge.designsystem.component.SnackbarMessageKind
import com.binge.designsystem.component.showSnackbar
import com.binge.designsystem.paneBackOrNull
import com.binge.designsystem.resolvedContentInset
import com.binge.designsystem.resolvedContentPadding
import com.binge.designsystem.template.BingeScreenScaffold
import com.binge.designsystem.template.ScreenBar
import com.binge.designsystem.template.ScreenBody
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.ui.SetupLinkSheet
import com.cooper.binge.companion.seerr.ui.savedLoginRequest
import com.cooper.binge.companion.seerr.ui.state.DialogMessage
import com.cooper.binge.companion.seerr.ui.state.ErrorScreen
import com.cooper.binge.companion.seerr.ui.state.MessageDialogHost
import com.cooper.binge.companion.seerr.ui.state.SettingsRowsSkeleton
import com.cooper.binge.companion.seerr.ui.state.dialogMessage
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.needsDialog
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.icon
import com.cooper.binge.companion.seerr.ui.users.labelRes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import com.binge.designsystem.R as DesR

class LinkedAccountsActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onLinkPlex: () -> Unit,
    val onUnlinkPlex: () -> Unit,
    val onLinkQuickConnect: () -> Unit,
    val onLinkMediaServer: (username: String, password: String) -> Unit,
    val onUnlinkMediaServer: () -> Unit,
    val onPlexLaunched: () -> Unit,
    val onCancelLink: () -> Unit,
)

/**
 * The linked accounts page: a row per account the server can link, each with its link or
 * unlink. Linking Plex goes through the browser; the media server takes a password or, where
 * the server offers it, Quick Connect. Unlinking is behind a confirm.
 */
@Composable
fun LinkedAccountsScreen(
    state: LinkedAccountsUiState,
    events: Flow<LinkedAccountsEvent>,
    actions: LinkedAccountsActions,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var dialog by remember { mutableStateOf<DialogMessage?>(null) }
    MessageDialogHost(dialog) { dialog = null }
    LaunchedEffect(events) {
        events.collectLatest { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val (message, kind) =
                when (event) {
                    is LinkedAccountsEvent.UnlinkRefused -> {
                        dialog =
                            DialogMessage(
                                resources.getString(R.string.user_settings_unlink_refused_title),
                                if (event.offerCredentialsStep) {
                                    resources.getString(R.string.user_settings_unlink_refused_body, event.reason)
                                } else {
                                    event.reason
                                },
                            )
                        return@collectLatest
                    }
                    LinkedAccountsEvent.Linked -> R.string.user_settings_linked_done to SnackbarMessageKind.Confirmation
                    LinkedAccountsEvent.Unlinked -> R.string.user_settings_unlinked_done to SnackbarMessageKind.Confirmation
                    LinkedAccountsEvent.LinkExpired -> R.string.setup_error_link_expired to SnackbarMessageKind.Error
                    is LinkedAccountsEvent.Failed -> {
                        if (event.error.needsDialog()) {
                            dialog = event.error.dialogMessage(resources)
                            return@collectLatest
                        }
                        event.error.messageRes() to SnackbarMessageKind.Error
                    }
                }
            snackbarHostState.showSnackbar(resources.getString(message), kind)
        }
    }
    BingeScreenScaffold(
        title = stringResource(R.string.user_settings_page_linked),
        onBack = paneBackOrNull(actions.onBack),
        bar = ScreenBar.Small,
        snackbarHostState = snackbarHostState,
    ) { padding ->
        ScreenBody(padding) { inner ->
            when (state) {
                LinkedAccountsUiState.Loading -> SettingsRowsSkeleton(Modifier.padding(inner))
                is LinkedAccountsUiState.Error ->
                    ErrorScreen(error = state.error, modifier = Modifier.padding(inner), onRetry = actions.onRetry)
                is LinkedAccountsUiState.Ready -> LinkedAccountsContent(state, actions, contentPadding = inner)
            }
        }
    }
}

@Composable
private fun LinkedAccountsContent(
    state: LinkedAccountsUiState.Ready,
    actions: LinkedAccountsActions,
    contentPadding: PaddingValues,
) {
    var unlinking by rememberSaveable { mutableStateOf<UserOrigin?>(null) }
    var linkingMediaServer by rememberSaveable { mutableStateOf(false) }
    val rows =
        listOfNotNull(
            state.plex?.let { account ->
                accountRow(account, state.busy, state.canUnlink, onLink = actions.onLinkPlex, onUnlink = { unlinking = UserOrigin.Plex })
            },
            state.mediaServer?.let { account ->
                accountRow(account, state.busy, state.canUnlink, onLink = { linkingMediaServer = true }, onUnlink = {
                    unlinking =
                        account.origin
                })
            },
        )
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        ItemGroup(
            title = stringResource(R.string.user_settings_linked_group),
            rows = rows,
            modifier = Modifier.padding(resolvedContentPadding(vertical = resolvedContentInset())),
            belowRows = {
                GroupMessage(stringResource(R.string.user_settings_linked_hint), error = false)
                // A linked account with no Unlink beside it says why, rather than looking like a control that went missing.
                if (!state.canUnlink && (state.plex?.linked == true || state.mediaServer?.linked == true)) {
                    GroupMessage(
                        stringResource(
                            if (state.plex !=
                                null
                            ) {
                                R.string.user_settings_unlink_primary_admin
                            } else {
                                R.string.user_settings_unlink_primary_admin_media_server
                            },
                        ),
                        error = false,
                    )
                }
            },
        )
    }
    unlinking?.let { origin ->
        BingeConfirmDialog(
            title = stringResource(R.string.user_settings_unlink_title, stringResource(origin.labelRes())),
            message = stringResource(R.string.user_settings_unlink_message),
            confirmLabel = stringResource(R.string.user_settings_unlink),
            destructive = true,
            onConfirm = {
                unlinking = null
                if (origin == UserOrigin.Plex) actions.onUnlinkPlex() else actions.onUnlinkMediaServer()
            },
            onDismissRequest = { unlinking = null },
        )
    }
    val mediaServer = state.mediaServer
    if (linkingMediaServer && mediaServer != null) {
        MediaServerLinkSheet(
            origin = mediaServer.origin,
            canQuickConnect = state.canQuickConnect,
            onQuickConnect = {
                linkingMediaServer = false
                actions.onLinkQuickConnect()
            },
            onLink = { username, password ->
                linkingMediaServer = false
                actions.onLinkMediaServer(username, password)
            },
            onDismiss = { linkingMediaServer = false },
        )
    }
    state.link?.let { link -> SetupLinkSheet(link, actions.onPlexLaunched, actions.onCancelLink) }
}

@Composable
private fun accountRow(
    account: LinkedAccount,
    busy: Boolean,
    canUnlink: Boolean,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
): ListItem =
    ListItem(
        icon = account.origin.icon(),
        label = stringResource(account.origin.labelRes()),
        detail =
            when {
                !account.linked -> stringResource(R.string.user_settings_not_linked)
                account.linkedAs != null -> stringResource(R.string.user_settings_linked_as, account.linkedAs)
                else -> stringResource(R.string.user_settings_linked)
            },
        clickable = false,
        // The server always refuses to unlink the primary administrator, and a Plex link on a server that is not Plex's.
        trailingContent =
            if (!account.manageable || (account.linked && !canUnlink)) null else linkButton(account.linked, busy, onLink, onUnlink),
    )

/** One button for both directions, so the tone follows which one it currently is. */
private fun linkButton(
    linked: Boolean,
    busy: Boolean,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
): @Composable () -> Unit =
    {
        // The icon takes an explicit tint, which the disabled colour never reaches, so a busy row dims it here.
        val tone = if (linked) MaterialTheme.colorScheme.error else LocalContentColor.current
        ExpressiveIconButton(
            onClick = if (linked) onUnlink else onLink,
            icon = if (linked) Icons.Filled.LinkOff else Icons.Filled.Link,
            contentDescription = stringResource(if (linked) R.string.user_settings_unlink else R.string.user_settings_link),
            enabled = !busy,
            tint = if (busy) tone.copy(alpha = DISABLED_ALPHA) else tone,
        )
    }

/** How to link the media server's account: its own credentials, or Quick Connect where the server has it. */
@Composable
private fun MediaServerLinkSheet(
    origin: UserOrigin,
    canQuickConnect: Boolean,
    onQuickConnect: () -> Unit,
    onLink: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Held above the sheet: it composes its content in a different place across the expanded breakpoint.
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    BingeAdaptiveSheet(kind = BingeSheetKind.Task, onDismissRequest = onDismiss) {
        MediaServerLinkContent(
            origin = origin,
            canQuickConnect = canQuickConnect,
            username = username,
            password = password,
            onUsernameChange = { username = it },
            onPasswordChange = { password = it },
            onCredentials = { id, secret ->
                username = id
                password = secret
            },
            onQuickConnect = onQuickConnect,
            onLink = onLink,
        )
    }
}

/** [MediaServerLinkSheet]'s body without its window, for a frame. The typed credentials are the caller's. */
@Composable
fun MediaServerLinkContent(
    origin: UserOrigin,
    canQuickConnect: Boolean,
    username: String,
    password: String,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCredentials: (String, String) -> Unit,
    onQuickConnect: () -> Unit,
    onLink: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(dimensionResource(DesR.dimen.screen_content_inset)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
    ) {
        Text(
            stringResource(R.string.user_settings_link_sheet_title, stringResource(origin.labelRes())),
            style = MaterialTheme.typography.titleLarge,
        )
        if (canQuickConnect) {
            BingeOutlinedButton(
                label = stringResource(R.string.user_settings_link_quick_connect),
                onClick = onQuickConnect,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BingeTextField(
            value = username,
            label = stringResource(R.string.setup_username),
            modifier =
                Modifier.savedLoginRequest { login -> onCredentials(login.id, login.password) },
            keyboardType = VerbatimKeyboard.keyboardType,
            autoCorrect = VerbatimKeyboard.autoCorrectEnabled ?: true,
            placeholder = stringResource(R.string.setup_username_placeholder, stringResource(origin.labelRes())),
            contentType = ContentType.Username,
            onValueChange = { onUsernameChange(it) },
        )
        BingeTextField(
            value = password,
            label = stringResource(R.string.setup_password),
            secret = true,
            contentType = ContentType.Password,
            imeAction = ImeAction.Done,
            onDone = { if (username.isNotBlank() && password.isNotBlank()) onLink(username, password) },
            onValueChange = { onPasswordChange(it) },
        )
        BingeFilledButton(
            label = stringResource(R.string.user_settings_link),
            onClick = { onLink(username, password) },
            enabled = username.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
