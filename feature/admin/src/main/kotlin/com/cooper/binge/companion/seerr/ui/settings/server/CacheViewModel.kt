package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.telemetry.operationFailed
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvents
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject

/** The cache page: the API caches, the image caches and, on Seerr 3, the DNS cache; a flush re-reads the counts. */
@HiltViewModel
class CacheViewModel
    @Inject
    constructor(
        private val connection: SeerrConnection,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        private val analytics: Analytics = NoOpAnalytics,
    ) : ViewModel() {
        private val state = MutableStateFlow<CacheUiState>(CacheUiState.Loading)
        val uiState: StateFlow<CacheUiState> = state.asStateFlow()

        private val page = PageEvents()
        val events: Flow<PageEvent> = page.flow

        init {
            reload()
        }

        fun reload() {
            state.value = CacheUiState.Loading
            viewModelScope.launch(dispatcher) { state.value = read() }
        }

        /** A pull: re-reads the caches and swaps them in, keeping what shows until then. A failed read leaves them as they are. */
        fun refresh() {
            val ready = state.value as? CacheUiState.Ready ?: return
            if (ready.isRefreshing) return
            state.update { current -> (current as? CacheUiState.Ready)?.copy(isRefreshing = true) ?: current }
            viewModelScope.launch(dispatcher) {
                attempt { connection.api().caches().toReady() }
                    .onSuccess { fresh -> state.value = fresh.copy(busyIds = busy()) }
                    .onFailure { failure ->
                        state.update { current -> (current as? CacheUiState.Ready)?.copy(isRefreshing = false) ?: current }
                        page.send(PageEvent.Failed.from(failure))
                    }
            }
        }

        fun flush(cacheId: String) = flushing(cacheId) { api -> api.flushCache(cacheId) }

        fun flushDnsEntry(hostname: String) = flushing("dns:$hostname") { api -> api.flushDnsEntry(hostname) }

        private fun flushing(
            key: String,
            call: suspend (SeerrApi) -> Response<Unit>,
        ) {
            val ready = state.value as? CacheUiState.Ready ?: return
            if (key in ready.busyIds) return
            state.value = ready.copy(busyIds = ready.busyIds + key)
            viewModelScope.launch(dispatcher) {
                attempt {
                    val response = call(connection.api())
                    if (!response.isSuccessful) throw HttpException(response)
                }.onSuccess {
                    analytics.event(AnalyticsEvents.CACHE_FLUSHED, mapOf(AnalyticsEvents.PARAM_TYPE to key.substringBefore(':')))
                    val reread = read()
                    state.value = if (reread is CacheUiState.Ready) reread.copy(busyIds = busy() - key) else reread
                    page.send(PageEvent.Notice(R.string.server_settings_cache_flushed))
                }.onFailure { failure ->
                    analytics.operationFailed("cache_flush", failure, connection)
                    state.update { current -> (current as? CacheUiState.Ready)?.copy(busyIds = current.busyIds - key) ?: current }
                    page.send(PageEvent.Failed.from(failure))
                }
            }
        }

        private fun busy(): Set<String> = (state.value as? CacheUiState.Ready)?.busyIds.orEmpty()

        private suspend fun read(): CacheUiState =
            attempt { connection.api().caches().toReady() }
                .getOrElse { CacheUiState.Error(it.toSeerrError()) }
    }
