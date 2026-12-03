package com.cooper.binge.companion.seerr.ui.nav

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.cooper.binge.companion.seerr.auth.ConnectionRestore
import com.cooper.binge.companion.seerr.auth.CredentialStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.TitleKey
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.TitleStatuses
import com.cooper.binge.companion.seerr.demo.demoCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.SeerrRoute
import com.cooper.binge.companion.seerr.ui.shell.SeerrTab
import com.cooper.binge.companion.seerr.ui.shell.openLink
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.homelab.core.presentation.search.RecentSearches
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Long enough for a cold start's first reads; a pass takes a fraction of it. */
private const val AWAIT_MILLIS = 10_000L

/** What a timeout prints of the screen: enough to read, small enough that a CI log stays readable. */
private const val MAX_TREE_LINES = 300

/**
 * The semantics properties a failure dump reports for a node: what it says, whether it is selected, enabled or focused, and how far a
 * horizontal scroller is along (a pager reports its offset in pixels, so its page is that over its width).
 */
private val REPORTED_PROPERTIES =
    setOf("Text", "Selected", "Disabled", "Role", "Focused", "ContentDescription", "HorizontalScrollAxisRange")

/**
 * Hosts the real [com.cooper.binge.companion.seerr.ui.SeerrNavHost] on the JVM, against the app's
 * own Hilt graph. Only the device's keys are replaced ([TestDeviceKeysModule]); the connection, the
 * stores and every ViewModel are the ones the app ships. The server is a [ScriptedSeerr].
 *
 * The test class carries `@HiltAndroidTest` and `@Config(application = HiltTestApplication::class)`,
 * and holds this as its only rule: `@get:Rule internal val host = RealNavHostRule(this)`. The compose
 * rule inside is the empty one, because the activity sets its own content; the rule takes that content
 * down before the activity closes, as `createSeerrComposeRule` does (#663).
 */
