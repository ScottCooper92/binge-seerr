package com.cooper.binge.companion.seerr.ui

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.binge.designsystem.LocalIsSinglePaneNav
import com.binge.designsystem.LocalPaneDepth
import com.binge.designsystem.motion.rememberBingeNavMotion
import com.binge.designsystem.paneShowsBack
import com.cooper.binge.companion.seerr.ui.grid.DiscoverTabModelOwner
import com.cooper.binge.companion.seerr.ui.grid.DiscoverTabState
import com.cooper.binge.companion.seerr.ui.grid.LocalDiscoverTabModelOwner
import com.cooper.binge.companion.seerr.ui.grid.LocalDiscoverTabState
import java.util.concurrent.atomic.AtomicBoolean

/**
 * What an entry asks of the layout it is in, as providers rather than values. Navigation 3 builds an entry once for its
 * key and keeps it, content and metadata both, for as long as the key is on the stack. A value captured when it is
 * built is the value from that frame. So what changes later is read inside the content, where reading the state is
 * what recomposes it.
 *
 * @property hubBeside the hub is on screen beside the pane.
 * @property showBack the pane's Back arrow, by the design system's [paneShowsBack], the same rule its `paneBackOrNull`
 *   reads (#1083).
 * @property motion the shared navigation motion an entry puts in its metadata, see [NavMotionSpecs].
 */
internal class PaneLayout(
    val hubBeside: () -> Boolean,
    val showBack: () -> Boolean,
    val motion: NavMotionSpecs = NavMotionSpecs.None,
) {
    /**
     * Opens [route] from a section's list or the hub, by [push]: the pane beside the hub shows the newest, and Back walks down.
     * What is already open is left as it is, so the page on screen keeps the key instance it leaves by.
     */
    fun open(
        backStack: NavBackStack<NavKey>,
        route: NavKey,
    ) {
        backStack.push(route)
    }

    /**
     * Opens [route] for a settings search result, above the search, which stays on the stack: Back from the page returns to the
     * search with its query and results as they were, in every kind of window.
     */
    fun openFromSearch(
        backStack: NavBackStack<NavKey>,
        route: NavKey,
    ) {
        backStack.push(route)
    }
}

/**
 * The [NavDisplay] and the pane locals around it, apart from the entries that fill it. [SeerrNavHost] passes the real
 * entries; [entries] is a parameter so a test can pin the panes with stand-ins,
 * cheaply and on their own.
 *
 * Back that finds only the root calls [onExit], at most once: a second Back in the same frame reaches the scene from
 * before the first, which still claims it (#1760). Back at a settled root is not claimed, so the system takes it.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun SeerrPaneHost(
    backStack: NavBackStack<NavKey>,
    connected: Boolean?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    entries: EntryProviderScope<NavKey>.(panes: PaneLayout) -> Unit,
) {
    val exit = rememberExitOnce(onExit)
    // One directive for both the strategy and the back-arrow decision, so the two cannot disagree
    // about whether the hub is on screen beside a section.
    val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
    val hubBeside = rememberUpdatedState(connected == true && directive.maxHorizontalPartitions > 1)
    // The one back-arrow rule (paneShowsBack), fed the stack's own shape (paneDepth) alongside
    // hubBeside — read here as a provider for the same reason hubBeside is: an entry's metadata is
    // fixed when it is built, so what the stack looks like later has to be read inside the content.
    val showBack = { paneShowsBack(hubBeside.value, backStack.paneDepth()) }
    val navMotion = rememberUpdatedState(rememberBingeNavMotion())
    val motion = remember { navMotionSpecs { navMotion.value } }
    // PaneContent shares an edge only while LocalIsSinglePaneNav is false (default true); fed the same hubBeside
    // as the back arrow so the two agree, and true for a page that covers the window over the shell. LocalPaneDepth comes from the stack showBack reads: left at its default
    // of 1, a stacked screen beside the hub would lose its Back arrow.
    val editorOwners = viewModel<EditorOwners>()
    val discoverTab = viewModel<DiscoverTabState>()
    val hostOwner = checkNotNull(LocalViewModelStoreOwner.current) { "The host has a view-model owner" }
    val tabModelOwner = remember(hostOwner, discoverTab) { DiscoverTabModelOwner(hostOwner, discoverTab.modelStore) }
    val openedRequests = rememberOpenedRequests()
    CompositionLocalProvider(
        LocalEditorOwners provides editorOwners,
        LocalOpenedRequests provides openedRequests,
        LocalDiscoverTabState provides discoverTab,
        LocalDiscoverTabModelOwner provides tabModelOwner,
        LocalIsSinglePaneNav provides (!hubBeside.value || backStack.coversWindow()),
        LocalPaneDepth provides backStack.paneDepth(),
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = modifier,
            onBack = { if (!backStack.pop()) exit() },
            sceneStrategies = listOf(rememberSeerrPaneStrategy(directive, backStack, hubBeside.value)),
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider = entryProvider { entries(PaneLayout({ hubBeside.value }, showBack, motion)) },
        )
    }
}

/** [onExit] as a call that runs once for this composition: the activity it finishes has only one exit to take. */
@Composable
internal fun rememberExitOnce(onExit: () -> Unit): () -> Unit {
    val current by rememberUpdatedState(onExit)
    val exited = remember { AtomicBoolean(false) }
    return { if (exited.compareAndSet(false, true)) current() }
}
