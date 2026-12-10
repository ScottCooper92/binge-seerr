package com.cooper.binge.companion.seerr.ui.discover.title

import android.content.Intent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

private val PLAY = WatchChoice("Ephyra", WatchVerb.Play, Intent("test.PLAY"))
private val OPEN = WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN"))

/** The Watch sheet's rows each launch another app, so they say they leave this one and have no radio to select. */
@RunWith(RobolectricTestRunner::class)
class WatchChoiceContentTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    @Test
    fun `every row leaves the app and none is a radio`() {
        rule.setContent { WatchChoiceContent(choices = listOf(PLAY, OPEN), onPick = {}) }

        val external = string(DesR.string.cd_list_item_external)
        listOf(playLabel(), openLabel()).forEach { label ->
            rule.onNodeWithText(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, external))
        }
        rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertCountEquals(0)
    }

    private fun playLabel() = string(UiR.string.watch_play_in_named, "Ephyra")

    private fun openLabel() = string(UiR.string.open_in_named, "Jellyfin")

    @Test
    fun `a tap picks its row`() {
        val picked = mutableListOf<WatchChoice>()
        rule.setContent { WatchChoiceContent(choices = listOf(PLAY, OPEN), onPick = { picked += it }) }

        rule.onNodeWithText(openLabel()).performClick()

        assertEquals(listOf(OPEN), picked)
    }

    @Test
    fun `a tap on the sheet's row closes it and picks`() {
        val picked = mutableListOf<WatchChoice>()
        var dismissed = 0
        rule.setContent { WatchChoiceSheet(choices = listOf(PLAY, OPEN), onPick = { picked += it }, onDismiss = { dismissed++ }) }

        rule.onNodeWithText(playLabel()).performClick()

        assertEquals(listOf(PLAY), picked)
        assertEquals(1, dismissed)
    }
}
