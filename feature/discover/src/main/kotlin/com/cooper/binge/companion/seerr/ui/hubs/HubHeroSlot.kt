package com.cooper.binge.companion.seerr.ui.hubs

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.sliders.HubHero
import com.cooper.binge.companion.seerr.discover.sliders.HubHeroLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.ui.discover.title.HERO_SETTLE_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the hero's place holds: kept while it loads, filled with the titles, or gone where the answer is that there are none. */
internal sealed interface HeroSlot {
    data object Loading : HeroSlot

    data class Shown(
        val titles: List<HubHero>,
    ) : HeroSlot

    data object Gone : HeroSlot

    /** The read failed: no place is held for it, so it never holds the rows, but a refresh holds the place again. */
    data object Failed : HeroSlot
}

/**
 * A hub's hero: the slot its place is held in and the reads that fill it, on [scope]. [state] is null until the server says whether it has a
 * trending list, and the hub waits for that. Only the latest read writes the slot, so one that began earlier and lands after a newer one began
 * leaves it alone, a late failure included; that drops an earlier read's answer on purpose.
 */
internal class HubHeroSlot(
    private val heroes: HubHeroLoader,
    private val tab: HubTab,
    private val scope: CoroutineScope,
) {
    private val slot = MutableStateFlow<HeroSlot?>(null)
    val state: StateFlow<HeroSlot?> = slot

    private val down = MutableStateFlow(false)

    /** The latest read failed because the server could not be reached. */
    val unreachable: StateFlow<Boolean> = down

    /** The latest read, which alone writes the slot. */
    private var latestRead = 0

    /** How many reads are running, and whether one began after the slider list last failed, so a list that recovers does not start a second. */
    private var readsRunning = 0
    private var readSinceListFailed = false

    /** Starts a read of the hero. */
    fun read() {
        scope.launch { load() }
    }

    /**
     * A hero whose read failed is read again out of sight: its place is not held while the read runs, so nothing on screen moves, and it
     * goes in only when it has slides. Any other hero is left alone.
     */
    fun readIfFailed() {
        if (slot.value == HeroSlot.Failed) read()
    }

    /** A hero that failed holds its place again, so a read that follows it shows the place from the first rows. */
    fun holdPlaceAgain() {
        slot.update { if (it == HeroSlot.Failed) HeroSlot.Loading else it }
    }

    /** The slot holds its place by the time the hub shows Browse all, whether or not the server has answered. */
    fun holdPlace() {
        slot.update { it ?: HeroSlot.Loading }
    }

    /** The slider list failed: a read that began before this may be answering for a server that was not there. */
    fun listFailed() {
        readSinceListFailed = false
    }

    /**
     * The slider list came back from outside this hub. A hero that failed, or one still waiting on a read that began before the list failed,
     * holds its place and is read again; one that is shown, gone, or waiting on a read that began after the failure (a refresh of this hub)
     * is left alone. Returns whether a read was started.
     */
    fun listRecovered(): Boolean {
        val held = slot.value
        if (held != HeroSlot.Failed && !(held == HeroSlot.Loading && !readSinceListFailed)) return false
        slot.value = HeroSlot.Loading
        if (readsRunning > 0 && readSinceListFailed) return false
        read()
        return true
    }

    /** A server with no trending list has no hero place at all; otherwise the place stays until the answer says there is nothing. */
    private suspend fun load() {
        readsRunning++
        readSinceListFailed = true
        try {
            fill()
        } finally {
            readsRunning--
        }
    }

    private suspend fun fill() {
        val mine = ++latestRead
        if (slot.value == null) slot.value = if (attempt { heroes.supported() }.getOrDefault(true)) HeroSlot.Loading else HeroSlot.Gone
        // A failed hero leaves the last one, or none: it never holds the rows.
        attempt { heroes.load(tab) }
            .onSuccess { titles ->
                // The scores are in a slide's first frame or not at all: they are read for a short, bounded wait before the hero shows,
                // because a score line that lands after it moves the slide's bottom-anchored copy.
                val scored = if (titles.isEmpty()) titles else heroes.withScores(titles, HERO_SETTLE_MS)
                if (mine == latestRead) {
                    slot.value = if (titles.isEmpty()) HeroSlot.Gone else HeroSlot.Shown(scored)
                    down.value = false
                }
            }.onFailure { error ->
                if (mine == latestRead) {
                    slot.update { if (it is HeroSlot.Shown) it else HeroSlot.Failed }
                    down.value = error.toSeerrError() == SeerrError.Unreachable
                }
            }
    }
}
