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

/** A person the television opens a page for, and the route of that page on the overlay stack: their portrait, biography and credits. */
@Serializable
internal data class TvPersonRef(
    val personId: Int,
) : NavKey

/**
 * The page a result of this kind opens on the overlay stack: a film's or a show's, or a person's. A collection has none on television
 * yet, so it opens nothing. [id] is the TMDB id, which a person has as well.
 */
internal fun TitleKind.tvPage(id: Int): NavKey? =
    when (this) {
        TitleKind.Movie, TitleKind.Series -> TvTitleRef(this, id)
        TitleKind.Person -> TvPersonRef(id)
        TitleKind.Collection -> null
    }

/** Whether a title page exists for [kind]: a person has a page of their own ([TvPersonRef]), and a collection has none on television yet. */
internal fun TitleKind.hasTvTitlePage(): Boolean = this == TitleKind.Movie || this == TitleKind.Series
