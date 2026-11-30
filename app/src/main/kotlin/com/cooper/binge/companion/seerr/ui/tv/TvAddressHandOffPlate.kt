package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.designsystem.tv.component.TvQrCode
import com.binge.designsystem.tv.theme.BingeTvCorners
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.AddressHandOff
import com.binge.designsystem.R as DesR

/**
 * The card's code for the phone: the QR code with the PIN beside it while the TV listens, and the address under them, or
 * a placeholder of the same size while [preparing], so the card does not move as the code arrives. [preparing] is true
 * only when a code is actually being fetched; with no code and nothing coming, the card stays empty rather than promise
 * one. A TV with no code to give says why in a note instead.
 */
@Composable
internal fun ColumnScope.TvHandOffContent(
    handOff: AddressHandOff?,
    preparing: Boolean,
) {
    if (handOff is AddressHandOff.Unavailable) {
        TvFormNote(stringResource(handOff.reason.messageRes()), Modifier.fillMaxWidth(), tone = TvFormNoteTone.Error)
        return
    }
    val listening = handOff as? AddressHandOff.Listening
    if (listening == null && !preparing) return
    val qrSize = Modifier.size(dimensionResource(R.dimen.tv_setup_qr_size))
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_l)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (listening != null) {
            TvQrCode(
                content = listening.scanUrl,
                contentDescription = stringResource(R.string.tv_handoff_code_description),
                modifier = qrSize,
            )
        } else {
            Box(qrSize.clip(BingeTvCorners.Small).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        Column(modifier = Modifier.weight(1f)) {
            when {
                // The PIN the phone asks for before it does anything with the code (#803), read across the room and
                // announced as the PIN rather than a number.
                listening?.pin != null -> {
                    val pin = listening.pin.spaced()
                    val description = stringResource(R.string.tv_handoff_pin_description, pin)
                    Text(
                        text = stringResource(R.string.tv_handoff_pin, pin),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
                listening == null ->
                    Text(
                        text = stringResource(R.string.tv_setup_status_preparing),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
        }
    }
    // The fallback for a phone without a camera app, spelled out in full, `http://` included.
    listening?.let { code ->
        Text(
            text = code.url,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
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
