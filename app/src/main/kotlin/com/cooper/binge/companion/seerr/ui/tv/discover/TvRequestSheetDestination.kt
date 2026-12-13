package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hd
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.DestinationIcons
import com.cooper.binge.companion.seerr.ui.discover.request.ChoicesState
import com.cooper.binge.companion.seerr.ui.discover.request.RequestRead
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.discover.request.ServersState
import com.cooper.binge.companion.seerr.ui.discover.request.folderLabel
import com.cooper.binge.companion.seerr.ui.discover.request.profileLabel
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What the request sheet's rows ask of its view model: the sheet draws the state and calls these, so a frame or a test can stand in. */
internal class TvRequestSheetActions(
    val onUse4k: (Boolean) -> Unit,
    val onToggleSeason: (Int) -> Unit,
    val onSelectServer: (Int) -> Unit,
    val onSelectProfile: (Int) -> Unit,
    val onSelectFolder: (String) -> Unit,
    val onRetryRead: (RequestRead) -> Unit,
    val onSubmit: () -> Unit,
    val onReload: () -> Unit,
) {
    companion object {
        val None = TvRequestSheetActions({}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** The pages the sheet opens over its form, named by the row that opens each. */
internal const val VERSION_ROW = "version"
internal const val SERVER_ROW = "server"
internal const val PROFILE_ROW = "profile"
internal const val FOLDER_ROW = "folder"

/** The version row: where both versions are open, the choice made and a chevron to the page of the two. */
@Composable
internal fun TvVersionRow(
    use4k: Boolean,
    onOpen: () -> Unit,
    rows: TvSheetRows,
) {
    TvSideSheetRow(
        label = stringResource(R.string.tv_request_version),
        icon = Icons.Filled.Hd,
        supportingText = versionName(use4k),
        onClick = onOpen,
        opensPage = true,
        modifier = rows.modifier(VERSION_ROW),
    )
}

@Composable
private fun versionName(use4k: Boolean) = stringResource(if (use4k) DiscoverR.string.request_sheet_4k else R.string.version_standard)

/**
 * Server, quality profile and root folder, for an account that may choose. A read still going holds its rows' places, spinning and not
 * pressable, so what lands changes the rows and moves nothing; one that failed is one line with Try again in their place.
 */
@Composable
internal fun TvDestinationRows(
    state: RequestSheetUiState.Ready,
    actions: TvRequestSheetActions,
    rows: TvSheetRows,
    onOpen: (page: String) -> Unit,
) {
    if (!state.choosesDestination) return
    val servers = state.servers
    val pick = state.pick
    val choices = (pick?.choices as? ChoicesState.Ready)?.choices
    val open = !state.submitting
    when {
        servers is ServersState.Failed ->
            FailedRow(DestinationIcons.server, DiscoverR.string.request_sheet_servers_failed, rows.modifier(SERVER_ROW)) {
                actions.onRetryRead(RequestRead.Servers)
            }
        servers !is ServersState.Ready || pick == null -> {
            LoadingRow(UiR.string.advanced_server, DestinationIcons.server, rows.modifier(SERVER_ROW))
            LoadingRow(UiR.string.advanced_profile, DestinationIcons.profile, rows.modifier(PROFILE_ROW))
            LoadingRow(UiR.string.advanced_root_folder, DestinationIcons.rootFolder, rows.modifier(FOLDER_ROW))
        }
        else -> {
            TvSideSheetRow(
                label = stringResource(UiR.string.advanced_server),
                icon = DestinationIcons.server,
                supportingText = state.servers4k.firstOrNull { it.id == pick.serverId }?.name,
                reserveSupportingLine = true,
                onClick = { onOpen(SERVER_ROW) },
                opensPage = true,
                enabled = open,
                modifier = rows.modifier(SERVER_ROW),
            )
            when {
                pick.choices is ChoicesState.Failed ->
                    FailedRow(DestinationIcons.profile, DiscoverR.string.request_sheet_choices_failed, rows.modifier(PROFILE_ROW)) {
                        actions.onRetryRead(RequestRead.Choices)
                    }
                choices == null -> {
                    LoadingRow(UiR.string.advanced_profile, DestinationIcons.profile, rows.modifier(PROFILE_ROW))
                    LoadingRow(UiR.string.advanced_root_folder, DestinationIcons.rootFolder, rows.modifier(FOLDER_ROW))
                }
                else -> {
                    TvSideSheetRow(
                        label = stringResource(UiR.string.advanced_profile),
                        icon = DestinationIcons.profile,
                        supportingText =
                            choices.profiles.firstOrNull { it.id == pick.profileId }?.let {
                                choices.profileLabel(
                                    it,
                                    pick.anime,
                                )
                            },
                        reserveSupportingLine = true,
                        onClick = { onOpen(PROFILE_ROW) },
                        opensPage = true,
                        enabled = open,
                        modifier = rows.modifier(PROFILE_ROW),
                    )
                    TvSideSheetRow(
                        label = stringResource(UiR.string.advanced_root_folder),
                        icon = DestinationIcons.rootFolder,
                        supportingText = pick.rootFolder?.let { choices.folderLabel(it) },
                        reserveSupportingLine = true,
                        onClick = { onOpen(FOLDER_ROW) },
                        opensPage = true,
                        enabled = open,
                        modifier = rows.modifier(FOLDER_ROW),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingRow(
    label: Int,
    icon: ImageVector,
    modifier: Modifier,
) {
    TvSideSheetRow(
        label = stringResource(label),
        icon = icon,
        reserveSupportingLine = true,
        onClick = {},
        enabled = false,
        saving = true,
        modifier = modifier,
    )
}

@Composable
private fun FailedRow(
    icon: ImageVector,
    message: Int,
    modifier: Modifier,
    onRetry: () -> Unit,
) {
    TvSideSheetRow(
        label = stringResource(message),
        icon = icon,
        supportingText = stringResource(UiR.string.action_try_again),
        onClick = onRetry,
        modifier = modifier,
    )
}

/** The page of one choice the form opened: the options with the current one ticked, applied as it is pressed. */
@Composable
internal fun ColumnScope.TvRequestChoicePage(
    page: String,
    state: RequestSheetUiState.Ready,
    actions: TvRequestSheetActions,
    rows: TvSheetRows,
) {
    val pick = state.pick
    val choices = (pick?.choices as? ChoicesState.Ready)?.choices
    when (page) {
        VERSION_ROW ->
            ChoiceRows(
                listOf(false to versionName(false), true to versionName(true)),
                state.use4k,
                Icons.Filled.Hd,
                actions.onUse4k,
                rows,
            )
        SERVER_ROW ->
            ChoiceRows(state.servers4k.map { it.id to it.name }, pick?.serverId, DestinationIcons.server, actions.onSelectServer, rows)
        PROFILE_ROW ->
            ChoiceRows(
                choices?.let { c -> c.profiles.map { it.id to c.profileLabel(it, pick.anime) } }.orEmpty(),
                pick?.profileId,
                DestinationIcons.profile,
                actions.onSelectProfile,
                rows,
            )
        FOLDER_ROW ->
            ChoiceRows(
                choices?.let { c -> c.rootFolders.map { it to c.folderLabel(it) } }.orEmpty(),
                pick?.rootFolder,
                DestinationIcons.rootFolder,
                actions.onSelectFolder,
                rows,
            )
    }
}

/** One row per choice, each its own key so focus opens on the ticked one; the page's title above them is the heading. */
@Composable
private fun <T> ColumnScope.ChoiceRows(
    choices: List<Pair<T, String>>,
    selected: T?,
    icon: ImageVector,
    onSelect: (T) -> Unit,
    rows: TvSheetRows,
) {
    TvSideSheetRows {
        choices.forEachIndexed { index, (key, label) ->
            TvOptionRow(
                label = label,
                selected = key == selected,
                icon = icon,
                onClick = { if (key != selected) onSelect(key) },
                modifier = rows.modifier(CHOICE_ROW_PREFIX + index),
            )
        }
    }
    rows.arriveAt(CHOICE_ROW_PREFIX + choices.indexOfFirst { it.first == selected }.coerceAtLeast(0))
}

private const val CHOICE_ROW_PREFIX = "choice-"
