package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    /** Puts focus on the row [key], which is named the page's arrival row for this one move. */
    val focus: (key: String) -> Unit = { key ->
        arriveAt(key)
        focusEntry()
    }

    companion object {
        val None = TvSheetRows(modifier = { Modifier }, arriveAt = {}, focusEntry = { false })
    }
}

/** The stack's [TvSideSheetNav] as what a page asks of it. */
internal fun TvSideSheetNav.toSheetRows() = TvSheetRows(modifier = ::row, arriveAt = ::arriveAt, focusEntry = ::focusEntry)

/**
 * Puts focus on [key] as a page's rows arrive. A sheet's page can swap what it draws without the stack opening a page, so the stack's own
 * arrival has not run for the new rows; this names the row focus lands on and asks the stack to put it there, once for each [key].
 */
@Composable
internal fun ArriveOnRows(
    rows: TvSheetRows,
    key: String,
) {
    rows.arriveAt(key)
    LaunchedEffect(key) { rows.focusEntry() }
}
