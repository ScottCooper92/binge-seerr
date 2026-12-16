package com.cooper.binge.companion.seerr.ui.requests

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A request was moderated, for the list that shows it. The request's page and the list are separate entries, and two
 * panes keep the list on screen beside the page, so the list never hears of the change by being shown again (#3251).
 * The page says so here, and the list refreshes in place.
 */
@Singleton
class RequestChanges
    @Inject
    constructor() {
        private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = CHANGE_BUFFER)
        val changes: SharedFlow<Unit> = changed.asSharedFlow()

        /** A request moved between the list's filters, or off it. */
        fun changed() {
            changed.tryEmit(Unit)
        }

        private companion object {
            const val CHANGE_BUFFER = 8
        }
    }
