package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.ExternalScore
import com.binge.designsystem.component.WatchProviderUi
import com.binge.designsystem.tv.component.TvDetailProviderFilter
import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.template.TvDetailEpisode
import com.binge.designsystem.tv.template.TvDetailSeason
import com.binge.designsystem.tv.template.TvDetailTitle
import com.binge.designsystem.tv.template.TvKeyword
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.MovieDetails
import com.cooper.binge.companion.seerr.discover.title.SeasonInfo
import com.cooper.binge.companion.seerr.discover.title.SeriesDetails
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleExtras
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.cooper.binge.companion.seerr.discover.title.TitleProviders
import com.cooper.binge.companion.seerr.discover.title.TitleRequest
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.discover.title.EpisodesState
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.discover.title.WatchKind
import com.cooper.binge.companion.seerr.ui.discover.title.availableKinds
import com.cooper.binge.companion.seerr.ui.discover.title.detailEntries
import com.cooper.binge.companion.seerr.ui.discover.title.forKind
import com.cooper.binge.companion.seerr.ui.discover.title.labelRes
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.cooper.binge.companion.seerr.ui.discover.title.titleActionsModel
import com.cooper.binge.companion.seerr.ui.discover.title.toAvailability
import com.cooper.binge.companion.seerr.ui.discover.title.toExternalScores
import com.cooper.binge.companion.seerr.ui.discover.title.toManage
import com.cooper.binge.companion.seerr.ui.state.labelRes
import com.cooper.binge.companion.seerr.ui.tv.TvWatchHandOff
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val MINUTES_PER_HOUR = 60
private const val YEAR_LENGTH = 4

/** What a title's primary does: ask the server for [fourK] or the standard version, under [label]. Absent where there is nothing to ask for. */
internal class TvRequestAction(
    val label: String,
    val fourK: Boolean,
)

/** What a title's primary says where there is nothing to ask for: where the title stands. It opens the sheet that explains it. */
internal class TvStatusAction(
    val label: String,
    /** Whether the label reports a request that failed, which the details line then says too. */
    val failed: Boolean = false,
)

/** The watchlist toggle, where the server offers one: whether the title is on the list now. */
internal class TvWatchlistAction(
    val onList: Boolean,
)

/** A show's seasons as the Seasons tab draws them: the pills, the selected one, the episodes read so far, and a failed read. */
internal class TvSeasonsView(
    val seasons: List<TvDetailSeason>,
    val current: String,
    val episodes: List<TvDetailEpisode>,
    val failed: SeerrError?,
)

/** One tile of the Studios tab: the company, and what OK does on it, which is null where it opens nothing (a server that cannot list what a company made). */
internal class TvStudio(
    val company: TitleCompany,
    val onClick: (() -> Unit)? = null,
)

/** The collection a film belongs to, with the films it holds as the phone's rail has them: its id for the page, its films for the tab. */
internal class TvCollectionView(
    val id: Int,
    val name: String,
    val parts: List<TitleResult>,
    /** How many films the collection holds, the one being viewed included: the See-all card's count, since [parts] leaves that film out. */
    val total: Int = parts.size,
)

/**
 * A title's page as plain values, a film's or a show's alike: what the design system's page draws, the people and the titles for its
 * tabs, and the one request the primary makes. The two states map into it, so the page and its frames know no difference between them.
 */
internal class TvTitleView(
    val detail: TvDetailTitle,
    val info: List<TvInfoGroup>,
    val cast: List<TitlePerson>,
    /** The crew the Crew tab draws: the key crew first, then the rest in the server's order, held to [CREW_TAB_LIMIT] so See all stays within reach; empty leaves the tab out. */
    val crew: List<TitlePerson> = emptyList(),
    /** The Crew tab ends in See all: the crew holds people the tab does not show. */
    val crewSeeAll: Boolean = false,
    val similar: List<TitleResult>,
    val request: TvRequestAction?,
    val seasons: TvSeasonsView? = null,
    val status: TvStatusAction? = null,
    /** Where the title's request stands, as an action of its own beside a [request]: the sheet that retries, edits or deletes it. Null where [status] is the primary or nothing is on file. */
    val requestStatus: TvStatusAction? = null,
    val collection: TvCollectionView? = null,
    val watchlist: TvWatchlistAction? = null,
    /** Whether Block is offered: the account may manage the blocklist and the server holds nothing of the title. */
    val canBlock: Boolean = false,
    /** The genres as chips under the synopsis, each opening its grid. */
    val genres: List<TvKeyword> = emptyList(),
    /** The keywords as chips under the genres. */
    val keywords: List<TvKeyword> = emptyList(),
    /** The Studios tab's tiles: a film's production companies, or a show's networks and then its companies; empty leaves the tab out. */
    val studios: List<TvStudio> = emptyList(),
    /** The server's other ratings, as the TV Home hero draws them; the Details header holds them. */
    val scores: List<ExternalScore> = emptyList(),
    /** The Where to watch tab's tiers, Stream and Buy, each with its providers in the server's order; empty leaves the tab out. */
    val providers: List<TvDetailProviderFilter> = emptyList(),
    /** The line crediting the source of [providers], drawn under them. */
    val providersCredit: String? = null,
    /** Opening the title in the media server's TV app, where the title is in the library and an app answers; null leaves the page as it was. */
    val watch: TvWatchHandOff? = null,
) {
    /** Whether the row has a button for the status sheet, which the sheet hands focus back to as it closes. */
    val hasStatusButton: Boolean get() = if (watch != null) (requestStatus ?: status) != null else requestStatus != null && request != null
}

