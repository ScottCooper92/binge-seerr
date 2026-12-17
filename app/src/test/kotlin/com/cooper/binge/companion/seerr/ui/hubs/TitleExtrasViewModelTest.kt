package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.ContentLanguageKey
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

    private val language = ContentLanguage()
    private val english = ContentLanguageKey(locale = "en", region = "GB", streamingRegion = "GB", originalLanguage = "")

    private fun model() = TitleExtrasViewModel(source, credentials, language)

    /** The slide on screen was read in the old language and nothing would ask again: the change reads it again, and the old text stays until then. */
    @Test
    fun aChangeOfLanguageReadsTheTitlesAgainAndKeepsTheOldTextUntilTheNewArrives() =
        runTest {
            var synopsis = "English synopsis."
            var forgotten = 0
            val model =
                TitleExtrasViewModel(
                    object : HubTitleExtrasSource {
                        override suspend fun load(
                            kind: TitleKind,
                            tmdbId: Int,
                        ): HubTitleExtras? {
                            reads += kind to tmdbId
                            gate?.await()
                            return HubTitleExtras(synopsis, "2024", null, null, "PG")
                        }

                        override fun forget() {
                            forgotten++
                        }
                    },
                    credentials,
                    language,
                )
            language.read(english)
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()
            assertEquals(
                "English synopsis.",
                model.uiState.value.answers["Movie-1"]
                    ?.overview,
            )

            synopsis = "Deutsche Zusammenfassung."
            gate = CompletableDeferred()
            language.saved(english.copy(locale = "de"))
            language.settled()
            runCurrent()

            assertEquals("the source drops what it kept", 1, forgotten)
            assertEquals(
                "the old text stays while the new is read",
                "English synopsis.",
                model.uiState.value.answers["Movie-1"]
                    ?.overview,
            )
            gate?.complete(Unit)
            runCurrent()

            assertEquals(listOf(TitleKind.Movie to 1, TitleKind.Movie to 1), reads)
            assertEquals(
                "Deutsche Zusammenfassung.",
                model.uiState.value.answers["Movie-1"]
                    ?.overview,
            )
        }

    @Test
    fun aChangeOfLanguageThatFailsToReadKeepsTheOldText() =
        runTest {
            val model = model()
            language.read(english)
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            fail = true
            language.saved(english.copy(locale = "de"))
            language.settled()
            runCurrent()

            assertEquals(
                "Synopsis 1.",
                model.uiState.value.answers["Movie-1"]
                    ?.overview,
            )
        }

    /** The first read is dropped as stale and the second fails: the key answers null instead of staying asked and never answered. */
    @Test
    fun aReadInFlightWhenTheLanguageChangesAndThenFailsStillAnswers() =
        runTest {
            val model = model()
            language.read(english)
            gate = CompletableDeferred()
            model.onNeedExtras(TitleKind.Movie, 1)
            runCurrent()

            fail = true
            language.saved(english.copy(locale = "de"))
            language.settled()
            runCurrent()
            gate?.complete(Unit)
            runCurrent()

            assertTrue(
                model.uiState.value.answers
                    .containsKey("Movie-1"),
            )
            assertEquals(null, model.uiState.value.answers["Movie-1"])
        }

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
