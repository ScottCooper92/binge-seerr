package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvRowPages
import com.binge.designsystem.tv.template.TvRowPagesFailure
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi

/** How near the end of what has loaded a title is read before the next page is asked for. */
private const val PREFETCH_TITLES = 3

/**
 * The row as the design system reads a paged one, or null for a row that does not page in place (one with a grid ends in See all instead).
 * [loadMore] is asked once a title near the end is read, and not again after a page failed, so a failing server is not asked by every frame.
 * A failed page is not the end of the list: the row says so in place and ends in a Try again card, which asks [retry] for that page.
 */
internal fun HubRowUi.Cards.toRowPages(
    loadMore: (HubRow) -> Unit,
    retry: (HubRow) -> Unit = loadMore,
): TvRowPages<TvHubTitle>? =
    takeIf { row.pagesInPlace() }?.let {
        val canLoadMore = hasMore && !appendFailed
        val failure = TvRowPagesFailure(onRetry = { retry(row) }).takeIf { appendFailed && hasMore }
        TvRowPages(count = cards.size, endReached = !hasMore, failure = failure) { index ->
            if (canLoadMore && index >= cards.size - PREFETCH_TITLES) loadMore(row)
            cards.getOrNull(index)?.let { TvHubTitle.Card(it) }
        }
    }
