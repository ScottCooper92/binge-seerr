package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** The pages of the connected TV app: the tabs in the top bar, and the Settings sheet it opens over them. */
internal enum class TvDestination(
    val key: String,
    val labelRes: Int,
    val icon: ImageVector,
    /** Whether the page is a side sheet over the current tab, which draws its own scrim, rather than a tab. */
    val isSheet: Boolean = false,
) {
    Hub("hub", AdminR.string.hub_section_requests, Icons.Filled.Inbox),
    Issues("issues", AdminR.string.hub_section_issues, Icons.Filled.ReportProblem),
    Settings("settings", R.string.hub_section_settings, Icons.Filled.Settings, isSheet = true),
}
