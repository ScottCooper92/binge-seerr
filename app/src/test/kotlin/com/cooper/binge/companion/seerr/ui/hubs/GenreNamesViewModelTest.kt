package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.binge.companion.seerr.discover.GenreTile
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.TitlePage
import com.cooper.binge.companion.seerr.discover.TitleSource
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The genre names a television page's cards are worded from: both kinds read once, and a kind the server cannot name left empty. */
@OptIn(ExperimentalCoroutinesApi::class)
class GenreNamesViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private class Titles(
        private val names: (TitleKind) -> Map<Int, String>,
    ) : TitleListRepository {
        override suspend fun supports(source: TitleSource) = false

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage = error("not read")

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()

        override suspend fun genreNames(kind: TitleKind): Map<Int, String> = names(kind)
    }

    @Test
    fun bothKindsAreReadOnceWhenThePageOpens() =
        runTest {
            val model =
                GenreNamesViewModel(
                    GenreNameSource(
                        Titles { kind ->
                            if (kind ==
                                TitleKind.Series
                            ) {
                                mapOf(18 to "Drama")
                            } else {
                                mapOf(28 to "Action")
                            }
                        },
                    ),
                )
            runCurrent()

            assertEquals(mapOf(TitleKind.Movie to mapOf(28 to "Action"), TitleKind.Series to mapOf(18 to "Drama")), model.uiState.value)
        }

    @Test
    fun aKindTheServerCannotNameIsEmptyAndTheOtherStillShows() =
        runTest {
            val model =
                GenreNamesViewModel(
                    GenreNameSource(
                        Titles { kind ->
                            if (kind ==
                                TitleKind.Series
                            ) {
                                throw IOException("down")
                            } else {
                                mapOf(28 to "Action")
                            }
                        },
                    ),
                )
            runCurrent()

            assertEquals(mapOf(TitleKind.Movie to mapOf(28 to "Action"), TitleKind.Series to emptyMap()), model.uiState.value)
        }
}
