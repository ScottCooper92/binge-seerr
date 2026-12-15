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
) {
    /** This key with each blank value taken from [defaults], the server's own: what the server answers in, which is what a change moves. */
    fun over(defaults: ContentLanguageKey): ContentLanguageKey =
        ContentLanguageKey(
            locale = locale.ifBlank { defaults.locale },
            region = region.ifBlank { defaults.region },
            streamingRegion = streamingRegion.ifBlank { defaults.streamingRegion },
            originalLanguage = originalLanguage.ifBlank { defaults.originalLanguage },
        )

    companion object {
        /** No value at all: the server's defaults not known, or none set. */
        val Blank = ContentLanguageKey(locale = "", region = "", streamingRegion = "", originalLanguage = "")
    }
}

/**
 * The language the signed-in user's titles are read in, and when a change to it is acted on (#3225).
 *
 * The account's settings page tells this what it read ([read]) and what it saved ([saved]). A change forgets the title names kept in the
 * old language at once. What is on screen is read again once, when the user leaves the settings ([settled]), and only if the values are
 * not where they were when the screens under the settings last loaded. Whoever shows titles listens to [generation].
 *
 * What the server answers in is the user's own value, or the server's default where they have none. An admin's save of those defaults
 * is [serverDefaultsSaved], and moves what is on screen only for a value the user has not chosen themselves.
 */
class ContentLanguage(
    private val forgetTitles: suspend () -> Unit = {},
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val deviceTag: () -> String = { Locale.getDefault().toLanguageTag() },
) {
    private val lock = Any()

    /** What the screens were loaded with, the defaults filled in. */
    private var shown: ContentLanguageKey? = null
    private var chosen: ContentLanguageKey? = null
    private var defaults = ContentLanguageKey.Blank
    private var open = false
    private val moves = MutableStateFlow(0)

    /** Moves each time what is on screen is to be read again; a view model remembers the value it started on and reloads when it differs. */
    val generation: StateFlow<Int> = moves.asStateFlow()

    /** The language names are kept under: the device's, which the app's own text follows, and what the account chose. */
    val tag: String
        get() = synchronized(lock) { deviceTag() + "|" + effective().orEmptyKey() }

    /** Whether the user's own values have been read, so a save of the server's defaults can tell what they leave unchosen. */
    val isRead: Boolean
        get() = synchronized(lock) { chosen != null }

    /**
     * The account's values as the settings page read them, with the server's [defaults] they fall back to. The first reading is what the
     * screens under it were loaded with.
     */
    fun read(
        key: ContentLanguageKey,
        defaults: ContentLanguageKey = ContentLanguageKey.Blank,
    ) {
        synchronized(lock) {
            // Only the first reading opens the settings: the re-read a write ends with comes after the page may have been left.
            if (shown == null) {
                this.defaults = defaults
                shown = key.over(defaults)
                chosen = key
                open = true
            }
        }
    }

    /**
     * The first reading from somewhere that is not the settings page, an admin's page that saved the server's defaults: it opens nothing,
     * so the save it goes with is acted on at once. A no-op once the values have been read.
     */
    fun readQuietly(
        key: ContentLanguageKey,
        defaults: ContentLanguageKey,
    ) {
        synchronized(lock) {
            if (shown == null) {
                this.defaults = defaults
                shown = key.over(defaults)
                chosen = key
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
            defaults = ContentLanguageKey.Blank
            open = false
        }
    }

    /**
     * The account's values were saved as [key]. Names kept in another language are forgotten now, once. A save that lands after the user
     * has left the settings, as a write outlives its page, is acted on at once, because nothing else will.
     */
    fun saved(key: ContentLanguageKey) = change(needsReading = false) { chosen = key }

    /**
     * An admin saved the server's own values as [saved]. It moves what the server answers only for a value the user has not chosen, so
     * it is acted on as [saved] is only where that differs. Nothing is read until the user's values are, through [read] or [readQuietly].
     */
    fun serverDefaultsSaved(saved: ContentLanguageKey) = change(needsReading = true) { defaults = saved }

    private fun change(
        needsReading: Boolean,
        apply: () -> Unit,
    ) {
        var changed = false
        var left = false
        synchronized(lock) {
            if (needsReading && chosen == null) return
            val before = effective()
            apply()
            if (effective() != before) {
                changed = true
                left = !open
            }
        }
        if (changed) scope.launch { forgetTitles() }
        if (left) settled()
    }

    private fun effective(): ContentLanguageKey? = chosen?.over(defaults)

    /**
     * The user has left the settings. Reads again what is on screen, once, if the values differ from those it was loaded with; a change
     * that was put back, or none at all, reads nothing, and a second call before another change reads nothing either.
     */
    fun settled() {
        val moved =
            synchronized(lock) {
                open = false
                if (effective() == shown) {
                    false
                } else {
                    shown = effective()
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
