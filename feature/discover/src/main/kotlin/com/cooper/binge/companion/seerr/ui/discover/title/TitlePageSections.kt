package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.MediaCard
import com.binge.designsystem.component.MediaCarousel
import com.binge.designsystem.formatRuntime
import com.binge.designsystem.template.readingInset
import com.binge.designsystem.theme.BingeSentiment
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.MovieDetails
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.discover.request.joinMeta
import com.binge.designsystem.R as DesR

/** The line under the title in the request sheet: release year and runtime, whichever the server gave. */
@Composable
fun MovieDetails.requestMeta(): String? = requestMeta(year, runtimeMinutes)

/** The same line from a film's [year] and [runtimeMinutes], for a caller that holds them without the whole film. */
@Composable
fun requestMeta(
    year: String?,
    runtimeMinutes: Int?,
): String? {
    val runtime = runtimeMinutes?.let { formatRuntime(it) }
    return joinMeta(listOf(year, runtime), stringResource(R.string.request_sheet_meta_separator))
}

@Composable
fun TitleRow(
    title: String,
    titles: List<TitleResult>,
    onOpen: (TitleResult) -> Unit,
    onSeeAll: (() -> Unit)? = null,
) {
    if (titles.isEmpty()) return
    MediaCarousel(
        title = title,
        items = titles,
        itemKey = { it.kind.name + it.tmdbId },
        onMoreClick = onSeeAll,
        horizontalPadding = readingInset(),
    ) { _, item ->
        MediaCard(
            posterUrl = item.artworkPath?.let { it.toTmdbPosterUrl() },
            title = item.name,
            rating = item.rating?.toFloat(),
            onClick = { onOpen(item) },
            modifier = Modifier.width(dimensionResource(DesR.dimen.card_width)),
            status = item.availability.cardStatus(LocalResources.current),
        )
    }
}

@Composable
fun TitleAvailability.label(): Pair<String, BingeSentiment>? = statusStyle()?.let { stringResource(it.label) to it.sentiment }
