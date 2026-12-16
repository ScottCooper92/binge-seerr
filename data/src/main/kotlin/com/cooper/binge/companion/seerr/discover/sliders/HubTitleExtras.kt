package com.cooper.binge.companion.seerr.discover.sliders

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import java.util.concurrent.ConcurrentHashMap

/**
 * What a television hub shows of a title once it is focused, which its list does not carry: the synopsis, how long it runs (a film's
 * minutes, a show's seasons) and its age rating. The server has no title logo, so there is none here.
 */
data class HubTitleExtras(
    val overview: String?,
    val year: String?,
    val runtimeMinutes: Int?,
    val seasons: Int?,
    val certification: String?,
    /** The line under a title's name, which a hub's hero draws; null where the server has none. */
    val tagline: String? = null,
    /** The title page's own rating, which a hub draws once it has read it, so a title shows one value; null where the page has none. */
    val voteAverage: Float? = null,
    /** The title's own backdrop, which a card from a list that has none draws once it is open; null where the server has none. */
    val backdropUrl: String? = null,
    /** The title's genre names, for a card whose list named none. */
    val genres: List<String> = emptyList(),
)

/** Reads a title's [HubTitleExtras]; null where the read failed, so the caller keeps what its list gave it. */
fun interface HubTitleExtrasSource {
    suspend fun load(
        kind: TitleKind,
        tmdbId: Int,
    ): HubTitleExtras?

    /** Drops what was kept, for when the language the server answers in changed; a source that keeps nothing has nothing to drop. */
    fun forget() {}
}

/**
 * [HubTitleExtrasSource] over the title pages' own detail reads, so a hub and a title page agree. A read that worked is kept, so a title
 * focused again is not fetched twice; a failed read is not kept and is asked again. What is kept is in the language the account had when
 * it was read, so [forget] drops it when that changes (#3225): a loader kept for a screen's life outlives a change made in the settings.
 */
class SeerrHubTitleExtras(
    private val movies: TitleDetailsRepository,
    private val series: SeriesDetailsRepository,
) : HubTitleExtrasSource {
    private val kept = ConcurrentHashMap<Pair<TitleKind, Int>, HubTitleExtras>()

    override fun forget() = kept.clear()

    override suspend fun load(
        kind: TitleKind,
        tmdbId: Int,
    ): HubTitleExtras? {
        val key = kind to tmdbId
        kept[key]?.let { return it }
        val read =
            attempt {
                when (kind) {
                    TitleKind.Series ->
                        series.series(tmdbId).let {
                            HubTitleExtras(
                                it.overview,
                                it.firstAirYear,
                                null,
                                it.seasonCount,
                                it.certification,
                                it.tagline,
                                it.voteAverage?.toFloat(),
                                it.backdropUrl,
                                it.genres,
                            )
                        }
                    else ->
                        movies.movie(tmdbId).let {
                            HubTitleExtras(
                                it.overview,
                                it.year,
                                it.runtimeMinutes,
                                null,
                                it.certification,
                                it.tagline,
                                it.voteAverage?.toFloat(),
                                it.backdropUrl,
                                it.genres,
                            )
                        }
                }
            }.getOrNull()
        return read?.also { kept[key] = it }
    }
}
