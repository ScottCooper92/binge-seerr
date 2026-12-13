package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvProfilePage
import com.binge.designsystem.tv.template.TvTitleExtras
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.account.KEY_RECENTLY_WATCHED
import com.cooper.binge.companion.seerr.ui.tv.account.KEY_WATCHLIST
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountActions
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountExtras
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountRef
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountRows
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountState
import com.cooper.binge.companion.seerr.ui.tv.account.accountKeyTitles
import com.cooper.binge.companion.seerr.ui.tv.account.previewAccountView
import com.cooper.binge.companion.seerr.ui.tv.account.rememberKeptRequests
import com.cooper.binge.companion.seerr.ui.tv.account.toHubItem
import com.cooper.binge.companion.seerr.ui.tv.account.toProfileState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRowExtras
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.ui.tv.requests.KEY_MY_REQUESTS
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val USER_ID = 7
private const val SHARED_TITLE = 5
private const val OTHER_TITLE = 6
private const val WATCHED_TITLE = 603
private const val RECENT_TITLE = 604

private fun request(
    id: Int,
    tmdbId: Int,
) = RequestItem(
    id = id,
    tmdbId = tmdbId,
    mediaType = RequestMediaType.Movie,
    title = "Title $tmdbId",
    posterUrl = null,
    year = "2024",
    requestedBy = null,
    requestedById = null,
    requestedAtMillis = null,
    status = null,
    mediaStatus = null,
    download = null,
    seasonNumbers = emptyList(),
    is4k = false,
)

private val requests = listOf(request(1, SHARED_TITLE), request(2, SHARED_TITLE), request(3, OTHER_TITLE))
private val watchlist = listOf(TitleCardItem(WATCHED_TITLE, RequestMediaType.Movie, "Watched", null))
private val recent = listOf(TitleCardItem(RECENT_TITLE, RequestMediaType.Movie, "Recent", null))

