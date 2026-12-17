package com.cooper.binge.companion.seerr.ui.issues

import com.binge.companion.sdk.paging.ListRefresh
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.ui.requests.IssueType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType

/** The browser's filters, each carrying the server's own `filter` value, in chip order. */
enum class IssueFilter(
    val apiValue: String,
) {
    Open("open"),
    Resolved("resolved"),
    All("all"),
}

enum class IssueSort(
    val apiValue: String,
) {
    Added("added"),
    Modified("modified"),
}

enum class IssueStatus { Open, Resolved }

/** The server-wide totals behind the chips. */
data class IssueCounts(
    val total: Int,
    val open: Int,
    val resolved: Int,
) {
    fun countFor(filter: IssueFilter): Int =
        when (filter) {
            IssueFilter.All -> total
            IssueFilter.Open -> open
            IssueFilter.Resolved -> resolved
        }
}

/**
 * One row of the browser. The title, poster and year come from a per-row lookup the list payload
 * does not carry; [problem] is the report's opening line, and the season and episode scope a
 * show's issue where the reporter narrowed it.
 */
data class IssueItem(
    val id: Int,
    val tmdbId: Int,
    val mediaType: RequestMediaType,
    val title: String?,
    val posterUrl: String?,
    val year: String?,
    val type: IssueType,
    val status: IssueStatus,
    val reportedBy: String?,
    val reportedById: Int?,
    val reportedByAvatarUrl: String? = null,
    /** Every comment Seerr holds for the issue, the report itself included: it is stored as the first one. [replyCount] is what a list shows. */
    val commentCount: Int,
    val createdAtMillis: Long?,
    val updatedAtMillis: Long?,
    val problem: String?,
    val problemSeason: Int?,
    val problemEpisode: Int?,
    val backdropUrl: String? = null,
    val overview: String? = null,
    val certification: String? = null,
    /** TMDB's score out of ten and the first genre TMDB lists, from the title lookup the row is hydrated by. */
    val rating: Float? = null,
    val genre: String? = null,
) {
    /** The replies under the report, which the detail page lists: every comment but the first. The delete rule reads [commentCount] instead. */
    val replyCount: Int get() = (commentCount - 1).coerceAtLeast(0)
}

/** Who is looking: the permissions decide whether the list is everyone's issues or only the user's own. */
data class IssueListScope(
    val permissions: SeerrPermissions = SeerrPermissions(),
    val currentUserId: Int? = null,
    /** Whether the server has the issue counts endpoint, from the profile as it was re-read on arrival (#1074). */
    val hasCounts: Boolean = false,
) {
    /** The `createdBy` the list is narrowed to, or null for a user who may see everyone's. */
    val createdBy: Int? get() = currentUserId?.takeUnless { permissions.canManageIssues || permissions.canViewIssues }
}

sealed interface IssuesUiState {
    data object Loading : IssuesUiState

    data class Ready(
        val filter: IssueFilter,
        val sort: IssueSort,
        val counts: IssueCounts?,
        val scope: IssueListScope,
        /** Each filter's latest finished network refresh; a filter is missing while its refresh runs. */
        val refreshes: Map<IssueFilter, ListRefresh> = emptyMap(),
        /** Moves on when an issue's status changed elsewhere or the screen came back; a list refreshes once per version, keeping its rows. */
        val listVersion: Int = 0,
        /** What the rows' relative times are worded against: moved on each minute while the list shows (#1239). */
        val now: Long = System.currentTimeMillis(),
    ) : IssuesUiState

    /** The signed-in user could not be read, so who the list is for is unknown. */
    data class Error(
        val error: SeerrError,
    ) : IssuesUiState
}
