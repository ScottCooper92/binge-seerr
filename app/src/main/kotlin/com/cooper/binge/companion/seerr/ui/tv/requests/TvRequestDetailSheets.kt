package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvConfirmDialog
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvPhoneCode
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.handoff.TitleReportLinks
import com.cooper.binge.companion.seerr.ui.requests.EditState
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.ui.requests.MediaStatusChoice
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.requests.removeConfirmMessage
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.ScopedTo
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.TvWatchChoicePage
import kotlinx.coroutines.launch
import com.binge.designsystem.R as DesR
import com.binge.designsystem.tv.R as TvR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * What a request's page opens over itself: the two confirm dialogs, and the pages for editing the request, marking the title's
 * state and reporting an issue on the phone. A page opens in the request sheet's stack, where Back returns to the row that opened it.
 */
internal enum class DetailSheet(
    val isPage: Boolean,
) {
    Remove(isPage = false),
    Block(isPage = false),
    Edit(isPage = true),
    MarkAs(isPage = true),
    Report(isPage = true),
    Watch(isPage = true),
}

/** What the sheets read from the page: the request, its title's record, the open editor, and the title's page on the server. */
internal class TvDetailSheetContent(
    val item: RequestItem,
    val media: MediaRecord?,
    val edit: EditState?,
    val webUrl: String,
    val serverName: String,
    val serverInstanceId: String? = null,
    /** The title's page at the address this TV uses, for the report code to name beside [webUrl] where they differ. */
    val tvUrl: String? = null,
)

/** What the sheets read from [this] page: the code a phone scans is written under the Application URL, naming this TV's own address too. */
internal fun RequestDetail.toSheetContent(edit: EditState?) =
    TvDetailSheetContent(item, media, edit, phoneUrl, serverName, serverInstanceId, tvUrl = webUrl)

/** What a page needs from its request's page: the actions, what it shows, the page's run and whether it acts. */
internal class TvDetailPageHost(
    val actions: TvRequestDetailActions,
    val content: TvDetailSheetContent,
    val run: TvActionRun,
    val isActing: Boolean,
    /** Tells the screen whether Mark as is showing, so the action row leaves its status to the page. */
    val onMarkAsShown: (Boolean) -> Unit,
)

/** The keys of the rows focus lands on in each page: the Mark as page's instances and states, and the Report page's code. */
private const val INSTANCE_ROW_PREFIX = "instance-"
private const val CHOICE_ROW_PREFIX = "choice-"
private const val PHONE_CODE_ROW = "phone-code"

/**
 * Remove's or Block's confirm, for [item]. [onDone] closes it, and says whether it was answered: the action has run if so.
 * The TV offers no Delete files, so Remove's note that files stay names no way to delete them.
 */
@Composable
internal fun TvRequestConfirm(
    step: DetailSheet,
    item: RequestItem,
    actions: TvRequestDetailActions,
    onDone: (confirmed: Boolean) -> Unit,
) {
    val remove = step == DetailSheet.Remove
    TvConfirmDialog(
        title = stringResource(if (remove) AdminR.string.request_remove_confirm_title else R.string.request_block_confirm_title),
        message =
            if (remove) {
                removeConfirmMessage(item, blockTitle = false, offersDeleteFiles = false)
            } else {
                stringResource(R.string.request_block_confirm_message)
            },
        confirmLabel = stringResource(if (remove) AdminR.string.request_remove else R.string.tv_detail_block),
        onConfirm = {
            if (remove) actions.onRemove(false) else actions.onBlock()
            onDone(true)
        },
        onDismissRequest = { onDone(false) },
        destructive = true,
    )
}

/**
 * One of the pages, [step]: Edit, Mark as or Report. Each names its own arrival row through [rows]. [onEditClosed]
 * runs once a saved edit has closed the editor. An edit the page leaves unsaved is dropped, as the phone's sheet drops it;
 * a configuration change keeps it, since the page comes back.
 */
