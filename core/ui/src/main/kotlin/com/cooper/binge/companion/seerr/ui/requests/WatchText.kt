package com.cooper.binge.companion.seerr.ui.requests

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.cooper.binge.companion.seerr.core.ui.R

/** The words of [this] on the Watch button: "Play in Ephyra" for one app, then "Play", "Open" or "Watch" for several. */
@Composable
fun WatchLabel.text(): String =
    when (this) {
        is WatchLabel.InApp -> stringResource(verb.namedRes(), appName)
        is WatchLabel.Shared ->
            stringResource(
                when (verb) {
                    WatchVerb.Play -> R.string.watch_play
                    WatchVerb.Open -> R.string.watch_open
                    null -> R.string.watch_watch
                },
            )
    }

/** The row of [this] choice in a sheet: its verb and its app, as "Play in Ephyra". */
@Composable
fun WatchChoice.rowLabel(): String = stringResource(verb.namedRes(), appName)

/** The icon of a verb: a play arrow for Play, and for Open the open-in-new mark, since it leaves for the other app. */
val WatchVerb.icon: ImageVector
    get() = if (this == WatchVerb.Play) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew

/** The icon of a Watch row (not a round button, which keeps the play arrow) for [this] label: its verb's where one verb is shared, the play arrow where they differ. */
val WatchLabel.icon: ImageVector
    get() =
        when (this) {
            is WatchLabel.InApp -> verb.icon
            is WatchLabel.Shared -> (verb ?: WatchVerb.Play).icon
        }

private fun WatchVerb.namedRes(): Int = if (this == WatchVerb.Play) R.string.watch_play_in_named else R.string.open_in_named
