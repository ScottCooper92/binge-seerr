package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.binge.companion.seerr.discover.GenreTile
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitlePage
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.seerr.HydratedTitle
import com.cooper.binge.companion.seerr.seerr.SeerrRequestMediaDto
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** The hub and the television pages name genres from one read (#3128), and nothing else asks the repository for the names. */
@OptIn(ExperimentalCoroutinesApi::class)
class GenreNameSharingTest {
    @get:Rule
    val main = MainDispatcherRule()

    private class Titles : TitleListRepository {
        val reads = mutableListOf<TitleKind>()

        override suspend fun supports(source: TitleSource) = true

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage = TitlePage(emptyList<TitleResult>(), page = 1, totalPages = 1)

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()

        override suspend fun genreNames(kind: TitleKind): Map<Int, String> {
            reads += kind
            return mapOf(28 to "Action")
        }
    }

    private object NoMedia : HubMediaSource {
        override suspend fun serverUrl() = ""

        override suspend fun recentlyAdded() = emptyList<SeerrRequestMediaDto>()

        override suspend fun recentRequests() = emptyList<SeerrRequestMediaDto>()

        override suspend fun hydrate(
            mediaType: String,
            tmdbId: Int,
        ): HydratedTitle? = null
    }

    @Test
    fun `the hub and the television pages share one read of each kind`() =
        runTest {
            val titles = Titles()
            val source = GenreNameSource(titles) { "en-US" }

            HubCardLoader(titles, NoMedia, source).load(HubRow.Trending(1, null, HubTab.Movies))
            HubCardLoader(titles, NoMedia, source).load(HubRow.Trending(1, null, HubTab.Series))
            val first = GenreNamesViewModel(source)
            val second = GenreNamesViewModel(source)
            runCurrent()

            assertEquals(first.uiState.value, second.uiState.value)
            assertEquals(mapOf(28 to "Action"), first.uiState.value[TitleKind.Movie])
            assertEquals(listOf(TitleKind.Movie, TitleKind.Series), titles.reads)
        }

    @Test
    fun `a cleared source reads the names again`() =
        runTest {
            val titles = Titles()
            val source = GenreNameSource(titles) { "en-US" }

            source.names(TitleKind.Movie)
            source.names(TitleKind.Movie)
            source.clear()
            source.names(TitleKind.Movie)

            assertEquals(listOf(TitleKind.Movie, TitleKind.Movie), titles.reads)
        }

    @Test
    fun `only the shared source asks the repository for genre names`() {
        val roots = listOf("../data/src/main", "../core", "../feature", "src/main").map(::File)
        val scanned = roots.flatMap { it.walkTopDown().filter { f -> f.extension == "kt" && "/build/" !in f.path }.toList() }
        val callers =
            scanned
                .filter { it.name != "GenreNameSource.kt" && it.name != "TitleListRepository.kt" }
                .filter { file -> file.readLines().any { Regex("""\bgenreNames\(""").containsMatchIn(it) } }
                .map { it.path }

        assertTrue("The scan found no files, so it checked nothing", scanned.isNotEmpty())
        assertTrue("These read genreNames( directly, and must use GenreNameSource: $callers", callers.isEmpty())
    }
}
