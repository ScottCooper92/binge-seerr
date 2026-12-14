package com.cooper.binge.companion.seerr.ui.hubs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverGridRepository
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.onSettled
import com.cooper.binge.companion.seerr.discover.overlaid
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrame
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrames
import com.cooper.binge.companion.seerr.discover.sliders.HubHeroLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTileLoader
import com.cooper.binge.companion.seerr.discover.sliders.SliderListState
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.discover.sliders.rowsFor
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.seerr.toServerFailure
import com.cooper.homelab.core.presentation.hub.HubLoader
import com.cooper.homelab.core.presentation.hub.HubState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One hub, Movies or TV. The rows are the server's sliders for [tab], read through the shared slider list, and each loads
 * on its own so a slow row does not hold the others back.
 */
@HiltViewModel(assistedFactory = HubViewModel.Factory::class)
class HubViewModel
    @AssistedInject
    constructor(
        private val sliders: DiscoverSliderRepository,
        private val cards: HubCardLoader,
        private val tiles: HubTileLoader,
        heroes: HubHeroLoader,
        private val grid: DiscoverGridRepository,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @Assisted private val tab: HubTab,
        private val statuses: TitleStatusStore = TitleStatusStore(),
        firstFrames: HubFirstFrames = HubFirstFrames { HubFirstFrame() },
        contentLanguage: ContentLanguage = ContentLanguage(),
    ) : ViewModel() {
        private val firstFrame = firstFrames.read()

        /** Each row's one "item" is the finished [HubRowUi], so an empty row is the loader's to drop and nothing is wrapped and unwrapped. */
        private val loader =
            HubLoader<HubRow, HubRowUi>(
                viewModelScope,
                dispatcher,
                { it.toServerFailure() },
            ) { row ->
                attempt { listOfNotNull(rowUi(row, cards, tiles)) }
                    .onSuccess {
                        unreached.record(row, null)
                        failedRows.update { held -> held - row }
                    }.onFailure {
                        unreached.record(row, it.toSeerrError())
                        failedRows.update { held -> held + row }
                    }.getOrThrow()
            }

        /** The rows that failed because the server could not be reached. */
        private val unreached = HubUnreached()

        /** The rows whose last read failed, with whatever error: a return reads these again and no others. */
        private val failedRows = MutableStateFlow<Set<HubRow>>(emptySet())

        /** The rows a return read again and got, by row, shown among the loader's rows in the list's order; a refresh clears them. */
        private val returnedRows = MutableStateFlow<Map<HubRow, HubRowUi>>(emptyMap())

        /** The rows a return is reading now, so a second return does not ask for them twice. */
        private val returning = mutableSetOf<HubRow>()

        /** The hero's place and the reads that fill it. */
        private val hero = HubHeroSlot(heroes, tab, viewModelScope)

        /**
         * Whether the Browse all row shows. Null until the server says whether it can filter, and the hub waits for that, up to
         * [BROWSE_ALL_WAIT_MILLIS] once its rows are ready, so the row is not shown and then taken away from under the user.
         */
        private val browseAll = MutableStateFlow<Boolean?>(null)

        /** The pages past the first of each row that pages in place, by row; kept here so a row's first page is the loader's alone. */
        private val more = MutableStateFlow<Map<HubRow, MoreCards>>(emptyMap())

        /** Moves on at each refresh, so a page asked for before it cannot land on the rows read after it. */
        private var epoch = 0

        val uiState: StateFlow<DiscoverHubUiState> =
            combine(sliders.sliders, loader.state, loader.refreshing, hero.state, browseAll) { list, rows, refreshing, hero, browseAll ->
                toUiState(list, rows, refreshing, hero, browseAll, firstFrame)
            }.combine(returnedRows) { state, back ->
                state.withReturned(back, (sliders.sliders.value as? SliderListState.Ready)?.sliders?.rowsFor(tab).orEmpty())
            }.combine(more) { state, more ->
                state.withMore(more)
            }.combine(unreached.rows) { state, down ->
                state to down
            }.combine(hero.unreachable) { (state, down), heroDown ->
                state.withReach(down, heroDown)
            }.combine(statuses.statuses) { state, held ->
                state.overlaid(held)
            }.onEach(::readAgainIfRecoveryWasMissed)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), firstFrame.loading())

        init {
            viewModelScope.launch {
                var listFailed = false
                sliders.sliders.collect { list ->
                    if (list is SliderListState.Failed) {
                        listFailed = true
                        hero.listFailed()
                    }
                    if (list is SliderListState.Ready) {
                        // The list came back from outside this hub (the app's own re-read on return): the hero and the filter answer failed
                        // with it, so they are asked for again, with the hero's place held before the first rows show.
                        unreached.keep(list.sliders.rowsFor(tab))
                        if (listFailed && hero.listRecovered()) viewModelScope.launch { readBrowseAll() }
                        listFailed = false
                        loader.show(list.sliders.rowsFor(tab))
                    }
                }
            }
            viewModelScope.launch {
                loader.state.first { it is HubState.Ready }
                delay(BROWSE_ALL_WAIT_MILLIS)
                browseAll.update { it ?: true }
                hero.holdPlace()
            }
            load()
            // The hero, the rows and the genre line under them are read in the account's language, so a change to it reads them again.
            contentLanguage.onSettled(viewModelScope, ::refresh)
        }

        /**
         * Asks for the next page of a row that pages in place, as the television row reads toward its end. A page in flight, one that failed
         * and a list that has ended are not asked for again, so a row read every frame asks once.
         */
        fun loadMore(row: HubRow) {
            if (!row.pagesInPlace()) return
            val current = more.value[row] ?: MoreCards()
            if (!current.hasMore || current.loading || current.failed) return
            more.update { it + (row to current.copy(loading = true)) }
            val asked = epoch
            val shown = shownTitles(row)
            viewModelScope.launch {
                val page = attempt { cards.loadPage(row, current.nextPage) }.getOrNull()
                if (asked != epoch) return@launch
                more.update { held ->
                    val now = held[row] ?: current
                    held + (row to if (page == null) now.copy(loading = false, failed = true) else now.after(page))
                }
                // A page that adds no title (all of another media type, or ones the row shows) leaves the row as long as it was, so nothing
                // reads toward its end again: ask for the page after it, until one adds a title or the list ends.
                if (page != null && page.hasMore && page.cards.none { (it.kind to it.tmdbId) !in shown }) loadMore(row)
            }
        }

        private fun shownTitles(row: HubRow): Set<Pair<TitleKind, Int>> =
            ((uiState.value as? DiscoverHubUiState.Ready)?.rows.orEmpty().firstOrNull { it.row == row } as? HubRowUi.Cards)
                ?.cards
                .orEmpty()
                .mapTo(HashSet()) { it.kind to it.tmdbId }

        /**
         * Asks again for the page of a row that failed, as the television row's Try again does: the failure is cleared and the page asked
         * for as [loadMore] does, so a page that fails again says so again. A row that has not failed is [loadMore]'s.
         */
        fun retryMore(row: HubRow) {
            more.update { held -> held[row]?.takeIf { it.failed }?.let { held + (row to it.copy(failed = false)) } ?: held }
            loadMore(row)
        }

        /** Reads the slider list, the hero and every row again, as a pull to refresh does. */
        fun refresh() {
            epoch++
            // A hero that failed is read again, so its place is held from the first rows: one that answered "none" stays gone.
            hero.holdPlaceAgain()
            more.value = emptyMap()
            returnedRows.value = emptyMap()
            load()
            loader.refresh()
        }

        /**
         * A hub that kept the rows that loaded reads what the server did not answer: every row again, which the loader does with the old items
         * on screen, and the hero, which holds nothing until it answers. The slider list is not asked for and no skeleton is shown.
         */
        private fun readMissing() {
            epoch++
            hero.read()
            loader.refresh()
        }

        /** The last recovery count this hub has acted on. */
        private var recoveries = 0

        /**
         * The server has answered again after failing, [count] times in all. A hub that is showing its failure reads again, and one that kept
         * only the rows that loaded reads the rest; one with every row is left as it is, and a count already seen does nothing, so a hub that fails again is not read in a loop. One still on its first
         * read reads again once if that read fails.
         */
        fun recovered(count: Int) {
            if (count <= recoveries) return
            recoveries = count
            when (val state = uiState.value) {
                is DiscoverHubUiState.Error -> refresh()
                is DiscoverHubUiState.Loading -> recoveryWaiting = true
                is DiscoverHubUiState.Ready -> if (state.unreachable) readMissing()
                else -> Unit
            }
        }

        /** The app came back to the front: reads again the rows and the hero that failed, whatever they failed with, and nothing else. */
        fun returned() {
            if (uiState.value is DiscoverHubUiState.Error) return refresh()
            val wanted = (sliders.sliders.value as? SliderListState.Ready)?.sliders?.rowsFor(tab).orEmpty()
            hero.readIfFailed()
            val asked = epoch
            failedRows.value.filter { it in wanted && returning.add(it) }.forEach { row ->
                viewModelScope.launch {
                    val answer = attempt { rowUi(row, cards, tiles) }
                    returning -= row
                    if (asked != epoch) return@launch
                    answer
                        .onSuccess { ui ->
                            unreached.record(row, null)
                            failedRows.update { held -> held - row }
                            if (ui != null) returnedRows.update { held -> held + (row to ui) }
                        }.onFailure { unreached.record(row, it.toSeerrError()) }
                }
            }
        }

        /** A recovery arrived while the first read was still running: if that read then fails, it is read once more. */
        private var recoveryWaiting = false

        private fun readAgainIfRecoveryWasMissed(state: DiscoverHubUiState) {
            when {
                state is DiscoverHubUiState.Error && recoveryWaiting -> {
                    recoveryWaiting = false
                    refresh()
                }
                state !is DiscoverHubUiState.Loading -> recoveryWaiting = false
            }
        }

        private fun load() {
            viewModelScope.launch { attempt { sliders.refresh() } }
            hero.read()
            viewModelScope.launch { readBrowseAll() }
        }

        private suspend fun readBrowseAll() {
            // A failed read keeps the answer the hub already has, and shows Browse all only where it has none.
            val answer = attempt { grid.canRefine(GridPreset.Popular) }.getOrNull()
            browseAll.update { answer ?: it ?: true }
        }

        @AssistedFactory
        interface Factory {
            fun create(tab: HubTab): HubViewModel
        }
    }

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** How long the hub holds its rows for the server's answer on filtering, once they are ready, before it shows Browse all. */
private const val BROWSE_ALL_WAIT_MILLIS = 1_000L
