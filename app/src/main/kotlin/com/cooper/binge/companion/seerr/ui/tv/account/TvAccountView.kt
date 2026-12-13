package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaType
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import com.cooper.binge.companion.seerr.ui.users.UserDetail
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.settings.UserRole

/** One request quota as the page's meters draw it: [bucket] is null where this type is not metered, which reads Unlimited. */
internal class AccountMeter(
    val type: HubQuotaType,
    val bucket: HubQuotaBucket?,
)

/** A count the page shows under the header. */
internal enum class AccountStat { Requests, Watchlist, Plays }

internal class AccountStatValue(
    val stat: AccountStat,
    val value: Int,
)

/**
 * The account page as plain values, so what it shows and what it leaves out is one mapping with no screen in it. [loaded] says the whole
 * profile has been read: while it has not, only the header is drawn, from the row the account menu already has, and no section is guessed.
 */
internal class TvAccountView(
    val id: Int,
    val name: String,
    val avatarUrl: String?,
    val role: UserRole,
    val origin: UserOrigin,
    val email: String?,
    val joinedMillis: Long?,
    val loaded: Boolean,
    /** The movie and series quota meters; empty where the quota could not be read, or the viewer may not see it. */
    val meters: List<AccountMeter> = emptyList(),
    val stats: List<AccountStatValue> = emptyList(),
    /** The My requests row, where the server lets this account read its own requests. */
    val myRequests: Boolean = false,
    /** The Watchlist row, and the menu's, where the server has a watchlist to read. */
    val watchlist: Boolean = false,
    /** Recently watched, only where the server has Tautulli's plays and they list something. */
    val recentlyWatched: List<TitleCardItem> = emptyList(),
    /** The Your settings button, for an account the server lets edit its own settings. */
    val canEditSettings: Boolean = false,
)

/** What the page is in: read, or failed in place with a retry. Loading has no header yet and no row of its own. */
internal sealed interface TvAccountState {
    data object Loading : TvAccountState

    data class Failed(
        val error: SeerrError,
    ) : TvAccountState

    data class Ready(
        val view: TvAccountView,
    ) : TvAccountState
}

internal fun UserDetailUiState.toAccountState(): TvAccountState =
    when (this) {
        UserDetailUiState.Loading -> TvAccountState.Loading
        // A failed refresh of a seeded page leaves its header up, with the sections it has not read left out.
        is UserDetailUiState.Seeded -> TvAccountState.Ready(item.toHeaderView())
        is UserDetailUiState.Error -> TvAccountState.Failed(error)
        is UserDetailUiState.Ready -> TvAccountState.Ready(detail.toAccountView())
    }

private fun UserItem.toHeaderView() =
    TvAccountView(
        id = id,
        name = name,
        avatarUrl = avatarUrl,
        role = role,
        origin = origin,
        email = email?.takeIf { it.isNotBlank() },
        joinedMillis = createdAtMillis,
        loaded = false,
        stats = listOf(AccountStatValue(AccountStat.Requests, requestCount)),
    )

internal fun UserDetail.toAccountView(): TvAccountView =
    item.toHeaderView().let { header ->
        TvAccountView(
            id = header.id,
            name = header.name,
            avatarUrl = header.avatarUrl,
            role = header.role,
            origin = header.origin,
            email = header.email,
            joinedMillis = header.joinedMillis,
            loaded = true,
            meters = quota?.let { listOf(AccountMeter(HubQuotaType.Movie, it.movie), AccountMeter(HubQuotaType.Tv, it.tv)) }.orEmpty(),
            stats =
                listOfNotNull(
                    AccountStatValue(AccountStat.Requests, item.requestCount).takeIf { canViewRequests },
                    watchlistCount?.takeIf { mayOpenWatchlist }?.let { AccountStatValue(AccountStat.Watchlist, it) },
                    watch?.playCount?.let { AccountStatValue(AccountStat.Plays, it) },
                ),
            myRequests = canViewRequests,
            watchlist = mayOpenWatchlist,
            recentlyWatched = watch?.recentlyWatched.orEmpty(),
            canEditSettings = canEditSettings,
        )
    }
