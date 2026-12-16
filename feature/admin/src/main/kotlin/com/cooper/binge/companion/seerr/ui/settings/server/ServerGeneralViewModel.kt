package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.ContentLanguageKey
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrMainSettingsDto
import com.cooper.binge.companion.seerr.seerr.SeerrUserMainSettingsDto
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.SettingsEditorViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.WriteReporting
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The server's general settings: the main form as an editor over `settings/main`, with the API key, the fork (for
 * its display languages) and the server's region and language lists beside it, each list read only when its picker
 * opens. The server answers a write with the whole record, which is what is adopted; the key lives in the extras
 * rather than the draft because regenerating it is not an edit to save. It saves as made: every setting stands alone,
 * and `settings/main` merges what it is sent.
 */
@HiltViewModel
class ServerGeneralViewModel
    @Inject
    constructor(
        private val connection: SeerrConnection,
        private val listCatalog: ServerListCatalog,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        @ApplicationScope appScope: CoroutineScope,
        private val analytics: Analytics = NoOpAnalytics,
        private val contentLanguage: ContentLanguage = ContentLanguage(),
    ) : SettingsEditorViewModel<ServerGeneralSettings, ServerGeneralExtras>(
            ServerGeneralExtras(),
            dispatcher,
            appScope,
            WriteReporting(analytics, connection, "server_general_save"),
            serverGeneralReadBackCheck(),
        ) {
        /** The server's display language, regions and Discover language as last read or saved, for what a save changes in them. */
        private var serverDefaults = ContentLanguageKey.Blank

        init {
            reload()
        }

        override suspend fun load(): ServerGeneralSettings =
            coroutineScope {
                val api = connection.api()
                val profile = async { connection.profile() }
                val main = api.mainSettings()
                val server = profile.await()
                val variant = server.variant
                serverDefaults = main.toContentDefaults()
                editExtras { current ->
                    current.copy(
                        apiKey = current.apiKey.copy(key = main.apiKey.orEmpty()),
                        variant = variant,
                    )
                }
                main.toServerGeneral(variant, server.hasStreamingRegion)
            }

        override suspend fun write(draft: ServerGeneralSettings): ServerGeneralSettings {
            val answered = connection.api().updateMainSettings(draft.toBody())
            analytics.serverSettingChanged("general")
            tellContentLanguage(answered)
            val server = connection.profile()
            return answered.toServerGeneral(server.variant, server.hasStreamingRegion)
        }

        /**
         * The defaults the server answers in changed under every user who has no choice of their own (#3232), so what shows titles
         * reads again, as it does when the account's own choice is saved. Whether this user has one is read from the server if the
         * account page has not already; a failed read leaves it, since nothing says what they chose.
         */
        private suspend fun tellContentLanguage(answered: SeerrMainSettingsDto) {
            val saved = answered.toContentDefaults()
            if (!contentLanguage.isRead) {
                attempt {
                    val own = connection.api().userMainSettings(connection.authenticatedUser().id)
                    contentLanguage.readQuietly(own.toContentKey(), serverDefaults)
                }
            }
            serverDefaults = saved
            contentLanguage.serverDefaultsSaved(saved)
        }

        override fun canSave(draft: ServerGeneralSettings): Boolean = draft.valid

        override fun refusal(error: SeerrError?) = editExtras { it.copy(refusal = error) }

        /** Drops the refusal a page was showing, as it is left. */
        fun clearRefusal() = editExtras { it.copy(refusal = null) }

        private val lists =
            ListChoicesLoader(
                scope = viewModelScope,
                dispatcher = dispatcher,
                catalog = listCatalog,
                held = { currentExtras().lists[it] },
                set = { kind, choices -> editExtras { it.copy(lists = it.lists + (kind to choices)) } },
            )

        /** Reads [kind]'s list for its picker, once; a failed read can be asked for again. */
        fun loadList(kind: ServerList) = lists.load(kind)

        private val keywords =
            KeywordLookup(
                scope = viewModelScope,
                dispatcher = dispatcher,
                api = connection::api,
                current = { currentExtras().keywords },
                edit = { change -> editExtras { it.copy(keywords = change(it.keywords)) } },
            )

        /** Names the blocklisted tags the draft holds, once each: the server keeps them as TMDB ids. */
        fun loadKeywordNames(ids: List<Int>) = keywords.name(ids)

        /**
         * Re-reads the blocklisted tags after the tags page has saved them, into the saved record and the draft alike, so
         * the row shows what the server holds without disturbing an unsaved edit elsewhere on the page.
         */
        fun refreshBlocklistTags() {
            if (ready() == null) return
            viewModelScope.launch(dispatcher) {
                val tags = attempt { connection.api().mainSettings() }.getOrNull()?.tags ?: return@launch
                editSaved { it.copy(blocklist = it.blocklist?.copy(tags = tags)) }
            }
        }

        fun toggleReveal() = editExtras { it.copy(apiKey = it.apiKey.copy(revealed = !it.apiKey.revealed)) }

        /**
         * Replaces the key. When this app is itself signed in with it, the new one is validated and
         * saved in the same step — the old one stopped working the moment the server answered, so
         * leaving the connection on it would sign the app out.
         *
         * The new key is adopted into the extras whether or not the reconnect probe then succeeds.
         * The regenerate call is what invalidated the old key, so a probe failure must not discard
         * the new key: it is the only copy the app ever sees.
         */
        fun regenerateApiKey() {
            if (currentExtras().apiKey.regenerating) return
            editExtras { it.copy(apiKey = it.apiKey.copy(regenerating = true)) }
            viewModelScope.launch(dispatcher) {
                attempt {
                    connection
                        .api()
                        .regenerateApiKey()
                        .apiKey
                        .orEmpty()
                }.onSuccess { key ->
                    analytics.serverSettingChanged("api_key", action = "regenerated")
                    editExtras { it.copy(apiKey = it.apiKey.copy(key = key, regenerating = false)) }
                    val current = connection.current()
                    if (current.auth is SeerrAuth.ApiKey && key.isNotEmpty()) {
                        connection.connect(current.baseUrl, SeerrAuth.ApiKey(key)).onFailure { failure ->
                            notify(PageEvent.Failed.from(failure))
                            return@launch
                        }
                    }
                    notify(PageEvent.Notice(R.string.server_settings_api_key_regenerated))
                }.onFailure { failure ->
                    editExtras { it.copy(apiKey = it.apiKey.copy(regenerating = false)) }
                    notify(PageEvent.Failed.from(failure))
                }
            }
        }
    }

/** How long the tags page waits after the last keystroke before it searches. */
const val KEYWORD_SEARCH_DEBOUNCE_MILLIS = 300L

private fun SeerrMainSettingsDto.toContentDefaults(): ContentLanguageKey =
    ContentLanguageKey(
        locale = locale.orEmpty().trim(),
        region = (discoverRegion ?: region).orEmpty().trim(),
        streamingRegion = streamingRegion.orEmpty().trim(),
        originalLanguage = originalLanguage.orEmpty().trim(),
    )

private fun SeerrUserMainSettingsDto.toContentKey(): ContentLanguageKey =
    ContentLanguageKey(
        locale = locale.orEmpty().trim(),
        region = (region ?: discoverRegion).orEmpty().trim(),
        streamingRegion = streamingRegion.orEmpty().trim(),
        originalLanguage = originalLanguage.orEmpty().trim(),
    )
