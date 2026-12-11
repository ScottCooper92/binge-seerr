package com.cooper.binge.companion.seerr.ui.hubs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.discover.TitleKind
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

/** A title's key in the television surfaces: its kind and TMDB id, since a movie and a series can share an id. */
fun titleExtrasKey(
    kind: TitleKind,
    tmdbId: Int,
): String = "${kind.name}-$tmdbId"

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
    ) : ViewModel() {
        @Inject
        constructor(source: HubTitleExtrasSource, connection: SeerrConnection) : this(source, connection.credentials)

        private val state = MutableStateFlow(TitleExtrasState())

        /** The answers so far. */
        val uiState: StateFlow<TitleExtrasState> = state.asStateFlow()

        /** Titles asked for in this generation and not yet cleared, so one that is loading or loaded is not asked for again. */
        private val asked = ConcurrentHashMap.newKeySet<String>()

        /** Moves on at each clear, so a read that finishes after it cannot put an answer from the old server in the new cache. */
        @Volatile
        private var generation = 0

        init {
            viewModelScope.launch {
                credentials.distinctUntilChanged().drop(1).collect { clear() }
            }
        }

        /** A title's extras are wanted. Does nothing when it is loaded or already loading. */
        fun onNeedExtras(
            kind: TitleKind,
            tmdbId: Int,
        ) {
            val key = titleExtrasKey(kind, tmdbId)
            if (!asked.add(key)) return
            val started = generation
            viewModelScope.launch {
                val read = attempt { source.load(kind, tmdbId) }.getOrNull()
                if (started == generation) state.update { it.copy(answers = it.answers + (key to read)) }
            }
        }

        private fun clear() {
            generation++
            asked.clear()
            state.value = TitleExtrasState()
        }
    }
