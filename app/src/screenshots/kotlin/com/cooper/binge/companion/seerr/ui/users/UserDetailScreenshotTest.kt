package com.cooper.binge.companion.seerr.ui.users

import androidx.compose.runtime.Composable
import androidx.paging.PagingData
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.preview.SeerrFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenStatePreview
import com.cooper.binge.companion.seerr.preview.SeerrSpanishPreviews
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** No Ready-state phone screenshot coverage existed for this screen before [manageable]. */
class UserDetailScreenshotTest {
    /** The Loading arm (#373): the profile, and the Requests section header and rows. The stat row is conditional, so not reserved (#687). */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun loading() = UserDetailSkeleton()

    /** The layout, once: a manager's own account, with quota, permissions and watch data populated. */
    @PreviewTest
    @SeerrScreenPreviews
    @Composable
    fun manageable() = Frame(manageableUserDetail())

    /** A row a list already had, before the fetch lands (#1053): the profile and permissions, with no quota or watch data guessed. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun seeded() = Frame(UserDetailUiState.Seeded(manageableUserDetail().item))

    /** The viewer's own page on a server with a watchlist: one Watchlist section whose header names the list's size and opens the grid. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun ownWatchlist() = Frame(ownDetail(count = 12))

    /** The same section where the server gave no size: the title alone. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun ownWatchlistNoCount() = Frame(ownDetail(count = null))

    /** The section at font scale 2, with a count that has a separator: the header's title ellipsizes inside what "See all" leaves. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun ownWatchlistLargeFonts() = Frame(ownDetail(count = 1234))

    /** The section in Spanish, whose plural for a million reads "1.000.000 de títulos" (the `many` form). */
    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun ownWatchlistSpanish() = Frame(ownDetail(count = 1_000_000))

    /** A viewer the server would refuse this user's requests: the page ends at the profile's own sections, with no Requests header. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun readOnly() = Frame(manageableUserDetail().copy(canViewRequests = false, canEditSettings = false, canDelete = false))
}

private fun ownDetail(count: Int?): UserDetail =
    manageableUserDetail().copy(
        isSelf = true,
        mayOpenWatchlist = true,
        watchlistCount = count,
        watchlist = listOf(TitleCardItem(603, RequestMediaType.Movie, "The Matrix", null)),
    )

@Composable
private fun Frame(detail: UserDetail) = Frame(UserDetailUiState.Ready(detail = detail))

@Composable
private fun Frame(state: UserDetailUiState) {
    UserDetailScreen(
        state = state,
        // See manageableUserDetail()'s KDoc: LazyPagingItems never leaves Loading in a static frame.
        requests = flowOf(PagingData.from(emptyList())),
        events = emptyFlow(),
        actions =
            UserDetailActions(
                onBack = {},
                onRetry = {},
                onOpenRequest = {},
                onOpenSettings = {},
                onDeleteUser = {},
                onOpenWatchlist = {},
            ),
    )
}
