package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.ui.Modifier
import com.binge.designsystem.tv.component.TvSideSheetNav

/**
 * What a sheet page asks of the stack it is drawn in: a [modifier] for the rows that may take focus, which row focus lands on when the page
 * opens ([arriveAt]), and focus put back on the page's entry once rows that came late exist ([focusEntry]). [None] is a page drawn alone, as a frame or a
 * test draws it, with no stack to ask.
 */
internal class TvSheetRows(
    val modifier: (key: String) -> Modifier,
    val arriveAt: (key: String) -> Unit,
    val focusEntry: () -> Boolean,
) {
    companion object {
        val None = TvSheetRows(modifier = { Modifier }, arriveAt = {}, focusEntry = { false })
    }
}

/** The stack's [TvSideSheetNav] as what a page asks of it. */
internal fun TvSideSheetNav.toSheetRows() = TvSheetRows(modifier = ::row, arriveAt = ::arriveAt, focusEntry = ::focusEntry)
