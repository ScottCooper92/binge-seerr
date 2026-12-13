package com.cooper.binge.companion.seerr.ui.discover.collection

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val SHEET_CLOSE_MILLIS = 5_000L

/**
 * The collection page's More opens a sheet, as the title page's does, not a dropdown. A tap closes the sheet first and then acts,
 * and dismissing it does nothing.
 */
@RunWith(RobolectricTestRunner::class)
class CollectionOverflowActionTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private var blocks = 0
    private var unblocks = 0

    private fun show(blocked: Boolean) {
        rule.setContent {
            SeerrTheme {
                CollectionOverflowAction(
                    glassBackgroundAlpha = 1f,
                    blocked = blocked,
                    enabled = true,
                    onBlock = { blocks++ },
                    onUnblock = { unblocks++ },
                )
            }
        }
    }

    private val block get() = string(R.string.collection_page_block)
    private val unblock get() = string(R.string.collection_page_unblock)

    private fun openMore() = rule.onNodeWithContentDescription(string(R.string.overflow_menu)).performClick()

    @Test
    fun `More shows nothing until it is tapped, then opens the sheet with the one row`() {
        show(blocked = false)
        rule.onAllNodes(hasText(block)).assertCountEquals(0)

        openMore()
        rule.waitForIdle()

        rule.onNodeWithText(block).assertExists()
    }

    @Test
    fun `Block closes the sheet and then asks, and nothing else is called`() {
        show(blocked = false)
        openMore()
        rule.waitForIdle()

        rule.onNodeWithText(block).performClick()
        rule.waitForIdle()

        assertEquals(1, blocks)
        assertEquals(0, unblocks)
        rule.onAllNodes(hasText(block)).assertCountEquals(0)
    }

    @Test
    fun `Unblock is a plain row that closes the sheet and unblocks`() {
        show(blocked = true)
        openMore()
        rule.waitForIdle()
        rule.onAllNodes(hasText(block)).assertCountEquals(0)

        rule.onNodeWithText(unblock).performClick()
        rule.waitForIdle()

        assertEquals(1, unblocks)
        assertEquals(0, blocks)
        rule.onAllNodes(hasText(unblock)).assertCountEquals(0)
    }

    @Test
    fun `dismissing the sheet does nothing`() {
        show(blocked = false)
        openMore()
        rule.waitForIdle()

        rule.onNode(hasContentDescription("Close sheet")).performClick()
        rule.waitUntil(timeoutMillis = SHEET_CLOSE_MILLIS) { rule.onAllNodes(hasText(block)).fetchSemanticsNodes().isEmpty() }

        assertEquals(0, blocks)
        assertEquals(0, unblocks)
    }
}
