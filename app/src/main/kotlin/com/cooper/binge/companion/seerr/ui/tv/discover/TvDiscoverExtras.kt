package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.companion.sdk.attempt
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras

/** Reads what a focused title shows beyond its list entry: its kind and TMDB id in, the server's answer out, null where it failed. */
internal typealias LoadHubExtras = suspend (kind: TitleKind, tmdbId: Int) -> HubTitleExtras?

/** No read at all: a hub with nothing behind it, as a frame or a test without a server has. */
internal val NoHubExtras: LoadHubExtras = { _, _ -> null }

/**
 * What the design system's hub draws for a title. The server has no logo, so the name is drawn as text. A read that failed, or threw, still answers
 * with the year the list gave, so the title stays usable and its name is drawn; the hub keeps the answer for the title, so a focus move
 * does not read again. A tagline the read carried goes to [onTagline], for a hero to draw under its title: the design system's extras have
 * no field for it, and a second read of the same details would double the hub's requests. The rating the details carried goes to
 * [onRating] the same way, since the title page shows that value and the list's can differ.
 */
internal suspend fun LoadHubExtras.forTitle(
    kind: TitleKind,
    tmdbId: Int,
    listYear: String?,
    onRating: (Float) -> Unit = {},
    onTagline: (String) -> Unit = {},
): TvTitleExtras {
    val read = attempt { invoke(kind, tmdbId) }.getOrNull()
    read?.tagline?.let(onTagline)
    read?.voteAverage?.let(onRating)
    return TvTitleExtras(
        logoUrl = null,
        certification = read?.certification,
        overview = read?.overview,
        year = read?.year ?: listYear,
        runtimeMinutes = read?.runtimeMinutes,
        seasons = read?.seasons,
    )
}

/**
 * A card's extras for a page that shows titles from a list, as a person's credits or a collection's parts do: the read is the hub's own,
 * and the rating the title's details carried goes to [ratings] under the card's key. A key that names no title reads nothing.
 */
internal fun LoadHubExtras.forCards(ratings: MutableMap<String, Float>): suspend (TvHubItem) -> TvTitleExtras? =
    { item ->
        parseTitleKey(item.key)?.let { (kind, tmdbId) ->
            forTitle(kind, tmdbId, item.year, onRating = { ratings[item.key] = it })
        }
    }

/** The cards with the rating each title's details gave, once they have it: the title page shows that value, and the list's can differ. */
internal fun List<TvHubItem>.withDetailRatings(ratings: Map<String, Float>): List<TvHubItem> =
    map { item -> ratings[item.key]?.let { item.copy(rating = it) } ?: item }

/** A card's key names its kind and TMDB id, as the hub, a person's credits and a collection's parts build it; null for any other key. */
internal fun parseTitleKey(key: String): Pair<TitleKind, Int>? {
    val kind = TitleKind.entries.firstOrNull { key.startsWith(it.name + "-") } ?: return null
    return key.removePrefix(kind.name + "-").toIntOrNull()?.let { kind to it }
}
