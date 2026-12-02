package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.cooper.binge.companion.seerr.ui.bingeTitleHandOff
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailViewModel
import com.cooper.binge.companion.seerr.ui.tv.mediaServerHandOff
import com.cooper.homelab.core.flags.bingePromotion
import com.cooper.homelab.core.uiandroid.flags.LocalFlags

/**
 * What the TV's request pages ask of [this] request's view model, for the request [requestId] once its [detail] has loaded.
 * Open in Binge checks whether Binge would answer the link once per load: this surface has no browser to fall back to, so the
 * action is hidden rather than tried and abandoned. Open in the media server's TV app is offered the same way, only where that app is here.
 */
@Composable
internal fun RequestDetailViewModel.rememberTvActions(
    requestId: Int,
    detail: RequestDetail?,
    onBack: () -> Unit,
): TvRequestDetailActions {
    val context = LocalContext.current
    val promoted = LocalFlags.current.bingePromotion
    val onOpenInBinge =
        remember(context, detail, promoted) {
            detail?.let { context.bingeTitleHandOff(promoted, it.item.mediaType, it.item.tmdbId) }
        }
    val onOpenInMediaServer = remember(context, detail) { context.mediaServerHandOff(detail?.mediaServerItem) }
    return TvRequestDetailActions(
        onBack = onBack,
        onRetry = ::reload,
        onOpenInBinge = onOpenInBinge,
        onOpenInMediaServer = onOpenInMediaServer,
        onApprove = { moderation.approve(requestId) },
        onRetryRequest = { moderation.retry(requestId) },
        onDecline = { block -> detail?.let { moderation.decline(it.item, block) } },
        onRemove = { block -> detail?.let { moderation.remove(it.item, block) } },
        onBlock = { detail?.let { moderation.blockTitle(it.item) } },
        onSetMediaStatus = { mediaId, status, is4k ->
            moderation.setMediaStatus(requestId, mediaId, status, is4k, detail?.seasons?.map { it.number }.orEmpty())
        },
        edit = TvRequestEditActions(onStart = ::startEdit, controls = editor),
        onManageOpened = ::onManageOpened,
    )
}
