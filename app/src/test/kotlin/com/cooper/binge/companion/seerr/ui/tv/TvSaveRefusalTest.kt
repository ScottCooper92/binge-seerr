package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.WriteStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.core.ui.R as UiR

@RunWith(RobolectricTestRunner::class)
class TvSaveRefusalTest {
    @get:Rule
    val composeTestRule = createSeerrComposeRule()

    private fun resolved(
        refusal: SeerrError?,
        status: WriteStatus = WriteStatus.Saved,
        failed: Boolean = false,
    ): SaveStatus {
        val state = EditorState.Ready(draft = Unit, saved = Unit, extras = Unit, saveStatus = status, saveFailed = failed)
        var result: SaveStatus = SaveStatus.Idle
        composeTestRule.setContent {
            BingeTvTheme {
                result = tvSaveStatus(state, refusal)
                TvSaveStatus(status = result, onRetry = {})
            }
        }
        composeTestRule.waitForIdle()
        return result
    }

    @Test
    fun `a refusal takes over the line with the reason the phone's snackbar uses, and offers no Retry`() {
        val reason = ApplicationProvider.getApplicationContext<android.app.Application>().getString(UiR.string.state_error_rejected_message)

        val status = resolved(SeerrError.Rejected)

        assertEquals(SaveStatus.Refused(reason), status)
        composeTestRule.onNodeWithText(reason).assertExists()
        composeTestRule.onNodeWithText("Try again").assertDoesNotExist()
    }

    /** The editor keeps a failed write in a flag beside its write status, so a line that read only the status never showed it. */
    @Test
    fun `a write that failed is a failure with Retry, whatever the write status says`() {
        assertEquals(SaveStatus.Failed, resolved(refusal = null, status = WriteStatus.Idle, failed = true))
        composeTestRule.onNodeWithText("Try again").assertExists()
    }

    @Test
    fun `a refusal takes over from a failure`() {
        assertTrue(resolved(SeerrError.Rejected, failed = true) is SaveStatus.Refused)
    }

    @Test
    fun `with no refusal the line is the status it was`() {
        assertEquals(SaveStatus.Saved, resolved(refusal = null))
    }
}
