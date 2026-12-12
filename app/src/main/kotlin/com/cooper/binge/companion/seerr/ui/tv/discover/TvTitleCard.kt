package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import com.binge.designsystem.component.MediaCardStatus
import com.binge.designsystem.tv.component.TvImageKind
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.sliders.CARD_GENRES
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.discover.title.cardStatus
import com.cooper.binge.companion.seerr.ui.hubs.titleExtrasKey

/** TMDB's genre names by id, for each kind of title, as the cards of a row read them. */
internal typealias GenreNames = Map<TitleKind, Map<Int, String>>

/**
 * A title as a television card has it, whichever row it came from: the hub's, a collection's or a person's. Every row builds its cards
 * through [toHubItem] from one of these, so a field one row fills in and another leaves out is a missing line on the adapter, which
 * [TvTitleCardTest] catches, and not a card that quietly shows less. [role] is a credit's part as the card's role line words it ("as Neil
 * McCauley", or a crew job), the one thing only a person's row has; a person's credit with no part holds it blank, so the row keeps one height.
 */
internal data class TvTitleCard(
    val kind: TitleKind,
    val tmdbId: Int,
    val name: String,
    val year: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val rating: Float?,
    val overview: String?,
    val genres: List<String>,
    val availability: TitleAvailability,
    val role: String? = null,
)

/**
 * The card as the design system's row draws it, with where a request for it stands. Its key names the kind, since a movie and a series can
 * share a TMDB id. A credit's [TvTitleCard.role] is the card's own role line, so neither the meta line nor the synopsis carries it.
 */
internal fun TvTitleCard.toHubItem(
    resources: Resources,
    rating: Float? = this.rating,
): TvHubItem = toHubItem(availability.cardStatus(resources), rating)

/** The same card with its [status] already worked out, for a caller with no resources to word it from. */
internal fun TvTitleCard.toHubItem(
    status: MediaCardStatus?,
    rating: Float? = this.rating,
): TvHubItem =
    TvHubItem(
        key = titleExtrasKey(kind, tmdbId),
        title = name,
        posterUrl = posterUrl,
        rating = rating,
        backdropUrl = backdropUrl,
        genres = genres,
        year = year,
        overview = overview,
        posterKind = if (kind == TitleKind.Series) TvImageKind.TvShow else TvImageKind.Movie,
        status = status,
        role = role,
    )

internal fun HubCard.toTitleCard() = TvTitleCard(kind, tmdbId, name, year, artworkUrl, backdropUrl, rating, overview, genres, availability)

internal fun TitleResult.toTitleCard(genreNames: GenreNames = emptyMap()) =
    TvTitleCard(
        kind = kind,
        tmdbId = tmdbId,
        name = name,
        year = year,
        posterUrl = artworkPath?.toTmdbPosterUrl(),
        backdropUrl = backdropPath?.takeIf { it.isNotBlank() }?.toTmdbBackdropUrl(),
        rating = rating?.toFloat()?.takeIf { it > 0f },
        overview = overview,
        genres = genreIds.namedIn(genreNames[kind]),
        availability = availability,
    )

internal fun PersonCredit.toTitleCard(
    resources: Resources,
    genreNames: GenreNames = emptyMap(),
) = TvTitleCard(
    kind = kind,
    tmdbId = tmdbId,
    name = title,
    year = year,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    rating = rating,
    overview = overview,
    genres = genreIds.namedIn(genreNames[kind]),
    availability = availability,
    role = roleLine(resources),
)

/** A cast credit reads "as <character>" and a crew credit is its job as TMDB words it; one with no part is blank, not null, so the row keeps its height. */
private fun PersonCredit.roleLine(resources: Resources): String =
    when {
        role.isNullOrBlank() -> ""
        crew -> role.orEmpty()
        else -> resources.getString(R.string.tv_person_credit_as, role)
    }

/** The names of the genres [this] holds, in its order, as many as a card has room for; an id the server did not name is left out. */
private fun List<Int>.namedIn(names: Map<Int, String>?): List<String> = mapNotNull { names?.get(it) }.take(CARD_GENRES)
