package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val FAILURE = IOException("down")

private class Recorder {
    val failures = mutableListOf<Throwable>()
    val reporting = WriteReporting { failures += it }
}

private class SaveAsMade(
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    reporting: WriteReporting,
    private val failing: Boolean = true,
) : SaveAsMadeEditorViewModel<Int>(dispatcher, scope, reporting) {
    override suspend fun load() = 1

    override suspend fun write(draft: Int): Int = if (failing) throw FAILURE else draft
}

private class WithExtras(
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    reporting: WriteReporting,
) : SaveAsMadeEditorWithExtrasViewModel<Int, Unit>(Unit, dispatcher, scope, reporting) {
    override suspend fun load() = 1

    override suspend fun write(draft: Int): Int = throw FAILURE
}

private class Settings(
    dispatcher: CoroutineDispatcher,
    appScope: CoroutineScope,
    reporting: WriteReporting,
    private val failing: Boolean = true,
) : SettingsEditorViewModel<Int, Unit>(Unit, dispatcher, appScope, reporting) {
    override suspend fun load() = 1

    override suspend fun write(draft: Int): Int = if (failing) throw FAILURE else draft
}

private class Commit(
    dispatcher: CoroutineDispatcher,
    reporting: WriteReporting,
) : CommitEditorViewModel<String>(dispatcher, reporting) {
    override suspend fun load() = "a"

    override suspend fun write(draft: String): String = throw FAILURE
}

private class CommitForm(
    dispatcher: CoroutineDispatcher,
    reporting: WriteReporting,
) : CommitFormViewModel<String, Unit>(Unit, dispatcher, reporting) {
    override suspend fun load() = "a"

    override suspend fun write(draft: String): String = throw FAILURE
}

private class DualMode(
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope?,
    reporting: WriteReporting,
) : DualModeEditorViewModel<String, Unit>(Unit, dispatcher, scope, reporting) {
    override suspend fun load() = "a"

    override suspend fun write(draft: String): String = throw FAILURE
}

/** Each editor base counts a failed write once, with the failure itself, and a page that succeeds counts nothing. */
class WriteReportingTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModels = ViewModelStore()

    @After
    fun tearDown() = viewModels.clear()

    private fun Recorder.assertReportedOnce() {
        assertEquals(1, failures.size)
        assertSame(FAILURE, failures.single())
    }

    @Test
    fun `a failed save-as-made write is reported once`() =
        runTest {
            val recorder = Recorder()
            val page = SaveAsMade(mainDispatcherRule.dispatcher, backgroundScope, recorder.reporting)
            viewModels.put("a", page)
            page.reload()
            advanceUntilIdle()
            page.edit { 2 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            recorder.assertReportedOnce()
        }

    @Test
    fun `a write that succeeds is not reported`() =
        runTest {
            val recorder = Recorder()
            val page = SaveAsMade(mainDispatcherRule.dispatcher, backgroundScope, recorder.reporting, failing = false)
            viewModels.put("a", page)
            page.reload()
            advanceUntilIdle()
            page.edit { 2 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            assertEquals(emptyList<Throwable>(), recorder.failures)
        }

    @Test
    fun `a failed save-as-made write with extras is reported once`() =
        runTest {
            val recorder = Recorder()
            val page = WithExtras(mainDispatcherRule.dispatcher, backgroundScope, recorder.reporting)
            viewModels.put("a", page)
            page.reload()
            advanceUntilIdle()
            page.edit { 2 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            recorder.assertReportedOnce()
        }

    @Test
    fun `a failed settings editor write is reported once`() =
        runTest {
            val recorder = Recorder()
            val page = Settings(mainDispatcherRule.dispatcher, backgroundScope, recorder.reporting)
            viewModels.put("a", page)
            page.reload()
            advanceUntilIdle()
            page.edit { 2 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            recorder.assertReportedOnce()
        }

    @Test
    fun `a settings editor write that succeeds is not reported`() =
        runTest {
            val recorder = Recorder()
            val page = Settings(mainDispatcherRule.dispatcher, backgroundScope, recorder.reporting, failing = false)
            viewModels.put("a", page)
            page.reload()
            advanceUntilIdle()
            page.edit { 2 }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            assertEquals(emptyList<Throwable>(), recorder.failures)
        }

    @Test
    fun `a failed commit is reported once`() =
        runTest {
            val recorder = Recorder()
            val page = Commit(mainDispatcherRule.dispatcher, recorder.reporting)
            viewModels.put("a", page)
            page.reload()
            page.edit { "b" }
            page.save()
            advanceUntilIdle()
            recorder.assertReportedOnce()
        }

    @Test
    fun `a failed commit form write is reported once`() =
        runTest {
            val recorder = Recorder()
            val page = CommitForm(mainDispatcherRule.dispatcher, recorder.reporting)
            viewModels.put("a", page)
            page.reload()
            page.edit { "b" }
            page.save()
            advanceUntilIdle()
            recorder.assertReportedOnce()
        }

    @Test
    fun `a failed dual mode write is reported once, committing or saving as made`() =
        runTest {
            val committing = Recorder()
            val commit = DualMode(mainDispatcherRule.dispatcher, null, committing.reporting)
            viewModels.put("c", commit)
            commit.reload()
            commit.edit { "b" }
            commit.save()
            advanceUntilIdle()
            committing.assertReportedOnce()

            val saving = Recorder()
            val saveAsMade = DualMode(mainDispatcherRule.dispatcher, backgroundScope, saving.reporting)
            viewModels.put("s", saveAsMade)
            saveAsMade.reload()
            advanceUntilIdle()
            saveAsMade.edit { "b" }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            advanceUntilIdle()
            saving.assertReportedOnce()
        }

    @Test
    fun `a cancelled write is not reported`() =
        runTest {
            val recorder = Recorder()
            val around = recorder.reporting.around<Int> { throw CancellationException("gone") }
            runCatching { around(1) }
            assertEquals(emptyList<Throwable>(), recorder.failures)
        }
}
