package com.cooper.binge.companion.seerr.seerr

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/**
 * The slice of Seerr's `/api/v1` this companion needs: who we are, what a title's state is, and
 * the writes the REQUEST contract maps onto. A 2xx from `auth/me` confirms both reachability and
 * that the credentials are accepted; the `movie`/`tv` lookups (keyed by TMDB id) carry `mediaInfo`
 * only when the server already tracks the title.
 *
 * The one file exempt from the 400-line rule: one declaration per Seerr endpoint, so its length is the server's API.
 */
interface SeerrApi {
    @GET("api/v1/auth/me")
    suspend fun authenticatedUser(): SeerrUserDto

    /** Logs in with a Jellyfin/Emby account; the response sets the `connect.sid` session cookie. */
    @POST("api/v1/auth/jellyfin")
    suspend fun logInWithJellyfin(
        @Body body: SeerrJellyfinLoginBody,
    ): SeerrUserDto

    /** Logs in with a local (email + password) account; sets the `connect.sid` cookie. */
    @POST("api/v1/auth/local")
    suspend fun logInWithLocal(
        @Body body: SeerrLocalLoginBody,
    ): SeerrUserDto

    /** Logs in with a plex.tv token from the PIN flow; sets the `connect.sid` cookie. */
    @POST("api/v1/auth/plex")
    suspend fun logInWithPlex(
        @Body body: SeerrPlexLoginBody,
    ): SeerrUserDto

    /** Seerr 3.4+, Jellyfin only: a code the user approves on their Jellyfin, and the secret this app polls with. */
    @POST("api/v1/auth/jellyfin/quickconnect/initiate")
    suspend fun initiateQuickConnect(): SeerrQuickConnectDto

    /** A 404 means the code expired unapproved. */
    @GET("api/v1/auth/jellyfin/quickconnect/check")
    suspend fun checkQuickConnect(
        @Query("secret") secret: String,
    ): SeerrQuickConnectCheckDto

    /** Once approved: signs in as the approving Jellyfin user and sets the `connect.sid` cookie. */
    @POST("api/v1/auth/jellyfin/quickconnect/authenticate")
    suspend fun authenticateQuickConnect(
        @Body body: SeerrQuickConnectSecretBody,
    ): SeerrUserDto

    /** Ends the server-side session behind the `connect.sid` cookie. */
    @POST("api/v1/auth/logout")
    suspend fun logOut()

    /** Unauthenticated: emails a reset link if the address belongs to a local account; answers 200 either way. */
    @POST("api/v1/auth/reset-password")
    suspend fun requestPasswordReset(
        @Body body: SeerrPasswordResetBody,
    )

    /** Unauthenticated: TMDB backdrop paths of this week's trending titles, the sign-in page's artwork. */
    @GET("api/v1/backdrops")
    suspend fun backdrops(): List<String>

    /** Unauthenticated: the server's version, which is how its fork is told apart, and its update state. */
    @GET("api/v1/status")
    suspend fun status(): SeerrStatusDto

    /** The countries TMDB knows, for a discover region: the set the web client's region picker offers. */
    @GET("api/v1/regions")
    suspend fun regions(): List<SeerrRegionDto>

    /** The countries TMDB has streaming providers for, for a streaming region (the Jellyseerr lineage). */
    @GET("api/v1/watchproviders/regions")
    suspend fun watchProviderRegions(): List<SeerrRegionDto>

    /** The languages TMDB knows, for a discover language: the set the web client's language picker offers. */
    @GET("api/v1/languages")
    suspend fun languages(): List<SeerrLanguageDto>

    /** Unauthenticated: what the administrator turned on, as the sign-in page reads it. */
    @GET("api/v1/settings/public")
    suspend fun publicSettings(): SeerrPublicSettings

