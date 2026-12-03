package com.cooper.binge.companion.seerr.ui.settings.server

import com.cooper.homelab.core.presentation.editor.CommitState
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.WriteStatus

/**
 * What a page's tests read of either editor, a create form's [CommitState] or an existing record's [EditorState], so one test
 * covers a page in both modes.
 */
internal sealed interface PageState<out T, out X> {
    data object Loading : PageState<Nothing, Nothing>

    data object Failed : PageState<Nothing, Nothing>

    data class Ready<T, X>(
        val draft: T,
        val saved: T,
        val extras: X,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val saveStatus: WriteStatus = WriteStatus.Idle,
    ) : PageState<T, X> {
        val dirty: Boolean get() = draft != saved
    }
}

internal fun <T, X> CommitState<T, X>.toPage(): PageState<T, X> =
    when (this) {
        CommitState.Loading -> PageState.Loading
        is CommitState.Failed -> PageState.Failed
        is CommitState.Ready -> PageState.Ready(draft, saved, extras, saving = committing)
    }

internal fun <T, X> EditorState<T, X>.toPage(): PageState<T, X> =
    when (this) {
        EditorState.Loading -> PageState.Loading
        is EditorState.Failed -> PageState.Failed
        is EditorState.Ready -> PageState.Ready(draft, saved, extras, saveFailed = saveFailed, saveStatus = saveStatus)
    }
