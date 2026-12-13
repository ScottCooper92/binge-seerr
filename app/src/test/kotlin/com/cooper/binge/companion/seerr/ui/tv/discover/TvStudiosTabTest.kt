package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Studios tab: there only when there are studios, and OK on a tile opens its grid where the tile opens one. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvStudiosTabTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<TitleCompany>()

    private fun setPage(
        studios: List<TvStudio>,
        expanded: Boolean = false,
    ) {
        val view = previewTitleView(request = null, studios = studios)
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
                    actionsFocus = remember { FocusRequester() },
                    initialExpanded = expanded,
                    initialTabKey = if (expanded) "studios" else null,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aTitleWithStudiosHasAStudiosTab() {
        setPage(previewStudios())
        composeTestRule.onAllNodes(hasText("Studios")).assertCountEquals(1)
    }

    @Test
    fun aTitleWithNoStudiosHasNoStudiosTab() {
        setPage(emptyList())
        composeTestRule.onAllNodes(hasText("Studios")).assertCountEquals(0)
    }

    @Test
    fun okOnATileThatOpensItsGridOpensItWithItsName() {
        setPage(previewStudios(onClick = { opened += it }), expanded = true)

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf("Warner Bros."), opened.map { it.name })
    }

    @Test
    fun okOnATileThatOpensNothingDoesNothing() {
        setPage(previewStudios(onClick = null), expanded = true)

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(emptyList<TitleCompany>(), opened)
    }
}
