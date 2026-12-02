package com.cooper.binge.companion.seerr.ui.tv.requests

/**
 * A page of the title's request sheet that belongs to one request: its own page ([step] null), or the Edit, Mark as or Report page it
 * opens over it. The stack names its pages by string and opens none twice, so each carries the request's id.
 */
internal data class TvRequestPageName(
    val requestId: Int,
    val step: DetailSheet? = null,
) {
    val name: String get() = PREFIX + requestId + step?.let { SEPARATOR + it.name }.orEmpty()

    companion object {
        private const val PREFIX = "request-"
        private const val SEPARATOR = "-"

        /** The page [name] names, or null where it is not one of a request's. */
        fun parse(name: String): TvRequestPageName? {
            if (!name.startsWith(PREFIX)) return null
            val parts = name.removePrefix(PREFIX).split(SEPARATOR, limit = 2)
            val id = parts.first().toIntOrNull() ?: return null
            val step = parts.getOrNull(1)?.let { label -> DetailSheet.entries.firstOrNull { it.name == label } ?: return null }
            return TvRequestPageName(id, step)
        }
    }
}
