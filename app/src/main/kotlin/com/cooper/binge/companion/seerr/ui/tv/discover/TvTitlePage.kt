package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import com.binge.companion.sdk.attempt
import com.binge.designsystem.tv.component.TvDetailAction
import com.binge.designsystem.tv.component.TvDetailActionRow
import com.binge.designsystem.tv.template.TV_DETAIL_LOADING_TITLE
import com.binge.designsystem.tv.template.TvDetailEpisodes
import com.binge.designsystem.tv.template.TvDetailLoading
import com.binge.designsystem.tv.template.TvDetailOverview
import com.binge.designsystem.tv.template.TvDetailOverviewLayout
import com.binge.designsystem.tv.template.TvDetailTab
import com.binge.designsystem.tv.template.TvDetailTitle
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvTitleDetailPage
import com.binge.designsystem.tv.template.tvDetailLoadingTabs
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.requests.text
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import kotlinx.coroutines.android.awaitFrame
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val DETAILS = "details"
private const val CAST = "cast"
private const val CREW = "crew"
private const val PROVIDERS = "providers"
private const val STUDIOS = "studios"
private const val COLLECTION = "collection"
private const val SEASONS = "seasons"
private const val MORE_LIKE_THIS = "more"

/** A message the page keeps in place after a call failed, with the one action that tries it again. */
internal class TvPageNotice(
    val message: String,
    val onRetry: () -> Unit,
)

/** What the page asks of the screen around it: a request, its status, another title's, a person's or a collection's page, a season's episodes. */
internal class TvTitlePageActions(
    val onRequest: (TvRequestAction) -> Unit,
    val onOpenTitle: (TvTitleRef) -> Unit,
    val onStatus: () -> Unit = {},
    /** The status action beside a request: the status sheet, opened directly, where the primary would open the request's form. */
    val onOpenRequestStatus: () -> Unit = {},
    val onOpenPerson: (TvPersonRef) -> Unit = {},
    val onOpenCollection: (TvCollectionRef) -> Unit = {},
    /** The See all card at the end of the Crew tab: the whole crew by department. */
    val onSeeAllCrew: () -> Unit = {},
    val onSelectSeason: (Int) -> Unit = {},
    val onRetryEpisodes: () -> Unit = {},
    val onToggleWatchlist: () -> Unit = {},
    val onBlock: () -> Unit = {},
    /** The Open button that leads the row where the title opens in the media server's app. */
    val onWatch: () -> Unit = {},
    /** A request asked for from an episode: the sheet it opens hands focus back to that episode, not to the primary. */
    val onRequestFromEpisode: (TvRequestAction) -> Unit = onRequest,
)

/**
 * A title's page on the design system's detail page: the backdrop and copy over the action row, and the tabs along the foot that open onto
 * the seasons of a show, the details, the cast and what is like it. Requesting is the primary action, drawn only while there is something
 * to ask for; a title's status leads its meta line, since the page has no mark for it. [actionsFocus] is where arrival lands, and where
 * the request's sheet hands focus back to.
 */
