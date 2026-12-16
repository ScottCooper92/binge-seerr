package com.cooper.binge.companion.seerr.ui.discover.title

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.BingeAdaptiveSheet
import com.binge.designsystem.component.BingeSheetKind
import com.binge.designsystem.component.BingeStatusButton
import com.binge.designsystem.component.BingeStatusButtonEmphasis
import com.binge.designsystem.theme.BingeSentiment
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.seerr.isOpenableSite
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.telemetry.LocalAnalytics
import com.cooper.binge.companion.seerr.ui.requests.ServiceItem
import com.cooper.binge.companion.seerr.ui.requests.TMDB_TYPE_SHOW
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchLabel
import com.cooper.binge.companion.seerr.ui.requests.canResolve
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.launchWatchChoice
import com.cooper.binge.companion.seerr.ui.requests.mediaServerBaseUrl
import com.cooper.binge.companion.seerr.ui.requests.rowLabel
import com.cooper.binge.companion.seerr.ui.requests.text
import com.cooper.binge.companion.seerr.ui.requests.toServiceKind
import com.cooper.binge.companion.seerr.ui.requests.watchChoices
import com.cooper.binge.companion.seerr.ui.requests.watchLabel
import com.cooper.binge.companion.seerr.ui.state.ActionSheetGroup
import com.cooper.binge.companion.seerr.ui.state.externalItem
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * How a title in the library is watched: in the media server's apps that are installed and answer, [choices] with the ones that play
 * first, and otherwise on the server's web page at [webUrl]. A title that is not in the library, or has neither, has no Watch and the
 * page shows its status instead. The web page is the fallback for no app, never one of the choices.
 */
class TitleWatch(
    val choices: List<WatchChoice>,
    val webUrl: String?,
    /** The media server's name, which the web fallback's button names. */
    val serverName: String? = null,
) {
    /** The button's words, or null where it opens the web page. */
    val label: WatchLabel? = choices.watchLabel()

    /** Whether tapping asks which app: only where more than one can show the title, and always then. */
    val asks: Boolean get() = choices.size > 1

    /** What `watch_opened` records for a tap that lands in [choice], or on the web page where it is null. */
    fun analyticsAction(choice: WatchChoice?): String = choice?.verb?.name?.lowercase() ?: "web"
}

/** The title's Watch, or null where it is not in the library or there is nowhere to send it, which keeps the status primary. */
@Composable
fun rememberTitleWatch(
    state: TitleState,
    watchUrl: String?,
    mediaServer: SeerrMediaServer?,
    kind: TitleKind,
    tmdbId: Int,
): TitleWatch? {
    if (!state.isInLibrary()) return null
    val context = LocalContext.current
    // The apps are asked with the server's link where Seerr gives one, and by TMDB id alone where not.
    val choices =
        remember(watchUrl, kind, tmdbId, mediaServer) {
            watchChoices(
                kind = mediaServer?.toServiceKind(),
                item =
                    ServiceItem(
                        serverUrl = watchUrl?.let(::mediaServerBaseUrl),
                        itemId = watchUrl?.let(::itemIdOf),
                        tmdbType = if (kind == TitleKind.Series) TMDB_TYPE_SHOW else "movie",
                        tmdbId = tmdbId,
                    ),
                launcherIntent = { context.packageManager.getLaunchIntentForPackage(it) },
                resolves = { context.canResolve(it) },
            )
        }
    val web = watchUrl?.takeIf(::isOpenableSite)
    return if (choices.isEmpty() && web == null) null else TitleWatch(choices, web, mediaServer?.toServiceKind()?.name)
}

/** The media server's item id in a Jellyfin or Emby web link (`…/web/#/details?id=…`), where it has one. */
fun itemIdOf(url: String): String? =
    Regex("[?&]id=([^&#]+)")
        .find(url)
        ?.groupValues
        ?.get(1)
        ?.let(Uri::decode)

