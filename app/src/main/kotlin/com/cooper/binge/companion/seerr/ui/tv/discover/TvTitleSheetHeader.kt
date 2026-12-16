package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.binge.designsystem.theme.BingeShapes
import com.binge.designsystem.tv.component.tvSideSheetWash
import com.cooper.binge.companion.seerr.R
import com.binge.designsystem.R as DesR

private const val SUBTITLE_ALPHA = 0.8f
private const val SUBTITLE_LINES = 2

/**
 * The header of the sheet the primary button opens, the request sheet or the status sheet, on the sheet's wash in the app's accent: the
 * server's icon beside its name, and under the name the title, with its meta line below. Nothing in it takes focus. The icon's place is held at its size by the app's own mark, which
 * stays where the server's cannot be read, so nothing moves as it loads.
 */
@Composable
internal fun TvTitleSheetHeader(
    title: String,
    meta: String?,
    server: TvRequestServerState,
    modifier: Modifier = Modifier,
) {
    val ready = server as? TvRequestServerState.Ready
    val mark = painterResource(R.drawable.ic_companion)
    val padding = dimensionResource(DesR.dimen.padding_m)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .tvSideSheetWash(MaterialTheme.colorScheme.primary)
                .semantics(mergeDescendants = true) {}
                .padding(vertical = padding),
        verticalArrangement = Arrangement.spacedBy(padding),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_l)),
        ) {
            AsyncImage(
                model = ready?.iconUrl,
                contentDescription = null,
                placeholder = mark,
                error = mark,
                fallback = mark,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(dimensionResource(R.dimen.tv_request_server_icon_size)).clip(BingeShapes.Medium),
            )
            Column(verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_xs))) {
                Text(
                    text = if (server is TvRequestServerState.Loading) "" else ready?.name ?: stringResource(R.string.app_label),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = SUBTITLE_ALPHA),
                    maxLines = SUBTITLE_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        meta?.let {
            Text(text = it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