/**
 * The account's page on the real overlay host, with the page as the app draws it on the design system's profile page and only the view
 * models stood in for, under a real D-pad: arrival is on Your settings, Up from the first row returns to it, a title opens above the page and
 * Back returns to the card that opened it, and Back from the page closes it onto the shell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvAccountJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private var settingsOpened = 0
    private val sheetOpen = mutableStateOf(false)
    private var firstOptionPressed = 0
    private var secondOptionPressed = 0

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref) },
                    accountEntry = { _, closer -> AccountStandIn(closer, owned) },
                    gridEntry = {},
                ) {}
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun TitleStandIn(ref: TvTitleRef) {
        TvTitlePage(
            view = previewTitleView(request = null),
            actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    /** The paged requests row: answered at once, or empty while the list answers late on the way back from a title. */
    private val liveRequests = mutableStateOf(requests)
    private val asked = mutableListOf<String>()
    private val answered: SnapshotStateMap<String, TvTitleExtras> = mutableStateMapOf()

    @Composable
    private fun AccountStandIn(
        closer: TvOverlayCloser,
        owned: TvOverlayStack,
    ) {
        val kept = rememberKeptRequests(liveRequests.value)
        val rows =
            TvAccountRows(
                requests = TvHubRow(KEY_MY_REQUESTS, "Your requests", kept.map { it.toHubItem() }, loops = false),
                watchlist = TvHubRow(KEY_WATCHLIST, "Watchlist", watchlist.map { it.toHubItem(KEY_WATCHLIST) }, loops = false),
                recentlyWatched =
                    TvHubRow(
                        KEY_RECENTLY_WATCHED,
                        "Recently watched",
                        recent.map { it.toHubItem(KEY_RECENTLY_WATCHED) },
                        loops = false,
                    ),
            )
        val cache =
            TvRowExtras(
                extras = { answered[it] },
                onNeed = {
                    asked += it
                    answered[it] = TvTitleExtras(logoUrl = null, certification = null, overview = "A synopsis.")
                },
                ratings = emptyMap(),
            )
        val extras = TvAccountExtras(accountKeyTitles(kept, watchlist, recent), cache)
        val settingsFocus = remember { FocusRequester() }
        TvProfilePage(
            state =
                TvAccountState.Ready(previewAccountView()).toProfileState(
                    rows,
                    TvAccountActions(
                        onOpenSettings = {
                            settingsOpened++
                            sheetOpen.value = true
                        },
                        onRetry = {},
                        settingsFocus = settingsFocus,
                    ),
                ),
            closer = closer,
            onItemClick = { rowKey, index, _ ->
                if (rowKey == KEY_MY_REQUESTS) kept.getOrNull(index)?.let { owned.openTitle(TitleKind.Movie, it.tmdbId) }
            },
            extras = extras::extrasFor,
            onNeedExtras = extras::need,
        )
        // Stands in for the settings sheet, whose pages need the account's view models: the same closer, restoring to the same button.
        if (sheetOpen.value) {
            val sheetCloser = rememberTvOverlayCloser(restoreTo = settingsFocus, onClose = { sheetOpen.value = false })
            TvSideSheetStack(root = "settings", onDismissRequest = sheetCloser::close, closer = sheetCloser) { nav ->
                TvSideSheetTitle("Your settings")
                TvSideSheetRows {
                    TvSideSheetRow(label = "First", onClick = { firstOptionPressed++ }, modifier = nav.row("first"))
                    TvSideSheetRow(label = "Second", onClick = { secondOptionPressed++ }, modifier = nav.row("second"))
                }
            }
        }
    }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun back() {
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
    }

    private fun openAccount() {
        composeTestRule.runOnUiThread { stack.openAccount(USER_ID) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun arrivalIsOnYourSettings() {
        setHost()
        openAccount()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, settingsOpened)
        assertEquals(TvAccountRef(USER_ID), top())
    }

    @Test
    fun upFromTheFirstRowReturnsToYourSettings() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionDown)

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, settingsOpened)
    }

    @Test
    fun aTitleOpensAboveThePageAndBackReturnsToTheSameCard() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val title = top()
        assertEquals(TvTitleRef(TitleKind.Movie, SHARED_TITLE), title)

        back()
        assertEquals(TvAccountRef(USER_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("OK lands on the card the title was opened from", title, top())
    }

    @Test
    fun backFromThePageClosesItOntoTheShell() {
        setHost()
        openAccount()

        back()

        assertEquals(TvShellRoute, top())
    }

    @Test
    fun thePageSurvivesTheActivityBeingRecreated() {
        setHost()
        openAccount()

        composeTestRule.scenario.recreate()
        setHost()

        assertEquals(TvAccountRef(USER_ID), top())
    }

    @Test
    fun backFromARequestReturnsToTheSameCardEvenWhenThePagedRowAnswersLate() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val title = top()
        assertEquals(TvTitleRef(TitleKind.Movie, SHARED_TITLE), title)

        // On the way back the paged list has nothing yet, as a list read afresh has not.
        composeTestRule.runOnUiThread { liveRequests.value = emptyList() }
        back()
        assertEquals(TvAccountRef(USER_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("OK lands on the request card, not on Your settings", title, top())
        assertEquals(0, settingsOpened)
    }

    @Test
    fun eachOfTheThreeRowsAsksForItsTitlesDetails() {
        setHost()
        openAccount()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)

        assertEquals(
            setOf("Movie-$SHARED_TITLE", "Movie-$WATCHED_TITLE", "Movie-$RECENT_TITLE"),
            asked
                .toSet()
                .filterNot {
                    it ==
                        "Movie-$OTHER_TITLE"
                }.toSet(),
        )
    }

    @Test
    fun yourSettingsSheetTakesFocusHoldsTheDpadAndReturnsFocusToTheButton() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("the button opened the sheet", 1, settingsOpened)

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("the sheet took focus, on its first row", 1, firstOptionPressed)

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("Down stays in the sheet, on its last row", 1, secondOptionPressed)
        assertEquals("and never reached the page's rows", TvAccountRef(USER_ID), top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("closing the sheet returns focus to Your settings", 2, settingsOpened)
        assertEquals(1, firstOptionPressed)
    }
}
