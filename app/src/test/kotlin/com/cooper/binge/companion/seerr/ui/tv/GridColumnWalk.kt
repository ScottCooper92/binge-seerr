package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.binge.designsystem.tv.testing.pressOnRoot
import org.junit.Assert.assertEquals

/**
 * Walks a poster grid with the D-pad and reads which cell holds focus after each press (#3090), so a test can say that Up and Down keep their
 * column. [indexOf] reads a cell's position, from 1, out of its content description; a cell it cannot read is `null`. The grids' cells are
 * numbered across the rows, so a cell's column is `(index - 1) % columns`.
 */
internal class GridColumnWalk(
    private val rule: ComposeTestRule,
    private val columns: Int,
    private val indexOf: (String) -> Int?,
) {
    fun focused(): Int? =
        rule
            .onAllNodes(isFocused())
            .fetchSemanticsNodes()
            .firstNotNullOfOrNull { node ->
                node.config
                    .getOrNull(SemanticsProperties.ContentDescription)
                    ?.firstNotNullOfOrNull(indexOf)
            }

    /** The cell focused now, then after each of [steps] presses of [key]. */
    fun walk(
        key: Key,
        steps: Int,
    ): List<Int?> =
        buildList {
            add(focused())
            repeat(steps) {
                rule.pressOnRoot(key)
                add(focused())
            }
        }

    /** From the cell focused now, [rows] presses Down and then as many Up: every cell on each walk is in the starting cell's column. */
    fun assertKeepsItsColumn(rows: Int) {
        val start = focused()
        val column = start?.let { (it - 1) % columns }
        val down = walk(Key.DirectionDown, rows)
        val up = walk(Key.DirectionUp, rows)
        for ((label, path) in listOf("Down" to down, "Up" to up)) {
            assertEquals(
                "$label from cell $start stays in column $column: $path",
                listOf(column),
                path
                    .map {
                        it?.let { cell ->
                            (cell - 1) %
                                columns
                        }
                    }.distinct(),
            )
        }
    }
}
