package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.template.TvMessagePage
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The frame between two states: setup while the store answers, the picker while the choices load. A loading
 * [TvMessagePage], so the swap to the real message does not reflow, and focus has somewhere to wait meanwhile.
 */
@Composable
internal fun TvLoadingPlate(
    modifier: Modifier = Modifier,
    hosting: TvPageHosting = TvPageHosting.PreShell,
    body: String = stringResource(AdminR.string.tv_loading),
) {
    TvMessagePage(body = body, modifier = modifier, hosting = hosting, loading = true)
}
