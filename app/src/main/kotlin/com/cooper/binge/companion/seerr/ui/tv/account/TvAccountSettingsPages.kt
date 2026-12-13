package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetNav
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.settings.DisplayLanguages
import com.cooper.binge.companion.seerr.ui.settings.Regions
import com.cooper.binge.companion.seerr.ui.settings.onOffRes
import com.cooper.binge.companion.seerr.ui.settings.server.ALL_LANGUAGES
import com.cooper.binge.companion.seerr.ui.settings.server.ListChoices
import com.cooper.binge.companion.seerr.ui.settings.server.ServerList
import com.cooper.binge.companion.seerr.ui.settings.server.languageCodes
import com.cooper.binge.companion.seerr.ui.settings.server.languageName
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettingsViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationsViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.UserGeneralExtras
import com.cooper.binge.companion.seerr.ui.users.settings.labelRes
import com.cooper.binge.companion.seerr.ui.users.settings.toUi
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val PICK_PREFIX = "pick:"
private const val CHOICE_ROW_PREFIX = "choice-"
private const val ROW_PICK_RELOAD = "pick-reload"

/** The settings whose value is chosen from a page of options. */
internal enum class Picker(
    val list: ServerList?,
) {
    DisplayLanguage(null),
    DiscoverRegion(ServerList.DiscoverRegions),
    StreamingRegion(ServerList.StreamingRegions),
    OriginalLanguage(ServerList.Languages),
    ;

    val page: String get() = PICK_PREFIX + name

    /** The page is a set of toggles, each press saving, and not one choice that closes it. */
    val multiple: Boolean get() = this == OriginalLanguage
}

internal fun String.pickerOrNull(): Picker? =
    takeIf { startsWith(PICK_PREFIX) }?.removePrefix(PICK_PREFIX)?.let { name -> Picker.entries.firstOrNull { it.name == name } }

/** What a row says its value is: the choice's name, the server's default where the account follows it, or "all" where it has no filter. */
@Composable
internal fun pickerValueLabel(
    picker: Picker,
    draft: GeneralSettings,
    extras: UserGeneralExtras,
): String =
    pickerChoices(picker, draft, extras, entries = null).let { (choices, selected) ->
        selected.joinToString(", ") { value -> choices.firstOrNull { it.first == value }?.second ?: value }
    }

/**
 * The options of [picker] with their labels, and the one the account has now. The server's list is [entries], or null where it has not
 * been read: the current value is still named, so a row reads right before its page is opened.
 */
@Composable
private fun pickerChoices(
    picker: Picker,
    draft: GeneralSettings,
    extras: UserGeneralExtras,
    entries: List<String>?,
): Pair<List<Pair<String, String>>, Set<String>> {
    val defaults = extras.serverDefaults
    val allRegions = stringResource(AdminR.string.server_settings_all_regions)
    val allLanguages = stringResource(AdminR.string.server_settings_all_languages)
    return when (picker) {
        Picker.DisplayLanguage -> {
            val serverLanguage = DisplayLanguages.nativeName(defaults.locale.ifBlank { "en" })
            val choices =
                listOf("" to stringResource(AdminR.string.settings_value_server_default, serverLanguage)) +
                    DisplayLanguages.choices(extras.variant, draft.locale)
            choices to setOf(draft.locale.trim())
        }
        Picker.DiscoverRegion -> regionChoices(entries, draft.region, defaults.region, allRegions)
        Picker.StreamingRegion -> regionChoices(entries, draft.streamingRegion.orEmpty(), defaults.streamingRegion, allRegions)
        Picker.OriginalLanguage -> {
            val serverNames = defaults.originalLanguage.languageCodes().joinToString(", ") { languageName(it) }
            val lead =
                listOf(
                    "" to stringResource(AdminR.string.settings_value_server_default, serverNames.ifEmpty { allLanguages }),
                    ALL_LANGUAGES to allLanguages,
                )
            val codes = draft.originalLanguage.languageCodes()
            val listed = entries.orEmpty().map { it to languageName(it) }.sortedBy { it.second.lowercase() }
            val kept = codes.filter { code -> listed.none { it.first == code } }.map { it to languageName(it) }
            (lead + kept + listed) to selectedLanguages(draft.originalLanguage)
        }
    }
}

@Composable
private fun regionChoices(
    entries: List<String>?,
    value: String,
    serverDefault: String,
    allRegions: String,
): Pair<List<Pair<String, String>>, Set<String>> {
    val defaultLabel =
        stringResource(
            AdminR.string.settings_value_server_default,
            serverDefault.takeIf { it.isNotBlank() && it != Regions.ALL }?.let(Regions::name) ?: allRegions,
        )
    val choices = Regions.choices(entries.orEmpty(), value, allRegions, defaultLabel)
    return choices to setOf(value.trim())
}

