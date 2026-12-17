package com.cooper.binge.companion.seerr.ui.discover.title

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.BingeAdaptiveSheet
import com.binge.designsystem.component.BingeSheetKind
import com.binge.designsystem.component.ItemGroup
import com.binge.designsystem.component.ListItem
import com.binge.designsystem.component.ListItemDestination
import com.binge.designsystem.downloadEtaLabel
import com.binge.designsystem.formatRanges
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.SeasonInfo
import com.cooper.binge.companion.seerr.discover.title.TitleRequest
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.ui.discover.request.seasonLabel
import com.cooper.binge.companion.seerr.ui.openInBrowser
import com.cooper.binge.companion.seerr.ui.requests.DetailDownload
import com.cooper.binge.companion.seerr.ui.requests.LocalRequestDetail
import com.cooper.binge.companion.seerr.ui.requests.OpenTarget
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.requests.ServiceItem
import com.cooper.binge.companion.seerr.ui.requests.ServiceKind
import com.cooper.binge.companion.seerr.ui.requests.WatchStats
import com.cooper.binge.companion.seerr.ui.requests.canResolve
import com.cooper.binge.companion.seerr.ui.requests.mediaServerBaseUrl
import com.cooper.binge.companion.seerr.ui.requests.openServiceApp
import com.cooper.binge.companion.seerr.ui.requests.openTarget
import com.cooper.binge.companion.seerr.ui.requests.serviceApps
import com.cooper.binge.companion.seerr.ui.requests.toServiceKind
import com.cooper.binge.companion.seerr.ui.state.RequestStateChip
import com.cooper.binge.companion.seerr.ui.state.externalItem
import com.cooper.binge.companion.seerr.ui.state.formatFileSize
import kotlinx.coroutines.delay
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/** The two sheets over a title page besides the request's own: the list of its requests, and the services it sits on. */
@Composable
fun TitleRequestsAndServices(
    requestsOpen: Boolean,
    servicesOpen: Boolean,
    requests: List<TitleRequest>,
    servicesContent: List<ServiceGroup>,
    mediaServerName: String?,
    actions: TitlePageActions,
) {
    if (requestsOpen) TitleRequestsSheet(requests, actions.onPickRequest, actions.onBackFromRequests, actions.onCloseRequests)
    if (servicesOpen) TitleServicesSheet(servicesContent, mediaServerName, actions.onCloseServiceInfo)
}

/** One request's page, read through the loader the nav host provides, so a list and a sheet fetch it once. Null while it loads. */
@Composable
fun rememberRequestDetail(requestId: Int): RequestDetail? = LocalRequestDetail.current(requestId)

/** One row per request on the title: who made it, its status, the 4K tag and the seasons. A row opens that request's sheet. */
@Composable
fun TitleRequestsSheet(
    requests: List<TitleRequest>,
    onPick: (Int) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val newest = requests.maxOfOrNull { it.id }
    val summaries =
        newest?.let { rememberRequestDetail(it) }?.summaries()
            ?: requests.map { RequestSummary(it.id, it.status, null, null, it.is4k, emptyList()) }
    BingeAdaptiveSheet(kind = BingeSheetKind.Menu, onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimensionResource(DesR.dimen.padding_m))
                    .padding(bottom = dimensionResource(DesR.dimen.padding_l)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(DesR.string.cd_navigate_back))
                }
                Text(stringResource(R.string.title_requests_sheet_title), style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                ItemGroup(
                    title = null,
                    rows =
                        summaries.sortedByDescending { it.id }.map { request ->
                            ListItem(
                                icon = Icons.Filled.Person,
                                label = request.requestedBy ?: stringResource(UiR.string.requests_requester_unknown),
                                detail =
                                    listOfNotNull(
                                        stringResource(UiR.string.settings_service_4k).takeIf { request.is4k },
                                        request.seasonNumbers.takeIf { it.isNotEmpty() }?.let {
                                            pluralStringResource(UiR.plurals.requests_seasons, it.size, it.formatRanges())
                                        },
                                    ).joinToString(stringResource(UiR.string.hub_meta_separator)).ifBlank { null },
                                trailingContent = request.status?.let { status -> { RequestStateChip(status = status) } },
                                onClick = { onPick(request.id) },
                            )
                        },
                )
            }
        }
    }
}

/** One line of a services group, before it is drawn: what the sheet shows and what decides whether the Services action shows. */
sealed interface ServiceRow {
    data class Destination(
        val is4k: Boolean,
        val names: List<String>,
        val folder: String?,
    ) : ServiceRow

    data class Download(
        val download: DetailDownload,
    ) : ServiceRow

    /** One season of the show as its page lists it, with where the server has it in each version. */
    data class Season(
        val season: SeasonInfo,
    ) : ServiceRow

    data class AddedAt(
        val date: String,
    ) : ServiceRow

    data class Watch(
        val stats: WatchStats,
    ) : ServiceRow

    data class Open(
        val target: OpenTarget,
    ) : ServiceRow
}

