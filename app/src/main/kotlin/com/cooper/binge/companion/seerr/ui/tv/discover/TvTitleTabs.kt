package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import com.binge.designsystem.tv.component.TvDetailProvidersSection
import com.binge.designsystem.tv.template.TvCastCell
import com.binge.designsystem.tv.template.TvDetailCast
import com.binge.designsystem.tv.template.TvExpandingSingleRow
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.TitlePerson

/** People as portraits, each opening their page: the cast's, or the crew's with each one's job as the caption line. */
@Composable
internal fun TvPeopleTab(
    people: List<TitlePerson>,
    actions: TvTitlePageActions,
    onSeeAll: (() -> Unit)? = null,
) {
    TvDetailCast(
        people = people.map { TvCastCell(it.personId.toString(), it.name, it.role, it.photoUrl) },
        onCastClick = { index -> people.getOrNull(index)?.let { actions.onOpenPerson(TvPersonRef(it.personId)) } },
        onSeeAll = onSeeAll,
    )
}

/** The providers as logo tiles by tier, with the credit under them. The tab names the set, so the section has no title of its own. */
@Composable
internal fun TvProvidersTab(view: TvTitleView) {
    TvDetailProvidersSection(header = null, filters = view.providers, credit = view.providersCredit)
}

/**
 * The collection's films as the single expanding row, each opening its own page; the card at the end opens the collection's page, with its
 * overview and the whole of it. The films are in the order the server gave them, which is release order.
 */
@Composable
internal fun TvCollectionTab(
    collection: TvCollectionView,
    actions: TvTitlePageActions,
    rows: TvRowExtras,
) {
    TvTitleRow(
        titles = collection.parts,
        rows = rows,
        onOpen = { actions.onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) },
        onSeeAll = { actions.onOpenCollection(TvCollectionRef(collection.id)) },
        seeAllCount = collection.total,
    )
}

@Composable
internal fun TvSimilarTab(
    view: TvTitleView,
    actions: TvTitlePageActions,
    rows: TvRowExtras,
) {
    TvTitleRow(titles = view.similar, rows = rows, onOpen = { actions.onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) })
}

/** Titles as the single row the hubs and a person's credits use, built through the one card mapping, so a card reads the same on every page. */
@Composable
private fun TvTitleRow(
    titles: List<TitleResult>,
    rows: TvRowExtras,
    onOpen: (TitleResult) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    seeAllCount: Int? = null,
) {
    val resources = LocalResources.current
    val items =
        remember(titles, rows.ratings, resources) {
            titles.map { it.toTitleCard().toHubItem(resources) }.withDetailRatings(rows.ratings)
        }
    TvExpandingSingleRow(
        title = "",
        items = items,
        item = { it },
        onItemClick = { index, _ -> titles.getOrNull(index)?.let(onOpen) },
        extras = rows.extras,
        onNeedExtras = rows.onNeed,
        onSeeAll = onSeeAll,
        seeAllCount = seeAllCount,
    )
}

/**
 * The studios, or the networks and then the production companies, as tiles in the single row: the logo whole on a plate, else the name on
 * the same plate. A tile that opens a grid does so with its name in the route, so the grid's chip is there at once.
 */
@Composable
internal fun TvStudiosTab(
    studios: List<TvStudio>,
    rows: TvRowExtras,
) {
    TvExpandingSingleRow(
        title = "",
        items = studios,
        item = { it.toHubItem() },
        onItemClick = { _, studio -> studio.onClick?.invoke() },
        extras = rows.extras,
        onNeedExtras = rows.onNeed,
        tiles = true,
    )
}

private fun TvStudio.toHubItem() =
    TvHubItem(key = "company-${company.id}", title = company.name, posterUrl = null, rating = null, tileLogoUrl = company.logoUrl)
