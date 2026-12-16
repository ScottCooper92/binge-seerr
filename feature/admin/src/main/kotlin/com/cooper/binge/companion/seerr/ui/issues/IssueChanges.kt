package com.cooper.binge.companion.seerr.ui.issues

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * An issue was resolved, reopened or deleted, for the list that shows it. The issue's page and the list are separate
 * entries, and two panes keep the list on screen beside the page, so the list never hears of the change by being shown
 * again (#3244). The page says so here, and the list refreshes in place.
 */
@Singleton
class IssueChanges
    @Inject
    constructor() {
        private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = CHANGE_BUFFER)
        val changes: SharedFlow<Unit> = changed.asSharedFlow()

        /** An issue moved between the list's filters, or off it. */
        fun changed() {
            changed.tryEmit(Unit)
        }

        private companion object {
            const val CHANGE_BUFFER = 8
        }
    }