/**
 * Seerr dates a media record when it creates it, so a title that is only requested already has an added date. Only a version
 * that is available, or partly so, has reached the library.
 */
private fun SeerrMediaStatusCode?.isInLibrary(): Boolean =
    this == SeerrMediaStatusCode.Available || this == SeerrMediaStatusCode.PartiallyAvailable

/** Radarr or Sonarr, or the media server, with the rows it has. A group with no rows is never made. */
class ServiceGroup(
    val kind: ServiceKind,
    val rows: List<ServiceRow>,
)

/**
 * What the Services sheet shows for a title, from its newest request's page: the groups that have a row. The page asks the same
 * function whether the Services action is there at all, so the action and the sheet cannot disagree. A show lists every one of its
 * [seasons] as its page does, not only those of the newest request; those rows are never what makes the action appear.
 */
fun servicesContent(
    details: List<RequestDetail>,
    kind: TitleKind,
    tmdbId: Int,
    seasons: List<SeasonInfo> = emptyList(),
    resolves: (Intent) -> Boolean,
): List<ServiceGroup> {
    val detail = details.maxByOrNull { it.item.id } ?: return emptyList()
    val arrKind = if (kind == TitleKind.Series) ServiceKind.Sonarr else ServiceKind.Radarr
    val arrRows: List<ServiceRow> =
        details
            .sortedByDescending { it.item.id }
            .distinctBy { it.item.is4k }
            .sortedBy { it.item.is4k }
            .mapNotNull { d ->
                d.destination
                    ?.let {
                        ServiceRow.Destination(
                            d.item.is4k,
                            listOfNotNull(it.serverName, it.profileName),
                            it.rootFolder,
                        )
                    }?.takeIf { it.names.isNotEmpty() }
            } +
            detail.downloads.map { ServiceRow.Download(it) } +
            listOfNotNull(arrKind.openTarget(ServiceItem(), detail.serviceUrl, serviceApps()) { false }?.let { ServiceRow.Open(it) })
    val arrRowsWithSeasons =
        if (arrRows.isEmpty()) {
            arrRows
        } else {
            arrRows.filterNot { it is ServiceRow.Open } + seasons.map { ServiceRow.Season(it) } +
                arrRows.filterIsInstance<ServiceRow.Open>()
        }
    val item =
        ServiceItem(
            serverUrl = mediaServerBaseUrl(detail.mediaServerUrl),
            itemId = detail.mediaServerItem?.itemId,
            tmdbType = if (kind == TitleKind.Series) "tv" else "movie",
            tmdbId = tmdbId,
        )
    val serverKind = detail.mediaServer?.toServiceKind() ?: ServiceKind.Plex
    val serverRows =
        listOfNotNull(
            detail.media
                ?.instances
                ?.firstNotNullOfOrNull { if (it.status.isInLibrary()) it.addedAt else null }
                ?.let { ServiceRow.AddedAt(it) },
            detail.media
                ?.instances
                ?.firstNotNullOfOrNull { it.watch }
                ?.let { ServiceRow.Watch(it) },
            serverKind.openTarget(item, detail.mediaServerUrl, serviceApps(), resolves)?.let { ServiceRow.Open(it) },
        )
    return listOfNotNull(
        ServiceGroup(arrKind, arrRowsWithSeasons).takeIf { arrRows.isNotEmpty() },
        ServiceGroup(serverKind, serverRows).takeIf { serverRows.isNotEmpty() },
    )
}

/**
 * The newest request's page, read through the view model its sheet shares, as the groups the Services sheet would show. Empty while
 * it loads, and where the title has no request. The page's Services action and the sheet both read this.
 */
@Composable
fun rememberServicesContent(
    requests: List<TitleRequest>,
    kind: TitleKind,
    tmdbId: Int,
    seasons: List<SeasonInfo> = emptyList(),
): List<ServiceGroup> = rememberServicesState(requests, kind, tmdbId, seasons).groups

/** The services the page's action is drawn from, and whether they are known: the requests' pages have all come back, or the wait for them is over. */
class ServicesState(
    val groups: List<ServiceGroup>,
    val settled: Boolean,
)

/**
 * The services content with whether it has settled. The page holds its loading frame until it has, so the Services action is in the first
 * frame that shows and does not push the other actions sideways when it arrives. The wait is bounded, so a slow request page never holds it.
 */
@Composable
fun rememberServicesState(
    requests: List<TitleRequest>,
    kind: TitleKind,
    tmdbId: Int,
    seasons: List<SeasonInfo> = emptyList(),
): ServicesState {
    val context = LocalContext.current
    // A preview has no activity to build a view model in, so a frame draws a title with no services.
    if (LocalInspectionMode.current) return ServicesState(emptyList(), settled = true)
    val details = servicesRequestIds(requests).map { rememberRequestDetail(it) }
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SERVICES_SETTLE_MS)
        waited = true
    }
    val groups =
        remember(
            details,
            kind,
            tmdbId,
            seasons,
        ) { servicesContent(details.filterNotNull(), kind, tmdbId, seasons) { context.canResolve(it) } }
    return ServicesState(groups, settled = waited || details.all { it != null })
}

