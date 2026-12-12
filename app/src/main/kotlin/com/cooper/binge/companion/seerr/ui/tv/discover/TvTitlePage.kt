package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.component.TvSideSheetRows
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import com.binge.companion.sdk.attempt
import com.binge.designsystem.tv.component.TvDetailAction
import com.binge.designsystem.tv.component.TvDetailActionRow
import com.binge.designsystem.tv.template.TV_DETAIL_LOADING_TITLE
import com.binge.designsystem.tv.template.TvCastCell
import com.binge.designsystem.tv.template.TvDetailCaption
import com.binge.designsystem.tv.template.TvDetailCast
import com.binge.designsystem.tv.template.TvDetailEpisodes
import com.binge.designsystem.tv.template.TvDetailLoading
import com.binge.designsystem.tv.template.TvDetailOverview
import com.binge.designsystem.tv.template.TvDetailSlotCarousel
import com.binge.designsystem.tv.template.TvDetailTab
import com.binge.designsystem.tv.template.TvDetailTitle
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.TvSlotCarouselSeeAll
import com.binge.designsystem.tv.template.TvTitleDetailPage
import com.binge.designsystem.tv.template.tvDetailLoadingTabs
import com.binge.designsystem.tv.theme.TvButtonStyle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.binge.designsystem.R as DesR
import com.binge.designsystem.tv.R as TvR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val DETAILS = "details"
private const val CAST = "cast"
private const val COLLECTION = "collection"
private const val COLLECTION_PEEK = 3
private const val SEASONS = "seasons"
private const val MORE_LIKE_THIS = "more"
private const val POSTER_ASPECT = 2f / 3f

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
    val onOpenPerson: (TvPersonRef) -> Unit = {},
    val onOpenCollection: (TvCollectionRef) -> Unit = {},
    val onSelectSeason: (Int) -> Unit = {},
    val onRetryEpisodes: () -> Unit = {},
    val onToggleWatchlist: () -> Unit = {},
    val onBlock: () -> Unit = {},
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
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false,
    initialTabKey: String? = null,
    notice: TvPageNotice? = null,
    episodesFocus: FocusRequester = remember { FocusRequester() },
) {
    val seasonsLabel = stringResource(DiscoverR.string.request_sheet_seasons)
    val detailsLabel = stringResource(DiscoverR.string.title_page_details)
    val castLabel = stringResource(DiscoverR.string.title_page_cast)
    val moreLabel = stringResource(DiscoverR.string.title_page_more_like_this)
    val collectionLabel = stringResource(R.string.tv_title_collection)
    val tabs =
        listOfNotNull(
            view.seasons?.let { seasons -> TvDetailTab(SEASONS, seasonsLabel) { TvSeasonsTab(view, seasons, actions, episodesFocus) } },
            TvDetailTab(DETAILS, detailsLabel) {
                TvDetailOverview(view.detail, view.info, keywordsLabel = stringResource(DiscoverR.string.title_page_keywords), keywords = view.keywords)
            },
            view.cast.takeIf { it.isNotEmpty() }?.let { cast ->
                TvDetailTab(CAST, castLabel) {
                    TvDetailCast(
                        people = cast.map { TvCastCell(it.personId.toString(), it.name, it.role, it.photoUrl) },
                        onCastClick = { index -> cast.getOrNull(index)?.let { actions.onOpenPerson(TvPersonRef(it.personId)) } },
                    )
                }
            },
            view.collection?.let { collection -> TvDetailTab(COLLECTION, collectionLabel) { TvCollectionTab(collection, actions) } },
            view.similar.takeIf { it.isNotEmpty() }?.let { TvDetailTab(MORE_LIKE_THIS, moreLabel) { TvSimilarTab(view, actions) } },
        )
    val primary =
        view.request?.let { request -> TvDetailAction(request.label, Icons.Filled.Add, { actions.onRequest(request) }, isPrimary = true) }
            ?: view.status?.let { status -> TvDetailAction(status.label, Icons.Filled.Info, actions.onStatus, isPrimary = true) }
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
                { retryFromHere(focusManager, hasPrimary = listOfNotNull(primary, watchlist, block).isNotEmpty(), n) },
            )
        }
    val row = listOfNotNull(primary, watchlist, block, retry)
    // Block leaves the row once it has gone through, and focus on it would go with it, so focus is handed to the row's entry as it goes.
    var hadBlock by remember { mutableStateOf(view.canBlock) }
    LaunchedEffect(view.canBlock) {
        if (hadBlock && !view.canBlock) attempt { actionsFocus.requestFocus() }
        hadBlock = view.canBlock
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
        if (row.isNotEmpty()) TvDetailActionRow(actions = row, entryFocus = actionsFocus)
    }
    // PROTOTYPE: at page level, so the sheet covers the full height rather than the tab's area.
    TvDetailPickerSheet()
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
 * The collection's films as a strip, each opening its own page; the card at the end opens the collection's page, with its overview and the
 * whole of it. The films are in the order the server gave them, which is release order.
 */
