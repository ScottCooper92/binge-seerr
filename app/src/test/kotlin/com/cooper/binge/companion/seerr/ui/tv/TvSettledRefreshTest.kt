package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.remember
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val Done = LoadStates(LoadState.NotLoading(false), LoadState.NotLoading(false), LoadState.NotLoading(false))
private val Reading = LoadStates(LoadState.Loading, LoadState.NotLoading(false), LoadState.NotLoading(false))

/** A request list that came back empty settles as empty, so an account with no requests does not wait on the loading page for good (#3028). */
@RunWith(RobolectricTestRunner::class)
class TvSettledRefreshTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun phaseOf(
        source: LoadStates,
        mediator: LoadStates?,
    ): TvLoadPhase {
        var phase: TvLoadPhase? = null
        rule.setContent {
            val flow = remember { flowOf(PagingData.empty<Int>(sourceLoadStates = source, mediatorLoadStates = mediator)) }
            val items = flow.collectAsLazyPagingItems()
            phase = items.toRows(items.settledRefresh()) { it }.refresh
        }
        rule.waitForIdle()
        return phase!!
    }

    @Test
    fun anEmptyListWhoseRefreshFinishedIsIdleNotLoading() {
        assertEquals(TvLoadPhase.Idle, phaseOf(Done, Done))
    }

    @Test
    fun anEmptyListStillRefreshingIsLoading() {
        assertEquals(TvLoadPhase.Loading, phaseOf(Done, Reading))
    }
}
