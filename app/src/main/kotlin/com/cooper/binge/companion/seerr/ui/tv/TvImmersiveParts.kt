package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import com.binge.companion.sdk.attempt
import com.binge.designsystem.template.ScreenAction
import com.binge.designsystem.tv.template.TvHubRowFailure
import com.binge.designsystem.tv.template.TvImmersiveGrid
import com.binge.designsystem.tv.template.TvImmersiveHubSkeleton
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.state.messageRes
import kotlinx.coroutines.delay
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * A hub row's failure, while its list could not be read and it has nothing to show: the row then says so in its slot,
 * with a retry, rather than vanishing as an empty row does (#1537). Null while it has items or has not failed.
 */
@Composable
internal fun TvPagedRows<*>.hubFailure(onRetry: () -> Unit): TvHubRowFailure? {
    if (count > 0 || !refresh.isFailure) return null
    val message = if (refresh == TvLoadPhase.Denied) SeerrError.LocalNetworkDenied.messageRes() else R.string.tv_list_load_failed
    return TvHubRowFailure(message = stringResource(message), retryLabel = stringResource(UiR.string.action_try_again), onRetry = onRetry)
}

/**
 * What an immersive board shows when no row has anything: loading, that it could not load (with a retry), or
 * that there is nothing yet. [rows] are every row's pager, in any order. A whole-page message: the failed pages
 * hold focus on their Retry, and the empty page has no action, so under the bar it draws no focus sink and Down from the
 * bar stays on the tab. The page it hands over to, when rows arrive, is placed by the shell.
 */
@Composable
internal fun TvRowsFallback(
    rows: List<TvPagedRows<*>>,
    emptyBody: String,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
    emptyAction: ScreenAction? = null,
) {
    val denied = rows.any { it.refresh == TvLoadPhase.Denied }
    val failed = rows.any { it.refresh.isFailure }
    val loading = rows.any { it.refresh is TvLoadPhase.Loading }
    when {
        loading -> TvHubLoading(modifier)
        denied -> TvLocalNetworkDeniedPage(onRetry = onRetryLoad, modifier = modifier)
        failed ->
            TvMessagePage(
                body = stringResource(R.string.tv_list_load_failed),
                modifier = modifier,
                icon = Icons.Filled.Warning,
                primary = ScreenAction(stringResource(UiR.string.action_try_again), onRetryLoad),
            )
        else -> TvMessagePage(body = emptyBody, modifier = modifier, icon = Icons.Filled.Inbox, primary = emptyAction)
    }
}

/**
 * A see-all destination: every item behind a hub row, as a paged grid under the same backdrop, above Home.
 * Back closes it through [onBack]. [detailOpen] says a page opened from one of its cards is showing above it, so
 * that focus returns to the card the moment that page closes.
 */
@Composable
internal fun <T : Any> TvPagedGridScreen(
    heading: String,
    rows: TvPagedRows<T>,
    emptyBody: String,
    onRetryLoad: () -> Unit,
    onBack: () -> Unit,
    detailOpen: Boolean,
    artwork: @Composable (T) -> Unit,
    copy: @Composable ColumnScope.(T) -> Unit,
    emptyAction: ScreenAction? = null,
    cell: @Composable (item: T, isFocused: Boolean, onFocusChanged: (Boolean) -> Unit, cellModifier: Modifier) -> Unit,
) {
    BackHandler(onBack = onBack)
    val restoreFocus = remember { FocusRequester() }
    var detailWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(detailOpen) {
        if (detailOpen) {
            detailWasOpen = true
        } else if (detailWasOpen) {
            detailWasOpen = false
            attempt { restoreFocus.requestFocus() }
        }
    }
    if (rows.count > 0) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TvImmersiveGrid(
                heading = heading,
                count = rows.count,
                itemAt = rows.at,
                itemKey = rows.itemKey,
                artwork = artwork,
                copy = copy,
                rememberedCellModifier = Modifier.focusRequester(restoreFocus),
                // A see-all grid is shown above Home, so it claims focus itself and takes the full overscan margin.
                // Said here rather than read from the shell, so the frames and the tests host it the way it is shown.
                hosting = TvPageHosting.Overlay,
                cell = cell,
            )
        }
    } else {
        TvRowsFallback(
            rows = listOf(rows),
            emptyBody = emptyBody,
            onRetryLoad = onRetryLoad,
            emptyAction = emptyAction,
        )
    }
}

/**
 * What every hub-shaped destination shows while it loads: the design system's hub skeleton, where the rows will be.
 * One page for Home's whole wait, from the first read of the server to the first row, instead of a board's plate
 * and then a message page: each swap between those replaced the node that held focus, and the surface beneath opened and
 * closed under it. The skeleton has nothing focusable of its own, so the shell's one focus holder stays put
 * until the rows arrive and claim focus.
 */
@Composable
internal fun TvHubLoading(modifier: Modifier = Modifier) {
    TvImmersiveHubSkeleton(modifier = modifier, description = stringResource(AdminR.string.tv_loading))
}

/** How long a hub holds its loading page for rows that have nothing yet, before it shows what it has. */
internal const val TV_ROWS_REVEAL_TIMEOUT_MS = 4_000L

/** A row with nothing to show and a load in flight: it may yet hold items, or turn out empty. */
internal fun TvPagedRows<*>.isUnresolved(): Boolean = count == 0 && refresh is TvLoadPhase.Loading

/**
 * Whether a hub may show its rows: false until every row has items, or has finished loading (empty or failed), or
 * [TV_ROWS_REVEAL_TIMEOUT_MS] has passed. Rows that arrive one by one would otherwise lay out above the card focus had
 * already landed on, leaving the user several rows down. Rows with items cached count as settled, so a
 * return visit does not wait. Once true it stays true: a later refresh never brings the loading page back.
 */
@Composable
internal fun rememberRowsRevealed(rows: List<TvPagedRows<*>>): Boolean {
    var revealed by rememberSaveable { mutableStateOf(false) }
    if (!revealed && rows.none { it.isUnresolved() }) revealed = true
    if (!revealed) {
        LaunchedEffect(Unit) {
            delay(TV_ROWS_REVEAL_TIMEOUT_MS)
            revealed = true
        }
    }
    return revealed
}
