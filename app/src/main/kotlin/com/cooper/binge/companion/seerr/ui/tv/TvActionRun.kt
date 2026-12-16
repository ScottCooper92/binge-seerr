package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvSaveStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/** How long "Saved" stays up before it clears, long enough to read and short enough not to be waited on. */
internal const val TV_SAVED_HOLD_MILLIS = 800L

/**
 * What a television page's last action is doing, as the design system's [SaveStatus]: saving, saved, or failed with the
 * attempt kept so Try again can run it once more (#1519). It stays where the action lives until the user acts again, so
 * a failure is never a message that times out before a remote can reach it.
 *
 * An action [run]s through here and the ViewModel's next one-shot answer [settle]s it, since a ViewModel refuses a second
 * run while one is in flight. An answer with nothing running is another screen's and is ignored. So every routed action
 * must emit exactly one answer, or the status stays at Saving. A surface that owns a run [clear]s it when it goes away.
 */
@Stable
internal class TvActionRun(
    initial: SaveStatus = SaveStatus.Idle,
) {
    var status by mutableStateOf(initial)
        private set

    /** The key of the row the last run belongs to, where Try again puts focus: the action's own row, so focus is never on another one. */
    var row: String? = null
        private set

    private var attempt: (() -> Unit)? = null

    /**
     * Starts [attempt], and keeps it for [again]. [row] is the row of the page the action belongs to, which Try again hands focus to.
     * Does nothing while a run is saving: a run is not replaced mid-flight.
     */
    fun run(
        row: String? = null,
        attempt: () -> Unit,
    ) {
        if (status == SaveStatus.Saving) return
        this.attempt = attempt
        this.row = row
        status = SaveStatus.Saving
        attempt()
    }

    /** Runs the last attempt once more: the Try again of a failure. */
    fun again() {
        val last = attempt ?: return
        run(row, last)
    }

    /** The run's answer. A failure may name what Try again should run, where the action that failed is not the one that ran. */
    fun settle(
        failed: Boolean,
        retry: (() -> Unit)? = null,
    ) {
        if (status != SaveStatus.Saving) return
        if (retry != null) attempt = retry
        status = if (failed) SaveStatus.Failed else SaveStatus.Saved
    }

    /** Nothing to show: the status cleared once it has been read. */
    fun clear() {
        status = SaveStatus.Idle
        row = null
        attempt = null
    }

    /**
     * A new place for the status to stand, such as another issue's sheet or the Mark as sheet: whatever the last place left
     * behind, a failure and its Retry, is not this place's to show. An action still saving is kept, so its answer lands.
     */
    fun clearUnlessSaving() {
        if (status != SaveStatus.Saving) clear()
    }
}

/**
 * Gives this status a fresh start each time the place it stands in appears ([key] changes, or the sheet opens) and
 * clears it when that place goes, so a Back out of a failed sheet never leaves its Retry for the next one (#1519).
 *
 * [keepSaving] says whether an action still saving survives that. It does where the action belongs to the place that
 * comes next, as Mark as's does to its page. It does not where the run is shared across items, as the issue sheets'
 * is: a late answer must find the run idle and be ignored, not settle another issue's.
 */
@Composable
internal fun TvActionRun.ScopedTo(
    key: Any?,
    keepSaving: Boolean = true,
) {
    LaunchedEffect(key) { if (keepSaving) clearUnlessSaving() else clear() }
    DisposableEffect(this) { onDispose { if (keepSaving) clearUnlessSaving() else clear() } }
}

/**
 * A [TvActionRun] settled by [events]: each one reaches [answer], which says what it means with [TvActionRun.settle].
 * [initial] is a status already showing on arrival, for a frame, which never collects [events].
 */
@Composable
internal fun <E : Any> rememberTvActionRun(
    events: Flow<E>,
    initial: SaveStatus = SaveStatus.Idle,
    answer: TvActionRun.(E) -> Unit,
): TvActionRun {
    val run = remember { TvActionRun(initial) }
    val latest by rememberUpdatedState(answer)
    LaunchedEffect(events) { events.collect { run.latest(it) } }
    return run
}

/** Clears a "Saved" once it has been read, for a line that stays on its page. */
@Composable
internal fun TvActionRun.ClearWhenSaved() {
    LaunchedEffect(status) {
        if (status == SaveStatus.Saved) {
            delay(TV_SAVED_HOLD_MILLIS)
            clear()
        }
    }
}

/**
 * The design system's save line for this run. The line steps focus off Try again as it is pressed, since the button leaves, which sends
 * it to the row above; so the press hands it on to the row of the action being retried, in the same press. It stays there while the
 * save runs, and after the answer, whichever it is.
 */
@Composable
internal fun TvActionRun.SaveStatusLine(
    rows: TvSheetRows,
    modifier: Modifier = Modifier,
) {
    TvSaveStatus(
        status = status,
        onRetry = {
            row?.let(rows.focus)
            again()
        },
        modifier = modifier,
    )
}
