package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.users.settings.toUi
import com.cooper.homelab.core.presentation.editor.EditorState

/**
 * The status a television save-as-made row shows for [state]: the editor's failed write, which is a flag beside its write status and not
 * a status of it, and [refusal], the server's refusal of the last change, which takes over while it is on the page, with the words the
 * phone's snackbar uses for the same error. The row's switch has already been put back after a refusal.
 */
@Composable
internal fun tvSaveStatus(
    state: EditorState.Ready<*, *>,
    refusal: SeerrError? = null,
): SaveStatus =
    when {
        refusal != null -> SaveStatus.Refused(stringResource(refusal.messageRes()))
        state.saveFailed -> SaveStatus.Failed
        else -> state.saveStatus.toUi()
    }