/** The film as the page draws it. A status the server holds of the title leads the meta line, since the page has no mark for one. */
@Composable
internal fun TitlePageUiState.Ready.toTvView(links: TvDetailLinks = TvDetailLinks()): TvTitleView {
    val actions = titleActionsModel(movie.standard, movie.fourK, movie.requests, movie.mayReport, movie.mayBlock)
    val resources = LocalContext.current.resources
    val locale = LocalConfiguration.current.locales[0]
    val runtime =
        movie.runtimeMinutes?.let {
            stringResource(DiscoverR.string.title_page_runtime, it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR)
        }
    val watch = rememberWatchHandOff(actions.primary.state, movie.mediaServer, movie.watchUrl)
    val request = requestAction(movie.canRequest, actions.primary.state, movie.standard, movie.fourK, series = false)
    val requestStatus = requestStatusAction(request, actions.primary.state, movie.requests)
    val status = requestStatus?.label?.takeIf { requestStatus.failed } ?: actions.primary.state.statusLabel()
    val scores = extras?.ratings.toExternalScores(resources, locale)
    val info = movie.detailEntries(resources, locale, onOpenCompany = null, onOpenPerson = null).toInfoGroups().withoutStudios(resources)
    return TvTitleView(
        detail = movie.toDetailTitle(facts = listOfNotNull(status, movie.year, runtime), scores = scores),
        info = info,
        cast = movie.cast,
        crew = crewTab(movie.keyCrew, movie.otherCrew),
        crewSeeAll = crewTabHasMore(movie.keyCrew, movie.otherCrew),
        similar = extras.similarTitles(),
        request = request,
        status = statusAction(request, actions.primary.state, movie.canRequest, alwaysShown = watch != null),
        requestStatus = requestStatus,
        watchlist = TvWatchlistAction(movie.onWatchlist).takeIf { movie.mayWatchlist },
        canBlock = actions.canBlock,
        collection =
            movie.collection?.takeIf { collectionParts.isNotEmpty() }?.let {
                TvCollectionView(it.id, it.name, collectionParts, collectionSize)
            },
        genres = genreChips(movie.genreTags, links.onOpenGenre),
        keywords = keywordChips(movie.keywords, movie.keywordsOpen, links.onOpenKeyword),
        studios = studioTiles(movie.studios, emptyList(), links.onOpenCompany.takeIf { movie.companiesOpen }),
        scores = scores,
        providers = movie.providers.providerFilters(resources),
        providersCredit = movie.providers.creditLine(resources),
        watch = watch,
    )
}

