package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.formatRuntime
import com.binge.designsystem.tv.template.TvBackdropCopy
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/** The facts that read the same on a card and in its sheet: what it is, its year, how long it runs and its rating, from what the title page has said. */
@Composable
internal fun watchlistMeta(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
): String {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val type = stringResource(if (entry.kind == TitleKind.Series) UiR.string.hub_quota_tv else UiR.string.hub_quota_movies)
    val runtime = facts?.runtimeMinutes?.let { formatRuntime(it) }
    val seasons = facts?.seasons?.let { pluralStringResource(DesR.plurals.hero_meta_seasons, it, it) }
    val rating = facts?.voteAverage?.let { String.format(LocalConfiguration.current.locales[0], "%.1f", it) }
    return listOfNotNull(type, facts?.year, runtime, seasons, rating).joinToString(separator)
}

/** The request or availability status, then when it was added: the line under a title's name. A title with neither says nothing, and the line keeps its height. */
@Composable
internal fun watchlistStatus(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
    now: Long,
): String {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val status = facts?.availability?.statusStyle()?.let { stringResource(it.label) }
    // A relative date can open with a capital ("Yesterday"), which reads oddly after "Added".
    val added =
        // A clock behind the server's makes a title added just now lie in the future, which would read "in 41 minutes"; it reads as just now.
        formatRelativeOrAbsolute(entry.addedAtMillis?.coerceAtMost(now), now)?.let {
            stringResource(R.string.tv_watchlist_added, it.replaceFirstChar { first -> first.lowercase() })
        }
    return listOfNotNull(status, added).joinToString(separator).ifEmpty { NO_BREAK_SPACE }
}

/** What the backdrop says about the focused watchlist title, drawn from what is known so far: the facts fill in as they are read, and the band does not change size. */
@Composable
internal fun ColumnScope.TvWatchlistCopy(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
    now: Long,
) {
    TvBackdropCopy(
        meta = watchlistMeta(entry, facts),
        title = entry.title ?: facts?.name.orEmpty().ifEmpty { NO_BREAK_SPACE },
        status = watchlistStatus(entry, facts, now),
        statusColor = MaterialTheme.colorScheme.onSurfaceVariant,
        synopsis = facts?.overview,
    )
}

private const val NO_BREAK_SPACE = " "
