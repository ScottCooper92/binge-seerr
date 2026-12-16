package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.tv.component.TvInfoGroup
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.requests.statusChip
import com.cooper.binge.companion.seerr.ui.state.stateLabel
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The request's facts as the Details footer's groups, each dropped when the server named nothing for it: who asked and
 * when, its state, where the title stands in each version the server keeps, who last moderated it, and where it was sent.
 */
@Composable
internal fun requestInfoGroups(
    detail: RequestDetail,
    now: Long,
): List<TvInfoGroup> {
    val item = detail.item
    val separator = stringResource(UiR.string.hub_meta_separator)
    val destination = detail.destination
    val requested =
        listOfNotNull(
            TvInfoGroup(
                stringResource(AdminR.string.request_requested_by),
                item.requestedBy ?: stringResource(UiR.string.requests_requester_unknown),
            ),
            formatRelativeOrAbsolute(item.requestedAtMillis, now)?.let {
                TvInfoGroup(stringResource(R.string.tv_detail_info_requested), it)
            },
            TvInfoGroup(stringResource(R.string.tv_detail_info_status), stringResource(item.statusChip().labelRes)),
        )
    val versions =
        detail.media?.instances.orEmpty().mapNotNull { instance ->
            instance.status?.let { status ->
                val version = instance.labelRes()
                // A request that failed or was declined says so for its own version, as its Status does, not what the title holds there.
                val ended = item.status == SeerrRequestStatusCode.Failed || item.status == SeerrRequestStatusCode.Declined
                val label =
                    if (ended && instance.is4k == item.is4k) item.statusChip().labelRes else status.stateLabel(instance.download).labelRes
                TvInfoGroup(stringResource(version), stringResource(label))
            }
        }
    val handled =
        listOfNotNull(
            if (detail.approvedAutomatically) {
                TvInfoGroup(stringResource(AdminR.string.request_approval), stringResource(AdminR.string.request_approved_automatically))
            } else {
                null
            },
            detail.modifiedBy?.let { moderator ->
                TvInfoGroup(
                    stringResource(AdminR.string.request_modified_by),
                    listOfNotNull(moderator, formatRelativeOrAbsolute(detail.updatedAtMillis, now)).joinToString(separator),
                )
            },
            destination?.serverName?.let { TvInfoGroup(stringResource(AdminR.string.request_server), it) },
            destination?.profileName?.let { TvInfoGroup(stringResource(AdminR.string.request_profile), it) },
            destination?.rootFolder?.let { TvInfoGroup(stringResource(AdminR.string.request_root_folder), it) },
            destination?.tagsLabel?.let { TvInfoGroup(stringResource(UiR.string.request_tags), it) },
        )
    return requested + versions + handled
}
