package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.DetailInfoEntry
import com.binge.designsystem.component.InfoValue
import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.template.TvKeyword
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleGenre
import com.cooper.binge.companion.seerr.discover.title.TitleKeyword
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute

/**
 * Where a chip or a tile on the title page leads, as the page's entry wires it: a genre, a keyword, a studio or a network opens the grid of what
 * else carries it. A null
 * callback leaves that kind of chip as plain text. The facts below the chips lead nowhere: people are reached through Cast, studios and
 * networks and where to watch through their own tabs.
 */
internal class TvDetailLinks(
    val onOpenCompany: ((TitleCompany) -> Unit)? = null,
    val onOpenKeyword: ((TitleKeyword) -> Unit)? = null,
    val onOpenGenre: ((TitleGenre) -> Unit)? = null,
)

/** The links of a [kind]'s page: its genres and keywords open [onOpenGrid], each with its name, so the grid's chip is there at once. */
internal fun tvDetailLinks(
    kind: TitleKind,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
) = TvDetailLinks(
    onOpenCompany = { company -> onOpenGrid(DiscoverGridRoute(kind, GridPreset.Company(company.id), company.name)) },
    onOpenKeyword = { keyword -> onOpenGrid(DiscoverGridRoute(kind, GridPreset.Keyword(keyword.id), keyword.name)) },
    onOpenGenre = { genre -> onOpenGrid(DiscoverGridRoute(kind, GridPreset.Genre(genre.id), genre.name)) },
)

/**
 * The server's facts as the Details tab draws them: plain text, one group for each fact, a fact of several values joined by commas. A
 * fact with nothing to say is left out.
 */
internal fun List<DetailInfoEntry>.toInfoGroups(): List<TvInfoGroup> =
    map { entry -> TvInfoGroup(entry.label, entry.value.plainText()) }.filter { it.value.isNotBlank() }

private fun InfoValue.plainText(): String =
    when (this) {
        is InfoValue.Plain -> text
        is InfoValue.Link -> text
        is InfoValue.Links -> links.joinToString(", ") { it.text }
    }

/** A title's keywords as chips: each opens its grid where the server lets keywords be browsed and [onOpen] is given, else it is plain text. */
internal fun keywordChips(
    keywords: List<TitleKeyword>,
    open: Boolean,
    onOpen: ((TitleKeyword) -> Unit)?,
): List<TvKeyword> =
    keywords.map { keyword -> TvKeyword(keyword.name, onClick = if (open && onOpen != null) ({ onOpen(keyword) }) else null) }

/** A title's genres as chips, each opening the grid of that genre where [onOpen] is given, else plain text. */
internal fun genreChips(
    genres: List<TitleGenre>,
    onOpen: ((TitleGenre) -> Unit)?,
): List<TvKeyword> = genres.map { genre -> TvKeyword(genre.name, onClick = onOpen?.let { open -> { open(genre) } }) }
