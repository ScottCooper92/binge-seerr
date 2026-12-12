package com.cooper.binge.companion.seerr.ui.grid

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverGridRepository
import com.cooper.binge.companion.seerr.discover.grid.FilterLookups
import com.cooper.homelab.core.presentation.search.QUERY_DEBOUNCE_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads what the filter sheet's pickers offer, for a grid of [kind]: once for the lists, and on demand for the streaming
 * providers of a region and the keywords a user searches. [knownKeywords] are names the opener already had, so their chips are named in
 * the first frame. It holds no Android type, so the view model that owns it is tested
 * on the JVM.
 */
@OptIn(FlowPreview::class)
class FilterVocabularyLoader(
    private val scope: CoroutineScope,
    private val kind: TitleKind,
    private val grid: DiscoverGridRepository,
    private val lookups: FilterLookups,
    knownKeywords: Map<Int, String> = emptyMap(),
) {
    private val state = MutableStateFlow(FilterVocabulary(keywordNames = knownKeywords))
    private val keywordQuery = MutableStateFlow("")
    private val regionsRequested = mutableSetOf<String>()
    private var opened: Set<Int> = emptySet()
    private var listsFailed = false

    val vocabulary: StateFlow<FilterVocabulary> = state

    /** Loads the lists, and names the keywords the grid was opened with. */
    fun load(namedKeywords: Set<Int>) {
        opened = namedKeywords
        scope.launch { loadLists() }
        scope.launch {
            keywordQuery.debounce(QUERY_DEBOUNCE_MS).collectLatest { runKeywordSearch(it.trim()) }
        }
    }

    /** Asks again for the lists that did not load, so the grid's Retry brings back the filter rows as well as the titles. */
    fun retryFailed() {
        if (!listsFailed) return
        scope.launch { loadLists() }
    }

    /** The list [load] gives, or [previous] when it fails, so asking again never empties a list that had loaded. */
    private suspend fun <T> list(
        previous: T,
        load: suspend () -> T,
    ): T = attempt { load() }.onFailure { listsFailed = true }.getOrDefault(previous)

    private suspend fun loadLists() {
        listsFailed = false
        val capabilities = list(state.value.capabilities) { lookups.capabilities() }
        val genres = list(state.value.genres) { grid.genres(kind) }
        val languages = list(state.value.languages) { grid.languages() }
        state.update { it.copy(genres = genres, languages = languages, capabilities = capabilities) }
        if (capabilities.watch) loadWatch()
        if (capabilities.certification) loadCertifications()
        if (opened.isNotEmpty()) nameKeywords(opened)
    }

    private suspend fun loadWatch() {
        // No default region is not a failure: a user with no region, on a server with none, on a phone with no country has none to offer.
        val default = list(state.value.defaultRegion) { lookups.defaultRegion() }
        state.update { it.copy(defaultRegion = default) }
        default?.let { providersFor(it) }
    }

    private suspend fun loadCertifications() {
        val ratings = list(state.value.certifications) { lookups.certifications(kind) }
        state.update { it.copy(certifications = ratings) }
    }

    /** Loads the streaming providers of [region], once; the sheet asks as the user picks a region. */
    fun needProviders(region: String) {
        if (regionsRequested.contains(region)) return
        scope.launch { providersFor(region) }
    }

    private suspend fun providersFor(region: String) {
        if (!regionsRequested.add(region)) return
        val providers = attempt { lookups.providers(kind, region) }
        val found = providers.getOrNull()
        if (found == null) regionsRequested.remove(region)
        state.update {
            if (found == null) {
                it.copy(providersFailed = it.providersFailed + region)
            } else {
                it.copy(providers = it.providers + (region to found), providersFailed = it.providersFailed - region)
            }
        }
    }

    /** Searches the keywords for [query]; a newer one replaces it, and blank clears the results. */
    fun searchKeywords(query: String) {
        keywordQuery.value = query
        if (query.isBlank()) state.update { it.copy(keywordResults = null, keywordsFailed = false) }
    }

    private suspend fun runKeywordSearch(query: String) {
        if (query.isBlank()) return
        val found = attempt { lookups.searchKeywords(query) }.getOrNull()
        state.update {
            it.copy(
                keywordResults = found ?: it.keywordResults,
                keywordsFailed = found == null,
                keywordNames = it.keywordNames + found.orEmpty().associate { option -> option.id.toInt() to option.name },
            )
        }
    }

    /** Names the keywords with these [ids] that are not yet named. */
    fun nameKeywords(ids: Set<Int>) {
        val missing = ids - state.value.keywordNames.keys
        if (missing.isEmpty()) return
        scope.launch {
            val names = attempt { lookups.keywordNames(missing) }.getOrDefault(emptyMap())
            state.update { it.copy(keywordNames = it.keywordNames + names) }
        }
    }
}
