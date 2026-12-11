package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasState
import com.cooper.binge.companion.seerr.ui.hubs.titleExtrasKey

/**
 * Stands in for the extras cache of a television page: it answers each title asked for at once, as the view model does once its read ends,
 * asks for none twice, and keeps the reads in [reads] for a test to count. A null [answer] is a read that failed.
 */
internal class FakeTitleExtras(
    private val answer: (TitleKind, Int) -> HubTitleExtras? = { _, _ -> null },
) {
    var state by mutableStateOf(TitleExtrasState())
        private set

    val reads = mutableListOf<Pair<TitleKind, Int>>()

    fun onNeed(
        kind: TitleKind,
        tmdbId: Int,
    ) {
        val key = titleExtrasKey(kind, tmdbId)
        if (key in state.answers) return
        reads += kind to tmdbId
        state = TitleExtrasState(state.answers + (key to answer(kind, tmdbId)))
    }
}
