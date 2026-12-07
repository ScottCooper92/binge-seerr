package com.cooper.binge.companion.seerr.ui.hub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.LocalPaneWidth
import com.cooper.binge.companion.seerr.demo.DEMO_ORIGIN
import com.cooper.binge.companion.seerr.flags.LocalDiscoveryEnabled
import com.cooper.binge.companion.seerr.preview.SeerrFontScale13Previews
import com.cooper.binge.companion.seerr.preview.SeerrFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrListPanePreview
import com.cooper.binge.companion.seerr.preview.SeerrRootScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenStatePreview
import com.cooper.binge.companion.seerr.preview.SeerrSystemFontPreviews
import com.cooper.binge.companion.seerr.ui.state.RestingPull

/**
 * The hub, which had no committed baseline until now (#241). It is the app's most-touched screen —
 * the list pane of the wide-window layout, and the one screen assembled almost entirely from
 * design-system components — so a submodule bump that moves the list item, the tag or the
 * progress meter lands here first.
 */
class HubScreenshotTest {
    /** The canonical layout: an administrator, every manage row, the downloading strip. */
    @PreviewTest
    @SeerrRootScreenPreviews
    @SeerrFontScalePreviews
    @Composable
    fun ready() = HubScreen(state = previewReady(), actions = previewActions())

    /** The home hub in the device font, at the default and the largest font scale. */
    @PreviewTest
    @SeerrSystemFontPreviews
    @Composable
    fun readySystemFont() = HubScreen(state = previewReady(), actions = previewActions())

    /** With discovery on, the Settings tab is on a small bar and its field sits where Search's does. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun discovery() = DiscoveryHub()

    /** The same at font scale 1.3, where the field under the small bar still sits where Search's does. */
    @PreviewTest
    @SeerrFontScale13Previews
    @Composable
    fun readyLargerText() = DiscoveryHub()

    /**
     * A user who may only request: one manage row, no quota, no downloads, and a stat the server
     * did not answer. Three arms the canonical frame cannot reach, at one cell.
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun readyRestricted() =
        HubScreen(
            state = previewReady(overview = previewRestrictedOverview(), downloading = emptyList()),
            actions = previewActions(),
        )

    /**
     * The open section marked in the Manage group. It renders at the phone cell because that is the
     * cheapest render of the row's wash; which windows put a section beside the hub is the scene
     * strategy's business, not this composable's.
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun readySectionOpen() = HubScreen(state = previewReady(), actions = previewActions(), selectedSection = HubSection.Requests)

    /**
     * The demo server (#1705): the "Demo server" tag in the server card's corner, and the way out named for what it does.
     * Small by design, so it shows in a screenshot without taking it over.
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun readyDemo() =
        HubScreen(
            state = previewReady().let { it.copy(server = it.server.copy(baseUrl = DEMO_ORIGIN, updateAvailable = false)) },
            actions = previewActions(),
        )

    /** A pull re-reading the dashboard: the spinner rests below the bar, over the server card. */
    @OptIn(ExperimentalMaterial3Api::class)
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun refreshing() = HubScreen(state = previewReady().copy(refreshing = true), actions = previewActions(), pullState = RestingPull)

    /**
     * An administrator with nothing downloading, which is the steady state rather than an edge: it
     * is the only frame where the strip and its header are absent from an otherwise full hub.
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun readyIdle() = HubScreen(state = previewReady(downloading = emptyList()), actions = previewActions())

    /**
     * The hub as the list pane: a wide window, but the hub itself only as wide as the pane it sits in.
     *
     * The other wide frames render it across the whole window, where `screen_content_inset`'s 32dp
     * looks right — so none of them could see #285, where that same 32dp was applied across a
     * phone-width pane. The width is pinned here rather than taken from a scaffold because the
     * scaffold is the scene's, not this composable's; [LocalPaneWidth] is what `SeerrNavHost` would
     * provide for a pane at that width (#291).
     */
    @PreviewTest
    @SeerrListPanePreview
    @Composable
    fun readyAsListPane() =
        CompositionLocalProvider(LocalPaneWidth provides 360.dp) {
            Box(modifier = Modifier.width(360.dp)) {
                HubScreen(
                    state = previewReady(),
                    actions = previewActions(),
                    selectedSection = HubSection.Requests,
                )
            }
        }

    /** Server gone: the retry route out. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun unreachable() = HubScreen(state = previewReady(health = ConnectionHealth.Unreachable), actions = previewActions())

    /** A retry in flight from that problem: the problem stays, and Retry says it is checking and can't be pressed again (#873). */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun unreachableRechecking() =
        HubScreen(state = previewReady(health = ConnectionHealth.Unreachable).copy(rechecking = true), actions = previewActions())

    /** The server is on the local network and Android refuses this app that network: the way out is the permission, not a retry. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun localNetworkDenied() = HubScreen(state = previewReady(health = ConnectionHealth.LocalNetworkDenied), actions = previewActions())

    /** Reached but the dashboard never loaded — the same way out as [unreachable], a different glyph and copy. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun couldNotLoad() = HubScreen(state = previewReady(health = ConnectionHealth.CouldNotLoad), actions = previewActions())

    /**
     * A cold start the server never answered: nothing remembered, so no server to name and the bar
     * keeps the app's own title. The way out is the same as [unreachable].
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun unreachableOnFirstRead() = HubScreen(state = HubUiState.Error(ConnectionHealth.Unreachable), actions = previewActions())

    /** The same problem in the list pane, where the detail pane beside it is the default section. */
    @PreviewTest
    @SeerrListPanePreview
    @Composable
    fun unreachableOnFirstReadAsListPane() =
        CompositionLocalProvider(LocalPaneWidth provides 360.dp) {
            Box(modifier = Modifier.width(360.dp)) {
                HubScreen(state = HubUiState.Error(ConnectionHealth.Unreachable), actions = previewActions())
            }
        }

    /** Before the state resolves the bar has no server to name, so it falls back to the app's own. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun loading() = HubScreen(state = HubUiState.Loading, actions = previewActions())

    /**
     * Binge missing: the tile becomes a clickable row rather than a hint, with the external-link glyph
     * (#469). The restricted overview, with no quota and no downloads, is what keeps the tile inside
     * this fixed-height viewport at all — the canonical frame's admin overview scrolls it out of frame.
     */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun bingeNotInstalled() =
        HubScreen(
            state = previewReady(overview = previewRestrictedOverview(), downloading = emptyList(), bingeStatus = BingeStatus.NotInstalled),
            actions = previewActions(),
        )

    /** Binge installed and connected: the hint tells the user how to request from Binge instead (#469). */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun bingeConnected() =
        HubScreen(
            state = previewReady(overview = previewRestrictedOverview(), downloading = emptyList(), bingeStatus = BingeStatus.Connected),
            actions = previewActions(),
        )
}

@Composable
private fun DiscoveryHub() =
    CompositionLocalProvider(LocalDiscoveryEnabled provides true) {
        HubScreen(state = previewReady(), actions = previewActions())
    }
