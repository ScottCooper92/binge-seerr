package com.cooper.binge.companion.seerr.ui.settings.server

import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.homelab.core.telemetry.Analytics
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * What the slider page does beside the form, the same whether the slider is new or existing: change the kind, pick what it
 * queries, and look names up. It works on whichever editor the page sits on, through [access].
 */
class SliderEditing(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    connection: SeerrConnection,
    listCatalog: ServerListCatalog,
    private val sliders: DiscoverSliderRepository,
    private val analytics: Analytics,
    private val access: EditAccess<SliderForm, SliderExtras>,
) {
    private val keywords =
        KeywordLookup(
            scope = scope,
            dispatcher = dispatcher,
            api = connection::api,
            current = { access.extras().keywords },
            edit = { change -> access.editExtras { it.copy(keywords = change(it.keywords)) } },
        )

    private val studios =
        CompanyLookup(
            scope = scope,
            dispatcher = dispatcher,
            api = connection::api,
            current = { access.extras().studios },
            edit = { change -> access.editExtras { it.copy(studios = change(it.studios)) } },
        )

    private val lists =
        ListChoicesLoader(
            scope = scope,
            dispatcher = dispatcher,
            catalog = listCatalog,
            held = { access.extras().regions },
            set = { _, choices -> access.editExtras { it.copy(regions = choices) } },
        )

    private val readers =
        SliderReaders(
            scope = scope,
            dispatcher = dispatcher,
            api = connection::api,
            current = access.extras,
            edit = { change -> access.editExtras(change) },
            nameKeywords = keywords::name,
            nameStudio = studios::name,
        )

    /** The slider [id] as the form, or an empty one for a new slider, with what its kind needs to name its data already being read. */
    suspend fun load(
        id: Int?,
        shown: (SliderForm) -> SliderForm = { it },
    ): SliderForm {
        val form =
            if (id == null) {
                SliderForm()
            } else {
                sliders.refresh().firstOrNull { it.id == id }?.toForm() ?: throw NoSuchElementException("slider $id")
            }
        // What the page will show is the kept draft where there is one, so it is the draft that is named and offered.
        readers.readFor(shown(form))
        return form
    }

    /** Creates [draft] when it has no id, else puts it to its own, and answers with what the server holds. */
    suspend fun write(draft: SliderForm): SliderForm =
        draft.id
            .let { id ->
                if (id == null) sliders.add(draft) else sliders.update(id, draft)
            }.also {
                analytics.event(
                    AnalyticsEvents.DISCOVER_SLIDER_CHANGED,
                    mapOf(AnalyticsEvents.PARAM_ACTION to if (draft.id == null) "created" else "updated"),
                )
            }

    /**
     * A kind that keeps its data differently drops it: ids picked for one kind mean nothing to another, a movie genre
     * is not a TV one, and a provider list is one kind's. Keyword ids are the same for both of their kinds, so those
     * stay.
     */
    fun selectType(type: SliderType) {
        val draft = access.draft()
        val keepsData = draft != null && draft.type.keepsDataFor(type)
        access.edit { it.copy(type = type, data = if (keepsData) it.data else "") }
        // A kind that dropped its data reads for the new one. A kind that kept it has its names and lists already, except
        // the genres, which are asked for again so that a read that failed is tried again.
        if (keepsData) readers.ensureGenres(type) else readers.readFor(SliderForm(type = type, data = ""))
    }

    fun toggleKeyword(keywordId: Int) = access.edit { it.copy(data = it.data.withIdToggled(keywordId)) }

    fun selectGenre(genreId: Int) = access.edit { it.copy(data = genreId.toString()) }

    fun searchStudios(query: String) = studios.search(query)

    /** Takes [company] as the slider's studio, and keeps its name so the row can show it. */
    fun selectStudio(company: Company) {
        access.editExtras { it.copy(studios = it.studios.copy(names = it.studios.names + (company.id to company.name))) }
        access.edit { it.copy(data = company.id.toString()) }
    }

    /** Reads the streaming regions for the region sheet, once; a failed read can be asked for again. */
    fun loadRegions() = lists.load(ServerList.StreamingRegions)

    /** A new region has its own providers: the ones picked in the last are dropped and the new region's are read. */
    fun selectRegion(code: String) {
        val type = access.draft()?.type ?: return
        access.edit { form -> form.copy(data = StreamingPick(region = code).encode()) }
        if (code.isBlank()) access.editExtras { it.copy(providers = ProviderChoices.Idle) } else readers.providers(type, code)
    }

    fun toggleProvider(providerId: Int) =
        access.edit {
            it.copy(
                data =
                    it.data
                        .toStreamingPick()
                        .withProviderToggled(providerId)
                        .encode(),
            )
        }

    fun nameNetwork(id: Int) = readers.network(id)

    fun searchKeywords(query: String) = keywords.search(query)

    fun loadKeywordNames(ids: List<Int>) = keywords.name(ids)
}