/** The requests whose pages the Services sheet reads: the newest of each quality, newest first, so at most two however many there are. */
fun servicesRequestIds(requests: List<TitleRequest>): List<Int> = requests.sortedByDescending { it.id }.distinctBy { it.is4k }.map { it.id }

/** How long a title page waits for its requests' pages before it shows without Services. */
private const val SERVICES_SETTLE_MS = 600L

@Composable
fun TitleServicesSheet(
    groups: List<ServiceGroup>,
    mediaServerName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    BingeAdaptiveSheet(kind = BingeSheetKind.Menu, onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensionResource(DesR.dimen.padding_m))
                    .padding(bottom = dimensionResource(DesR.dimen.padding_l)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_m)),
        ) {
            groups.forEach { group ->
                val name =
                    when (group.kind) {
                        ServiceKind.Radarr -> stringResource(UiR.string.media_client_radarr)
                        ServiceKind.Sonarr -> stringResource(UiR.string.media_client_sonarr)
                        else -> mediaServerName ?: stringResource(UiR.string.request_open_media_server)
                    }
                ItemGroup(title = name, rows = group.rows.map { row -> serviceListItem(row, name, context) })
            }
        }
    }
}

@Composable
private fun serviceListItem(
    row: ServiceRow,
    serviceName: String,
    context: Context,
): ListItem {
    val separator = stringResource(UiR.string.hub_meta_separator)
    return when (row) {
        is ServiceRow.Destination ->
            ListItem(
                icon = Icons.Filled.Dns,
                label =
                    stringResource(if (row.is4k) UiR.string.settings_service_4k else R.string.services_standard) + separator +
                        row.names.joinToString(separator),
                detail = row.folder,
                clickable = false,
                destination = ListItemDestination.Action,
                trailingContent = {},
            )
        is ServiceRow.Download ->
            ListItem(
                icon = Icons.Filled.Download,
                label = row.download.title ?: stringResource(UiR.string.request_downloads),
                detail =
                    listOfNotNull(
                        "${(row.download.fraction * PERCENT).toInt()}%",
                        row.download.totalBytes?.let { formatFileSize(it) },
                        row.download.etaMinutes?.let { downloadEtaLabel(it) },
                    ).joinToString(separator),
                clickable = false,
                destination = ListItemDestination.Action,
                trailingContent = {},
            )
        is ServiceRow.Season ->
            ListItem(
                icon = Icons.Filled.Movie,
                label = seasonLabel(row.season.number, row.season.name),
                detail = row.season.servicesStatus(),
                clickable = false,
                destination = ListItemDestination.Action,
                trailingContent = {},
            )
        is ServiceRow.AddedAt ->
            ListItem(
                icon = Icons.Filled.Schedule,
                label = stringResource(R.string.services_added),
                detail = row.date.toDisplayDate(LocalConfiguration.current.locales[0]) ?: row.date,
                clickable = false,
                destination = ListItemDestination.Action,
                trailingContent = {},
            )
        is ServiceRow.Watch ->
            ListItem(
                icon = Icons.Filled.Visibility,
                label = stringResource(R.string.services_plays),
                detail =
                    stringResource(UiR.string.media_watch_plays, row.stats.playCount, row.stats.playCount7Days, row.stats.playCount30Days) +
                        row.stats.users
                            .takeIf { it.isNotEmpty() }
                            ?.let { separator + it.joinToString(", ") }
                            .orEmpty(),
                clickable = false,
                destination = ListItemDestination.Action,
                trailingContent = {},
            )
        is ServiceRow.Open ->
            when (val target = row.target) {
                is OpenTarget.App ->
                    externalItem(Icons.Filled.PlayArrow, stringResource(UiR.string.open_in_named, target.app.name)) {
                        context.openServiceApp(target)
                    }
                is OpenTarget.Web ->
                    externalItem(Icons.AutoMirrored.Filled.OpenInNew, stringResource(UiR.string.open_in_named, serviceName)) {
                        context.openInBrowser(target.url)
                    }
            }
    }
}

private const val PERCENT = 100

/**
 * Where the server has a season, in the words the season picker uses: the standard version's, with 4K's after it where 4K holds
 * something different. A season nobody asked for in either version reads "Not requested".
 */
@Composable
private fun SeasonInfo.servicesStatus(): String {
    val standardLabel = standard.label()?.first
    val fourKLabel = fourK?.takeIf { it != standard }?.label()?.first
    return when {
        standardLabel == null && fourKLabel == null -> stringResource(R.string.services_season_not_requested)
        fourKLabel == null -> standardLabel.orEmpty()
        else -> {
            val first = standardLabel ?: stringResource(R.string.services_season_not_requested)
            val second = stringResource(UiR.string.settings_service_4k) + " " + fourKLabel
            listOf(first, second).joinToString(stringResource(UiR.string.hub_meta_separator))
        }
    }
}
