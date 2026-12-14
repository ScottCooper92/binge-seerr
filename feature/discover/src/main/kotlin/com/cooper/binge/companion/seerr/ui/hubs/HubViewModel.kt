package com.cooper.binge.companion.seerr.ui.hubs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleStatusMap
import com.cooper.binge.companion.seerr.discover.grid.DiscoverGridRepository
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.overlaid
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrame
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrames
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubHeroLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.discover.sliders.HubTileLoader
import com.cooper.binge.companion.seerr.discover.sliders.SliderListState
import com.cooper.binge.companion.seerr.discover.sliders.isTileRow
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.discover.sliders.rowsFor
import com.cooper.binge.companion.seerr.discover.withoutOffWatchlist
import com.cooper.binge.companion.seerr.seerr.SeerrError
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

/** What a hub shows. */
sealed interface DiscoverHubUiState {
    /** The skeleton. It keeps the hero's place and the Browse all plate unless the cached server profile says they will not be there. */
    data class Loading(
        val heroPlace: Boolean = true,
        val browseAll: Boolean = true,
    ) : DiscoverHubUiState

    /** [pending] rows are still loading and fill in below; [refreshing] is a pull to refresh in flight. */
    data class Ready(
        val rows: List<HubRowUi>,
        val pending: Int,
        val refreshing: Boolean,
        /** The carousel above the rows; empty where the server has no trending list, it failed or has not answered yet. */
        val hero: List<HubHero> = emptyList(),
        /** Whether the hero's place is kept above the rows: while the hero loads, and with it; not once the answer is that there is none. */
        val heroPlace: Boolean = true,
        /** Whether the "Browse all" row shows: it promises filters, which the grid only has on a server that takes them. */
        val browseAll: Boolean = true,
        /** Some of what the server answers did not load because it could not be reached; what did load is kept, and a recovery reads the rest. */
        val unreachable: Boolean = false,
    ) : DiscoverHubUiState

    /** No row has anything to show: every slider is off, or the library is empty. */
    data object Empty : DiscoverHubUiState

    data class Error(
        val error: SeerrError,
    ) : DiscoverHubUiState
}

/** One row of a hub. [row] says which slider it is, so the screen can title a built-in one in the user's language. */
sealed interface HubRowUi {
    val row: HubRow

    /**
     * A row of posters. [hasMore] and [appendFailed] are for a row that pages in place ([pagesInPlace]): whether its list goes on past
     * [cards], and whether the last page asked for failed, after which it is not asked for again until the hub is refreshed.
     */
    data class Cards(
        override val row: HubRow,
        val cards: List<HubCard>,
        val hasMore: Boolean = false,
        val appendFailed: Boolean = false,
    ) : HubRowUi

    /** A row of category tiles: genres, studios or networks. */
    data class Tiles(
        override val row: HubRow,
        val tiles: List<HubTile>,
    ) : HubRowUi
}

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

/** The rows a return read again and got, among the rows the loader has, in the order of the slider list; one the list no longer wants, or the loader has since, is left out. */
private fun DiscoverHubUiState.withReturned(
    back: Map<HubRow, HubRowUi>,
    order: List<HubRow>,
): DiscoverHubUiState {
    if (this !is DiscoverHubUiState.Ready || back.isEmpty()) return this
    val shown = rows.mapTo(HashSet()) { it.row }
    val added = back.filter { (row, _) -> row in order && row !in shown }.values
    return if (added.isEmpty()) this else copy(rows = (rows + added).sortedBy { order.indexOf(it.row) })
}

private fun HubFirstFrame.loading() = DiscoverHubUiState.Loading(heroPlace, browseAll)

/** How long the hub holds its rows for the server's answer on filtering, once they are ready, before it shows Browse all. */
private const val BROWSE_ALL_WAIT_MILLIS = 1_000L

private fun toUiState(
    list: SliderListState,
    rows: HubState<HubRow, HubRowUi>,
    refreshing: Boolean,
    hero: HeroSlot?,
    browseAll: Boolean?,
    firstFrame: HubFirstFrame,
): DiscoverHubUiState =
    when (list) {
        SliderListState.Loading -> firstFrame.loading()
        is SliderListState.Failed -> DiscoverHubUiState.Error(list.error.toSeerrError())
        is SliderListState.Ready ->
            when (rows) {
                HubState.Loading -> firstFrame.loading()
                HubState.Empty -> DiscoverHubUiState.Empty
                is HubState.Failed -> DiscoverHubUiState.Error(rows.failure.toSeerrError())
                is HubState.Ready ->
                    if (browseAll == null || hero == null) {
                        firstFrame.loading()
                    } else {
                        val titles = (hero as? HeroSlot.Shown)?.titles.orEmpty()
                        DiscoverHubUiState.Ready(
                            rows.rows.flatMap { it.items },
                            rows.pending,
                            refreshing,
                            titles,
                            hero == HeroSlot.Loading || hero is HeroSlot.Shown,
                            browseAll,
                        )
                    }
            }
    }

/** The row as the screen shows it, or null when it has nothing to show. */
private suspend fun rowUi(
    row: HubRow,
    cards: HubCardLoader,
    tiles: HubTileLoader,
): HubRowUi? =
    if (row.isTileRow()) {
        tiles.load(row).takeIf { it.isNotEmpty() }?.let { HubRowUi.Tiles(row, it) }
    } else {
        loadCards(row, cards)
    }

/** A row of posters; one that pages in place also learns, from its first page, whether its list goes on. */
private suspend fun loadCards(
    row: HubRow,
    cards: HubCardLoader,
): HubRowUi.Cards? =
    if (row.pagesInPlace()) {
        cards.loadPage(row, 1)?.takeIf { it.cards.isNotEmpty() }?.let { HubRowUi.Cards(row, it.cards, hasMore = it.hasMore) }
    } else {
        cards.load(row).takeIf { it.isNotEmpty() }?.let { HubRowUi.Cards(row, it) }
    }

/** The cards and the hero with the latest status the store holds, so a request made on a title page shows here on Back (#2354). */
private fun DiscoverHubUiState.overlaid(held: TitleStatusMap): DiscoverHubUiState =
    if (this !is DiscoverHubUiState.Ready || held.isEmpty()) {
        this
    } else {
        copy(
            rows = rows.mapNotNull { row -> if (row is HubRowUi.Cards) row.overlaid(held) else row },
            hero = hero.map { it.overlaid(held) },
        )
    }

/** A row's cards with the latest status; a watchlist row also loses the titles taken off it, and goes when none is left. */
private fun HubRowUi.Cards.overlaid(held: TitleStatusMap): HubRowUi.Cards? {
    val cards = cards.map { it.overlaid(held) }.let { if (row is HubRow.Watchlist) it.withoutOffWatchlist(held) else it }
    return if (cards.isEmpty()) null else copy(cards = cards)
}
