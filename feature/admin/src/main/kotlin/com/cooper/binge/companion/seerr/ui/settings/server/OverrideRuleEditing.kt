package com.cooper.binge.companion.seerr.ui.settings.server

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.seerr.SeerrServiceSettingsDto
import com.cooper.binge.companion.seerr.seerr.displayString
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.ui.Choice
import com.cooper.binge.companion.seerr.ui.settings.ServiceType
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.CrashBreadcrumbs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Matches `UserAdmission`'s `ALL_USERS_TAKE`: the "requested by" picker needs every user, not one page of them. */
private const val USERS_PAGE = 1000

/**
 * What the override rule page does, the same whether the rule is new or existing: read what its pickers offer, and change the
 * rule. The overrides are picked from what the chosen instance offers, reached through the same test call the instance page
 * uses, with the credentials the server holds. It works on whichever editor the page sits on, through [access].
 */
class OverrideRuleEditing(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val connection: SeerrConnection,
    listCatalog: ServerListCatalog,
    private val analytics: Analytics,
    private val crashBreadcrumbs: CrashBreadcrumbs,
    private val access: EditAccess<OverrideRuleForm, OverrideRuleExtras>,
) {
    /** The choices being read for the instance picked last; a newer pick cancels it (#1021). */
    private var choicesJob: Job? = null

    /** Filled by [load] so [loadChoices] can reuse the same fetch instead of re-fetching per instance pick. */
    private var radarrRecords: List<SeerrServiceSettingsDto> = emptyList()
    private var sonarrRecords: List<SeerrServiceSettingsDto> = emptyList()

    private val genres =
        GenreLookup(
            scope = scope,
            dispatcher = dispatcher,
            api = connection::api,
            current = { access.extras().genres },
            set = { choices -> access.editExtras { it.copy(genres = choices) } },
        )

    private val keywords =
        KeywordLookup(
            scope = scope,
            dispatcher = dispatcher,
            api = connection::api,
            current = { access.extras().keywords },
            edit = { change -> access.editExtras { it.copy(keywords = change(it.keywords)) } },
        )

    private val lists =
        ListChoicesLoader(
            scope = scope,
            dispatcher = dispatcher,
            catalog = listCatalog,
            held = { access.extras().lists[it] },
            set = { kind, choices -> access.editExtras { it.copy(lists = it.lists + (kind to choices)) } },
        )

    /** The rule [id] as the form, or an empty one for a new rule, with what its instance offers already being read. */
    suspend fun load(
        id: Int?,
        shown: (OverrideRuleForm) -> OverrideRuleForm = { it },
    ): OverrideRuleForm =
        coroutineScope {
            val api = connection.api()
            val radarr = async { api.radarrSettings() }
            val sonarr = async { api.sonarrSettings() }
            val users = async { attempt { api.users(take = USERS_PAGE).results }.getOrDefault(emptyList()) }
            val form =
                if (id == null) {
                    OverrideRuleForm()
                } else {
                    api.overrideRules().firstOrNull { it.id == id }?.toForm() ?: throw NoSuchElementException("rule $id")
                }
            radarrRecords = radarr.await()
            sonarrRecords = sonarr.await()
            val instances =
                radarrRecords.mapNotNull { it.toSummary(ServiceType.Radarr) } +
                    sonarrRecords.mapNotNull { it.toSummary(ServiceType.Sonarr) }
            val userChoices = users.await().map { user -> Choice(user.id, user.displayString() ?: user.id.toString()) }
            access.editExtras { it.copy(instances = instances, users = userChoices) }
            // What the page will show is the kept draft where there is one, so its instance is the one read.
            val showing = shown(form)
            showing.serviceId?.let { serviceId -> showing.serviceType?.let { type -> loadChoices(type, serviceId) } }
            showing.serviceType?.let { genres.ensure(it.genreSegment()) }
            keywords.name(showing.keywords.tagIds())
            form
        }

    /** Creates [draft] when it has no id, else puts it to its own, and answers with what the server holds. */
    suspend fun write(draft: OverrideRuleForm): OverrideRuleForm {
        val api = connection.api()
        val creating = draft.id == null
        val body = draft.toDto(forUpdate = !creating)
        crashBreadcrumbs.log("${if (creating) "creating" else "updating"} override rule")
        val answered = if (creating) api.createOverrideRule(body) else api.updateOverrideRule(draft.id, body)
        analytics.event(
            AnalyticsEvents.OVERRIDE_RULE_CHANGED,
            mapOf(AnalyticsEvents.PARAM_ACTION to if (creating) "created" else "updated"),
        )
        return answered.toForm()
    }

    /** Deletes rule [id]; the failure it ended in, or null once the server has deleted it. */
    suspend fun delete(id: Int): Throwable? {
        crashBreadcrumbs.key("override_rule_id", id.toString())
        crashBreadcrumbs.log("deleting override rule")
        return attempt { withContext(dispatcher) { connection.api().deleteOverrideRule(id) } }
            .onSuccess {
                analytics.event(AnalyticsEvents.OVERRIDE_RULE_CHANGED, mapOf(AnalyticsEvents.PARAM_ACTION to "deleted"))
            }.exceptionOrNull()
    }

    fun selectInstance(instance: DvrSummary) {
        access.edit {
            it.copy(
                serviceType = instance.type,
                serviceId = instance.id,
                profileId = null,
                rootFolder = null,
                tagIds = emptySet(),
            )
        }
        choicesJob?.cancel()
        choicesJob = scope.launch(dispatcher) { loadChoices(instance.type, instance.id) }
        genres.ensure(instance.type.genreSegment())
    }

    fun toggleUser(userId: Int) = access.edit { it.copy(userIds = it.userIds.toggled(userId)) }

    fun toggleGenre(genreId: Int) = access.edit { it.copy(genres = it.genres.withIdToggled(genreId)) }

    fun toggleKeyword(keywordId: Int) = access.edit { it.copy(keywords = it.keywords.withIdToggled(keywordId)) }

    /** Takes the language sheet's codes, which it joins by `|`, as the rule keeps them. */
    fun selectLanguages(codes: String) = access.edit { it.copy(languages = codes.languageCodes().joinToString(", ")) }

    fun searchKeywords(query: String) = keywords.search(query)

    fun loadKeywordNames(ids: List<Int>) = keywords.name(ids)

    /** Reads the language list for its sheet, once; a failed read can be asked for again. */
    fun loadLanguages() = lists.load(ServerList.Languages)

    fun toggleTag(tagId: Int) = access.edit { it.copy(tagIds = it.tagIds.toggled(tagId)) }

    /** The instance's stored connection is what the admin's read of it carries, so no key is typed here. */
    private suspend fun loadChoices(
        type: ServiceType,
        serviceId: Int,
    ) {
        access.editExtras { it.copy(choices = null, loadingChoices = true) }
        val records = if (type == ServiceType.Radarr) radarrRecords else sonarrRecords
        val choices =
            attempt {
                val record = records.firstOrNull { it.id == serviceId } ?: throw NoSuchElementException("instance $serviceId")
                connection.api().testDvr(type.apiSegment, record.toForm(type).toTestBody()).toChoices()
            }.getOrNull()
        // An answer for an instance the rule no longer names is dropped: another pick replaced it, and its own
        // load fills the choices in (#1021). The same guard RequestEditor.loadChoices keeps. The first load runs
        // before there is a draft, and its answer is the rule's own.
        val draft = access.draft()
        if (draft != null && (draft.serviceType != type || draft.serviceId != serviceId)) return
        access.editExtras { it.copy(choices = choices, loadingChoices = false) }
    }
}

/** The genre list a rule's instance type matches: Radarr's movies or Sonarr's TV. */
private fun ServiceType.genreSegment(): String = if (this == ServiceType.Radarr) "movie" else "tv"
