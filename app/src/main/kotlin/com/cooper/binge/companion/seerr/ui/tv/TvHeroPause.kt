package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether something is drawn over the page the shell shows: a sheet, the account menu, a top layer, a see-all page, or a title's page
 * above the shell. The discovery hub reads it as `heroPaused`, so its hero holds still while nothing can see it change. It is not
 * `overlayOpen`, which also pulls focus back to the hub's entry, and the shell returns focus from its own layers itself.
 */
internal val LocalTvHeroPaused = compositionLocalOf { false }
