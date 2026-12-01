package com.cooper.binge.companion.seerr.ui.handoff

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.binge.designsystem.component.BingeTabRow
import com.binge.designsystem.component.BingeTextField
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.label
import com.cooper.binge.companion.seerr.ui.savedLoginRequest
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** The sign-in modes the TV offers, as tabs: each shows different fields below, so this switches content rather than narrowing a list. */
@Composable
internal fun SendModeTabs(
    modes: List<SeerrSignInMode>,
    selected: SeerrSignInMode,
    onSelect: (SeerrSignInMode) -> Unit,
) {
    BingeTabRow(
        tabs = modes.map { it.label(null) },
        selectedIndex = modes.indexOf(selected),
        onSelect = { index -> onSelect(modes[index]) },
        // The fields below already sit inside the sheet's gutter, so the row takes none of its own.
        edgePadding = dimensionResource(R.dimen.setup_mode_tabs_edge_padding),
    )
}

/**
 * The fields of [form]'s mode, as the phone's own sign-in has them. Each edit goes to [onEdit]; [onSend] is the keyboard's Done,
 * which sends only while the form can be sent and no send is under way.
 */
@Composable
internal fun SendModeFields(
    form: SendCredentialsForm,
    isSending: Boolean,
    onEdit: (SendCredentialsForm.() -> SendCredentialsForm) -> Unit,
    onSend: () -> Unit,
) {
    val submit = { if (form.canSubmit && !isSending) onSend() }
    when (form.mode) {
        // No content type: the key is the server's, not an account credential, and offering to save
        // it as this user's password is how a password manager ends up holding the wrong secret.
        SeerrSignInMode.ApiKey -> {
            BingeTextField(
                value = form.apiKey,
                label = stringResource(R.string.setup_api_key),
                secret = true,
                // Supporting rather than a placeholder: it has to stay readable while the user goes to fetch the key.
                supporting = stringResource(R.string.setup_api_key_hint),
                imeAction = ImeAction.Done,
                onDone = submit,
                onValueChange = { value -> onEdit { copy(apiKey = value) } },
            )
            // An API key is the server's own, so it carries the administrator's reach to every host this
            // companion admits; the user is told before they hand it over (#684).
            Text(
                stringResource(R.string.setup_api_key_admin_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SeerrSignInMode.Local -> {
            OutlinedTextField(
                value = form.email,
                onValueChange = { value -> onEdit { copy(email = value) } },
                label = { Text(stringResource(AdminR.string.setup_email)) },
                placeholder = { Text(stringResource(AdminR.string.placeholder_email)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                // Both types: the local account is an email address and it is also the username the
                // saved login is filed under.
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.EmailAddress + ContentType.Username }
                        .savedLoginRequest { login -> onEdit { copy(email = login.id, password = login.password) } },
            )
            PasswordField(form, onEdit, submit)
        }
        SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> {
            OutlinedTextField(
                value = form.username,
                onValueChange = { value -> onEdit { copy(username = value) } },
                label = { Text(stringResource(AdminR.string.setup_username)) },
                placeholder = { Text(stringResource(AdminR.string.setup_username_placeholder, form.mode.label(null))) },
                singleLine = true,
                // A plain text field is autocorrected, and a rewritten username fails sign-in with no visible cause.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentType = ContentType.Username }
                        .savedLoginRequest { login -> onEdit { copy(username = login.id, password = login.password) } },
            )
            PasswordField(form, onEdit, submit)
        }
        SeerrSignInMode.Plex -> Text(stringResource(R.string.setup_plex_hint), style = MaterialTheme.typography.bodyMedium)
        SeerrSignInMode.QuickConnect -> Text(stringResource(R.string.setup_quick_connect_hint), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PasswordField(
    form: SendCredentialsForm,
    onEdit: (SendCredentialsForm.() -> SendCredentialsForm) -> Unit,
    onDone: () -> Unit,
) {
    BingeTextField(
        value = form.password,
        label = stringResource(AdminR.string.setup_password),
        secret = true,
        contentType = ContentType.Password,
        imeAction = ImeAction.Done,
        onDone = onDone,
        onValueChange = { value -> onEdit { copy(password = value) } },
    )
}
