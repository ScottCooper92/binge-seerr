package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.ui.MediaServerItem
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.tv.TvMediaServerApp
import com.cooper.binge.companion.seerr.ui.tv.tvWatchHandOff
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val OPEN = "Open in Jellyfin"
private const val REQUEST = "Request remaining seasons"
private const val STATUS = "Partial"

/**
 * A title's page where it opens in the media server's app: Open leads and takes focus, then what can still be requested, the status,
 * the watchlist and Block. Without the app the page is as it was. The buttons that leave the row never take focus from one the user is on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleWatchTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var opens = 0
    private var requests = 0
    private val handOff = tvWatchHandOff(listOf(WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN")))) {}
    private var view by mutableStateOf(everything())

    private fun everything(
        request: Boolean = true,
        watch: Boolean = true,
    ) = previewTitleView(
        request = TvRequestAction(REQUEST, fourK = false).takeIf { request },
        status = TvStatusAction(STATUS),
        watchlist = TvWatchlistAction(onList = false),
        canBlock = true,
        watch = handOff.takeIf { watch },
    )

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions = TvTitlePageActions(onRequest = { requests++ }, onOpenTitle = {}, onWatch = { opens++ }),
                    actionsFocus = remember { FocusRequester() },
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun button(label: String) = composeTestRule.onNode(hasText(label) and isFocusable())

    @Test
    fun openLeadsTheRowAndTakesFocusOnArrival() {
        setPage()

        button(OPEN).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        button(REQUEST).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        button(STATUS).assertIsFocused()
    }

    @Test
    fun okOnOpenOpensTheTitle() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, opens)
        assertEquals(0, requests)
    }

    @Test
    fun withNothingToRequestTheStatusKeepsItsButtonAfterOpen() {
        view = everything(request = false)
        setPage()

        button(OPEN).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        button(STATUS).assertIsFocused()
    }

    @Test
    fun withoutTheAppThePageIsAsItWas() {
        view = everything(watch = false)
        setPage()

        composeTestRule.onAllNodes(hasText(OPEN)).assertCountEquals(0)
        button(REQUEST).assertIsFocused()
    }

    @Test
    fun theRequestLeavingNeverMovesFocusOffOpen() {
        setPage()
        button(OPEN).assertIsFocused()

        view = everything(request = false)
        composeTestRule.waitForIdle()

        button(OPEN).assertIsFocused()
    }

    @Test
    fun theRequestLeavingWhileFocusedLeavesFocusInTheRow() {
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        button(REQUEST).assertIsFocused()

        view = everything(request = false)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused()).assertExists()
    }

    @Test
    fun theRowGainingOpenAfterLoadingLeavesFocusOnWhatTheUserIsOn() {
        view = everything(watch = false)
        setPage()
        button(REQUEST).assertIsFocused()

        view = everything()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused()).assertExists()
    }

    @Test
    fun theStatusSheetOfATitleWithOpenReturnsToTheStatusButton() {
        assertEquals(true, everything().hasStatusButton)
        assertEquals(false, previewTitleView(watch = null).hasStatusButton)
    }

    @Test
    fun theHandOffIsTheSameAsTheRequestPagesForTheSameTitle() {
        val item = mediaServerItemOf(SeerrMediaServer.Jellyfin, "https://jf.example/web/#/details?id=abc123")

        assertEquals(MediaServerItem(SeerrMediaServer.Jellyfin, "abc123"), item)
        assertEquals("abc123", TvMediaServerApp.Jellyfin.intentFor("abc123").getStringExtra("ItemId"))
    }

    @Test
    fun aServerWithNoTvAppOrNoItemHasNoHandOff() {
        assertNull(mediaServerItemOf(SeerrMediaServer.Plex, "https://plex.example/web/#/details?id=abc"))
        assertNull(mediaServerItemOf(SeerrMediaServer.Jellyfin, "https://jf.example/web/#/home"))
        assertNull(mediaServerItemOf(SeerrMediaServer.Jellyfin, null))
    }
}
