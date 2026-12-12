package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.template.TvDetailTitle
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.person.PersonCredit

internal const val PREVIEW_PERSON_NAME = "Alex Sample"
internal const val PREVIEW_PERSON_FIRST_MOVIE_ID = 101
private const val PREVIEW_MOVIES = 5
private const val PREVIEW_SHOWS = 3
private const val PREVIEW_SHOW_FIRST_ID = 201
private const val PREVIEW_BIOGRAPHY =
    "A made-up person, with nothing real behind them. They have appeared in a handful of the demo's titles, and the page keeps " +
        "as much of this as fits the band."

/** The facts of a person the server told us a lot about. */
private val PREVIEW_FACTS =
    listOf(
        TvInfoGroup("Born", "March 3, 1980"),
        TvInfoGroup("From", "Springfield, USA"),
        TvInfoGroup("Gender", "Female"),
        TvInfoGroup("Popularity", "12.4"),
    )

/**
 * A person as the page draws them: with every field, or with the portrait, the backdrop, the biography or the facts each left out. A backdrop takes the portrait's place, and neither shows while the credits load, as the page does. [withBiography] false
 * leaves the biography empty, and [bare] a person the server knows only by name.
 */
internal fun previewPersonView(
    withPortrait: Boolean = true,
    withBiography: Boolean = true,
    bare: Boolean = false,
    withBackdrop: Boolean = true,
    credits: TvPersonCredits = TvPersonCredits.Ready(previewPersonCredits(), previewGenreNames()),
) = TvPersonView(
    detail =
        TvDetailTitle(
            title = PREVIEW_PERSON_NAME,
            logoUrl = null,
            backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop.jpg".takeIf { withBackdrop && !bare && credits is TvPersonCredits.Ready },
            overview = PREVIEW_BIOGRAPHY.takeIf { withBiography && !bare }.orEmpty(),
            genres = listOf("Acting").takeIf { !bare }.orEmpty(),
            facts = listOf("Springfield, USA").takeIf { !bare }.orEmpty(),
            rating = null,
            certification = null,
            portraitUrl =
                "${PREVIEW_ARTWORK_HOST}portrait.jpg".takeIf {
                    withPortrait && !(withBackdrop && !bare) && credits !is TvPersonCredits.Loading
                },
        ),
    info = PREVIEW_FACTS.takeIf { !bare }.orEmpty(),
    credits = credits,
)

/** A person's credits: films, then shows. */
internal fun previewPersonCredits(
    movies: Int = PREVIEW_MOVIES,
    shows: Int = PREVIEW_SHOWS,
): List<PersonCredit> =
    List(movies) { previewCredit(TitleKind.Movie, PREVIEW_PERSON_FIRST_MOVIE_ID + it) } +
        List(shows) { previewCredit(TitleKind.Series, PREVIEW_SHOW_FIRST_ID + it) }

internal fun previewCredit(
    kind: TitleKind,
    id: Int,
) = PersonCredit(
    kind,
    id,
    "Title $id",
    7.2f,
    null,
    "The Hero",
    TitleAvailability.None,
    backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop-$id.jpg",
    year = "2021",
    overview = PREVIEW_TITLE_OVERVIEW,
    genreIds = PREVIEW_GENRE_IDS,
)

/** The synopsis the preview titles of a card row carry, as long as a real one so the card's three lines fill. */
internal const val PREVIEW_TITLE_OVERVIEW =
    "A washed-up bounty hunter takes one last job, and then another, and the films follow what the jobs take from him."

/** The genres the preview titles of a card row carry. */
internal val PREVIEW_GENRE_IDS = listOf(28, 18)

/** The names of [PREVIEW_GENRE_IDS], for both kinds of title. */
internal fun previewGenreNames(): GenreNames = TitleKind.entries.associateWith { mapOf(28 to "Action", 18 to "Drama") }
