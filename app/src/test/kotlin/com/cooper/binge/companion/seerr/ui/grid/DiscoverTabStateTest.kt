package com.cooper.binge.companion.seerr.ui.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverTabStateTest {
    private val handle = SavedStateHandle()

    @Test
    fun `the place is kept in saved state for a restored process`() {
        DiscoverTabState(handle).remember(GridPlace(index = 12, offset = 40, columns = 3))

        assertEquals(GridPlace(12, 40, 3), DiscoverTabState(handle).place)
    }

    @Test
    fun `switching the kind starts a new grid view model at the top`() {
        val state = DiscoverTabState(handle)
        val before = state.modelKey
        state.remember(GridPlace(12, 40, 3))

        state.kindSwitched()

        assertNotEquals(before, state.modelKey)
        assertEquals(GridPlace(0, 0, 0), state.place)
        assertEquals("a restored process keeps the switch", state.modelKey, DiscoverTabState(handle).modelKey)
    }

    @Test
    fun `a session ending starts the tab over under a key no earlier view model has`() {
        val state = DiscoverTabState(handle)
        val before = state.modelKey
        state.kindSwitched()
        val switched = state.modelKey
        state.remember(GridPlace(5, 0, 2))

        state.reset()

        assertNotEquals(before, state.modelKey)
        assertNotEquals(switched, state.modelKey)
        assertEquals(GridPlace(0, 0, 0), state.place)
    }

    private class Probe : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private fun DiscoverTabState.hold(): Probe = Probe().also { modelStore.put("probe", it) }

    @Test
    fun `switching the kind clears the grid view model of the old one`() {
        val state = DiscoverTabState(handle)
        val probe = state.hold()

        state.kindSwitched()

        assertTrue(probe.cleared)
    }

    @Test
    fun `a session ending clears the grid view model of the last one`() {
        val state = DiscoverTabState(handle)
        val probe = state.hold()

        state.reset()

        assertTrue(probe.cleared)
    }

    @Test
    fun `a changed query starts the list again, and the same one seen again does not`() {
        val state = DiscoverTabState(handle)

        assertEquals("the first query is no change", false, state.queryChangedTo("a"))
        assertEquals("the same query again, as after a fold, is no change", false, state.queryChangedTo("a"))
        assertEquals("a restored process sees the same query", false, DiscoverTabState(handle).queryChangedTo("a"))
        assertEquals("another order or filter is a change", true, state.queryChangedTo("b"))
    }

    @Test
    fun `reopening as the other kind and a new session forget the query`() {
        val state = DiscoverTabState(handle)
        state.queryChangedTo("a")

        state.kindSwitched()
        assertEquals(false, state.queryChangedTo("b"))
        state.reset()
        assertEquals(false, state.queryChangedTo("c"))
    }
}
