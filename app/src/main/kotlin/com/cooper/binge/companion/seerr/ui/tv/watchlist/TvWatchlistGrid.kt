package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.template.ScreenAction
import com.binge.designsystem.tv.component.TvPosterCard
import com.binge.designsystem.tv.template.TvBackdropArtwork
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.tv.TvPagedGridScreen
import com.cooper.binge.companion.seerr.ui.tv.TvPagedRows
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The signed-in user's watchlist as a paged grid of cards (#3194). The list gives a title's name and when it was added; the rest of what a card
 * says is [facts], read as the card comes into view through [onNeedFacts], so a card has its poster and a band of the same size
 * before and after. OK on a card opens its sheet through [onOpen]; [detailOpen] says the sheet is up, so focus returns to the card
 * the moment it closes.
 */
@Composable
internal fun TvWatchlistGrid(
    count: Int?,
    rows: TvPagedRows<WatchlistEntry>,
    facts: (WatchlistEntry) -> WatchlistTitleFacts?,
    onNeedFacts: (WatchlistEntry) -> Unit,
    detailOpen: Boolean,
    onOpen: (WatchlistEntry) -> Unit,
    onRetryLoad: () -> Unit,
    onBack: () -> Unit,
    now: Long = System.currentTimeMillis(),
) {
    val label = stringResource(AdminR.string.user_watchlist)
    TvPagedGridScreen(
        heading = if (count != null) stringResource(R.string.tv_filter_with_count, label, count) else label,
        rows = rows,
        emptyBody = stringResource(R.string.tv_watchlist_empty),
        onRetryLoad = onRetryLoad,
        onBack = onBack,
        detailOpen = detailOpen,
        emptyAction = ScreenAction(stringResource(R.string.tv_watchlist_empty_back), onBack),
        artwork = { entry -> facts(entry).let { TvBackdropArtwork(it?.backdropUrl, it?.posterUrl) } },
        copy = { entry -> TvWatchlistCopy(entry, facts(entry), now) },
    ) { entry, isFocused, onFocusChanged, cellModifier ->
        LaunchedEffect(entry.key()) { onNeedFacts(entry) }
        TvPosterCard(
            title = entry.title ?: facts(entry)?.name.orEmpty(),
            posterUrl = facts(entry)?.posterUrl,
            isFocused = isFocused,
            onFocusChanged = onFocusChanged,
            enabled = true,
            onClick = { onOpen(entry) },
            modifier = cellModifier,
        )
    }
}
