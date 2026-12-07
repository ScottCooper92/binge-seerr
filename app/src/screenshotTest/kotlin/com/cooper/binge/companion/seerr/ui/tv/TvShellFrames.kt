package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester

/** The TV shell as a frame draws it: the bar over [content], on [tab] (the start tab by default), with nothing open. */
@Composable
internal fun PreviewTabShell(
    account: TvTopBarAccount,
    tabs: List<TvTab> = listOf(TvTab.Requests, TvTab.Issues),
    tab: TvTab = TvTab.Requests,
    content: @Composable () -> Unit,
) {
    TvTabShell(
        tab = tab,
        tabs = tabs,
        home = TvTab.Requests,
        onSelectTab = {},
        sheetOpen = false,
        onOpenSheet = {},
        onCloseSheet = {},
        account = account,
        contentRequester = remember { FocusRequester() },
    ) { content() }
}
