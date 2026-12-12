package com.cooper.binge.companion.seerr.ui.hubs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.binge.companion.seerr.discover.TitleKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * TMDB's genre names by id for movies and for series, for a television page whose cards come from a list that carries genre ids and not
 * names (a collection's films, a person's credits). It reads them through the shared [GenreNameSource] when the page opens, so a hub that has already named them costs no request. A server that cannot name genres leaves
 * the map empty, and the cards show no genre line, as a hub card does.
 */
@HiltViewModel
class GenreNamesViewModel
    @Inject
    constructor(
        private val genres: GenreNameSource,
    ) : ViewModel() {
        private val state = MutableStateFlow<Map<TitleKind, Map<Int, String>>>(emptyMap())

        /** The names read so far, empty until the read answers. */
        val uiState: StateFlow<Map<TitleKind, Map<Int, String>>> = state.asStateFlow()

        init {
            viewModelScope.launch {
                state.value = KINDS.associateWith { kind -> genres.namesOrEmpty(kind) }
            }
        }

        private companion object {
            val KINDS = listOf(TitleKind.Movie, TitleKind.Series)
        }
    }
