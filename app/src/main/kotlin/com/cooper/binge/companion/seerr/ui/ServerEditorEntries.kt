package com.cooper.binge.companion.seerr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.ui.settings.ServiceType
import com.cooper.binge.companion.seerr.ui.settings.server.AgentActions
import com.cooper.binge.companion.seerr.ui.settings.server.CompanyPickerPage
import com.cooper.binge.companion.seerr.ui.settings.server.CompanySearch
import com.cooper.binge.companion.seerr.ui.settings.server.DvrInstanceScreen
import com.cooper.binge.companion.seerr.ui.settings.server.DvrInstanceViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.EditOverrideRuleScreen
import com.cooper.binge.companion.seerr.ui.settings.server.EditOverrideRuleViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.EditSliderScreen
import com.cooper.binge.companion.seerr.ui.settings.server.EditSliderViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.KeywordPickerPage
import com.cooper.binge.companion.seerr.ui.settings.server.KeywordSearch
import com.cooper.binge.companion.seerr.ui.settings.server.NewOverrideRuleScreen
import com.cooper.binge.companion.seerr.ui.settings.server.NewOverrideRuleViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.NewSliderScreen
import com.cooper.binge.companion.seerr.ui.settings.server.NewSliderViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.NotificationAgentScreen
import com.cooper.binge.companion.seerr.ui.settings.server.NotificationAgentViewModel
import com.cooper.binge.companion.seerr.ui.settings.server.OverrideRuleActions
import com.cooper.binge.companion.seerr.ui.settings.server.OverrideRuleEditing
import com.cooper.binge.companion.seerr.ui.settings.server.RuleHost
import com.cooper.binge.companion.seerr.ui.settings.server.ServerAgent
import com.cooper.binge.companion.seerr.ui.settings.server.SliderEditing
import com.cooper.binge.companion.seerr.ui.settings.server.SliderEditorActions
import com.cooper.binge.companion.seerr.ui.settings.server.SliderHost
import com.cooper.binge.companion.seerr.ui.settings.server.tagIds
import com.cooper.binge.companion.seerr.ui.users.settings.editorActions
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** The instance editor; leaves on its own once the instance is deleted. */
@Composable
internal fun DvrInstanceEntry(
    type: ServiceType,
    id: Int?,
    onBack: () -> Unit,
) {
    val viewModel =
        hiltViewModel<DvrInstanceViewModel, DvrInstanceViewModel.Factory>(creationCallback = { factory -> factory.create(type, id) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    DvrInstanceScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack, leaveOnDeleted = true),
        onTest = viewModel::test,
        onDelete = viewModel::delete,
    )
}

/** The custom slider editor for a new slider: it leaves on its own once the slider is created, and the list opens the created one. */
@Composable
internal fun NewSliderEntry(
    onBack: () -> Unit,
    onOpenKeywordPicker: () -> Unit,
    onOpenStudioPicker: () -> Unit,
) {
    RegisterEditorOwner(sliderOwnerKey(null))
    val viewModel = hiltViewModel<NewSliderViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    NewSliderScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack, leaveOnCommit = true),
        sliderActions = sliderActions(viewModel.editing, onOpenKeywordPicker, onOpenStudioPicker, onDelete = {}),
    )
}

/** The custom slider editor for an existing slider, which saves as it changes; it leaves on its own once the slider is deleted. */
@Composable
internal fun EditSliderEntry(
    id: Int,
    onBack: () -> Unit,
    onOpenKeywordPicker: () -> Unit,
    onOpenStudioPicker: () -> Unit,
) {
    RegisterEditorOwner(sliderOwnerKey(id))
    val viewModel =
        hiltViewModel<EditSliderViewModel, EditSliderViewModel.Factory>(creationCallback = { factory -> factory.create(id) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    EditSliderScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack, leaveOnDeleted = true),
        sliderActions = sliderActions(viewModel.editing, onOpenKeywordPicker, onOpenStudioPicker, onDelete = viewModel::delete),
    )
}

private fun sliderActions(
    editing: SliderEditing,
    onOpenKeywordPicker: () -> Unit,
    onOpenStudioPicker: () -> Unit,
    onDelete: () -> Unit,
) = SliderEditorActions(
    onSelectType = editing::selectType,
    onSelectGenre = editing::selectGenre,
    onLoadKeywordNames = editing::loadKeywordNames,
    onOpenKeywordPicker = onOpenKeywordPicker,
    onOpenStudioPicker = onOpenStudioPicker,
    onNameNetwork = editing::nameNetwork,
    onLoadRegions = editing::loadRegions,
    onSelectRegion = editing::selectRegion,
    onToggleProvider = editing::toggleProvider,
    onDelete = onDelete,
)

/** One agent's editor, with the test beside it. */
@Composable
internal fun NotificationAgentEntry(
    agent: ServerAgent,
    onBack: () -> Unit,
) {
    val viewModel =
        hiltViewModel<NotificationAgentViewModel, NotificationAgentViewModel.Factory>(creationCallback = { factory ->
            factory.create(agent)
        })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NotificationAgentScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack),
        agentActions =
            AgentActions(
                onSetEnabled = viewModel::setEnabled,
                onSetOption = viewModel::setOption,
                onSetEncryption = viewModel::setEncryption,
                onToggleType = viewModel::toggleType,
                onTest = viewModel::test,
            ),
        agent = agent,
    )
}

