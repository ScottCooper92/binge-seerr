package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.tv.material3.MaterialTheme
import com.binge.companion.sdk.attempt
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.nav.TvShellTopLayer
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.tv.discover.TvDiscoverGridEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.hasTvTitlePage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** The base route of the TV host: the tab shell, its bar and the current tab's page. Everything above it on the stack is an overlay. */
@Serializable
internal data object TvShellRoute : NavKey

/**
 * The pages open over the tab shell, in a view model so they outlive the shell entry (Navigation 3 disposes the entry under an overlay)
 * and a configuration change, and in its [saved] state so they come back after the process was killed. The shell is the base route and
 * is never popped; a title page ([TvTitleRef]) and a tile's grid ([DiscoverGridRoute]) are pushed above it, a title opened from a grid
 * above the grid.
 */
internal class TvOverlayStack(
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    val backStack =
        NavBackStack<NavKey>(TvShellRoute).apply {
            saved.get<ArrayList<String>>(SAVED_PAGES)?.mapNotNull(::decodePage)?.let(::addAll)
        }

    /** Set when the shell is covered and cleared once it has taken focus back, so a return to it puts focus on the page and a first showing does not. */
    var shellOwesFocus = saved.get<Boolean>(SAVED_OWES) ?: false
        private set

    /** Whether a page is open over the shell. */
    val covered: Boolean get() = backStack.size > 1

    /** Opens [route] over what is open; a title kind that has no page yet, or the route already on top, opens nothing. */
    fun open(route: NavKey) {
        if (route is TvTitleRef && !route.kind.hasTvTitlePage()) return
        if (route == backStack.last()) return
        if (backStack.size == 1) shellOwesFocus = true
        backStack.add(route)
        save()
    }

    fun openTitle(
        kind: TitleKind,
        tmdbId: Int,
    ) = open(TvTitleRef(kind, tmdbId))

    /** Closes the top page; false with none open, where Back belongs to the shell. */
    fun pop(): Boolean {
        if (!covered) return false
        backStack.removeAt(backStack.lastIndex)
        save()
        return true
    }

    /** True once if the shell was covered since it last took focus back. */
    fun takeShellFocusOwed(): Boolean =
        shellOwesFocus.also {
            shellOwesFocus = false
            save()
        }

    private fun save() {
        saved[SAVED_PAGES] = ArrayList(backStack.drop(1).mapNotNull(::encodePage))
        saved[SAVED_OWES] = shellOwesFocus
    }
}

private const val FADE_MILLIS = 220
private const val SAVED_PAGES = "pages"
private const val SAVED_OWES = "owes"
private const val TITLE_PREFIX = "title:"
private const val GRID_PREFIX = "grid:"

/** A page as saved state keeps it: a title by its kind and id, a grid by its route, which the app already serialises. */
private fun encodePage(key: NavKey): String? =
    when (key) {
        is TvTitleRef -> TITLE_PREFIX + key.key
        is DiscoverGridRoute -> GRID_PREFIX + Json.encodeToString(serializer<DiscoverGridRoute>(), key)
        else -> null
    }

private fun decodePage(saved: String): NavKey? =
    when {
        saved.startsWith(TITLE_PREFIX) ->
            saved.removePrefix(TITLE_PREFIX).split(':').takeIf { it.size == 2 }?.let { (kind, id) ->
                TitleKind.entries.firstOrNull { it.name == kind }?.let { TvTitleRef(it, id.toIntOrNull() ?: return null) }
            }
        saved.startsWith(GRID_PREFIX) -> Json.decodeFromString(serializer<DiscoverGridRoute>(), saved.removePrefix(GRID_PREFIX))
        else -> null
    }

/**
 * The TV app's one navigation host: [shell] is the base entry, and the title and grid pages are entries above it on [stack], each
 * opaque and over the whole screen, the bar included. One cross-fade serves a push, a pop and a predictive pop, since a D-pad has no
 * back drag. Each entry has its own view-model store, so a page's view models end with its place on the stack.
 *
 * [titleEntry] and [gridEntry] are what a page shows, so a test can stand in for the view models. [shell] is read through a lambda, not captured: Navigation 3 keeps an entry's content until the stack changes, and the bar's inputs
 * (the flag, the account, the tabs) change without it.
 */
@Composable
internal fun TvOverlayHost(
    stack: TvOverlayStack,
    modifier: Modifier = Modifier,
    titleEntry: @Composable (TvTitleRef) -> Unit = { ref -> TvTitleEntry(ref = ref, onOpenTitle = stack::open) },
    gridEntry: @Composable (DiscoverGridRoute) -> Unit = { route ->
        TvDiscoverGridEntry(route = route, onOpenTitle = { stack.openTitle(it.kind, it.tmdbId) })
    },
    shell: @Composable () -> Unit,
) {
    val currentShell by rememberUpdatedState(shell)
    val shellOwner = checkNotNull(LocalViewModelStoreOwner.current) { "No ViewModelStoreOwner for the shell" }
    val fade = fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS))
    NavDisplay(
        backStack = stack.backStack,
        modifier = modifier,
        onBack = { stack.pop() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = { fade },
        popTransitionSpec = { fade },
        predictivePopTransitionSpec = { fade },
        entryProvider =
            entryProvider {
                entry<TvShellRoute> {
                    // The shell's view models stay in the store they had before it became an entry: the entry decorator would give it a
                    // new one, and the board would then read a different instance from the one the shell's own callbacks refresh.
                    CompositionLocalProvider(LocalViewModelStoreOwner provides shellOwner) { currentShell() }
                }
                entry<TvTitleRef> { ref -> TvOverlaySurface(onClose = { stack.pop() }) { titleEntry(ref) } }
                entry<DiscoverGridRoute> { route -> TvOverlaySurface(onClose = { stack.pop() }) { gridEntry(route) } }
            },
    )
}

/**
 * A page over the whole screen: opaque, since the entry beneath is still in the composition for the length of the fade; with focus
 * trapped in it and a sink that keeps its focus group from being empty ([TvShellTopLayer]); and with Back that fires on the key's
 * release ([tvBackOnKeyUp]). [onClose] pops the page, once its closer has let focus go.
 */
@Composable
internal fun TvOverlaySurface(
    onClose: () -> Unit,
    content: @Composable (TvOverlayCloser) -> Unit,
) {
    val closer = rememberTvOverlayCloser(restoreTo = null, onClose = onClose)
    BackHandler(onBack = closer::close)
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).tvBackOnKeyUp()) {
        TvShellTopLayer(closer, content = content)
    }
}

/**
 * Back on a remote, fired on the key's release. On Android 14 and later the press opens predictive back at the key going down, and
 * the navigation display then seeks the shell in beneath the page, which takes focus and moves a row. So the press is consumed here and the release is sent
 * through the activity's dispatcher, which reaches the innermost handler: a sheet over the page closes before the page does.
 */
@Composable
internal fun Modifier.tvBackOnKeyUp(): Modifier {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Back) {
            false
        } else {
            if (event.type == KeyEventType.KeyUp) dispatcher?.onBackPressed()
            true
        }
    }
}

/**
 * Puts focus back on the shell's page when the shell is shown again after a page over it closed. Navigation 3 disposes the shell entry while
 * a page is on top, so this runs on the new composition, asked of the requester held above the host; the page's own memory then lands the card that
 * opened the page. A first showing owes nothing.
 */
@Composable
internal fun ShellFocusReturn(
    stack: TvOverlayStack,
    content: FocusRequester,
) {
    LaunchedEffect(Unit) { if (stack.takeShellFocusOwed()) attempt { content.requestFocus() } }
}
