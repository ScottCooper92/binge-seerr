package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvRowPages
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.pagesInPlace
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi

/** How near the end of what has loaded a title is read before the next page is asked for. */
private const val PREFETCH_TITLES = 3

/**
 * The row as the design system reads a paged one, or null for a row that does not page in place (one with a grid ends in See all instead).
 * [loadMore] is asked once a title near the end is read, and not again after a page failed, so a failing server is not asked by every frame.
 */
internal fun HubRowUi.Cards.toRowPages(loadMore: (HubRow) -> Unit): TvRowPages<TvHubTitle>? =
    takeIf { row.pagesInPlace() }?.let {
        val canLoadMore = hasMore && !appendFailed
        TvRowPages(count = cards.size, endReached = !canLoadMore) { index ->
            if (canLoadMore && index >= cards.size - PREFETCH_TITLES) loadMore(row)
            cards.getOrNull(index)?.let { TvHubTitle.Card(it) }
        }
    }
