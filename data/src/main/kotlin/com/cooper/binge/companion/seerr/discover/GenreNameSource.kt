package com.cooper.binge.companion.seerr.discover

import com.binge.companion.sdk.attempt
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * TMDB's genre names by id, read once per kind and language and shared by every screen that names genres (the hubs, title search, the
 * television collection and person pages, and the filter lists). An empty answer or a failed read is never kept, so a server that
 * could not name genres is asked again on the next use.
 */
class GenreNameSource(
    private val titles: TitleListRepository,
    private val language: () -> String = { Locale.getDefault().toLanguageTag() },
) {
    private val kept = ConcurrentHashMap<Pair<TitleKind, String>, Map<Int, String>>()

    /** The names for [kind], from the kept answer or a fresh read. A failed read throws, and an empty one is returned and not kept. */
    suspend fun names(kind: TitleKind): Map<Int, String> {
        val key = kind to language()
        kept[key]?.let { return it }
        return titles.genreNames(kind).also { if (it.isNotEmpty()) kept[key] = it }
    }

    /** Forgets every kept answer, for when the connected server changes: another server can name genres differently. */
    fun clear() = kept.clear()

    /** [names], or an empty map where the read failed, for a screen that leaves the genre line off instead of failing. */
    suspend fun namesOrEmpty(kind: TitleKind): Map<Int, String> = attempt { names(kind) }.getOrDefault(emptyMap())

    /** A movie's genres and a series' share a name where they share an id, so one map names both. */
    suspend fun allNamesOrEmpty(): Map<Int, String> = namesOrEmpty(TitleKind.Movie) + namesOrEmpty(TitleKind.Series)
}
