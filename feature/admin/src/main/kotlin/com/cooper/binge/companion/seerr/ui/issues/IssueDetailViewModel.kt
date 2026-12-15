package com.cooper.binge.companion.seerr.ui.issues

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.IssueStore
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.seerr.TitleCache
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.ui.Ticker
import com.cooper.binge.companion.seerr.ui.minuteClock
import com.cooper.homelab.core.review.NoReviewSignals
import com.cooper.homelab.core.review.ReviewSignalSink
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.CrashBreadcrumbs
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import com.cooper.homelab.core.telemetry.NoOpCrashBreadcrumbs
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One issue as a page: the report, the thread, and the composer. Posting is optimistic: the
 * comment shows at once as a pending row, the server's confirmed copy takes its place when the
 * post lands, and a failed one stays in the outbox with a retry, an edit or a drop. Editing or
 * deleting a comment on the server reloads the page.
 */
@HiltViewModel(assistedFactory = IssueDetailViewModel.Factory::class)
class IssueDetailViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        private val titles: TitleCache,
        private val store: IssueStore,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        @Assisted private val issueId: Int,
        private val analytics: Analytics = NoOpAnalytics,
        private val crashBreadcrumbs: CrashBreadcrumbs = NoOpCrashBreadcrumbs,
        private val savedState: SavedStateHandle = SavedStateHandle(),
        private val minuteTicker: Ticker = Ticker(),
        private val reviewSignals: ReviewSignalSink = NoReviewSignals,
        private val issueChanges: IssueChanges = IssueChanges(),
    ) : ViewModel() {
        var clock: () -> Long = System::currentTimeMillis

        /** The thread's "2 minutes ago" is worded against this, moved on each minute while the page shows (#1239). */
        private val now = MutableStateFlow(clock())
        private var ticker: Job? = null

        private val state = MutableStateFlow<IssueDetailUiState>(IssueDetailUiState.Loading)
        val uiState: StateFlow<IssueDetailUiState> = state.asStateFlow()

        private val eventChannel = Channel<IssueDetailEvent>(Channel.BUFFERED)

        /** A buffered channel, so a result sent while the activity is being recreated waits for the next collector. */
        val events: Flow<IssueDetailEvent> = eventChannel.receiveAsFlow()

        private val outbox =
            IssueCommentOutbox(issueId, connection, viewModelScope, dispatcher, state, analytics, crashBreadcrumbs)

        private val edits =
            IssueCommentEdits(
                issueId,
                connection,
                viewModelScope,
                dispatcher,
                state,
                analytics,
                crashBreadcrumbs,
                reloadAfterWrite = ::reloadAfterWrite,
                report = eventChannel::send,
            )

        init {
            reload()
        }

        /** The thread's relative times count down while the page shows, and no longer. */
        fun setScreenVisible(visible: Boolean) {
            ticker?.cancel()
            ticker = null
            if (!visible) return
            ticker =
                viewModelScope.launch(dispatcher) {
                    minuteClock(clock, minuteTicker).collect { time ->
                        now.value = time
                        state.updateReady { it.copy(now = time) }
                    }
                }
        }

        /**
         * A pull: re-reads the issue and swaps it in, keeping the draft, the outbox and any edit not yet sent. A failed read
         * leaves the page as it is and says so in the usual message, where [reload] on a showing page says nothing.
         */
        fun refresh() {
            if ((state.value as? IssueDetailUiState.Ready)?.isRefreshing != false) return
            state.updateReady { it.copy(isRefreshing = true) }
            viewModelScope.launch(dispatcher) {
                val result = attempt { connection.issueDetail(issueId, titles) }
                state.updateReady { ready ->
                    val fresh = result.getOrNull()?.let { detail -> ready.unsentEdits.fold(detail) { shown, edit -> shown.withEdit(edit) } }
                    ready.copy(detail = fresh ?: ready.detail, isRefreshing = false)
                }
                result.exceptionOrNull()?.let { eventChannel.trySend(IssueDetailEvent.Failed(it.toSeerrError())) }
            }
        }

        fun reload() {
            state.update { current ->
                when (current) {
                    is IssueDetailUiState.Ready -> current
                    is IssueDetailUiState.Seeded -> current.copy(error = null)
                    else -> IssueDetailUiState.Loading
                }
            }
            viewModelScope.launch(dispatcher) {
                seedFromCache()
                attempt { connection.issueDetail(issueId, titles) }
                    .onSuccess { detail ->
                        state.update { current ->
                            val ready = current as? IssueDetailUiState.Ready
                            IssueDetailUiState.Ready(
                                detail = detail,
                                // A comment half typed when the process was killed comes back in the composer (#1026).
                                draft = ready?.draft ?: savedState.get<String>(COMMENT_DRAFT_KEY).orEmpty(),
                                outbox = ready?.outbox.orEmpty(),
                                now = now.value,
                            )
                        }
                    }.onFailure { failure ->
                        // A page already showing keeps its stale issue rather than blanking to the error.
                        state.update { current ->
                            when (current) {
                                is IssueDetailUiState.Ready -> current
                                is IssueDetailUiState.Seeded -> current.copy(error = failure.toSeerrError())
                                else -> IssueDetailUiState.Error(failure.toSeerrError())
                            }
                        }
                    }
            }
        }

        /** Shows the cached row's header in place of the skeleton, if a list has the issue and nothing has landed yet. */
        private suspend fun seedFromCache() {
            if (state.value !is IssueDetailUiState.Loading) return
            val item = attempt { store.byId(issueId)?.toIssueItem() }.getOrNull() ?: return
            state.update { current -> if (current is IssueDetailUiState.Loading) IssueDetailUiState.Seeded(item) else current }
        }

        fun setDraft(text: String) {
            state.updateReady { it.copy(draft = text) }
            savedState[COMMENT_DRAFT_KEY] = text
        }

        /** The draft goes into the outbox and the send runs behind it; the composer clears at once. */
        fun postComment() {
            outbox.post()
            if ((state.value as? IssueDetailUiState.Ready)?.draft.isNullOrEmpty()) savedState.remove<String>(COMMENT_DRAFT_KEY)
        }

        fun retryOutbox(localId: Long) = outbox.retry(localId)

        fun editOutbox(
            localId: Long,
            message: String,
        ) = outbox.edit(localId, message)

        fun dropOutbox(localId: Long) = outbox.drop(localId)

        /** Saves an edit to a comment as it is made (#930); see [IssueCommentEdits]. */
        fun editComment(
            commentId: Int,
            message: String,
        ) = edits.edit(commentId, message)

        fun retryEdit() = edits.retry()

        /** Resolves an open issue or reopens a resolved one; the cached row moves with it, so the browser agrees at once. */
        fun toggleStatus() {
            val ready = state.value as? IssueDetailUiState.Ready ?: return
            if (ready.action != IssueAction.None || ready.commentAction != CommentAction.None || !ready.detail.canResolve) return
            val resolving = ready.detail.item.status == IssueStatus.Open
            state.value = ready.copy(action = IssueAction.UpdatingStatus)
            crashBreadcrumbs.key("issue_id", issueId.toString())
            crashBreadcrumbs.log(if (resolving) "resolving issue" else "reopening issue")
            viewModelScope.launch(dispatcher) {
                attempt {
                    connection.api().setIssueStatus(issueId, if (resolving) STATUS_RESOLVED else STATUS_OPEN)
                    store.updateStatus(issueId, (if (resolving) IssueStatus.Resolved else IssueStatus.Open).name)
                }.onSuccess {
                    issueChanges.changed()
                    val reloadFailure = reloadAfterWrite()
                    if (reloadFailure == null) reportStatusChange(analytics, reviewSignals, resolving)
                    eventChannel.send(
                        reloadFailure?.let { IssueDetailEvent.Failed(it.toSeerrError()) }
                            ?: (if (resolving) IssueDetailEvent.IssueResolved else IssueDetailEvent.IssueReopened),
                    )
                }.onFailure { failure ->
                    state.updateReady { it.copy(action = IssueAction.None) }
                    eventChannel.send(IssueDetailEvent.Failed(failure.toSeerrError()))
                }
            }
        }

        /** Removes the report and its whole thread; the page has nothing left to show, so it pops. */
        fun deleteIssue() {
            val ready = state.value as? IssueDetailUiState.Ready ?: return
            if (ready.action != IssueAction.None || ready.commentAction != CommentAction.None || !ready.detail.canDelete) return
            state.value = ready.copy(action = IssueAction.Deleting)
            crashBreadcrumbs.key("issue_id", issueId.toString())
            crashBreadcrumbs.log("deleting issue")
            viewModelScope.launch(dispatcher) {
                attempt {
                    connection.api().deleteIssue(issueId)
                    store.delete(issueId)
                }.onSuccess {
                    issueChanges.changed()
                    analytics.event(AnalyticsEvents.ISSUE_MODERATED, mapOf(AnalyticsEvents.PARAM_ACTION to "deleted"))
                    eventChannel.send(IssueDetailEvent.IssueDeleted)
                }.onFailure { failure ->
                    state.updateReady { it.copy(action = IssueAction.None) }
                    eventChannel.send(IssueDetailEvent.Failed(failure.toSeerrError()))
                }
            }
        }

        fun deleteComment(commentId: Int) {
            val ready = state.value as? IssueDetailUiState.Ready ?: return
            if (ready.commentAction != CommentAction.None || ready.action != IssueAction.None) return
            state.value = ready.copy(commentAction = CommentAction.Deleting(commentId))
            crashBreadcrumbs.key("issue_id", issueId.toString())
            crashBreadcrumbs.key("comment_id", commentId.toString())
            crashBreadcrumbs.log("deleting comment on issue")
            viewModelScope.launch(dispatcher) {
                attempt { connection.api().deleteIssueComment(commentId) }
                    .onSuccess {
                        // The comment is gone, so an edit still owed to it can never land.
                        state.updateReady { it.copy(unsentEdits = it.unsentEdits.filter { unsent -> unsent.commentId != commentId }) }
                        val reloadFailure = reloadAfterWrite()
                        if (reloadFailure == null) {
                            analytics.event(AnalyticsEvents.ISSUE_COMMENTED, mapOf(AnalyticsEvents.PARAM_ACTION to "deleted"))
                        }
                        eventChannel.send(
                            reloadFailure?.let { IssueDetailEvent.Failed(it.toSeerrError()) } ?: IssueDetailEvent.CommentDeleted,
                        )
                    }.onFailure { failure ->
                        state.updateReady { it.copy(commentAction = CommentAction.None) }
                        eventChannel.send(IssueDetailEvent.Failed(failure.toSeerrError()))
                    }
            }
        }

        /**
         * Reloads after a write that already landed on the server, and reports whether the reload
         * itself failed, so a caller never announces success on a page still showing the stale comment.
         */
        private suspend fun reloadAfterWrite(): Throwable? {
            val result = attempt { connection.issueDetail(issueId, titles) }
            state.updateReady { ready ->
                result
                    .getOrNull()
                    // An edit not yet on the server stays on the page over what was read.
                    ?.let { detail -> ready.unsentEdits.fold(detail) { shown, edit -> shown.withEdit(edit) } }
                    ?.let { detail -> ready.copy(detail = detail, commentAction = CommentAction.None, action = IssueAction.None) }
                    ?: ready.copy(commentAction = CommentAction.None, action = IssueAction.None)
            }
            return result.exceptionOrNull()
        }

        @AssistedFactory
        interface Factory {
            fun create(issueId: Int): IssueDetailViewModel
        }

        private companion object {
            const val COMMENT_DRAFT_KEY = "issue.comment.draft"
        }
    }

/**
 * The issue as the page shows it, read fresh: the issue, its title, the viewer and where the server lives. It reads nothing
 * of the page's own state, so it sits outside the view model.
 */
private suspend fun SeerrConnection.issueDetail(
    issueId: Int,
    titles: TitleCache,
): IssueDetail =
    coroutineScope {
        val api = api()
        val user = async { attempt { authenticatedUser() }.getOrNull() }
        val dto = api.issue(issueId)
        val item = checkNotNull(dto.toIssueItem(api, titles::get)) { "Unrenderable media type" }
        dto.toDetail(item, user.await(), current().baseUrl, profile())
    }

/** Says a resolve or a reopen landed; only a resolve is something the user finished, so only it counts for the review prompt. */
private fun reportStatusChange(
    analytics: Analytics,
    reviewSignals: ReviewSignalSink,
    resolving: Boolean,
) {
    analytics.event(AnalyticsEvents.ISSUE_MODERATED, mapOf(AnalyticsEvents.PARAM_ACTION to if (resolving) "resolved" else "reopened"))
    if (resolving) reviewSignals.recordPositiveAction()
}
