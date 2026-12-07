package com.cooper.binge.companion.seerr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.binge.designsystem.component.heroCopyFade
import com.binge.designsystem.template.StepHeading
import com.binge.designsystem.theme.BingeShapes
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * Step two's aside: the server's own artwork with its name and edition set into the foot of it, on the same page-colour fade a hero's copy
 * has ([heroCopyFade]). A server with no artwork has nothing to set them in, so they stand as the plain heading instead.
 */
@Composable
internal fun SetupServerBackdrop(server: SetupServer) {
    val url = server.backdropUrl
    if (url == null) {
        SetupServerHeading(server)
        return
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(dimensionResource(R.dimen.setup_backdrop_height))
                .clip(BingeShapes.Large),
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .heroCopyFade()
                    .padding(dimensionResource(DesR.dimen.padding_l)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_xs)),
        ) {
            Text(
                text = server.title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = server.editionLabel(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Step two's heading: the server's name, and what it is. */
@Composable
internal fun SetupServerHeading(server: SetupServer) {
    StepHeading(title = server.title, subtitle = server.editionLabel())
}

@Composable
internal fun SetupServer.editionLabel(): String =
    versionLabel
        ?.let { stringResource(R.string.setup_server_edition, variant.displayName, it) }
        ?: stringResource(AdminR.string.setup_server_development, variant.displayName)

/** The Jellyfin/Emby chip carries the server's own name where the admin set one. */
@Composable
internal fun SeerrSignInMode.label(server: SetupServer): String = label(server.mediaServerName)

/** [mediaServerName] is the Jellyfin or Emby server's own name where the administrator set one. */
@Composable
internal fun SeerrSignInMode.label(mediaServerName: String?): String =
    when (this) {
        SeerrSignInMode.ApiKey -> stringResource(R.string.setup_mode_api_key)
        SeerrSignInMode.Local -> stringResource(R.string.setup_mode_local)
        SeerrSignInMode.Plex -> stringResource(R.string.setup_mode_plex)
        SeerrSignInMode.Jellyfin -> mediaServerName ?: stringResource(R.string.setup_mode_jellyfin)
        SeerrSignInMode.Emby -> mediaServerName ?: stringResource(R.string.setup_mode_emby)
        SeerrSignInMode.QuickConnect -> stringResource(R.string.setup_mode_quick_connect)
    }

internal fun SeerrSignInMode.submitLabelRes(): Int =
    when (this) {
        SeerrSignInMode.Plex -> R.string.setup_sign_in_plex
        SeerrSignInMode.QuickConnect -> R.string.setup_start_quick_connect
        SeerrSignInMode.ApiKey -> R.string.setup_connect
        SeerrSignInMode.Local, SeerrSignInMode.Jellyfin, SeerrSignInMode.Emby -> R.string.setup_sign_in
    }

internal fun SetupNotice.messageRes(): Int =
    when (this) {
        SetupNotice.ResetEmailSent -> R.string.setup_reset_email_sent
        SetupNotice.SessionRejected -> R.string.setup_session_rejected
    }
