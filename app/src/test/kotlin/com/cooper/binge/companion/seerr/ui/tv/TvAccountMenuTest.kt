package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.binge.designsystem.tv.focus.tvShellArrivalTarget
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hub.HubAccount
import com.cooper.binge.companion.seerr.ui.hub.HubQuota
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.tv.hub.ACCOUNT_MENU_LINES_TAG
import com.cooper.binge.companion.seerr.ui.tv.hub.tvAccountMenu
import com.cooper.binge.companion.seerr.ui.users.UserDetail
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The account menu on the bar's avatar (#1916): who is signed in and what is left of each quota, with Sign out last for a
 * session sign-in, asking first; a Retry when the account could not be read; and a menu that holds its height while the
 * quota loads. The menu is the design system's, so its own keys are its tests'; these are what this app puts in it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvAccountMenuTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var retries = 0
    private var signOuts = 0
    private var watchlistOpens = 0
    private var settingsOpens = 0
    private var returnEpoch by mutableIntStateOf(0)
    private var detail by mutableStateOf<UserDetailUiState?>(null)
    private var opened = 0

    @Test
    fun theHeaderNamesTheAccountWithItsRoleAndOrigin() {
        setBar(detail = UserDetailUiState.Ready(detail()))
        focusAvatar()

        composeTestRule.onNodeWithText("Scott", useUnmergedTree = true).assertExists()
        composeTestRule
            .onNode(
                hasText(string(UiR.string.hub_role_admin) + " · " + string(AdminR.string.user_origin_jellyfin), substring = true),
            ).assertExists()
    }

    /** One line for movies and one for TV under the header, which already names the account: the name is not said again, nor an email. */
    @Test
    fun theMenuShowsAMoviesLineAndATvLineAndNoRepeatedName() {
        setBar(detail = UserDetailUiState.Ready(detail()))
        focusAvatar()

        composeTestRule.onAllNodes(hasText("Scott"), useUnmergedTree = true).assertCountEquals(1)
        composeTestRule.onNodeWithText("scott@example.com · scott").assertDoesNotExist()
        composeTestRule.onNodeWithText(movies("7 of 10 left", "Every 7 days")).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.hub_quota_tv) + " · " + string(UiR.string.hub_quota_unlimited)).assertExists()
    }

    /** With neither type metered one line says so, in the phone's words. */
    @Test
    fun unmeteredQuotaReadsUnlimitedInOneLine() {
        setBar(detail = UserDetailUiState.Ready(detail(HubQuota(movie = null, tv = null))))
        focusAvatar()

        composeTestRule
            .onNodeWithText(string(UiR.string.hub_quota_title) + " · " + string(UiR.string.hub_quota_unlimited))
            .assertExists()
        composeTestRule.onAllNodes(hasText(string(UiR.string.hub_quota_tv) + " ·", substring = true)).assertCountEquals(0)
    }

    /** A spent bucket says None left, with the period it resets on, and each type has its own line. */
    @Test
    fun aSpentTypeSaysNoneLeftWithItsPeriod() {
        val quota =
            HubQuota(
                movie = HubQuotaBucket(limit = 10, remaining = 7, days = 7),
                tv = HubQuotaBucket(limit = 5, remaining = 0, days = 7),
            )
        setBar(detail = UserDetailUiState.Ready(detail(quota)))
        focusAvatar()

        composeTestRule.onNodeWithText(movies("7 of 10 left", "Every 7 days")).assertExists()
        composeTestRule
            .onNodeWithText(
                string(UiR.string.hub_quota_tv) + " · " + string(R.string.tv_hub_quota_none_left) + " · Every 7 days",
            ).assertExists()
    }

    /** The hook for what is marked visible only while the menu is open is composed then, and not before. */
    @Test
    fun whileOpenIsComposedOnlyWhileTheMenuIsOpen() {
        setBar(detail = UserDetailUiState.Ready(detail()))
        assertEquals(0, opened)

        focusAvatar()
        assertTrue(opened > 0)
    }

    /** The menu opens before the quota has loaded and must not grow when the numbers arrive. */
    @Test
    fun theLinesHoldTheirHeightWhileTheQuotaLoads() {
        setBar(detail = UserDetailUiState.Seeded(user()))
        focusAvatar()
        val loading = composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot()
        composeTestRule.onAllNodes(hasText(string(R.string.hub_stat_placeholder), substring = true)).assertCountEquals(2)

        detail = UserDetailUiState.Ready(detail())
        composeTestRule.waitForIdle()

        val loaded = composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot()
        assertEquals(loading.height, loaded.height)
    }

    /** At 1.5x text a long wording wraps, and the lines were sized for it, so the loaded quota is no taller than the loading one. */
    @Test
    fun theLinesHoldTheirHeightAtLargeText() {
        val spent =
            HubQuota(
                movie = HubQuotaBucket(limit = 10, remaining = 0, days = 30),
                tv = HubQuotaBucket(limit = 10, remaining = 0, days = 30),
            )
        setBar(detail = UserDetailUiState.Seeded(user()), fontScale = LARGE_TEXT)
        focusAvatar()
        val loading = composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot().height

        detail = UserDetailUiState.Ready(detail(spent))
        composeTestRule.waitForIdle()

        assertEquals(loading, composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot().height)
    }

    /** Before the account's own read has answered nothing is known of it but a dash, in the same one line. */
    @Test
    fun anUnreadAccountHoldsTheSameHeightAsALoadedOne() {
        setBar(detail = UserDetailUiState.Loading)
        focusAvatar()
        val loading = composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot().height

        detail = UserDetailUiState.Ready(detail())
        composeTestRule.waitForIdle()

        assertEquals(loading, composeTestRule.onNodeWithTag(ACCOUNT_MENU_LINES_TAG).getUnclippedBoundsInRoot().height)
    }

    @Test
    fun aFailedReadOffersRetry() {
        setBar(detail = UserDetailUiState.Error(SeerrError.Unreachable))
        focusAvatar()

        retryRow().assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    /** Watchlist, then Your settings, then Sign out last: the order of the rows, each opening what it names. */
    @Test
    fun theRowsAreWatchlistThenYourSettingsThenSignOut() {
        setBar(detail = UserDetailUiState.Ready(detail(watchlist = true)), canOpenWatchlist = true, canOpenSettings = true)
        focusAvatar()
        row(AdminR.string.user_watchlist).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(1, watchlistOpens)

        focusAvatar()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        row(R.string.tv_account_settings).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(1, settingsOpens)

        focusAvatar()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        signOutRow().assertIsFocused()
    }

    /** A row the account may not use is not offered: no Watchlist where the server has none, no Your settings where it may not edit them. */
    @Test
    fun rowsTheAccountMayNotUseAreLeftOut() {
        setBar(
            detail = UserDetailUiState.Ready(detail(watchlist = false, canEditSettings = false)),
            canOpenWatchlist = true,
            canOpenSettings = true,
        )
        focusAvatar()

        composeTestRule.onAllNodes(hasText(string(AdminR.string.user_watchlist)) and isFocusable()).assertCountEquals(0)
        composeTestRule.onAllNodes(hasText(string(R.string.tv_account_settings)) and isFocusable()).assertCountEquals(0)
        signOutRow().assertIsFocused()
    }

    @Test
    fun aKeyConnectionHasNoSignOut() {
        setBar(detail = UserDetailUiState.Ready(detail()), canSignOut = false)
        focusAvatar()

        composeTestRule.onNodeWithText(string(R.string.tv_account_sign_out)).assertDoesNotExist()
    }

    /** Sign out is last and destructive, and asks before it ends the session. */
    @Test
    fun signOutIsLastAndAsksFirst() {
        setBar(detail = UserDetailUiState.Ready(detail()))
        focusAvatar()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        signOutRow().assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_account_sign_out_title)).assertExists()
        assertEquals(0, signOuts)

        composeTestRule
            .onAllNodes(hasText(string(R.string.tv_account_sign_out)) and isFocusable())
            .filterToOne(hasAnyAncestor(isDialog()))
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()

        assertEquals(1, signOuts)
    }

    /** The menu opens on its first row, Down walks it to Sign out, Select asks first, and each Back undoes one layer: the dialog onto its row, then the menu onto the avatar. */
    @Test
    fun theMenuAndItsConfirmReturnFocusOneLayerAtATime() {
        setBar(detail = UserDetailUiState.Ready(detail(watchlist = true)), canOpenWatchlist = true)
        focusAvatar()
        row(AdminR.string.user_watchlist).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        signOutRow().assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_account_sign_out_title)).assertExists()
        assertEquals(0, signOuts)

        // A Robolectric dialog window takes no Back key, so Cancel stands in: it runs the same dismiss request Back does.
        composeTestRule
            .onAllNodes(hasText(string(DesR.string.action_cancel)) and isFocusable())
            .filterToOne(hasAnyAncestor(isDialog()))
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(R.string.tv_account_sign_out_title)).assertDoesNotExist()
        signOutRow().assertIsFocused()
        assertEquals(0, signOuts)

        pressBack()
        avatar().assertIsFocused()
        composeTestRule.onAllNodes(hasText(string(R.string.tv_account_sign_out)) and isFocusable()).assertCountEquals(0)
    }

    @Test
    fun withTheMenuClosedDownFromTheAvatarReachesThePage() {
        setBar(detail = UserDetailUiState.Ready(detail()))
        focusAvatar()
        pressBack()
        avatar().assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionDown)

        composeTestRule.onNodeWithTag(PAGE).assertIsFocused()
    }

    /** The remote's arrival on the avatar alone opens the menu, with no Select, as in the other TV app, and focus goes in to its first row. */
    @Test
    fun arrivingOnTheAvatarFromTheFirstTabOpensTheMenu() {
        setBar(detail = UserDetailUiState.Ready(detail()), tabs = listOf(TvTab.Requests, TvTab.Issues))
        composeTestRule.onNode(hasContentDescription(string(AdminR.string.hub_section_requests)) and isFocusable()).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionLeft)

        signOutRow().assertIsFocused()
        composeTestRule.onNodeWithText("Scott", useUnmergedTree = true).assertExists()
    }

    /** The account settings sheet closing moves [returnEpoch]: focus goes back to the avatar, whose menu opens onto its first row, once. */
    @Test
    fun theAccountSettingsSheetClosingReturnsFocusToTheAvatarMenu() {
        setBar(detail = UserDetailUiState.Ready(detail(watchlist = true)), canOpenWatchlist = true)
        composeTestRule.onNodeWithTag(PAGE).assertIsFocused()

        returnEpoch++
        composeTestRule.waitForIdle()

        row(AdminR.string.user_watchlist).assertIsFocused()
    }

    private fun setBar(
        detail: UserDetailUiState?,
        canSignOut: Boolean = true,
        canOpenWatchlist: Boolean = false,
        canOpenSettings: Boolean = false,
        tabs: List<TvTab> = listOf(TvTab.Requests),
        fontScale: Float = 1f,
    ) {
        this.detail = detail
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BingeTvTheme {
                    val page = remember { FocusRequester() }
                    TvTabShell(
                        tab = TvTab.Requests,
                        tabs = tabs,
                        home = TvTab.Requests,
                        onSelectTab = {},
                        sheetOpen = false,
                        onOpenSheet = {},
                        onCloseSheet = {},
                        accountReturnEpoch = returnEpoch,
                        account =
                            tvAccountMenu(
                                account = HubAccount(id = 7, name = "Scott", isAdmin = true, avatarUrl = null),
                                detail = this@TvAccountMenuTest.detail,
                                accountFailed = false,
                                onRetry = { retries++ },
                                onSignOut = if (canSignOut) ({ signOuts++ }) else null,
                                onOpenWatchlist = if (canOpenWatchlist) ({ watchlistOpens++ }) else null,
                                onOpenSettings = if (canOpenSettings) ({ settingsOpens++ }) else null,
                                demo = false,
                                whileOpen = { SideEffect { opened++ } },
                            ),
                        contentRequester = remember { FocusRequester() },
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .size(PAGE_SIZE)
                                    .tvShellArrivalTarget(page)
                                    .focusable()
                                    .testTag(PAGE),
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun avatar() = composeTestRule.onNode(hasContentDescription(string(R.string.tv_account)) and isFocusable())

    /** Reaches the avatar as the remote does, Up out of the page to the first tab and Left to the avatar: a request into the bar is routed to its entry tab. */
    private fun focusAvatar() {
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionLeft)
    }

    private fun row(label: Int) =
        composeTestRule
            .onAllNodes(
                hasText(string(label)) and isFocusable(),
            ).filterToOne(!hasContentDescription(string(R.string.tv_account)))

    private fun movies(
        left: String,
        period: String,
    ) = string(UiR.string.hub_quota_movies) + " · " + left + " · " + period

    private fun retryRow() = composeTestRule.onNode(hasText(string(UiR.string.action_try_again)) and isFocusable())

    private fun signOutRow() =
        composeTestRule.onAllNodes(hasText(string(R.string.tv_account_sign_out)) and isFocusable()).filterToOne(!hasAnyAncestor(isDialog()))

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun user() =
        UserItem(
            id = 7,
            name = "Scott",
            email = "scott@example.com",
            handle = "scott",
            avatarUrl = null,
            origin = UserOrigin.Jellyfin,
            permissions = 2,
            requestCount = 3,
            createdAtMillis = null,
        )

    private fun detail(
        quota: HubQuota = HubQuota(movie = HubQuotaBucket(limit = 10, remaining = 7, days = 7), tv = null),
        watchlist: Boolean = false,
        canEditSettings: Boolean = true,
    ) = UserDetail(
        item = user(),
        permissions = emptySet(),
        quota = quota,
        watch = null,
        watchlist = emptyList(),
        isSelf = true,
        canEditSettings = canEditSettings,
        canDelete = false,
        serverUrl = "http://seerr.lan:5055",
        webUrl = "http://seerr.lan:5055/users/7",
        mayOpenWatchlist = watchlist,
    )

    private companion object {
        const val PAGE = "page"
        const val LARGE_TEXT = 1.5f
        val PAGE_SIZE: Dp = 48.dp
    }
}
