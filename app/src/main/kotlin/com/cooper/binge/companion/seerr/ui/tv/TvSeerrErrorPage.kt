package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.template.ScreenAction
import com.binge.designsystem.tv.focus.TvArrivalFocusEffect
import com.binge.designsystem.tv.focus.rememberTvArrivalFocus
import com.binge.designsystem.tv.focus.tvArrivalTarget
import com.binge.designsystem.tv.focus.tvShellArrivalClaims
import com.binge.designsystem.tv.template.TvErrorPage
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.binge.designsystem.tv.template.currentTvPageHosting
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import com.cooper.homelab.core.uiandroid.connect.rememberAllowLocalNetwork

/**
 * A page that could not load: what went wrong, and a retry. Shared by the request and issue pages, which sit above Home,
 * and the discovery hubs, which are a tab's own page and pass their [hosting].
 *
 * It is the design system's [TvErrorPage] with this app's words (#1058): the [com.binge.designsystem.ErrorKind] picks the
 * glyph, and the title and message are this app's, since they name the server and the saved sign-in.
 *
 * As a tab's own page ([TvPageHosting.Destination]) it claims the shell's arrival, since the design system's page only routes focus to
 * its action and a failure that lands after the first frame would otherwise leave focus on the bar with the arrival unclaimed, so a first
 * Down is spent on it. [replacedFocus] says focus was on the page this one replaced (the hub's skeleton), which this one then takes.
 */
@Composable
internal fun TvSeerrErrorPage(
    error: SeerrError,
    onRetry: () -> Unit,
    hosting: TvPageHosting = TvPageHosting.Overlay,
    replacedFocus: Boolean = false,
) {
    val page: @Composable () -> Unit = {
        if (error == SeerrError.LocalNetworkDenied) {
            TvLocalNetworkDeniedPage(onRetry = onRetry, hosting = hosting)
        } else {
            TvErrorPage(
                kind = error.toErrorKind(),
                onRetry = onRetry,
                hosting = hosting,
                title = stringResource(error.titleRes()),
                message = stringResource(error.messageRes()),
            )
        }
    }
    if (hosting == TvPageHosting.Destination) TvDestinationArrival(replacedFocus, page) else page()
}

/**
 * Claims the shell's arrival for the page inside it, whose action takes the request, and takes focus once when the page replaced one that
 * held it. Both are decided as the page composes: a request made once per composition, with no timer behind it.
 */
@Composable
private fun TvDestinationArrival(
    replacedFocus: Boolean,
    content: @Composable () -> Unit,
) {
    val arrival = rememberTvArrivalFocus()
    val owed = remember { replacedFocus }
    TvArrivalFocusEffect(arrival, enabled = owed)
    Box(Modifier.fillMaxSize().tvArrivalTarget(arrival).focusGroup().tvShellArrivalClaims(arrival.requester)) { content() }
}

/**
 * The hub's answer to a server Android will not let this app reach (#1507), as a page: the same words, with Allow where
 * Try again would sit, since only the permission fixes it. Coming back from the prompt or from Settings retries.
 */
@Composable
internal fun TvLocalNetworkDeniedPage(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    hosting: TvPageHosting = currentTvPageHosting(),
) {
    val allow = rememberAllowLocalNetwork(onRetry)
    TvMessagePage(
        body = stringResource(SeerrError.LocalNetworkDenied.messageRes()),
        modifier = modifier,
        hosting = hosting,
        headline = stringResource(SeerrError.LocalNetworkDenied.titleRes()),
        icon = Icons.Filled.CloudOff,
        primary = ScreenAction(stringResource(allow.shortLabel), allow.run),
        announce = true,
    )
}