@Composable
private fun TvCollectionTab(
    collection: TvCollectionView,
    actions: TvTitlePageActions,
) {
    val parts = collection.parts
    TvDetailSlotCarousel(
        items = parts,
        key = { "${it.kind.name}:${it.tmdbId}" },
        aspect = POSTER_ASPECT,
        slotHeight = dimensionResource(TvR.dimen.tv_detail_cast_slot_height),
        stripHeight = dimensionResource(TvR.dimen.tv_detail_cast_strip_height),
        onClick = { index -> parts.getOrNull(index)?.let { actions.onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) } },
        image = { title -> TvPosterImage(title) },
        caption = { title -> TvDetailCaption(title.name, title.captionLine()) },
        seeAll =
            TvSlotCarouselSeeAll(
                label = stringResource(DesR.string.gallery_see_all),
                peek = parts.filter { it.artworkPath != null }.take(COLLECTION_PEEK).map { part -> { TvPosterImage(part) } },
                onClick = { actions.onOpenCollection(TvCollectionRef(collection.id)) },
            ),
    )
}

@Composable
private fun TvPosterImage(title: TitleResult) {
    AsyncImage(
        model = title.artworkPath?.toTmdbPosterUrl(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun TvSimilarTab(
    view: TvTitleView,
    actions: TvTitlePageActions,
) {
    TvDetailSlotCarousel(
        items = view.similar,
        key = { "${it.kind.name}:${it.tmdbId}" },
        aspect = POSTER_ASPECT,
        slotHeight = dimensionResource(TvR.dimen.tv_detail_cast_slot_height),
        stripHeight = dimensionResource(TvR.dimen.tv_detail_cast_strip_height),
        onClick = { index -> view.similar.getOrNull(index)?.let { actions.onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) } },
        image = { title -> TvPosterImage(title) },
        caption = { title -> TvDetailCaption(title.name, title.captionLine()) },
    )
}

/** The quieter line under a related title's name: its year, and where the server holds it where it does, since the poster has no mark. */
@Composable
private fun TitleResult.captionLine(): String? {
    val state = availability.statusStyle()?.let { stringResource(it.label) }
    return listOfNotNull(year, state).joinToString(stringResource(DiscoverR.string.series_season_separator)).ifEmpty { null }
}


/** PROTOTYPE: lists the values of a fact with several, each opening what it links to. */
@Composable
private fun TvDetailPickerSheet() {
    val pick = TvDetailPicker.state.value ?: return
    com.binge.designsystem.tv.component.TvSideSheetStack(root = "pick", onDismissRequest = TvDetailPicker::close) { nav ->
        com.binge.designsystem.tv.component.TvSideSheetTitle(pick.first)
        TvSideSheetRows {
            pick.second.forEach { value ->
                com.binge.designsystem.tv.component.TvSideSheetRow(
                    label = value.text,
                    onClick = { TvDetailPicker.close(); value.onClick?.invoke() },
                    enabled = value.onClick != null,
                    opensPage = true,
                    modifier = nav.row(value.text),
                )
            }
        }
    }
}
