package com.cooper.binge.companion.seerr.ui.hub

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.binge.designsystem.theme.BingeSentiment
import com.binge.designsystem.theme.accent
import com.binge.designsystem.theme.fill
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The hub's manage rows, in display order. Each is gated on what the server has (the profile) and
 * what the user may do (their permissions), so a restricted user is not offered a door the server
 * would slam; the server's own 401/403 stays the backstop. A new section is one entry here plus
 * its route and screen.
 */
enum class HubSection(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val icon: ImageVector,
    val badgeCount: (HubOverview) -> Int? = { null },
    val isVisible: (HubOverview) -> Boolean = { true },
    /** A line for a viewer the default one would mislead, or null to keep [descriptionRes]. */
    val descriptionFor: (HubOverview) -> Int? = { null },
) {
    Requests(
        titleRes = AdminR.string.hub_section_requests,
        descriptionRes = R.string.hub_section_requests_desc,
        icon = Icons.Filled.Inbox,
        // Approving and declining are `MANAGE_REQUESTS`; without it the row only tracks the viewer's own.
        descriptionFor = { overview -> R.string.hub_section_requests_desc_own.takeUnless { overview.permissions.canManageRequests } },
        // `request/count` counts the whole server. A viewer whose list is theirs alone would see a badge their Pending list
        // does not show, so the badge reads the same gate as the Requests screen's chips (#977, #980).
        badgeCount = { overview -> overview.pendingRequestCount?.takeIf { overview.permissions.canViewRequests } },
    ),
    Issues(
        titleRes = AdminR.string.hub_section_issues,
        descriptionRes = R.string.hub_section_issues_desc,
        icon = Icons.Filled.ReportProblem,
        badgeCount = { it.openIssueCount },
        isVisible = { it.hasIssues && it.permissions.canSeeIssues },
    ),
    Users(
        titleRes = AdminR.string.hub_section_users,
        descriptionRes = R.string.hub_section_users_desc,
        icon = Icons.Filled.People,
        badgeCount = { it.userCount },
        isVisible = { it.permissions.canManageUsers },
    ),
    Blocklist(
        titleRes = AdminR.string.hub_section_blocklist,
        descriptionRes = R.string.hub_section_blocklist_desc,
        icon = Icons.Filled.Block,
        badgeCount = { it.blocklistCount },
        isVisible = { it.hasBlocklist && it.permissions.canViewBlocklist },
    ),
    Settings(
        titleRes = R.string.hub_section_settings,
        descriptionRes = R.string.hub_section_settings_desc,
        icon = Icons.Filled.Settings,
        // The admin settings router needs ADMIN on every lineage; MANAGE_SETTINGS opens none of its routes (#1004).
        isVisible = { it.permissions.isAdmin },
    ),
    ThisApp(
        titleRes = R.string.hub_section_this_app,
        descriptionRes = R.string.hub_section_this_app_desc,
        icon = Icons.Filled.PhoneAndroid,
        // About the app, not the server, so it is the one section every viewer has.
    ),
}

/** The line under this section's title for this viewer. */
@StringRes
fun HubSection.description(overview: HubOverview): Int = descriptionFor(overview) ?: descriptionRes

/** The sections the overview admits, in order. */
fun HubOverview.visibleSections(): List<HubSection> = HubSection.entries.filter { it.isVisible(this) }

/** Each section reads as its own accent: amber, red, blue, grey, purple, green. */
@Composable
internal fun HubSection.iconTint(): Color =
    when (this) {
        HubSection.Requests -> BingeSentiment.Caution.fill()
        HubSection.Issues -> BingeSentiment.Negative.fill()
        HubSection.Users -> BingeSentiment.Info.fill()
        HubSection.Blocklist -> BingeSentiment.Neutral.fill()
        HubSection.Settings -> MaterialTheme.colorScheme.tertiary
        HubSection.ThisApp -> BingeSentiment.Positive.fill()
    }

/** The badge's tint: Caution for the actionable backlogs, Neutral for plain totals. */
@Composable
internal fun HubSection.badgeTint(): Color =
    when (this) {
        HubSection.Requests, HubSection.Issues -> BingeSentiment.Caution.accent()
        else -> BingeSentiment.Neutral.accent()
    }
