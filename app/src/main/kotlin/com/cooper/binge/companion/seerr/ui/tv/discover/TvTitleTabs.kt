package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import com.binge.designsystem.tv.component.TvDetailProvidersSection
import com.binge.designsystem.tv.template.TvCastCell
import com.binge.designsystem.tv.template.TvDetailCast
import com.binge.designsystem.tv.template.TvExpandingSingleRow
import com.binge.designsystem.tv.template.TvHubItem
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.binge.designsystem.tv.R as TvR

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
    // Two tiers name themselves in the chips; a lone one has no chip, so its name is the section's header and nothing reads as streaming
    // where it is for sale. The section starts where the other tabs' rows do.
    TvDetailProvidersSection(
        header = view.providers.singleOrNull()?.label,
        filters = view.providers,
        credit = view.providersCredit,
        modifier = Modifier.padding(top = providersTopInset()),
    )
}

/**
 * Where the Where to watch section starts: where the other tabs' rows do, the height the detail page's top fade used to cover. The fade now
 * follows the scroll and has none at rest, so this is the rows' own start, which leaves a focus ring the room it has on them.
 */
@Composable
internal fun providersTopInset(): Dp = dimensionResource(TvR.dimen.tv_detail_top_fade)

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

/** The cards of a title row: the one card mapping, then filled from the details the cache holds. */
internal fun List<TitleResult>.toRowItems(
    resources: Resources,
    answers: Map<String, HubTitleExtras?>,
): List<TvHubItem> = map { it.toTitleCard().toHubItem(resources) }.withDetails(answers)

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
        remember(titles, rows.answers, resources) {
            titles.toRowItems(resources, rows.answers)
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