/** One setting's page of options: the server's list read when the page opens, each option saved as it is pressed, and the page then closes onto its row. */
@Composable
internal fun ColumnScope.TvAccountPickerPage(
    nav: TvSideSheetNav,
    picker: Picker,
    state: EditorState<GeneralSettings, UserGeneralExtras>,
    general: GeneralSettingsViewModel,
) {
    val ready = state as? EditorState.Ready
    LaunchedEffect(picker, ready != null) { if (ready != null) picker.list?.let(general::loadList) }
    TvSideSheetTitle(stringResource(picker.titleRes()))
    if (ready == null) {
        TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        return
    }
    val kind = picker.list
    val list = kind?.let { ready.extras.lists[it] }
    when {
        kind != null && list == ListChoices.Failed -> {
            TvSideSheetBody(stringResource(R.string.tv_account_settings_list_unavailable))
            TvSideSheetRows {
                TvSideSheetRow(
                    label = stringResource(UiR.string.action_try_again),
                    icon = Icons.Filled.Refresh,
                    onClick = { general.loadList(kind) },
                    modifier = nav.row(ROW_PICK_RELOAD),
                )
            }
        }
        list == ListChoices.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        else -> {
            val codes = (list as? ListChoices.Ready)?.entries?.map { it.code }
            val (choices, selected) = pickerChoices(picker, ready.draft, ready.extras, codes)
            val rows = nav.toSheetRows()
            TvSideSheetRows {
                choices.forEachIndexed { index, (value, label) ->
                    TvOptionRow(
                        label = label,
                        selected = value in selected,
                        icon = picker.icon(),
                        onClick = {
                            general.edit { picker.apply(it, value, order = codes.orEmpty()) }
                            // A language is one of several, so the page stays for the next press; the others close onto their row.
                            if (!picker.multiple) nav.pop()
                        },
                        modifier = rows.modifier(CHOICE_ROW_PREFIX + index),
                    )
                }
            }
            ArriveOnRows(rows, CHOICE_ROW_PREFIX + choices.indexOfFirst { it.first in selected }.coerceAtLeast(0))
        }
    }
}

internal fun Picker.apply(
    settings: GeneralSettings,
    value: String,
    order: List<String>,
): GeneralSettings =
    when (this) {
        Picker.DisplayLanguage -> settings.copy(locale = value)
        Picker.DiscoverRegion -> settings.copy(region = value)
        Picker.StreamingRegion -> settings.copy(streamingRegion = value)
        // Default and All stand for no choice among the languages, so each clears them; any other value is one language to add or take off.
        Picker.OriginalLanguage ->
            settings.copy(
                originalLanguage =
                    if (value.isEmpty() || value == ALL_LANGUAGES) value else toggledLanguages(settings.originalLanguage, value, order),
            )
    }

private fun Picker.titleRes(): Int =
    when (this) {
        Picker.DisplayLanguage -> R.string.tv_account_display_language
        Picker.DiscoverRegion -> AdminR.string.server_settings_discover_region
        Picker.StreamingRegion -> AdminR.string.server_settings_streaming_region
        Picker.OriginalLanguage -> AdminR.string.server_settings_discover_language
    }

private fun Picker.icon(): ImageVector =
    when (this) {
        Picker.DisplayLanguage -> Icons.Filled.Translate
        Picker.DiscoverRegion, Picker.StreamingRegion -> Icons.Filled.Public
        Picker.OriginalLanguage -> Icons.Filled.Language
    }

/**
 * The agents the account is told through. An agent with a switch is switched here and saved as it is pressed; one that is on is held
 * unsent where a value it needs is still blank, and one that would need a value to be switched on cannot be, since typing is the phone's.
 */
@Composable
internal fun ColumnScope.TvAccountNotificationsPage(
    nav: TvSideSheetNav,
    state: EditorState<NotificationSettings, Unit>,
    notifications: NotificationsViewModel,
) {
    TvSideSheetTitle(stringResource(R.string.tv_account_notifications))
    when (state) {
        EditorState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is EditorState.Failed -> {
            TvSideSheetBody(stringResource(R.string.tv_account_settings_unavailable))
            TvSideSheetRows {
                TvSideSheetRow(
                    label = stringResource(UiR.string.action_try_again),
                    icon = Icons.Filled.Refresh,
                    onClick = notifications::reload,
                    modifier = nav.row(ROW_PICK_RELOAD),
                )
            }
        }
        is EditorState.Ready -> {
            val settings = state.draft
            val agents = accountAgentRows(settings)
            val blocked = agents.filter { it.switchable && !it.on && !settings.update(it.agent) { s -> s.copy(enabled = true) }.valid }
            if (blocked.isNotEmpty()) TvSideSheetBody(stringResource(R.string.tv_settings_agent_setup_first))
            TvSideSheetRows {
                agents.forEach { row ->
                    val key = row.agent.name
                    if (row.switchable) {
                        SwitchRow(nav, key, Icons.Filled.Notifications, row.agent.labelRes(), row.on, enabled = row !in blocked) {
                            notifications.edit { it.update(row.agent) { agent -> agent.copy(enabled = !row.on) } }
                        }
                    } else {
                        TvSideSheetRow(
                            label = stringResource(row.agent.labelRes()),
                            icon = Icons.Filled.Notifications,
                            supportingText = stringResource(onOffRes(row.on)),
                            onClick = {},
                            modifier = nav.row(key),
                        )
                    }
                }
            }
            TvSaveStatus(status = state.saveStatus.toUi(), onRetry = notifications::save)
        }
    }
}
