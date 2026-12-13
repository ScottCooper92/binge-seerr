package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.seerr.ManageablePermission
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hub.HubQuota
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import com.cooper.binge.companion.seerr.ui.users.UserDetail
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.UserWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val REQUESTS = 12
private const val WATCHLIST = 5
private const val PLAYS = 40
private val RECENT = listOf(TitleCardItem(603, RequestMediaType.Movie, "The Matrix", null))

private fun item(email: String? = "ada@example.com") =
    UserItem(
        id = 7,
        name = "Ada Lovelace",
        email = email,
        handle = "ada",
        avatarUrl = "https://seerr.example/a.png",
        origin = UserOrigin.Plex,
        permissions = ManageablePermission.Admin.bit,
        requestCount = REQUESTS,
        createdAtMillis = 1_700_000_000_000,
    )

private fun detail(
    quota: HubQuota? = HubQuota(HubQuotaBucket(10, 7, 7), null),
    watch: UserWatch? = null,
    canViewRequests: Boolean = true,
    mayOpenWatchlist: Boolean = true,
    canEditSettings: Boolean = true,
    watchlistCount: Int? = WATCHLIST,
) = UserDetail(
    item = item(),
    permissions = emptySet(),
    quota = quota,
    watch = watch,
    watchlist = emptyList(),
    isSelf = true,
    canEditSettings = canEditSettings,
    canDelete = false,
    serverUrl = "https://seerr.example/",
    webUrl = "https://seerr.example/users/7",
    canViewRequests = canViewRequests,
    watchlistCount = watchlistCount,
    mayOpenWatchlist = mayOpenWatchlist,
)

private fun UserDetail.view() = (UserDetailUiState.Ready(this).toAccountState() as TvAccountState.Ready).view

/** What the TV account page shows and leaves out, which is one mapping from what the profile read gave. */
class TvAccountViewTest {
    @Test
    fun theHeaderIsTheAccountsNameRoleSignInEmailAndJoinedDate() {
        val view = detail().view()

        assertEquals("Ada Lovelace", view.name)
        assertEquals(UserOrigin.Plex, view.origin)
        assertEquals("ada@example.com", view.email)
        assertEquals(1_700_000_000_000, view.joinedMillis)
        assertTrue(view.loaded)
    }

    @Test
    fun aBlankEmailIsLeftOutOfTheHeader() {
        val seeded = UserDetailUiState.Seeded(item(email = " ")).toAccountState() as TvAccountState.Ready

        assertNull(seeded.view.email)
    }

    @Test
    fun aMeteredTypeCarriesItsBucketAndAnUnmeteredOneReadsUnlimited() {
        val meters = detail().view().meters

        assertEquals(listOf(HubQuotaType.Movie, HubQuotaType.Tv), meters.map { it.type })
        assertEquals(7, meters[0].bucket?.remaining)
        assertNull(meters[1].bucket)
    }

    @Test
    fun noQuotaReadLeavesNoMeters() {
        assertTrue(detail(quota = null).view().meters.isEmpty())
    }

    @Test
    fun theCountsAreRequestsWatchlistAndPlaysWhereTheyAreKnown() {
        val stats = detail(watch = UserWatch(PLAYS, emptyList())).view().stats

        assertEquals(
            listOf(AccountStat.Requests to REQUESTS, AccountStat.Watchlist to WATCHLIST, AccountStat.Plays to PLAYS),
            stats.map { it.stat to it.value },
        )
    }

    @Test
    fun noWatchlistCountOrPlaysLeavesThemOut() {
        val stats = detail(watchlistCount = null).view().stats

        assertEquals(listOf(AccountStat.Requests), stats.map { it.stat })
    }

    @Test
    fun anAccountThatMayNotReadItsRequestsHasNoRequestsRowOrCount() {
        val view = detail(canViewRequests = false).view()

        assertFalse(view.myRequests)
        assertTrue(view.stats.none { it.stat == AccountStat.Requests })
    }

    @Test
    fun theWatchlistRowAndItsCountFollowTheServerLettingThisAccountOpenOne() {
        val off = detail(mayOpenWatchlist = false).view()

        assertFalse(off.watchlist)
        assertTrue(off.stats.none { it.stat == AccountStat.Watchlist })
        assertTrue(detail().view().watchlist)
    }

    @Test
    fun recentlyWatchedIsThereOnlyWithPlaysThatListSomething() {
        assertTrue(detail(watch = null).view().recentlyWatched.isEmpty())
        assertTrue(detail(watch = UserWatch(PLAYS, emptyList())).view().recentlyWatched.isEmpty())
        assertEquals(RECENT, detail(watch = UserWatch(PLAYS, RECENT)).view().recentlyWatched)
    }

    @Test
    fun yourSettingsFollowsTheServerLettingTheAccountEditThem() {
        assertTrue(detail(canEditSettings = true).view().canEditSettings)
        assertFalse(detail(canEditSettings = false).view().canEditSettings)
    }

    @Test
    fun aSeededPageDrawsOnlyTheHeaderAndGuessesNoSection() {
        val view = (UserDetailUiState.Seeded(item()).toAccountState() as TvAccountState.Ready).view

        assertFalse(view.loaded)
        assertTrue(view.meters.isEmpty())
        assertFalse(view.watchlist)
        assertFalse(view.canEditSettings)
        assertEquals(listOf(AccountStat.Requests), view.stats.map { it.stat })
    }

    @Test
    fun loadingAndFailedAreTheirOwnStates() {
        assertEquals(TvAccountState.Loading, UserDetailUiState.Loading.toAccountState())
        assertEquals(
            TvAccountState.Failed(SeerrError.Unreachable),
            UserDetailUiState.Error(SeerrError.Unreachable).toAccountState(),
        )
    }
}
