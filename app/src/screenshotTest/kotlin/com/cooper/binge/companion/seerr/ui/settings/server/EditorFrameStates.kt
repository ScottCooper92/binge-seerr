package com.cooper.binge.companion.seerr.ui.settings.server

import com.binge.designsystem.SaveStatus
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.users.settings.ExtrasEditorUiState
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.editor.CommitState
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.WriteStatus

/** A frame names a state once, as the screen's data, and these read it as the library state of the screen's mode. */
internal fun <T, X> ExtrasEditorUiState<T, X>.toCommitState(): CommitState<T, X> =
    when (this) {
        ExtrasEditorUiState.Loading -> CommitState.Loading
        is ExtrasEditorUiState.Error -> CommitState.Failed(error.toFailure())
        is ExtrasEditorUiState.Ready -> CommitState.Ready(draft, saved, extras, committing = saving)
    }

internal fun <T, X> ExtrasEditorUiState<T, X>.toEditorState(): EditorState<T, X> =
    when (this) {
        ExtrasEditorUiState.Loading -> EditorState.Loading
        is ExtrasEditorUiState.Error -> EditorState.Failed(error.toFailure())
        is ExtrasEditorUiState.Ready ->
            EditorState.Ready(
                draft = draft,
                saved = saved,
                extras = extras,
                saveStatus =
                    when (saveStatus) {
                        SaveStatus.Saving -> WriteStatus.Saving
                        SaveStatus.Saved -> WriteStatus.Saved
                        else -> WriteStatus.Idle
                    },
                saveFailed = saveFailed,
            )
    }

private fun SeerrError.toFailure(): ServerFailure =
    when (this) {
        SeerrError.Unauthorized -> ServerFailure.SessionRejected
        else -> ServerFailure.ServerError
    }
