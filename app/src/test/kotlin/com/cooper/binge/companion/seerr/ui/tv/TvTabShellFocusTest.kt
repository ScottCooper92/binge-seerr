package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.focus.tvShellArrivalTarget
import com.binge.designsystem.tv.nav.LocalTvTopInset
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private val Tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests, TvTab.Issues)

private val DiscoveryTabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Tv)

/** The tabs before the start tab, Requests: Left walks them, then lands on the avatar at the start of the bar. */
private const val TABS_BEFORE_START = 2

/** The tabs after the start tab, Requests: Right walks them, then lands on the gear. */
private const val TABS_AFTER_START = 1

/**
 * The design system's tab scaffold (binge-design-system#1392) under a real D-pad, through this app's [TvTabShell]: where focus
 * starts, that Up reaches the tab, that a tab commits on click, Back from the page to the tab and from another tab to the start
 * tab, the gear's sheet handing focus back to the gear, the avatar's menu, and where the avatar sits in the walk of the bar. Every
 * page is a focusable box that claims the shell's arrival, as a board would.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTabShellFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var tab by mutableStateOf(TvTab.Requests)
    private var tabs by mutableStateOf(Tabs)
    private var home = TvTab.Requests
    private var sheetOpen by mutableStateOf(false)
    private var topLayerOpen by mutableStateOf(false)
    private var plainPage = false
    private var emptyTabs = emptySet<TvTab>()

    private fun setShell() {
        composeTestRule.setContent {
            BingeTvTheme {
                val requester = remember { FocusRequester() }
                TvTabShell(
                    tab = tab,
                    tabs = tabs,
                    home = home,
                    onSelectTab = { tab = it },
                    sheetOpen = sheetOpen,
                    onOpenSheet = { sheetOpen = true },
                    onCloseSheet = { sheetOpen = false },
                    account = TvTopBarAccount(name = "Ada Lovelace", avatarUrl = null),
                    contentRequester = requester,
                    topLayer =
                        if (topLayerOpen) {
                            { closer ->
                                BackHandler { closer.close() }
                                Layer("top-layer")
                            }
                        } else {
                            null
                        },
                    onCloseTopLayer = { topLayerOpen = false },
                    sheet = { Layer("sheet") },
                ) { current -> if (current in emptyTabs) EmptyPlate() else Claiming("page-${current.name}") }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun Claiming(tag: String) {
        val claim = remember { FocusRequester() }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = LocalTvTopInset.current)
                    .testTag(tag)
                    .tvShellArrivalTarget(claim)
                    .focusable(),
        )
    }

    /** The real empty state of the Issues and Requests boards: nothing to focus, and no focus sink of its own. */
    @Composable
    private fun EmptyPlate() {
        TvRowsFallback(
            rows = listOf(TvPagedRows<Any>(count = 0, at = { null })),
            emptyBody = "Nothing here",
            onRetryLoad = {},
            modifier = Modifier.testTag("empty-plate"),
        )
    }

    /** A sheet or a title's page is no destination, so the shell owes it no arrival: it takes focus itself, as a sheet's own page does. */
    @Composable
    private fun Layer(tag: String) {
        val claim = remember { FocusRequester() }
        LaunchedEffect(Unit) { claim.requestFocus() }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag(tag)
                    .focusRequester(claim)
                    .focusable(),
        )
    }

    @Test
    fun focusStartsOnTheStartTabsPage() {
        setShell()

        page(TvTab.Requests).assertIsFocused()
    }

    @Test
    fun upFromThePageLandsOnTheCurrentTab() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionUp)

        item(AdminR.string.hub_section_requests).assertIsFocused()
    }

    @Test
    fun aTabCommitsOnClickAndLeavesFocusOnItAndDownEntersItsPage() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        item(AdminR.string.hub_section_issues).assertIsFocused()
        assertEquals("walking the bar commits nothing", TvTab.Requests, tab)

        composeTestRule.pressOnRoot(Key.Enter)
        assertEquals(TvTab.Issues, tab)
        item(AdminR.string.hub_section_issues).assertIsFocused()
        page(TvTab.Issues).assertIsNotFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)

        page(TvTab.Issues).assertIsFocused()
    }

    @Test
    fun backOnAPageMovesFocusToTheTabAndBackOnAnotherTabGoesToTheStartTab() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.Enter)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        page(TvTab.Issues).assertIsFocused()

        pressBack()
        item(AdminR.string.hub_section_issues).assertIsFocused()
        pressBack()

        assertEquals(TvTab.Requests, tab)
        item(AdminR.string.hub_section_requests).assertIsFocused()
    }

    @Test
    fun backOnTheStartTabIsNotHandledSoTheAppCanClose() {
        setShell()
        pressBack()
        item(AdminR.string.hub_section_requests).assertIsFocused()

        val handled = composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks() }

        assertEquals(false, handled)
    }

    /** The gear is the end of the bar: Right from the last tab lands on it, and Enter opens the sheet. */
    @Test
    fun theGearOpensTheSheetAndClosingItReturnsFocusToTheGear() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        repeat(TABS_AFTER_START + 1) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        item(R.string.shell_tab_settings).assertIsFocused()

        composeTestRule.pressOnRoot(Key.Enter)
        composeTestRule.onNodeWithTag("sheet").assertIsFocused()
        pressBack()
        composeTestRule.settleShellHandOff()

        assertEquals(false, sheetOpen)
        item(R.string.shell_tab_settings).assertIsFocused()
    }

    /** The avatar sits at the start of the bar: Left and Right run the avatar, the tabs, then the gear. */
    @Test
    fun theAvatarIsAtTheStartOfTheBarBeforeTheTabs() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        repeat(TABS_BEFORE_START + 1) { composeTestRule.pressOnRoot(Key.DirectionLeft) }

        item(R.string.tv_account).assertIsFocused()
    }

    @Test
    fun theAvatarsMenuTakesTheFirstBackAndOpensNoSheet() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        repeat(TABS_BEFORE_START + 1) { composeTestRule.pressOnRoot(Key.DirectionLeft) }
        item(R.string.tv_account).assertIsFocused()

        pressBack()

        item(R.string.tv_account).assertIsFocused()
        assertEquals(false, sheetOpen)
        assertEquals(TvTab.Requests, tab)
    }

    @Test
    fun aTopLayerOverAPlainPageHandsFocusBackToIt() {
        plainPage = true
        setShell()
        topLayerOpen = true
        composeTestRule.waitForIdle()
        pressBack()
        composeTestRule.settleShellHandOff()

        page(TvTab.Requests).assertIsFocused()
    }

    @Test
    fun aTopLayerTrapsFocusAndClosingItHandsFocusBackToThePage() {
        setShell()
        topLayerOpen = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("top-layer").assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.onNodeWithTag("top-layer").assertIsFocused()
        pressBack()
        composeTestRule.settleShellHandOff()
        println(
            "FOCUSED NOW: " +
                composeTestRule
                    .onAllNodes(
                        androidx.compose.ui.test
                            .isFocused(),
                    ).fetchSemanticsNodes()
                    .map { it.config.toString() },
        )

        page(TvTab.Requests).assertIsFocused()
    }

    /** Nothing under the bar can take focus, so Down from the tab does nothing: focus stays on the tab, not on something unseen. */
    @Test
    fun downFromTheIssuesTabOnAnEmptyPageKeepsFocusOnTheTab() {
        tab = TvTab.Issues
        emptyTabs = setOf(TvTab.Issues)
        setShell()
        item(AdminR.string.hub_section_issues).requestFocus()
        item(AdminR.string.hub_section_issues).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionDown)

        item(AdminR.string.hub_section_issues).assertIsFocused()
    }

    @Test
    fun downFromTheRequestsTabOnAnEmptyPageKeepsFocusOnTheTab() {
        emptyTabs = setOf(TvTab.Requests)
        setShell()
        item(AdminR.string.hub_section_requests).requestFocus()
        item(AdminR.string.hub_section_requests).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionDown)

        item(AdminR.string.hub_section_requests).assertIsFocused()
    }

    /** A title's page closing over an empty page hands focus up to the bar, which it can still move along. */
    @Test
    fun aTopLayerClosingOverAnEmptyPageLeavesFocusOnTheBar() {
        emptyTabs = setOf(TvTab.Requests)
        setShell()
        topLayerOpen = true
        composeTestRule.waitForIdle()
        pressBack()
        composeTestRule.settleShellHandOff()

        item(AdminR.string.hub_section_requests).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        item(AdminR.string.hub_section_requests).assertIsNotFocused()
    }

    /**
     * The page taking focus straight back after a layer closes leaves nothing owed to the sink, so the bar's Down onto an empty
     * tab later still finds nothing to land on.
     */
    @Test
    fun aHandBackThatNeededNoSinkLeavesNoSinkForALaterEmptyTab() {
        emptyTabs = setOf(TvTab.Issues)
        setShell()
        topLayerOpen = true
        composeTestRule.waitForIdle()
        pressBack()
        composeTestRule.settleShellHandOff()
        page(TvTab.Requests).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.Enter)
        item(AdminR.string.hub_section_issues).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionDown)

        item(AdminR.string.hub_section_issues).assertIsFocused()
    }

    @Test
    fun tabsTheServerAddsLateLeaveFocusOnThePage() {
        home = TvTab.Movies
        tab = TvTab.Movies
        tabs = DiscoveryTabs
        setShell()
        page(TvTab.Movies).assertIsFocused()

        tabs = Tabs
        composeTestRule.waitForIdle()

        page(TvTab.Movies).assertIsFocused()
    }

    @Test
    fun tabsTheServerAddsLateLeaveFocusOnTheTabItIsOn() {
        home = TvTab.Movies
        tab = TvTab.Movies
        tabs = DiscoveryTabs
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_movies).assertIsFocused()

        tabs = Tabs
        composeTestRule.waitForIdle()

        item(R.string.shell_tab_movies).assertIsFocused()
    }

    private fun page(tab: TvTab) = composeTestRule.onNodeWithTag("page-${tab.name}")

    private fun item(labelRes: Int) = composeTestRule.onNode(hasContentDescription(string(labelRes)))

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
