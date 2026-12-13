package com.cooper.binge.companion.seerr.ui.tv.discover

import com.cooper.binge.companion.seerr.discover.title.CreditsDepartment
import com.cooper.binge.companion.seerr.discover.title.TitleCredits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The full crew page's items: a section for each department, in the order the credits list them. */
class TvCrewGridTest {
    private val labels = listOf("Directing", "Writing", "Sound")

    @Test
    fun eachDepartmentIsASectionOfItsPeopleInOrder() {
        val items = crewGrid(previewCrewCredits(), labels).items

        assertEquals(listOf("Directing", "Writing", "Writing"), items.take(3).map { it.section })
        assertEquals("Sound", items.last().section)
        assertEquals(listOf("Ada Director", "Bo Writer", "Ada Director"), items.take(3).map { it.name })
        assertEquals(listOf("Director", "Screenplay", "Story"), items.take(3).map { it.role })
    }

    @Test
    fun aPersonInTwoDepartmentsIsInBothWithDistinctKeysAndOnePage() {
        val grid = crewGrid(previewCrewCredits(), labels)
        val ada = grid.items.filter { it.name == "Ada Director" }

        assertEquals(2, ada.size)
        assertEquals(2, ada.map { it.key }.toSet().size)
        assertEquals(listOf(1, 1), ada.map { grid.personId(it.key) })
    }

    @Test
    fun aKeyNobodyHoldsOpensNothing() {
        assertNull(crewGrid(previewCrewCredits(), labels).personId("crew/9/9"))
    }

    @Test
    fun noDepartmentsIsNoItems() {
        assertTrue(crewGrid(TitleCredits(emptyList(), emptyList<CreditsDepartment>()), emptyList()).items.isEmpty())
    }
}
