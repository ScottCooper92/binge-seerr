package com.cooper.binge.companion.seerr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * The requests whose sheet a title page has already opened, so a page built anew does not open it again. The tab shell parks
 * the pages beside the hub when another tab is shown and builds them again on return, which drops an entry's own saved state;
 * this lives on the host instead. It is backed by a [SavedStateHandle], so it survives the process being killed as the
 * entry's own flag did. A request is [forget]-ed when the user opens it again, and everything is [clear]-ed when the
 * session ends.
 */
internal class OpenedRequests(
    private val state: SavedStateHandle,
) : ViewModel() {
    private val ids: Set<Int> get() = state.get<ArrayList<Int>>(KEY)?.toSet().orEmpty()

    /** Whether the sheet of request [id] has been opened since the user last asked for it. */
    fun isOpened(id: Int): Boolean = id in ids

    fun markOpened(id: Int) {
        state[KEY] = ArrayList(ids + id)
    }

    /** Called where the user asks for request [id] again, so its sheet opens once more. */
    fun forget(id: Int) {
        state[KEY] = ArrayList(ids - id)
    }

    fun clear() {
        state[KEY] = ArrayList<Int>()
    }

    private companion object {
        const val KEY = "opened-requests"
    }
}

internal val LocalOpenedRequests = compositionLocalOf<OpenedRequests> { error("The host provides the opened requests") }

@Composable
internal fun rememberOpenedRequests(): OpenedRequests = viewModel<OpenedRequests>()
