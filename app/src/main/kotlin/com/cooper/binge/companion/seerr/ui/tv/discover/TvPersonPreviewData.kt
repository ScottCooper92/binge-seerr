package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvPersonPageState
import com.binge.designsystem.tv.template.TvPersonProfile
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

/** A person as the page draws them, with every field or with the portrait and the biography each left out. */
internal fun previewPersonProfile(
    withPortrait: Boolean = true,
    withBiography: Boolean = true,
) = TvPersonProfile(
    name = PREVIEW_PERSON_NAME,
    portraitUrl = "https://preview.invalid/portrait.jpg".takeIf { withPortrait },
    knownFor = "Acting",
    biography = PREVIEW_BIOGRAPHY.takeIf { withBiography },
)

/** A person's credits as a row of films and a row of shows. */
internal fun previewPersonCredits(): List<TvHubRow<TvHubItem>> =
    listOf(
        TvHubRow("movies", "Movies", previewCredits(TitleKind.Movie, PREVIEW_PERSON_FIRST_MOVIE_ID, PREVIEW_MOVIES), loops = false),
        TvHubRow("series", "TV shows", previewCredits(TitleKind.Series, PREVIEW_SHOW_FIRST_ID, PREVIEW_SHOWS), loops = false),
    )

private fun previewCredits(
    kind: TitleKind,
    firstId: Int,
    count: Int,
) = List(count) { previewCredit(kind, firstId + it).toHubItem() }

internal fun previewCredit(
    kind: TitleKind,
    id: Int,
) = PersonCredit(kind, id, "Title $id", 7.2f, null, "The Hero", TitleAvailability.None)

/** The ready page, with the credits under it. */
internal fun previewPersonReady(
    withPortrait: Boolean = true,
    withBiography: Boolean = true,
    credits: List<TvHubRow<TvHubItem>> = previewPersonCredits(),
) = TvPersonPageState.Ready(
    profile = previewPersonProfile(withPortrait, withBiography),
    credits = credits,
    noCreditsMessage = "No titles are listed for this person.",
)
