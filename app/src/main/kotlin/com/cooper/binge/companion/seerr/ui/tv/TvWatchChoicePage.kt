package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.rowLabel
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * The page that asks which app shows the title, where more than one can. It asks every time: no choice is remembered. Each row is
 * a verb and an app, "Play in Ephyra", with the verb's icon, the ones that play first; the first row takes focus.
 */
@Composable
internal fun ColumnScope.TvWatchChoicePage(
    handOff: TvWatchHandOff,
    rows: TvSheetRows,
) {
    TvSideSheetTitle(stringResource(UiR.string.watch_watch))
    TvSideSheetRows {
        handOff.choices.forEachIndexed { index, choice ->
            TvSideSheetRow(
                label = choice.rowLabel(),
                icon = choice.verb.icon,
                onClick = { handOff.launch(choice) },
                modifier = rows.modifier(WATCH_ROW_PREFIX + index),
            )
        }
    }
}

private const val WATCH_ROW_PREFIX = "watch-"
