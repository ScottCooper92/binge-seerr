package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.discover.request.RequestRead
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/**
 * The TV request sheet under a real D-pad: where focus lands as it opens, each page of choices and Back from it, a destination that
 * arrives after the form, a press on Request while it sends, and a read that failed. The view model is replaced by a state held here, so
 * what is under test is the sheet's own focus.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestSheetPagesFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf<RequestSheetUiState>(previewRequestState())
    private val log = mutableListOf<String>()
    private var dismissed = 0

    private val actions =
        TvRequestSheetActions(
            onUse4k = { value ->
                log += "4k=$value"
                (state as? RequestSheetUiState.Ready)?.let { state = it.copy(use4k = value) }
            },
            onToggleSeason = { log += "season=$it" },
            onSelectServer = { log += "server=$it" },
            onSelectProfile = { log += "profile=$it" },
            onSelectFolder = { log += "folder=$it" },
            onRetryRead = { log += "retry=$it" },
            onSubmit = { log += "submit" },
            onReload = { log += "reload" },
        )

    private fun open(initial: RequestSheetUiState) {
        state = initial
        composeTestRule.setContent {
            BingeTvTheme {
                TvSideSheetStack(root = REQUEST_PAGE_ROOT, onDismissRequest = { dismissed++ }) { nav ->
                    val ready = state as? RequestSheetUiState.Ready
                    TvRequestSheetPages(
                        target = ready?.target ?: previewRequestState().target,
                        state = state,
                        server = TvRequestServerState.Ready("Home server", null),
                        page = nav.page,
                        rows = nav.toSheetRows(),
                        onOpen = { nav.push(it, it) },
                        actions = actions,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun row(label: String): SemanticsNodeInteraction =
        composeTestRule.onNode(
            (hasText(label) or hasAnyDescendant(hasText(label))) and isFocusable(),
        )

    private fun request() = row(string(DiscoverR.string.request_sheet_submit))

    private fun press(key: Key = Key.DirectionCenter) {
        composeTestRule.pressOnRoot(key)
        composeTestRule.waitForIdle()
    }

    private fun back() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aFilmOpensOnRequest() {
        open(previewRequestState())

        request().assertIsFocused()
    }

    @Test
    fun aFormThatLoadsAfterTheSheetOpensTakesFocusOnceOnRequest() {
        open(RequestSheetUiState.Loading)

        state = previewRequestState(versions = true, destination = PreviewDestination.Ready)
        composeTestRule.waitForIdle()

        request().assertIsFocused()
    }

    @Test
    fun aShowWithNothingTickedOpensOnItsFirstOpenSeason() {
        open(previewRequestState(show = true))

        row("Season 2").assertIsFocused()
    }

    @Test
    fun theHeaderNamesTheServerAndTakesNoFocus() {
        open(previewRequestState())

        composeTestRule.onNode(hasText("Home server")).assertExists()
        composeTestRule.onNode(hasText("Home server") and isFocusable()).assertDoesNotExist()
        composeTestRule.onNode(hasText("Heat") and isFocusable()).assertDoesNotExist()
    }

    @Test
    fun theVersionPageOpensFromItsRowAppliesAtOnceAndBackReturnsToTheRow() {
        open(previewRequestState(versions = true))
        row(string(R.string.tv_request_version)).requestFocus()
        composeTestRule.waitForIdle()

        press()
        row(string(R.string.version_standard)).assertIsFocused()
        press(Key.DirectionDown)
        row(string(DiscoverR.string.request_sheet_4k)).assertIsFocused()
        press()

        assertEquals(listOf("4k=true"), log)
        back()

        row(string(R.string.tv_request_version)).assertIsFocused()
        assertEquals(0, dismissed)
    }

    @Test
    fun eachDestinationRowOpensItsPageAndBackReturnsToIt() {
        open(previewRequestState(destination = PreviewDestination.Ready))
        val rows =
            listOf(
                UiR.string.advanced_server to "Radarr Anime",
                UiR.string.advanced_profile to "Ultra-HD",
                UiR.string.advanced_root_folder to "/media/anime",
            )

        rows.forEach { (label, other) ->
            row(string(label)).requestFocus()
            composeTestRule.waitForIdle()
            press()
            row(other).assertExists()
            back()
            row(string(label)).assertIsFocused()
        }
        assertEquals(0, dismissed)
    }

    @Test
    fun aChoicePageNamesItselfOnceAndOpensOnTheTickedChoice() {
        open(previewRequestState(destination = PreviewDestination.Ready, use4k = false))
        row(string(UiR.string.advanced_profile)).requestFocus()
        composeTestRule.waitForIdle()

        press()

        composeTestRule.onAllNodes(hasText(string(UiR.string.advanced_profile))).assertCountEquals(1)
        row("HD - 1080p (default)").assertIsFocused()
    }

    @Test
    fun aFailedSendSaysSoInTheSendsWords() {
        open(previewRequestState(failed = true))

        composeTestRule.onNode(hasText(string(DiscoverR.string.request_sheet_failed_unreachable))).assertExists()
    }

    @Test
    fun choosingOnAPageAppliesIt() {
        open(previewRequestState(destination = PreviewDestination.Ready))
        row(string(UiR.string.advanced_profile)).requestFocus()
        composeTestRule.waitForIdle()

        press()
        row("Ultra-HD").requestFocus()
        composeTestRule.waitForIdle()
        press()

        assertEquals(listOf("profile=2"), log)
    }

    @Test
    fun aDestinationThatArrivesLateLeavesFocusOnRequest() {
        open(previewRequestState(destination = PreviewDestination.LoadingServers))
        request().assertIsFocused()

        state = previewRequestState(destination = PreviewDestination.LoadingChoices)
        composeTestRule.waitForIdle()
        request().assertIsFocused()

        state = previewRequestState(destination = PreviewDestination.Ready)
        composeTestRule.waitForIdle()
        request().assertIsFocused()
        row(string(UiR.string.advanced_profile)).assertExists()
    }

    @Test
    fun aPressOnRequestWhileItSendsDoesNothingAndFocusStays() {
        open(previewRequestState(submitting = true))
        request().assertIsFocused()

        press()
        press()

        assertTrue(log.isEmpty())
        request().assertIsFocused()
    }

    @Test
    fun requestSendsOnce() {
        open(previewRequestState())

        press()

        assertEquals(listOf("submit"), log)
    }

    @Test
    fun aFailedServerReadIsOneRowThatRetriesIt() {
        open(previewRequestState(destination = PreviewDestination.FailedServers))

        row(string(DiscoverR.string.request_sheet_servers_failed)).requestFocus()
        composeTestRule.waitForIdle()
        press()

        assertEquals(listOf("retry=${RequestRead.Servers}"), log)
        composeTestRule.onNode(hasText(string(UiR.string.advanced_profile))).assertDoesNotExist()
    }

    @Test
    fun aFailedChoicesReadKeepsTheServerRowAndRetriesTheChoices() {
        open(previewRequestState(destination = PreviewDestination.FailedChoices))

        row(string(DiscoverR.string.request_sheet_choices_failed)).requestFocus()
        composeTestRule.waitForIdle()
        press()

        assertEquals(listOf("retry=${RequestRead.Choices}"), log)
        row(string(UiR.string.advanced_server)).assertExists()
    }

    @Test
    fun backFromTheFormClosesTheSheet() {
        open(previewRequestState())

        back()

        assertEquals(1, dismissed)
    }
}
