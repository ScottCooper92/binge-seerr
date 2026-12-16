package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.ReadBackCheck
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.presentation.editor.SaveFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * A page whose server keeps a value other than the one sent reports a save that was not kept, not a "Saved" the next screen
 * contradicts (#3226). The page's `write` answers with the record read back from the server, which the editor compares.
 */
class ReadBackCheckTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModels = ViewModelStore()

    @After
    fun tearDown() = viewModels.clear()

    /** A page over one number, whose server keeps [kept] instead of what it is sent, when it has one. */
    private class NumberPage(
        dispatcher: CoroutineDispatcher,
        appScope: CoroutineScope,
        check: ReadBackCheck<Int>,
        private val kept: Int?,
    ) : SettingsEditorViewModel<Int, Unit>(Unit, dispatcher, appScope, WriteReporting {}, check) {
        override suspend fun load() = 1

        override suspend fun write(draft: Int): Int = kept ?: draft
    }

    private suspend fun kotlinx.coroutines.test.TestScope.page(
        check: ReadBackCheck<Int>,
        kept: Int?,
    ): NumberPage {
        val page = NumberPage(mainDispatcherRule.dispatcher, backgroundScope, check, kept)
        viewModels.put("page", page)
        page.reload()
        runCurrent()
        return page
    }

    private fun NumberPage.ready() = state.value as EditorState.Ready<Int, Unit>

    @Test
    fun `a change the server did not keep is reported as not kept, with the draft on screen and the server's record as saved`() =
        runTest(mainDispatcherRule.dispatcher) {
            val page = page(ReadBackCheck.everything(), kept = 1)

            page.edit { 5 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            val ready = page.ready()
            assertTrue(ready.saveFailed)
            assertEquals(SaveFailure.NotKept, ready.saveFailure)
            assertEquals(5, ready.draft)
            assertEquals(1, ready.saved)
        }

    @Test
    fun `a change the server kept is saved`() =
        runTest(mainDispatcherRule.dispatcher) {
            val page = page(ReadBackCheck.everything(), kept = null)

            page.edit { 5 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            assertFalse(page.ready().saveFailed)
            assertEquals(5, page.ready().saved)
        }

    @Test
    fun `a value the server tidies is kept when the page says how`() =
        runTest(mainDispatcherRule.dispatcher) {
            val page = page(ReadBackCheck.normalised { it.coerceAtMost(10) }, kept = 10)

            page.edit { 50 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            assertFalse(page.ready().saveFailed)
            assertEquals(10, page.ready().saved)
        }
}
