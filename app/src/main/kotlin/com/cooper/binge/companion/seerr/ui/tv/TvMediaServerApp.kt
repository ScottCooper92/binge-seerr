package com.cooper.binge.companion.seerr.ui.tv

import android.content.Context
import android.content.Intent
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.ui.MediaServerItem
import com.cooper.binge.companion.seerr.ui.requests.ServiceItem
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchLabel
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.requests.canResolve
import com.cooper.binge.companion.seerr.ui.requests.launchWatchChoice
import com.cooper.binge.companion.seerr.ui.requests.playFirst
import com.cooper.binge.companion.seerr.ui.requests.toServiceKind
import com.cooper.binge.companion.seerr.ui.requests.watchChoices
import com.cooper.binge.companion.seerr.ui.requests.watchLabel

/** The extra a media server's TV app reads the item to show from (jellyfin-androidtv's `StartupActivity.EXTRA_ITEM_ID`). */
internal const val MEDIA_SERVER_EXTRA_ITEM_ID = "ItemId"

/**
 * A media server's Android TV app, and the activity that opens one item on its details page. The manifest's `queries`
 * name each package, so whether one is installed is visible. Jellyfin's is checked against its source and on a device. Emby's
 * is the same shape, taken from an older copy of its source, and not yet checked on a device.
 */
internal enum class TvMediaServerApp(
    val server: SeerrMediaServer,
    val packageName: String,
    val activityName: String,
) {
    Jellyfin(SeerrMediaServer.Jellyfin, "org.jellyfin.androidtv", "org.jellyfin.androidtv.ui.startup.StartupActivity"),
    Emby(SeerrMediaServer.Emby, "tv.emby.embyatv", "tv.emby.embyatv.startup.StartupActivity"),
    ;

    /** Opens [itemId] in the app, which shows it from whichever server the app is signed in to. */
    fun intentFor(itemId: String): Intent =
        Intent(Intent.ACTION_VIEW)
            .setClassName(packageName, activityName)
            .putExtra(MEDIA_SERVER_EXTRA_ITEM_ID, itemId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    companion object {
        fun forServer(server: SeerrMediaServer): TvMediaServerApp? = entries.firstOrNull { it.server == server }
    }
}

/**
 * What a TV page offers for opening a title in an app: the [choices] with the ones that play first, and the [label] for the row that
 * leads to them. One choice is opened by the row itself; with more the row opens a page that asks, every time.
 */
internal class TvWatchHandOff(
    val choices: List<WatchChoice>,
    val label: WatchLabel,
    val launch: (WatchChoice) -> Unit,
) {
    /** Whether the row asks which app, rather than opening the only one. */
    val asks: Boolean get() = choices.size > 1

    /** Opens the only choice; with more, the page that asks does it. */
    fun launchOnly() {
        choices.singleOrNull()?.let(launch)
    }
}

/**
 * The apps that can show [item] on this TV: its media server's own TV app, which opens, and an Ephyra that plays where it answers
 * the play contract or opens where it only answers the open one. Null when none is here, so the row is hidden: a television has no
 * browser to fall back to. `getPackageInfo(String, Int)` is the only overload below API 33, and `minSdk` is 26.
 */
@Suppress("DEPRECATION")
internal fun Context.mediaServerHandOff(item: MediaServerItem?): TvWatchHandOff? {
    item ?: return null
    val own =
        TvMediaServerApp
            .forServer(item.server)
            ?.takeIf { app ->
                attempt { packageManager.getPackageInfo(app.packageName, 0) }.isSuccess
            }?.let { app ->
                val intent = app.intentFor(item.itemId)
                WatchChoice(
                    item.server
                        .toServiceKind()
                        ?.name
                        .orEmpty(),
                    WatchVerb.Open,
                    intent,
                ).takeIf {
                    intent.resolveActivity(packageManager) != null
                }
            }
    val ephyra =
        watchChoices(
            kind = item.server.toServiceKind(),
            item = ServiceItem(itemId = item.itemId),
            launcherIntent = { null },
            resolves = { canResolve(it) },
        )
    return tvWatchHandOff(listOfNotNull(own) + ephyra) { launchWatchChoice(it) }
}

/** The hand-off for [choices], plays first, or null for none: the row is hidden. [launch] opens the one picked. */
internal fun tvWatchHandOff(
    choices: List<WatchChoice>,
    launch: (WatchChoice) -> Unit,
): TvWatchHandOff? {
    val sorted = choices.playFirst()
    return sorted.watchLabel()?.let { TvWatchHandOff(sorted, it, launch) }
}
