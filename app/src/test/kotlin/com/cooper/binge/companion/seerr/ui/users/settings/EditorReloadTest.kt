package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.ReadBackCheck
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.presentation.editor.SaveFailure
import com.cooper.homelab.core.presentation.editor.WriteStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** A save-as-made editor over one number on a fake server, whose writes the test answers one at a time. */
private class NumberEditorViewModel(
    dispatcher: CoroutineDispatcher,
    appScope: CoroutineScope,
) : SettingsEditorViewModel<Int, Unit>(Unit, dispatcher, appScope, WriteReporting {}, ReadBackCheck.everything()) {
    var server = 0
    val writes = mutableListOf<CompletableDeferred<Unit>>()

    override suspend fun load() = server

    override suspend fun write(draft: Int): Int {
        CompletableDeferred<Unit>().also { writes += it }.await()
        server = draft
        return draft
    }
}

/** #958: reading the record again does not race a save-as-made write that is waiting, running or failed. */
class EditorReloadTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModels = ViewModelStore()

    @After
    fun tearDown() = viewModels.clear()

    private fun CoroutineScope.editor() =
        NumberEditorViewModel(mainDispatcherRule.dispatcher, appScope = this).also {
            viewModels.put("number", it)
            it.reload()
        }

    private fun NumberEditorViewModel.ready() = state.value as EditorState.Ready<Int, Unit>

    @Test
    fun `a reload during the write's delay sends the change first, then reads it back`() =
        runTest(mainDispatcherRule.dispatcher) {
            val vm = editor()
            vm.edit { 5 }

            vm.reload()
            runCurrent()
            vm.writes.single().complete(Unit)
            runCurrent()

            assertEquals(EditorState.Ready(draft = 5, saved = 5, extras = Unit), vm.state.value)
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS * 3)
            assertEquals("the cancelled delay sends nothing more", 1, vm.writes.size)
        }

    @Test
    fun `a reload during the write reads after it lands, not alongside it`() =
        runTest(mainDispatcherRule.dispatcher) {
            val vm = editor()
            vm.edit { 5 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            assertEquals(1, vm.writes.size)

            vm.reload()
            assertEquals(EditorState.Loading, vm.state.value)
            vm.writes.single().complete(Unit)
            runCurrent()

            assertEquals(EditorState.Ready(draft = 5, saved = 5, extras = Unit), vm.state.value)
        }

    @Test
    fun `a change that cannot be sent is kept over what the reload reads, with the failure showing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val vm = editor()
            vm.edit { 5 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            vm.writes[0].completeExceptionally(IllegalStateException("offline"))
            runCurrent()
            assertEquals(true, vm.ready().saveFailed)

            vm.reload()
            runCurrent()
            vm.writes[1].completeExceptionally(IllegalStateException("still offline"))
            runCurrent()

            assertEquals(
                EditorState.Ready(draft = 5, saved = 0, extras = Unit, saveFailed = true, saveFailure = SaveFailure.Unreachable),
                vm.state.value,
            )
            // Retry still sends the kept change.
            vm.save()
            runCurrent()
            vm.writes[2].complete(Unit)
            runCurrent()
            assertEquals(EditorState.Ready(draft = 5, saved = 5, extras = Unit, saveStatus = WriteStatus.Saved), vm.state.value)
        }

    @Test
    fun `a write the server refuses while the page reloads is told once, and the change is not kept`() =
        runTest(mainDispatcherRule.dispatcher) {
            val vm = editor()
            vm.edit { 5 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            val refused = awaitEvent(vm.events)

            vm.reload()
            vm.writes.single().completeExceptionally(HttpException(Response.error<Unit>(400, "".toResponseBody())))
            runCurrent()

            val ready = vm.ready()
            assertEquals("the refused change is not kept", 0, ready.draft)
            assertEquals(false, ready.saveFailed)
            assertTrue(refused.await() is PageEvent.Refused)
        }
}
