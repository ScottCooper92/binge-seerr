package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import com.cooper.binge.companion.seerr.ui.state.RequestStateTone

/** How many items a board's row shows before its see-all tile takes over. */
internal const val TV_ROW_ITEM_CAP = 20

/** Where a paged list is in a load, as the boards read it off the pager. */
internal sealed interface TvLoadPhase {
    data object Idle : TvLoadPhase

    data object Loading : TvLoadPhase

    /** Any failure, a rejected session included: the app-wide gate, not the list, moves a rejected session to sign-in. */
    data object Failed : TvLoadPhase

    /** The server is on the local network and Android has not let this app reach it: a failure that only the permission fixes (#1507). */
    data object Denied : TvLoadPhase
}

/** Whether the load failed, for whatever reason: [TvLoadPhase.Failed] or [TvLoadPhase.Denied]. */
internal val TvLoadPhase.isFailure: Boolean get() = this == TvLoadPhase.Failed || this == TvLoadPhase.Denied

/**
 * A paged list decomposed into a count and an accessor, so a board is reachable from a plain JVM test:
 * `collectAsLazyPagingItems` does not progress under a Compose test rule, and the accessor form is
 * what the thin entry wrapper supplies from the real pager.
 */
internal class TvPagedRows<T>(
    val count: Int,
    val at: (Int) -> T?,
    /** A stable key per index, read without paging the row in; the index itself where nothing better exists. */
    val itemKey: (Int) -> Any = { it },
    val refresh: TvLoadPhase = TvLoadPhase.Idle,
    val append: TvLoadPhase = TvLoadPhase.Idle,
)

/** A request or issue state, as a colour the TV theme has: what needs a hand is tertiary, what went wrong is error. */
@Composable
internal fun RequestStateTone.tvColor(): Color =
    when (this) {
        RequestStateTone.Pending -> MaterialTheme.colorScheme.tertiary
        RequestStateTone.Active -> MaterialTheme.colorScheme.primary
        RequestStateTone.Success -> MaterialTheme.colorScheme.onSurface
        RequestStateTone.Declined, RequestStateTone.Blocked -> MaterialTheme.colorScheme.error
    }
