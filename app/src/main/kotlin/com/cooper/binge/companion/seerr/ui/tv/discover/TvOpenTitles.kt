package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.discover.TitleKind
import kotlinx.serialization.Serializable

/**
 * A title the television opens a page for, and the route of that page on the overlay stack. A movie and a series can share a TMDB id, so
 * the kind is part of what names it. [openRequestId] is not part of the name: the same title opened on another request is the same page.
 */
@Serializable
internal data class TvTitleRef(
    val kind: TitleKind,
    val tmdbId: Int,
    /** The request whose page the title's request sheet opens on, for a link to one request; null opens the page as it is. */
    val openRequestId: Int? = null,
) : NavKey {
    /** The scope and saved-state name of the page, one per title. */
    val key: String get() = "${kind.name}:$tmdbId"
}

/** A person the television opens a page for, and the route of that page on the overlay stack: their portrait, biography and credits. */
@Serializable
internal data class TvPersonRef(
    val personId: Int,
) : NavKey

/** A collection the television opens a page for, and the route of that page on the overlay stack: its poster, overview and films. */
@Serializable
internal data class TvCollectionRef(
    val collectionId: Int,
) : NavKey

/** A title's whole crew the television opens a page for, and the route of that page on the overlay stack: the people by department. */
@Serializable
internal data class TvCrewRef(
    val kind: TitleKind,
    val tmdbId: Int,
) : NavKey

/**
 * The page a result of this kind opens on the overlay stack: a film's or a show's, a person's, or a collection's. [id] is the TMDB id,
 * which a person and a collection have as well.
 */
internal fun TitleKind.tvPage(id: Int): NavKey =
    when (this) {
        TitleKind.Movie, TitleKind.Series -> TvTitleRef(this, id)
        TitleKind.Person -> TvPersonRef(id)
        TitleKind.Collection -> TvCollectionRef(id)
    }

/** Whether a title page exists for [kind]: a person ([TvPersonRef]) and a collection ([TvCollectionRef]) have pages of their own. */
internal fun TitleKind.hasTvTitlePage(): Boolean = this == TitleKind.Movie || this == TitleKind.Series
