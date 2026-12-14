package com.cooper.binge.companion.seerr.ui.grid

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
}