@Composable
internal fun TvTitlePage(
    view: TvTitleView,
    actions: TvTitlePageActions,
    actionsFocus: FocusRequester,
    rows: TvRowExtras = TvRowExtras.None,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false,
    initialTabKey: String? = null,
    notice: TvPageNotice? = null,
    episodesFocus: FocusRequester = remember { FocusRequester() },
    statusFocus: FocusRequester = remember { FocusRequester() },
) {
    val seasonsLabel = stringResource(DiscoverR.string.request_sheet_seasons)
    val detailsLabel = stringResource(DiscoverR.string.title_page_details)
    val castLabel = stringResource(DiscoverR.string.title_page_cast)
    val crewLabel = stringResource(DiscoverR.string.title_credits_crew)
    val providersLabel = stringResource(DiscoverR.string.title_page_where_to_watch)
    val studiosLabel = stringResource(R.string.tv_title_studios)
    val moreLabel = stringResource(DiscoverR.string.title_page_more_like_this)
    val genresLabel = stringResource(DiscoverR.string.grid_filter_genres)
    val keywordsLabel = stringResource(DiscoverR.string.title_page_keywords)
    val collectionLabel = stringResource(R.string.tv_title_collection)
    val tabs =
        listOfNotNull(
            view.seasons?.let { seasons -> TvDetailTab(SEASONS, seasonsLabel) { TvSeasonsTab(view, seasons, actions, episodesFocus) } },
            TvDetailTab(DETAILS, detailsLabel) {
                TvDetailOverview(
                    title = view.detail,
                    infoGroups = view.info,
                    layout = TvDetailOverviewLayout.Chips,
                    scores = view.scores,
                    genresLabel = genresLabel,
                    genres = view.genres,
                    keywordsLabel = keywordsLabel,
                    keywords = view.keywords,
                )
            },
            view.cast.takeIf { it.isNotEmpty() }?.let { cast -> TvDetailTab(CAST, castLabel) { TvPeopleTab(cast, actions) } },
            view.crew.takeIf { it.isNotEmpty() }?.let { crew ->
                TvDetailTab(CREW, crewLabel) { TvPeopleTab(crew, actions, actions.onSeeAllCrew.takeIf { view.crewSeeAll }) }
            },
            view.providers.takeIf { it.isNotEmpty() }?.let { TvDetailTab(PROVIDERS, providersLabel) { TvProvidersTab(view) } },
            view.studios.takeIf { it.isNotEmpty() }?.let { studios -> TvDetailTab(STUDIOS, studiosLabel) { TvStudiosTab(studios, rows) } },
            view.collection?.let { collection -> TvDetailTab(COLLECTION, collectionLabel) { TvCollectionTab(collection, actions, rows) } },
            view.similar.takeIf { it.isNotEmpty() }?.let { TvDetailTab(MORE_LIKE_THIS, moreLabel) { TvSimilarTab(view, actions, rows) } },
        )
    val row = titleActionRow(view, actions, statusFocus, notice)
    // A button that leaves the row (Block once it has gone through, a request once all is asked for) takes focus with it. When the row's
    // buttons change while focus was in the row and it is no longer there once they have, it goes to the row's entry. Focus on a button
    // that is still there is left alone.
    var rowFocused by remember { mutableStateOf(false) }
    val buttons = row.map { it.label }
    val focusedBeforeChange = remember(buttons) { rowFocused }
    LaunchedEffect(buttons) {
        awaitFrame()
        if (focusedBeforeChange && !rowFocused) attempt { actionsFocus.requestFocus() }
    }
    TvTitleDetailPage(
        title = view.detail.withNotice(notice),
        tabs = tabs,
        actionsFocus = actionsFocus,
        hasActions = row.isNotEmpty(),
        modifier = modifier,
        initialExpanded = initialExpanded,
        initialTabKey = initialTabKey,
        loadingHasActions = false,
    ) {
        if (row.isNotEmpty()) {
            TvDetailActionRow(actions = row, entryFocus = actionsFocus, modifier = Modifier.onFocusChanged { rowFocused = it.hasFocus })
        }
    }
}

/** A retry clears its own notice and the button leaves the row with it, so focus steps Left to the primary first rather than being lost. */
private fun retryFromHere(
    focusManager: FocusManager,
    hasPrimary: Boolean,
    notice: TvPageNotice,
) {
    if (hasPrimary) focusManager.moveFocus(FocusDirection.Left)
    notice.onRetry()
}

/** The notice leads the meta line, where the page has room for words, so a failed call is said in place and not in a toast. */
private fun TvDetailTitle.withNotice(notice: TvPageNotice?): TvDetailTitle =
    if (notice == null) {
        this
    } else {
        TvDetailTitle(
            title = title,
            logoUrl = logoUrl,
            backdropUrl = backdropUrl,
            overview = overview,
            genres = genres,
            facts = listOf(notice.message) + facts,
            rating = rating,
            certification = certification,
            portraitUrl = portraitUrl,
            portraitTint = portraitTint,
        )
    }

/**
 * The page while its title loads: the design system's loading page over the tabs the loaded page opens with, which stay focusable. There is
 * no action to draw yet, so arrival rests on the tabs.
 */
@Composable
internal fun TvTitleLoadingPage(
    actionsFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val detailsLabel = stringResource(DiscoverR.string.title_page_details)
    TvTitleDetailPage(
        title = TV_DETAIL_LOADING_TITLE,
        tabs = tvDetailLoadingTabs(DETAILS to detailsLabel),
        actionsFocus = actionsFocus,
        hasActions = false,
        modifier = modifier,
        loading = TvDetailLoading,
        loadingHasActions = false,
    ) {}
}

