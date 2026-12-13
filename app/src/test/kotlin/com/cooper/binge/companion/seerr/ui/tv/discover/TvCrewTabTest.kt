package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun person(
    id: Int,
    job: String,
) = TitlePerson(id, "Person $id", job, null)

/** What the Crew tab holds, and that it is a tab of the page only when there is crew. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvCrewTabTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<TvPersonRef>()

    @Test
    fun theKeyCrewComesFirstThenTheRestInTheServersOrder() {
        val key = listOf(person(1, "Director, Writer"), person(2, "Producer"))
        val others = listOf(person(3, "Gaffer"), person(4, "Editor"))

        assertEquals(listOf(1, 2, 3, 4), crewTab(key, others).map { it.personId })
    }

    @Test
    fun aPersonListedInBothGroupsIsOneCell() {
        val key = listOf(person(1, "Director"))
        val others = listOf(person(1, "Writer"), person(2, "Editor"))

        assertEquals(listOf(1, 2), crewTab(key, others).map { it.personId })
        assertEquals("Director", crewTab(key, others).first().role)
    }

    @Test
    fun aBigFilmsCrewIsHeldToTheTabsLimitWithTheKeyCrewKept() {
        val key = listOf(person(1, "Director"))
        val others = List(CREW_TAB_LIMIT * 4) { person(100 + it, "Set dresser") }

        val shown = crewTab(key, others)

        assertEquals(CREW_TAB_LIMIT, shown.size)
        assertEquals(1, shown.first().personId)
    }

    @Test
    fun seeAllIsOfferedOnlyWhereTheCrewHoldsMoreThanTheTabShows() {
        val key = listOf(person(1, "Director"))
        val upToTheLimit = List(CREW_TAB_LIMIT - 1) { person(100 + it, "Editor") }

        assertFalse("exactly the limit is everyone", crewTabHasMore(key, upToTheLimit))
        assertTrue("one more is not shown", crewTabHasMore(key, upToTheLimit + person(999, "Gaffer")))
        assertFalse(crewTabHasMore(emptyList(), emptyList()))
    }

    @Test
    fun aPersonListedTwiceCountsOnceTowardsTheLimit() {
        val key = listOf(person(1, "Director"))
        val others = List(CREW_TAB_LIMIT - 1) { person(100 + it, "Editor") } + person(1, "Writer")

        assertFalse(crewTabHasMore(key, others))
    }

    @Test
    fun theTabKeepsAtMostTwentyPeopleSoSeeAllIsWithinReach() {
        assertEquals(20, CREW_TAB_LIMIT)
    }

    @Test
    fun noCrewIsNoCells() {
        assertEquals(emptyList<TitlePerson>(), crewTab(emptyList(), emptyList()))
    }

    private fun setPage(withCrew: Boolean) {
        val view = previewTitleView(request = null, withCrew = withCrew)
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}, onOpenPerson = { opened += it }),
                    actionsFocus = remember { FocusRequester() },
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aTitleWithCrewHasACrewTabAndOneWithNoneDoesNot() {
        setPage(withCrew = true)
        composeTestRule.onAllNodes(hasText("Crew")).assertCountEquals(1)
    }

    @Test
    fun aTitleWithNoCrewHasNoCrewTab() {
        setPage(withCrew = false)
        composeTestRule.onAllNodes(hasText("Crew")).assertCountEquals(0)
    }

    @Test
    fun okOnAPersonOfTheCrewTabOpensThem() {
        val view = previewTitleView(request = null, withCrew = true)
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}, onOpenPerson = { opened += it }),
                    actionsFocus = remember { FocusRequester() },
                    initialExpanded = true,
                    initialTabKey = "crew",
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(TvPersonRef(500)), opened)
        composeTestRule.onAllNodes(isFocused()).assertCountEquals(1)
    }
}
