package com.cooper.binge.companion.seerr.ui.tv

import android.os.Build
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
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
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.nav.TvShellTopLayer
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.TitleListRoute
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCollectionEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCollectionRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCrewEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCrewRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvDiscoverGridEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleListEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.hasTvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** The signed-in user's watchlist, a screen of cards each with its own sheet, over the shell. */
@Serializable
internal data object TvWatchlistRef : NavKey

/** The base route of the TV host: the tab shell, its bar and the current tab's page. Everything above it on the stack is an overlay. */
@Serializable
internal data object TvShellRoute : NavKey

/**
 * The pages open over the tab shell, in a view model so they outlive the shell entry (Navigation 3 disposes the entry under an overlay)
 * and a configuration change, and in its [saved] state so they come back after the process was killed. The shell is the base route and
 * is never popped; a title page ([TvTitleRef]), a person's page ([TvPersonRef]), a collection's page ([TvCollectionRef]), a title's whole crew ([TvCrewRef]) and a tile's grid
 * ([DiscoverGridRoute]) are pushed above it, a title opened from a grid, a person or a collection above that page, and a person or a
 * collection from a title above the title.
 */
internal class TvOverlayStack(
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    val backStack =
        NavBackStack<NavKey>(TvShellRoute).apply {
            saved.get<ArrayList<String>>(SAVED_PAGES)?.mapNotNull(::decodePage)?.let(::addAll)
        }

    /** Whether a page is open over the shell. */
    val covered: Boolean get() = backStack.size > 1

    /** Opens [route] over what is open; a title kind that has no page yet, or the route already on top, opens nothing. */
    fun open(route: NavKey) {
        if (route is TvTitleRef && !route.kind.hasTvTitlePage()) return
        if (route == backStack.last()) return
        backStack.add(route)
        save()
    }

    fun openTitle(
        kind: TitleKind,
        tmdbId: Int,
    ) = open(TvTitleRef(kind, tmdbId))

    fun openPerson(personId: Int) = open(TvPersonRef(personId))

    fun openCollection(collectionId: Int) = open(TvCollectionRef(collectionId))

    /** The signed-in user's watchlist, as the management screen. */
    fun openWatchlist() = open(TvWatchlistRef)

    /** A "See all" of a list someone made: the watchlist is its management screen, and trending the plain grid. */
    fun openList(route: TitleListRoute) = if (route.list == TitleListKind.Watchlist) openWatchlist() else open(route)

    fun openCrew(
        kind: TitleKind,
        tmdbId: Int,
    ) = open(TvCrewRef(kind, tmdbId))

    /** Closes the top page; false with none open, where Back belongs to the shell. */
    fun pop(): Boolean {
        if (!covered) return false
        backStack.removeAt(backStack.lastIndex)
        save()
        return true
    }

    private fun save() {
        saved[SAVED_PAGES] = ArrayList(backStack.drop(1).mapNotNull(::encodePage))
    }
}

private const val FADE_MILLIS = 220
private const val SAVED_PAGES = "pages"
private const val TITLE_PREFIX = "title:"
private const val REQUEST_SEPARATOR = ":"
private val TITLE_PARTS = 2..3
private const val GRID_PREFIX = "grid:"
private const val LIST_PREFIX = "list:"
private const val PERSON_PREFIX = "person:"
private const val COLLECTION_PREFIX = "collection:"
private const val CREW_PREFIX = "crew:"
private const val WATCHLIST_PAGE = "watchlist"

