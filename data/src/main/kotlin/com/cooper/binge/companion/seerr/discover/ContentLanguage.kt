package com.cooper.binge.companion.seerr.discover

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * What the server answers titles in for the signed-in user: their display language, the two regions and the Discover language.
 * A blank value is the server's own, so the key says only what the user chose.
 */
data class ContentLanguageKey(
    val locale: String,
    val region: String,
    val streamingRegion: String,
    val originalLanguage: String,
)

/**
 * The language the signed-in user's titles are read in, and when a change to it is acted on (#3225).
 *
 * The account's settings page tells this what it read ([read]) and what it saved ([saved]). A change forgets the title names kept in the
 * old language at once, which is cheap and keeps nothing stale on disk if the app is closed before the user leaves. What is on screen
 * is read again once, when the user leaves the settings ([settled]), and only if the four values are not where they were when the screens
 * under the settings last loaded. Whoever shows titles listens to [generation], which moves on each such reading.
 */
class ContentLanguage(
    private val forgetTitles: suspend () -> Unit = {},
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val deviceTag: () -> String = { Locale.getDefault().toLanguageTag() },
) {
    private val lock = Any()
    private var shown: ContentLanguageKey? = null
    private var chosen: ContentLanguageKey? = null
    private var open = false
    private val moves = MutableStateFlow(0)

    /** Moves each time what is on screen is to be read again; a view model remembers the value it started on and reloads when it differs. */
    val generation: StateFlow<Int> = moves.asStateFlow()

    /** The language names are kept under: the device's, which the app's own text follows, and what the account chose. */
    val tag: String
        get() = synchronized(lock) { deviceTag() + "|" + chosen.orEmptyKey() }

    /** The account's values as the settings page read them. The first reading is what the screens under it were loaded with. */
    fun read(key: ContentLanguageKey) {
        synchronized(lock) {
            // Only the first reading opens the settings: the re-read a write ends with comes after the page may have been left.
            if (shown == null) {
                shown = key
                chosen = key
                open = true
            }
        }
    }

    /** The user has entered the settings, so a save is not acted on until [settled]. A page that outlives a visit calls it on each visit. */
    fun entered() {
        synchronized(lock) { open = true }
    }

    /** The connected server or account changed: what was read belongs to another account, so the next reading starts over. */
    fun forget() {
        synchronized(lock) {
            shown = null
            chosen = null
            open = false
        }
    }

    /**
     * The account's values were saved as [key]. Names kept in another language are forgotten now, once. A save that lands after the user
     * has left the settings, as a write outlives its page, is acted on at once, because nothing else will.
     */
    fun saved(key: ContentLanguageKey) {
        var changed = false
        var left = false
        synchronized(lock) {
            if (chosen != key) {
                chosen = key
                changed = true
                left = !open
            }
        }
        if (changed) scope.launch { forgetTitles() }
        if (left) settled()
    }

    /**
     * The user has left the settings. Reads again what is on screen, once, if the values differ from those it was loaded with; a change
     * that was put back, or none at all, reads nothing, and a second call before another change reads nothing either.
     */
    fun settled() {
        val moved =
            synchronized(lock) {
                open = false
                if (chosen == shown) {
                    false
                } else {
                    shown = chosen
                    true
                }
            }
        if (moved) moves.value += 1
    }
}

/**
 * Runs [reload] each time [ContentLanguage.settled] moves, on [scope], which is a view model's. A view model made after the change
 * loads with the new language anyway, so only a move after this was attached counts. One helper, so no screen writes its own collector.
 */
fun ContentLanguage.onSettled(
    scope: CoroutineScope,
    reload: () -> Unit,
) {
    var seen = generation.value
    scope.launch {
        generation.collect { now ->
            if (now != seen) {
                seen = now
                reload()
            }
        }
    }
}

private fun ContentLanguageKey?.orEmptyKey(): String =
    this
        ?.let {
            "${it.locale}|${it.region}|${it.streamingRegion}|${it.originalLanguage}"
        }.orEmpty()
