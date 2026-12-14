package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.binge.designsystem.tv.focus.tvShellArrivalTarget
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.ui.hub.HubAccount
import com.cooper.binge.companion.seerr.ui.hub.HubQuota
import com.cooper.binge.companion.seerr.ui.tv.hub.tvAccountMenu
import com.cooper.binge.companion.seerr.ui.users.UserDetail
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * Opening Watchlist from the avatar's menu and closing it (#3194): focus goes back to the menu that opened it, as it does after Your
 * settings, and not to the hero of the page below.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvWatchlistReturnFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    @Test
    fun backFromTheWatchlistLandsOnTheAvatarMenuNotTheHero() {
        setHost()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionLeft)
        watchlistRow().assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithTag(WATCHLIST_PAGE).assertIsFocused()
        pressBack()
        println(
            "FOCUSDBG " +
                composeTestRule
                    .onAllNodes(
                        androidx.compose.ui.test
                            .isFocused(),
                    ).fetchSemanticsNodes()
                    .map { it.config.toString().take(200) },
        )

        watchlistRow().assertIsFocused()
    }

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val stack = viewModel<TvOverlayStack>()
                val settings = rememberTvAccountSettings()
                val hero = remember { FocusRequester() }
                TvOverlayHost(
                    stack = stack,
                    watchlistEntry = {
                        val page = remember { FocusRequester() }
                        Box(
                            Modifier
                                .size(48.dp)
                                .focusRequester(page)
                                .focusable()
                                .testTag(WATCHLIST_PAGE),
                        )
                        LaunchedEffect(Unit) { page.requestFocus() }
                    },
                ) {
                    ReturnToAvatarWhenWatchlistCloses(stack, settings)
                    TvTabShell(
                        tab = TvTab.Requests,
                        tabs = listOf(TvTab.Requests),
                        home = TvTab.Requests,
                        onSelectTab = {},
                        sheetOpen = false,
                        onOpenSheet = {},
                        onCloseSheet = {},
                        accountReturnEpoch = settings.returnEpoch,
                        account =
                            tvAccountMenu(
                                account = HubAccount(id = 7, name = "Scott", isAdmin = true, avatarUrl = null),
                                detail = UserDetailUiState.Ready(detail()),
                                accountFailed = false,
                                onRetry = {},
                                onSignOut = null,
                                demo = false,
                                onOpenWatchlist = stack::openWatchlist,
                            ),
                        contentRequester = remember { FocusRequester() },
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .size(48.dp)
                                    .tvShellArrivalTarget(hero)
                                    .focusable()
                                    .testTag(HERO),
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun watchlistRow() = composeTestRule.onAllNodes(hasText(string(AdminR.string.user_watchlist)) and isFocusable())[0]

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun detail() =
        UserDetail(
            item =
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
                ),
            permissions = emptySet(),
            quota = HubQuota(movie = null, tv = null),
            watch = null,
            watchlist = emptyList(),
            isSelf = true,
            canEditSettings = false,
            canDelete = false,
            serverUrl = "http://seerr.lan:5055",
            webUrl = "http://seerr.lan:5055/users/7",
            mayOpenWatchlist = true,
        )

    private companion object {
        const val WATCHLIST_PAGE = "watchlist-page"
        const val HERO = "hero"
    }
}
