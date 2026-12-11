package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtrasSource
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The cache behind the television pages' focused-title details: each title loaded once, overlapping asks shared, all dropped on a new server. */
@OptIn(ExperimentalCoroutinesApi::class)
class TitleExtrasViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val reads = mutableListOf<Pair<TitleKind, Int>>()
    private val credentials = MutableStateFlow<SeerrCredentials?>(server("https://one.example"))
    private var gate: CompletableDeferred<Unit>? = null
    private var fail = false

    private fun server(url: String) = SeerrCredentials(baseUrl = url, auth = SeerrAuth.ApiKey("key"))

    private val source =
        HubTitleExtrasSource { kind, id ->
            reads += kind to id
            gate?.await()
            if (fail) throw IOException("down")
            HubTitleExtras("Synopsis $id.", "2024", null, null, "PG", voteAverage = 6.5f)
        }

    private fun model() = TitleExtrasViewModel(source, credentials)

    @Test
    fun aTitleIsLoadedOnceHoweverOftenItIsAskedFor() =
        runTest {
            val model = model()

            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            assertEquals(listOf(TitleKind.Movie to 1), reads)
            assertEquals(
                "Synopsis 1.",
                model.uiState.value.answers["Movie-1"]
                    ?.overview,
            )
        }

    @Test
    fun asksThatOverlapShareOneLoad() =
        runTest {
            val model = model()
            gate = CompletableDeferred()

            model.onNeedExtras(TitleKind.Movie, 1)
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()
            gate?.complete(Unit)
            runCurrent()

            assertEquals(1, reads.size)
            assertEquals(setOf("Movie-1"), model.uiState.value.answers.keys)
        }

    @Test
    fun aMovieAndASeriesWithOneIdAreTwoTitles() =
        runTest {
            val model = model()

            model.onNeedExtras(TitleKind.Movie, 1)
            model.onNeedExtras(TitleKind.Series, 1)
            runCurrent()

            assertEquals(setOf("Movie-1", "Series-1"), model.uiState.value.answers.keys)
        }

    @Test
    fun aReadThatFailedIsAnAnswerOfNothingAndIsNotAskedAgain() =
        runTest {
            val model = model()
            fail = true

            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            assertEquals(1, reads.size)
            assertTrue(
                model.uiState.value.answers
                    .containsKey("Movie-1"),
            )
            assertEquals(null, model.uiState.value.answers["Movie-1"])
        }

    @Test
    fun aNewServerClearsTheCacheAndTheTitleLoadsAgain() =
        runTest {
            val model = model()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            credentials.value = server("https://two.example")
            runCurrent()

            assertEquals(emptyMap<String, HubTitleExtras?>(), model.uiState.value.answers)
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()
            assertEquals(2, reads.size)
        }

    @Test
    fun aReadStillRunningWhenTheServerChangesDoesNotLandInTheNewCache() =
        runTest {
            val model = model()
            gate = CompletableDeferred()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            credentials.value = server("https://two.example")
            runCurrent()
            gate?.complete(Unit)
            runCurrent()

            assertEquals(emptyMap<String, HubTitleExtras?>(), model.uiState.value.answers)
        }

    @Test
    fun theSameCredentialsAgainClearNothing() =
        runTest {
            val model = model()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            credentials.value = server("https://one.example")
            runCurrent()

            assertEquals(setOf("Movie-1"), model.uiState.value.answers.keys)
        }
}
