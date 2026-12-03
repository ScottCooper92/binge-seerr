package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.component.BingeFilledButton
import com.binge.designsystem.paneBackOrNull
import com.binge.designsystem.template.FormAction
import com.binge.designsystem.template.FormActionPlacement
import com.binge.designsystem.template.FormScreen
import com.binge.designsystem.template.ScreenBar
import com.binge.designsystem.template.ScreenFooter
import com.binge.designsystem.template.formSaveStatus
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.state.ErrorScreen
import com.cooper.binge.companion.seerr.ui.state.SettingsRowsSkeleton

/**
 * The top-bar/bottom-bar insets a `scrolling = false` page does not apply itself. A `scrolling = true`
 * page folds them into its own [androidx.compose.foundation.verticalScroll], so content scrolls under both bars.
 * A page that scrolls itself must do the same, as its scrollable's content padding rather than a [Modifier.padding]
 * around it, or its content stops at the bars' edge. Defaults to zero, so a page that reads it without checking
 * `scrolling` gets no inset rather than an exception.
 */
val LocalEditorPageInsets = compositionLocalOf { PaddingValues() }

/**
 * A page's one primary action, anchored in a `bottomBar` slot rather than scrolling away: Discover Sliders' Add,
 * a Permissions page's Save. It is a [ScreenFooter] holding a filled button: the design system's raised bar, which clears
 * the navigation bar and keeps the content's side inset. Named for an editor page's `bottomBar`, but any screen with a `bottomBar`
 * slot of the same shape can use it.
 */
