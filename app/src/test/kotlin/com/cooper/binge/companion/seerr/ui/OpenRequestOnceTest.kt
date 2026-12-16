package com.cooper.binge.companion.seerr.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import com.cooper.binge.companion.seerr.ui.discover.title.OpenRequestOnce
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A page asked to open a request's sheet does so once, even when the tab shell builds the page anew (#3218). The shell parks the
 * pages beside the hub when another tab is shown, which drops an entry's own saved state; [OpenedRequests] is the host's.
 */
@RunWith(RobolectricTestRunner::class)
class OpenRequestOnceTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val opened = OpenedRequests(SavedStateHandle())
    private val opens = mutableListOf<Int>()
    private var shown by mutableStateOf(true)

    private fun host() =
        rule.setContent {
            CompositionLocalProvider(LocalOpenedRequests provides opened) {
                if (shown) OpenRequestOnce(REQUEST, ready = true) { opens += it }
            }
        }

    @Test
    fun `a page built anew after its sheet opened does not open it again`() {
        host()
        rule.waitForIdle()
        shown = false
        rule.waitForIdle()
        shown = true
        rule.waitForIdle()

        assertEquals("opened once", listOf(REQUEST), opens)
    }

    @Test
    fun `asking for the request again opens it once more`() {
        host()
        rule.waitForIdle()
        shown = false
        rule.waitForIdle()
        opened.forget(REQUEST)
        shown = true
        rule.waitForIdle()

        assertEquals("opened for each ask", listOf(REQUEST, REQUEST), opens)
    }

    @Test
    fun `the memory is kept in the saved state and cleared with the session`() {
        val state = SavedStateHandle()
        OpenedRequests(state).markOpened(REQUEST)

        assertTrue("a restored host remembers", OpenedRequests(state).isOpened(REQUEST))
        OpenedRequests(state).clear()
        assertFalse("a new session starts clean", OpenedRequests(state).isOpened(REQUEST))
    }

    private companion object {
        const val REQUEST = 7
    }
}
