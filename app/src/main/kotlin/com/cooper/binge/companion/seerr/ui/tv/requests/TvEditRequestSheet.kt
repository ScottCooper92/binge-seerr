package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvCheckboxRow
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.ui.DestinationChoices
import com.cooper.binge.companion.seerr.ui.DestinationIcons
import com.cooper.binge.companion.seerr.ui.requests.EditState
import com.cooper.binge.companion.seerr.ui.requests.RequestEditorControls
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.SeasonChoice
import com.cooper.binge.companion.seerr.ui.state.stateLabel
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** What the sheet shows: the form, or one destination field's choices in its place. */
internal enum class EditStep { Form, Server, Profile, RootFolder }

/** The keys of the rows focus can land on: a season, a destination field, Save, and a picker's Done or choices. */
private const val SEASON_ROW_PREFIX = "season-"
private const val SERVER_ROW = "server"
private const val PROFILE_ROW = "profile"
private const val ROOT_FOLDER_ROW = "root-folder"
private const val SAVE_ROW = "save"
private const val DONE_ROW = "done"
private const val CHOICE_ROW_PREFIX = "choice-"

/**
 * The request's editor as a side sheet, the TV form of the phone's `EditRequestSheet`: a show's seasons as a checklist,
 * those the server holds locked, and the destination within the request's own version, each field a row that swaps its
 * choices in. The version is not offered, because Seerr's edit keeps a request's version whatever the body says. One
 * Save sends it all, and [TvSaveStatus] says how it went, with Retry when the server refused it. Tags stay on the phone.
 */
@Composable
internal fun ColumnScope.TvEditRequestSheet(
    item: RequestItem,
    edit: EditState?,
    controls: RequestEditorControls,
    onClosed: () -> Unit,
    rows: TvSheetRows,
    initialStep: EditStep = EditStep.Form,
) {
    // A null edit on the first frame is the editor still opening; only one that has been open and is gone is a landed save.
    var opened by remember { mutableStateOf(false) }
    val isOpen = edit != null
    LaunchedEffect(isOpen) {
        if (isOpen) {
            opened = true
        } else if (opened) {
            onClosed()
        }
    }
    if (edit == null) return
    var step by rememberSaveable { mutableStateOf(initialStep) }
    var openedFrom by rememberSaveable { mutableStateOf<EditStep?>(null) }
    val destination = edit.destination
    if (step != EditStep.Form && destination != null) {
        BackHandler { step = EditStep.Form }
        TvDestinationPickerStep(step, destination, controls, rows) { step = EditStep.Form }
        return
    }
    TvSideSheetTitle(stringResource(AdminR.string.request_edit_title))
    item.title?.let { TvSideSheetBody(it) }
    TvEditForm(
        edit,
        controls,
        rows,
        returnedFrom = openedFrom,
        onOpen = { field ->
            if (!edit.saving) {
                openedFrom = field
                step = field
            }
        },
    )
}

/** The form: the seasons, the destination rows, how the last save went, and Save. */
@Composable
private fun ColumnScope.TvEditForm(
    edit: EditState,
    controls: RequestEditorControls,
    rows: TvSheetRows,
    returnedFrom: EditStep?,
    onOpen: (EditStep) -> Unit,
) {
    val entry = edit.entryTarget()
    val firstOpenSeason = edit.seasons.firstOrNull { !it.locked }?.number
    TvSideSheetRows {
        edit.seasons.forEach { season ->
            TvSeasonCheckbox(
                season = season,
                onToggle = { if (!edit.saving) controls.toggleSeason(season.number) },
                modifier = rows.modifier(SEASON_ROW_PREFIX + season.number),
            )
        }
        edit.destination?.let { TvDestinationRows(it, rows, onOpen) }
        TvSaveStatus(status = edit.saveStatus(), onRetry = controls::save)
        // Kept focusable while it saves, so focus is not dropped from under the press; the editor ignores a second save.
        TvSideSheetRow(
            label = stringResource(AdminR.string.request_edit_save),
            onClick = { if (edit.canSave) controls.save() },
            enabled = edit.canSave || edit.saving,
            modifier = rows.modifier(SAVE_ROW),
        )
    }
    ArriveOnRows(
        rows,
        when {
            // Back from a picker lands on the row that opened it.
            returnedFrom == EditStep.Server -> SERVER_ROW
            returnedFrom == EditStep.Profile -> PROFILE_ROW
            returnedFrom == EditStep.RootFolder -> ROOT_FOLDER_ROW
            else -> entryRow(entry, firstOpenSeason)
        },
    )
}

private fun entryRow(
    entry: EditEntry,
    firstOpenSeason: Int?,
) = when (entry) {
    EditEntry.Season -> SEASON_ROW_PREFIX + firstOpenSeason
    EditEntry.Destination -> SERVER_ROW
    EditEntry.Save -> SAVE_ROW
}

/** Which of the form's controls the sheet lands on: the first the user can change. */
private enum class EditEntry { Season, Destination, Save }

private fun EditState.entryTarget(): EditEntry =
    when {
        seasons.any { !it.locked } -> EditEntry.Season
        destination != null -> EditEntry.Destination
        else -> EditEntry.Save
    }

