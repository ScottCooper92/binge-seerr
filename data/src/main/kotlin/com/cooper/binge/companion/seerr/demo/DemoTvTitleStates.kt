package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrQuotaBucketDto
import com.cooper.binge.companion.seerr.seerr.SeerrQuotaDto

private const val HTTP_BAD_GATEWAY = 502
private const val QUOTA_DAYS = 7
private const val MOVIE_QUOTA_LIMIT = 5
private const val SERIES_QUOTA_LIMIT = 2

/**
 * The demo title whose request the server refuses, so the request sheet's failed send and its Try again can be driven with no server.
 * A placeholder, found by searching its name. Every other state of the title page is on a title the demo already holds.
 */
internal const val DEMO_REFUSED_TMDB_ID = 900_004

/**
 * A show with nothing asked for, to open while viewing as a requester, whose series quota is spent. Any other show would do; this one
 * is named so it can be found.
 */
internal const val DEMO_QUOTA_TMDB_ID = 900_005

/** What the server says when it takes a request and cannot pass it on: a message the sheet shows, with Try again beside it. */
internal val demoRequestRefused = message(HTTP_BAD_GATEWAY, "The request could not be sent to the download client.")

/**
 * The signed-in user's request quota. An administrator has none. A requester has a week's allowance of films and has used it up for
 * shows, so the sheet's spent state is one switch of "View as" away, and a film request still goes through.
 */
internal fun DemoData.quota(): SeerrQuotaDto =
    if (viewer) {
        val filmsUsed = used(movie = true)
        SeerrQuotaDto(
            movie = SeerrQuotaBucketDto(QUOTA_DAYS, MOVIE_QUOTA_LIMIT, filmsUsed, (MOVIE_QUOTA_LIMIT - filmsUsed).coerceAtLeast(0)),
            tv = SeerrQuotaBucketDto(QUOTA_DAYS, SERIES_QUOTA_LIMIT, SERIES_QUOTA_LIMIT, 0),
        )
    } else {
        SeerrQuotaDto()
    }

private fun DemoData.used(movie: Boolean) = requests.count { it.requestedBy == DEMO_USER_ID && it.title.isMovie == movie && !it.is4k }
