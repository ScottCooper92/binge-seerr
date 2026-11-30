package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.binge.designsystem.tv.component.TvTextField
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.SignInForm
import com.cooper.binge.companion.seerr.ui.label
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** The fields the chosen mode needs, and only those: a key, or an identity and a password. */
@Composable
internal fun TvModeFields(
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
