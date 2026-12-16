package com.cooper.binge.companion.seerr.ui.nav

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.binge.designsystem.testing.KeyboardComposeUiTestConfig
import com.cooper.binge.companion.seerr.MainActivity
import com.cooper.binge.companion.seerr.auth.CredentialStore
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.ui.DeepLinkNavigator
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.homelab.core.telemetry.TelemetryPrefs
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.util.concurrent.TimeUnit

/** Long enough for a cold start's first reads; a pass takes a fraction of it. */
private const val AWAIT_MILLIS = 10_000L
private const val POLL_MILLIS = 25L
private const val BAR_STEPS = 10
private const val BACK_PRESSES = 3
private const val BACK_WAIT_MILLIS = 2_000L

/**
 * The television counterpart of [RealNavHostRule]: it launches the real [MainActivity] on a television configuration, so
 * the whole path is the app's own, from the activity through `TvSeerrShell` to `TvConnectedShell`, against the app's Hilt
 * graph with only the device's keys replaced ([TestDeviceKeysModule]). The server is a [ScriptedSeerr].
 *
 * The test class carries `@HiltAndroidTest`, a `@Config` with `HiltTestApplication` and a `television` qualifier, and holds
 * this as its only rule: `@get:Rule internal val host = RealTvHostRule(this)`. A link is either the launch intent's data,
 * as a notification's tap carries it, or sent to the running app with [sendLink], as a host's hand-off delivers it.
 */
