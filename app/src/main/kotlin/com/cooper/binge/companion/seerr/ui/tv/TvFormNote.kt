package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** How a line under a form reads: a fact, a failure, or something that went right. */
internal enum class TvFormNoteTone { Neutral, Error, Success }

/** A line of copy in the form column: a warning under a field, the server's answer, a notice. */
@Composable
internal fun TvFormNote(
    text: String,
    modifier: Modifier = Modifier,
    tone: TvFormNoteTone = TvFormNoteTone.Neutral,
    centered: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        // In a setup card's message area the room is bounded: a note too long for it ends in an ellipsis, not a clipped line.
        overflow = TextOverflow.Ellipsis,
        color =
            when (tone) {
                TvFormNoteTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
                TvFormNoteTone.Error -> MaterialTheme.colorScheme.error
                TvFormNoteTone.Success -> MaterialTheme.colorScheme.primary
            },
        // A screen reader announces a note when it appears or changes: the board's transient answers come and go in a few
        // seconds, and without this nothing is spoken (#1039). A failure interrupts; anything else waits its turn.
        modifier =
            modifier
                .width(dimensionResource(R.dimen.tv_form_field_width))
                .semantics { liveRegion = if (tone == TvFormNoteTone.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite },
    )
}

/**
 * The frame between two states: setup while the store answers, the picker while the choices load. A loading
 * [TvMessagePage], so the swap to the real message does not reflow, and focus has somewhere to wait meanwhile.
 */
@Composable
internal fun TvLoadingPlate(
    modifier: Modifier = Modifier,
    hosting: TvPageHosting = TvPageHosting.PreShell,
    body: String = stringResource(AdminR.string.tv_loading),
) {
    TvMessagePage(body = body, modifier = modifier, hosting = hosting, loading = true)
}
