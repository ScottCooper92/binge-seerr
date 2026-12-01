package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.companion.sdk.attempt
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
