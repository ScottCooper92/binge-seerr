package com.cooper.binge.companion.seerr.ui.hub

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Tells [setVisible] whether the shell that draws the account and the tabs is in front of the user: true while the app is resumed, false
 * once it leaves the front or this leaves the composition. The hub probes a server that is not answering only while that is true, so it
 * does not keep probing from the background, and probes at once when the app returns (see [HubViewModel.setShellVisible]). It touches
 * neither focus nor the screen.
 */
@Composable
fun ShellVisibleWhileResumed(
    key: Any,
    setVisible: (Boolean) -> Unit,
) {
    LifecycleResumeEffect(key) {
        setVisible(true)
        onPauseOrDispose { setVisible(false) }
    }
}