internal class RealTvHostRule(
    test: Any,
) : TestRule {
    private val hilt = HiltAndroidRule(test)
    private val folder = TemporaryFolder()
    val compose: ComposeTestRule = createEmptyComposeRule(KeyboardComposeUiTestConfig)
    val seerr by lazy { ScriptedSeerr(folder) }
    private var scenario: ActivityScenario<MainActivity>? = null

    /** Serves the server as an admin on a current Seerr, and answers the analytics question, so nothing stands before Home. */
    fun startServer(permissions: Int = ADMIN) {
        initializeWorkManager()
        seerr.start()
        seerr.viewer(id = 1, permissions = permissions)
        runBlocking {
            // The stores are DataStores the process keeps between tests, so a connection an earlier test saved is gone here.
            graph().credentials().clear()
            graph().telemetry().setAnalyticsGranted(false)
        }
    }

    /**
     * The app turns the platform's initializer off and starts WorkManager from its own application, which a Hilt test
     * application replaces. Settings asks it when a notification is next due, so it is started here, once per process.
     */
    private fun initializeWorkManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
    }

    /** Saves a connection to [seerr]: the app, if it is running, moves from Setup to Home. */
    fun saveConnection() {
        val saved = runBlocking { graph().credentials().save(SeerrCredentials(seerr.server.url("/").toString(), SeerrAuth.ApiKey("k3y"))) }
        check(saved) { "the connection was not saved" }
    }

    /** Starts the app, with [link] as the launch intent's data when there is one. */
    fun launch(link: String? = null) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, MainActivity::class.java).apply { link?.let { data = Uri.parse(it) } }
        scenario = ActivityScenario.launch(intent)
        compose.waitForIdle()
    }

    /** A D-pad key pressed on the running activity, down and up, as the remote sends it. */
    fun press(keyCode: Int) {
        scenario?.onActivity {
            val decor = it.window.decorView
            decor.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            decor.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    /** Back, as the remote's key: the activity's own handling, which the shell's back handlers are part of. */
    fun pressBack() = press(KeyEvent.KEYCODE_BACK)

    /** Back until [text] is off screen: the page it closes registers its back handling as it arrives, so a press made then can be early. */
    fun pressBackUntilGone(text: String) {
        repeat(BACK_PRESSES) {
            if (!isShowing(text)) return
            pressBack()
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(BACK_WAIT_MILLIS)
            while (isShowing(text) && System.nanoTime() < deadline) Thread.sleep(POLL_MILLIS)
        }
        check(!isShowing(text)) { "\"$text\" stayed after Back" }
    }

    /** What the nodes that hold focus say, by description and text, so a test names a card or a tab by what it is called. */
    fun focusedWords(): List<String> =
        settled()
            .onAllNodes(isFocused(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node ->
                val description =
                    node.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
                        .joinToString(" ")
                val text =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .joinToString(" ") { it.text }
                "$description $text"
            }

    /** Whether focus is on a node that says [words] now. */
    fun isFocusedOn(words: String): Boolean = focusedWords().any { it.contains(words) }

    /** Waits, in real time, until focus is on a node that says [words]. */
    fun awaitFocusedOn(words: String) = await("focus on \"$words\" (focused: ${focusedWords()})") { isFocusedOn(words) }

    /** Walks focus along the top bar to the tab described [label] with Right, as the D-pad reaches it; it is not chosen until OK. */
    fun focusTab(label: String) {
        val tabs = listOf("Search", "Movies", "TV", "Requests", "Issues")
        repeat(BAR_STEPS) {
            when {
                isFocusedOn(label) -> Unit
                // A page that finished loading takes focus into itself, so Up brings it back to the bar before Right walks along it.
                focusedWords().none { words -> tabs.any { words.trim() == it } } -> press(KeyEvent.KEYCODE_DPAD_UP)
                else -> press(KeyEvent.KEYCODE_DPAD_RIGHT)
            }
        }
        check(isFocusedOn(label)) { "focus did not reach the $label tab (focused: ${focusedWords()})" }
    }

    /**
     * Presses OK on the focused tab until focus is on a node that says [words]. A tab the server gates is there before it has said it is
     * on offer, so an OK before then does nothing; each press is made only while focus is still on the tab.
     */
    fun chooseTab(
        label: String,
        words: String,
    ) {
        await("focus on \"$words\" after OK on the $label tab (focused: ${focusedWords()})") {
            if (isFocusedOn(words)) {
                true
            } else {
                if (isFocusedOn(label)) press(KeyEvent.KEYCODE_DPAD_CENTER)
                false
            }
        }
    }

    /** A link handed to the running app, through the same channel the activity feeds. */
    fun sendLink(link: String) = graph().deepLinks().open(link)

    fun string(
        @StringRes id: Int,
    ): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    /** Whether a node whose text or description includes [text] is on screen now; a tab in the top bar is described, not worded. */
    fun isShowing(text: String): Boolean =
        settled()
            .onAllNodes(hasText(text, substring = true) or hasContentDescription(text, substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isNotEmpty()

    /** Whether a node worded exactly [text] is on screen now, which a description of the same words does not count for. */
    fun isWorded(text: String): Boolean = settled().onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /**
     * Waits, in real time, for [text]: what the screens show next comes from the server, over real sockets, or from a read
     * on another thread. The thread sleeps between looks, as the compose rule's own wait does not let that work land.
     */
    fun awaitShowing(text: String) = await("\"$text\" on screen") { isShowing(text) }

    /** Waits, in real time, until a node is worded exactly [text]. */
    fun awaitWorded(text: String) = await("\"$text\" worded on screen") { isWorded(text) }

    private fun await(
        what: String,
        done: () -> Boolean,
    ) {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(AWAIT_MILLIS)
        while (!done()) {
            check(System.nanoTime() < deadline) {
                "$what: still not there after $AWAIT_MILLIS ms\n" +
                    compose.onRoot(useUnmergedTree = true).printToString(200)
            }
            Thread.sleep(POLL_MILLIS)
        }
    }

    /** The compose rule once the queued effects have run, so a read does not see the screen from before a change. */
    private fun settled(): ComposeTestRule = compose.also { it.waitForIdle() }

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        RuleChain
            .outerRule(hilt)
            .around(folder)
            .around(compose)
            .apply(
                object : Statement() {
                    override fun evaluate() {
                        // The test's own failure wins over one in the take-down.
                        val outcome = runCatching { base.evaluate() }
                        val takenDown = runCatching { takeDown() }
                        outcome.getOrThrow()
                        takenDown.getOrThrow()
                    }
                },
                description,
            )

    private fun takeDown() {
        releaseFocus()
        scenario?.close()
        scenario = null
        compose.waitForIdle()
        seerr.close()
    }

    /**
     * Drops focus from whatever holds it, while the looper is live. The activity is the app's own, so its content cannot be taken
     * down here as [RealNavHostRule] does; but a text field still focused when its composition is disposed leaves work on
     * Compose's shared UI dispatcher that Robolectric discards, and a later paging test waits for good (#663).
     */
    private fun releaseFocus() {
        scenario?.onActivity { it.window.decorView.clearFocus() }
        compose.waitForIdle()
    }

    private fun graph(): TvHostGraph =
        EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext(), TvHostGraph::class.java)

    /** What the fixture reads from the app's graph itself. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface TvHostGraph {
        fun credentials(): CredentialStore

        fun telemetry(): TelemetryPrefs

        fun deepLinks(): DeepLinkNavigator
    }
}
