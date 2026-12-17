package com.cooper.binge.companion.seerr.ui.hubs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.onSettled
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtrasSource
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** How many of the titles last asked for are read again when the language changes. */
private const val READ_AGAIN_LIMIT = 12

/** A title's key in the television surfaces: its kind and TMDB id, since a movie and a series can share an id. */
fun titleExtrasKey(
    kind: TitleKind,
    tmdbId: Int,
): String = "${kind.name}-$tmdbId"

/** The kind and TMDB id a [titleExtrasKey] names, as the hub, a person's credits and a collection's parts build it; null for any other key. */
fun parseTitleKey(key: String): Pair<TitleKind, Int>? {
    val kind = TitleKind.entries.firstOrNull { key.startsWith(it.name + "-") } ?: return null
    return key.removePrefix(kind.name + "-").toIntOrNull()?.let { kind to it }
}

/**
 * What the extras cache holds: [answers] by title key, where a key that is present has been read and a null value is a read that failed.
 * It is a flat class because the cache has no loading or error of its own: a key with no answer is just not there yet.
 */
@Immutable
data class TitleExtrasState(
    val answers: Map<String, HubTitleExtras?> = emptyMap(),
)

/**
 * The cache behind a television page's focused-title details. The design system draws what the page hands it and asks, through [onNeedExtras],
 * for a title it has none for; this loads each title once, however often it is asked for and however many asks overlap, and drops
 * everything when the server or the account changes.
 */
@HiltViewModel
class TitleExtrasViewModel
    constructor(
        private val source: HubTitleExtrasSource,
        credentials: Flow<SeerrCredentials?>,
        contentLanguage: ContentLanguage = ContentLanguage(),
    ) : ViewModel() {
        @Inject
        constructor(
            source: HubTitleExtrasSource,
            connection: SeerrConnection,
            contentLanguage: ContentLanguage,
        ) : this(source, connection.credentials, contentLanguage)

        private val state = MutableStateFlow(TitleExtrasState())

        /** The answers so far. */
        val uiState: StateFlow<TitleExtrasState> = state.asStateFlow()

        /** Titles asked for in this generation and not yet cleared, so one that is loading or loaded is not asked for again. */
        private val asked = ConcurrentHashMap.newKeySet<String>()

        /** The titles asked for, the latest last, so a change of language reads again the ones the user was last looking at. */
        private val recent = LinkedHashSet<String>()

        /** Moves on at each clear, so a read that finishes after it cannot put an answer from the old server in the new cache. */
        @Volatile
        private var generation = 0

        init {
            viewModelScope.launch {
                credentials.distinctUntilChanged().drop(1).collect { clear() }
            }
            contentLanguage.onSettled(viewModelScope) { readAgain() }
        }

        /** A title's extras are wanted. Does nothing when it is loaded or already loading. */
        fun onNeedExtras(
            kind: TitleKind,
            tmdbId: Int,
        ) {
            val key = titleExtrasKey(kind, tmdbId)
            if (!asked.add(key)) return
            noteRecent(key)
            val started = generation
            viewModelScope.launch {
                val read = attempt { source.load(kind, tmdbId) }.getOrNull()
                if (started == generation) state.update { it.copy(answers = it.answers + (key to read)) }
            }
        }

        private fun clear() {
            generation++
            asked.clear()
            synchronized(recent) { recent.clear() }
            state.value = TitleExtrasState()
        }

        private fun noteRecent(key: String) =
            synchronized(recent) {
                recent.remove(key)
                recent += key
            }

        /**
         * The account's language changed. What was kept is in the old one, so the source drops it and the titles the user was last looking at
         * (the slide on screen, the card in focus) are read again, with the old text shown until the new answer lands: a slide does not blink
         * or change height. A read that fails keeps the old text, or answers null where there is none, so the key is not left asking. The rest are dropped, to be read when next asked for.
         */
        private fun readAgain() {
            source.forget()
            generation++
            val started = generation
            val keys = synchronized(recent) { recent.toList().takeLast(READ_AGAIN_LIMIT) }
            synchronized(recent) { recent.retainAll(keys.toSet()) }
            asked.retainAll(keys.toSet())
            state.update { held -> held.copy(answers = held.answers.filterKeys { it in keys }) }
            keys.forEach { key ->
                val (kind, id) = parseTitleKey(key) ?: return@forEach
                viewModelScope.launch {
                    val read = attempt { source.load(kind, id) }.getOrNull()
                    if (started != generation) return@launch
                    state.update { held ->
                        when {
                            read != null -> held.copy(answers = held.answers + (key to read))
                            key in held.answers -> held
                            else -> held.copy(answers = held.answers + (key to null))
                        }
                    }
                }
            }
        }
    }
