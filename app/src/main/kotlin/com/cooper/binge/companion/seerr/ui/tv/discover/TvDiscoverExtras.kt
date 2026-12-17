package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasViewModel
import com.cooper.binge.companion.seerr.ui.hubs.parseTitleKey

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

/**
 * The cards of an expanding row, each filled from the details the cache holds for its key ([answers]): the one path every such row takes, so a
 * new row cannot miss it. A card whose read has not answered, or failed, stays as the list drew it.
 */
internal fun List<TvHubItem>.withDetails(answers: Map<String, HubTitleExtras?>): List<TvHubItem> =
    map { item -> item.withDetailsOf(answers[item.key]) }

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
            runtimeMinutes = runtimeMinutes ?: read.runtimeMinutes,
        )
    }

/**
 * What the single rows of a title's page draw for a card beyond the list's own: the extras the cache holds ([extras], asked through
 * [onNeed]) and the raw details it holds by title key ([answers]), for a card to take what its list lacked. [None] is a page drawn alone,
 * as a frame or a test draws it.
 */
internal class TvRowExtras(
    val extras: (String) -> TvTitleExtras?,
    val onNeed: (String) -> Unit,
    val answers: Map<String, HubTitleExtras?> = emptyMap(),
) {
    companion object {
        val None = TvRowExtras(extras = { null }, onNeed = {})
    }
}

/** The row extras of the page keyed by [key], from a cache of the page's own that ends with it. */
@Composable
internal fun rememberTvRowExtras(key: String): TvRowExtras {
    val model = hiltViewModel<TitleExtrasViewModel>(key = key)
    val extras by model.uiState.collectAsStateWithLifecycle()
    return TvRowExtras(
        extras = { rowKey -> extras.answers.tvExtrasFor(rowKey, listYear = null) },
        onNeed = { rowKey -> parseTitleKey(rowKey)?.let { (kind, id) -> model.onNeedExtras(kind, id) } },
        answers = extras.answers,
    )
}
