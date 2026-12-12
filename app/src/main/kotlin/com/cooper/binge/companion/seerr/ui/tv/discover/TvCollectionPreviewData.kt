package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvCollectionDetail
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.binge.designsystem.tv.template.TvHubItem

internal const val PREVIEW_COLLECTION_NAME = "The Hero Collection"
private const val PREVIEW_PARTS = 4
private const val PREVIEW_OVERVIEW =
    "A washed-up bounty hunter takes one last job, and then another, and the films follow what the jobs take from him, " +
        "one release after the next."

/** The films of a collection as cards, in release order. */
internal fun previewCollectionParts(): List<TvHubItem> =
    List(PREVIEW_PARTS) {
        previewSimilar(PREVIEW_COLLECTION_FIRST_ID + it)
            .copy(overview = PREVIEW_TITLE_OVERVIEW, genreIds = PREVIEW_GENRE_IDS)
            .toTitleCard(previewGenreNames())
            .toHubItem(status = null)
    }

/** A collection as the page draws it, with every field or with the backdrop, the poster and the overview each left out. */
internal fun previewCollectionReady(
    withBackdrop: Boolean = true,
    withPoster: Boolean = true,
    withOverview: Boolean = true,
    parts: List<TvHubItem> = previewCollectionParts(),
) = TvCollectionPageState.Ready(
    collection =
        TvCollectionDetail(
            name = PREVIEW_COLLECTION_NAME,
            backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop.jpg".takeIf { withBackdrop },
            posterUrl = "${PREVIEW_ARTWORK_HOST}poster.jpg".takeIf { withPoster },
            overview = PREVIEW_OVERVIEW.takeIf { withOverview },
            partsHeading = "In this collection",
            parts = parts,
        ),
    noPartsMessage = "No films are listed in this collection.",
)
