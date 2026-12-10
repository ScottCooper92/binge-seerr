package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.Choice
import com.cooper.binge.companion.seerr.ui.DestinationChoices
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.requests.EditState
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.ui.requests.MediaStatusChoice
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestEditorControls
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.tv.TV_SAVED_HOLD_MILLIS
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDetailActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestEditActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPages
import com.cooper.binge.companion.seerr.ui.tv.tvWatchHandOff
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.isFocusableLeaf
import com.cooper.binge.companion.seerr.util.requestDetail
import com.cooper.binge.companion.seerr.util.requestItem
import com.cooper.binge.companion.seerr.util.string
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val MEDIA_ID = 9
private const val MAIN = 1
private const val SPARE = 2
private const val MEDIA_SERVER = "Jellyfin"
private const val SETTLE_MILLIS = 60_000L

/**
 * What a request's pages in the title's request sheet do when used: Mark as, Edit, the actions' own status and retry, and the
 * media server's app. The sheet's focus and Back are `TvRequestSheetFocusTest`'s.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestSheetBehaviourTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val events = MutableSharedFlow<ModerationEvent>(extraBufferCapacity = 1)
    private val calls = mutableListOf<String>()
    private val marked = mutableListOf<Triple<Int, MediaStatusChoice, Boolean>>()
    private val editor = FakeEditor()
    private var opened = 0
    private val openChoice = WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN"))

    private fun setSheet(
        detail: RequestDetail,
        isActing: Boolean = false,
        appInstalled: Boolean = false,
        withEditor: Boolean = false,
        opened: EditState? = null,
    ) {
        editor.shown = opened
        composeTestRule.setContent {
            BingeTvTheme {
                var open by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf<EditState?>(null) }
                editor.onStart = { edit = editor.shown }
                editor.onCancel = { edit = null }
                val focus = remember { FocusRequester() }
                val run = remember { TvActionRun() }
                BackHandler(enabled = !open) {}
                TvTitlePage(
                    view = previewTitleView(request = null, status = TvStatusAction("Pending"), facts = emptyList()),
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}, onStatus = { open = true }),
                    actionsFocus = focus,
                )
                if (open) {
                    TvStatusOverlay(
                        facts =
                            TvStatusFacts(
                                title = "Heat",
                                state = TitleState.Requested,
                                canRequest = true,
                                requestCount = 1,
                                fourKOpen = false,
                                remainingOpen = false,
                                mayUnblock = false,
                                requests = listOf(RequestSummary(1, SeerrRequestStatusCode.Pending, "ana", null, false, emptyList())),
                            ),
                        restoreTo = focus,
                        onRow = {},
                        onClosed = { open = false },
                        onChanged = {},
                        requestPage = { page, nav ->
                            TvRequestPages(
                                page = page,
                                nav = nav,
                                state = RequestDetailUiState.Ready(detail, isActing = isActing, edit = edit),
                                events = events,
                                given = given(appInstalled, withEditor),
                                run = run,
                                onChanged = {},
                            )
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    private fun given(
        appInstalled: Boolean,
        withEditor: Boolean,
    ) = TvRequestDetailActions(
        onRetry = {},
        onOpenInBinge = null,
        onOpenInMediaServer = if (appInstalled) tvWatchHandOff(listOf(openChoice)) { opened++ } else null,
        onApprove = { calls += "approve" },
        onRetryRequest = { calls += "retry" },
        onDecline = { calls += "decline" },
        onRemove = { calls += "remove" },
        onBlock = { calls += "block" },
        onSetMediaStatus = { mediaId, status, is4k -> marked += Triple(mediaId, status, is4k) },
        edit = if (withEditor) TvRequestEditActions(onStart = { editor.start() }, controls = editor) else null,
    )

    private fun media(vararg instances: MediaInstance) =
        MediaRecord(
            mediaId = MEDIA_ID,
            isTv = false,
            instances = instances.toList(),
            canSetStatus = true,
            canClearData = false,
            canDeleteFiles = false,
        )

    private fun processing() = media(MediaInstance(false, SeerrMediaStatusCode.Processing, null, null, null))

    private fun detail(
        actions: RequestActions = RequestActions(),
        media: MediaRecord? = null,
        canEdit: Boolean = false,
    ) = requestDetail(actions = actions, mediaId = MEDIA_ID, media = media, canEdit = canEdit).copy(mediaServerName = MEDIA_SERVER)

    @Test
    fun markAsOpensOnTheStatesAndAPickApplies() {
        setSheet(detail(media = processing()))
        open(AdminR.string.media_mark_as)

        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as_scope_caption), substring = true).assertIsDisplayed()
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(Triple(MEDIA_ID, MediaStatusChoice.Available, false)), marked)
    }

    /** The title is Processing, which is not the first state: the page opens there, and Back returns to the Mark as row. */
    @Test
    fun markAsOpensOnTheCurrentStateAndBackReturnsToItsRow() {
        setSheet(detail(media = processing()))
        open(AdminR.string.media_mark_as)

        stateRow(MediaStatusChoice.Processing).assertIsFocused()
        pressBack()

        row(AdminR.string.media_mark_as).assertIsFocused()
    }

    /** A pick the page drops, while another action is in flight or the page reloads, is not ticked as if it applied. */
    @Test
    fun aPickDroppedWhileActingIsNotTicked() {
        setSheet(detail(media = processing()), isActing = true)
        open(AdminR.string.media_mark_as)
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(emptyList<Triple<Int, MediaStatusChoice, Boolean>>(), marked)
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Available.labelRes()))).assertDoesNotExist()
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Processing.labelRes()))).assertExists()
    }

    /** The row picked spins in its tick's place while it saves, and takes the tick once saved; the sheet stays open throughout. */
    @Test
    fun aPickSpinsInItsRowThenTakesTheTickAndTheSheetStaysOpen() {
        setSheet(detail(media = processing()))
        open(AdminR.string.media_mark_as)
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        val saving = string(DesR.string.cd_list_item_loading)
        option(MediaStatusChoice.Available).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, saving))
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Processing.labelRes()))).assertExists()

        events.tryEmit(ModerationEvent.MediaStatusSet)
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Available.labelRes()))).assertExists()
        option(MediaStatusChoice.Available).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))

        composeTestRule.mainClock.advanceTimeBy(TV_SAVED_HOLD_MILLIS + 200)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as_scope_caption), substring = true).assertIsDisplayed()
    }

    /** A refused pick leaves the tick where it was and offers Retry in the sheet, which saves the same pick again. */
    @Test
    fun aRefusedPickMovesTheTickBackAndRetryAppliesItAgain() {
        setSheet(detail(media = processing()))
        open(AdminR.string.media_mark_as)
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertIsDisplayed()
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Processing.labelRes()))).assertExists()
        composeTestRule.onNode(isSelected() and hasText(string(MediaStatusChoice.Available.labelRes()))).assertDoesNotExist()

        composeTestRule.onNode(hasText(string(DesR.string.save_status_retry)) and isFocusableLeaf()).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(2, marked.size)
        assertEquals(MediaStatusChoice.Available, marked.last().second)
        option(MediaStatusChoice.Available)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(DesR.string.cd_list_item_loading)))
    }

    /** A refused pick is not the next opening's: the sheet starts clean, with no Retry for a pick that was left. */
    @Test
    fun aRefusedPickIsNotCarriedToTheNextOpening() {
        setSheet(detail(media = processing()))
        open(AdminR.string.media_mark_as)
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertIsDisplayed()

        pressBack()
        open(AdminR.string.media_mark_as)

        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as_scope_caption), substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_retry)).assertDoesNotExist()
    }

    /** An approve that failed is not the Mark as sheet's: opening it shows no Retry that would approve again. */
    @Test
    fun markAsOpensWithoutAnotherActionsFailureAndLeavesNoneBehind() {
        setSheet(detail(actions = RequestActions(canApprove = true), media = processing()))
        take(R.string.tv_detail_approve)
        events.tryEmit(ModerationEvent.Failed(SeerrError.Server))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertIsDisplayed()

        open(AdminR.string.media_mark_as)
        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as_scope_caption), substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertDoesNotExist()
        assertEquals(listOf("approve"), calls)

        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.Failed(SeerrError.Server))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertIsDisplayed()
        pressBack()

        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertDoesNotExist()
    }

    @Test
    fun aTitleHeldTwiceAsksWhichInstanceFirst() {
        setSheet(
            detail(
                media =
                    media(
                        MediaInstance(false, SeerrMediaStatusCode.Available, null, null, null),
                        MediaInstance(true, SeerrMediaStatusCode.Processing, null, null, null),
                    ),
            ),
        )
        open(AdminR.string.media_mark_as)
        composeTestRule.onNode(hasText(string(UiR.string.settings_service_4k)) and isFocusableLeaf()).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        focusState(MediaStatusChoice.Available)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(Triple(MEDIA_ID, MediaStatusChoice.Available, true)), marked)
    }

    @Test
    fun neitherIsOfferedWithoutItsGate() {
        setSheet(detail(actions = RequestActions(canRemove = true)))

        row(AdminR.string.media_mark_as).assertDoesNotExist()
        row(UiR.string.issue_report_title).assertDoesNotExist()
    }

    @Test
    fun aServerPickedFromItsStepAppliesAndGoesBackToTheForm() {
        setSheet(detail(canEdit = true), withEditor = true, opened = EditState(seasons = emptyList(), destination = destination()))
        open(R.string.tv_detail_edit)

        // No seasons to tick: the sheet lands on the server row, and Edit is what opened the editor.
        assertEquals(1, editor.starts)
        row(UiR.string.advanced_server).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNode(hasText("Spare") and isFocusableLeaf()).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(SPARE), editor.servers)
        row(UiR.string.advanced_server).assertIsDisplayed()
    }

    /** Each picker opens on its ticked row, which is not the first here, and Back returns to the row that opened it. */
    @Test
    fun theDestinationPickersOpenOnTheCurrentValueAndBackReturnsToTheirRow() {
        setSheet(detail(canEdit = true), withEditor = true, opened = EditState(seasons = emptyList(), destination = laterDestination()))
        open(R.string.tv_detail_edit)

        listOf(UiR.string.advanced_server to "Spare", UiR.string.advanced_profile to "SD", UiR.string.advanced_root_folder to "/other")
            .forEach { (field, current) ->
                open(field)
                row(current).assertIsFocused()
                pressBack()
                row(field).assertIsFocused()
            }
    }

    /** A value the picker does not list leaves nothing ticked, so focus opens on the first row. */
    @Test
    fun aPickerWhoseCurrentValueIsNotListedOpensOnItsFirstRow() {
        setSheet(
            detail(canEdit = true),
            withEditor = true,
            opened = EditState(seasons = emptyList(), destination = laterDestination().copy(serverId = null)),
        )
        open(R.string.tv_detail_edit)

        open(UiR.string.advanced_server)

        row("Main").assertIsFocused()
    }

    @Test
    fun backDropsTheEditAndReturnsToEdit() {
        setSheet(detail(canEdit = true), withEditor = true, opened = EditState(seasons = emptyList(), destination = destination()))
        open(R.string.tv_detail_edit)

        pressBack()

        assertEquals(1, editor.cancels)
        row(R.string.tv_detail_edit).assertIsFocused()
    }

    @Test
    fun aRefusedSaveSaysSoInTheSheet() {
        setSheet(
            detail(canEdit = true),
            withEditor = true,
            opened = EditState(seasons = emptyList(), destination = destination(), failed = true),
        )
        open(R.string.tv_detail_edit)

        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed), substring = true).assertIsDisplayed()
        composeTestRule.onNode(hasText(string(AdminR.string.request_edit_save)) and isFocusableLeaf()).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertTrue(editor.saves > 0)
    }

    @Test
    fun retryRequestSavesThenSaved() {
        setSheet(detail(actions = RequestActions(canRetry = true)))
        assertSavesThenSaves(UiR.string.action_try_again, "retry", ModerationEvent.Retried)
    }

    @Test
    fun retryRequestThatFailsKeepsARetry() {
        setSheet(detail(actions = RequestActions(canRetry = true)))
        assertFailsThenRetries(UiR.string.action_try_again, "retry")
    }

    @Test
    fun blockSavesThenSaved() {
        setSheet(detail(actions = RequestActions(canBlock = true)))
        assertSavesThenSaves(R.string.tv_detail_block, "block", ModerationEvent.Blocked, confirmLabel = R.string.tv_detail_block)
    }

    @Test
    fun blockThatFailsKeepsARetry() {
        setSheet(detail(actions = RequestActions(canBlock = true)))
        assertFailsThenRetries(R.string.tv_detail_block, "block", confirmLabel = R.string.tv_detail_block)
    }

    /** A decline that landed but could not block the title: the retry is the block, not a second decline. */
    @Test
    fun aDeclineThatCouldNotBlockRetriesTheBlock() {
        setSheet(detail(actions = RequestActions(canDecline = true, canBlock = true)))
        take(R.string.tv_detail_decline)
        events.tryEmit(ModerationEvent.DeclinedButBlockFailed(requestItem()))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertExists()
        pressRetryOnTheLine()

        assertEquals(listOf("decline", "block"), calls)
    }

    /** A second action pressed while the first is saving is not run, and does not take over the first's Retry. */
    @Test
    fun anActionPressedWhileSavingDoesNotReplaceTheRun() {
        setSheet(detail(actions = RequestActions(canApprove = true, canDecline = true)))
        take(R.string.tv_detail_approve)
        take(R.string.tv_detail_decline)
        assertEquals(listOf("approve"), calls)

        events.tryEmit(ModerationEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()
        pressRetryOnTheLine()

        assertEquals(listOf("approve", "approve"), calls)
    }

    /** An action in flight that did not come through the run is not answered as this press, and a press meanwhile is dropped. */
    @Test
    fun anActionPressedWhileAnotherIsInFlightIsDroppedAndItsLateAnswerIgnored() {
        setSheet(detail(actions = RequestActions(canApprove = true)), isActing = true)
        take(R.string.tv_detail_approve)
        assertEquals(emptyList<String>(), calls)

        events.tryEmit(ModerationEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(DesR.string.save_status_saving)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_retry)).assertDoesNotExist()
    }

    @Test
    fun withTheMediaServersAppInstalledTheTitleOpensInItByTheServersName() {
        setSheet(detail(), appInstalled = true)

        val button = row(openIn())
        button.requestFocus()
        button.assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, opened)
    }

    @Test
    fun withoutTheMediaServersAppTheSheetOffersNothing() {
        setSheet(detail(), appInstalled = false)

        row(openIn()).assertDoesNotExist()
    }

    @Test
    fun withoutTheMediaServersNameTheSheetOffersNothing() {
        setSheet(detail().copy(mediaServerName = null), appInstalled = true)

        row(openIn()).assertDoesNotExist()
    }

    private fun openIn() = string(UiR.string.open_in_named, MEDIA_SERVER)

    private fun destination() =
        DestinationChoices(
            servers = listOf(Choice(MAIN, "Main"), Choice(SPARE, "Spare")),
            serverId = MAIN,
            profiles = listOf(Choice(1, "HD")),
            profileId = 1,
            rootFolders = listOf("/films"),
            rootFolder = "/films",
        )

    private fun laterDestination() =
        DestinationChoices(
            servers = listOf(Choice(MAIN, "Main"), Choice(SPARE, "Spare")),
            serverId = SPARE,
            profiles = listOf(Choice(1, "HD"), Choice(2, "SD")),
            profileId = 2,
            rootFolders = listOf("/films", "/other"),
            rootFolder = "/other",
        )

    private fun option(choice: MediaStatusChoice) = composeTestRule.onNode(hasText(string(choice.labelRes())) and isFocusableLeaf())

    private fun row(label: Int): SemanticsNodeInteraction = row(string(label))

    private fun row(label: String): SemanticsNodeInteraction =
        composeTestRule.onNode(
            isFocusableLeaf() and (hasContentDescription(label) or hasText(label) or hasAnyDescendant(hasText(label))),
        )

    private fun stateRow(choice: MediaStatusChoice) = composeTestRule.onNode(hasText(string(choice.labelRes())) and isFocusableLeaf())

    private fun focusState(choice: MediaStatusChoice) {
        stateRow(choice).requestFocus()
        composeTestRule.waitForIdle()
    }

    private fun open(label: Int) {
        row(label).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    /** Takes the action behind [label], confirming it where it asks first. */
    private fun take(
        label: Int,
        confirmLabel: Int? = null,
    ) {
        open(label)
        if (confirmLabel != null) {
            composeTestRule
                .onAllNodes(hasText(string(confirmLabel)) and isFocusableLeaf())
                .filterToOne(hasAnyAncestor(isDialog()))
                .performClick()
            composeTestRule.waitForIdle()
        }
    }

    private fun pressRetryOnTheLine() {
        composeTestRule.onAllNodes(hasText(string(DesR.string.save_status_retry)) and isFocusableLeaf()).onLast().requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    private fun assertSavesThenSaves(
        label: Int,
        call: String,
        success: ModerationEvent,
        confirmLabel: Int? = null,
    ) {
        take(label, confirmLabel)
        assertEquals(listOf(call), calls)
        composeTestRule.onNodeWithText(string(DesR.string.save_status_saving)).assertExists()

        composeTestRule.mainClock.autoAdvance = false
        events.tryEmit(success)
        composeTestRule.mainClock.advanceTimeBy(100)
        composeTestRule.onNodeWithText(string(DesR.string.save_status_saved)).assertExists()
        composeTestRule.mainClock.advanceTimeBy(TV_SAVED_HOLD_MILLIS + 200)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(DesR.string.save_status_saved)).assertDoesNotExist()
    }

    private fun assertFailsThenRetries(
        label: Int,
        call: String,
        confirmLabel: Int? = null,
    ) {
        take(label, confirmLabel)
        assertEquals(listOf(call), calls)
        events.tryEmit(ModerationEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(DesR.string.save_status_failed)).assertExists()
        pressRetryOnTheLine()

        assertEquals(listOf(call, call), calls)
        composeTestRule.onNodeWithText(string(DesR.string.save_status_saving)).assertExists()
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}

/** Records what the sheet asks of the editor, and opens or closes it through the page's state. */
private class FakeEditor : RequestEditorControls {
    var shown: EditState? = null
    var onStart: () -> Unit = {}
    var onCancel: () -> Unit = {}
    var starts = 0
    var cancels = 0
    var saves = 0
    val servers = mutableListOf<Int>()

    fun start() {
        starts++
        onStart()
    }

    override fun cancel() {
        cancels++
        onCancel()
    }

    override fun toggleSeason(number: Int) = Unit

    override fun selectAllSeasons(selected: Boolean) = Unit

    override fun selectServer(id: Int) {
        servers += id
    }

    override fun selectProfile(id: Int) = Unit

    override fun selectRootFolder(path: String) = Unit

    override fun toggleTag(id: Int) = Unit

    override fun save() {
        saves++
    }
}
