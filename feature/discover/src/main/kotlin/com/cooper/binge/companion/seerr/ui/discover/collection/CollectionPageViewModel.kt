package com.cooper.binge.companion.seerr.ui.discover.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.collection.CollectionDetails
import com.cooper.binge.companion.seerr.discover.collection.CollectionRepository
import com.cooper.binge.companion.seerr.discover.overlaid
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtrasSource
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.telemetry.operationFailed
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.CrashBreadcrumbs
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import com.cooper.homelab.core.telemetry.NoOpCrashBreadcrumbs
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CollectionPageUiState {
    data object Loading : CollectionPageUiState

    data class Error(
        val error: SeerrError,
    ) : CollectionPageUiState

    /**
     * [mayRequest] and [mayBlock] are false until the viewer's rights are read, so the Request button and the menu appear only for
     * one who may use them.
     */
    data class Ready(
        val collection: CollectionDetails,
        val mayRequest: Boolean = false,
        val mayBlock: Boolean = false,
        val requestSheetOpen: Boolean = false,
        val confirmingBlock: Boolean = false,
        val changing: Boolean = false,
    ) : CollectionPageUiState
}

sealed interface CollectionPageEvent {
    /** A request went through, for the screen's snackbar. */
    data class Requested(
        val result: RequestResult,
    ) : CollectionPageEvent

    /** The server blocked or unblocked the collection, for the screen's snackbar. */
    data class Changed(
        val blocked: Boolean,
    ) : CollectionPageEvent

    data class Failed(
        val error: SeerrError,
    ) : CollectionPageEvent
}

/** The collection page. Detail keyed on an id, so it loads once and `Lazily` is the policy. */
@HiltViewModel(assistedFactory = CollectionPageViewModel.Factory::class)
class CollectionPageViewModel
    @AssistedInject
    constructor(
        private val repository: CollectionRepository,
        private val analytics: Analytics = NoOpAnalytics,
        private val crashBreadcrumbs: CrashBreadcrumbs = NoOpCrashBreadcrumbs,
        @Assisted private val id: Int,
        private val statuses: TitleStatusStore = TitleStatusStore(),
        private val extras: HubTitleExtrasSource = HubTitleExtrasSource { _, _ -> null },
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(id: Int): CollectionPageViewModel
        }

        private val state = MutableStateFlow<CollectionPageUiState>(CollectionPageUiState.Loading)
        val uiState: StateFlow<CollectionPageUiState> = state.asStateFlow()

        private val eventFlow = MutableSharedFlow<CollectionPageEvent>(extraBufferCapacity = 1)
        val events: SharedFlow<CollectionPageEvent> = eventFlow.asSharedFlow()

        init {
            load()
            // A request, block or removal made anywhere moves the films' statuses here without a read (#2354).
            viewModelScope.launch {
                statuses.statuses.collect { held -> updateReady { it.copy(collection = it.collection.overlaid(held)) } }
            }
        }

        /** A film's own details for a television card, whose rating the title page shows; null where the read failed. */
        suspend fun titleExtras(
            kind: TitleKind,
            tmdbId: Int,
        ): HubTitleExtras? = extras.load(kind, tmdbId)

        fun load() {
            state.value = CollectionPageUiState.Loading
            viewModelScope.launch {
                attempt { repository.collection(id) }.fold(
                    onSuccess = {
                        state.value = CollectionPageUiState.Ready(it)
                        loadRights()
                    },
                    onFailure = { state.value = CollectionPageUiState.Error(it.toSeerrError()) },
                )
            }
        }

        /** The sheet opens only for a viewer who may request and while a film is still open to request. */
        fun openRequestSheet() = updateReady { if (it.mayRequest && it.collection.toRequest > 0) it.copy(requestSheetOpen = true) else it }

        /** Closing the sheet reads the collection again, since a refused send may mean the server's state moved under the page. */
        fun closeRequestSheet() {
            updateReady { it.copy(requestSheetOpen = false) }
            viewModelScope.launch {
                attempt { repository.collection(id) }.onSuccess { fresh -> updateReady { it.copy(collection = fresh) } }
            }
        }

        /** The server answered a request: the sheet closes and the page reads the collection again, so its statuses move. */
        fun requested(result: RequestResult) {
            eventFlow.tryEmit(CollectionPageEvent.Requested(result))
            closeRequestSheet()
        }

        /** Blocking asks first; unblocking is undone as easily as it is done, so it goes straight through. */
        fun askBlock() = updateReady { if (it.mayBlock && !it.collection.blocked) it.copy(confirmingBlock = true) else it }

        fun dismissBlock() = updateReady { it.copy(confirmingBlock = false) }

        fun setBlocked(blocked: Boolean) {
            val ready = state.value as? CollectionPageUiState.Ready ?: return
            if (!ready.mayBlock || ready.changing) return
            updateReady { it.copy(confirmingBlock = false, changing = true) }
            crashBreadcrumbs.key("collection_id", id.toString())
            crashBreadcrumbs.log(if (blocked) "blocking collection" else "unblocking collection")
            viewModelScope.launch {
                attempt { repository.setBlocked(id, blocked) }.fold(
                    onSuccess = {
                        val action = if (blocked) "collection_blocked" else "collection_unblocked"
                        analytics.event(AnalyticsEvents.BLOCKLIST_CHANGED, mapOf(AnalyticsEvents.PARAM_ACTION to action))
                        attempt { repository.collection(id) }.onSuccess { fresh -> updateReady { it.copy(collection = fresh) } }
                        eventFlow.tryEmit(CollectionPageEvent.Changed(blocked))
                    },
                    onFailure = {
                        analytics.operationFailed(if (blocked) "block_collection" else "unblock_collection", it, repository.serverProfile())
                        eventFlow.tryEmit(CollectionPageEvent.Failed(it.toSeerrError()))
                    },
                )
                updateReady { it.copy(changing = false) }
            }
        }

        private fun loadRights() {
            viewModelScope.launch {
                attempt { repository.mayRequest() }.onSuccess { may -> updateReady { it.copy(mayRequest = may) } }
            }
            viewModelScope.launch {
                attempt { repository.mayBlock() }.onSuccess { may -> updateReady { it.copy(mayBlock = may) } }
            }
        }

        private fun updateReady(change: (CollectionPageUiState.Ready) -> CollectionPageUiState.Ready) {
            state.update { if (it is CollectionPageUiState.Ready) change(it) else it }
        }
    }