private fun EditState.saveStatus(): SaveStatus =
    when {
        saving -> SaveStatus.Saving
        failed -> SaveStatus.Failed
        else -> SaveStatus.Idle
    }

/** One season: ticked when the request covers it, and locked with the server's state where the server holds it. */
@Composable
private fun TvSeasonCheckbox(
    season: SeasonChoice,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val held = season.heldStatus
    TvCheckboxRow(
        label = season.name ?: stringResource(UiR.string.request_season_number, season.number),
        checked = season.selected || season.locked,
        onCheckedChange = { onToggle() },
        enabled = !season.locked,
        icon = Icons.Filled.Tv,
        supportingText =
            if (held != null) {
                stringResource(held.stateLabel(season.heldDownload).labelRes)
            } else {
                pluralStringResource(AdminR.plurals.request_episodes, season.episodeCount, season.episodeCount)
            },
        modifier = modifier,
    )
}

/** The destination's three fields, each a row naming its current choice that opens the choices in its place. */
@Composable
private fun TvDestinationRows(
    destination: DestinationChoices,
    rows: TvSheetRows,
    onOpen: (EditStep) -> Unit,
) {
    val loading = stringResource(AdminR.string.tv_loading).takeIf { destination.loadingChoices }
    TvSideSheetRow(
        label = stringResource(UiR.string.advanced_server),
        supportingText = destination.servers.firstOrNull { it.id == destination.serverId }?.label ?: loading,
        icon = DestinationIcons.server,
        onClick = { onOpen(EditStep.Server) },
        opensPage = true,
        modifier = rows.modifier(SERVER_ROW),
    )
    TvSideSheetRow(
        label = stringResource(UiR.string.advanced_profile),
        supportingText = destination.profiles.firstOrNull { it.id == destination.profileId }?.label ?: loading,
        icon = DestinationIcons.profile,
        onClick = { onOpen(EditStep.Profile) },
        opensPage = true,
        modifier = rows.modifier(PROFILE_ROW),
    )
    TvSideSheetRow(
        label = stringResource(UiR.string.advanced_root_folder),
        supportingText = destination.rootFolder ?: loading,
        icon = DestinationIcons.rootFolder,
        onClick = { onOpen(EditStep.RootFolder) },
        opensPage = true,
        modifier = rows.modifier(ROOT_FOLDER_ROW),
    )
}

/** One destination field's choices, in the form's place; a pick applies and goes back to the form. */
@Composable
private fun ColumnScope.TvDestinationPickerStep(
    step: EditStep,
    destination: DestinationChoices,
    controls: RequestEditorControls,
    rows: TvSheetRows,
    onBack: () -> Unit,
) {
    when (step) {
        EditStep.Server ->
            TvPickerStep(
                title = stringResource(UiR.string.advanced_server),
                choices = destination.servers.map { it.id to it.label },
                selected = destination.serverId,
                icon = DestinationIcons.server,
                onSelect = controls::selectServer,
                rows = rows,
                onBack = onBack,
            )
        EditStep.Profile ->
            TvPickerStep(
                title = stringResource(UiR.string.advanced_profile),
                choices = destination.profiles.map { it.id to it.label },
                selected = destination.profileId,
                icon = DestinationIcons.profile,
                onSelect = controls::selectProfile,
                rows = rows,
                onBack = onBack,
            )
        EditStep.RootFolder ->
            TvPickerStep(
                title = stringResource(UiR.string.advanced_root_folder),
                choices = destination.rootFolders.map { it to it },
                selected = destination.rootFolder,
                icon = DestinationIcons.rootFolder,
                onSelect = controls::selectRootFolder,
                rows = rows,
                onBack = onBack,
            )
        EditStep.Form -> Unit
    }
}

/** A field's choices, the current one ticked and focused on arrival. With none loaded yet it says so, and Done goes back to the form. */
@Composable
private fun <T> ColumnScope.TvPickerStep(
    title: String,
    choices: List<Pair<T, String>>,
    selected: T?,
    icon: ImageVector,
    onSelect: (T) -> Unit,
    rows: TvSheetRows,
    onBack: () -> Unit,
) {
    TvSideSheetTitle(title)
    if (choices.isEmpty()) {
        TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        TvSideSheetRows {
            TvSideSheetRow(
                label = stringResource(AdminR.string.editor_done),
                onClick = onBack,
                modifier = rows.modifier(DONE_ROW),
            )
        }
        ArriveOnRows(rows, DONE_ROW)
    } else {
        TvSideSheetRows {
            choices.forEachIndexed { index, (key, label) ->
                TvOptionRow(
                    label = label,
                    selected = key == selected,
                    icon = icon,
                    onClick = {
                        if (key != selected) onSelect(key)
                        onBack()
                    },
                    modifier = rows.modifier(CHOICE_ROW_PREFIX + index),
                )
            }
        }
        // Focus opens on the ticked row, the first only where the current value is not among the choices.
        ArriveOnRows(rows, CHOICE_ROW_PREFIX + choices.indexOfFirst { it.first == selected }.coerceAtLeast(0))
    }
}
