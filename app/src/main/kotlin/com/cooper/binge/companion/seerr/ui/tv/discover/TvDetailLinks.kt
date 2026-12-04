package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.DetailInfoEntry
import com.binge.designsystem.component.InfoValue
import com.binge.designsystem.tv.component.TvInfoGroup
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleKeyword
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute

/**
 * Where a fact on the Details tab leads, as the page's entry wires it: a studio or network and a keyword open the grid of what else carries
 * them, a director or creator opens the person's page. A null callback leaves that kind of fact as text.
 */
internal class TvDetailLinks(
    val onOpenCompany: ((TitleCompany) -> Unit)? = null,
    val onOpenPerson: ((Int) -> Unit)? = null,
    val onOpenKeyword: ((TitleKeyword) -> Unit)? = null,
)

/** The links of a [kind]'s page: its studios (or networks) and keywords open [onOpenGrid], its people [onOpenPerson]. */
internal fun tvDetailLinks(
    kind: TitleKind,
    onOpenPerson: (TvPersonRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
) = TvDetailLinks(
    onOpenCompany = { company -> onOpenGrid(DiscoverGridRoute(kind, GridPreset.Company(company.id), company.name)) },
    onOpenPerson = { personId -> onOpenPerson(TvPersonRef(personId)) },
    onOpenKeyword = { keyword -> onOpenGrid(DiscoverGridRoute(kind, GridPreset.Keyword(keyword.id), keyword.name)) },
)

/**
 * The server's facts as the Details tab draws them: one group for each fact, and one for each value of a fact whose values each open
 * something, since a group takes one click. A fact with nothing to say is left out.
 */
internal fun List<DetailInfoEntry>.toInfoGroups(): List<TvInfoGroup> =
    flatMap { entry -> entry.value.toGroups(entry.label) }.filter { it.value.isNotBlank() }

private fun InfoValue.toGroups(label: String): List<TvInfoGroup> =
    when (this) {
        is InfoValue.Plain -> listOf(TvInfoGroup(label, text))
        is InfoValue.Link -> listOf(TvInfoGroup(label, text, onClick = onClick))
        is InfoValue.Links -> links.map { link -> TvInfoGroup(label, link.text, onClick = link.onClick) }
    }

/** A title's keywords: each opens its grid where the server lets keywords be browsed and [onOpen] is given, else one line of text. */
internal fun keywordGroups(
    label: String,
    keywords: List<TitleKeyword>,
    open: Boolean,
    onOpen: ((TitleKeyword) -> Unit)?,
): List<TvInfoGroup> =
    when {
        keywords.isEmpty() -> emptyList()
        open && onOpen != null -> keywords.map { keyword -> TvInfoGroup(label, keyword.name, onClick = { onOpen(keyword) }) }
        else -> listOf(TvInfoGroup(label, keywords.joinToString(", ") { it.name }))
    }