/** The show as the page draws it, with the seasons tab over the episodes the page has read. */
@Composable
internal fun SeriesPageUiState.Ready.toTvView(links: TvDetailLinks = TvDetailLinks()): TvTitleView {
    val actions = titleActionsModel(series.standard, series.fourK, series.requests, series.mayReport, series.mayBlock)
    val resources = LocalContext.current.resources
    val locale = LocalConfiguration.current.locales[0]
    val count = series.seasonCount?.let { pluralStringResource(DiscoverR.plurals.series_stat_seasons, it, it) }
    val watch = rememberWatchHandOff(actions.primary.state, series.mediaServer, series.watchUrl)
    val request = requestAction(series.canRequest, actions.primary.state, series.standard, series.fourK, series = true)
    val requestStatus = requestStatusAction(request, actions.primary.state, series.requests)
    val status = requestStatus?.label?.takeIf { requestStatus.failed } ?: actions.primary.state.statusLabel()
    val scores = extras?.ratings.toExternalScores(resources, locale)
    val info = series.detailEntries(resources, locale, onOpenCompany = null, onOpenPerson = null).toInfoGroups().withoutStudios(resources)
    return TvTitleView(
        detail = series.toDetailTitle(facts = listOfNotNull(status, series.firstAirYear, count), scores = scores),
        info = info,
        cast = series.cast,
        crew = crewTab(series.keyCrew, series.otherCrew),
        crewSeeAll = crewTabHasMore(series.keyCrew, series.otherCrew),
        similar = extras.similarTitles(),
        request = request,
        seasons = seasonsView(),
        status = statusAction(request, actions.primary.state, series.canRequest, alwaysShown = watch != null),
        requestStatus = requestStatus,
        watchlist = TvWatchlistAction(series.onWatchlist).takeIf { series.mayWatchlist },
        canBlock = actions.canBlock,
        genres = genreChips(series.genreTags, links.onOpenGenre),
        keywords = keywordChips(series.keywords, series.keywordsOpen, links.onOpenKeyword),
        studios = studioTiles(series.networks, series.studios, links.onOpenCompany.takeIf { series.companiesOpen }),
        scores = scores,
        providers = series.providers.providerFilters(resources),
        providersCredit = series.providers.creditLine(resources),
        watch = watch,
    )
}

/**
 * The primary where there is no request to make: the title's state, so the page always has one action and it says where things stand.
 * With Open leading the row, the status is an action of its own whatever there is to request ([alwaysShown]), so no action is lost.
 */
@Composable
private fun statusAction(
    request: TvRequestAction?,
    state: TitleState,
    canRequest: Boolean,
    alwaysShown: Boolean = false,
): TvStatusAction? = if (request == null || alwaysShown) TvStatusAction(stringResource(state.labelRes(canRequest))) else null

/**
 * The status as an action of its own, where the main action is a request and the title has one on file, so that request can still be
 * reached. It says what the request says: Failed for one that failed, else where the title stands. Null with nothing to ask for, where
 * the main action is the status already.
 */
@Composable
private fun requestStatusAction(
    request: TvRequestAction?,
    state: TitleState,
    requests: List<TitleRequest>,
): TvStatusAction? {
    val onFile = requests.toManage()
    if (request == null || onFile == null) return null
    val label =
        when {
            onFile.status == SeerrRequestStatusCode.Failed -> UiR.string.request_state_failed
            state == TitleState.Request || state == TitleState.Declined -> onFile.status?.labelRes() ?: state.labelRes()
            else -> state.labelRes()
        }
    return TvStatusAction(stringResource(label), failed = onFile.status == SeerrRequestStatusCode.Failed)
}

@Composable
private fun TitleState.statusLabel(): String? = toAvailability().statusStyle()?.let { stringResource(it.label) }

private fun MovieDetails.toDetailTitle(
    facts: List<String>,
    scores: List<ExternalScore>,
) = TvDetailTitle(
    title = title,
    logoUrl = null,
    backdropUrl = backdropUrl,
    overview = overview.orEmpty(),
    genres = genres,
    facts = facts,
    rating = voteAverage?.toFloat()?.takeIf { it > 0f },
    certification = certification,
    portraitUrl = null,
    scores = scores,
)

private fun SeriesDetails.toDetailTitle(
    facts: List<String>,
    scores: List<ExternalScore>,
) = TvDetailTitle(
    title = name,
    logoUrl = null,
    backdropUrl = backdropUrl,
    overview = overview.orEmpty(),
    genres = genres,
    facts = facts,
    rating = voteAverage?.toFloat()?.takeIf { it > 0f },
    certification = certification,
    scores = scores,
)

private fun TitleExtras?.similarTitles(): List<TitleResult> = this?.moreLikeThis.orEmpty().filter { it.kind.hasTvTitlePage() }

/**
 * The one request the primary makes, for the version and seasons still open to ask for; null where there is none, or the account may not
 * ask. The standard version goes first, so the 4K one is offered only once the standard has nothing left.
 */