    @GET("api/v1/movie/{tmdbId}")
    suspend fun movieDetails(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrMediaDetailsDto

    /** The whole film page; [movieDetails] is the thin read the Service uses. */
    @GET("api/v1/movie/{tmdbId}")
    suspend fun movieFullDetails(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrMovieDetailsDto

    @GET("api/v1/movie/{tmdbId}/recommendations")
    suspend fun movieRecommendations(
        @Path("tmdbId") tmdbId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/movie/{tmdbId}/similar")
    suspend fun movieSimilar(
        @Path("tmdbId") tmdbId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** A TMDB collection and its films, oldest first. Any signed-in user may read it; each part carries what the server holds of it. */
    @GET("api/v1/collection/{collectionId}")
    suspend fun collection(
        @Path("collectionId") collectionId: Int,
    ): SeerrCollectionDto

    /** Rotten Tomatoes and IMDb together; only Seerr serves it. A 404 means the server has neither score. */
    @GET("api/v1/movie/{tmdbId}/ratingscombined")
    suspend fun movieRatings(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrRatingsDto

    @GET("api/v1/tv/{tmdbId}")
    suspend fun tvDetails(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrMediaDetailsDto

    /** The same call as [tvDetails], read whole: what the series page shows. */
    @GET("api/v1/tv/{tmdbId}")
    suspend fun tvFullDetails(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrTvDetailsDto

    /** A person's page. */
    @GET("api/v1/person/{personId}")
    suspend fun personDetails(
        @Path("personId") personId: Int,
    ): SeerrPersonDetailsDto

    /** The titles a person is in, with the server's status for each, so a card can say what is already in the library. */
    @GET("api/v1/person/{personId}/combined_credits")
    suspend fun personCredits(
        @Path("personId") personId: Int,
    ): SeerrPersonCreditsDto

    /** One season with its episodes, for the series page's episode list and the season page. */
    @GET("api/v1/tv/{tmdbId}/season/{seasonNumber}")
    suspend fun tvSeason(
        @Path("tmdbId") tmdbId: Int,
        @Path("seasonNumber") seasonNumber: Int,
    ): SeerrSeasonDetailsDto

    @GET("api/v1/tv/{tmdbId}/recommendations")
    suspend fun tvRecommendations(
        @Path("tmdbId") tmdbId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/tv/{tmdbId}/similar")
    suspend fun tvSimilar(
        @Path("tmdbId") tmdbId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** Rotten Tomatoes only, on every lineage. A 404 means the server has no score for the show. */
    @GET("api/v1/tv/{tmdbId}/ratings")
    suspend fun tvRatings(
        @Path("tmdbId") tmdbId: Int,
    ): SeerrRottenTomatoesDto

    /**
     * The raw [Response], because the STATUS CODE carries meaning the body cannot: a 202 means the
     * server took the call and created nothing, since every season was already covered. It is a
     * 2xx, so nothing throws, and [SeerrRequestResultDto] reads only the `id`, so the 202's
     * `{"message": ...}` body parses cleanly into an empty result.
     */
    @POST("api/v1/request")
    suspend fun requestMedia(
        @Body body: SeerrRequestBody,
    ): Response<SeerrRequestResultDto>

    /** The configured download servers of one kind; Seerr keeps 4K on separate instances. */
    @GET("api/v1/service/radarr")
    suspend fun radarrServers(): List<SeerrServerDto>

    @GET("api/v1/service/sonarr")
    suspend fun sonarrServers(): List<SeerrServerDto>

    /** One server's quality profiles and root folders — the choices behind the advanced-request RPCs and the request editor. */
    @GET("api/v1/service/radarr/{serverId}")
    suspend fun radarrServer(
        @Path("serverId") serverId: Int,
    ): SeerrServerDetailsDto

    @GET("api/v1/service/sonarr/{serverId}")
    suspend fun sonarrServer(
        @Path("serverId") serverId: Int,
    ): SeerrServerDetailsDto

    /** A page of requests; [filter] is one of Seerr's own (`all`, `pending`, `processing`, `available`, `failed`). */
    @GET("api/v1/request")
    suspend fun requests(
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
        @Query("filter") filter: String = "all",
        @Query("sort") sort: String = "added",
        @Query("requestedBy") requestedBy: Int? = null,
    ): SeerrRequestsPageDto

    @GET("api/v1/request/{requestId}")
    suspend fun request(
        @Path("requestId") requestId: Int,
    ): SeerrRequestDto

    @GET("api/v1/request/count")
    suspend fun requestCount(): SeerrRequestCountDto

    /** Only where [SeerrServerProfile.hasCounts]: Overseerr grew it at 1.30. */
    @GET("api/v1/issue/count")
    suspend fun issueCount(): SeerrIssueCountDto

    /**
     * A page of issues; [filter] is `all`, `open` or `resolved`, [sort] `added` or `modified`. There is no reporter
     * filter to send: the server already narrows a user without `VIEW_ISSUES` or `MANAGE_ISSUES` to their own, and its
     * request validator refuses `createdBy` outright, since the API spec declares only `requestedBy` (seerr-api.yml).
     */
    @GET("api/v1/issue")
    suspend fun issues(
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
        @Query("filter") filter: String = "all",
        @Query("sort") sort: String = "added",
    ): SeerrIssuePageDto

    /** A user's own quota, or another user's with both `MANAGE_USERS` and `MANAGE_REQUESTS`. */
    @GET("api/v1/user/{userId}/quota")
    suspend fun userQuota(
        @Path("userId") userId: Int,
    ): SeerrQuotaDto

    /** `MANAGE_USERS` only; read with `take=1` for the total on its `pageInfo`. */
    @GET("api/v1/user")
    suspend fun userCountProbe(
        @Query("take") take: Int = 1,
    ): SeerrCountProbeDto

    /** A page of users; [sort] is `created`, `updated`, `requests` or `displayname`. `MANAGE_USERS`. */
    @GET("api/v1/user")
    suspend fun users(
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
        @Query("sort") sort: String = "created",
    ): SeerrUserPageDto

    /** One user's full profile: a user's own, or any with `MANAGE_USERS`. */
    @GET("api/v1/user/{userId}")
    suspend fun user(
        @Path("userId") userId: Int,
    ): SeerrUserDto

    @GET("api/v1/user/{userId}/requests")
    suspend fun userRequests(
        @Path("userId") userId: Int,
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
    ): SeerrRequestsPageDto

    /**
     * Tautulli's plays; the server answers 404 where Tautulli is not configured. The user's own, or another user's
     * with `MANAGE_USERS`.
     */
    @GET("api/v1/user/{userId}/watch_data")
    suspend fun userWatchData(
        @Path("userId") userId: Int,
    ): SeerrUserWatchDataDto

    /** The media server's watchlist for the user: their own, or `WATCHLIST_VIEW` for another's. */
    @GET("api/v1/user/{userId}/watchlist")
    suspend fun userWatchlist(
        @Path("userId") userId: Int,
        @Query("page") page: Int = 1,
    ): SeerrWatchlistPageDto

    @DELETE("api/v1/user/{userId}")
    suspend fun deleteUser(
        @Path("userId") userId: Int,
    )

    @GET("api/v1/user/{userId}/settings/main")
    suspend fun userMainSettings(
        @Path("userId") userId: Int,
    ): SeerrUserMainSettingsDto

    @POST("api/v1/user/{userId}/settings/main")
    suspend fun updateUserMainSettings(
        @Path("userId") userId: Int,
        @Body body: SeerrUserMainSettingsDto,
    ): SeerrUserMainSettingsDto

    @GET("api/v1/user/{userId}/settings/password")
    suspend fun userPasswordInfo(
        @Path("userId") userId: Int,
    ): SeerrUserPasswordInfoDto

    @POST("api/v1/user/{userId}/settings/password")
    suspend fun updateUserPassword(
        @Path("userId") userId: Int,
        @Body body: SeerrUserPasswordBody,
    )

    @GET("api/v1/user/{userId}/settings/notifications")
    suspend fun userNotificationSettings(
        @Path("userId") userId: Int,
    ): SeerrUserNotificationSettingsDto

    @POST("api/v1/user/{userId}/settings/notifications")
    suspend fun updateUserNotificationSettings(
        @Path("userId") userId: Int,
        @Body body: SeerrUserNotificationSettingsDto,
    ): SeerrUserNotificationSettingsDto

    @GET("api/v1/user/{userId}/settings/permissions")
    suspend fun userPermissions(
        @Path("userId") userId: Int,
    ): SeerrUserPermissionsDto

    @POST("api/v1/user/{userId}/settings/permissions")
    suspend fun updateUserPermissions(
        @Path("userId") userId: Int,
        @Body body: SeerrUserPermissionsBody,
    ): SeerrUserPermissionsDto

    /** Jellyseerr 2.4+: links a plex.tv account, by the token the PIN flow minted. */
    @POST("api/v1/user/{userId}/settings/linked-accounts/plex")
    suspend fun linkPlexAccount(
        @Path("userId") userId: Int,
        @Body body: SeerrLinkPlexBody,
    )

    @DELETE("api/v1/user/{userId}/settings/linked-accounts/plex")
    suspend fun unlinkPlexAccount(
        @Path("userId") userId: Int,
    )

    /** Jellyseerr 2.4+: links a Jellyfin or Emby account by its credentials. */
    @POST("api/v1/user/{userId}/settings/linked-accounts/jellyfin")
    suspend fun linkJellyfinAccount(
        @Path("userId") userId: Int,
        @Body body: SeerrLinkJellyfinBody,
    )

    /** Seerr 3.4+: links the Jellyfin account that approved a Quick Connect code. */
    @POST("api/v1/user/{userId}/settings/linked-accounts/jellyfin/quickconnect")
    suspend fun linkJellyfinQuickConnect(
        @Path("userId") userId: Int,
        @Body body: SeerrLinkQuickConnectBody,
    )

    @DELETE("api/v1/user/{userId}/settings/linked-accounts/jellyfin")
    suspend fun unlinkJellyfinAccount(
        @Path("userId") userId: Int,
    )

    /** Creates a local account with the server's default permissions. 409 when the email is taken. `MANAGE_USERS`. */
    @POST("api/v1/user")
    suspend fun createUser(
        @Body body: SeerrCreateUserBody,
    ): SeerrUserDto

    /**
     * The media server's accounts to offer for import. `ADMIN`: they live under `/settings`, which every lineage mounts
     * behind it, whatever the route itself checks. The import that follows needs only `MANAGE_USERS` (#1009).
     */
    @GET("api/v1/settings/plex/users")
    suspend fun plexUsers(): List<SeerrPlexUserDto>

    @GET("api/v1/settings/jellyfin/users")
    suspend fun jellyfinUsers(): List<SeerrJellyfinUserDto>

    /**
     * Imports the listed accounts; one already known is refreshed rather than duplicated. The
     * Jellyseerr lineage answers `{createdUsers, refreshedUsers}`, Overseerr the created list alone.
     */
    @POST("api/v1/user/import-from-plex")
    suspend fun importFromPlex(
        @Body body: SeerrImportPlexBody,
    ): JsonElement

    @POST("api/v1/user/import-from-jellyfin")
    suspend fun importFromJellyfin(
        @Body body: SeerrImportJellyfinBody,
    ): List<SeerrUserDto>

    /** Replaces the permission bitmask of every user in [body], the web client's bulk edit. */
    @PUT("api/v1/user")
    suspend fun bulkUpdateUsers(
        @Body body: SeerrBulkUsersBody,
    ): List<SeerrUserDto>

    /** [path] is [SeerrServerProfile.blocklistPath]; needs `VIEW_BLOCKLIST` or `MANAGE_BLOCKLIST`. */
    @GET("api/v1/{path}")
    suspend fun blocklistCountProbe(
        @Path("path") path: String,
        @Query("take") take: Int = 1,
    ): SeerrCountProbeDto

    /** The admin-only settings reads: the admin settings router needs `ADMIN`, on every lineage (#1004). */
    @GET("api/v1/settings/main")
    suspend fun mainSettings(): SeerrMainSettingsDto

    /** Merges the body over the server's main settings and answers with the whole record. */
    @POST("api/v1/settings/main")
    suspend fun updateMainSettings(
        @Body body: SeerrMainSettingsUpdateBody,
    ): SeerrMainSettingsDto

    /** Replaces the server's API key; the old one stops working at once. Answers with the whole record. */
    @POST("api/v1/settings/main/regenerate")
    suspend fun regenerateApiKey(): SeerrMainSettingsDto

    @GET("api/v1/settings/plex")
    suspend fun plexSettings(): SeerrPlexSettingsDto

    /** Reaches the Plex server with the body before saving it; a server that does not answer is a 500. */
    @POST("api/v1/settings/plex")
    suspend fun updatePlexSettings(
        @Body body: SeerrPlexSettingsBody,
    ): SeerrPlexSettingsDto

    /** The admin's own Plex servers from plex.tv, each connection already tested by the server. */
    @GET("api/v1/settings/plex/devices/servers")
    suspend fun plexServers(): List<SeerrPlexDeviceDto>

    @GET("api/v1/settings/jellyfin")
    suspend fun jellyfinSettings(): SeerrJellyfinSettingsDto

    @POST("api/v1/settings/jellyfin")
    suspend fun updateJellyfinSettings(
        @Body body: SeerrJellyfinSettingsBody,
    ): SeerrJellyfinSettingsDto

    /**
     * The libraries of [server] (`plex` or `jellyfin`). On a released server [enable] is how they are
     * turned on — the comma-joined ids of every enabled one — and [sync] re-reads them from the
     * media server first; `develop` moved both to [setLibraryEnabled] and [syncLibraries].
     */
    @GET("api/v1/settings/{server}/library")
    suspend fun mediaLibraries(
        @Path("server") server: String,
        @Query("enable") enable: String? = null,
        @Query("sync") sync: Boolean? = null,
    ): List<SeerrLibraryDto>

    /** `develop` only; a released server answers 404 and [mediaLibraries] with `enable` is the way. */
    @PUT("api/v1/settings/{server}/library/{libraryId}")
    suspend fun setLibraryEnabled(
        @Path("server") server: String,
        @Path("libraryId") libraryId: String,
        @Body body: SeerrLibraryEnabledBody,
    ): SeerrLibraryDto

    /** `develop` only; a released server answers 404 and [mediaLibraries] with `sync` is the way. */
    @POST("api/v1/settings/{server}/library/sync")
    suspend fun syncLibraries(
        @Path("server") server: String,
    ): List<SeerrLibraryDto>

    @GET("api/v1/settings/{server}/sync")
    suspend fun scanStatus(
        @Path("server") server: String,
    ): SeerrScanStatusDto

    @POST("api/v1/settings/{server}/sync")
    suspend fun scan(
        @Path("server") server: String,
        @Body body: SeerrScanCommandBody,
    ): SeerrScanStatusDto

    @GET("api/v1/settings/tautulli")
    suspend fun tautulliSettings(): SeerrTautulliSettingsDto

    /** Reaches Tautulli with the body before saving it; one below 2.9 or unreachable is a 500. */
    @POST("api/v1/settings/tautulli")
    suspend fun updateTautulliSettings(
        @Body body: SeerrTautulliSettingsDto,
    ): SeerrTautulliSettingsDto

    @GET("api/v1/settings/about")
    suspend fun about(): SeerrAboutDto

    @GET("api/v1/status/appdata")
    suspend fun appData(): SeerrAppDataDto

    @GET("api/v1/settings/jobs")
    suspend fun jobs(): List<SeerrJobDto>

    /** Starts the job now; the answer is the job with `running` set. */
    @POST("api/v1/settings/jobs/{jobId}/run")
    suspend fun runJob(
        @Path("jobId") jobId: String,
    ): SeerrJobDto

    @POST("api/v1/settings/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String,
    ): SeerrJobDto

    /** Changes when the job runs, Overseerr 1.27 and the Jellyseerr lineage from 1.1. */
    @POST("api/v1/settings/jobs/{jobId}/schedule")
    suspend fun scheduleJob(
        @Path("jobId") jobId: String,
        @Body body: SeerrJobScheduleBody,
    ): SeerrJobDto

    @GET("api/v1/settings/cache")
    suspend fun caches(): SeerrCacheDto

    @POST("api/v1/settings/cache/{cacheId}/flush")
    suspend fun flushCache(
        @Path("cacheId") cacheId: String,
    ): Response<Unit>

    /** Drops one DNS cache entry by hostname, Seerr 3.0+. */
    @POST("api/v1/settings/cache/dns/{dnsEntry}/flush")
    suspend fun flushDnsEntry(
        @Path("dnsEntry") dnsEntry: String,
    ): Response<Unit>

    /** The server log, newest first; [filter] is the lowest level shown, [search] a substring of the message or label. */
    @GET("api/v1/settings/logs")
    suspend fun logs(
        @Query("take") take: Int,
        @Query("skip") skip: Int,
        @Query("filter") filter: String,
        @Query("search") search: String? = null,
    ): JsonElement

    @GET("api/v1/settings/radarr")
    suspend fun radarrSettings(): List<SeerrServiceSettingsDto>

    @GET("api/v1/settings/sonarr")
    suspend fun sonarrSettings(): List<SeerrServiceSettingsDto>

    /** Reaches an instance and answers with what it offers; [service] is `radarr` or `sonarr`. */
    @POST("api/v1/settings/{service}/test")
    suspend fun testDvr(
        @Path("service") service: String,
        @Body body: SeerrDvrTestBody,
    ): SeerrDvrTestResultDto

    /** Adds an instance; the server assigns the id and, for a default, clears the previous default of the same 4K kind. */
    @POST("api/v1/settings/{service}")
    suspend fun createDvr(
        @Path("service") service: String,
        @Body body: SeerrServiceSettingsDto,
    ): SeerrServiceSettingsDto

    @PUT("api/v1/settings/{service}/{id}")
    suspend fun updateDvr(
        @Path("service") service: String,
        @Path("id") id: Int,
        @Body body: SeerrServiceSettingsDto,
    ): SeerrServiceSettingsDto

    @DELETE("api/v1/settings/{service}/{id}")
    suspend fun deleteDvr(
        @Path("service") service: String,
        @Path("id") id: Int,
    )

    /** The override rules, Jellyseerr 2.2+. */
    @GET("api/v1/overrideRule")
    suspend fun overrideRules(): List<SeerrOverrideRuleDto>

    @POST("api/v1/overrideRule")
    suspend fun createOverrideRule(
        @Body body: SeerrOverrideRuleDto,
    ): SeerrOverrideRuleDto

    @PUT("api/v1/overrideRule/{ruleId}")
    suspend fun updateOverrideRule(
        @Path("ruleId") ruleId: Int,
        @Body body: SeerrOverrideRuleDto,
    ): SeerrOverrideRuleDto

    @DELETE("api/v1/overrideRule/{ruleId}")
    suspend fun deleteOverrideRule(
        @Path("ruleId") ruleId: Int,
    )

    /** The network settings, Jellyseerr 2.4+. */
    @GET("api/v1/settings/network")
    suspend fun networkSettings(): SeerrNetworkSettingsDto

    @POST("api/v1/settings/network")
    suspend fun updateNetworkSettings(
        @Body body: SeerrNetworkSettingsDto,
    ): SeerrNetworkSettingsDto

    /** The metadata providers, Seerr 3.0+. */
    @GET("api/v1/settings/metadatas")
    suspend fun metadataSettings(): SeerrMetadataSettingsDto

    @PUT("api/v1/settings/metadatas")
    suspend fun updateMetadataSettings(
        @Body body: SeerrMetadataSettingsDto,
    ): SeerrMetadataSettingsDto

    /**
     * TMDB's genres for [type] (`movie` or `tv`). Named in [language] where it is given, and in the signed-in account's own where it is
     * not: the server answers a request with no language in the account's, which a device's tag would override (#3225).
     */
    @GET("api/v1/genres/{type}")
    suspend fun genres(
        @Path("type") type: String,
        @Query("language") language: String? = null,
    ): List<SeerrGenreDto>

    /** TMDB's keywords matching [query], for the blocklisted tags picker. */
    @GET("api/v1/search/keyword")
    suspend fun searchKeywords(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): SeerrKeywordPageDto

    /** One keyword by its TMDB id, to name a tag the server holds only as a number. */
    @GET("api/v1/keyword/{keywordId}")
    suspend fun keyword(
        @Path("keywordId") keywordId: Int,
    ): SeerrKeywordDto

    /** TMDB's companies matching [query], for a Discover slider's studio. */
    @GET("api/v1/search/company")
    suspend fun searchCompanies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): SeerrCompanyPageDto

    /** One movie studio by its TMDB id, to name the studio a Discover slider holds only as a number. */
    @GET("api/v1/studio/{studioId}")
    suspend fun studio(
        @Path("studioId") studioId: Int,
    ): SeerrCompanyDto

    /** One TV network by its TMDB id, to name the network a Discover slider holds only as a number. */
    @GET("api/v1/network/{networkId}")
    suspend fun network(
        @Path("networkId") networkId: Int,
    ): SeerrCompanyDto

    /** The age ratings TMDB knows for [type] (`movie` or `tv`), by country, for the discover certification filter. */
    @GET("api/v1/certifications/{type}")
    suspend fun certifications(
        @Path("type") type: String,
    ): SeerrCertificationsDto

    /** The streaming providers TMDB lists for [type] (`movies` or `tv`) in [watchRegion], for a Discover slider's providers. */
    @GET("api/v1/watchproviders/{type}")
    suspend fun watchProviders(
        @Path("type") type: String,
        @Query("watchRegion") watchRegion: String,
    ): List<SeerrWatchProviderDto>

    /** Reaches the chosen providers; each one's result comes back, under a 500 when one failed. */
    @POST("api/v1/settings/metadatas/test")
    suspend fun testMetadataProviders(
        @Body body: SeerrMetadataTestBody,
    ): SeerrMetadataTestResultDto

    /** The titles the server knows, [filter] one of its own (`allavailable`) and [sort] `mediaAdded` for the newest in the library. */
    @GET("api/v1/media")
    suspend fun mediaList(
        @Query("filter") filter: String,
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
        @Query("sort") sort: String = "added",
    ): SeerrMediaPageDto

    /** Trending movies and shows together. */
    @GET("api/v1/discover/trending")
    suspend fun discoverTrending(
        @Query("page") page: Int = 1,
        /** `all`, `movie` or `tv`; sent only to a server with [SeerrServerProfile.hasTrendingFilters]. */
        @Query("mediaType") mediaType: String? = null,
        /** `day` or `week`; sent only to a server with [SeerrServerProfile.hasTrendingFilters]. */
        @Query("timeWindow") timeWindow: String? = null,
    ): SeerrTitlePageDto

    /** Movies narrowed and ordered by [query], the parameters the server's `discover/movies` route takes; see `DiscoverFilters`. */
    @GET("api/v1/discover/movies")
    suspend fun discoverMoviesFiltered(
        @QueryMap query: Map<String, String>,
    ): SeerrTitlePageDto

    /** Shows narrowed and ordered by [query], the parameters the server's `discover/tv` route takes; see `DiscoverFilters`. */
    @GET("api/v1/discover/tv")
    suspend fun discoverTvFiltered(
        @QueryMap query: Map<String, String>,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/movies/upcoming")
    suspend fun discoverUpcomingMovies(
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/tv/upcoming")
    suspend fun discoverUpcomingTv(
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/movies/genre/{genreId}")
    suspend fun discoverMoviesByGenre(
        @Path("genreId") genreId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/tv/genre/{genreId}")
    suspend fun discoverTvByGenre(
        @Path("genreId") genreId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/movies/studio/{studioId}")
    suspend fun discoverMoviesByStudio(
        @Path("studioId") studioId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/tv/network/{networkId}")
    suspend fun discoverTvByNetwork(
        @Path("networkId") networkId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** [language] is an ISO 639-1 code, the original language of the titles. */
    @GET("api/v1/discover/movies/language/{language}")
    suspend fun discoverMoviesByLanguage(
        @Path("language") language: String,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/tv/language/{language}")
    suspend fun discoverTvByLanguage(
        @Path("language") language: String,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    @GET("api/v1/discover/keyword/{keywordId}/movies")
    suspend fun discoverMoviesByKeyword(
        @Path("keywordId") keywordId: Int,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** The genres with a backdrop each, for the genre row. */
    @GET("api/v1/discover/genreslider/movie")
    suspend fun movieGenreSlider(): List<SeerrGenreSliderDto>

    @GET("api/v1/discover/genreslider/tv")
    suspend fun tvGenreSlider(): List<SeerrGenreSliderDto>

    /** Puts a title on the signed-in user's watchlist (201). It requests nothing. */
    @POST("api/v1/watchlist")
    suspend fun addToWatchlist(
        @Body body: SeerrAddToWatchlistBody,
    )

    /** Takes a title off the signed-in user's watchlist (204). [mediaType] is `movie` or `tv`. */
    @DELETE("api/v1/watchlist/{tmdbId}")
    suspend fun removeFromWatchlist(
        @Path("tmdbId") tmdbId: Int,
        @Query("mediaType") mediaType: String,
    )

    /** The signed-in user's Plex watchlist. */
    @GET("api/v1/discover/watchlist")
    suspend fun discoverWatchlist(
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** Movies, shows and people matching [query]. `SeerrSearchQueryInterceptor` encodes the query in full, as `%20` and never `+`. */
    @GET("api/v1/search")
    suspend fun searchTitles(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): SeerrTitlePageDto

    /** The discover sliders in the order the web client shows them, Overseerr 1.32 and the Jellyseerr lineage from 1.4. */
    @GET("api/v1/settings/discover")
    suspend fun discoverSliders(): List<SeerrDiscoverSliderDto>

    /** Replaces the whole list: the order, and each slider's enabled state. */
    @POST("api/v1/settings/discover")
    suspend fun updateDiscoverSliders(
        @Body body: JsonArray,
    ): List<SeerrDiscoverSliderDto>

    @POST("api/v1/settings/discover/add")
    suspend fun addDiscoverSlider(
        @Body body: SeerrDiscoverSliderBody,
    ): SeerrDiscoverSliderDto

    @PUT("api/v1/settings/discover/{sliderId}")
    suspend fun updateDiscoverSlider(
        @Path("sliderId") sliderId: Int,
        @Body body: SeerrDiscoverSliderBody,
    ): SeerrDiscoverSliderDto

    /** Answers 204 with no body, so nothing is decoded: a declared DTO return would fail every delete that worked. */
    @DELETE("api/v1/settings/discover/{sliderId}")
    suspend fun deleteDiscoverSlider(
        @Path("sliderId") sliderId: Int,
    )

    /** Puts the built-in sliders back in their default order and drops the custom ones. */
    @GET("api/v1/settings/discover/reset")
    suspend fun resetDiscoverSliders(): Response<Unit>

    /** One notification agent's settings; [agent] is the server's segment (`email`, `discord`, …). */
    @GET("api/v1/settings/notifications/{agent}")
    suspend fun notificationAgent(
        @Path("agent") agent: String,
    ): SeerrNotificationAgentDto

    @POST("api/v1/settings/notifications/{agent}")
    suspend fun updateNotificationAgent(
        @Path("agent") agent: String,
        @Body body: SeerrNotificationAgentDto,
    ): SeerrNotificationAgentDto

    /** Sends a test notification through the settings in [body], saved or not; a failure is a status code. */
    @POST("api/v1/settings/notifications/{agent}/test")
    suspend fun testNotificationAgent(
        @Path("agent") agent: String,
        @Body body: SeerrNotificationAgentDto,
    ): Response<Unit>

    /** The sounds a Pushover application offers, Overseerr 1.34 and Jellyseerr 1.8. */
    @GET("api/v1/settings/notifications/pushover/sounds")
    suspend fun pushoverSounds(
        @Query("token") token: String,
    ): List<SeerrPushoverSoundDto>

    /**
     * Re-targets a request: the seasons of a show, and the destination for one not yet sent to the client. The raw
     * [Response], because a 202 is a refusal whose body is not a request; call it through [updateRequest].
     */
    @PUT("api/v1/request/{requestId}")
    suspend fun editRequest(
        @Path("requestId") requestId: Int,
        @Body body: SeerrEditRequestBody,
    ): Response<Unit>

    @DELETE("api/v1/request/{requestId}")
    suspend fun deleteRequest(
        @Path("requestId") requestId: Int,
    )

    @POST("api/v1/request/{requestId}/approve")
    suspend fun approveRequest(
        @Path("requestId") requestId: Int,
    )

    @POST("api/v1/request/{requestId}/decline")
    suspend fun declineRequest(
        @Path("requestId") requestId: Int,
    )

    @POST("api/v1/request/{requestId}/retry")
    suspend fun retryRequest(
        @Path("requestId") requestId: Int,
    )

    /**
     * Marks the media record; [status] is one of `MediaStatusChoice`'s paths, per instance. The
     * instance is chosen by the body's `is4k`, not by a query parameter: the Jellyseerr lineage
     * reads `req.body` here, and a bodyless call is a 500 there rather than a plain-instance write.
     */
    @POST("api/v1/media/{mediaId}/{status}")
    suspend fun setMediaStatus(
        @Path("mediaId") mediaId: Int,
        @Path("status") status: String,
        @Body body: SeerrMediaStatusBody,
    )

    /** Clears the server's record of a title, and every request for it with it. */
    @DELETE("api/v1/media/{mediaId}")
    suspend fun deleteMedia(
        @Path("mediaId") mediaId: Int,
    )

    /** Deletes the downloaded files from Radarr or Sonarr; Jellyseerr 1.5 and later. */
    @DELETE("api/v1/media/{mediaId}/file")
    suspend fun deleteMediaFiles(
        @Path("mediaId") mediaId: Int,
        @Query("is4k") is4k: Boolean,
    )

    /** Tautulli play counts; the server answers 404 where Tautulli is not configured. */
    @GET("api/v1/media/{mediaId}/watch_data")
    suspend fun watchData(
        @Path("mediaId") mediaId: Int,
    ): SeerrWatchDataDto

    @GET("api/v1/issue/{issueId}")
    suspend fun issue(
        @Path("issueId") issueId: Int,
    ): SeerrIssueDto

    /** [status] is `open` or `resolved`: the server's own route shape. */
    @POST("api/v1/issue/{issueId}/{status}")
    suspend fun setIssueStatus(
        @Path("issueId") issueId: Int,
        @Path("status") status: String,
    )

    @DELETE("api/v1/issue/{issueId}")
    suspend fun deleteIssue(
        @Path("issueId") issueId: Int,
    )

    /**
     * Answers with the updated issue, which includes the newly posted comment among [SeerrIssueDto.comments] -
     * but not necessarily as the one with the highest id, since another comment on the same issue can land
     * between this request and its response.
     */
    @POST("api/v1/issue/{issueId}/comment")
    suspend fun commentOnIssue(
        @Path("issueId") issueId: Int,
        @Body body: SeerrIssueCommentBody,
    ): SeerrIssueDto

    @PUT("api/v1/issueComment/{commentId}")
    suspend fun editIssueComment(
        @Path("commentId") commentId: Int,
        @Body body: SeerrIssueCommentBody,
    )

    @DELETE("api/v1/issueComment/{commentId}")
    suspend fun deleteIssueComment(
        @Path("commentId") commentId: Int,
    )

    @POST("api/v1/issue")
    suspend fun createIssue(
        @Body body: SeerrCreateIssueBody,
    )

    /** [path] is [SeerrServerProfile.blocklistPath]: `blacklist` on Jellyseerr 2.x, `blocklist` from Seerr 3.0. */
    @POST("api/v1/{path}")
    suspend fun addToBlocklist(
        @Path("path") path: String,
        @Body body: SeerrAddToBlocklistBody,
    )

    /**
     * The blocklist, newest first; `VIEW_BLOCKLIST` or `MANAGE_BLOCKLIST`. [filter] is `manual` or
     * `blocklistedTags` on Seerr 3.x; a server without it ignores the parameter and lists everything.
     */
    @GET("api/v1/{path}")
    suspend fun blocklist(
        @Path("path") path: String,
        @Query("take") take: Int,
        @Query("skip") skip: Int = 0,
        @Query("filter") filter: String? = null,
        @Query("search") search: String? = null,
    ): SeerrBlocklistPageDto

    /**
     * Keyed by TMDB id, not the entry's own; `MANAGE_BLOCKLIST`. [mediaType] is `movie` or `tv`:
     * Seerr 3.2 made it required and answers 400 without it, and an earlier server answers 400 with
     * it. Null omits it; see `SeerrServerProfile.unblockMediaType`.
     */
    @DELETE("api/v1/{path}/{tmdbId}")
    suspend fun removeFromBlocklist(
        @Path("path") path: String,
        @Path("tmdbId") tmdbId: Int,
        @Query("mediaType") mediaType: String?,
    )

    /** Seerr 3.2+: blocks or unblocks every movie of a TMDB collection at once; `MANAGE_BLOCKLIST`. */
    @POST("api/v1/blocklist/collection/{collectionId}")
    suspend fun blockCollection(
        @Path("collectionId") collectionId: Int,
    )

    @DELETE("api/v1/blocklist/collection/{collectionId}")
    suspend fun unblockCollection(
        @Path("collectionId") collectionId: Int,
    )
}
