package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import com.binge.designsystem.tv.template.TvHubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTile
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a hub row hands the design system: a genre, studio or network row is a tile row, a genre's art is a backdrop and a company's is a logo. */
@RunWith(RobolectricTestRunner::class)
class TvHubTileRowsTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun rowsOf(manyTiles: Boolean): List<TvHubRow<TvHubTitle>> {
        var rows: List<TvHubRow<TvHubTitle>> = emptyList()
        composeTestRule.setContent { rows = tvHubRows(HubTab.Movies, readyState(manyTiles = manyTiles)) { _, _ -> } }
        composeTestRule.waitForIdle()
        return rows
    }

    @Test
    fun theGenreAndStudioRowsAreTileRowsAndThePosterRowsAreNot() {
        val rows = rowsOf(manyTiles = true).associateBy { it.key }

        assertFalse(rows.getValue("slider-1").tiles)
        assertTrue(rows.getValue("slider-2").tiles)
        assertFalse(rows.getValue("slider-3").tiles)
        assertTrue(rows.getValue("slider-4").tiles)
    }

    @Test
    fun aTileRowHasNoSeeAllAndAPosterRowThatHasAGridHasOne() {
        val rows = rowsOf(manyTiles = true).associateBy { it.key }

        assertNull(rows.getValue("slider-2").onSeeAll)
        assertNull(rows.getValue("slider-4").onSeeAll)
        assertTrue(rows.getValue("slider-1").onSeeAll != null)
    }

    @Test
    fun aGenresArtIsItsBackdropAndItsNameIsDrawn() {
        val item = TvHubTitle.Tile(HubRow.Genres(2, null, HubTab.Movies), HubTile(18, "Drama", "https://img/backdrop.jpg")).tileItem()

        assertEquals("Drama", item.title)
        assertEquals("https://img/backdrop.jpg", item.backdropUrl)
        assertNull(item.tileLogoUrl)
    }

    @Test
    fun aStudiosAndANetworksArtIsALogoOnItsPlate() {
        listOf<HubRow>(HubRow.Studios(4, null), HubRow.Networks(5, null)).forEach { row ->
            val item = TvHubTitle.Tile(row, HubTile(2, "Name", "https://img/logo.png")).tileItem()

            assertEquals("https://img/logo.png", item.tileLogoUrl)
            assertNull(item.backdropUrl)
        }
    }

    @Test
    fun aTileWithNoArtHasNeitherAndStillHasItsName() {
        val item = TvHubTitle.Tile(HubRow.Studios(4, null), HubTile(2, "Plain", null)).tileItem()

        assertEquals("Plain", item.title)
        assertNull(item.tileLogoUrl)
        assertNull(item.backdropUrl)
    }

    @Test
    fun theTilesOfDifferentRowsKeepDifferentKeysEvenWithTheSameId() {
        val genre = TvHubTitle.Tile(HubRow.Genres(2, null, HubTab.Movies), HubTile(1, "G", null)).tileItem()
        val studio = TvHubTitle.Tile(HubRow.Studios(4, null), HubTile(1, "S", null)).tileItem()

        assertTrue(genre.key != studio.key)
    }
}