@Composable
internal fun ColumnScope.TvRequestDetailPage(
    step: DetailSheet,
    host: TvDetailPageHost,
    rows: TvSheetRows,
    onEditClosed: () -> Unit,
) {
    val content = host.content
    when (step) {
        DetailSheet.Edit ->
            host.actions.edit?.let { edit ->
                val activity = LocalActivity.current
                DisposableEffect(edit.controls) {
                    onDispose { if (activity?.isChangingConfigurations != true) edit.controls.cancel() }
                }
                TvEditRequestSheet(content.item, content.edit, edit.controls, onClosed = onEditClosed, rows = rows)
            }
        DetailSheet.MarkAs -> {
            content.media?.let {
                TvMarkAsSteps(
                    media = it,
                    onSelect = { instance, choice -> host.actions.onSetMediaStatus(it.mediaId, choice, instance.is4k) },
                    rows = rows,
                    status = host.run.status,
                    onRetry = host.run::again,
                    actionInFlight = host.isActing,
                )
            }
            // The page stays open once it has saved: the tick and "Saved" are the answer, read in place. Another action's
            // failure, left on the page, is not this page's to show or retry.
            host.run.ScopedTo(DetailSheet.MarkAs)
            val shown by rememberUpdatedState(host.onMarkAsShown)
            DisposableEffect(Unit) {
                shown(true)
                onDispose { shown(false) }
            }
        }
        DetailSheet.Report ->
            TvReportOnPhoneStep(
                webUrl = TitleReportLinks.write(content.webUrl, content.item.is4k, content.serverInstanceId, content.tvUrl),
                serverName = content.serverName,
                title = content.item.title ?: stringResource(content.item.mediaType.labelRes()),
                is4k = content.item.is4k,
                rows = rows,
            )
        DetailSheet.Watch -> host.actions.onOpenInMediaServer?.let { TvWatchChoicePage(it, rows) }
        DetailSheet.Remove, DetailSheet.Block -> Unit
    }
}

/**
 * Marking the title's state, as the phone's Mark as sheet does: which instance first where the server holds the
 * title twice, then the states, the current one ticked and focused on arrival. A pick applies in place: the row picked shows a spinner in the
 * tick's place while it saves, and the tick moves to it once saved. The page stays open. On a failure the tick stays where
 * it was, and a line above the options offers Try again, which applies the same pick once more. While [actionInFlight]
 * the page drops a pick, so the rows ignore it and the tick stays where it was.
 */