/** The rule editor for a new rule; a rule created here stays on the page, which then offers to delete it, and leaves once it is deleted. */
@Composable
internal fun NewOverrideRuleEntry(
    onBack: () -> Unit,
    onOpenKeywordPicker: () -> Unit,
) {
    RegisterEditorOwner(ruleOwnerKey(null))
    val viewModel = hiltViewModel<NewOverrideRuleViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    NewOverrideRuleScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack, leaveOnDeleted = true),
        ruleActions = ruleActions(viewModel.editing, onOpenKeywordPicker, onDelete = viewModel::delete),
    )
}

/** The rule editor for an existing rule, which saves as it changes; it leaves on its own once the rule is deleted. */
@Composable
internal fun EditOverrideRuleEntry(
    id: Int,
    onBack: () -> Unit,
    onOpenKeywordPicker: () -> Unit,
) {
    RegisterEditorOwner(ruleOwnerKey(id))
    val viewModel =
        hiltViewModel<EditOverrideRuleViewModel, EditOverrideRuleViewModel.Factory>(creationCallback = { factory ->
            factory.create(id)
        })
    val state by viewModel.state.collectAsStateWithLifecycle()
    EditOverrideRuleScreen(
        state = state,
        events = viewModel.events,
        actions = viewModel.editorActions(onBack, leaveOnDeleted = true),
        ruleActions = ruleActions(viewModel.editing, onOpenKeywordPicker, onDelete = viewModel::delete),
    )
}

private fun ruleActions(
    editing: OverrideRuleEditing,
    onOpenKeywordPicker: () -> Unit,
    onDelete: () -> Unit,
) = OverrideRuleActions(
    onSelectInstance = editing::selectInstance,
    onToggleUser = editing::toggleUser,
    onToggleTag = editing::toggleTag,
    onToggleGenre = editing::toggleGenre,
    onLoadLanguages = editing::loadLanguages,
    onSelectLanguages = editing::selectLanguages,
    onLoadKeywordNames = editing::loadKeywordNames,
    onOpenKeywordPicker = onOpenKeywordPicker,
    onDelete = onDelete,
)

/** The studio picker over the slider editor: the editor's own view model takes the pick, and the page leaves. */
@Composable
internal fun SliderStudioPickerEntry(
    id: Int?,
    onBack: () -> Unit,
) {
    val host = sliderHost(id, onBack) ?: return
    val ready by host.view.collectAsStateWithLifecycle()
    val data = ready?.draft?.data.orEmpty()
    CompanyPickerPage(
        title = stringResource(AdminR.string.server_settings_slider_studio_row),
        chosen = data.trim().toIntOrNull(),
        search = ready?.extras?.studios ?: CompanySearch(),
        onSearch = host.editing::searchStudios,
        onPick = { company ->
            host.editing.selectStudio(company)
            onBack()
        },
        onBack = onBack,
    )
}

/** The keyword picker over the slider editor: each tap is the editor's own toggle. */
@Composable
internal fun SliderKeywordPickerEntry(
    id: Int?,
    onBack: () -> Unit,
) {
    val host = sliderHost(id, onBack) ?: return
    val ready by host.view.collectAsStateWithLifecycle()
    val data = ready?.draft?.data.orEmpty()
    KeywordPickerPage(
        title = stringResource(AdminR.string.server_settings_rule_keywords),
        chosen = data.tagIds(),
        search = ready?.extras?.keywords ?: KeywordSearch(),
        onSearch = host.editing::searchKeywords,
        onToggle = host.editing::toggleKeyword,
        onBack = onBack,
    )
}

/** The keyword picker over the override rule editor. */
@Composable
internal fun RuleKeywordPickerEntry(
    id: Int?,
    onBack: () -> Unit,
) {
    val owner = editorOwner(ruleOwnerKey(id), onBack) ?: return
    val host: RuleHost =
        if (id == null) {
            hiltViewModel<NewOverrideRuleViewModel>(viewModelStoreOwner = owner)
        } else {
            hiltViewModel<EditOverrideRuleViewModel, EditOverrideRuleViewModel.Factory>(
                viewModelStoreOwner = owner,
                creationCallback = { factory -> factory.create(id) },
            )
        }
    val ready by host.view.collectAsStateWithLifecycle()
    val keywords = ready?.draft?.keywords.orEmpty()
    KeywordPickerPage(
        title = stringResource(AdminR.string.server_settings_rule_keywords),
        chosen = keywords.tagIds(),
        search = ready?.extras?.keywords ?: KeywordSearch(),
        onSearch = host.editing::searchKeywords,
        onToggle = host.editing::toggleKeyword,
        onBack = onBack,
    )
}

/** The slider editor's own view model, found through the owner it registered; null, and leaving, if it is not on the stack. */
@Composable
private fun sliderHost(
    id: Int?,
    onBack: () -> Unit,
): SliderHost? {
    val owner = editorOwner(sliderOwnerKey(id), onBack) ?: return null
    return if (id == null) {
        hiltViewModel<NewSliderViewModel>(viewModelStoreOwner = owner)
    } else {
        hiltViewModel<EditSliderViewModel, EditSliderViewModel.Factory>(
            viewModelStoreOwner = owner,
            creationCallback = { factory -> factory.create(id) },
        )
    }
}

@Composable
private fun editorOwner(
    key: String,
    onBack: () -> Unit,
): ViewModelStoreOwner? {
    val owner = LocalEditorOwners.current[key]
    val currentOnBack by rememberUpdatedState(onBack)
    if (owner == null) LaunchedEffect(key) { currentOnBack() }
    return owner
}
