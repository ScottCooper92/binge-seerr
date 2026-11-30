package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.discover.TitleKind
import kotlinx.serialization.Serializable

/**
 * A title the television opens a page for, and the route of that page on the overlay stack. A movie and a series can share a TMDB id, so
 * the kind is part of what names it.
 */
@Serializable
internal data class TvTitleRef(
    val kind: TitleKind,
    val tmdbId: Int,
) : NavKey {
    /** The scope and saved-state name of the page, one per title. */
    val key: String get() = "${kind.name}:$tmdbId"
}

/** Whether a page exists for [kind]: a person or a collection comes back from search and has none on television yet. */
internal fun TitleKind.hasTvTitlePage(): Boolean = this == TitleKind.Movie || this == TitleKind.Series