@Composable
internal fun ColumnScope.TvMarkAsSteps(
    media: MediaRecord,
    onSelect: (MediaInstance, MediaStatusChoice) -> Unit,
    rows: TvSheetRows,
    status: SaveStatus = SaveStatus.Idle,
    onRetry: () -> Unit = {},
    actionInFlight: Boolean = false,
    /** The pick already being saved on arrival, for a frame, which cannot press a row. Production passes null. */
    initialPick: MediaStatusChoice? = null,
) {
    var picked by rememberSaveable { mutableStateOf(media.instances.singleOrNull()?.is4k) }
    val instance = media.instances.firstOrNull { it.is4k == picked }
    // The pick being saved: its row spins until the server answers, then takes the tick. A failure leaves the tick where it was.
    var pending by remember { mutableStateOf(initialPick) }
    var failedPick by remember { mutableStateOf<MediaStatusChoice?>(null) }
    LaunchedEffect(status) {
        if (status == SaveStatus.Failed) {
            failedPick = pending
            pending = null
        }
    }
    TvSideSheetTitle(stringResource(AdminR.string.media_mark_as))
    if (instance == null) {
        TvSideSheetRows {
            media.instances.forEachIndexed { index, candidate ->
                TvSideSheetRow(
                    label = stringResource(candidate.labelRes()),
                    icon = candidate.icon(media.isTv),
                    onClick = { picked = candidate.is4k },
                    opensPage = true,
                    modifier = rows.modifier(INSTANCE_ROW_PREFIX + index),
                )
            }
        }
        ArriveOnRows(rows, INSTANCE_ROW_PREFIX + 0)
    } else {
        TvSideSheetBody(stringResource(instance.labelRes()) + "\n" + stringResource(AdminR.string.media_mark_as_scope_caption))
        // Saving and saved show in the row picked. A failure says so here, with its Retry: above the options, not under them,
        // since five rows fill a television's height and the line must never sit off-screen.
        TvSaveStatus(
            status = if (status == SaveStatus.Failed) status else SaveStatus.Idle,
            onRetry = {
                pending = failedPick
                onRetry()
            },
        )
        TvSideSheetRows {
            MediaStatusChoice.entries.forEachIndexed { index, choice ->
                val current = choice.code == instance.status
                TvOptionRow(
                    label = stringResource(choice.labelRes()),
                    icon = choice.icon(),
                    selected = pending?.takeIf { status == SaveStatus.Saved }?.let { it == choice } ?: current,
                    saving = status == SaveStatus.Saving && pending == choice,
                    onClick = {
                        if (!current && status != SaveStatus.Saving && !actionInFlight) {
                            pending = choice
                            onSelect(instance, choice)
                        }
                    },
                    modifier = rows.modifier(CHOICE_ROW_PREFIX + index),
                )
            }
        }
        // Focus opens on the state the title is in now, as every picker opens on its current value.
        ArriveOnRows(rows, CHOICE_ROW_PREFIX + MediaStatusChoice.entries.indexOfFirst { it.code == instance.status }.coerceAtLeast(0))
    }
}

/**
 * Reporting an issue needs a keyboard, so the sheet hands it to the phone: the title's page on the server, as a code, where
 * the report is written. It names [title] and, when the request is for the [is4k] version, says so on the first line of the
 * body under it. The shared component draws the title, so its length is not capped here.
 */
@Composable
internal fun ColumnScope.TvReportOnPhoneStep(
    webUrl: String,
    serverName: String,
    title: String,
    is4k: Boolean,
    rows: TvSheetRows,
    /** Draws the code's focus ring for a frame without a focus request; production leaves it null. */
    codeFocused: Boolean? = null,
) {
    // The step scrolls, so at the largest font the code stays under the text and the remote reaches it. The scroll clips at its bounds,
    // so the content keeps the room the focus ring bleeds into on every side.
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.weight(1f, fill = false).verticalScroll(scroll),
    ) {
        Column(
            modifier = Modifier.padding(dimensionResource(TvR.dimen.tv_focus_ring_bleed)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(DesR.dimen.padding_s)),
        ) {
            TvSideSheetTitle(stringResource(UiR.string.issue_report_title))
            // The 4K line follows the title it qualifies, so it opens the body that the shared component draws under the title.
            val body =
                listOfNotNull(
                    stringResource(R.string.tv_detail_report_version_4k).takeIf { is4k },
                    stringResource(R.string.tv_detail_report_on_phone, serverName),
                    stringResource(R.string.tv_detail_report_scan_hint),
                ).joinToString("\n")
            TvPhoneCode(
                title = title,
                body = body,
                payload = webUrl,
                qrDescription = body,
                // The code is last, so focus scrolls to the end, where the ring's room is: bringing the code's own bounds into view
                // would leave the ring's lower edge under the scroll's.
                modifier =
                    rows.modifier(PHONE_CODE_ROW).onFocusChanged {
                        if (it.hasFocus) scope.launch { scroll.animateScrollTo(scroll.maxValue) }
                    },
                qrSize = dimensionResource(R.dimen.tv_bug_report_code_size),
                isFocused = codeFocused,
            )
        }
    }
    ArriveOnRows(rows, PHONE_CODE_ROW)
}