/** A page as saved state keeps it: a title by its kind and id, a person or a collection by its id, a grid by its route, which the app already serialises. */
private fun encodePage(key: NavKey): String? =
    when (key) {
        is TvTitleRef -> TITLE_PREFIX + key.key + key.openRequestId?.let { REQUEST_SEPARATOR + it }.orEmpty()
        is TvPersonRef -> PERSON_PREFIX + key.personId
        is TvCollectionRef -> COLLECTION_PREFIX + key.collectionId
        TvWatchlistRef -> WATCHLIST_PAGE
        is TvCrewRef -> CREW_PREFIX + key.kind.name + REQUEST_SEPARATOR + key.tmdbId
        is DiscoverGridRoute -> GRID_PREFIX + Json.encodeToString(serializer<DiscoverGridRoute>(), key)
        is TitleListRoute -> LIST_PREFIX + Json.encodeToString(serializer<TitleListRoute>(), key)
        else -> null
    }

private fun decodePage(saved: String): NavKey? =
    when {
        saved.startsWith(TITLE_PREFIX) ->
            saved.removePrefix(TITLE_PREFIX).split(REQUEST_SEPARATOR).takeIf { it.size in TITLE_PARTS }?.let { parts ->
                TitleKind.entries.firstOrNull { it.name == parts[0] }?.let {
                    TvTitleRef(it, parts[1].toIntOrNull() ?: return null, parts.getOrNull(2)?.toIntOrNull())
                }
            }
        saved.startsWith(PERSON_PREFIX) -> saved.removePrefix(PERSON_PREFIX).toIntOrNull()?.let(::TvPersonRef)
        saved.startsWith(COLLECTION_PREFIX) -> saved.removePrefix(COLLECTION_PREFIX).toIntOrNull()?.let(::TvCollectionRef)
        saved == WATCHLIST_PAGE -> TvWatchlistRef
        saved.startsWith(CREW_PREFIX) ->
            saved.removePrefix(CREW_PREFIX).split(REQUEST_SEPARATOR).takeIf { it.size == 2 }?.let { parts ->
                val kind = TitleKind.entries.firstOrNull { it.name == parts[0] }
                val id = parts[1].toIntOrNull()
                if (kind != null && id != null) TvCrewRef(kind, id) else null
            }
        saved.startsWith(LIST_PREFIX) -> Json.decodeFromString(serializer<TitleListRoute>(), saved.removePrefix(LIST_PREFIX))
        saved.startsWith(GRID_PREFIX) -> Json.decodeFromString(serializer<DiscoverGridRoute>(), saved.removePrefix(GRID_PREFIX))
        else -> null
    }

/**
 * The TV app's one navigation host: [shell] is the base entry, and the title, person, collection and grid pages are entries above it on
 * [stack], each opaque and over the whole screen, the bar included. One cross-fade serves a push, a pop and a predictive pop, since a D-pad
 * has no back drag. Each entry has its own view-model store, so a page's view models end with its place on the stack.
 *
 * [titleEntry], [personEntry], [collectionEntry] and [gridEntry] are what a page shows, so a test can stand in for the view models. [shell] is read through a lambda, not captured: Navigation 3 keeps an entry's content until the stack changes, and the bar's inputs
 * (the flag, the account, the tabs) change without it.
 */