@Composable
private fun TvSeasonsTab(
    view: TvTitleView,
    seasons: TvSeasonsView,
    actions: TvTitlePageActions,
    episodesFocus: FocusRequester,
) {
    // A failed season read stands in the tab with its own Retry, so the strip is never an empty, unexplained row.
    val failed = seasons.failed
    if (failed != null) {
        TvSeerrErrorPage(failed, actions.onRetryEpisodes, hosting = TvPageHosting.Overlay)
        return
    }
    TvDetailEpisodes(
        title = view.detail,
        seasons = seasons.seasons,
        currentSeason = seasons.current,
        onSeasonChange = { key -> key.toIntOrNull()?.let(actions.onSelectSeason) },
        episodes = seasons.episodes,
        // OK on an episode asks for what is still open, as the primary does: the sheet it opens holds the seasons to tick.
        onEpisodeClick = { view.request?.let(actions.onRequestFromEpisode) },
        // The sheet's closer asks for this to return to the episode that opened it. The emulator lands on that episode; a direct request for
        // focus on the JVM lands on the first season pill, which is why no test covers the return.
        modifier = Modifier.focusRequester(episodesFocus),
    )
}

/**
 * The buttons of the page's action row, in order: the primary (Open where the title opens in the media server's app, else the request or
 * the status), what can still be requested, the status, the watchlist, Block, and Try again after a failed call.
 */
@Composable
private fun titleActionRow(
    view: TvTitleView,
    actions: TvTitlePageActions,
    statusFocus: FocusRequester,
    notice: TvPageNotice?,
): List<TvDetailAction> {
    val watchHandOff = view.watch
    val primary =
        if (watchHandOff != null) {
            TvDetailAction(watchHandOff.label.text(), Icons.Filled.PlayArrow, actions.onWatch, isPrimary = true)
        } else {
            view.request?.let { request ->
                TvDetailAction(request.label, Icons.Filled.Add, { actions.onRequest(request) }, isPrimary = true)
            }
                ?: view.status?.let { status -> TvDetailAction(status.label, Icons.Filled.Info, actions.onStatus, isPrimary = true) }
        }
    // With Open leading, what can still be asked for follows it as a button of its own.
    val request =
        view.request?.takeIf { watchHandOff != null }?.let { request ->
            TvDetailAction(request.label, Icons.Filled.Add, { actions.onRequest(request) }, showLabel = true)
        }
    // After the primary, so arrival still lands on it; the status sheet hands focus back to this one when it was opened from here. With Open
    // leading it is always there, so a title with nothing left to ask for keeps the sheet.
    val requestStatus =
        (
            if (watchHandOff !=
                null
            ) {
                view.requestStatus ?: view.status
            } else {
                view.requestStatus?.takeIf { view.request != null }
            }
        )?.let { status ->
            TvDetailAction(status.label, Icons.Filled.Info, actions.onOpenRequestStatus, showLabel = true, focusRequester = statusFocus)
        }
    val watchlist =
        view.watchlist?.let { list ->
            val label =
                stringResource(
                    if (list.onList) DiscoverR.string.title_page_watchlist_remove else DiscoverR.string.title_page_watchlist_add,
                )
            TvDetailAction(label, if (list.onList) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, actions.onToggleWatchlist)
        }
    // Block is reversible, so it is an outline, and it comes last among the actions; a confirm stands between it and the server.
    val block =
        TvDetailAction(
            stringResource(DiscoverR.string.title_page_action_block),
            Icons.Filled.Block,
            actions.onBlock,
            showLabel = true,
            style = TvButtonStyle.DestructiveOutline,
        ).takeIf { view.canBlock }
    val focusManager = LocalFocusManager.current
    val retry =
        notice?.let { n ->
            TvDetailAction(
                stringResource(UiR.string.action_try_again),
                Icons.Filled.Refresh,
                {
                    retryFromHere(
                        focusManager,
                        hasPrimary = listOfNotNull(primary, request, requestStatus, watchlist, block).isNotEmpty(),
                        n,
                    )
                },
            )
        }
    return listOfNotNull(primary, request, requestStatus, watchlist, block, retry)
}
