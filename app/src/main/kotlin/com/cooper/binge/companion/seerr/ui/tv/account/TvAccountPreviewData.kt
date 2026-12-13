package com.cooper.binge.companion.seerr.ui.tv.account

import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvHubRowFailure
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.discover.previewCollectionParts
import com.cooper.binge.companion.seerr.ui.tv.requests.KEY_MY_REQUESTS
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.settings.UserRole

private const val PREVIEW_JOINED_MILLIS = 1_700_000_000_000
private const val PREVIEW_REQUESTS = 12
private const val PREVIEW_WATCHLIST = 5
private const val PREVIEW_PLAYS = 40
private const val PREVIEW_LIMIT = 10
private const val PREVIEW_LEFT = 3
private const val PREVIEW_DAYS = 7
internal const val PREVIEW_ACCOUNT_NAME = "Ada Lovelace"

/** An account as the page draws it, with every section, or with each left out: the quota, the watchlist, Recently watched and Your settings. */
internal fun previewAccountView(
    metered: Boolean = true,
    withWatchlist: Boolean = true,
    withRecentlyWatched: Boolean = true,
    canEditSettings: Boolean = true,
    withPlays: Boolean = true,
) = TvAccountView(
    id = 7,
    name = PREVIEW_ACCOUNT_NAME,
    avatarUrl = null,
    role = UserRole.Admin,
    origin = UserOrigin.Plex,
    email = "ada@example.com",
    joinedMillis = PREVIEW_JOINED_MILLIS,
    loaded = true,
    meters =
        listOf(
            AccountMeter(HubQuotaType.Movie, HubQuotaBucket(PREVIEW_LIMIT, PREVIEW_LEFT, PREVIEW_DAYS).takeIf { metered }),
            AccountMeter(HubQuotaType.Tv, null),
        ),
    stats =
        listOfNotNull(
            AccountStatValue(AccountStat.Requests, PREVIEW_REQUESTS),
            AccountStatValue(AccountStat.Watchlist, PREVIEW_WATCHLIST).takeIf { withWatchlist },
            AccountStatValue(AccountStat.Plays, PREVIEW_PLAYS).takeIf { withPlays },
        ),
    myRequests = true,
    watchlist = withWatchlist,
    recentlyWatched = if (withRecentlyWatched) listOf(TitleCardItem(603, RequestMediaType.Movie, "The Matrix", null)) else emptyList(),
    canEditSettings = canEditSettings,
)

/** The page's three rows of poster cards with no artwork, so each draws its title on the card. */
internal fun previewAccountRows(requestsFailed: Boolean = false): TvAccountRows {
    val items = previewCollectionParts()

    fun row(
        key: String,
        title: String,
        cards: List<TvHubItem> = items,
    ) = TvHubRow(key = key, title = title, items = cards, loops = false)
    return TvAccountRows(
        requests =
            if (requestsFailed) {
                TvHubRow(
                    key = KEY_MY_REQUESTS,
                    title = "Your requests",
                    items = emptyList(),
                    failure = TvHubRowFailure("Couldn't load this list.", "Try again", onRetry = {}),
                    loops = false,
                )
            } else {
                row(KEY_MY_REQUESTS, "Your requests (12)")
            },
        watchlist = row(KEY_WATCHLIST, "Watchlist (5)"),
        recentlyWatched = row(KEY_RECENTLY_WATCHED, "Recently watched"),
    )
}
