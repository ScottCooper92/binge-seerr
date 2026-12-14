package com.cooper.binge.companion.seerr.ui.grid

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras

/** Where a grid is scrolled to: its first visible [index], [offset] pixels into that row, in a layout [columns] wide. */
internal data class GridPlace(
    val index: Int,
    val offset: Int,
    val columns: Int,
)

/**
 * What the Discover tab's grid keeps for itself, and shares with the one copy of it a fold pushes above the shell (#3219): which
 * grid view model it is (the kind switches and the session), and where it is scrolled. Both places read this and the grid view
 * model that the host's store holds, so filters, the loaded pages and the place in the list are one state, not two that are copied across.
 * It is a view model of the host, so a fold, which recreates the activity, and a pop of the copy do not touch it; the scroll place
 * is in saved state, so a killed process restores it as the grid's own did. A grid opened from a hub row or "Browse all" reads none
 * of it.
 */
internal class DiscoverTabState(
    private val saved: SavedStateHandle,
) : ViewModel() {
    private var generation by mutableIntStateOf(saved[GENERATION] ?: 0)
    private var switches by mutableIntStateOf(saved[SWITCHES] ?: 0)

    /**
     * The place in the list: the first visible cell, which a fold's different column count keeps where a pixel offset would not, with the
     * offset into its row and the column count it was read at, which are only worth restoring in a window with the same count.
     */
    var place: GridPlace by mutableStateOf(GridPlace(saved[INDEX] ?: 0, saved[OFFSET] ?: 0, saved[COLUMNS] ?: 0))
        private set

    /** Whether the filter sheet is open, which the pushed copy shows as the tab left it. */
    val filtersOpen: MutableState<Boolean> = mutableStateOf(saved[FILTERS_OPEN] ?: false)

    /** The store the grid view model lives in: cleared when the kind switches or the session ends, so its visit ends then. */
    val modelStore: ViewModelStore = ViewModelStore()

    /** The key of the grid view model in [modelStore]: it changes when the kind is switched or the session ends. */
    val modelKey: String get() = "discover-tab-$generation-$switches"

    /** The grid reopened as the other kind: a fresh view model, at the top. */
    fun kindSwitched() {
        saved[QUERY] = null
        modelStore.clear()
        switches++
        saved[SWITCHES] = switches
        filtersOpen.value = false
        scrolledTo(0)
    }

    /** A session ended: the next one starts the tab over, and no view model of the last one is read again. */
    fun reset() {
        saved[QUERY] = null
        modelStore.clear()
        generation++
        switches = 0
        saved[GENERATION] = generation
        saved[SWITCHES] = 0
        filtersOpen.value = false
        scrolledTo(0)
    }

    /**
     * Records the query the grid shows and says whether it is not the one the place was last recorded under: the user changed the order or a
     * filter, so the list starts again at the top. The first query, one seen again after a fold, an unfold or a restored process, and the
     * query of a grid just reopened as the other kind are not changes.
     */
    fun queryChangedTo(query: String): Boolean {
        val before = saved.get<String>(QUERY)
        saved[QUERY] = query
        return before != null && before != query
    }

    /** Keeps the sheet's state for a restored process; the state itself is read and written by the grid. */
    fun rememberFiltersOpen(open: Boolean) {
        saved[FILTERS_OPEN] = open
    }

    /** Records where the grid is, for the other place and for a restored process. */
    fun remember(place: GridPlace) {
        saved[INDEX] = place.index
        saved[OFFSET] = place.offset
        saved[COLUMNS] = place.columns
        this.place = place
    }

    override fun onCleared() {
        modelStore.clear()
    }

    private fun scrolledTo(index: Int) = remember(GridPlace(index, 0, 0))

    private companion object {
        const val GENERATION = "generation"
        const val SWITCHES = "switches"
        const val INDEX = "first-visible"
        const val OFFSET = "first-offset"
        const val COLUMNS = "columns"
        const val QUERY = "query"
        const val FILTERS_OPEN = "filters-open"
    }
}

internal val LocalDiscoverTabState = staticCompositionLocalOf<DiscoverTabState> { error("The host provides the Discover tab's state") }

/** The store the Discover tab's grid view model lives in, with the host's factory and creation extras so Hilt and saved state work as there. */
internal val LocalDiscoverTabModelOwner = staticCompositionLocalOf<ViewModelStoreOwner> { error("The host provides the tab's store") }

/** The tab's own store as an owner, taking its factory and extras from the [parent]. */
internal class DiscoverTabModelOwner(
    private val parent: ViewModelStoreOwner,
    override val viewModelStore: ViewModelStore,
) : ViewModelStoreOwner,
    HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = (parent as HasDefaultViewModelProviderFactory).defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = (parent as HasDefaultViewModelProviderFactory).defaultViewModelCreationExtras
}
