package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SEERR_MEDIA_TYPE_TV
import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrWatchlistItemDto
import com.cooper.binge.companion.seerr.seerr.toEpochMillisOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * One title on the signed-in user's watchlist, as the server lists it: its name, and when the server's own list took it.
 * [addedAtMillis] is null for an item the media server (Plex) lists, which Seerr cannot take off its list.
 */
data class WatchlistEntry(
    val kind: TitleKind,
    val tmdbId: Int,
    val title: String?,
    val addedAtMillis: Long?,
) {
    /** Whether Seerr can take the title off: only what its own list holds. */
    val removable: Boolean get() = addedAtMillis != null
}

/** One page of the watchlist, in the server's order. [totalResults] is the whole list's size where the server says it. */
data class WatchlistPage(
    val entries: List<WatchlistEntry>,
    val page: Int,
    val totalPages: Int,
    val totalResults: Int?,
)

/** The signed-in user's own watchlist, a page at a time. It knows nothing of Retrofit, so a view model holds this and a test holds a fake. */
fun interface OwnWatchlistRepository {
    /** Page [page] (from 1) of the watchlist. Throws as the network call does. */
    suspend fun load(page: Int): WatchlistPage
}

/** [OwnWatchlistRepository] over `user/{id}/watchlist`. [userId] is the signed-in user's id; [io] is the dispatcher the call runs on. */
class SeerrOwnWatchlistRepository(
    private val api: suspend () -> SeerrApi,
    private val userId: suspend () -> Int,
    private val io: CoroutineDispatcher,
) : OwnWatchlistRepository {
    override suspend fun load(page: Int): WatchlistPage =
        withContext(io) {
            val answer = api().userWatchlist(userId(), page)
            WatchlistPage(
                entries = answer.results.map { it.toEntry() },
                page = answer.page,
                totalPages = answer.totalPages,
                totalResults = answer.totalResults,
            )
        }
}

internal fun SeerrWatchlistItemDto.toEntry() =
    WatchlistEntry(
        kind = if (mediaType == SEERR_MEDIA_TYPE_TV) TitleKind.Series else TitleKind.Movie,
        tmdbId = tmdbId,
        title = title?.takeIf { it.isNotBlank() },
        addedAtMillis = createdAt?.toEpochMillisOrNull(),
    )
