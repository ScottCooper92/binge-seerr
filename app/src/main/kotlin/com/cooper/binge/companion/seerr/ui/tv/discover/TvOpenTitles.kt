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

/** A collection the television opens a page for, and the route of that page on the overlay stack: its poster, overview and films. */
@Serializable
internal data class TvCollectionRef(
    val collectionId: Int,
) : NavKey

/**
 * The page a result of this kind opens on the overlay stack: a film's or a show's, or a collection's. A person has none on television
 * yet, so it opens nothing. [id] is the TMDB id, which a collection has as well.
 */
internal fun TitleKind.tvPage(id: Int): NavKey? =
    when (this) {
        TitleKind.Movie, TitleKind.Series -> TvTitleRef(this, id)
        TitleKind.Collection -> TvCollectionRef(id)
        TitleKind.Person -> null
    }

/** Whether a title page exists for [kind]: a collection has a page of its own ([TvCollectionRef]), and a person has none on television yet. */
internal fun TitleKind.hasTvTitlePage(): Boolean = this == TitleKind.Movie || this == TitleKind.Series
