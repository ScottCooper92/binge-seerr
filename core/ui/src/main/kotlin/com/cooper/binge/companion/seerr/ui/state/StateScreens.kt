package com.cooper.binge.companion.seerr.ui.state

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.binge.designsystem.ErrorKind
import com.binge.designsystem.template.LoadingMessageScreen
import com.binge.designsystem.template.MessageScreen
import com.binge.designsystem.template.ScreenAction
import com.cooper.binge.companion.seerr.core.ui.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.homelab.core.uiandroid.connect.rememberAllowLocalNetwork
import com.binge.designsystem.template.EmptyScreen as DesignEmptyScreen
import com.binge.designsystem.template.ErrorScreen as DesignErrorScreen

/**
 * The three whole-screen states every screen renders around its content, drawn by the design system's
 * message screens so they read as Binge's do. What is this app's own is the copy, and the mapping from a
 * [SeerrError] to the design system's [ErrorKind] for its icon.
 */
@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    LoadingMessageScreen(modifier)
}

/** An empty state: nothing here yet, said once. */
@Composable
fun EmptyScreen(
    message: String,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.state_empty_title),
    icon: ImageVector = Icons.Filled.SearchOff,
    action: ScreenAction? = null,
) {
    DesignEmptyScreen(message = message, modifier = modifier, title = title, icon = icon, action = action)
}

/** The failure classified once in `SeerrErrors.kt`, with a retry where the caller offers one. */
@Composable
fun ErrorScreen(
    error: SeerrError,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    if (error == SeerrError.LocalNetworkDenied) {
        LocalNetworkDeniedScreen(onRetry = onRetry, modifier = modifier)
        return
    }
    DesignErrorScreen(
        kind = error.toErrorKind(),
        onRetry = onRetry,
        modifier = modifier,
        title = stringResource(error.titleRes()),
        message = stringResource(error.messageRes()),
    )
}

/**
 * The hub's own answer to a server Android will not let this app reach (#1507): the same words, and Allow where a retry
 * would sit, since only the permission fixes it. Coming back from the prompt or from Settings retries, so the screen
 * loads as soon as the permission holds.
 */
@Composable
private fun LocalNetworkDeniedScreen(
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val allow = rememberAllowLocalNetwork { onRetry?.invoke() }
    MessageScreen(
        headline = stringResource(SeerrError.LocalNetworkDenied.titleRes()),
        body = stringResource(SeerrError.LocalNetworkDenied.messageRes()),
        icon = Icons.Filled.CloudOff,
        primary = ScreenAction(stringResource(allow.label), allow.run),
        modifier = modifier,
    )
}

/**
 * The design system's kind for a failure, which picks the icon. The words stay this app's own, in [titleRes] and
 * [messageRes]: they name the server, the saved sign-in and the request quota, which the kind's copy does not.
 * The kind has no icon for a missing connection, so that one reads as a generic failure.
 */
fun SeerrError.toErrorKind(): ErrorKind =
    when (this) {
        SeerrError.Unauthorized -> ErrorKind.Auth
        SeerrError.Forbidden -> ErrorKind.Forbidden
        SeerrError.Quota -> ErrorKind.RateLimited
        SeerrError.NotFound -> ErrorKind.NotFound
        SeerrError.Unreachable -> ErrorKind.Network
        SeerrError.LocalNetworkDenied -> ErrorKind.Forbidden
        SeerrError.Server -> ErrorKind.Server
        SeerrError.NotConnected, SeerrError.Rejected, SeerrError.Unknown -> ErrorKind.Generic
    }

@StringRes
fun SeerrError.titleRes(): Int =
    when (this) {
        SeerrError.NotConnected -> R.string.state_error_not_connected_title
        SeerrError.Unauthorized -> R.string.state_error_unauthorized_title
        SeerrError.Forbidden -> R.string.state_error_forbidden_title
        SeerrError.Quota -> R.string.state_error_quota_title
        SeerrError.NotFound -> R.string.state_error_not_found_title
        SeerrError.Unreachable -> R.string.state_error_unreachable_title
        SeerrError.LocalNetworkDenied -> R.string.hub_local_network_headline
        SeerrError.Server -> R.string.state_error_server_title
        SeerrError.Rejected -> R.string.state_error_rejected_title
        SeerrError.Unknown -> R.string.state_error_unknown_title
    }

@StringRes
fun SeerrError.messageRes(): Int =
    when (this) {
        SeerrError.NotConnected -> R.string.state_error_not_connected_message
        SeerrError.Unauthorized -> R.string.state_error_unauthorized_message
        SeerrError.Forbidden -> R.string.state_error_forbidden_message
        SeerrError.Quota -> R.string.state_error_quota_message
        SeerrError.NotFound -> R.string.state_error_not_found_message
        SeerrError.Unreachable -> R.string.state_error_unreachable_message
        SeerrError.LocalNetworkDenied -> R.string.hub_local_network_body
        SeerrError.Server -> R.string.state_error_server_message
        SeerrError.Rejected -> R.string.state_error_rejected_message
        SeerrError.Unknown -> R.string.state_error_unknown_message
    }

@Preview(showBackground = true)
@Composable
private fun PreviewErrorScreen() {
    SeerrTheme { ErrorScreen(error = SeerrError.Unreachable, onRetry = {}) }
}

@Preview(showBackground = true)
@Composable
private fun PreviewEmptyScreen() {
    SeerrTheme { EmptyScreen(message = "No requests yet.") }
}
