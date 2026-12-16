package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.telemetry.LocalAnalytics
import com.cooper.binge.companion.seerr.ui.MediaServerItem
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.discover.title.isInLibrary
import com.cooper.binge.companion.seerr.ui.discover.title.itemIdOf
import com.cooper.binge.companion.seerr.ui.discover.title.watchParams
import com.cooper.binge.companion.seerr.ui.tv.TvWatchChoicePage
import com.cooper.binge.companion.seerr.ui.tv.TvWatchHandOff
import com.cooper.binge.companion.seerr.ui.tv.mediaServerHandOff
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows

private const val WATCH_PAGE_ROOT = "watch"

/**
 * The title as the media server's own TV app opens it: the item id in the server's watch link, which is the standard version's before the
 * 4K one's, as the phone's Watch reads it. Null where the link has none or the server is one with no TV app to hand it to.
 */
internal fun mediaServerItemOf(
    server: SeerrMediaServer?,
    watchUrl: String?,
): MediaServerItem? {
    val id = watchUrl?.let(::itemIdOf)?.takeIf { it.isNotBlank() } ?: return null
    return when (server) {
        SeerrMediaServer.Jellyfin, SeerrMediaServer.Emby -> MediaServerItem(server, id)
        else -> null
    }
}

/** What the page does for its Open button: [open] opens the title, or the page that asks, and [asking] says that page is up. */
internal class TvTitleWatch(
    val open: () -> Unit,
    val asking: Boolean,
    val dismiss: () -> Unit,
)

/**
 * The Open button's behaviour over [handOff]: one app opens at once, and more than one asks first, on the same page the request and issue
 * pages use. Each open is recorded as `watch_opened`, as the phone's Watch records it, under the same usage-data choice.
 */
@Composable
internal fun rememberTvTitleWatch(handOff: TvWatchHandOff?): TvTitleWatch {
    val analytics = LocalAnalytics.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val open: () -> Unit =
        remember(handOff, analytics) {
            {
                handOff?.let {
                    if (it.asks) {
                        asking = true
                    } else {
                        val action =
                            it.choices
                                .firstOrNull()
                                ?.verb
                                ?.name
                                ?.lowercase()
                                .orEmpty()
                        analytics.event(AnalyticsEvents.WATCH_OPENED, watchParams(action, chooser = false))
                        it.launchOnly()
                    }
                }
            }
        }
    return TvTitleWatch(open, asking && handOff?.asks == true) { asking = false }
}

/** The page that asks which app, over the title, closing back to the Open button that opened it. */
@Composable
internal fun TvWatchChoiceOverlay(
    handOff: TvWatchHandOff,
    restoreTo: FocusRequester,
    onClosed: () -> Unit,
) {
    val analytics = LocalAnalytics.current
    val recording =
        remember(handOff, analytics) {
            TvWatchHandOff(handOff.choices, handOff.label) { choice ->
                analytics.event(AnalyticsEvents.WATCH_OPENED, watchParams(choice.verb.name.lowercase(), chooser = true))
                handOff.launch(choice)
            }
        }
    val closer = rememberTvOverlayCloser(restoreTo = restoreTo, onClose = onClosed)
    TvSideSheetStack(root = WATCH_PAGE_ROOT, onDismissRequest = closer::close, closer = closer) { nav ->
        TvWatchChoicePage(recording, nav.toSheetRows())
    }
}

/**
 * The hand-off that opens the title in the media server's TV app, where the same rule as the phone's Watch applies (the title is in the
 * library) and an app is installed that answers. Null otherwise, and the page is as it was: a television has no browser to fall back to.
 */
@Composable
internal fun rememberWatchHandOff(
    state: TitleState,
    server: SeerrMediaServer?,
    watchUrl: String?,
): TvWatchHandOff? {
    val context = LocalContext.current
    return remember(context, state.isInLibrary(), server, watchUrl) {
        if (state.isInLibrary()) context.mediaServerHandOff(mediaServerItemOf(server, watchUrl)) else null
    }
}
