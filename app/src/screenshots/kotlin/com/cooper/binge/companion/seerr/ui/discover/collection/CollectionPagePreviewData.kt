package com.cooper.binge.companion.seerr.ui.discover.collection

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.collection.CollectionDetails

private const val FIRST_YEAR = 1999
private const val RATING = 8.2
private const val REPEATS = 6

internal fun film(
    index: Int,
    name: String,
    availability: TitleAvailability,
    overview: String? = "A hacker learns what the world is, and what it costs to leave it. ".repeat(2),
) = TitleResult(TitleKind.Movie, index, name, "${FIRST_YEAR + index}", null, null, overview, RATING, availability, null)

/** One film in each state the server can hold it in, then one it does not know. */
internal fun mixedCollection() =
    CollectionDetails(
        id = 1,
        name = "The Matrix Collection",
        overview = "A hacker discovers the world is a simulation. ".repeat(REPEATS),
        backdropUrl = null,
        posterUrl = null,
        parts =
            listOf(
                film(0, "The Matrix", TitleAvailability.Available),
                film(1, "The Matrix Reloaded", TitleAvailability.PartiallyAvailable),
                film(2, "The Matrix Revolutions", TitleAvailability.Processing),
                film(3, "The Matrix Resurrections", TitleAvailability.Pending),
                film(4, "The Matrix Origins", TitleAvailability.None),
            ),
    )

internal fun allAvailableCollection() =
    mixedCollection().let { it.copy(parts = it.parts.map { part -> part.copy(availability = TitleAvailability.Available) }) }

internal fun sparseCollection() =
    CollectionDetails(
        id = 2,
        name = "A Pair",
        overview = null,
        backdropUrl = null,
        posterUrl = null,
        parts =
            listOf(
                film(0, "First", TitleAvailability.None, overview = null),
                film(1, "Second", TitleAvailability.None, overview = null),
            ),
    )

internal fun longCollection() =
    mixedCollection().let {
        it.copy(
            name = "The Extended Special Collector's Edition Trilogy Of Considerable Length",
            parts =
                it.parts.mapIndexed { index, part ->
                    part.copy(name = "The Very Long Title Of Film Number ${index + 1} And Its Subtitle")
                },
        )
    }

internal fun blockedCollection() =
    mixedCollection().let { it.copy(parts = it.parts.map { part -> part.copy(availability = TitleAvailability.Blocklisted) }) }

/** The frames' day, so a film's release is judged the same whenever they are drawn. */
internal val FRAME_TODAY: java.time.LocalDate = java.time.LocalDate.of(2026, 12, 13)

/** The names for the genre ids the films below carry. */
internal val FRAME_GENRES = mapOf(878 to "Science Fiction", 12 to "Adventure", 28 to "Action")

/**
 * Three films out, rated, sharing genres, and a fourth that is not out yet: it shows its date and no rating, and no average counts it.
 * The unreleased one is listed first so the frame shows it above the fold; the page itself lists films by year.
 */
internal fun upcomingCollection() =
    mixedCollection().let { base ->
        base.copy(
            name = "The Matrix Collection",
            parts =
                listOf(
                    film(3, "The Matrix Awakens", TitleAvailability.None).copy(
                        year = "2027",
                        genreIds = listOf(878),
                        rating = 9.1,
                        releaseDate = "2027-03-26",
                    ),
                    film(
                        0,
                        "The Matrix",
                        TitleAvailability.Available,
                    ).copy(genreIds = listOf(878, 28), rating = 8.2, releaseDate = "1999-03-31"),
                    film(
                        1,
                        "The Matrix Reloaded",
                        TitleAvailability.Available,
                    ).copy(genreIds = listOf(878, 12), rating = 7.2, releaseDate = "2003-05-15"),
                    film(
                        2,
                        "The Matrix Revolutions",
                        TitleAvailability.Pending,
                    ).copy(genreIds = listOf(878, 12), rating = 6.7, releaseDate = "2003-11-05"),
                ),
        )
    }
