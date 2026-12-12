package com.cooper.binge.companion.seerr.discover

import com.binge.companion.sdk.attempt
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The one read of TMDB's genre names: kept per kind and language, and never kept when empty or failed (#3128). */
class GenreNameSourceTest {
    private class Titles(
        var movies: () -> Map<Int, String> = { mapOf(28 to "Action") },
        var series: () -> Map<Int, String> = { mapOf(18 to "Drama") },
    ) : TitleListRepository {
        val reads = mutableListOf<TitleKind>()

        override suspend fun supports(source: TitleSource) = false

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage = error("not read")

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()

        override suspend fun genreNames(kind: TitleKind): Map<Int, String> {
            reads += kind
            return if (kind == TitleKind.Series) series() else movies()
        }
    }

    @Test
    fun `a good answer is read once per kind`() =
        runTest {
            val titles = Titles()
            val source = GenreNameSource(titles) { "en-US" }

            assertEquals(mapOf(28 to "Action"), source.names(TitleKind.Movie))
            assertEquals(mapOf(28 to "Action"), source.names(TitleKind.Movie))
            assertEquals(mapOf(18 to "Drama"), source.names(TitleKind.Series))
            assertEquals(mapOf(18 to "Drama"), source.names(TitleKind.Series))

            assertEquals(listOf(TitleKind.Movie, TitleKind.Series), titles.reads)
        }

    @Test
    fun `a cleared source reads again`() =
        runTest {
            val titles = Titles()
            val source = GenreNameSource(titles) { "en-US" }

            source.names(TitleKind.Movie)
            source.clear()
            source.names(TitleKind.Movie)

            assertEquals(listOf(TitleKind.Movie, TitleKind.Movie), titles.reads)
        }

    @Test
    fun `a new language is read again and the old one stays kept`() =
        runTest {
            val titles = Titles()
            var language = "en-US"
            val source = GenreNameSource(titles) { language }

            source.names(TitleKind.Movie)
            language = "es-ES"
            source.names(TitleKind.Movie)
            source.names(TitleKind.Movie)
            language = "en-US"
            source.names(TitleKind.Movie)

            assertEquals(listOf(TitleKind.Movie, TitleKind.Movie), titles.reads)
        }

    @Test
    fun `an empty answer is not kept`() =
        runTest {
            val titles = Titles(movies = { emptyMap() })
            val source = GenreNameSource(titles) { "en-US" }

            assertEquals(emptyMap<Int, String>(), source.names(TitleKind.Movie))
            titles.movies = { mapOf(28 to "Action") }
            assertEquals(mapOf(28 to "Action"), source.names(TitleKind.Movie))

            assertEquals(2, titles.reads.size)
        }

    @Test
    fun `a failed read is not kept and the next use reads again`() =
        runTest {
            val titles = Titles(movies = { throw IOException("down") })
            val source = GenreNameSource(titles) { "en-US" }

            val failure = attempt { source.names(TitleKind.Movie) }.exceptionOrNull()
            assertTrue(failure is IOException)
            assertEquals(emptyMap<Int, String>(), source.namesOrEmpty(TitleKind.Movie))
            titles.movies = { mapOf(28 to "Action") }
            assertEquals(mapOf(28 to "Action"), source.namesOrEmpty(TitleKind.Movie))
            assertEquals(mapOf(28 to "Action"), source.namesOrEmpty(TitleKind.Movie))

            assertEquals(3, titles.reads.size)
        }

    @Test
    fun `allNamesOrEmpty names both kinds and survives one failing`() =
        runTest {
            val titles = Titles(series = { throw IOException("down") })
            val source = GenreNameSource(titles) { "en-US" }

            assertEquals(mapOf(28 to "Action"), source.allNamesOrEmpty())
            titles.series = { mapOf(18 to "Drama") }
            assertEquals(mapOf(28 to "Action", 18 to "Drama"), source.allNamesOrEmpty())
        }
}
