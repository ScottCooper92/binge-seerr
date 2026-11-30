package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.binge.companion.sdk.attempt
import com.binge.designsystem.template.ScreenAction
import com.binge.designsystem.theme.BingeShapes
import com.binge.designsystem.theme.BingeTheme
import com.binge.designsystem.tv.focus.tvClickable
import com.binge.designsystem.tv.focus.tvFocusIndicator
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

private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val CHIP_SCRIM_ALPHA = 0.7f

/** A poster as a focusable card for an immersive hub or grid; the backdrop names it, so there is no caption. */
@Composable
internal fun TvPosterCard(
    title: String,
    posterUrl: String?,
    isFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: (@Composable BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(POSTER_ASPECT_RATIO)
                .tvFocusIndicator(isFocused = isFocused, shape = BingeShapes.MediaCard)
                .clip(BingeShapes.MediaCard)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .semantics { contentDescription = title }
                .tvClickable(onFocusChanged = onFocusChanged, enabled = enabled, onClick = onClick),
    ) {
        posterUrl?.let {
            AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        badge?.invoke(this)
    }
}

/**
 * A small round icon chip for the corner of a poster — a state in a glyph, over a scrim so it reads on any artwork.
 * Place it in [TvPosterCard]'s `badge` slot.
 */
@Composable
internal fun BoxScope.TvPosterIconChip(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .align(Alignment.TopEnd)
                .padding(dimensionResource(R.dimen.tv_poster_chip_inset))
                .size(dimensionResource(R.dimen.tv_poster_chip_size))
                .clip(CircleShape)
                .background(BingeTheme.colors.scrim.copy(alpha = CHIP_SCRIM_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(dimensionResource(R.dimen.tv_poster_chip_icon)),
        )
    }
}

/** The focused title's backdrop, falling back to its poster, then a flat plate. */
@Composable
internal fun TvBackdropArtwork(
    backdropUrl: String?,
    posterUrl: String?,
) {
    val url = backdropUrl ?: posterUrl
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The backdrop's text band: a meta line, the title, a coloured status line and an optional synopsis. */
@Composable
internal fun ColumnScope.TvBackdropCopy(
    meta: String,
    title: String,
    status: String,
    statusColor: Color,
    synopsis: String?,
) {
    Text(
        text = meta,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = title,
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = status,
        style = MaterialTheme.typography.titleMedium,
        color = statusColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    synopsis?.takeIf { it.isNotBlank() }?.let { text ->
        // The band is a fixed height, so the synopsis takes the lines the rest leaves it, up to two: at a large font the
        // lines above it grow and it gives one up, rather than running past the band's end.
        val style = MaterialTheme.typography.bodyMedium
        BoxWithConstraints(modifier = Modifier.weight(1f, fill = false)) {
            val lineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
            val lines = (maxHeight / lineHeight).toInt().coerceIn(0, SYNOPSIS_LINES)
            if (lines > 0) {
                Text(
                    text = text,
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private const val SYNOPSIS_LINES = 2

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
        else -> TvMessagePage(body = emptyBody, modifier = modifier, icon = Icons.Filled.Inbox)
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
