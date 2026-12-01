package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvFilterRangeSpec
import com.binge.designsystem.tv.template.TvRangeStep
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.releaseYearRange
import java.time.LocalDate

/** The words the scales need from resources and the locale, so the specs stay plain functions. */
internal class GridRangeWords(
    val rating: (Float) -> String,
    val date: (LocalDate) -> String,
)

/** The scales the pane draws for the filters that have a lower and an upper bound, by category key; every pick applies through [onChange]. */
internal fun gridRanges(
    filters: DiscoverFilters,
    today: LocalDate,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
): Map<String, TvFilterRangeSpec> =
    mapOf(
        CATEGORY_RELEASE to releaseRange(filters, today, words, onChange),
        CATEGORY_RATING to ratingRange(filters, words, onChange),
    )

private const val YEAR_LENGTH = 4
private const val MONTHS = 12f
private const val RATING_STEP = 0.5f
private const val RATING_STEPS = 19

/**
 * The release window as years: a bound on a whole year's edge is that year, and any other date, such as a preset's, stands off the scale
 * with its own date. The start of a year is its first day and the end of one is its last.
 */
private fun releaseRange(
    filters: DiscoverFilters,
    today: LocalDate,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
) = TvFilterRangeSpec(
    steps = releaseYearRange(today).reversed().map { TvRangeStep(it.toString(), it.toString()) },
    from = filters.releaseFrom?.let { if (it.endsWith("-01-01")) it.take(YEAR_LENGTH) else it },
    to = filters.releaseTo?.let { if (it.endsWith("-12-31")) it.take(YEAR_LENGTH) else it },
    onChange = { (from, to) -> onChange(filters.withReleaseKeys(from, to)) },
    offScaleLabel = { key -> LocalDate.parse(key).let(words.date) },
    rank = ::releaseRank,
)

/** The dates a release range's bounds mean: a year as its first day for the start and its last for the end, any other key as it is. */
internal fun DiscoverFilters.withReleaseKeys(
    from: String?,
    to: String?,
): DiscoverFilters =
    copy(
        releaseFrom = from?.let { if (it.length == YEAR_LENGTH) "$it-01-01" else it },
        releaseTo = to?.let { if (it.length == YEAR_LENGTH) "$it-12-31" else it },
    )

/** Where a release bound sits on the scale: a year as itself, and a date within its year by month, so a date orders among the years. */
private fun releaseRank(key: String): Float {
    val year = key.take(YEAR_LENGTH).toIntOrNull() ?: return Float.NEGATIVE_INFINITY
    val month = key.drop(YEAR_LENGTH + 1).take(2).toIntOrNull() ?: return year.toFloat()
    return year + month / MONTHS
}

/** The rating in half points, as the phone's slider steps it; a bound off the scale, such as a route's 7.3, still orders by its number. */
private fun ratingRange(
    filters: DiscoverFilters,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
) = TvFilterRangeSpec(
    steps = (1..RATING_STEPS).map { (it * RATING_STEP).let { rating -> TvRangeStep(rating.toString(), words.rating(rating)) } },
    from = filters.ratingMin?.toString(),
    to = filters.ratingMax?.toString(),
    onChange = { (from, to) -> onChange(filters.copy(ratingMin = from?.toDoubleOrNull(), ratingMax = to?.toDoubleOrNull())) },
    offScaleLabel = { key -> words.rating(key.toFloat()) },
    rank = { key -> key.toFloatOrNull() ?: Float.NEGATIVE_INFINITY },
)