/** Opens the title in [choice]'s app, or on the server's web page through [openUrl] where there is no app. */
fun TitleWatch.open(
    context: Context,
    choice: WatchChoice?,
    openUrl: (String) -> Unit,
) {
    if (choice != null) context.launchWatchChoice(choice) else webUrl?.let(openUrl)
}

/**
 * The primary once the title is in the library and has somewhere to open: the Watch label of [watch] with its play icon, or, where
 * the web page is all there is, "Open in" the server with the open-in-new icon.
 */
@Composable
fun WatchPrimary(
    watch: TitleWatch,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    BingeStatusButton(
        label =
            watch.label?.text()
                ?: watch.serverName?.let { stringResource(UiR.string.open_in_named, it) }
                ?: stringResource(UiR.string.watch_watch),
        onClick = onClick,
        sentiment = BingeSentiment.Neutral,
        modifier = modifier.fillMaxWidth(),
        icon = if (watch.label == null) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.PlayArrow,
        emphasis = BingeStatusButtonEmphasis.Filled,
    )
}

/** What `watch_opened` carries: [action] is play, open or web, and [chooser] whether the sheet asked. */
fun watchParams(
    action: String,
    chooser: Boolean,
): Map<String, Any> = mapOf(AnalyticsEvents.PARAM_ACTION to action, AnalyticsEvents.PARAM_CHOOSER to chooser)

/**
 * The sheet that asks which app shows the title, shown on every tap of Watch where more than one can: no choice is remembered.
 * Each row is a verb and an app, "Play in Ephyra", with the verb's icon, the ones that play first, and ends in the open-in-new
 * icon since it leaves this app.
 */
@Composable
fun WatchChoiceSheet(
    choices: List<WatchChoice>,
    onPick: (WatchChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    BingeAdaptiveSheet(kind = BingeSheetKind.Menu, onDismissRequest = onDismiss) {
        WatchChoiceContent(
            choices = choices,
            onPick = { choice ->
                onDismiss()
                onPick(choice)
            },
        )
    }
}

/** The rows of [WatchChoiceSheet], on their own. */
@Composable
fun WatchChoiceContent(
    choices: List<WatchChoice>,
    onPick: (WatchChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    ActionSheetGroup(
        title = stringResource(UiR.string.watch_watch),
        rows = choices.map { choice -> externalItem(choice.verb.icon, choice.rowLabel()) { onPick(choice) } },
        modifier = modifier,
    )
}

/** A tap on [WatchPrimary] and the sheet that tap may open, which the page draws among its overlays. */
class WatchTap(
    val onClick: () -> Unit,
    val sheet: @Composable () -> Unit,
)

/**
 * What a tap on Watch does, on every page that has one: the one app that can show the title opens at once, and more than one asks
 * which, in a sheet. Either way `watch_opened` is recorded. [watch] is null where there is nothing to open, and the tap is then a no-op.
 */
@Composable
fun rememberWatchTap(
    watch: TitleWatch?,
    onOpenUrl: (String) -> Unit,
): WatchTap {
    val context = LocalContext.current
    val analytics = LocalAnalytics.current
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    return WatchTap(
        onClick = {
            if (watch != null) {
                if (watch.asks) {
                    sheetOpen = true
                } else {
                    val choice = watch.choices.firstOrNull()
                    analytics.event(AnalyticsEvents.WATCH_OPENED, watchParams(watch.analyticsAction(choice), chooser = false))
                    watch.open(context, choice, onOpenUrl)
                }
            }
        },
        sheet = {
            if (sheetOpen && watch != null) {
                WatchChoiceSheet(
                    choices = watch.choices,
                    onPick = { choice ->
                        analytics.event(AnalyticsEvents.WATCH_OPENED, watchParams(watch.analyticsAction(choice), chooser = true))
                        watch.open(context, choice, onOpenUrl)
                    },
                    onDismiss = { sheetOpen = false },
                )
            }
        },
    )
}
