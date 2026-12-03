package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.designsystem.tv.component.TvFormNote
import com.binge.designsystem.tv.component.TvFormNoteTone
import com.binge.designsystem.tv.component.TvQrCode
import com.binge.designsystem.tv.theme.BingeTvCorners
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.AddressHandOff

/**
 * The card's code for the phone, as one centred column: what to do, the QR code as large as the card allows, the PIN under
 * it, then [status] and the address for a phone without a camera. A placeholder of the same size stands in while
 * [preparing], so nothing moves as the code arrives; with no code and nothing coming, there is only the status. A TV with no
 * code to give says why instead.
 */
@Composable
internal fun ColumnScope.TvHandOffContent(
    handOff: AddressHandOff?,
    preparing: Boolean,
    status: @Composable ColumnScope.() -> Unit,
) {
    if (handOff is AddressHandOff.Unavailable) {
        TvFormNote(
            stringResource(handOff.reason.messageRes()),
            Modifier.fillMaxWidth(),
            tone = TvFormNoteTone.Error,
            centered = true,
            maxLines = NOTE_MAX_LINES,
        )
        return
    }
    val listening = handOff as? AddressHandOff.Listening
    if (listening != null || preparing) {
        Text(
            text = stringResource(R.string.tv_setup_scan_instruction),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        val qrSize = Modifier.size(dimensionResource(R.dimen.tv_setup_qr_size))
        if (listening != null) {
            TvQrCode(
                content = listening.scanUrl,
                contentDescription = stringResource(R.string.tv_handoff_code_description),
                modifier = qrSize,
            )
        } else {
            Box(qrSize.clip(BingeTvCorners.Small).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        // The PIN the phone asks for before it does anything with the code (#803), read across the room and announced as the
        // PIN rather than a number.
        if (listening == null) {
            Text(
                text = stringResource(R.string.tv_setup_status_preparing),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        listening?.pin?.let { raw ->
            val pin = raw.spaced()
            val description = stringResource(R.string.tv_handoff_pin_description, pin)
            Text(
                text = stringResource(R.string.tv_handoff_pin, pin),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
    status()
    // The fallback for a phone without a camera app, spelled out in full, `http://` included.
    listening?.let { code ->
        Text(
            text = code.url,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun String.spaced(): String = toList().joinToString(" ")

private fun AddressHandOff.Reason.messageRes(): Int =
    when (this) {
        AddressHandOff.Reason.NoLocalNetwork -> R.string.tv_handoff_no_network
        AddressHandOff.Reason.CouldNotListen -> R.string.tv_handoff_could_not_listen
    }
