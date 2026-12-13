package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.title.TitlePerson

/** How many people the Crew tab holds: a big film lists hundreds, mostly set dressers and stunt crew, and a strip that long is not a tab. */
internal const val CREW_TAB_LIMIT = 20

/** The people of the Crew tab: the key crew as the phone picks it, then everyone else in the server's order, one cell for each person. */
internal fun crewTab(
    key: List<TitlePerson>,
    others: List<TitlePerson>,
): List<TitlePerson> = (key + others).distinctBy { it.personId }.take(CREW_TAB_LIMIT)

/** Whether the crew holds more people than the Crew tab shows, which is when its See all card has something to add. */
internal fun crewTabHasMore(
    key: List<TitlePerson>,
    others: List<TitlePerson>,
): Boolean = (key + others).distinctBy { it.personId }.size > CREW_TAB_LIMIT
