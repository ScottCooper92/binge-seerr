package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.telemetry.operationFailed
import com.cooper.binge.companion.seerr.ui.users.settings.CommitFormViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.SavedDraft
import com.cooper.binge.companion.seerr.ui.users.settings.SettingsEditorViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.WriteReporting
import com.cooper.homelab.core.presentation.editor.CommitState
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.ReadBackCheck
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.serializer
import javax.inject.Inject

/** What a picker over the slider page shows: the draft being edited and the extras beside it; null until the slider is read. */
data class SliderView(
    val draft: SliderForm,
    val extras: SliderExtras,
)

/** What both slider view models give the pickers that open over the page: the page's own editing, and what it holds. */
interface SliderHost {
    val editing: SliderEditing
    val view: StateFlow<SliderView?>
}

/**
 * A new custom slider: its title, its kind, and what it queries. Keywords are picked by search and a genre from the server's
 * list, both kept as the ids the server stores; the other kinds are typed. It keeps its explicit Create.
 */
@HiltViewModel
class NewSliderViewModel
    @Inject
    constructor(
        private val connection: SeerrConnection,
        sliders: DiscoverSliderRepository,
        listCatalog: ServerListCatalog,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        savedState: SavedStateHandle,
        analytics: Analytics,
    ) : CommitFormViewModel<SliderForm, SliderExtras>(
            SliderExtras(),
            dispatcher,
            WriteReporting(analytics, connection, "discover_slider_save"),
            // A new slider's form, kept across the process being killed (#1246). It holds no credential.
            SavedDraft(savedState, serializer<SliderForm>()),
        ),
        SliderHost {
        private val keeper = SavedDraft(savedState, serializer<SliderForm>())

        override val editing =
            SliderEditing(
                scope = viewModelScope,
                dispatcher = dispatcher,
                connection = connection,
                listCatalog = listCatalog,
                sliders = sliders,
                analytics = analytics,
                access = EditAccess(draft = { ready()?.draft }, edit = ::edit, extras = ::currentExtras, editExtras = ::editExtras),
            )

        override val view: StateFlow<SliderView?> =
            state
                .map { (it as? CommitState.Ready)?.let { ready -> SliderView(ready.draft, ready.extras) } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            reload()
        }

        override suspend fun load(): SliderForm = editing.load(id = null, shown = { keeper.restoreOver(it) ?: it })

        override suspend fun write(draft: SliderForm): SliderForm = editing.write(draft)

        override fun canSave(draft: SliderForm): Boolean = draft.valid
    }

/**
 * An existing custom slider, which saves as it changes (#930), each write the saved slider with the change in it. A change that
 * leaves it without a title or the data its kind needs (a new kind drops the old kind's data) is held until it is whole again.
 */
@HiltViewModel(assistedFactory = EditSliderViewModel.Factory::class)
class EditSliderViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        private val sliders: DiscoverSliderRepository,
        listCatalog: ServerListCatalog,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        @Assisted private val id: Int,
        @ApplicationScope appScope: CoroutineScope,
        private val analytics: Analytics = NoOpAnalytics,
    ) : SettingsEditorViewModel<SliderForm, SliderExtras>(
            SliderExtras(),
            dispatcher,
            appScope,
            WriteReporting(analytics, connection, "discover_slider_save"),
            ReadBackCheck.off(),
        ),
        SliderHost {
        override val editing =
            SliderEditing(
                scope = viewModelScope,
                dispatcher = dispatcher,
                connection = connection,
                listCatalog = listCatalog,
                sliders = sliders,
                analytics = analytics,
                access = EditAccess(draft = { ready()?.draft }, edit = ::edit, extras = ::currentExtras, editExtras = ::editExtras),
            )

        override val view: StateFlow<SliderView?> =
            state
                .map { (it as? EditorState.Ready)?.let { ready -> SliderView(ready.draft, ready.extras) } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            reload()
        }

        override suspend fun load(): SliderForm = editing.load(id)

        override suspend fun write(draft: SliderForm): SliderForm = editing.write(draft)

        override fun canSave(draft: SliderForm): Boolean = draft.valid

        fun delete() {
            val unsent = ready()?.takeIf { it.dirty }?.draft
            // A change still waiting would otherwise be written to the slider as it goes.
            discardUnsent()
            // On the main thread, as save-as-made needs: only the request hops to the dispatcher.
            viewModelScope.launch {
                withContext(dispatcher) { attempt { sliders.delete(id) } }
                    .onSuccess {
                        analytics.event(AnalyticsEvents.DISCOVER_SLIDER_CHANGED, mapOf(AnalyticsEvents.PARAM_ACTION to "deleted"))
                        notify(PageEvent.Deleted)
                    }.onFailure { failure ->
                        analytics.operationFailed("discover_slider_delete", failure, connection)
                        notify(PageEvent.Failed.from(failure))
                        // The slider is still there, so the change discarded above is owed to it again. An edit made while the
                        // request ran has scheduled its own write, which carries the change too, so only an untouched draft is resent.
                        unsent?.takeIf { ready()?.draft == it }?.let { resendDiscarded(it) }
                    }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(id: Int): EditSliderViewModel
        }
    }
