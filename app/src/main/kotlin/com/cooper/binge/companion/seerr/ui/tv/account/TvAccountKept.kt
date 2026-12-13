package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvTitleExtras
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.hubs.titleExtrasKey
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRowExtras
import com.cooper.binge.companion.seerr.ui.tv.discover.withDetailsOf
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The requests the account page's row last showed, kept for as long as the page is on the stack. The list is paged and starts empty each time the
 * page is composed again, as it is on the way back from a title, so a row with nothing in it would leave focus to fall to the header: this
 * holds the items the row had, and they stand in until the list answers.
 */
internal class TvAccountKept : ViewModel() {
    private val held = MutableStateFlow<List<RequestItem>>(emptyList())
    val requests: StateFlow<List<RequestItem>> = held.asStateFlow()

    /** Remembers [items]; an empty list is the paged source not having answered yet, and never replaces what was shown. */
    fun keep(items: List<RequestItem>) {
        if (items.isNotEmpty()) held.value = items
    }
}

/** The requests to draw: the [live] ones, or until they answer the ones the row showed last. */
@Composable
internal fun rememberKeptRequests(live: List<RequestItem>): List<RequestItem> {
    val kept = viewModel<TvAccountKept>()
    val held by kept.requests.collectAsStateWithLifecycle()
    LaunchedEffect(live) { kept.keep(live) }
    return live.ifEmpty { held }
}

/** A request card's key: one title can have several requests, so the request, not the title, names the card. */
internal fun requestCardKey(request: RequestItem) = "request-${request.id}"

/** A watchlist or recently watched card's key, in its row. */
internal fun titleCardKey(
    row: String,
    card: TitleCardItem,
) = "$row-${card.mediaType.name}-${card.tmdbId}"

private fun RequestMediaType.kind() = if (this == RequestMediaType.Tv) TitleKind.Series else TitleKind.Movie

/** The title each card of the page stands for, by the card's key: the details cache is asked for by kind and TMDB id, which a card's key may not name. */
internal fun accountKeyTitles(
    requests: List<RequestItem>,
    watchlist: List<TitleCardItem>,
    recentlyWatched: List<TitleCardItem>,
): Map<String, Pair<TitleKind, Int>> =
    requests.associate { requestCardKey(it) to (it.mediaType.kind() to it.tmdbId) } +
        watchlist.associate { titleCardKey(KEY_WATCHLIST, it) to (it.mediaType.kind() to it.tmdbId) } +
        recentlyWatched.associate { titleCardKey(KEY_RECENTLY_WATCHED, it) to (it.mediaType.kind() to it.tmdbId) }

/** What the page asks of the details cache for a card, through [keyTitles]: the title's answer, and the ask for it, for any card of any row. */
internal class TvAccountExtras(
    private val keyTitles: Map<String, Pair<TitleKind, Int>>,
    private val cache: TvRowExtras,
) {
    fun extrasFor(cardKey: String): TvTitleExtras? = keyTitles[cardKey]?.let { (kind, id) -> cache.extras(titleExtrasKey(kind, id)) }

    /** [item] with what its title's details add where its list lacked a backdrop, a synopsis or genres, once the cache has them. */
    fun filled(
        cardKey: String,
        item: TvHubItem,
    ): TvHubItem = item.withDetailsOf(keyTitles[cardKey]?.let { (kind, id) -> cache.details(titleExtrasKey(kind, id)) })

    fun need(cardKey: String) {
        keyTitles[cardKey]?.let { (kind, id) -> cache.onNeed(titleExtrasKey(kind, id)) }
    }
}

internal fun RequestItem.toHubItem() =
    TvHubItem(
        key = requestCardKey(this),
        title = title.orEmpty(),
        posterUrl = posterUrl,
        rating = rating,
        year = year,
        backdropUrl = backdropUrl,
        overview = overview,
    )

internal fun TitleCardItem.toHubItem(row: String) =
    TvHubItem(key = titleCardKey(row, this), title = title.orEmpty(), posterUrl = posterUrl, rating = null)
