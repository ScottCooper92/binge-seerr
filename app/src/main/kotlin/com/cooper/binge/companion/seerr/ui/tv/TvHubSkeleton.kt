package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.binge.designsystem.tv.template.TvExpandingRowsHub

/**
 * The first frame of the app on television: the hub's own skeleton, its hero plate and placeholder rows, in the place the real hub fills.
 * It stands in while the saved server is read, so the start is one skeleton and then the hub, with nothing moving, where a "Loading…" line
 * would be replaced by a page of another shape (#3093).
 */
@Composable
internal fun TvHubSkeleton(modifier: Modifier = Modifier) {
    TvExpandingRowsHub<Unit>(
        rows = emptyList(),
        item = { error("a skeleton has no items") },
        onItemClick = {},
        onRowItemClick = { _, _ -> },
        extras = { null },
        onNeedExtras = {},
        modifier = modifier.fillMaxSize(),
        loading = true,
    )
}
