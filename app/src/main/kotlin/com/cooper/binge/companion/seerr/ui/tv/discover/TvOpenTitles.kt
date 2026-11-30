package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.cooper.binge.companion.seerr.discover.TitleKind

/** A title the television opens a page for. A movie and a series can share a TMDB id, so the kind is part of what names it. */
internal data class TvTitleRef(
    val kind: TitleKind,
    val tmdbId: Int,
) {
    /** The scope and saved-state name of the page, one per title. */
    val key: String get() = "${kind.name}:$tmdbId"
}

private fun parseTvTitleRef(key: String): TvTitleRef? {
    val (kind, id) = key.split(':').takeIf { it.size == 2 } ?: return null
    return TvTitleRef(TitleKind.entries.firstOrNull { it.name == kind } ?: return null, id.toIntOrNull() ?: return null)
}

/** Whether a page exists for [kind]: a person or a collection comes back from search and has none on television yet. */
internal fun TitleKind.hasTvTitlePage(): Boolean = this == TitleKind.Movie || this == TitleKind.Series

/**
 * The title pages open over the shell, oldest first: a page opened from another's More like this stacks on it, and Back closes
 * the top one onto the one below, and the last onto the card that opened it. Saved, so a rotation keeps the pages.
 */
@Stable
internal class TvOpenTitles(
    initial: List<TvTitleRef> = emptyList(),
) {
    private val stack = mutableStateListOf<TvTitleRef>().apply { addAll(initial) }

    /** The page on top, or null with none open. */
    val top: TvTitleRef? get() = stack.lastOrNull()

    /** A page is open under the top one, which Back then shows instead of closing the layer. */
    val hasBelow: Boolean get() = stack.size > 1

    fun open(title: TvTitleRef) {
        if (title.kind.hasTvTitlePage() && title != top) stack.add(title)
    }

    /** Closes the top page; false where none was open. */
    fun closeTop(): Boolean = stack.isNotEmpty() && stack.removeAt(stack.lastIndex).let { true }

    /** Closes the top page, or runs [otherwise] where none is open. */
    inline fun closeTopOr(otherwise: () -> Unit) {
        if (!closeTop()) otherwise()
    }

    fun clear() = stack.clear()

    companion object {
        val Saver =
            listSaver<TvOpenTitles, String>(
                save = { open -> open.stack.map { it.key } },
                restore = { saved -> TvOpenTitles(saved.mapNotNull(::parseTvTitleRef)) },
            )
    }
}

@Composable
internal fun rememberTvOpenTitles(): TvOpenTitles = rememberSaveable(saver = TvOpenTitles.Saver) { TvOpenTitles() }
