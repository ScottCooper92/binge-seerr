package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import androidx.paging.filter
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.onSettled
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.title.OwnWatchlistRepository
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFactsSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** A watchlist title's key: its kind and TMDB id, since a movie and a series can share an id. */
internal fun WatchlistEntry.key(): String = "${kind.name}-$tmdbId"

/**
 * What the watchlist screen holds besides its list. It is a flat class because the screen is interactive from its first frame, as a list
 * with nothing in it still is: loading and failure belong to the paging flow, not to this state.
 *
 * [facts] are the per-title reads by title key, where a key that is present has been read and a null value is a read that failed.
 * [removed] are the titles taken off in this visit, which the list hides, and [total] is the server's count with them taken off.
 * [removing] is the title whose removal is in flight, and [removalFailed] the one whose removal the server refused.
 */
@Immutable
internal data class TvWatchlistUiState(
    val facts: Map<String, WatchlistTitleFacts?> = emptyMap(),
    val removed: Set<String> = emptySet(),
    val total: Int? = null,
    val removing: String? = null,
    val removalFailed: String? = null,
)

/** What the screen is told once. */
internal sealed interface TvWatchlistEvent {
    /** [key]'s title is off the watchlist: the sheet that asked closes and focus moves on. */
    data class Removed(
        val key: String,
    ) : TvWatchlistEvent
}

/**
 * The signed-in user's own watchlist as a management list (#3194): the pages the server lists it in, the facts of each title read as its
 * card comes into view, and taking a title off. A removal goes through the title repositories' own watchlist call, so a title page open
 * elsewhere shows it too.
 */
@HiltViewModel
internal class TvWatchlistViewModel
    @Inject
    constructor(
        private val watchlist: OwnWatchlistRepository,
        private val factsSource: WatchlistTitleFactsSource,
        private val movies: TitleDetailsRepository,
        private val series: SeriesDetailsRepository,
        contentLanguage: ContentLanguage = ContentLanguage(),
    ) : ViewModel() {
        private val state = MutableStateFlow(TvWatchlistUiState())
        val uiState: StateFlow<TvWatchlistUiState> = state.asStateFlow()

        private val eventChannel = Channel<TvWatchlistEvent>(Channel.BUFFERED)
        val events: Flow<TvWatchlistEvent> = eventChannel.receiveAsFlow()

        private val asked = ConcurrentHashMap.newKeySet<String>()

        /** The source the pager last made, which a change of language invalidates so the list is read again with its rows still showing. */
        @Volatile private var source: WatchlistPagingSource? = null

        private val pages =
            Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
                WatchlistPagingSource(watchlist, { state.value.removed.size }) { total -> state.update { it.copy(total = total) } }
                    .also { source = it }
            }.flow.cachedIn(viewModelScope)

        init {
            // The titles are listed in the account's language, so a change to it reads the list again.
            contentLanguage.onSettled(viewModelScope) { source?.invalidate() }
        }

        /** The list in the server's order, less what this visit took off. */
        val entries: Flow<PagingData<WatchlistEntry>> =
            combine(pages, state.map { it.removed }.distinctUntilChanged()) { data, removed -> data.filter { it.key() !in removed } }

        /** A title's facts are wanted, as its card comes into view. Does nothing when they are loaded or loading. */
        fun onNeedFacts(entry: WatchlistEntry) {
            val key = entry.key()
            if (!asked.add(key)) return
            viewModelScope.launch {
                val read = attempt { factsSource.load(entry.kind, entry.tmdbId) }.getOrNull()
                // A failed read is asked again the next time the card is seen.
                if (read == null) asked.remove(key)
                state.update { it.copy(facts = it.facts + (key to read)) }
            }
        }

        /** A request for [entry] was sent from its sheet: unless there was nothing to request, its facts are read again so the card and sheet follow. */
        fun requested(
            entry: WatchlistEntry,
            result: RequestResult,
        ) {
            if (result == RequestResult.NothingToRequest) return
            val key = entry.key()
            viewModelScope.launch {
                val read = attempt { factsSource.reload(entry.kind, entry.tmdbId) }.getOrNull() ?: return@launch
                state.update { it.copy(facts = it.facts + (key to read)) }
            }
        }

        /** Takes [entry] off the watchlist. Only what Seerr's own list holds can go; a media server's item is refused here as the sheet refuses it. */
        fun remove(entry: WatchlistEntry) {
            if (!entry.removable) return
            val key = entry.key()
            if (state.value.removing != null) return
            state.update { it.copy(removing = key, removalFailed = null) }
            viewModelScope.launch {
                val name =
                    entry.title ?: state.value.facts[key]
                        ?.name
                        .orEmpty()
                val done =
                    attempt {
                        if (entry.kind == TitleKind.Series) {
                            series.setWatchlist(entry.tmdbId, name, false)
                        } else {
                            movies.setWatchlist(entry.tmdbId, name, false)
                        }
                    }.isSuccess
                if (done) {
                    state.update { it.copy(removed = it.removed + key, total = it.total?.minus(1), removing = null) }
                    eventChannel.send(TvWatchlistEvent.Removed(key))
                } else {
                    state.update { it.copy(removing = null, removalFailed = key) }
                }
            }
        }

        /** The sheet was left: a removal that failed there is forgotten. */
        fun clearRemovalFailure() = state.update { it.copy(removalFailed = null) }
    }

/**
 * The watchlist's pages by offset into the server's list, from 0. Seerr pages by offset over the live table, so a title taken off in this
 * visit moves every later title up one place: [removedCount] is read at each load and the offset is moved down by what was removed since
 * the last one, so the title that crossed the page boundary is not skipped. The offset then falls between two of the server's pages, so
 * both are read and the page is cut from them. [onTotal] is told the whole list's size when the server says it.
 */
private class WatchlistPagingSource(
    private val watchlist: OwnWatchlistRepository,
    private val removedCount: () -> Int,
    private val onTotal: (Int?) -> Unit,
) : PagingSource<Int, WatchlistEntry>() {
    private var removedAtLastLoad = removedCount()
    private val emitted = HashSet<String>()

    override fun getRefreshKey(state: PagingState<Int, WatchlistEntry>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, WatchlistEntry> {
        val removed = removedCount()
        val start = ((params.key ?: 0) - (removed - removedAtLastLoad)).coerceAtLeast(0)
        val first = start / PAGE_SIZE + 1
        val skip = start % PAGE_SIZE
        return attempt {
            val head = watchlist.load(first)
            val tail = if (skip > 0 && first < head.totalPages) watchlist.load(first + 1) else null
            head to tail
        }.fold(
            onSuccess = { (head, tail) ->
                removedAtLastLoad = removed
                onTotal(head.totalResults)
                val next = start + PAGE_SIZE
                LoadResult.Page(
                    data = (head.entries + tail?.entries.orEmpty()).drop(skip).take(PAGE_SIZE).filter { emitted.add(it.key()) },
                    prevKey = null,
                    nextKey = next.takeIf { it < (head.totalResults ?: (head.totalPages * PAGE_SIZE)) },
                )
            },
            onFailure = { LoadResult.Error(it) },
        )
    }
}

/** The page size Seerr fixes for the watchlist endpoint. It must match the server's, as the offsets are cut from it. */
private const val PAGE_SIZE = 20