internal class RealNavHostRule(
    test: Any,
) : TestRule {
    private val hilt = HiltAndroidRule(test)
    private val folder = TemporaryFolder()
    val compose: ComposeTestRule = createEmptyComposeRule()
    val seerr by lazy { ScriptedSeerr(folder) }
    private var scenario: ActivityScenario<NavHostActivity>? = null

    /** The activity on screen now; a new instance after [rotate]. */
    val activity: NavHostActivity
        get() {
            lateinit var current: NavHostActivity
            checkNotNull(scenario) { "launch() first" }.onActivity { current = it }
            return current
        }

    /** Saves a connection to [seerr], served as an admin on a current Seerr, before anything reads it. */
    fun connect(permissions: Int = ADMIN) {
        forgetSearchRecents()
        seerr.start()
        seerr.viewer(id = 1, permissions = permissions)
        val saved = runBlocking { graph().credentials().save(SeerrCredentials(seerr.server.url("/").toString(), SeerrAuth.ApiKey("k3y"))) }
        check(saved) { "the connection was not saved" }
    }

    /** Saves the connection to the demo server (#1705): canned data answered on the device, so nothing is scripted. */
    fun connectDemo() {
        forgetSearchRecents()
        check(runBlocking { graph().credentials().save(demoCredentials()) }) { "the connection was not saved" }
        // The application settles the restore at start, and the test host has no application of its own: without it, leaving the
        // demo would read as a restore still to come.
        runBlocking { graph().restore().run() }
    }

    /**
     * Runs [block] against the connected server's own API, the one the screens use, so a change made here is what they
     * read next. For the demo that is its model: a test can set the state a journey needs through the same routes a settings
     * screen's switch calls, without walking the screens to it.
     */
    fun <T> api(block: suspend (SeerrApi) -> T): T = runBlocking { block(graph().connection().api()) }

    /** Shows the Settings tab, as a user on the Movies tab would by tapping it. */
    fun openSettingsTab() {
        compose.waitUntil(5_000L) { compose.onAllNodes(hasTestTag("tab_settings")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tab_settings").performClick()
        compose.waitForIdle()
    }

    /** Starts the host on [stack]. A second launch closes the first: a cold start of the app over the same graph. */
    fun launch(vararg stack: NavKey) {
        close()
        NavHostActivity.firstStack = stack.toList()
        scenario = ActivityScenario.launch(NavHostActivity::class.java)
        compose.waitForIdle()
    }

    fun string(
        @StringRes id: Int,
        vararg formatArgs: Any,
    ): String = ApplicationProvider.getApplicationContext<Context>().getString(id, *formatArgs)

    /**
     * Whether a node reading [text] is on screen now. By default a merged node whose text only includes it counts too, as
     * a list row's title does; [exactly] asks for a text that is [text] and nothing more, as a button's label is.
     */
    fun isShowing(
        text: String,
        exactly: Boolean = false,
    ): Boolean = settled().onAllNodes(hasText(text, substring = !exactly)).fetchSemanticsNodes().isNotEmpty()

    /**
     * Clicks a node reading [text] that is on screen until [outcome] shows. [awaitShowing] is satisfied by a node anywhere
     * in the tree, and a pager keeps its neighbouring page composed beside the visible one, so a click on a match can land
     * off screen and do nothing. A list can also swap under the click as its filter reloads, so one visible match is not
     * one that is still there a moment later: the click is tried again until the screen has moved on (#1794).
     */
    fun clickUntilShowing(
        text: String,
        outcome: String,
        timeoutMillis: Long = AWAIT_MILLIS,
    ) {
        fun clickOneOnScreen() {
            val matches = settled().onAllNodesWithText(text, substring = true)
            (0 until matches.fetchSemanticsNodes().size)
                .map { matches[it] }
                .firstOrNull { it.isDisplayed() }
                ?.performClick()
        }
        try {
            compose.waitUntil("\"$outcome\" on screen after clicking \"$text\"", timeoutMillis) {
                isShowing(outcome).also { reached -> if (!reached) clickOneOnScreen() }
            }
        } catch (timeout: ComposeTimeoutException) {
            throw ComposeTimeoutException("${timeout.message}\n${describeScreen()}")
        }
    }

    /**
     * Clicks [target] on each poll until [reached], for a control whose click can be lost to a recomposition or a list swapping under
     * it, as [clickUntilShowing] does for text. A timeout says what the screen showed, so a failure on a slow runner names its cause.
     */
    fun clickUntil(
        what: String,
        timeoutMillis: Long = AWAIT_MILLIS,
        focus: SemanticsMatcher? = null,
        target: () -> SemanticsNodeInteraction,
        reached: () -> Boolean,
    ) = await(what, timeoutMillis, focus) { reached().also { done -> if (!done) target().performClick() } }

    /** Waits for [condition], and a timeout says what the screen was showing, as [awaitShowing] does. */
    fun await(
        what: String,
        timeoutMillis: Long = AWAIT_MILLIS,
        focus: SemanticsMatcher? = null,
        condition: () -> Boolean,
    ) {
        try {
            compose.waitUntil(what, timeoutMillis, condition)
        } catch (timeout: ComposeTimeoutException) {
            throw ComposeTimeoutException("${timeout.message}\n${focus?.let(::describeFocus).orEmpty()}${describeScreen()}")
        }
    }

    /** How many nodes read [text] now, counting a merged node whose text only includes it, as [isShowing] does. */
    fun count(text: String): Int = settled().onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    /**
     * The compose rule once the queued effects have run. The v2 test API runs effects on a standard test dispatcher, so a
     * click's recomposition can still be pending when the next read happens, and a read that does not wait sees the screen
     * from before it.
     */
    private fun settled(): ComposeTestRule = compose.also { it.waitForIdle() }

    /** System Back, as a gesture or the key delivers it: through the activity's dispatcher. [times] Backs land in one frame. */
    fun back(times: Int = 1) {
        compose.runOnUiThread { repeat(times) { activity.onBackPressedDispatcher.onBackPressed() } }
        compose.waitForIdle()
    }

    /** The status the app's title-status store holds for [key] now, or null when it holds none. */
    fun titleStatus(key: TitleKey): TitleStatuses? = graph().titleStatuses().current(key)

    /** The settings search's recents as the app's own store holds them, newest first. */
    fun recentSearches(): List<String> = runBlocking { graph().recentSearches().ids.first() }

    /**
     * The search's recents live in a store that outlives a test (a top-level DataStore delegate, one per process), so what an earlier
     * test opened from the search would lead the page of the next. Each test starts with none.
     */
    private fun forgetSearchRecents() = runBlocking { graph().recentSearches().clear() }

    /** Settles the application's restore of the saved connection, as its start does, so leaving the server reads as signed out. */
    fun settleRestore() = runBlocking { graph().restore().run() }

    /** The connection the app has saved now, or null once it is cleared. */
    fun savedCredentials(): SeerrCredentials? = runBlocking { graph().credentials().credentials.first() }

    /** Disconnects as the Disconnect button does, so everything keyed to the server is cleared. */
    fun disconnect() = runBlocking { graph().connection().disconnect() }

    /** A link to [routes] as `MainActivity` applies one: it replaces the app's stack and shows Settings. */
    fun openLink(vararg routes: SeerrRoute) = compose.runOnUiThread { activity.tabs.openLink(activity.backStack, routes.toList()) }

    /** Pushes [route] onto the app's stack, as a tap on a title or a "see all" does. */
    fun push(route: SeerrRoute) = compose.runOnUiThread { activity.backStack.add(route) }

    /** The back stack as it stands, read on the main thread. */
    fun stack(): List<NavKey> = compose.runOnIdle { activity.backStack.toList() }

    /** The tab the shell shows now, read on the main thread. */
    fun selectedTab(): SeerrTab = compose.runOnIdle { activity.tabs.selected }

    /** The stack [tab] keeps in the shell, read on the main thread. */
    fun tabStack(tab: SeerrTab): List<NavKey> = compose.runOnIdle { activity.tabs.stack(tab).toList() }

    /** Saves [credentials] over the connection, as a sign-in's own save does, so the connection emits again. */
    fun save(credentials: SeerrCredentials) {
        check(runBlocking { graph().credentials().save(credentials) }) { "the connection was not saved" }
    }

    /**
     * Waits, in real time, for [text]: what the screens show next comes from the server, over real sockets. A timeout
     * says what the screen was showing instead, so a failure that only happens in a full run names its cause (#1794).
     */
    fun awaitShowing(
        text: String,
        timeoutMillis: Long = AWAIT_MILLIS,
    ) = await("\"$text\" on screen", timeoutMillis) { isShowing(text) }

    /**
     * Waits for the back stack to be [expected]. A screen's text can already be on the page before its route is pushed,
     * or still be on the page a Back is leaving, so a wait on text alone can return while the stack is not there yet
     * (#2676). A timeout says what the screen was showing instead.
     */
    fun awaitStack(
        vararg expected: NavKey,
        timeoutMillis: Long = AWAIT_MILLIS,
    ) = await("the back stack to be ${expected.toList()}", timeoutMillis) { stack() == expected.toList() }

    /** The back stack and the semantics tree, capped at [MAX_TREE_LINES] lines. Never throws: it runs while a failure is already in flight. */
    private fun describeScreen(): String =
        try {
            val stack = activityBackStack()
            val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
            val tree =
                (0 until roots.fetchSemanticsNodes().size)
                    .joinToString("\n") { roots[it].printToString(maxDepth = Int.MAX_VALUE) }
            "Back stack: $stack\n${describeWindow()}\nOn screen:\n${tree.cappedAt(MAX_TREE_LINES)}"
        } catch (failure: RuntimeException) {
            "(could not describe the screen: $failure)"
        }

    /**
     * The window's width, every node [focus] matches and every node that can be selected, each with its bounds and the few properties that
     * say what it is and what it reads, so a failure names where the control was and which of its row was selected, which the capped
     * tree below may have cut off. Never throws.
     */
    private fun describeFocus(focus: SemanticsMatcher): String =
        try {
            val width = compose.runOnUiThread { activity.resources.configuration.screenWidthDp }

            fun list(matcher: SemanticsMatcher): String =
                compose
                    .onAllNodes(matcher)
                    .fetchSemanticsNodes()
                    .joinToString("\n") { node ->
                        val props =
                            node.config
                                .filter { (key, _) ->
                                    key.name in REPORTED_PROPERTIES
                                }.joinToString { (key, value) -> "${key.name}=$value" }
                        "  ${node.boundsInRoot}: $props"
                    }.ifEmpty { "  none" }
            "Window: ${width}dp wide\nMatching nodes (${focus.description}):\n${list(focus)}\n" +
                "Selectable nodes:\n${list(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))}\n" +
                "Horizontally scrollable nodes:\n${list(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))}\n"
        } catch (failure: RuntimeException) {
            "(could not describe the matching nodes: $failure)\n"
        }

    /** Whether the activity's window is resumed, attached and focused: a tap sent to a window that is not is lost without an error. */
    private fun describeWindow(): String =
        try {
            compose.runOnUiThread {
                val current = activity
                val decor = current.window.decorView
                "Window: lifecycle=${current.lifecycle.currentState} attached=${decor.isAttachedToWindow} " +
                    "focused=${decor.hasWindowFocus()} finishing=${current.isFinishing}"
            }
        } catch (failure: RuntimeException) {
            "(could not read the window: $failure)"
        }

    private fun activityBackStack(): List<NavKey> = compose.runOnUiThread { activity.backStack.toList() }

    /**
     * A rotation as a device has one: the window's [qualifiers] change and the activity is recreated. Focus is released first
     * ([releaseFocus]). The content is not taken down as [close] does, because the saved state a recreate restores is the thing
     * a rotation test is there to check.
     */
    fun rotate(qualifiers: String) {
        releaseFocus()
        RuntimeEnvironment.setQualifiers(qualifiers)
        checkNotNull(scenario).recreate()
        compose.waitForIdle()
    }

    /**
     * Drops focus from whatever holds it, while the looper is live. A text field still focused when a composition is disposed
     * leaves work on Compose's shared UI dispatcher that Robolectric discards, and the next test to collect paged items then
     * waits for good (#663). A recreate disposes the old activity's composition, so a rotation releases focus first.
     */
    private fun releaseFocus() {
        compose.runOnUiThread { activity.window.decorView.clearFocus() }
        compose.waitForIdle()
    }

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
                        registerActivity()
                        // The test's own failure wins over one in the take-down.
                        val outcome = runCatching { base.evaluate() }
                        val takenDown = runCatching { takeDown() }
                        outcome.getOrThrow()
                        takenDown.getOrThrow()
                    }
                },
                description,
            )

    /**
     * Robolectric resolves an activity through the package manager, and [NavHostActivity] is a test
     * class, in no manifest. Declaring it here keeps it out of the debug APK.
     */
    private fun registerActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Settings schedules the notification poll, which needs WorkManager running.
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        shadowOf(context.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                name = NavHostActivity::class.java.name
                packageName = context.packageName
            },
        )
    }

    private fun takeDown() {
        close()
        NavHostActivity.firstStack = listOf(HomeRoute)
        seerr.close()
    }

    private fun close() {
        scenario?.let { launched ->
            launched.onActivity { it.shown = false }
            compose.waitForIdle()
            launched.close()
        }
        scenario = null
    }

    private fun graph(): NavHostGraph =
        EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext(), NavHostGraph::class.java)

    /** What the fixture reads from the app's graph itself. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface NavHostGraph {
        fun credentials(): CredentialStore

        fun connection(): SeerrConnection

        fun restore(): ConnectionRestore

        fun recentSearches(): RecentSearches

        fun titleStatuses(): TitleStatusStore
    }
}

/** The first [max] lines of [this], and how many more there were, so a long tree does not flood a CI log. */
internal fun String.cappedAt(max: Int): String {
    val all = lines()
    val omitted = all.size - max
    return if (omitted > 0) all.take(max).joinToString("\n") + "\n... $omitted more lines" else this
}
