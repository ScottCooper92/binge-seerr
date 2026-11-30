package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/** The Search tab under a real D-pad: a result opens by OK, a failed search offers a focusable Try again, and an empty one says so. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSearchFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<TitleResult>()
    private var retries = 0
    private var state: TitleSearchUiState by mutableStateOf(ready())

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitleSearch(
                    state = state,
                    actions =
                        TvTitleSearchActions(
                            onQueryChange = {},
                            onSubmit = {},
                            onRecent = {},
                            onRetry = { retries++ },
                            onLoadMore = {},
                            onOpenTitle = { opened += it },
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun okOnAResultOpensIt() {
        setPage()

        composeTestRule.onNode(hasText("Alpha Film") and isFocusable()).requestFocus()
        composeTestRule.waitForIdle()
        press(Key.DirectionCenter)

        assertEquals(listOf("Alpha Film"), opened.map { it.name })
    }

    @Test
    fun aFailedSearchOffersARetryThatTakesFocus() {
        state = TitleSearchUiState.Error("alpha", SeerrError.Unreachable)
        setPage()

        composeTestRule.onNode(hasTextExactly(string(UiR.string.action_try_again)) and isFocusable()).requestFocus()
        composeTestRule.waitForIdle()
        press(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun aSearchWithNoMatchSaysSo() {
        state = TitleSearchUiState.NoResults("zzz", "zzz", SearchType.All)
        setPage()

        composeTestRule.onNode(hasText("zzz", substring = true)).assertExists()
    }

    private fun press(key: Key) {
        composeTestRule.onRoot().performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }

    private fun ready(): TitleSearchUiState.Ready {
        val all = listOf(title(TitleKind.Movie, 1, "Alpha Film"), title(TitleKind.Series, 2, "Beta Show"))
        return TitleSearchUiState.Ready(
            text = "a",
            results = all,
            loaded = all.size,
            type = SearchType.All,
            counts = emptyMap(),
            genreNames = emptyMap(),
            hasMore = false,
            appending = false,
            appendFailed = false,
            query = "a",
        )
    }

    private fun title(
        kind: TitleKind,
        id: Int,
        name: String,
    ) = TitleResult(kind, id, name, "2024", null, null, null, null, TitleAvailability.None, null)
}
