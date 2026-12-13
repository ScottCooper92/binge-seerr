package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasViewModel

/**
 * What the design system's hub draws for a title, from the answer the extras cache holds. The server has no logo, so the name is drawn as
 * text. A read that failed (a null answer) still gives the year the list gave, so the title stays usable and its name is drawn.
 */
internal fun HubTitleExtras?.toTvExtras(listYear: String?): TvTitleExtras =
    TvTitleExtras(
        logoUrl = null,
        certification = this?.certification,
        overview = this?.overview,
        year = this?.year ?: listYear,
        runtimeMinutes = this?.runtimeMinutes,
        seasons = this?.seasons,
    )

/**
 * The extras to draw for [key]: null while the cache has no answer for it, which is what makes the design system ask. [listYear] is the year
 * the list gave, used where the read did not answer with one.
 */
internal fun Map<String, HubTitleExtras?>.tvExtrasFor(
    key: String,
    listYear: String?,
): TvTitleExtras? = if (key in this) this[key].toTvExtras(listYear) else null

/**
 * The rating each title's own details carried, by title key: the title page shows that value, so a card and the hero show it too once the
 * cache has it, and the list's own until then.
 */
internal fun Map<String, HubTitleExtras?>.detailRatings(): Map<String, Float> =
    mapNotNull { (key, read) -> read?.voteAverage?.let { key to it } }.toMap()

/** The cards with the rating each title's details gave, once they have it: the title page shows that value, and the list's can differ. */
internal fun List<TvHubItem>.withDetailRatings(ratings: Map<String, Float>): List<TvHubItem> =
    map { item -> ratings[item.key]?.let { item.copy(rating = it) } ?: item }

/**
 * A card with what its title's own details add: the rating they carry (the title page shows that value), and a backdrop, a synopsis and
 * genres where the list gave the card none, since Seerr's own lists (Recently added, Recent requests, the watchlist) carry none of them.
 * A value the list did give stays as it is, and a read that failed ([read] null) leaves the card as the list drew it. The key, and so the
 * card's focus and size, do not change.
 */
internal fun TvHubItem.withDetailsOf(read: HubTitleExtras?): TvHubItem =
    if (read == null) {
        this
    } else {
        copy(
            rating = read.voteAverage ?: rating,
            backdropUrl = backdropUrl?.takeIf { it.isNotBlank() } ?: read.backdropUrl,
            overview = overview?.takeIf { it.isNotBlank() } ?: read.overview,
            genres = genres.ifEmpty { read.genres },
        )
    }

/** A card's key names its kind and TMDB id, as the hub, a person's credits and a collection's parts build it; null for any other key. */
internal fun parseTitleKey(key: String): Pair<TitleKind, Int>? {
    val kind = TitleKind.entries.firstOrNull { key.startsWith(it.name + "-") } ?: return null
    return key.removePrefix(kind.name + "-").toIntOrNull()?.let { kind to it }
}

/**
 * What the single rows of a title's page draw for a card beyond the list's own: the extras the cache holds ([extras], asked through
 * [onNeed]) and the rating each title's own details carry ([ratings]). [None] is a page drawn alone, as a frame or a test draws it.
 */
internal class TvRowExtras(
    val extras: (String) -> TvTitleExtras?,
    val onNeed: (String) -> Unit,
    val ratings: Map<String, Float>,
    /** The raw details the cache holds for a title, by its key, for a card to take what its list lacked; null while it has none. */
    val details: (String) -> HubTitleExtras? = { null },
) {
    companion object {
        val None = TvRowExtras(extras = { null }, onNeed = {}, ratings = emptyMap())
    }
}

/** The row extras of the page keyed by [key], from a cache of the page's own that ends with it. */
@Composable
internal fun rememberTvRowExtras(key: String): TvRowExtras {
    val model = hiltViewModel<TitleExtrasViewModel>(key = key)
    val extras by model.uiState.collectAsStateWithLifecycle()
    val ratings = remember(extras) { extras.answers.detailRatings() }
    return TvRowExtras(
        extras = { rowKey -> extras.answers.tvExtrasFor(rowKey, listYear = null) },
        onNeed = { rowKey -> parseTitleKey(rowKey)?.let { (kind, id) -> model.onNeedExtras(kind, id) } },
        ratings = ratings,
        details = { rowKey -> extras.answers[rowKey] },
    )
}
