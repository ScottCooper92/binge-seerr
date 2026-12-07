package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.binge.designsystem.tv.component.TvFormNote
import com.binge.designsystem.tv.component.TvTextField
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.FIELD_API_KEY
import com.cooper.binge.companion.seerr.ui.FIELD_EMAIL
import com.cooper.binge.companion.seerr.ui.FIELD_PASSWORD
import com.cooper.binge.companion.seerr.ui.FIELD_USERNAME
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.canSubmit
import com.cooper.binge.companion.seerr.ui.label
import com.cooper.binge.companion.seerr.ui.seerrMode
import com.cooper.binge.companion.seerr.ui.setupServer
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.homelab.core.presentation.connect.SignInForm as ConnectForm

/** The fields the chosen mode needs, and only those: a key, or an identity and a password. */
@Composable
internal fun TvModeFields(
    step: ConnectState.SignIn<SetupServer>,
    onEdit: (id: String, value: String) -> Unit,
    credentialFocused: Boolean,
    onDone: () -> Unit = {},
    entry: FocusRequester? = null,
) {
    val first = entry?.let { Modifier.focusRequester(it) } ?: Modifier
    val form = step.form
    val mode = step.seerrMode
    val canSubmit = step.canSubmit
    when (mode) {
        SeerrSignInMode.ApiKey -> {
            TvTextField(
                value = form.value(FIELD_API_KEY),
                onValueChange = { value -> onEdit(FIELD_API_KEY, value) },
                label = stringResource(R.string.setup_api_key),
                secret = true,
                keyboardType = KeyboardType.Password,
                // No content type: the key is the server's, not an account credential.
                initiallyFocused = credentialFocused,
                modifier = first,
                fillWidth = true,
                onImeAction = { if (canSubmit) onDone() },
            )
            // TvTextField has no supporting slot, and this has to stay readable while the user
            // fetches the key — so it is the note the page already uses for what it wants said.
            TvFormNote(stringResource(R.string.setup_api_key_hint), Modifier.fillMaxWidth(), maxLines = NOTE_MAX_LINES)
            TvFormNote(stringResource(R.string.setup_api_key_admin_note), Modifier.fillMaxWidth(), maxLines = NOTE_MAX_LINES)
        }
        SeerrSignInMode.Local -> {
            TvTextField(
                value = form.value(FIELD_EMAIL),
                onValueChange = { value -> onEdit(FIELD_EMAIL, value) },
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
            TvPasswordField(form, canSubmit, onEdit, onDone)
        }
        SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> {
            TvTextField(
                value = form.value(FIELD_USERNAME),
                onValueChange = { value -> onEdit(FIELD_USERNAME, value) },
                label = stringResource(AdminR.string.setup_username),
                placeholder = stringResource(AdminR.string.setup_username_placeholder, mode.label(step.setupServer)),
                autoCorrect = false,
                contentType = ContentType.Username,
                initiallyFocused = credentialFocused,
                modifier = first,
                fillWidth = true,
            )
            TvPasswordField(form, canSubmit, onEdit, onDone)
        }
        // Neither needs typed fields: pressing Connect below mints its code, and the plate above takes over.
        SeerrSignInMode.Plex, SeerrSignInMode.QuickConnect -> Unit
    }
}

@Composable
private fun TvPasswordField(
    form: ConnectForm,
    canSubmit: Boolean,
    onEdit: (id: String, value: String) -> Unit,
    onDone: () -> Unit,
) {
    TvTextField(
        value = form.value(FIELD_PASSWORD),
        onValueChange = { value -> onEdit(FIELD_PASSWORD, value) },
        label = stringResource(AdminR.string.setup_password),
        secret = true,
        keyboardType = KeyboardType.Password,
        contentType = ContentType.Password,
        fillWidth = true,
        onImeAction = { if (canSubmit) onDone() },
    )
}