@Composable
private fun requestAction(
    canRequest: Boolean,
    state: TitleState,
    standard: VersionState,
    fourK: VersionState?,
    series: Boolean,
): TvRequestAction? {
    val mayRequest = standard.mayRequest || fourK?.mayRequest == true
    if (!canRequest || !mayRequest || state == TitleState.Blocklisted) return null
    val asksFourK = !standard.mayRequest
    val untouched = state == TitleState.Request || state == TitleState.Declined
    val label =
        when {
            asksFourK -> stringResource(DiscoverR.string.request_sheet_submit_4k)
            !untouched && series -> stringResource(DiscoverR.string.title_sheet_request_remaining)
            else -> stringResource(DiscoverR.string.request_sheet_submit)
        }
    return TvRequestAction(label, asksFourK)
}

/**
 * Where the title can be watched in the server's region, as the tiers the tab filters by: the providers that stream it, then those that
 * sell it, each in the server's order and once. A tier with none is left out, and so is the whole list where there is none. The server
 * does not list rentals apart from purchases, so there is no Rent tier to draw.
 */
internal fun TitleProviders?.providerFilters(resources: Resources): List<TvDetailProviderFilter> {
    if (this == null || isEmpty) return emptyList()
    return availableKinds().map { kind ->
        val label =
            resources.getString(
                if (kind == WatchKind.Stream) DiscoverR.string.title_page_watch_stream else DiscoverR.string.title_page_watch_buy,
            )
        TvDetailProviderFilter(kind.name, label, forKind(kind).map { WatchProviderUi(it.id, it.name, it.logoUrl.orEmpty()) })
    }
}

/** The JustWatch credit the data needs, with the providers it names; null where there are none. */
internal fun TitleProviders?.creditLine(resources: Resources): String? =
    resources.getString(DiscoverR.string.title_page_justwatch).takeIf { this != null && !isEmpty }

/** Where the server holds a season: the standard version's word, or the 4K one's where only that has anything; null for a season nobody asked for. */
@Composable
private fun SeasonInfo.stateLabel(): String? =
    (standard.takeIf { it != TitleAvailability.None } ?: fourK)?.statusStyle()?.let { stringResource(it.label) }

@Composable
private fun SeriesPageUiState.Ready.seasonsView(): TvSeasonsView? {
    val listed = series.seasons
    if (listed.isEmpty()) return null
    val separator = stringResource(DiscoverR.string.series_season_separator)
    val states = listed.associate { it.number to it.stateLabel() }
    val pills =
        listed.map {
            val episodes = pluralStringResource(AdminR.plurals.request_episodes, it.episodeCount, it.episodeCount)
            TvDetailSeason(it.number, it.name, listOfNotNull(episodes, states[it.number]).joinToString(separator))
        }
    val current = selectedSeason ?: listed.first().number
    val episodes =
        listed.flatMap { season ->
            (this.episodes[season.number] as? EpisodesState.Ready)?.episodes.orEmpty().map { episode ->
                TvDetailEpisode(
                    key = "${season.number}-${episode.number}",
                    seasonKey = season.number.toString(),
                    episodeNumber = episode.number,
                    stillUrl = episode.stillUrl,
                    badge = episode.number.toString(),
                    focusedBadge = stringResource(AdminR.string.issue_affected_short, season.number, episode.number),
                    title = episode.name,
                    overview = episode.overview.orEmpty(),
                    rating = episode.rating,
                    facts = listOfNotNull(episode.airDate?.take(YEAR_LENGTH), states[season.number]),
                )
            }
        }
    return TvSeasonsView(pills, current.toString(), episodes, (this.episodes[current] as? EpisodesState.Error)?.error)
}

/** The facts without the studios and the networks, which have a tab of their own. */
private fun List<TvInfoGroup>.withoutStudios(resources: Resources): List<TvInfoGroup> {
    val own =
        setOf(
            resources.getString(DiscoverR.string.title_page_fact_studios),
            resources.getString(DiscoverR.string.series_fact_networks),
        )
    return filterNot { it.label in own }
}

/**
 * The Studios tab's tiles in the server's order: [first] (a film's studios, or a show's networks) and then [second] (a show's production
 * companies). A company that is also a network appears once, matched by name since the two are different TMDB lists. Only [first] opens a
 * grid, through [open] where it is given: a TV grid filters by network, so a show's production companies have none to open.
 */
internal fun studioTiles(
    first: List<TitleCompany>,
    second: List<TitleCompany>,
    open: ((TitleCompany) -> Unit)?,
): List<TvStudio> {
    val named = first.map { it.name.lowercase() }.toSet()
    return first.map { company -> TvStudio(company, open?.let { { it(company) } }) } +
        second.filter { it.name.lowercase() !in named }.map { TvStudio(it) }
}
