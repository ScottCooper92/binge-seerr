package com.cooper.binge.companion.seerr.seerr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The `pageInfo` every paged list carries; [results] is the total across pages, which is what a count probe reads. */
@Serializable
data class SeerrPageInfoDto(
    @SerialName("results") val results: Int = 0,
    @SerialName("pages") val pages: Int = 0,
    @SerialName("page") val page: Int = 0,
)

/** A paged list read only for its total: `take=1` and the `pageInfo`. */
@Serializable
data class SeerrCountProbeDto(
    @SerialName("pageInfo") val pageInfo: SeerrPageInfoDto = SeerrPageInfoDto(),
)

@Serializable
data class SeerrRequestsPageDto(
    @SerialName("pageInfo") val pageInfo: SeerrPageInfoDto = SeerrPageInfoDto(),
    @SerialName("results") val results: List<SeerrRequestDto> = emptyList(),
)

/** A page of `media`: the titles the server knows, each with its status. Only ids here, so a card is hydrated by a details call. */
@Serializable
data class SeerrMediaPageDto(
    @SerialName("pageInfo") val pageInfo: SeerrPageInfoDto = SeerrPageInfoDto(),
    @SerialName("results") val results: List<SeerrRequestMediaDto> = emptyList(),
)

/** One request as the list serves it: the title is only a TMDB id here, hydrated by a details call. */
@Serializable
data class SeerrRequestDto(
    @SerialName("id") val id: Int,
    @SerialName("status") val status: SeerrRequestStatusCode? = null,
    @SerialName("media") val media: SeerrRequestMediaDto,
    @SerialName("createdAt") val createdAt: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null,
    @SerialName("requestedBy") val requestedBy: SeerrRequestUserDto? = null,
    @SerialName("modifiedBy") val modifiedBy: SeerrRequestUserDto? = null,
    @SerialName("is4k") val is4k: Boolean = false,
    @SerialName("seasons") val seasons: List<SeerrRequestSeasonDto> = emptyList(),
    /** The destination the request was sent with; ids into the `service/{radarr,sonarr}` lists. */
    @SerialName("serverId") val serverId: Int? = null,
    @SerialName("profileId") val profileId: Int? = null,
    @SerialName("rootFolder") val rootFolder: String? = null,
    /**
     * Null as well as absent. The server keeps a request's tags in a nullable column, so a request made
     * without any sends `"tags": null`, and a non-null list here failed the whole page to decode.
     */
    @SerialName("tags") val tags: List<Int>? = null,
)

@Serializable
data class SeerrRequestMediaDto(
    @SerialName("id") val id: Int? = null,
    @SerialName("tmdbId") val tmdbId: Int,
    @SerialName("mediaType") val mediaType: String,
    @SerialName("status") val status: SeerrMediaStatusCode? = null,
    @SerialName("status4k") val status4k: SeerrMediaStatusCode? = null,
    @SerialName("downloadStatus") val downloadStatus: List<SeerrDownloadStatusDto> = emptyList(),
    @SerialName("downloadStatus4k") val downloadStatus4k: List<SeerrDownloadStatusDto> = emptyList(),
    /** Links the server derives: the title in the media server, and in the download client. */
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    @SerialName("serviceUrl") val serviceUrl: String? = null,
    /** The title's id on a Jellyfin or Emby server, which that server's apps open it by. */
    @SerialName("jellyfinMediaId") val jellyfinMediaId: String? = null,
    @SerialName("mediaUrl4k") val mediaUrl4k: String? = null,
    @SerialName("serviceUrl4k") val serviceUrl4k: String? = null,
    /** When the title reached the media server's library, as an ISO timestamp, where Seerr returns it. */
    @SerialName("mediaAddedAt") val mediaAddedAt: String? = null,
    /** The Radarr or Sonarr instance the standard version was sent to: an id in `settings/radarr` or `settings/sonarr`. */
    @SerialName("serviceId") val serviceId: Int? = null,
    /** The instance the 4K version was sent to; 4K instances are listed apart from [serviceId]'s. */
    @SerialName("serviceId4k") val serviceId4k: Int? = null,
) {
    /** The instance holding the [is4k] version, or null where the server has not sent that version anywhere. */
    fun serviceIdFor(is4k: Boolean): Int? = if (is4k) serviceId4k else serviceId
}

/** `media/{id}/watch_data`: Tautulli's counts per instance; an instance without plays is absent. */
@Serializable
data class SeerrWatchDataDto(
    @SerialName("data") val data: SeerrWatchStatsDto? = null,
    @SerialName("data4k") val data4k: SeerrWatchStatsDto? = null,
)

@Serializable
data class SeerrWatchStatsDto(
    @SerialName("playCount") val playCount: Int = 0,
    @SerialName("playCount7Days") val playCount7Days: Int = 0,
    @SerialName("playCount30Days") val playCount30Days: Int = 0,
    @SerialName("users") val users: List<SeerrRequestUserDto> = emptyList(),
)

/** A download client's tag, as `service/{type}/{id}` lists them. */
@Serializable
data class SeerrTagDto(
    @SerialName("id") val id: Int,
    @SerialName("label") val label: String,
)

/** `GET request/count`: the server-wide totals, per status and per type. */
@Serializable
data class SeerrRequestCountDto(
    @SerialName("total") val total: Int = 0,
    @SerialName("movie") val movie: Int = 0,
    @SerialName("tv") val tv: Int = 0,
    @SerialName("pending") val pending: Int = 0,
    @SerialName("approved") val approved: Int = 0,
    @SerialName("declined") val declined: Int = 0,
    @SerialName("processing") val processing: Int = 0,
    @SerialName("available") val available: Int = 0,
)

/** `GET issue/count`: Overseerr 1.30+ and the whole Jellyseerr lineage. */
@Serializable
data class SeerrIssueCountDto(
    @SerialName("total") val total: Int = 0,
    @SerialName("open") val open: Int = 0,
    @SerialName("closed") val closed: Int = 0,
)

/** `GET user/{id}/quota`: a bucket with no limit is unlimited. */
@Serializable
data class SeerrQuotaDto(
    @SerialName("movie") val movie: SeerrQuotaBucketDto? = null,
    @SerialName("tv") val tv: SeerrQuotaBucketDto? = null,
)

@Serializable
data class SeerrQuotaBucketDto(
    @SerialName("days") val days: Int? = null,
    @SerialName("limit") val limit: Int? = null,
    @SerialName("used") val used: Int? = null,
    @SerialName("remaining") val remaining: Int? = null,
)
