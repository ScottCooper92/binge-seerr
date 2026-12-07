package com.cooper.binge.companion.seerr.ui.tv.requests

import com.cooper.binge.companion.seerr.ui.requests.MediaStatusChoice
import com.cooper.binge.companion.seerr.ui.requests.RequestEditorControls
import com.cooper.binge.companion.seerr.ui.tv.TvWatchHandOff

/** Everything a request's pages in the title's request sheet can ask of their host, in one place so the binding stays a wiring. */
internal data class TvRequestDetailActions(
    val onRetry: () -> Unit,
    /** Null hides the affordance — Binge is not expected to answer, and there is no browser to fall back to. */
    val onOpenInBinge: (() -> Unit)?,
    /** The apps that show the title, or null where there is none installed, which hides the row. */
    val onOpenInMediaServer: TvWatchHandOff? = null,
    val onApprove: () -> Unit,
    val onRetryRequest: () -> Unit,
    val onDecline: (Boolean) -> Unit,
    val onRemove: (Boolean) -> Unit,
    /** Blocks the title alone, leaving the request as it is. */
    val onBlock: () -> Unit,
    val onSetMediaStatus: (mediaId: Int, status: MediaStatusChoice, is4k: Boolean) -> Unit,
    /** Null hides Edit: a surface with no editor behind it has nothing to open. */
    val edit: TvRequestEditActions? = null,
    /** The request's page opened, so the viewer's permissions are worth a fresh look (#1722). */
    val onManageOpened: () -> Unit = {},
)

/** Opening the request's editor, and what its sheet may ask of it once open. */
internal class TvRequestEditActions(
    val onStart: () -> Unit,
    val controls: RequestEditorControls,
)
