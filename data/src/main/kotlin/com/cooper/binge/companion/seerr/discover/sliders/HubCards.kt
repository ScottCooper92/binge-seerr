package com.cooper.binge.companion.seerr.discover.sliders

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.cardAvailability
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SEERR_MEDIA_TYPE_MOVIE
import com.cooper.binge.companion.seerr.seerr.SEERR_MEDIA_TYPE_TV
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** One poster on a hub row. [artworkUrl] is a full URL, since a card from the media table is hydrated to one. */
data class HubCard(
    val kind: TitleKind,
    val tmdbId: Int,
    val name: String,
    val year: String?,
    val artworkUrl: String?,
    val availability: TitleAvailability,
    /** The title's page on the server, where it opens when Binge is not there to take it. */
    val webUrl: String,
    /** The title's TMDB score, or null where it has none: an unrated title shows no chip rather than "0.0". */
    val rating: Float? = null,
    /** The synopsis the list gave, or null where it gave none (a row hydrated from the media table has none). */
    val overview: String? = null,
    /** A 16:9 still, a full URL, or null where the list gave none; a television row draws it under a focused card. */
    val backdropUrl: String? = null,
    /** Up to [CARD_GENRES] genre names in the device's language; empty where the list gave none or the server cannot name them. */
    val genres: List<String> = emptyList(),
)

/** Most genres a card carries, as many as a hub's meta line has room for. */
internal const val CARD_GENRES = 3

fun TitleResult.toCard(
    serverUrl: String,
    genreNames: Map<Int, String> = emptyMap(),
): HubCard =
    HubCard(
        kind,
        tmdbId,
        name,
        year,
        artworkPath?.toTmdbPosterUrl(),
        availability,
        hubWebUrl(serverUrl, kind, tmdbId),
        rating?.toFloat()?.takeIf { it > 0f },
        overview?.takeIf { it.isNotBlank() },
        backdropPath?.takeIf { it.isNotBlank() }?.toTmdbBackdropUrl(),
        genreIds.mapNotNull { id -> genreNames[id] }.take(CARD_GENRES),
    )

internal fun hubWebUrl(
    serverUrl: String,
    kind: TitleKind,
    tmdbId: Int,
): String = serverUrl + (if (kind == TitleKind.Series) "tv/" else "movie/") + tmdbId

/** The server's media list and request list, as the two rows that are not a title list read them. */
interface HubMediaSource {
    /** The server's address with its trailing slash, for a title's link on it. */
    suspend fun serverUrl(): String

    /** The newest titles in the library, both kinds, newest first. */
    suspend fun recentlyAdded(): List<SeerrRequestMediaDto>

    /** The titles of the newest requests, both kinds, newest first. */
    suspend fun recentRequests(): List<SeerrRequestMediaDto>

    /** The name, year and poster of a title, or null where the lookup failed. */
    suspend fun hydrate(
        mediaType: String,
        tmdbId: Int,
    ): HydratedTitle?
}

/** One page of a row's cards, and whether the row's list goes on past it. */
data class HubCardPage(
    val cards: List<HubCard>,
    val hasMore: Boolean,
)

/**
 * Whether a row's list goes on in place. It has a list to page (a source) and no grid to open ([seeAll]), so its titles past the first page
 * are reached only by paging; a row with a grid keeps its few titles and ends in See all, and the rest is the grid's.
 */
fun HubRow.pagesInPlace(): Boolean = toSource() != null && seeAll() == null

/** Loads the cards of one [HubRow]. A row that is not a list of cards (a tile row) has no cards here. */
class HubCardLoader(
    private val titles: TitleListRepository,
    private val media: HubMediaSource,
) {
    private val genres = ConcurrentHashMap<Pair<TitleKind, String>, Map<Int, String>>()

    /**
     * Page [page] of a row's list as cards, of the hub's own kind, or null for a row with no list or one the server cannot serve. The
     * whole page is kept, not the few a row shows at rest: a row that pages in place must not skip the titles after them.
     */
    suspend fun loadPage(
        row: HubRow,
        page: Int,
    ): HubCardPage? {
        val tab = row.cardTab() ?: return null
        val source = row.toSource()?.takeIf { titles.supports(it) } ?: return null
        val loaded = titles.load(source, page)
        val serverUrl = media.serverUrl()
        val names = genreNames(tab.titleKind())
        val cards = loaded.results.filter { it.kind == tab.titleKind() }.map { it.toCard(serverUrl, names) }
        return HubCardPage(cards, hasMore = page < loaded.totalPages)
    }

    suspend fun load(row: HubRow): List<HubCard> {
        val tab = row.cardTab() ?: return emptyList()
        val source = row.toSource()
        return when {
            row.pagesInPlace() -> loadPage(row, 1)?.cards.orEmpty()
            source != null ->
                if (titles.supports(source)) {
                    val serverUrl = media.serverUrl()
                    val names = genreNames(tab.titleKind())
                    titles
                        .load(source, 1)
                        .results
                        .forHub(tab)
                        .map { it.toCard(serverUrl, names) }
                } else {
                    emptyList()
                }
            row is HubRow.RecentlyAdded -> hydrated(media.recentlyAdded(), tab)
            row is HubRow.RecentRequests -> hydrated(media.recentRequests(), tab)
            else -> emptyList()
        }
    }

    /**
     * The genre names for a kind, read once per kind and language and kept, since a hub's rows all ask for the same ones. A server that
     * cannot name genres leaves the cards without a genre line, and is asked again by the next row.
     */
    private suspend fun genreNames(kind: TitleKind): Map<Int, String> {
        val key = kind to Locale.getDefault().toLanguageTag()
        genres[key]?.let { return it }
        return attempt { titles.genreNames(kind) }.getOrDefault(emptyMap()).also { if (it.isNotEmpty()) genres[key] = it }
    }

    private suspend fun hydrated(
        refs: List<SeerrRequestMediaDto>,
        tab: HubTab,
    ): List<HubCard> {
        val type = if (tab == HubTab.Movies) SEERR_MEDIA_TYPE_MOVIE else SEERR_MEDIA_TYPE_TV
        val serverUrl = media.serverUrl()
        val own = refs.filter { it.mediaType == type }.distinctBy { it.tmdbId }.take(HUB_ROW_CARDS)
        return coroutineScope {
            own
                .map { ref -> async { media.hydrate(type, ref.tmdbId)?.let { ref.toCard(tab, it, serverUrl) } } }
                .awaitAll()
                .filterNotNull()
        }
    }
}

private fun SeerrRequestMediaDto.toCard(
    tab: HubTab,
    title: HydratedTitle,
    serverUrl: String,
): HubCard? =
    title.title?.let {
        HubCard(
            tab.titleKind(),
            tmdbId,
            it,
            title.year,
            title.posterUrl,
            cardAvailability(status, status4k),
            hubWebUrl(serverUrl, tab.titleKind(), tmdbId),
        )
    }

private fun HubRow.cardTab(): HubTab? =
    when (this) {
        is HubRow.Mixed -> tab
        is HubRow.Popular -> tab
        is HubRow.Upcoming -> tab
        is HubRow.Genre -> tab
        is HubRow.Keywords -> tab
        is HubRow.Streaming -> tab
        is HubRow.Studio -> HubTab.Movies
        is HubRow.Network -> HubTab.Series
        is HubRow.Genres, is HubRow.Studios, is HubRow.Networks -> null
    }
