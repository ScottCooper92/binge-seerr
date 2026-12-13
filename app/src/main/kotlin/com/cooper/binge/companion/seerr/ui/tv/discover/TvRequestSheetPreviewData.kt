package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.RequestAccess
import com.cooper.binge.companion.seerr.discover.request.RequestChoice
import com.cooper.binge.companion.seerr.discover.request.RequestChoices
import com.cooper.binge.companion.seerr.discover.request.RequestServer
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.discover.request.SeasonChoices
import com.cooper.binge.companion.seerr.ui.discover.request.ChoicesState
import com.cooper.binge.companion.seerr.ui.discover.request.DestinationPick
import com.cooper.binge.companion.seerr.ui.discover.request.QuotaState
import com.cooper.binge.companion.seerr.ui.discover.request.RequestProblem
import com.cooper.binge.companion.seerr.ui.discover.request.RequestProblemCause
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.discover.request.ServersState

/** What the destination rows are in: not offered, read, or in the middle of a read that is going or has failed. */
internal enum class PreviewDestination { None, Ready, LoadingServers, LoadingChoices, FailedServers, FailedChoices }

private const val EPISODES = 8

private val PREVIEW_SERVERS =
    listOf(
        RequestServer(1, "Radarr", is4k = false, isDefault = true, profileId = 1, rootFolder = "/media/movies"),
        RequestServer(2, "Radarr Anime", is4k = false, isDefault = false, profileId = 2, rootFolder = "/media/anime"),
        RequestServer(3, "Radarr 4K", is4k = true, isDefault = true, profileId = 3, rootFolder = "/media/movies-4k"),
    )

private val PREVIEW_CHOICES =
    RequestChoices(
        profiles = listOf(RequestChoice(1, "HD - 1080p"), RequestChoice(2, "Ultra-HD"), RequestChoice(3, "Any")),
        rootFolders = listOf("/media/movies", "/media/anime"),
        defaultProfileId = 1,
    )

/** The request sheet over a film or a show, for the frames and the focus tests of the TV sheet. */
internal fun previewRequestState(
    show: Boolean = false,
    versions: Boolean = false,
    destination: PreviewDestination = PreviewDestination.None,
    use4k: Boolean = false,
    submitting: Boolean = false,
    failed: Boolean = false,
    pickedSeasons: Set<Int> = emptySet(),
    title: String = if (show) "Severance" else "Heat",
    meta: String? = if (show) "2022 · 2 seasons" else "1995 · 2h 50m",
): RequestSheetUiState.Ready {
    val seasons =
        listOf(
            SeasonChoice(1, "Season 1", EPISODES, TitleAvailability.Available),
            SeasonChoice(2, "Season 2", EPISODES, TitleAvailability.None),
            SeasonChoice(3, "Season 3", EPISODES, TitleAvailability.None),
        )
    val chooses = destination != PreviewDestination.None
    val servers =
        when (destination) {
            PreviewDestination.None, PreviewDestination.LoadingServers -> ServersState.Loading
            PreviewDestination.FailedServers -> ServersState.Failed
            else -> ServersState.Ready(PREVIEW_SERVERS)
        }
    val pick =
        DestinationPick(
            serverId = if (use4k) 3 else 1,
            profileId = if (use4k) 3 else 1,
            rootFolder = if (use4k) "/media/movies-4k" else "/media/movies",
            choices =
                when (destination) {
                    PreviewDestination.LoadingChoices -> ChoicesState.Loading
                    PreviewDestination.FailedChoices -> ChoicesState.Failed
                    else -> ChoicesState.Ready(PREVIEW_CHOICES)
                },
        )
    return RequestSheetUiState.Ready(
        target =
            RequestSheetTarget(
                kind = if (show) TitleKind.Series else TitleKind.Movie,
                tmdbId = 603,
                title = title,
                standardOpen = true,
                fourKOpen = versions,
                seasonChoices = if (show) SeasonChoices(seasons, seasons) else null,
                meta = meta,
            ),
        access = RequestAccess(may4k = versions, mayChooseDestination = chooses),
        quota = QuotaState.Known(null),
        servers = if (chooses) servers else ServersState.Loading,
        use4k = use4k,
        pick = pick.takeIf { chooses },
        submitting = submitting,
        failure = RequestProblem(RequestProblemCause.Unreachable, null).takeIf { failed },
        pickedSeasons = pickedSeasons,
    )
}
