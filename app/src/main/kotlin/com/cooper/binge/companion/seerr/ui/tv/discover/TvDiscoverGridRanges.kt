package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvFilterRangeSpec
import com.binge.designsystem.tv.template.TvRangeStep
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.RATING_SLIDER_MAX
import com.cooper.binge.companion.seerr.discover.grid.RATING_SLIDER_STEPS
import com.cooper.binge.companion.seerr.discover.grid.RUNTIME_SLIDER_MAX_MINUTES
import com.cooper.binge.companion.seerr.discover.grid.VoteSliderStops
import com.cooper.binge.companion.seerr.discover.grid.releaseYearRange
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.certificationCountry
import java.time.LocalDate

/** The words the scales need from resources and the locale, so the specs stay plain functions. */
internal class GridRangeWords(
    val rating: (Float) -> String,
    val date: (LocalDate) -> String,
    val minutes: (Int) -> String,
    val votes: (Int) -> String,
)

/** The scales the pane draws for the filters that have a lower and an upper bound, by category key; every pick applies through [onChange]. */
internal fun gridRanges(
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    today: LocalDate,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
): Map<String, TvFilterRangeSpec> =
    buildMap {
        put(CATEGORY_RELEASE, releaseRange(filters, today, words, onChange))
        put(CATEGORY_RATING, ratingRange(filters, words, onChange))
        put(CATEGORY_RUNTIME, runtimeRange(filters, words, onChange))
        put(CATEGORY_VOTES, votesRange(filters, words, onChange))
        certificationRange(filters, vocabulary, onChange)?.let { put(CATEGORY_CERTIFICATION, it) }
    }

private const val YEAR_LENGTH = 4
private const val MONTHS = 12f
private const val RATING_STEP = RATING_SLIDER_MAX / (RATING_SLIDER_STEPS + 1)
private const val RUNTIME_STEP_MINUTES = 15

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
    steps = (1..RATING_SLIDER_STEPS).map { (it * RATING_STEP).let { rating -> TvRangeStep(rating.toString(), words.rating(rating)) } },
    from = filters.ratingMin?.toString(),
    to = filters.ratingMax?.toString(),
    onChange = { (from, to) -> onChange(filters.copy(ratingMin = from?.toDoubleOrNull(), ratingMax = to?.toDoubleOrNull())) },
    offScaleLabel = { key -> words.rating(key.toFloat()) },
    rank = { key -> key.toFloatOrNull() ?: Float.NEGATIVE_INFINITY },
)

/** The runtime in quarter hours up to the phone slider's last stop, which as an upper bound means no limit and so is "Any". */
private fun runtimeRange(
    filters: DiscoverFilters,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
) = TvFilterRangeSpec(
    steps =
        (RUNTIME_STEP_MINUTES until RUNTIME_SLIDER_MAX_MINUTES step RUNTIME_STEP_MINUTES).map {
            TvRangeStep(it.toString(), words.minutes(it))
        },
    from = filters.runtimeMin?.toString(),
    to = filters.runtimeMax?.toString(),
    onChange = { (from, to) -> onChange(filters.copy(runtimeMin = from?.toIntOrNull(), runtimeMax = to?.toIntOrNull())) },
    offScaleLabel = { key -> words.minutes(key.toIntOrNull() ?: 0) },
    rank = { key -> key.toFloatOrNull() ?: Float.NEGATIVE_INFINITY },
)

/** The vote count at the phone slider's named stops between its ends, which as bounds mean no minimum and no limit. */
private fun votesRange(
    filters: DiscoverFilters,
    words: GridRangeWords,
    onChange: (DiscoverFilters) -> Unit,
) = TvFilterRangeSpec(
    steps = VoteSliderStops.drop(1).dropLast(1).map { TvRangeStep(it.toString(), words.votes(it)) },
    from = filters.voteCountMin?.toString(),
    to = filters.voteCountMax?.toString(),
    onChange = { (from, to) -> onChange(filters.copy(voteCountMin = from?.toIntOrNull(), voteCountMax = to?.toIntOrNull())) },
    offScaleLabel = { key -> words.votes(key.toIntOrNull() ?: 0) },
    rank = { key -> key.toFloatOrNull() ?: Float.NEGATIVE_INFINITY },
)

/**
 * The content ratings of the region the phone's sheet reads, youngest first as the server lists them: the lowest rating is the
 * minimum and the highest the maximum. No scale while the server lists none for the region.
 */
private fun certificationRange(
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    onChange: (DiscoverFilters) -> Unit,
): TvFilterRangeSpec? {
    val country = certificationCountry(filters, vocabulary)
    val ratings = vocabulary.certifications[country].orEmpty()
    if (ratings.isEmpty()) return null
    return TvFilterRangeSpec(
        steps = ratings.map { TvRangeStep(it, it) },
        from = filters.certificationGte,
        to = filters.certificationLte,
        onChange = { (from, to) ->
            onChange(
                filters.copy(
                    certificationCountry = country.takeIf { from != null || to != null },
                    certificationGte = from,
                    certificationLte = to,
                ),
            )
        },
    )
}
