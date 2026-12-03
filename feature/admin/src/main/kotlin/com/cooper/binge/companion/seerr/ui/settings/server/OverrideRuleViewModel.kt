package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.ui.users.settings.CommitFormViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.SavedDraft
import com.cooper.binge.companion.seerr.ui.users.settings.SettingsEditorViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.WriteReporting
import com.cooper.homelab.core.presentation.editor.CommitState
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.CrashBreadcrumbs
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import com.cooper.homelab.core.telemetry.NoOpCrashBreadcrumbs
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

/** What a picker over the rule page shows: the draft being edited and the extras beside it; null until the rule is read. */
data class RuleView(
    val draft: OverrideRuleForm,
    val extras: OverrideRuleExtras,
)

/** What both rule view models give the pickers that open over the page: the page's own editing, and what it holds. */
interface RuleHost {
    val editing: OverrideRuleEditing
    val view: StateFlow<RuleView?>
}

/**
 * A new override rule: an instance, the conditions a request must meet, and what to override on it. The overrides are picked
 * from what the chosen instance offers. It keeps its explicit Create.
 */
@HiltViewModel
class NewOverrideRuleViewModel
    @Inject
    constructor(
        connection: SeerrConnection,
        listCatalog: ServerListCatalog,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        savedState: SavedStateHandle,
        analytics: Analytics,
        crashBreadcrumbs: CrashBreadcrumbs,
    ) : CommitFormViewModel<OverrideRuleForm, OverrideRuleExtras>(
            OverrideRuleExtras(),
            dispatcher,
            WriteReporting(analytics, connection, "override_rule_save"),
            // A new rule's form, kept across the process being killed (#1246). It holds no credential.
            SavedDraft(savedState, serializer<OverrideRuleForm>()),
        ),
        RuleHost {
        private val keeper = SavedDraft(savedState, serializer<OverrideRuleForm>())

        override val editing =
            OverrideRuleEditing(
                scope = viewModelScope,
                dispatcher = dispatcher,
                connection = connection,
                listCatalog = listCatalog,
                analytics = analytics,
                crashBreadcrumbs = crashBreadcrumbs,
                access = EditAccess(draft = { ready()?.draft }, edit = ::edit, extras = ::currentExtras, editExtras = ::editExtras),
            )

        override val view: StateFlow<RuleView?> =
            state
                .map { (it as? CommitState.Ready)?.let { ready -> RuleView(ready.draft, ready.extras) } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            reload()
        }

        override suspend fun load(): OverrideRuleForm = editing.load(id = null, shown = { keeper.restoreOver(it) ?: it })

        override suspend fun write(draft: OverrideRuleForm): OverrideRuleForm = editing.write(draft)

        override fun canSave(draft: OverrideRuleForm): Boolean = draft.valid
    }

/**
 * An existing override rule, which saves as it changes (#930), each write the saved rule with the change in it, and a change
 * that leaves it short of an instance, a condition or an override is held until it is whole again.
 */
@HiltViewModel(assistedFactory = EditOverrideRuleViewModel.Factory::class)
class EditOverrideRuleViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        listCatalog: ServerListCatalog,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        @Assisted private val id: Int,
        @ApplicationScope appScope: CoroutineScope,
        private val analytics: Analytics = NoOpAnalytics,
        private val crashBreadcrumbs: CrashBreadcrumbs = NoOpCrashBreadcrumbs,
    ) : SettingsEditorViewModel<OverrideRuleForm, OverrideRuleExtras>(
            OverrideRuleExtras(),
            dispatcher,
            appScope,
            WriteReporting(analytics, connection, "override_rule_save"),
        ),
        RuleHost {
        override val editing =
            OverrideRuleEditing(
                scope = viewModelScope,
                dispatcher = dispatcher,
                connection = connection,
                listCatalog = listCatalog,
                analytics = analytics,
                crashBreadcrumbs = crashBreadcrumbs,
                access = EditAccess(draft = { ready()?.draft }, edit = ::edit, extras = ::currentExtras, editExtras = ::editExtras),
            )

        override val view: StateFlow<RuleView?> =
            state
                .map { (it as? EditorState.Ready)?.let { ready -> RuleView(ready.draft, ready.extras) } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            reload()
        }

        override suspend fun load(): OverrideRuleForm = editing.load(id)

        override suspend fun write(draft: OverrideRuleForm): OverrideRuleForm = editing.write(draft)

        override fun canSave(draft: OverrideRuleForm): Boolean = draft.valid

        fun delete() {
            // A change still waiting would otherwise be written to the rule as it goes.
            discardUnsent()
            crashBreadcrumbs.key("override_rule_id", id.toString())
            crashBreadcrumbs.log("deleting override rule")
            // Only the request runs on the IO dispatcher: reload() settles save-as-made, which is main-thread state.
            viewModelScope.launch {
                attempt { withContext(dispatcher) { connection.api().deleteOverrideRule(id) } }
                    .onSuccess {
                        analytics.event(AnalyticsEvents.OVERRIDE_RULE_CHANGED, mapOf(AnalyticsEvents.PARAM_ACTION to "deleted"))
                        notify(PageEvent.Deleted)
                    }.onFailure { failure ->
                        // The change discarded above is gone: read the rule again rather than show a draft that looks unsent.
                        reload()
                        notify(PageEvent.Failed.from(failure))
                    }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(id: Int): EditOverrideRuleViewModel
        }
    }
