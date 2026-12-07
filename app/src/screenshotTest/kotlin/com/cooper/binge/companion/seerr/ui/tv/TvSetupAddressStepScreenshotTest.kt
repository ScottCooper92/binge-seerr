package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews

/**
 * The address step's body copy (#323): it used to describe typing as the only route to a server
 * address, and now points at the phone app's Settings too. Framed so a future reword of this text
 * is caught the way the link plate's copy already is.
 */
class TvSetupAddressStepScreenshotTest {
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun address() =
        TvSetupScreen(
            ui = setupAddress(),
            actions = NoSetupActions,
        )

    /** A local address on a platform that gates the local network: the note and the ask sit above Continue. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressNeedsLocalNetwork() =
        TvSetupScreen(
            ui =
                setupAddress(serverUrl = "http://192.168.1.20:5055", needsLocalNetwork = true),
            actions = NoSetupActions,
        )
}
