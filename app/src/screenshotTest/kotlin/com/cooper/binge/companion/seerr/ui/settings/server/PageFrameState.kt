package com.cooper.binge.companion.seerr.ui.settings.server

import com.binge.designsystem.SaveStatus
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.editor.CommitState
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.WriteStatus

/** What a frame names once: the data a screen shows, in the state the editor would be in, whichever library state the screen reads. */
internal sealed interface PageFrameState<out T, out X> {
    data object Loading : PageFrameState<Nothing, Nothing>

    data class Error(
        val error: SeerrError,
    ) : PageFrameState<Nothing, Nothing>

    data class Ready<T, X>(
        val draft: T,
        val saved: T,
        val extras: X,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val saveStatus: SaveStatus = SaveStatus.Idle,
    ) : PageFrameState<T, X>
}

/** A frame names a state once, as the screen's data, and these read it as the library state of the screen's mode. */
internal fun <T, X> PageFrameState<T, X>.toCommitState(): CommitState<T, X> =
    when (this) {
        PageFrameState.Loading -> CommitState.Loading
        is PageFrameState.Error -> CommitState.Failed(error.toFailure())
        is PageFrameState.Ready -> CommitState.Ready(draft, saved, extras, committing = saving)
    }

internal fun <T, X> PageFrameState<T, X>.toEditorState(): EditorState<T, X> =
    when (this) {
        PageFrameState.Loading -> EditorState.Loading
        is PageFrameState.Error -> EditorState.Failed(error.toFailure())
        is PageFrameState.Ready ->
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