@Composable
fun EditorPageActionBar(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    ScreenFooter(modifier = modifier) {
        BingeFilledButton(
            label = label,
            onClick = onClick,
            enabled = enabled,
            loading = loading,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** What every editor page hands its screen: leave, retry the load, change the draft, and save it. */
class EditorActions<T>(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onEdit: ((T) -> T) -> Unit,
    val onSave: () -> Unit,
    /** Where the page goes once its record is deleted: the record is gone, so there is nothing left to show. */
    val onDeleted: () -> Unit = {},
    /** Where a create form goes once the server has accepted it. */
    val onCommitted: () -> Unit = {},
)

/**
 * Same as above, for a page that reads the shared library's commit form directly. [leaveOnDeleted] and [leaveOnCommit] say the
 * page leaves, through [onBack], once its record is deleted, or once a create form is accepted.
 */
fun <T, X> CommitFormViewModel<T, X>.editorActions(
    onBack: () -> Unit,
    leaveOnDeleted: Boolean = false,
    leaveOnCommit: Boolean = false,
): EditorActions<T> =
    EditorActions(
        onBack = onBack,
        onRetry = ::reload,
        onEdit = ::edit,
        onSave = ::save,
        onDeleted = if (leaveOnDeleted) onBack else ({}),
        onCommitted = if (leaveOnCommit) onBack else ({}),
    )

/**
 * Same as above, for a page that saves as it changes and reads the shared library's editor directly. [leaveOnDeleted] says the page
 * leaves, through [onBack], once its record is deleted.
 */
fun <T, X> SettingsEditorViewModel<T, X>.editorActions(
    onBack: () -> Unit,
    leaveOnDeleted: Boolean = false,
): EditorActions<T> =
    EditorActions(
        onBack = onBack,
        onRetry = ::reload,
        onEdit = ::edit,
        onSave = ::save,
        onDeleted = if (leaveOnDeleted) onBack else ({}),
    )

/**
 * How [EditorFrame] lays out and saves. [scrolling] is off for a body that scrolls itself. [footerCommit] puts the commit in the
 * bottom bar, Cancel beside it, for a page whose commit stays explicit because the server checks what was entered or the fields only
 * make sense together (#941); [commitLabel] names the commit where Save is not the word: Create for something new, Change password.
 */
internal data class FrameOptions(
    val showSaveAction: Boolean,
    val saveAsMade: Boolean,
    val footerCommit: Boolean,
    val commitLabel: String?,
    val scrolling: Boolean,
)

/** What [EditorFrame] draws from: the one shape every editor's state is read into, whichever library state it came from. */
internal sealed interface FrameState<out T> {
    data object Loading : FrameState<Nothing>

    data class Error(
        val error: SeerrError,
    ) : FrameState<Nothing>

    data class Ready<T>(
        val draft: T,
        val saved: T,
        val saving: Boolean = false,
        val saveStatus: SaveStatus = SaveStatus.Idle,
        val saveFailed: Boolean = false,
    ) : FrameState<T> {
        val dirty: Boolean get() = draft != saved
    }
}

/**
 * The frame every editor page shares, under [SettingsEditorPage] and [CommitEditorPage]: the bars, the actions, the guard on leaving, and the
 * body. Leaving with a change unsaved, by the top bar's Back, the system Back or Cancel, asks first ([DiscardChangesDialog]). A page that
 * saves as it changes asks only while a change is held: a change that leaves a valid record failing the page's `canSave` is not sent
 * (#957), so leaving would drop it (#1447).
 */
@Composable
internal fun <T> EditorFrame(
    title: String,
    state: FrameState<T>,
    snackbarHostState: SnackbarHostState,
    actions: EditorActions<T>,
    canSave: (T) -> Boolean,
    options: FrameOptions,
    bottomBar: @Composable () -> Unit,
    extraActions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.(draft: T, enabled: Boolean) -> Unit,
) {
    val showSaveAction = options.showSaveAction
    val saveAsMade = options.saveAsMade
    val footerCommit = options.footerCommit
    val commitLabel = options.commitLabel
    val scrolling = options.scrolling
    val ready = state as? FrameState.Ready<T>
    val guarded =
        when {
            ready == null || !ready.dirty -> false
            saveAsMade -> !canSave(ready.draft) && canSave(ready.saved)
            else -> !ready.saving
        }
    val onBack = rememberDiscardGuard(guarded = guarded, onLeave = actions.onBack)
    FormScreen(
        title = title,
        onBack = paneBackOrNull(onBack),
        bar = ScreenBar.Small,
        snackbarHostState = snackbarHostState,
        placement = if (footerCommit) FormActionPlacement.Footer else FormActionPlacement.TopBar,
        primaryAction =
            ready?.let { draft ->
                when {
                    // A page that saves as it changes has nothing to press.
                    footerCommit || (showSaveAction && !saveAsMade) ->
                        FormAction(
                            label = commitLabel ?: stringResource(R.string.user_settings_save),
                            onClick = actions.onSave,
                            enabled = draft.dirty && !draft.saving && canSave(draft.draft),
                            busy = draft.saving,
                        )
                    else -> null
                }
            },
        secondaryAction =
            ready?.takeIf { footerCommit }?.let { draft ->
                FormAction(label = stringResource(R.string.editor_cancel), onClick = onBack, enabled = !draft.saving)
            },
        scrolling = scrolling,
        saveStatus = if (saveAsMade) ready?.let { formSaveStatus(it.saveStatus, it.saveFailed, actions.onSave) } else null,
        extraActions = extraActions,
        bottomBar = bottomBar,
        notReady =
            when (state) {
                FrameState.Loading -> { inner -> SettingsRowsSkeleton(Modifier.padding(inner)) }
                is FrameState.Error -> { inner ->
                    ErrorScreen(error = state.error, modifier = Modifier.padding(inner), onRetry = actions.onRetry)
                }
                is FrameState.Ready -> null
            },
    ) { inner ->
        // A page that scrolls itself folds [inner] into its own scrollable through LocalEditorPageInsets; a page
        // the template scrolls is handed none, since the scroll already carries it.
        ready?.let { draft ->
            CompositionLocalProvider(LocalEditorPageInsets provides inner) {
                content(draft.draft, !draft.saving)
            }
        }
    }
}

/**
 * Back for a page that may hold an unsaved change: while [guarded], Back (the system's too) asks before [onLeave] runs, and
 * otherwise goes straight through. The question defaults to staying: dismissing it keeps editing.
 */
@Composable
private fun rememberDiscardGuard(
    guarded: Boolean,
    onLeave: () -> Unit,
): () -> Unit {
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = guarded) { asking = true }
    if (asking && guarded) {
        DiscardChangesDialog(
            onDiscard = {
                asking = false
                onLeave()
            },
            onKeepEditing = { asking = false },
        )
    }
    return { if (guarded) asking = true else onLeave() }
}
