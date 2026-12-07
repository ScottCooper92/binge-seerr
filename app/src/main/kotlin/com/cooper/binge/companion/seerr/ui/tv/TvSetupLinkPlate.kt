package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.designsystem.tv.component.TvCodePanel
import com.cooper.binge.companion.seerr.R
import com.cooper.homelab.core.presentation.connect.LinkState
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * A sign-in that finishes somewhere else, on a television: the code to enter, on its panel, and the wait, in the card of the
 * method that asked for it.
 *
 * The polling is the ViewModel's and is the same the phone drives, so this is only the code on screen. There is no
 * button: Back, or moving to another method, abandons it.
 */
@Composable
internal fun ColumnScope.TvSetupLinkContent(
    link: LinkState,
    plex: Boolean,
) {
    Text(
        text = stringResource(if (plex) R.string.tv_link_plex_body else UiR.string.link_quick_connect_body),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    // Large and monospace on its own panel, so a remote-read code cannot be mistaken a character at a time across the room.
    TvCodePanel(code = link.code)
    Text(
        text = stringResource(UiR.string.link_waiting),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
