package com.cooper.binge.companion.seerr.discover.title

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.SeasonChoices
import java.util.concurrent.ConcurrentHashMap

/**
 * What a watchlist card and its sheet show of a title that the watchlist itself does not carry: the year, how long it runs, its rating,
 * where the server stands on it, and what a request for it needs. They come from the title page's own read, so a card and the page agree.
 */
data class WatchlistTitleFacts(
    val name: String,
    val year: String?,
    val runtimeMinutes: Int?,
    val seasons: Int?,
    val voteAverage: Float?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val overview: String?,
    /** The standard version's state; [fourK] is null where the server has no 4K. */
    val standard: VersionState,
    val fourK: VersionState?,
    /** The viewer's account may request this kind of title at all. */
    val canRequest: Boolean,
    val seasonChoices: SeasonChoices?,
    val partialRequests: Boolean,
) {
    /** Whether a request can be made now: the account may, and a version is still open. */
    val requestable: Boolean get() = canRequest && (standard.mayRequest || fourK?.mayRequest == true)

    /** The state to show on the card: the standard version's, or the 4K one while the standard has nothing. */
    val availability: TitleAvailability
        get() = standard.availability.takeUnless { it == TitleAvailability.None } ?: fourK?.availability ?: TitleAvailability.None
}

/** Reads a title's [WatchlistTitleFacts]; null where the read failed, so the card keeps what the watchlist gave it. */
fun interface WatchlistTitleFactsSource {
    suspend fun load(
        kind: TitleKind,
        tmdbId: Int,
    ): WatchlistTitleFacts?

    /** As [load], but reads again where a source keeps what it read, for a title that has changed since. */
    suspend fun reload(
        kind: TitleKind,
        tmdbId: Int,
    ): WatchlistTitleFacts? = load(kind, tmdbId)
}

/**
 * [WatchlistTitleFactsSource] over the title pages' own detail reads, as the hubs' extras are. A read that worked is kept for the life of
 * the source; a failed one is not and is asked again.
 */
class SeerrWatchlistTitleFacts(
    private val movies: TitleDetailsRepository,
    private val series: SeriesDetailsRepository,
) : WatchlistTitleFactsSource {
    private val kept = ConcurrentHashMap<Pair<TitleKind, Int>, WatchlistTitleFacts>()

    override suspend fun load(
        kind: TitleKind,
        tmdbId: Int,
    ): WatchlistTitleFacts? {
        kept[kind to tmdbId]?.let { return it }
        return reload(kind, tmdbId)
    }

    override suspend fun reload(
        kind: TitleKind,
        tmdbId: Int,
    ): WatchlistTitleFacts? {
        val key = kind to tmdbId
        val read =
            attempt {
                if (kind == TitleKind.Series) {
                    series.series(tmdbId).let {
                        WatchlistTitleFacts(
                            name = it.name,
                            year = it.firstAirYear,
                            runtimeMinutes = null,
                            seasons = it.seasonCount,
                            voteAverage = it.voteAverage?.toFloat(),
                            posterUrl = it.posterUrl,
                            backdropUrl = it.backdropUrl,
                            overview = it.overview,
                            standard = it.standard,
                            fourK = it.fourK,
                            canRequest = it.canRequest,
                            seasonChoices = it.seasonChoices,
                            partialRequests = it.partialRequests,
                        )
                    }
                } else {
                    movies.movie(tmdbId).let {
                        WatchlistTitleFacts(
                            name = it.title,
                            year = it.year,
                            runtimeMinutes = it.runtimeMinutes,
                            seasons = null,
                            voteAverage = it.voteAverage?.toFloat(),
                            posterUrl = it.posterUrl,
                            backdropUrl = it.backdropUrl,
                            overview = it.overview,
                            standard = it.standard,
                            fourK = it.fourK,
                            canRequest = it.canRequest,
                            seasonChoices = null,
                            partialRequests = true,
                        )
                    }
                }
            }.getOrNull()
        return read?.also { kept[key] = it }
    }
}
