package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.binge.designsystem.R as DesR

/** A card's opening: what the chosen method is, and one line on what to do with it. */
@Composable
internal fun TvSetupCardHeading(
    title: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_xs))) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The glyph a sign-in method carries in the setup page's list. */
internal val SeerrSignInMode.tvIcon: ImageVector
    get() =
        when (this) {
            SeerrSignInMode.ApiKey -> Icons.Filled.Key
            SeerrSignInMode.Local -> Icons.Filled.Person
            SeerrSignInMode.Plex -> Icons.Filled.Movie
            SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> Icons.Filled.VideoLibrary
            SeerrSignInMode.QuickConnect -> Icons.Filled.Bolt
        }
