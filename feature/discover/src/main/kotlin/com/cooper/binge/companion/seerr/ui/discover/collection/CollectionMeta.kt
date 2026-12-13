package com.cooper.binge.companion.seerr.ui.discover.collection

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.discover.TitleResult
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val MOST_SHARED_GENRES = 2
private const val FEWEST_RATED_FOR_AVERAGE = 2
private const val ISO_DATE_LENGTH = 10
private const val SEPARATOR = " \u00b7 "
private const val RANGE_DASH = "\u2013"
private const val STAR = "\u2605 "

/** A film's release date, or null where the server gave none or gave one this cannot read. */
fun TitleResult.releasedOn(): LocalDate? = releaseDate?.let { attempt { LocalDate.parse(it.take(ISO_DATE_LENGTH)) }.getOrNull() }

/** Whether the film is out as of [today]. A film with no date is taken as out, as the page showed it before. */
fun TitleResult.isReleased(today: LocalDate): Boolean = releasedOn()?.let { !it.isAfter(today) } ?: true

/** The years the films cover: one year where they share it, a range otherwise, and null where none has a year. */
fun List<TitleResult>.yearsCovered(): String? {
    val years = mapNotNull { it.year?.toIntOrNull() }
    val first = years.minOrNull() ?: return null
    val last = years.max()
    return if (first == last) "$first" else "$first$RANGE_DASH$last"
}

/**
 * The genres most of the films share, at most two, named from [names]. A genre [names] cannot name is left out, and the line is null where
 * none is named. Ties keep the order the films first gave them in.
 */
fun List<TitleResult>.sharedGenres(names: Map<Int, String>): String? {
    val counts = LinkedHashMap<Int, Int>()
    forEach { part -> part.genreIds.distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 } }
    return counts.entries
        .filter { it.key in names }
        .sortedByDescending { it.value }
        .take(MOST_SHARED_GENRES)
        .joinToString(", ") { names.getValue(it.key) }
        .takeIf { it.isNotEmpty() }
}

/** The average rating of the films that are out and have one, to one decimal; null when fewer than two films have a rating to average. */
fun List<TitleResult>.averageRating(
    today: LocalDate,
    locale: Locale,
): String? {
    val ratings = filter { it.isReleased(today) }.mapNotNull { it.rating }
    if (ratings.size < FEWEST_RATED_FOR_AVERAGE) return null
    val format =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
    return STAR + format.format(ratings.average())
}

/** [films], then whatever of the years, genres and average the films give, then [toRequest] where there is one, joined by a dot. */
fun CollectionMetaParts.line(): String = listOfNotNull(films, years, genres, rating, toRequest).joinToString(SEPARATOR)

class CollectionMetaParts(
    val films: String,
    val years: String?,
    val genres: String?,
    val rating: String?,
    val toRequest: String?,
)

/** A film not out yet as its row says it: the full date in the user's language, where the film has a date after [today]; null otherwise. */
fun TitleResult.upcomingDate(
    today: LocalDate,
    locale: Locale,
): String? =
    releasedOn()
        ?.takeIf { it.isAfter(today) }
        ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
