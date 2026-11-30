package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.saveable.SaverScope
import com.cooper.binge.companion.seerr.discover.TitleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvOpenTitlesTest {
    private val movie = TvTitleRef(TitleKind.Movie, 1)
    private val series = TvTitleRef(TitleKind.Series, 1)

    @Test
    fun aMovieAndASeriesWithOneIdAreTwoTitles() {
        val titles = TvOpenTitles()

        titles.open(movie)
        titles.open(series)

        assertEquals(series, titles.top)
        assertTrue(titles.hasBelow)
    }

    @Test
    fun theTitleAlreadyOnTopIsNotStackedAgain() {
        val titles = TvOpenTitles()

        titles.open(movie)
        titles.open(movie)

        assertFalse(titles.hasBelow)
    }

    @Test
    fun aPersonAndACollectionHaveNoPage() {
        val titles = TvOpenTitles()

        titles.open(TvTitleRef(TitleKind.Person, 5))
        titles.open(TvTitleRef(TitleKind.Collection, 6))

        assertNull(titles.top)
    }

    @Test
    fun closingTheTopShowsTheOneBeneathAndTheLastLeavesNone() {
        val titles = TvOpenTitles(listOf(movie, series))

        titles.closeTop()
        assertEquals(movie, titles.top)
        titles.closeTop()
        assertNull(titles.top)
        titles.closeTop()
        assertNull(titles.top)
    }

    @Test
    fun theStackSurvivesBeingSaved() {
        val titles = TvOpenTitles(listOf(movie, series))
        val scope = SaverScope { true }

        val saved = with(TvOpenTitles.Saver) { scope.save(titles) }
        val restored = saved?.let { TvOpenTitles.Saver.restore(it) }

        assertEquals(series, restored?.top)
        assertTrue(restored?.hasBelow == true)
    }
}
