# API coverage

Every endpoint the Seerr API surfaces, which phase of #26 covers it, and the first release of
each lineage that has it. The "Today" column marks the calls the app makes now.

The lists come from the OpenAPI specs (`overseerr-api.yml` on Overseerr's `develop`,
`seerr-api.yml` on Seerr's `develop`) and from the same file at every release tag of both
repositories, read on 2026-09-12. An endpoint's "since" is the first tag whose spec has it.
Jellyseerr 1.x, Jellyseerr 2.x and Seerr 3.x are one lineage with one tag history. "develop"
means the endpoint is on `develop` and in no release yet.

Two paths are the same endpoint spelled differently: Overseerr's `/tv/{tvId}/season/{seasonId}`
and Seerr's `/tv/{tvId}/season/{seasonNumber}`. The table lists it once.

How each gate is applied is in [`server-compatibility.md`](server-compatibility.md).

## Phases

- Phase 0 (#27), Phase 1 (#28), Phase 2 (#29), Phase 3 (#30), Phase 4 (#31), Phase 8 (#35).
  Phases 5, 6, 10 and 11 add no endpoints: they are the poll, the host contract, TV and release.
- A few lookups that sit beside discovery are used anyway, because a settings picker needs them:
  the region, language and streaming region lists, the two keyword calls behind the blocklist
  settings and the override rule's keyword condition, and the two genre lists behind its genre condition. The table marks each one with what uses it.
- "Not planned" is two things. Web push, which is the PWA's transport. And the first-run wizard, which stays the web client's.
  Discovery, search, title, person, collection, studio, network and watchlist calls were here once, as "not a discovery
  client" (#26, and the closed #34). That decision was reversed: they are planned under the discovery epic (#2039), in
  their own table below.
- Phase 9 (#36) is closed and deferred: one server done well comes first, and nothing in Phases 0
  to 8 depends on more than one.

## Endpoints

### Phase 0 — foundations

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `POST /auth/jellyfin` | Sign in using a Jellyfin username and password | — | v1.0.0 | yes | In place today. Checked on Emby 4.10.2.0 (`serverType` 3). |
| `POST /auth/local` | Sign in using a local account | v1.17.0 | v1.0.0 | yes | In place today. |
| `GET /auth/me` | Get logged-in user | v1.0.0 | v1.0.0 | yes | Server profile: variant, version, media server, sign-in modes, permissions. |
| `GET /movie/{movieId}` | Get movie details | v1.0.0 | v1.0.0 | yes | The status lookup the Service makes, and the whole film page behind the discovery flag (facts, including the collection's name, credits, the trailer, and Where to watch: the streaming and buy providers for the user's region, with their logos, in the server's order), and the whole cast and crew list behind its "See all". The television Movies hub reads it for the focused film: synopsis, length and age rating, once per title, behind the television discovery flag. The television title page reads it as the phone's film page does, over the same view model: the copy, the cast, the status and what is left to request. |
| `GET /movie/{movieId}/ratingscombined` | Get RT and IMDB movie ratings combined | v1.34.0 | v1.7.0 | yes | Rotten Tomatoes and IMDb scores on the film page and on the hub hero, only where the profile has `hasCombinedRatings`; a 404 means the server has neither. |
| `GET /person/{personId}` | Get person details | v1.0.0 | v1.0.0 | yes | The person page's profile: portrait, known-for department, dates with age at death, place, other names, gender and popularity where returned, the IMDb and homepage links, and biography. Returns no images beyond the portrait, so there is no gallery. |
| `GET /person/{personId}/combined_credits` | Get combined credits | v1.0.0 | v1.0.0 | yes | The person page's Known for and Crew rails, in the server's order, each with its rating and the server's status for the title. Each credit's `backdropPath` is read too: the TV person page takes its backdrop from the best-known credit that has one (most `voteCount`, then `popularity`, skipping adult titles and unnamed credits; the cast for a person known for acting, the crew otherwise), also read from each credit, since the person endpoint returns no image but the portrait. |
| `GET /movie/{movieId}/recommendations` | Get recommended movies | v1.0.0 | v1.0.0 | yes | The film page's "More like this" rail, first: recommendations, then similar titles, each title once; the television title page's More like this tab is the same list. |
| `GET /movie/{movieId}/similar` | Get similar movies | v1.0.0 | v1.0.0 | yes | The film page's "More like this" rail, after the recommendations. |
| `GET /settings/public` | Get public settings | v1.0.0 | v1.0.0 | yes | Server profile: variant, version, media server, sign-in modes, permissions; "what a visitor sees" on the general settings page. |
| `GET /status` | Get Seerr status | v1.15.0 | v1.0.0 | yes | Server profile: variant, version, media server, sign-in modes, permissions. |
| `GET /tv/{tvId}` | Get TV details | v1.0.0 | v1.0.0 | yes | The status lookup the Service makes, and the whole series page: seasons with their status per version, facts, people, the trailer, next episode, and Where to watch: the streaming and buy providers for the user's region, with their logos, in the server's order. The television Movies hub reads it for the focused series: synopsis, length and age rating, once per title, behind the television discovery flag. The television title page reads it as the phone's series page does, with the seasons tab, over the same view model. |
| `GET /tv/{tvId}/ratings` | Get TV ratings | v1.0.0 | v1.0.0 | yes | The Rotten Tomatoes score on the series page and on the hub hero, on every lineage; a 404 means the server has none. |
| `GET /tv/{tvId}/season/{seasonNumber}` | Get season details and episode list | v1.0.0 | v1.0.0 | yes | The selected season's first episodes on the series page, and the whole season on its own page. |
| `GET /tv/{tvId}/recommendations` | Get recommended TV series | v1.0.0 | v1.0.0 | yes | The series page's "More like this" rail, first: recommendations, then similar titles, each title once. |
| `GET /tv/{tvId}/similar` | Get similar TV series | v1.0.0 | v1.0.0 | yes | The series page's "More like this" rail, after the recommendations. |

### Phase 1 — hub, sign-in and settings

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `POST /auth/jellyfin/quickconnect/authenticate` | Authenticate with Quick Connect | — | v3.4.0 | yes | Quick Connect sign-in, Seerr 3.4+. |
| `GET /auth/jellyfin/quickconnect/check` | Check Quick Connect authorization status | — | v3.4.0 | yes | Quick Connect sign-in, Seerr 3.4+. |
| `POST /auth/jellyfin/quickconnect/initiate` | Initiate Jellyfin Quick Connect | — | v3.4.0 | yes | Quick Connect sign-in, Seerr 3.4+. |
| `POST /auth/logout` | Sign out and clear session cookie | v1.20.0 | v1.0.0 | yes | Disconnect ends the server session too, not only the local one. |
| `POST /auth/plex` | Sign in using a Plex token | v1.20.0 | v1.0.0 | yes | Plex sign-in over the plex.tv PIN flow, then this call with the token. |
| `POST /auth/reset-password` | Send a reset password email | v1.20.0 | v1.0.0 | yes | Forgot-password from the sign-in form (local accounts, email agent on). |
| `POST /auth/reset-password/{guid}` | Reset the password for a user | v1.20.0 | v1.0.0 |  | Forgot-password from the sign-in form (local accounts, email agent on). |
| `GET /backdrops` | Get backdrops of trending items | v1.27.0 | v1.1.0 | yes | Artwork behind the sign-in form. |
| `GET /issue/count` | Gets issue counts | v1.30.0 | v1.1.1 | yes | Hub counts; also the browsers' filter chips, and the open count in the host's attention badge. |
| `GET /request/count` | Gets request counts | v1.17.0 | v1.0.0 | yes | Hub counts; also the browsers' filter chips, and the pending count in the host's attention badge. |
| `GET /settings/about` | Get server stats | v1.5.0 | v1.0.0 | yes | Versions and totals on the hub, and the about page. |
| `GET /settings/jobs` | Get scheduled jobs | v1.0.0 | v1.0.0 | yes | The job rows on the Jobs & cache page, and the TV settings board's library scan (through `JobsViewModel.runWhenReady`). |
| `GET /settings/main` | Get main settings | v1.0.0 | v1.0.0 | yes | The Settings summary, and the general settings form. |
| `GET /settings/notifications/discord` | Get Discord notification settings | v1.0.0 | v1.0.0 | yes | Agent status on the hub, and the agent's page. |
| `GET /settings/notifications/email` | Get email notification settings | v1.0.0 | v1.0.0 | yes | Agent status on the hub, and the agent's page. |
| `GET /settings/radarr` | Get Radarr settings | v1.0.0 | v1.0.0 | yes | The Settings summary, the services page and the instance editor. |
| `GET /settings/sonarr` | Get Sonarr settings | v1.0.0 | v1.0.0 | yes | The Settings summary, the services page and the instance editor. |
| `GET /user/{userId}/quota` | Get quotas for a specific user | v1.22.0 | v1.0.0 | yes | The signed-in user's quota on the hub, and another user's on their page. The server allows it for the user themselves, or for an account holding both `MANAGE_USERS` and `MANAGE_REQUESTS`. |

### Phase 2 — requests

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `DELETE /media/{mediaId}` | Delete media item | v1.0.0 | v1.0.0 | yes | Clear data on the request page's Manage media sheet. |
| `DELETE /media/{mediaId}/file` | Delete media file | — | v1.5.0 | yes | Delete files on the request page's Manage media sheet, Jellyseerr 1.5+. |
| `GET /media/{mediaId}/watch_data` | Get watch data | v1.29.0 | v1.1.0 | yes | Watch data on the request page's Manage media sheet, for admins, where Tautulli answers. Demo mode answers it for two titles in its library, so the row can be seen; a Jellyfin server returns none, so that answer is the demo's own. |
| `POST /media/{mediaId}/{status}` | Update media status | v1.20.0 | v1.0.0 | yes | Mark as on the request page's Manage media sheet, per instance. |
| `GET /request` | Get all requests | v1.0.0 | v1.0.0 | yes |  |
| `POST /request` | Create new request | v1.0.0 | v1.0.0 | yes | The host's `SubmitRequest` and `SubmitAdvancedRequest`, and the in-app request sheet (the discovery title pages). Both read the status code through one function: 202 is nothing left to request, 409 is already requested. The sheet also reads the created request off the answer and puts it at the top of the opened Requests lists it belongs in. |
| `DELETE /request/{requestId}` | Delete request | v1.0.0 | v1.0.0 | yes |  |
| `GET /request/{requestId}` | Get MediaRequest | v1.0.0 | v1.0.0 | yes | The request page, including its destination and tags, on the phone; on TV, a request's page in its title's request sheet (the TV has no page of its own for a request). |
| `PUT /request/{requestId}` | Update MediaRequest | v1.17.0 | v1.0.0 | yes | Edit request: the season set and, with `REQUEST_ADVANCED`, the destination; also the host's `EditRequest`. |
| `POST /request/{requestId}/retry` | Retry failed request | v1.14.0 | v1.0.0 | yes |  |
| `POST /request/{requestId}/{status}` | Update a request's status | v1.20.0 | v1.0.0 | yes |  |
| `GET /service/radarr` | Get non-sensitive Radarr server list | v1.17.0 | v1.0.0 | yes | The advanced-request RPCs and the edit-request modal. |
| `GET /service/radarr/{radarrId}` | Get Radarr server quality profiles and root folders | v1.17.0 | v1.0.0 | yes | The advanced-request RPCs, the edit-request modal, and the exported Service's quality label on a request. |
| `GET /service/sonarr` | Get non-sensitive Sonarr server list | v1.17.0 | v1.0.0 | yes | The advanced-request RPCs and the edit-request modal. |
| `GET /service/sonarr/lookup/{tmdbId}` | Get series from Sonarr | v1.18.0 | v1.0.0 |  | The advanced-request RPCs and the edit-request modal. |
| `GET /service/sonarr/{sonarrId}` | Get Sonarr server quality profiles and root folders | v1.17.0 | v1.0.0 | yes | The advanced-request RPCs, the edit-request modal, and the exported Service's quality label on a request. |

### Phase 3 — issues

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `GET /issue` | Get all issues | v1.28.0 | v1.1.0 | yes | The issues browser, cached in Room and refreshed on open. |
| `POST /issue` | Create new issue | v1.28.0 | v1.1.0 | yes |  |
| `DELETE /issue/{issueId}` | Delete issue | v1.28.0 | v1.1.0 | yes | The issue page's actions sheet, behind a confirm; the cached row goes with it. |
| `GET /issue/{issueId}` | Get issue | v1.28.0 | v1.1.0 | yes | The issue page. |
| `POST /issue/{issueId}/comment` | Create a comment | v1.28.0 | v1.1.0 | yes | The issue page's composer, through the outbox. |
| `POST /issue/{issueId}/{status}` | Update an issue's status | v1.28.0 | v1.1.0 | yes | Resolve and Reopen on the issue page; the cached row moves with it. |
| `DELETE /issueComment/{commentId}` | Delete issue comment | v1.28.0 | v1.1.0 | yes | The issue page: own comments, or any as a manager. |
| `GET /issueComment/{commentId}` | Get issue comment | v1.28.0 | v1.1.0 |  |  |
| `PUT /issueComment/{commentId}` | Update issue comment | v1.28.0 | v1.1.0 | yes | The issue page: own comments, or any as a manager. |

### Phase 4 — users and blocklist

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `GET /blacklist` | Returns blocklisted items | — | v2.0.0 | yes | The blocklist browser, paged and searched, on Jellyseerr 2.x. |
| `POST /blacklist` | Add media to blocklist | — | v2.0.0 | yes | From the moderation sheet: decline or remove and block. |
| `DELETE /blacklist/{tmdbId}` | Remove media from blocklist | — | v2.0.0 | yes | Unblock from the browser's row, behind a confirm, and from a blocklisted title's status sheet on the film and series pages, which goes straight through (`TitlePageViewModel.unblock` and `SeriesPageViewModel.unblock`), for a viewer with `MANAGE_BLOCKLIST`. |
| `GET /blacklist/{tmdbId}` | Get media from blocklist | — | v2.0.0 |  | Not needed: the list payload carries everything a row shows. |
| `GET /blocklist` | Returns blocklisted items | — | v3.0.0 | yes | The blocklist browser, paged, searched and filtered by source; the hub's count. |
| `POST /blocklist` | Add media to blocklist | — | v3.0.0 | yes | From the moderation sheet: decline or remove and block. |
| `DELETE /blocklist/collection/{collectionId}` | Remove collection from blocklist | — | v3.2.0 | yes | The collection page's overflow (`CollectionPageViewModel.setBlocked`), shown only to a viewer with `MANAGE_BLOCKLIST` on a server that has the endpoint (`canBlockCollections`). Blocking asks first; unblocking goes straight through. Demo mode serves both. |
| `POST /blocklist/collection/{collectionId}` | Add collection to blocklist | — | v3.2.0 | yes | The collection page's overflow (`CollectionPageViewModel.setBlocked`), shown only to a viewer with `MANAGE_BLOCKLIST` on a server that has the endpoint (`canBlockCollections`). Blocking asks first; unblocking goes straight through. Demo mode serves both. |
| `DELETE /blocklist/{tmdbId}` | Remove media from blocklist | — | v3.0.0 | yes | Unblock from the browser's row, behind a confirm, and from a blocklisted title's status sheet on the film and series pages, which goes straight through (`TitlePageViewModel.unblock` and `SeriesPageViewModel.unblock`), for a viewer with `MANAGE_BLOCKLIST`. |
| `GET /blocklist/{tmdbId}` | Get media from blocklist | — | v3.0.0 |  | Not needed: the list payload carries everything a row shows. |
| `GET /settings/jellyfin/users` | Get Jellyfin Users | — | v1.1.0 | yes | The import picker on a Jellyfin or Emby server, filtered here to accounts not yet imported. Admin only, like all of `/settings`. Checked on Emby 4.10.2.0. |
| `GET /settings/plex/users` | Get Plex users | v1.29.0 | v1.1.0 | yes | The import picker on a Plex server; the server filters the known accounts. Admin only, like all of `/settings`. |
| `GET /user` | Get all users | v1.0.0 | v1.0.0 | yes | The hub's count; the users browser, cached in Room and refreshed on open. |
| `POST /user` | Create new user | v1.0.0 | v1.0.0 | yes | Create a local user from the users browser. |
| `PUT /user` | Update batch of users | v1.18.0 | v1.0.0 | yes | The users browser's bulk permission edit. |
| `POST /user/import-from-jellyfin` | Import all users from Jellyfin | — | v1.1.0 | yes | The import picker. |
| `POST /user/import-from-plex` | Import all users from Plex | v1.12.0 | v1.0.0 | yes | The import picker. |
| `GET /user/jellyfin/{jellyfinUserId}` | Get user by Jellyfin user ID | — | v3.3.0 |  | Not needed: the picker filters against the user list, which carries `jellyfinUserId`. |
| `DELETE /user/{userId}` | Delete user by ID | v1.0.0 | v1.0.0 | yes | The user page's actions, behind a confirm, under the server's own guard. |
| `GET /user/{userId}` | Get user by ID | v1.0.0 | v1.0.0 | yes | The user page. |
| `PUT /user/{userId}` | Update a user by user ID | v1.0.0 | v1.0.0 |  |  |
| `GET /user/{userId}/requests` | Get requests for a specific user | v1.20.0 | v1.0.0 | yes | The user page's requests, paged. |
| `DELETE /user/{userId}/settings/linked-accounts/jellyfin` | Remove the linked Jellyfin account for a user | — | v2.4.0 | yes | The user's own linked accounts page. |
| `POST /user/{userId}/settings/linked-accounts/jellyfin` | Link the provided Jellyfin account to the current user | — | v2.4.0 | yes | The user's own linked accounts page, by credentials. |
| `POST /user/{userId}/settings/linked-accounts/jellyfin/quickconnect` | Link Jellyfin/Emby account with Quick Connect | — | v3.4.0 | yes | The user's own linked accounts page, by an approved Quick Connect code. |
| `DELETE /user/{userId}/settings/linked-accounts/plex` | Remove the linked Plex account for a user | — | v2.4.0 | yes | The user's own linked accounts page. |
| `POST /user/{userId}/settings/linked-accounts/plex` | Link the provided Plex account to the current user | — | v2.4.0 | yes | The user's own linked accounts page, by the PIN flow's token. |
| `GET /user/{userId}/settings/main` | Get general settings for a user | v1.20.0 | v1.0.0 | yes | The user's general settings page. |
| `POST /user/{userId}/settings/main` | Update general settings for a user | v1.20.0 | v1.0.0 | yes | The user's general settings page. |
| `GET /user/{userId}/settings/notifications` | Get notification settings for a user | v1.20.0 | v1.0.0 | yes | The user's notifications page. |
| `POST /user/{userId}/settings/notifications` | Update notification settings for a user | v1.20.0 | v1.0.0 | yes | The user's notifications page. |
| `GET /user/{userId}/settings/password` | Get password page informatiom | v1.20.0 | v1.0.0 | yes | The user's password page. |
| `POST /user/{userId}/settings/password` | Update password for a user | v1.20.0 | v1.0.0 | yes | The user's password page. |
| `GET /user/{userId}/settings/permissions` | Get permission settings for a user | v1.20.0 | v1.0.0 | yes | The user's permissions page. |
| `POST /user/{userId}/settings/permissions` | Update permission settings for a user | v1.20.0 | v1.0.0 | yes | The user's permissions page; the cached browser row follows. |
| `GET /user/{userId}/watch_data` | Get watch data | v1.29.0 | v1.1.0 | yes | The user page, where the server returns it. |
| `GET /user/{userId}/watchlist` | Get the Plex watchlist for a specific user | v1.30.0 | v1.2.0 | yes | The user page's Watchlist carousel, where the server returns it, and on the viewer's own page the Watchlist row, whose count is the answer's `totalResults`. The row opens the existing watchlist grid. |

### Phase 8 — server administration

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `GET /overrideRule` | Get override rules | — | v2.2.0 | yes | The services page's rules, Jellyseerr 2.2+. |
| `POST /overrideRule` | Create override rule | — | v2.2.0 | yes | The rule editor. |
| `DELETE /overrideRule/{ruleId}` | Delete override rule by ID | — | v2.2.0 | yes | The rule editor's delete. |
| `PUT /overrideRule/{ruleId}` | Update override rule | — | v2.2.0 | yes | The rule editor. |
| `POST /overrideRule/advancedRequest` | Match override rules for an advanced request | — | develop |  | In Seerr `develop` only, not in v3.4.0. Not planned: the app does not call it. |
| `GET /settings/cache` | Get a list of active caches | v1.19.0 | v1.0.0 | yes | The Jobs & cache page. |
| `POST /settings/cache/dns/{dnsEntry}/flush` | Flush a specific DNS cache entry | — | v3.0.0 | yes | Flush on a DNS entry, on the Jobs & cache page. |
| `POST /settings/cache/{cacheId}/flush` | Flush a specific cache | v1.20.0 | v1.0.0 | yes | Flush on an API cache, on the Jobs & cache page. |
| `GET /settings/discover` | Get all discover sliders | v1.32.0 | v1.4.0 | yes | The slider list, and the one copy of it the editor and the discovery hubs share. A server without it gets the web client's default set. |
| `POST /settings/discover` | Batch update all sliders. | v1.32.0 | v1.4.0 | yes | Save on the slider list: the order and each switch, as one batch. |
| `POST /settings/discover/add` | Add a new slider | v1.32.0 | v1.4.0 | yes | Add a custom slider, on its own page. |
| `GET /settings/discover/reset` | Reset all discover sliders | v1.32.0 | v1.4.0 | yes | Reset to defaults on the slider list, behind a confirmation. |
| `DELETE /settings/discover/{sliderId}` | Delete slider by ID | v1.32.0 | v1.4.0 | yes | Delete on a custom slider's page. |
| `PUT /settings/discover/{sliderId}` | Update a single slider | v1.32.0 | v1.4.0 | yes | Save on a custom slider's page. |
| `GET /settings/jellyfin` | Get Jellyfin settings | — | v1.0.0 | yes | The media-server page on a Jellyfin or Emby server. Checked on Emby 4.10.2.0. |
| `POST /settings/jellyfin` | Update Jellyfin settings | — | v1.0.0 | yes | The media-server page's save. |
| `GET /settings/jellyfin/library` | Get Jellyfin libraries | — | v1.0.0 | yes | Library toggles (`enable=`) and re-read (`sync=`) on a released server. Checked on Emby 4.10.2.0. |
| `POST /settings/jellyfin/library/sync` | Sync Jellyfin libraries | — | develop | yes | Tried first for a library re-read; a 404 falls back to the `GET`. |
| `PUT /settings/jellyfin/library/{libraryId}` | Update a single Jellyfin library | — | develop | yes | Tried first for a library toggle; a 404 falls back to the `GET`. |
| `GET /settings/jellyfin/sync` | Get status of full Jellyfin library sync | — | v1.0.0 | yes | The scan's progress, polled while it runs. Checked on Emby 4.10.2.0. |
| `POST /settings/jellyfin/sync` | Start full Jellyfin library sync | — | v1.0.0 | yes | Start and cancel the scan. Start checked on Emby 4.10.2.0. |
| `POST /settings/jobs/{jobId}/cancel` | Cancel a specific job | v1.20.0 | v1.0.0 | yes | Cancel on a running job's row on the Jobs & cache page. |
| `POST /settings/jobs/{jobId}/run` | Invoke a specific job | v1.20.0 | v1.0.0 | yes | Run now on a job's row on the Jobs & cache page, and the TV settings board's library scan. |
| `POST /settings/jobs/{jobId}/schedule` | Modify job schedule | v1.27.0 | v1.1.0 | yes | The schedule dialog opened from a job row: the presets or a cron of the admin's own. |
| `GET /settings/logs` | Returns logs | v1.22.0 | v1.0.0 | yes | The logs page: paged, with the level filter and the search. |
| `POST /settings/main` | Update main settings | v1.0.0 | v1.0.0 | yes | The general settings form, and the default permissions page (which sends only those bits). |
| `POST /settings/main/regenerate` | Get main settings with newly-generated API key | v1.20.0 | v1.0.0 | yes | Regenerate on the general settings page; an API-key session reconnects with the new key. |
| `GET /settings/metadatas` | Get Metadata settings | — | v3.0.0 | yes | The metadata page. |
| `PUT /settings/metadatas` | Update Metadata settings | — | v3.0.0 | yes | Save on the metadata page. |
| `POST /settings/metadatas/test` | Test Provider configuration | — | v3.0.0 | yes | The test button on the metadata page, reaching the providers the draft would use. |
| `GET /settings/network` | Get network settings | — | v2.4.0 | yes | The network page. |
| `POST /settings/network` | Update network settings | — | v2.4.0 | yes | The network page. |
| `POST /settings/notifications/discord` | Update Discord notification settings | v1.0.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/discord/test` | Test Discord settings | v1.12.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `POST /settings/notifications/email` | Update email notification settings | v1.0.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/email/test` | Test email settings | v1.12.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/gotify` | Get Gotify notification settings | v1.29.0 | v1.1.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/gotify` | Update Gotify notification settings | v1.29.0 | v1.1.0 | yes | The agent's page. |
| `POST /settings/notifications/gotify/test` | Test Gotify settings | v1.29.0 | v1.1.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/lunasea` | Get LunaSea notification settings | v1.24.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/lunasea` | Update LunaSea notification settings | v1.24.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/lunasea/test` | Test LunaSea settings | v1.24.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/ntfy` | Get ntfy.sh notification settings | — | v2.6.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/ntfy` | Update ntfy.sh notification settings | — | v2.6.0 | yes | The agent's page. |
| `POST /settings/notifications/ntfy/test` | Test ntfy.sh settings | — | v2.6.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/pushbullet` | Get Pushbullet notification settings | v1.20.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/pushbullet` | Update Pushbullet notification settings | v1.20.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/pushbullet/test` | Test Pushbullet settings | v1.20.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/pushover` | Get Pushover notification settings | v1.16.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/pushover` | Update Pushover notification settings | v1.16.0 | v1.0.0 | yes | The agent's page. |
| `GET /settings/notifications/pushover/sounds` | Get Pushover sounds | v1.34.0 | v1.8.0 | yes | The sound picker on the Pushover page, read for the application token typed. |
| `POST /settings/notifications/pushover/test` | Test Pushover settings | v1.16.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/slack` | Get Slack notification settings | v1.14.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/slack` | Update Slack notification settings | v1.14.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/slack/test` | Test Slack settings | v1.14.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/telegram` | Get Telegram notification settings | v1.15.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/telegram` | Update Telegram notification settings | v1.15.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/telegram/test` | Test Telegram settings | v1.15.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/webhook` | Get webhook notification settings | v1.17.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/webhook` | Update webhook notification settings | v1.17.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/webhook/test` | Test webhook settings | v1.17.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/notifications/webpush` | Get Web Push notification settings | v1.24.0 | v1.0.0 | yes | The agents page, and the agent's page. |
| `POST /settings/notifications/webpush` | Update Web Push notification settings | v1.24.0 | v1.0.0 | yes | The agent's page. |
| `POST /settings/notifications/webpush/test` | Test Web Push settings | v1.24.0 | v1.0.0 | yes | The test button on the agent's page, sent through the draft as typed. |
| `GET /settings/plex` | Get Plex settings | v1.0.0 | v1.0.0 | yes | The media-server page on a Plex server. |
| `POST /settings/plex` | Update Plex settings | v1.0.0 | v1.0.0 | yes | The media-server page's save. |
| `GET /settings/plex/devices/servers` | Gets the user's available Plex servers | v1.18.0 | v1.0.0 | yes | The server picker on the media-server page. |
| `GET /settings/plex/library` | Get Plex libraries | v1.0.0 | v1.0.0 | yes | Library toggles (`enable=`) and re-read (`sync=`) on a released server. |
| `POST /settings/plex/library/sync` | Sync Plex libraries | — | develop | yes | Tried first for a library re-read; a 404 falls back to the `GET`. |
| `PUT /settings/plex/library/{libraryId}` | Update a single Plex library | — | develop | yes | Tried first for a library toggle; a 404 falls back to the `GET`. |
| `GET /settings/plex/sync` | Get status of full Plex library scan | v1.0.0 | v1.0.0 | yes | The scan's progress, polled while it runs. |
| `POST /settings/plex/sync` | Start full Plex library scan | v1.20.0 | v1.0.0 | yes | Start and cancel the scan. |
| `POST /settings/radarr` | Create Radarr instance | v1.0.0 | v1.0.0 | yes | The instance editor, new. |
| `POST /settings/radarr/test` | Test Radarr configuration | v1.0.0 | v1.0.0 | yes | The instance editor's test, which fills the destination pickers; also the rule editor's. |
| `DELETE /settings/radarr/{radarrId}` | Delete Radarr instance | v1.0.0 | v1.0.0 | yes | The instance editor's delete. |
| `PUT /settings/radarr/{radarrId}` | Update Radarr instance | v1.0.0 | v1.0.0 | yes | The instance editor, existing. |
| `GET /settings/radarr/{radarrId}/profiles` | Get available Radarr profiles | v1.0.0 | v1.0.0 |  |  |
| `POST /settings/sonarr` | Create Sonarr instance | v1.0.0 | v1.0.0 | yes | The instance editor, new. |
| `POST /settings/sonarr/test` | Test Sonarr configuration | v1.0.0 | v1.0.0 | yes | The instance editor's test, which fills the destination pickers; also the rule editor's. |
| `DELETE /settings/sonarr/{sonarrId}` | Delete Sonarr instance | v1.0.0 | v1.0.0 | yes | The instance editor's delete. |
| `PUT /settings/sonarr/{sonarrId}` | Update Sonarr instance | v1.0.0 | v1.0.0 | yes | The instance editor, existing. |
| `GET /settings/tautulli` | Get Tautulli settings | v1.29.0 | v1.1.0 | yes | The Tautulli page, beside a Plex server. |
| `POST /settings/tautulli` | Update Tautulli settings | v1.29.0 | v1.1.0 | yes | The Tautulli page's save. |
| `GET /status/appdata` | Get application data volume status | v1.19.0 | v1.0.0 | yes | The data directory on the about page, with the warning where it is not a mounted volume. |

### Planned: the discovery epic (#2039)

Each row is ticked in "Today" by the PR that covers it.

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `GET /certifications/movie` | Get movie certifications | — | v2.6.0 | yes | The grid's filter sheet: a country's age ratings for the content rating filter. |
| `GET /certifications/tv` | Get TV certifications | — | v2.6.0 | yes | The same, for shows. |
| `GET /collection/{collectionId}` | Get collection details | v1.14.0 | v1.0.0 | yes | The film page's collection rail: the collection's other films in release order, each with the status the server holds for it, behind the discovery flag. The server mounts it behind sign-in only, with no permission, so any signed-in user may read it. A failed read leaves the rail out; the page does not fail. Also the collection page (`CollectionPageViewModel`): the films in release order with the status the server holds for each, behind the discovery flag; a failed read is the page's error screen with Retry. |
| `GET /discover/genreslider/movie` | Get genre slider data for movies | v1.22.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/genreslider/tv` | Get genre slider data for TV series | v1.22.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/keyword/{keywordId}/movies` | Get movies from keyword | v1.9.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/movies` | Discover movies | v1.0.0 | v1.0.0 | yes | The hubs' popular row, and the "see all" grid: sorted by `sortBy` and narrowed by the filter parameters where the server has them (`docs/server-compatibility.md`); a server without them gets the dedicated routes and an unsorted grid. |
| `GET /discover/movies/genre/{genreId}` | Discover movies by genre | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/movies/language/{language}` | Discover movies by original language | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/movies/studio/{studioId}` | Discover movies by studio | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/movies/upcoming` | Upcoming movies | v1.0.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/trending` | Trending movies and TV | v1.0.0 | v1.0.0 | yes | The shared title lists: hubs and search, and Trending's own list, which sends `mediaType` and `timeWindow` to Seerr 3.2.0 and later. |
| `GET /discover/tv` | Discover TV shows | v1.0.0 | v1.0.0 | yes | The hubs' popular row, and the "see all" grid: sorted by `sortBy` and narrowed by the filter parameters where the server has them (`docs/server-compatibility.md`); a server without them gets the dedicated routes and an unsorted grid. |
| `GET /discover/tv/genre/{genreId}` | Discover TV shows by genre | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/tv/language/{language}` | Discover TV shows by original language | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/tv/network/{networkId}` | Discover TV shows by network | v1.21.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/tv/upcoming` | Discover Upcoming TV shows | v1.20.0 | v1.0.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /discover/watchlist` | Get the Plex watchlist. | v1.30.0 | v1.2.0 | yes | The shared title lists: hubs, the grid and search. |
| `GET /media` | Get media | v1.0.0 | v1.0.0 | yes | The hubs' Recently Added row (`filter=allavailable`, sorted by `mediaAdded`), where the server has it. |
| `GET /movie/{movieId}/ratings` | Get movie ratings | v1.0.0 | v1.0.0 |  | Planned under the discovery epic (#2039). |
| `GET /search` | Search for movies, TV shows, or people | v1.0.0 | v1.0.0 | yes | The Search tab: movies, series and people, paged, debounced, with the queries that found something kept on the device. A `tmdb:<id>` query is the server's own lookup and works the same way. The server's multi search never returns collections; the mapping would show one if it did. |
| `POST /watchlist` | Add media to watchlist | — | v1.6.0 | yes | The title and series pages' Watchlist button (`toggleWatchlist` on each view model), shown where the server can edit the list (`hasWatchlistEdit`: Jellyseerr 1.6 and later, never Overseerr). It requests nothing. Demo mode serves it. |
| `DELETE /watchlist/{tmdbId}` | Delete watchlist item | — | v1.6.0 | yes | The same button, taking the title off; it needs the media type as a query. Demo mode serves it. |

### Not planned

| Endpoint | What it does | Overseerr since | Jellyseerr / Seerr since | Today | Note |
|---|---|---|---|---|---|
| `GET /genres/movie` | Get list of official TMDB movie genres | v1.21.0 | v1.0.0 | yes | Names the genres of a Radarr override rule's condition, and of a search result in the Search tab. |
| `GET /genres/tv` | Get list of official TMDB movie genres | v1.21.0 | v1.0.0 | yes | Names the genres of a Sonarr override rule's condition, and of a search result in the Search tab. |
| `GET /keyword/{keywordId}` | Get keyword | v1.32.0 | v1.4.0 | yes | Names a blocklisted tag on the General settings page, and a keyword of an override rule. |
| `GET /languages` | Languages supported by TMDB | v1.20.0 | v1.0.0 | yes | The General settings page's language pickers: discover languages and blocklisted languages. |
| `GET /network/{networkId}` | Get TV network details | v1.21.0 | v1.0.0 | yes | Names the network a Discover slider holds as an id. |
| `GET /regions` | Regions supported by TMDB | v1.20.0 | v1.0.0 | yes | The General settings page's region pickers: discover region and blocklisted regions. |
| `GET /search/company` | Search for companies | v1.32.0 | v1.4.0 | yes | Finds the studio of a Discover slider, and fills the Studios chip of the title search with its logo and total. |
| `GET /search/keyword` | Search for keywords | v1.32.0 | v1.4.0 | yes | Finds tags to blocklist on the General settings page, and keywords for an override rule's condition. |
| `POST /settings/initialize` | Initialize application | v1.20.0 | v1.0.0 |  | The first-run wizard stays the web client's. |
| `GET /studio/{studioId}` | Get movie studio details | v1.21.0 | v1.0.0 | yes | Names the studio a Discover slider holds as an id. |
| `POST /user/registerPushSubscription` | Register a web push /user/registerPushSubscription | v1.24.0 | v1.0.0 |  | Web push is the PWA's transport; this app polls (Phase 5). |
| `DELETE /user/{userId}/pushSubscription/{endpoint}` | Delete user push subscription by key | v1.35.0 | v2.7.0 |  | Web push is the PWA's transport; this app polls (Phase 5). |
| `GET /user/{userId}/pushSubscription/{endpoint}` | Get web push notification settings for a user | v1.35.0 | v2.7.0 |  | Web push is the PWA's transport; this app polls (Phase 5). |
| `GET /user/{userId}/pushSubscriptions` | Get all web push notification settings for a user | v1.34.0 | v2.5.2 |  | Web push is the PWA's transport; this app polls (Phase 5). |
| `GET /watchproviders/movies` | Get watch provider movies | v1.32.0 | v1.4.0 | yes | The streaming providers a Discover movie slider and the grid's filter sheet pick from. |
| `GET /watchproviders/regions` | Get watch provider regions | v1.32.0 | v1.4.0 | yes | The General settings page's streaming region picker, and the filter sheet's. |
| `GET /watchproviders/tv` | Get watch provider series | v1.32.0 | v1.4.0 | yes | The streaming providers a Discover TV slider and the grid's filter sheet pick from. |