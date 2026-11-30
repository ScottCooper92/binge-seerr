package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import coil3.compose.AsyncImage
import com.binge.designsystem.tv.component.TvPreviewFrame
import com.binge.designsystem.tv.theme.BingeTvCorners
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.demo.demoPreviewArt
import com.cooper.binge.companion.seerr.seerr.toTmdbBackdropUrl
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl

/**
 * A small, still picture of the demo's home for the setup card: its backdrop with a row of posters along the foot. It is
 * drawn from the demo's own titles and loaded as the demo loads them, so the app bundles no artwork. Offline, or in a frame,
 * the images don't load and the plates stand in, as on the demo's own home.
 */
@Composable
internal fun TvDemoHubPreview() {
    val art = remember { demoPreviewArt() }
    TvPreviewFrame(contentDescription = stringResource(R.string.tv_setup_demo_preview_description)) {
        AsyncImage(
            model = art.backdropPath.toTmdbBackdropUrl(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // The home's own wash under its rows, so the posters read against any backdrop.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))),
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(dimensionResource(R.dimen.tv_demo_preview_inset)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.tv_demo_preview_poster_gap)),
        ) {
            art.posterPaths.forEach { path ->
                AsyncImage(
                    model = path.toTmdbPosterUrl(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(
                                width = dimensionResource(R.dimen.tv_demo_preview_poster_width),
                                height = dimensionResource(R.dimen.tv_demo_preview_poster_height),
                            ).clip(BingeTvCorners.Small)
                            .background(MaterialTheme.colorScheme.surface),
                )
            }
        }
    }
}