@Composable
internal fun TvOverlayHost(
    stack: TvOverlayStack,
    modifier: Modifier = Modifier,
    titleEntry: @Composable (TvTitleRef) -> Unit = { ref ->
        TvTitleEntry(
            ref = ref,
            onOpenTitle = stack::open,
            onOpenPerson = stack::open,
            onOpenCollection = stack::open,
            onOpenGrid = stack::open,
            onOpenCrew = stack::open,
        )
    },
    personEntry: @Composable (TvPersonRef, TvOverlayCloser) -> Unit = { ref, _ ->
        TvPersonEntry(ref = ref, onOpenTitle = stack::open)
    },
    collectionEntry: @Composable (TvCollectionRef, TvOverlayCloser) -> Unit = { ref, closer ->
        TvCollectionEntry(ref = ref, closer = closer, onOpenTitle = stack::open)
    },
    crewEntry: @Composable (TvCrewRef, TvOverlayCloser) -> Unit = { ref, _ ->
        TvCrewEntry(ref = ref, onOpenPerson = stack::open)
    },
    watchlistEntry: @Composable (TvOverlayCloser) -> Unit = { closer ->
        TvWatchlistEntry(onOpenTitle = { kind, id -> stack.openTitle(kind, id) }, onBack = closer::close)
    },
    gridEntry: @Composable (DiscoverGridRoute) -> Unit = { route ->
        TvDiscoverGridEntry(route = route, onOpenTitle = { stack.openTitle(it.kind, it.tmdbId) })
    },
    listEntry: @Composable (TitleListRoute) -> Unit = { route ->
        TvTitleListEntry(route = route, onOpenTitle = { stack.openTitle(it.kind, it.tmdbId) })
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
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides shellOwner,
                        LocalTvHeroPaused provides stack.covered,
                    ) { currentShell() }
                }
                entry<TvTitleRef> { ref -> TvOverlaySurface(onClose = { stack.pop() }) { titleEntry(ref) } }
                entry<TvPersonRef> { ref -> TvOverlaySurface(onClose = { stack.pop() }) { closer -> personEntry(ref, closer) } }
                entry<TvCollectionRef> { ref -> TvOverlaySurface(onClose = { stack.pop() }) { closer -> collectionEntry(ref, closer) } }
                entry<TvCrewRef> { ref -> TvOverlaySurface(onClose = { stack.pop() }) { closer -> crewEntry(ref, closer) } }
                entry<TvWatchlistRef> { TvOverlaySurface(onClose = { stack.pop() }) { closer -> watchlistEntry(closer) } }
                entry<DiscoverGridRoute> { route -> TvOverlaySurface(onClose = { stack.pop() }) { gridEntry(route) } }
                entry<TitleListRoute> { route -> TvOverlaySurface(onClose = { stack.pop() }) { listEntry(route) } }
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
 * Back on a remote. On Android 14 and later the press opens predictive back at the key going down, and the navigation display then
 * seeks the shell in beneath the page, which takes focus and moves a row. So the press is consumed here. Where the platform will not
 * dispatch the back itself ([platformDispatchesBack]), the release is sent through the activity's dispatcher, which reaches the
 * innermost handler: a sheet over the page closes before the page does. Where it will, forwarding as well pops twice.
 */
@Composable
internal fun Modifier.tvBackOnKeyUp(): Modifier {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val targetSdk = LocalContext.current.applicationInfo.targetSdkVersion
    val forward = !platformDispatchesBack(Build.VERSION.SDK_INT, onBackInvokedCallbackEnabled(Build.VERSION.SDK_INT, targetSdk))
    return tvBackOnKeyUp(forward) { dispatcher?.onBackPressed() }
}

/** [tvBackOnKeyUp] with the decision and the dispatch given: consumes Back, and calls [dispatch] once on its release when [forward]. */
internal fun Modifier.tvBackOnKeyUp(
    forward: Boolean,
    dispatch: () -> Unit,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.key != Key.Back) {
            false
        } else {
            if (forward && event.type == KeyEventType.KeyUp) dispatch()
            true
        }
    }

/**
 * Whether the platform dispatches a consumed Back release itself: from API 33, with the app's on-back-invoked callback enabled.
 * Below that the key is consumed and nothing dispatches it.
 */
internal fun platformDispatchesBack(
    sdkInt: Int,
    callbackEnabled: Boolean,
): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU && callbackEnabled

/**
 * The manifest sets no `enableOnBackInvokedCallback`, so the platform's default applies: on only for an app targeting API 36 or
 * later and running on API 36 or later. On an older device the callback is off whatever the target.
 */
internal fun onBackInvokedCallbackEnabled(
    sdkInt: Int,
    targetSdk: Int,
): Boolean = sdkInt >= ON_BACK_INVOKED_DEFAULT_SDK && targetSdk >= ON_BACK_INVOKED_DEFAULT_SDK

private const val ON_BACK_INVOKED_DEFAULT_SDK = 36
