package com.cooper.binge.companion.seerr.seerr

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.data.TitleDao
import com.cooper.binge.companion.seerr.data.TitleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale

private const val MAX_ENTRIES = 200
private const val MAX_PERSISTED = 2_000
private const val MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000
private const val FRESH_MILLIS = 24L * 60 * 60 * 1000
private const val MAX_REFRESHES = 3

/** The display fields a request or issue row needs that its payload does not carry. */
data class HydratedTitle(
    val title: String?,
    val posterUrl: String?,
    val year: String?,
    val backdropUrl: String? = null,
    val overview: String? = null,
    val certification: String? = null,
    val rating: Float? = null,
    val genre: String? = null,
)

/** What a row shows of a title lookup. A request row, an issue row and the request page all read it here, so they cannot drift. */
fun SeerrMediaDetailsDto.toHydratedTitle(): HydratedTitle =
    HydratedTitle(
        displayTitle,
        posterPath?.toTmdbPosterUrl(),
        year,
        backdropPath?.toTmdbBackdropUrl(),
        overview,
        certification(Locale.getDefault().country),
        rating,
        primaryGenre,
    )

/** A lookup and when it was stored, which is what says whether it is served as it is or read again behind the answer. */
private class Stored(
    val title: HydratedTitle,
    val storedAtMillis: Long,
)

/**
 * A title lookup per row, remembered in memory and in [TitleDao] (30 days, the table capped), so a list does not re-fetch what it
 * has shown. Only successes are kept. A title stored over a day ago is still returned at once and is read again behind the answer
 * on [scope], once per title and a few at once, so a language changed elsewhere reaches it (#3306); [clear] voids reads in flight.
 */
class TitleCache
    internal constructor(
        private val dao: TitleDao,
        private val now: () -> Long,
        private val scope: CoroutineScope?,
    ) {
        constructor(dao: TitleDao, scope: CoroutineScope) : this(dao, System::currentTimeMillis, scope)

        /** A cache that never reads behind an answer, for a screen or test that has no scope of its own to lend. */
        constructor(dao: TitleDao) : this(dao, System::currentTimeMillis, null)

        private val lock = Mutex()
        private val entries = LinkedHashMap<Pair<String, Int>, Stored>(MAX_ENTRIES, 0.75f, true)
        private val reading = HashMap<Pair<String, Int>, Int>()
        private val permits = Semaphore(MAX_REFRESHES)
        private var generation = 0
        private var pruned = false

        suspend fun get(
            api: SeerrApi,
            mediaType: String,
            tmdbId: Int,
        ): HydratedTitle? {
            val key = mediaType to tmdbId
            val known =
                lock.withLock { entries[key] }?.takeIf { it.isUsable() }
                    ?: persisted(mediaType, tmdbId)?.also { remember(key, it) }
            if (known != null) {
                if (known.isStale()) refreshBehind(api, key)
                return known.title
            }
            val started = lock.withLock { generation }
            return fetch(api, mediaType, tmdbId)?.also { stored(key, it, started) }
        }

        private fun Stored.isUsable() = now() - storedAtMillis < MAX_AGE_MILLIS

        private fun Stored.isStale() = now() - storedAtMillis >= FRESH_MILLIS

        private suspend fun refreshBehind(
            api: SeerrApi,
            key: Pair<String, Int>,
        ) {
            val launcher = scope ?: return
            val started =
                lock.withLock {
                    if (key in reading) {
                        null
                    } else {
                        generation.also { reading[key] = it }
                    }
                } ?: return
            launcher.launch {
                try {
                    permits.withPermit {
                        fetch(api, key.first, key.second)?.let { stored(key, it, started) }
                    }
                } finally {
                    withContext(NonCancellable) { lock.withLock { reading.remove(key, started) } }
                }
            }
        }

        private suspend fun fetch(
            api: SeerrApi,
            mediaType: String,
            tmdbId: Int,
        ): HydratedTitle? {
            val details =
                attempt {
                    if (mediaType == SEERR_MEDIA_TYPE_MOVIE) api.movieDetails(tmdbId) else api.tvDetails(tmdbId)
                }.getOrNull() ?: return null
            return details.toHydratedTitle()
        }

        suspend fun clear() {
            lock.withLock {
                generation++
                entries.clear()
            }
            attempt { dao.clear() }
        }

        /** Keeps a read that began in [started]'s generation, unless a [clear] came between, which a title in the old language must not survive. */
        private suspend fun stored(
            key: Pair<String, Int>,
            hydrated: HydratedTitle,
            started: Int,
        ) {
            val at = now()
            val keep = lock.withLock { (generation == started).also { if (it) put(key, Stored(hydrated, at)) } }
            if (keep) persist(key.first, key.second, hydrated, at, started)
        }

        private suspend fun remember(
            key: Pair<String, Int>,
            stored: Stored,
        ) = lock.withLock { put(key, stored) }

        private fun put(
            key: Pair<String, Int>,
            stored: Stored,
        ) {
            entries[key] = stored
            while (entries.size > MAX_ENTRIES) entries.remove(entries.keys.first())
        }

        private suspend fun persisted(
            mediaType: String,
            tmdbId: Int,
        ): Stored? =
            attempt { dao.find(mediaType, tmdbId, now() - MAX_AGE_MILLIS) }
                .getOrNull()
                ?.let {
                    Stored(
                        HydratedTitle(it.title, it.posterUrl, it.year, it.backdropUrl, it.overview, it.certification, it.rating, it.genre),
                        it.fetchedAtMillis,
                    )
                }

        private suspend fun persist(
            mediaType: String,
            tmdbId: Int,
            hydrated: HydratedTitle,
            at: Long,
            started: Int,
        ) {
            val first = lock.withLock { !pruned.also { pruned = true } }
            attempt {
                if (first) {
                    dao.deleteOlderThan(now() - MAX_AGE_MILLIS)
                    dao.trimTo(MAX_PERSISTED)
                }
                lock.withLock {
                    // A clear that came since the read began has emptied the table; the old answer must not go back into it.
                    if (generation == started) {
                        dao.upsert(
                            TitleEntity(
                                mediaType,
                                tmdbId,
                                hydrated.title,
                                hydrated.posterUrl,
                                hydrated.year,
                                at,
                                hydrated.backdropUrl,
                                hydrated.overview,
                                hydrated.certification,
                                hydrated.rating,
                                hydrated.genre,
                            ),
                        )
                    }
                }
            }
        }
    }
