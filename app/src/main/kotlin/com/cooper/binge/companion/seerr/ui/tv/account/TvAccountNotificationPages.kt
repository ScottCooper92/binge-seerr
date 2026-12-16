package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetNav
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.tv.tvSaveStatus
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationExtras
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.icon
import com.cooper.binge.companion.seerr.ui.users.settings.labelRes
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val AGENT_PAGE_PREFIX = "agent:"
private const val EVENT_ROW_PREFIX = "event-"
private const val AGENT_ROW = "agent"

internal fun NotificationAgent.page(): String = AGENT_PAGE_PREFIX + name

internal fun String.agentPageOrNull(): NotificationAgent? =
    takeIf { startsWith(AGENT_PAGE_PREFIX) }
        ?.removePrefix(AGENT_PAGE_PREFIX)
        ?.let { name -> NotificationAgent.entries.firstOrNull { it.name == name && it.onPage } }

@Composable
private fun AgentStanding.text(): String =
    when (this) {
        AgentStanding.SetUpOnPhone -> stringResource(R.string.tv_account_agent_set_up_on_phone)
        AgentStanding.OffOnServer -> stringResource(R.string.tv_account_agent_off_on_server)
        is AgentStanding.Events ->
            if (on == 0) stringResource(R.string.tv_account_agent_none) else stringResource(R.string.tv_account_agent_count, on, offered)
    }

/**
 * The agents the account is told through, each a row that opens its own page of events and says where it stands. What a user chooses is
 * the events an agent tells them about, which the server keeps; the agent's own switch is the server's and is not offered here (#410).
 */
@Composable
internal fun ColumnScope.TvAccountNotificationsPage(
    nav: TvSideSheetNav,
    state: EditorState<NotificationSettings, NotificationExtras>,
    onReload: () -> Unit,
) {
    TvSideSheetTitle(stringResource(R.string.tv_account_notifications))
    when (state) {
        EditorState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is EditorState.Failed -> ReloadRows(nav, onReload)
        is EditorState.Ready ->
            TvSideSheetRows {
                accountAgentRows(state.draft).forEach { row ->
                    TvSideSheetRow(
                        label = stringResource(row.agent.labelRes()),
                        icon = row.agent.icon(),
                        supportingText = row.standing.text(),
                        onClick = { nav.push(row.agent.page(), row.agent.name) },
                        opensPage = true,
                        modifier = nav.row(row.agent.name),
                    )
                }
            }
    }
}

/**
 * One agent's page: the events it is told about as switches, the request ones and then the issue ones, each saved as it is pressed. An
 * agent that still needs a value typed says so and offers nothing to press, and one the server has off says that, with the choices kept
 * for when it turns it on, as the phone's page does.
 */
@Composable
internal fun ColumnScope.TvAccountAgentPage(
    nav: TvSideSheetNav,
    agent: NotificationAgent,
    state: EditorState<NotificationSettings, NotificationExtras>,
    onEdit: ((NotificationSettings) -> NotificationSettings) -> Unit,
    onRetry: () -> Unit,
    onReload: () -> Unit,
) {
    TvSideSheetTitle(stringResource(agent.labelRes()))
    when (state) {
        EditorState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is EditorState.Failed -> ReloadRows(nav, onReload)
        is EditorState.Ready -> {
            val settings = state.draft
            when (agentStanding(settings, agent)) {
                AgentStanding.SetUpOnPhone -> {
                    TvSideSheetBody(stringResource(R.string.tv_settings_agent_setup_first))
                    DimmedAgentRow(nav, agent)
                }
                AgentStanding.OffOnServer -> {
                    TvSideSheetBody(stringResource(R.string.tv_account_agent_off_note, stringResource(agent.labelRes())))
                    DimmedAgentRow(nav, agent)
                }
                is AgentStanding.Events -> AgentEvents(nav, agent, settings, onEdit)
            }
            TvSaveStatus(status = tvSaveStatus(state, state.extras.refusal), onRetry = onRetry)
        }
    }
}

/**
 * What an agent with nothing to switch offers: its name as a dimmed, off switch that takes focus, as the server's page for the same agent
 * does, so the page is never text alone with no key doing anything but Back.
 */
@Composable
private fun ColumnScope.DimmedAgentRow(
    nav: TvSideSheetNav,
    agent: NotificationAgent,
) {
    TvSideSheetRows {
        SwitchRow(nav, AGENT_ROW, Icons.Filled.Notifications, agent.labelRes(), on = false, enabled = false) {}
    }
}

@Composable
private fun ColumnScope.AgentEvents(
    nav: TvSideSheetNav,
    agent: NotificationAgent,
    settings: NotificationSettings,
    onEdit: ((NotificationSettings) -> NotificationSettings) -> Unit,
) {
    val offered = offeredEvents(settings)
    val types = settings.agent(agent).types
    TvSideSheetRows {
        listOf(false, true).forEach { issues ->
            TvSideSheetBody(
                stringResource(
                    if (issues) AdminR.string.server_settings_agent_types_issues else AdminR.string.server_settings_agent_types_requests,
                ),
            )
            offered.filter { it.issue == issues }.forEach { type ->
                // An event's name can be long, and it wraps to a second line rather than being cut.
                SwitchRow(nav, EVENT_ROW_PREFIX + type.name, type.icon(), type.labelRes(), types and type.bit != 0, labelMaxLines = 2) {
                    onEdit { it.update(agent) { current -> current.copy(types = current.types xor type.bit) } }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ReloadRows(
    nav: TvSideSheetNav,
    onReload: () -> Unit,
) {
    TvSideSheetBody(stringResource(R.string.tv_account_settings_unavailable))
    TvSideSheetRows {
        TvSideSheetRow(
            label = stringResource(UiR.string.action_try_again),
            icon = Icons.Filled.Refresh,
            onClick = onReload,
            modifier = nav.row(ROW_PICK_RELOAD),
        )
    }
}
