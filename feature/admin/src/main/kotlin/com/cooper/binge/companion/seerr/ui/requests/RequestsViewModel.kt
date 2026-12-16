package com.cooper.binge.companion.seerr.ui.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.binge.companion.sdk.attempt
import com.binge.companion.sdk.paging.ListRefreshes
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.RequestListQuery
import com.cooper.binge.companion.seerr.data.RequestStore
import com.cooper.binge.companion.seerr.data.RequestsRemoteMediator
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.whileSet
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.onSettled
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.TitleCache
import com.cooper.binge.companion.seerr.seerr.toPermissions
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.ui.Ticker
import com.cooper.binge.companion.seerr.ui.minuteClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/** Who the list is scoped to: everyone's requests, or one user's where they may not see others'. */
private data class ListScope(
    val moderation: ModerationScope,
    val requestedBy: Int?,
)

/** Where resolving [ListScope] stands: in flight, done, or failed with why, so a failure is a state rather than a skeleton that never ends. */
private sealed interface ScopeState {
    data object Resolving : ScopeState

    data class Resolved(
        val scope: ListScope,
    ) : ScopeState

    data class Failed(
        val error: SeerrError,
    ) : ScopeState
}

/**
 * The requests browser. One cached paging stream per filter, each read from the cache and refreshed
 * through the mediator, so switching chips keeps each list's rows and a cold open shows the last
 * pages before the server answers; every stream re-queries when the sort changes. The chip counts and the resolved scope both
 * refetch on the screen becoming visible (the counts also on a filter change), holding the previous
 * value while a fetch is in flight. A failed `auth/me` read is an [RequestsUiState.Error] the user can
 * retry, and it also self-corrects the next time the screen becomes visible.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalPagingApi::class)
@HiltViewModel
class RequestsViewModel
    @Inject
    constructor(
        private val connection: SeerrConnection,
        private val titles: TitleCache,
        private val store: RequestStore,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        private val minuteTicker: Ticker = Ticker(),
        private val queueGates: DownloadQueueGates = DownloadQueueGates(connection),
        private val statuses: TitleStatusStore = TitleStatusStore(),
        contentLanguage: ContentLanguage = ContentLanguage(),
        requestChanges: RequestChanges = RequestChanges(),
    ) : ViewModel() {
        private val selectedFilter = MutableStateFlow(RequestFilter.All)
        private val selectedSort = MutableStateFlow(RequestSort.Added)
        private val refreshTrigger = MutableStateFlow(0)
        private val countsRefresh = MutableStateFlow(0)

        /** A `request/count` read is running, so a pull leaves it to finish rather than restarting it (#1193). */
        private val countsInFlight = AtomicBoolean(false)
        private val listVersionState = MutableStateFlow(0)

        init {
            // The rows' titles are read in the account's language and kept with the rows, so a change to it stales the lists: each refreshes
            // in place, from the titles the cleared cache reads again, as a moderation does. The counts do not depend on it.
            contentLanguage.onSettled(viewModelScope) { listVersionState.update { it + 1 } }
            // A moderation on a request's own page or sheet says so here, so the list moves it between filters in place (#3251).
            viewModelScope.launch { requestChanges.changes.collect { listChanged() } }
        }

        /** Whether [refreshRowsOnReturn] has seen the first showing, whose rows are the pager's own first load. */
        private val rowsShown = AtomicBoolean(false)

        var clock: () -> Long = System::currentTimeMillis

        /** The rows' "2 minutes ago" is worded against this, moved on each minute while the list shows (#1239). */
        private val now = MutableStateFlow(clock())
        private var ticker: Job? = null

        /**
         * The version each filter's list last refreshed at: a filter refreshes once while it trails
         * [RequestsUiState.Ready.listVersion], so a page swiped away and back does not re-refresh a
         * current list.
         */
        private val refreshedVersions = ConcurrentHashMap<RequestFilter, Int>()

        /**
         * A moderation finished on a request's page or sheet, which says so through [RequestChanges]: refetch the counts and stale the lists.
         * The list moderates nothing itself, so it has no acting set and no moderation events of its own (#1231).
         */
        fun listChanged() {
            countsRefresh.value++
            listVersionState.update { it + 1 }
        }

        /**
         * TV's Home has no pull to refresh, so its rows are re-read each time it is shown again: on coming back to the
         * app, or to Home. The first showing bumps nothing, because the pager is loading for the first time anyway (#1607).
         */
        fun refreshRowsOnReturn() {
            if (rowsShown.getAndSet(true)) listVersionState.update { it + 1 }
        }

        /** True at most once per version per filter, so a freshly composed, current page does not blank-refresh. */
        fun shouldRefresh(
            filter: RequestFilter,
            version: Int,
        ): Boolean {
            val last = refreshedVersions[filter] ?: 0
            if (version <= last) return false
            refreshedVersions[filter] = version
            return true
        }

        /**
         * The user's permissions decide whether the list is theirs alone and what they may moderate. Re-read
         * on becoming visible, since the cached `auth/me` misses a permission changed in the web client, and
         * the profile too, so a server upgraded in place offers its blocklist without a reconnect (#1074). A
         * failed re-resolve is [ScopeState.Failed], never a guessed all-permissive scope; a retry shows
         * [ScopeState.Resolving] again. `flowOn(dispatcher)` for the reason [RequestModeration] takes one (#177):
         * without it, this flow's suspend calls resume on `Dispatchers.Main.immediate` and can outlive a cleared scope.
         */
        private val scope: StateFlow<ScopeState> =
            refreshTrigger
                .flatMapLatest {
                    flow {
                        if (scope.value is ScopeState.Failed) emit(ScopeState.Resolving)
                        emit(
                            attempt { connection.refreshAuthenticatedUser() }.fold(
                                onSuccess = { resolved ->
                                    val permissions = resolved.toPermissions()
                                    val hasBlocklist = attempt { connection.refreshProfile().hasBlocklist }.getOrDefault(false)
                                    ScopeState.Resolved(
                                        ListScope(
                                            moderation =
                                                ModerationScope(permissions, currentUserId = resolved.id, hasBlocklist = hasBlocklist),
                                            requestedBy = resolved.id.takeUnless { permissions.canViewRequests },
                                        ),
                                    )
                                },
                                onFailure = { ScopeState.Failed(it.toSeerrError()) },
                            ),
                        )
                    }
                }.flowOn(dispatcher)
                .stateIn(viewModelScope, SharingStarted.Lazily, ScopeState.Resolving)

        private val refreshes = ListRefreshes<RequestFilter>()

        private val streams: Map<RequestFilter, Flow<PagingData<RequestItem>>> =
            RequestFilter.entries.associateWith { filter ->
                combine(selectedSort, scope.filterIsInstance<ScopeState.Resolved>()) { sort, resolved -> sort to resolved.scope }
                    .flatMapLatest { (sort, scope) ->
                        val query = RequestListQuery(filter.apiValue, sort.apiValue, scope.requestedBy)
                        Pager(
                            config = PagingConfig(pageSize = REQUESTS_PAGE_SIZE),
                            remoteMediator =
                                RequestsRemoteMediator(
                                    query = query,
                                    api = connection::api,
                                    store = store,
                                    onRefresh = { rows -> refreshes.record(filter, rows) },
                                    statuses = statuses,
                                ) { dto, api, key, index ->
                                    dto.toRequestEntity(api, titles::get, key, index, System.currentTimeMillis())
                                },
                        ) { store.pagingSource(query.listKey) }.flow
                    }.map { data -> data.map { it.toRequestItem().withQueueFrom(queueGates) } }
                    .cachedIn(viewModelScope)
                    .let { cached -> combine(cached, statuses.statuses) { data, held -> data.map { it.withBlockFrom(held) } } }
            }

        fun requests(filter: RequestFilter): Flow<PagingData<RequestItem>> = streams.getValue(filter)

        /**
         * The chip counts, for a viewer who sees every request. `request/count` counts the whole server and has no
         * `requestedBy`, so for a viewer whose list is theirs alone it would count requests the list never shows (#977):
         * their chips carry no count, and it is not asked.
         */
        private val countReads: Flow<Unit> =
            combine(selectedFilter, refreshTrigger, countsRefresh, scope) { _, _, _, scope ->
                scope is ScopeState.Resolved && scope.scope.requestedBy == null
            }.flatMapLatest { seesEveryRequest ->
                flow {
                    if (seesEveryRequest) {
                        countsInFlight.whileSet {
                            attempt { connection.api().requestCount() }
                                .getOrNull()
                                ?.let { store.setCounts(RequestCounts(it.total, it.pending, it.approved, it.processing, it.available)) }
                        }
                    }
                    emit(Unit)
                }
            }.flowOn(dispatcher)
                .onStart { emit(Unit) }

        val uiState: StateFlow<RequestsUiState> =
            combine(
                combine(selectedFilter, selectedSort, listVersionState) { filter, sort, version -> Triple(filter, sort, version) },
                countReads,
                store.counts,
                scope,
                refreshes.latest,
            ) { (filter, sort, version), _, counts, scope, refreshes ->
                when (scope) {
                    ScopeState.Resolving -> RequestsUiState.Loading
                    is ScopeState.Failed -> RequestsUiState.Error(scope.error)
                    is ScopeState.Resolved ->
                        RequestsUiState.Ready(
                            filter = filter,
                            sort = sort,
                            counts = counts.takeIf { scope.scope.requestedBy == null },
                            scope = scope.scope.moderation,
                            listVersion = version,
                            refreshes = refreshes,
                        )
                }
            }.combine(now) { state, now -> (state as? RequestsUiState.Ready)?.copy(now = now) ?: state }
                .stateIn(viewModelScope, SharingStarted.Lazily, RequestsUiState.Loading)

        fun setFilter(filter: RequestFilter) {
            selectedFilter.value = filter
        }

        fun setSort(sort: RequestSort) {
            selectedSort.value = sort
        }

        /** Re-reads the signed-in user after [RequestsUiState.Error]. */
        fun retry() {
            refreshTrigger.value++
        }

        /** A pull refreshed the list: the chips re-read their counts too, unless a read is already running (#1193). */
        fun refreshCounts() {
            if (!countsInFlight.get()) countsRefresh.value++
        }

        /** The counts and the scope are low-velocity: refetched on entry, never polled. The rows' clock runs only while shown. */
        fun setScreenVisible(visible: Boolean) {
            ticker?.cancel()
            ticker = null
            if (visible) {
                refreshTrigger.value++
                ticker = viewModelScope.launch(dispatcher) { minuteClock(clock, minuteTicker).collect { now.value = it } }
            }
        }
    }
