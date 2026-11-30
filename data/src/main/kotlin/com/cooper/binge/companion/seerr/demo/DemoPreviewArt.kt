package com.cooper.binge.companion.seerr.demo

/** Posters a picture of the demo's home shows in its row: as many as fit a small frame. */
private const val PREVIEW_POSTERS = 5

/**
 * The artwork a picture of the demo's home is drawn from: one backdrop and a row of posters, as TMDB paths of the demo's own
 * titles. The first of [DEMO_TITLES] are free to show, so these are the ones a screenshot of the picture holds. They load
 * the way the demo's own artwork does, so the app bundles none of it.
 */
class DemoPreviewArt(
    val backdropPath: String,
    val posterPaths: List<String>,
)

/** The demo's home as a picture's art: its first title's backdrop and its first titles' posters. */
fun demoPreviewArt(): DemoPreviewArt =
    DemoPreviewArt(
        backdropPath = DEMO_TITLES.first().backdrop,
        posterPaths = DEMO_TITLES.take(PREVIEW_POSTERS).map { it.poster }.filter { it.isNotBlank() },
    )
