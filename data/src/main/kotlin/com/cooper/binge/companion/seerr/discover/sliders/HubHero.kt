package com.cooper.binge.companion.seerr.discover.sliders

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** Most pages the hero carousel has. */
internal const val HERO_PAGES = 5

/** One page of a hub's hero carousel: a title with a backdrop, as the trending list ranks it. */
data class HubHero(
    val kind: TitleKind,
    val tmdbId: Int,
    val name: String,
    val backdropUrl: String,
    val year: String?,
    val availability: TitleAvailability,
    val webUrl: String,
    /** Up to a few genre names, in the device's language; empty where the server could not name them. */
    val genres: List<String> = emptyList(),
    /** The title's place in the trending list for the hub's kind, 1 for the top. */
    val rank: Int? = null,
    /** The title's vote average, as a poster card shows it; null where the server has none or it is zero. */
    val rating: Float? = null,
    /** The title's Rotten Tomatoes and IMDb scores; null until they arrive, and where the server has none. */
    val ratings: TitleRatings? = null,
)

/** Where a hero title's review scores come from: the same ones the title page shows. A title with none reads as null. */
fun interface HubScoreSource {
    suspend fun ratings(
        kind: TitleKind,
        tmdbId: Int,
    ): TitleRatings?
}

/** A hub with no score source: its heroes show no scores. */
private val NoScores = HubScoreSource { _, _ -> null }

/**
 * The first titles of the server's trending list that are the hub's own kind and have a backdrop, at most [HERO_PAGES]. It
 * reads the list itself, so the Trending slider can be off. A server without the list, or an empty answer, is no hero.
 */
class HubHeroLoader(
    private val titles: TitleListRepository,
    private val media: HubMediaSource,
    private val scores: HubScoreSource = NoScores,
    private val genres: GenreNameSource = GenreNameSource(titles),
) {
    /**
     * [heroes] with their review scores, each read on its own so a title the server cannot score, or a read that fails, leaves only
     * that title without. A read that is not back within [waitMs] is left out too: the caller shows the hero then, and its copy does not
     * move for a score that comes later.
     */
    suspend fun withScores(
        heroes: List<HubHero>,
        waitMs: Long = Long.MAX_VALUE,
    ): List<HubHero> =
        coroutineScope {
            heroes
                .map { hero ->
                    async {
                        hero.copy(ratings = withTimeoutOrNull(waitMs) { attempt { scores.ratings(hero.kind, hero.tmdbId) }.getOrNull() })
                    }
                }.awaitAll()
        }

    /** Whether the server has the trending list at all, so a hub knows before it loads whether it has a hero. */
    suspend fun supported(): Boolean = titles.supports(TitleSource.Trending)

    suspend fun load(tab: HubTab): List<HubHero> {
        if (!supported()) return emptyList()
        val serverUrl = media.serverUrl()
        val kind = tab.titleKind()
        val ranked = titles.load(TitleSource.Trending, 1).results.filter { it.kind == kind }
        // A server that cannot name genres still gets a hero: the line is just left off.
        val names = genres.namesOrEmpty(kind)
        return ranked
            .mapIndexedNotNull { index, result -> result.toHero(serverUrl, names, rank = index + 1) }
            .take(HERO_PAGES)
    }
}

private fun TitleResult.toHero(
    serverUrl: String,
    genreNames: Map<Int, String>,
    rank: Int,
): HubHero? =
    backdropPath?.takeIf { it.isNotBlank() }?.let {
        HubHero(
            kind,
            tmdbId,
            name,
            it.toTmdbBackdropUrl(),
            year,
            availability,
            hubWebUrl(serverUrl, kind, tmdbId),
            genreIds.mapNotNull { id -> genreNames[id] },
            rank,
            rating?.toFloat()?.takeIf { rating -> rating > 0f },
        )
    }

/** The card a tap on a hero page hands to the same opener a poster card uses. */
fun HubHero.toCard(): HubCard = HubCard(kind, tmdbId, name, year, null, availability, webUrl)
