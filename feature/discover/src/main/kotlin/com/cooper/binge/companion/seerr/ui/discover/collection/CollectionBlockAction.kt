package com.cooper.binge.companion.seerr.ui.discover.collection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.BingeActionSheet
import com.binge.designsystem.component.BingeActionSheetContent
import com.binge.designsystem.component.BingeConfirmDialog
import com.binge.designsystem.component.ExpressiveIconButton
import com.binge.designsystem.component.IconButtonTone
import com.binge.designsystem.component.OverflowItem
import com.binge.designsystem.theme.BingeTheme
import com.cooper.binge.companion.seerr.feature.discover.R
import com.binge.designsystem.R as DesR

/** The page's overflow in the bar, opening the same sheet the title page's More does: block, or unblock, the whole collection. Only shown to a viewer who may. */
@Composable
fun CollectionOverflowAction(
    glassBackgroundAlpha: Float,
    blocked: Boolean,
    enabled: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ExpressiveIconButton(
        onClick = { open = true },
        icon = Icons.Filled.MoreVert,
        contentDescription = stringResource(R.string.overflow_menu),
        tint = lerp(BingeTheme.colors.onScrim, MaterialTheme.colorScheme.onBackground, 1f - glassBackgroundAlpha),
        tone = IconButtonTone.Glass,
        size = dimensionResource(DesR.dimen.top_bar_icon_size),
        glassBackgroundAlpha = glassBackgroundAlpha,
        enabled = enabled,
    )
    if (open) {
        CollectionMoreSheet(blocked = blocked, onBlock = onBlock, onUnblock = onUnblock, onDismiss = { open = false })
    }
}

/** What the overflow offers: Block, destructive, or Unblock where the collection is blocked. A tap closes the sheet first, then acts. */
@Composable
fun CollectionMoreSheet(
    blocked: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onDismiss: () -> Unit,
) {
    BingeActionSheet(onDismissRequest = onDismiss, items = collectionMoreItems(blocked, onBlock, onUnblock))
}

/** The sheet's inside alone, for a frame. */
@Composable
fun CollectionMoreContent(blocked: Boolean) {
    BingeActionSheetContent(items = collectionMoreItems(blocked, onBlock = {}, onUnblock = {}), onDismissRequest = {})
}

@Composable
private fun collectionMoreItems(
    blocked: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
): List<OverflowItem> =
    listOf(
        if (blocked) {
            OverflowItem(stringResource(R.string.collection_page_unblock), Icons.AutoMirrored.Filled.Undo, onUnblock)
        } else {
            OverflowItem(stringResource(R.string.collection_page_block), Icons.Filled.Block, onBlock, destructive = true)
        },
    )

/** Blocking stops every film in the collection being requested, so it asks first. */
@Composable
fun CollectionBlockConfirm(
    name: String,
    reachesHeldFilms: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BingeConfirmDialog(
        title = stringResource(R.string.collection_page_block_title, name),
        message =
            stringResource(R.string.collection_page_block_message) +
                if (reachesHeldFilms) " " + stringResource(R.string.collection_page_block_held) else "",
        confirmLabel = stringResource(R.string.collection_page_block),
        destructive = true,
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
    )
}
