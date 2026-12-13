package com.cooper.binge.companion.seerr.ui.hub

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.cooper.binge.companion.seerr.util.createSeerrAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The shell tells its hub it is in front only while the app is resumed, so a server that is not answering is not probed from the background. */
@RunWith(RobolectricTestRunner::class)
class ShellVisibleWhileResumedTest {
    @get:Rule
    val rule = createSeerrAndroidComposeRule<ComponentActivity>()

    private val seen = mutableListOf<Boolean>()

    private fun show() {
        rule.setContent { ShellVisibleWhileResumed(key = this, setVisible = { seen += it }) }
        rule.waitForIdle()
    }

    private fun moveTo(state: Lifecycle.State) {
        rule.scenario.moveToState(state)
        rule.waitForIdle()
    }

    @Test
    fun `it is visible while the app is resumed`() {
        show()

        assertEquals(listOf(true), seen)
    }

    @Test
    fun `it stops when the app leaves the front and starts again when it returns`() {
        show()

        moveTo(Lifecycle.State.STARTED)
        assertEquals(listOf(true, false), seen)

        moveTo(Lifecycle.State.RESUMED)
        assertEquals(listOf(true, false, true), seen)
    }

    @Test
    fun `it stops when the app goes to the background`() {
        show()

        moveTo(Lifecycle.State.CREATED)

        assertEquals(false, seen.last())
    }
}
