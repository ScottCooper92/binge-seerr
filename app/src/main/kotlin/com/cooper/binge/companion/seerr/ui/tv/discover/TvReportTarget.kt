package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.handoff.TitleReportLinks

/**
 * The title a report is about, as the status sheet hands it to a phone: [code] is what the page's QR carries, [serverName] is what the page
 * names the server by, and [is4k] says which version the code names, so the page can say so.
 */
internal class TvReportTarget(
    val code: String,
    val serverName: String,
    val is4k: Boolean,
)

/**
 * The report target for TMDB title [tmdbId] of [mediaType] on [server], or null where there is no web address to write a code for: the
 * server has not been read, or could not be. The code carries the server's id and this TV's own address and no credential, as a request's
 * report does (`TitleReportLinks.write`).
 */
internal fun reportTarget(
    mediaType: String,
    tmdbId: Int,
    is4k: Boolean,
    server: TvRequestServerState,
): TvReportTarget? {
    val ready = server as? TvRequestServerState.Ready ?: return null
    val root = ready.reportRoot ?: return null
    val tvUrl = ready.tvRoot?.let { "$it$mediaType/$tmdbId" }
    return TvReportTarget(
        code = TitleReportLinks.write("$root$mediaType/$tmdbId", is4k, ready.instanceId, tvUrl),
        serverName = ready.editionName ?: ready.name.orEmpty(),
        is4k = is4k,
    )
}

/**
 * Whether a title's report names its 4K version: only where the standard version is not in the library and the 4K one is, so a title
 * with only a 4K copy is not reported as one it lacks. Where both are in the library the standard one is named, as the phone's report of a
 * title does.
 */
internal fun reportsFourK(
    standard: VersionState,
    fourK: VersionState?,
): Boolean = !standard.availability.inLibrary() && fourK?.availability?.inLibrary() == true

private fun TitleAvailability.inLibrary() = this == TitleAvailability.Available || this == TitleAvailability.PartiallyAvailable
